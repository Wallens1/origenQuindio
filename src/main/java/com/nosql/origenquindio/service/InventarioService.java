package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.dto.TrasladoRequest;
import com.nosql.origenquindio.entity.*;
import com.nosql.origenquindio.exception.RecursoNoEncontradoException;
import com.nosql.origenquindio.exception.ReglaNegocioException;
import lombok.RequiredArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.nosql.origenquindio.util.Bson.oid;

/**
 * Existencias de café verde, café tostado, producto terminado e insumos, en la planta y en cada tienda.
 * Toda entrada o salida deja un documento en movimientos.
 */
@Service
@RequiredArgsConstructor
public class InventarioService {

    private static final double TOLERANCIA = 1e-9;

    private final MongoTemplate mongo;
    private final SedeService sedeService;

    public Existencia buscar(String id) {
        oid("existenciaId", id);
        Existencia existencia = mongo.findById(id, Existencia.class);
        if (existencia == null) {
            throw new RecursoNoEncontradoException("existencia", id);
        }
        return existencia;
    }

    public List<Existencia> listar(String sedeId, TipoInventario tipo, String productoId, boolean incluirAgotadas) {
        Query query = new Query().with(Sort.by("tipo", "sedeNombre", "descripcion", "fechaTueste"));
        if (sedeId != null) {
            query.addCriteria(Criteria.where("sedeId").is(oid("sedeId", sedeId)));
        }
        if (tipo != null) {
            query.addCriteria(Criteria.where("tipo").is(tipo));
        }
        if (productoId != null) {
            query.addCriteria(Criteria.where("productoId").is(oid("productoId", productoId)));
        }
        if (!incluirAgotadas) {
            query.addCriteria(Criteria.where("cantidad").gt(0));
        }
        return mongo.find(query, Existencia.class);
    }

    public Existencia ingresar(Existencia existencia, TipoMovimiento tipo, String coleccion, String referenciaId) {
        if (existencia.getEstado() == null) {
            existencia.setEstado(EstadoExistencia.DISPONIBLE);
        }
        Existencia guardada = mongo.insert(existencia);
        registrar(guardada, tipo, guardada.getCantidad(), coleccion, referenciaId);
        return guardada;
    }

    /** Descuenta solo si alcanza: la condición sobre cantidad evita existencias negativas. */
    public void descontar(Existencia existencia, double cantidad, TipoMovimiento tipo, String coleccion,
            String referenciaId) {
        var resultado = mongo.updateFirst(Query.query(Criteria.where("id").is(existencia.getId())
                        .and("cantidad").gte(cantidad - TOLERANCIA)),
                new Update().inc("cantidad", -cantidad), Existencia.class);
        if (resultado.getModifiedCount() == 0) {
            throw new ReglaNegocioException("No hay existencias suficientes de " + existencia.getDescripcion()
                    + " en " + existencia.getSedeNombre());
        }
        registrar(existencia, tipo, -cantidad, coleccion, referenciaId);
    }

    public void reponer(String existenciaId, double cantidad, TipoMovimiento tipo, String coleccion,
            String referenciaId) {
        Existencia existencia = buscar(existenciaId);
        mongo.updateFirst(Query.query(Criteria.where("id").is(existenciaId)), new Update().inc("cantidad", cantidad),
                Existencia.class);
        registrar(existencia, tipo, cantidad, coleccion, referenciaId);
    }

    /** Las compras de un insumo se suman a la misma existencia con costo promedio ponderado. */
    public Existencia sumarInsumo(Sede planta, String codigo, String descripcion, double cantidad, double costo,
            String coleccion, String referenciaId) {
        Existencia actual = mongo.findOne(Query.query(Criteria.where("tipo").is(TipoInventario.INSUMO)
                .and("sedeId").is(new ObjectId(planta.getId())).and("insumoCodigo").is(codigo)), Existencia.class);
        if (actual == null) {
            return ingresar(Existencia.builder().tipo(TipoInventario.INSUMO).sedeId(planta.getId())
                    .sedeNombre(planta.getNombre()).descripcion(descripcion).unidad("unidad").cantidad(cantidad)
                    .costoUnitario(costo).fechaIngreso(LocalDate.now()).insumoCodigo(codigo).build(),
                    TipoMovimiento.COMPRA, coleccion, referenciaId);
        }
        double total = actual.getCantidad() + cantidad;
        double promedio = (actual.getCantidad() * actual.getCostoUnitario() + cantidad * costo) / total;
        mongo.updateFirst(Query.query(Criteria.where("id").is(actual.getId())),
                new Update().set("cantidad", total).set("costoUnitario", promedio), Existencia.class);
        registrar(actual, TipoMovimiento.COMPRA, cantidad, coleccion, referenciaId);
        actual.setCantidad(total);
        actual.setCostoUnitario(promedio);
        return actual;
    }

    public Existencia insumo(String codigo) {
        Existencia existencia = mongo.findOne(Query.query(Criteria.where("tipo").is(TipoInventario.INSUMO)
                .and("sedeId").is(new ObjectId(sedeService.planta().getId())).and("insumoCodigo").is(codigo)),
                Existencia.class);
        if (existencia == null) {
            throw new ReglaNegocioException("No hay existencias del insumo " + codigo + " en la planta");
        }
        return existencia;
    }

    public int disponible(String sedeId, String productoId, int gramos, Molienda molienda) {
        return vendibles(sedeId, productoId, gramos, molienda).stream()
                .mapToInt(e -> e.getCantidad().intValue()).sum();
    }

