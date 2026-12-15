package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.config.OrigenProperties;
import com.nosql.origenquindio.dto.BajaRequest;
import com.nosql.origenquindio.entity.*;
import lombok.RequiredArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.nosql.origenquindio.util.Bson.redondear;

/**
 * Control de frescura: pasa a promoción el café que se acerca al fin de su ventana, retira el que la supera y
 * registra cada baja con su motivo y su costo.
 */
@Service
@RequiredArgsConstructor
public class CalidadService {

    private final MongoTemplate mongo;
    private final InventarioService inventarioService;
    private final OrigenProperties propiedades;

    @Transactional
    public Map<String, Object> revisar(LocalDate fecha) {
        OrigenProperties.Frescura frescura = propiedades.frescura();
        LocalDate limiteRetiro = fecha.minusDays(frescura.diasRetiro());
        LocalDate limitePromocion = fecha.minusDays(frescura.diasPromocion());

        List<Existencia> vencidas = mongo.find(Query.query(Criteria.where("tipo")
                .in(TipoInventario.CAFE_TOSTADO, TipoInventario.PRODUCTO_TERMINADO)
                .and("estado").ne(EstadoExistencia.RETIRADO).and("cantidad").gt(0)
                .and("fechaTueste").lte(limiteRetiro)), Existencia.class);
        double costoBajas = 0;
        for (Existencia existencia : vencidas) {
            long dias = ChronoUnit.DAYS.between(existencia.getFechaTueste(), fecha);
            DestinoBaja destino = dias <= frescura.diasLimiteBebidas() ? DestinoBaja.BEBIDAS : DestinoBaja.DESCARTE;
            costoBajas += darDeBaja(existencia, existencia.getCantidad(), MotivoBaja.VENCIDO, destino, fecha,
                    "Superó " + frescura.diasRetiro() + " días desde el tueste").getCostoTotal();
            mongo.updateFirst(Query.query(Criteria.where("id").is(existencia.getId())),
                    new Update().set("estado", EstadoExistencia.RETIRADO), Existencia.class);
        }
        long enPromocion = mongo.updateMulti(Query.query(Criteria.where("tipo").is(TipoInventario.PRODUCTO_TERMINADO)
                        .and("estado").is(EstadoExistencia.DISPONIBLE).and("cantidad").gt(0)
                        .and("fechaTueste").lte(limitePromocion).gt(limiteRetiro)),
                new Update().set("estado", EstadoExistencia.PROMOCION), Existencia.class).getModifiedCount();

        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("fecha", fecha);
        resumen.put("pasadasAPromocion", enPromocion);
        resumen.put("retiradas", vencidas.size());
        resumen.put("costoBajas", redondear(costoBajas));
        resumen.put("alertasCafeVerde", alertasCafeVerde(fecha).size());
        return resumen;
    }

    @Transactional
    public Baja registrarBaja(BajaRequest request) {
        Existencia existencia = inventarioService.buscar(request.existenciaId());
        return darDeBaja(existencia, request.cantidad(), request.motivo(), request.destino(),
                request.fecha() != null ? request.fecha() : LocalDate.now(), null);
    }

    /** Baja de bolsas que ya salieron del inventario, por ejemplo una devolución por empaque dañado. */
    public Baja registrarBajaSinDescontar(Existencia existencia, double cantidad, double costoUnitario,
            MotivoBaja motivo, DestinoBaja destino, LocalDate fecha, String referenciaId) {
        return guardarBaja(null, existencia, cantidad, costoUnitario, motivo, destino, fecha, referenciaId);
    }

    private Baja guardarBaja(String id, Existencia existencia, double cantidad, double costoUnitario,
            MotivoBaja motivo, DestinoBaja destino, LocalDate fecha, String referenciaId) {
        return mongo.insert(Baja.builder().id(id).fecha(fecha).existenciaId(existencia.getId())
                .tipoInventario(existencia.getTipo()).sedeId(existencia.getSedeId())
                .productoId(existencia.getProductoId()).descripcion(existencia.getDescripcion()).cantidad(cantidad)
                .costoUnitario(costoUnitario).costoTotal(redondear(cantidad * costoUnitario)).motivo(motivo)
                .destino(destino).referenciaId(referenciaId).build());
    }

    public List<Baja> listarBajas(LocalDate desde, LocalDate hasta, MotivoBaja motivo) {
        Query query = new Query().with(Sort.by(Sort.Direction.DESC, "fecha"));
        if (motivo != null) {
            query.addCriteria(Criteria.where("motivo").is(motivo));
        }
        if (desde != null || hasta != null) {
            Criteria rango = Criteria.where("fecha");
            if (desde != null) {
                rango.gte(desde);
            }
            if (hasta != null) {
                rango.lte(hasta);
            }
            query.addCriteria(rango);
        }
        return mongo.find(query, Baja.class);
    }

    /** Café verde con humedad fuera de rango o almacenado más tiempo del permitido. */
    public List<Map<String, Object>> alertasCafeVerde(LocalDate fecha) {
        OrigenProperties.Frescura frescura = propiedades.frescura();
        return mongo.find(Query.query(Criteria.where("tipo").is(TipoInventario.CAFE_VERDE).and("cantidad").gt(0)
                        .and("estado").ne(EstadoExistencia.RETIRADO)), Existencia.class).stream()
                .map(e -> {
                    long dias = ChronoUnit.DAYS.between(e.getFechaIngreso(), fecha);
                    String motivo = null;
                    if (e.getHumedad() != null
                            && (e.getHumedad() < frescura.humedadMinima() || e.getHumedad() > frescura.humedadMaxima())) {
                        motivo = "Humedad de " + e.getHumedad() + " % fuera del rango " + frescura.humedadMinima()
                                + "-" + frescura.humedadMaxima() + " %";
                    } else if (dias > frescura.diasMaximosVerde()) {
                        motivo = "Almacenado " + dias + " días";
                    }
                    if (motivo == null) {
                        return null;
                    }
                    Map<String, Object> alerta = new LinkedHashMap<>();
                    alerta.put("existenciaId", e.getId());
                    alerta.put("lote", e.getLoteCodigo());
                    alerta.put("descripcion", e.getDescripcion());
                    alerta.put("kg", e.getCantidad());
                    alerta.put("humedad", e.getHumedad());
                    alerta.put("diasAlmacenado", dias);
                    alerta.put("motivo", motivo);
                    return alerta;
                })
                .filter(Objects::nonNull)
                .toList();
    }

    private Baja darDeBaja(Existencia existencia, double cantidad, MotivoBaja motivo, DestinoBaja destino,
            LocalDate fecha, String detalle) {
        String bajaId = new ObjectId().toHexString();
        inventarioService.descontar(existencia, cantidad, TipoMovimiento.BAJA, Colecciones.BAJAS, bajaId);
        return guardarBaja(bajaId, existencia, cantidad, existencia.getCostoUnitario(), motivo, destino, fecha,
                detalle);
    }
}