    /**
     * Toma bolsas de las existencias con la fecha de tueste más antigua primero. Las bolsas en promoción se
     * cobran con descuento.
     */
    public List<Pedido.Asignacion> asignarPorAntiguedad(String sedeId, String productoId, int gramos,
            Molienda molienda, int cantidad, double precio, double descuento, String descripcion,
            String referenciaId) {
        List<Existencia> existencias = vendibles(sedeId, productoId, gramos, molienda);
        int hay = existencias.stream().mapToInt(e -> e.getCantidad().intValue()).sum();
        if (hay < cantidad) {
            throw new ReglaNegocioException("Solo hay " + hay + " bolsas de " + descripcion + " en la sede");
        }
        List<Pedido.Asignacion> asignaciones = new ArrayList<>();
        int restante = cantidad;
        for (Existencia existencia : existencias) {
            if (restante == 0) {
                break;
            }
            int tomar = Math.min(restante, existencia.getCantidad().intValue());
            if (tomar == 0) {
                continue;
            }
            descontar(existencia, tomar, TipoMovimiento.VENTA, Colecciones.PEDIDOS, referenciaId);
            double precioBolsa = existencia.getEstado() == EstadoExistencia.PROMOCION
                    ? precio * (1 - descuento) : precio;
            asignaciones.add(new Pedido.Asignacion(existencia.getId(), existencia.getEmpaqueCodigo(),
                    existencia.getFechaTueste(), tomar, precioBolsa, existencia.getCostoUnitario()));
            restante -= tomar;
        }
        return asignaciones;
    }

    @Transactional
    public Map<String, Object> trasladar(TrasladoRequest request) {
        Existencia origen = buscar(request.existenciaId());
        if (origen.getTipo() != TipoInventario.PRODUCTO_TERMINADO) {
            throw new ReglaNegocioException("Solo se traslada producto terminado");
        }
        if (origen.getEstado() == EstadoExistencia.RETIRADO) {
            throw new ReglaNegocioException("La existencia fue retirada de la venta");
        }
        Sede destino = sedeService.buscar(request.sedeDestinoId());
        if (destino.getId().equals(origen.getSedeId())) {
            throw new ReglaNegocioException("La sede de destino es la misma de origen");
        }
        String trasladoId = new ObjectId().toHexString();
        descontar(origen, request.cantidad(), TipoMovimiento.TRASLADO_SALIDA, "traslados", trasladoId);
        Existencia enDestino = mongo.findOne(Query.query(Criteria.where("tipo").is(TipoInventario.PRODUCTO_TERMINADO)
                .and("sedeId").is(new ObjectId(destino.getId()))
                .and("empaqueId").is(new ObjectId(origen.getEmpaqueId()))), Existencia.class);
        String destinoId;
        if (enDestino == null) {
            destinoId = ingresar(origen.toBuilder().id(null).sedeId(destino.getId()).sedeNombre(destino.getNombre())
                            .cantidad((double) request.cantidad()).fechaIngreso(LocalDate.now()).build(),
                    TipoMovimiento.TRASLADO_ENTRADA, "traslados", trasladoId).getId();
        } else {
            destinoId = enDestino.getId();
            reponer(destinoId, request.cantidad(), TipoMovimiento.TRASLADO_ENTRADA, "traslados", trasladoId);
        }
        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("trasladoId", trasladoId);
        resultado.put("origen", buscar(origen.getId()));
        resultado.put("destino", buscar(destinoId));
        return resultado;
    }

    public List<Movimiento> movimientos(String existenciaId, String productoId, String sedeId, TipoMovimiento tipo,
            LocalDate desde, LocalDate hasta) {
        Query query = new Query().with(Sort.by(Sort.Direction.DESC, "fecha"));
        if (existenciaId != null) {
            query.addCriteria(Criteria.where("existenciaId").is(oid("existenciaId", existenciaId)));
        }
        if (productoId != null) {
            query.addCriteria(Criteria.where("productoId").is(oid("productoId", productoId)));
        }
        if (sedeId != null) {
            query.addCriteria(Criteria.where("sedeId").is(oid("sedeId", sedeId)));
        }
        if (tipo != null) {
            query.addCriteria(Criteria.where("tipo").is(tipo));
        }
        if (desde != null || hasta != null) {
            Criteria fecha = Criteria.where("fecha");
            if (desde != null) {
                fecha.gte(desde.atStartOfDay(ZoneOffset.UTC).toInstant());
            }
            if (hasta != null) {
                fecha.lt(hasta.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
            }
            query.addCriteria(fecha);
        }
        return mongo.find(query.limit(500), Movimiento.class);
    }

    private List<Existencia> vendibles(String sedeId, String productoId, int gramos, Molienda molienda) {
        return mongo.find(Query.query(Criteria.where("tipo").is(TipoInventario.PRODUCTO_TERMINADO)
                        .and("sedeId").is(new ObjectId(sedeId)).and("productoId").is(new ObjectId(productoId))
                        .and("gramos").is(gramos).and("molienda").is(molienda)
                        .and("estado").in(EstadoExistencia.DISPONIBLE, EstadoExistencia.PROMOCION)
                        .and("cantidad").gt(0))
                .with(Sort.by("fechaTueste", "fechaIngreso")), Existencia.class);
    }

    private void registrar(Existencia existencia, TipoMovimiento tipo, double cantidad, String coleccion,
            String referenciaId) {
        mongo.insert(Movimiento.builder().fecha(Instant.now()).tipo(tipo).existenciaId(existencia.getId())
                .tipoInventario(existencia.getTipo()).sedeId(existencia.getSedeId())
                .productoId(existencia.getProductoId()).descripcion(existencia.getDescripcion()).cantidad(cantidad)
                .costoUnitario(existencia.getCostoUnitario()).referenciaColeccion(coleccion)
                .referenciaId(referenciaId).build());
    }
}
