package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.dto.EmpaqueRequest;
import com.nosql.origenquindio.entity.*;
import com.nosql.origenquindio.exception.RecursoNoEncontradoException;
import com.nosql.origenquindio.exception.ReglaNegocioException;
import lombok.RequiredArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.nosql.origenquindio.util.Bson.oid;
import static com.nosql.origenquindio.util.Bson.redondear;

/**
 * Empaque del café tostado en bolsas. Cada bolsa lleva el código del empaque más un consecutivo, por ejemplo
 * EM-0003-0012, y con él se rastrea hasta la finca.
 */
@Service
@RequiredArgsConstructor
public class EmpaqueService {

    private static final Pattern CODIGO_BOLSA = Pattern.compile("^(EM-\\d{4,})-(\\d{4,})$");

    private final MongoTemplate mongo;
    private final InventarioService inventarioService;
    private final ProductoService productoService;
    private final TuesteService tuesteService;
    private final ContadorService contadores;

    @Transactional
    public Empaque crear(EmpaqueRequest request) {
        Existencia tostado = inventarioService.buscar(request.existenciaTostadoId());
        if (tostado.getTipo() != TipoInventario.CAFE_TOSTADO || tostado.getEstado() == EstadoExistencia.RETIRADO) {
            throw new ReglaNegocioException("La existencia indicada no es café tostado disponible");
        }
        Producto producto = productoService.buscar(request.productoId());
        productoService.presentacion(producto, request.gramos(), request.molienda());
        int bolsas = request.cantidadBolsas();
        double kg = bolsas * request.gramos() / 1000.0;
        String empaqueId = new ObjectId().toHexString();
        String codigo = contadores.siguiente("EM");

        inventarioService.descontar(tostado, kg, TipoMovimiento.EMPAQUE_CONSUMO, Colecciones.EMPAQUES, empaqueId);
        List<Empaque.InsumoUsado> insumos = new ArrayList<>();
        for (String insumoCodigo : List.of(
                Objects.requireNonNullElse(request.bolsaCodigo(), "BOLSA-" + request.gramos()),
                Objects.requireNonNullElse(request.etiquetaCodigo(), "ETIQUETA"))) {
            Existencia insumo = inventarioService.insumo(insumoCodigo.toUpperCase(Locale.ROOT));
            inventarioService.descontar(insumo, bolsas, TipoMovimiento.EMPAQUE_CONSUMO, Colecciones.EMPAQUES,
                    empaqueId);
            insumos.add(new Empaque.InsumoUsado(insumo.getInsumoCodigo(), bolsas, insumo.getCostoUnitario()));
        }
        double costoBolsa = request.gramos() / 1000.0 * tostado.getCostoUnitario()
                + insumos.stream().mapToDouble(Empaque.InsumoUsado::getCostoUnitario).sum();
        LocalDate fecha = request.fecha() != null ? request.fecha() : LocalDate.now();
        OrdenTueste tueste = tuesteService.buscar(tostado.getTuesteId());

        Existencia terminado = inventarioService.ingresar(Existencia.builder()
                        .tipo(TipoInventario.PRODUCTO_TERMINADO).sedeId(tostado.getSedeId())
                        .sedeNombre(tostado.getSedeNombre())
                        .descripcion("%s %d g %s".formatted(producto.getNombre(), request.gramos(),
                                request.molienda().name().toLowerCase(Locale.ROOT)))
                        .unidad("bolsa").cantidad((double) bolsas).costoUnitario(redondear(costoBolsa))
                        .fechaIngreso(fecha).loteId(tostado.getLoteId()).loteCodigo(tostado.getLoteCodigo())
                        .tuesteId(tostado.getTuesteId()).perfilTueste(tostado.getPerfilTueste())
                        .fechaTueste(tostado.getFechaTueste()).empaqueId(empaqueId).empaqueCodigo(codigo)
                        .productoId(producto.getId()).gramos(request.gramos()).molienda(request.molienda()).build(),
                TipoMovimiento.EMPAQUE_PRODUCCION, Colecciones.EMPAQUES, empaqueId);

        return mongo.insert(Empaque.builder().id(empaqueId).codigo(codigo).fecha(fecha).tuesteId(tueste.getId())
                .tuesteCodigo(tueste.getCodigo()).productoId(producto.getId()).productoNombre(producto.getNombre())
                .gramos(request.gramos()).molienda(request.molienda()).cantidadBolsas(bolsas).kgUsados(kg)
                .costoKgTostado(tostado.getCostoUnitario()).insumos(insumos).costoUnitarioBolsa(redondear(costoBolsa))
                .primeraBolsa(codigoBolsa(codigo, 1)).ultimaBolsa(codigoBolsa(codigo, bolsas))
                .existenciaId(terminado.getId()).build());
    }

    public List<Empaque> listar(String productoId, LocalDate desde, LocalDate hasta) {
        Query query = new Query().with(Sort.by(Sort.Direction.DESC, "fecha"));
        if (productoId != null) {
            query.addCriteria(Criteria.where("productoId").is(oid("productoId", productoId)));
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
        return mongo.find(query, Empaque.class);
    }

    public Empaque buscar(String id) {
        oid("empaqueId", id);
        Empaque empaque = mongo.findById(id, Empaque.class);
        if (empaque == null) {
            throw new RecursoNoEncontradoException("empaque", id);
        }
        return empaque;
    }

    /** Recorre bolsa, empaque, tueste, lote de café verde, compra, proveedor y finca. */
    public Map<String, Object> trazabilidad(String codigoBolsa) {
        Matcher partes = CODIGO_BOLSA.matcher(codigoBolsa.trim().toUpperCase(Locale.ROOT));
        if (!partes.matches()) {
            throw new ReglaNegocioException("El código de bolsa tiene la forma EM-0001-0001");
        }
        Empaque empaque = mongo.findOne(Query.query(Criteria.where("codigo").is(partes.group(1))), Empaque.class);
        int numero = Integer.parseInt(partes.group(2));
        if (empaque == null || numero < 1 || numero > empaque.getCantidadBolsas()) {
            throw new RecursoNoEncontradoException("bolsa", codigoBolsa);
        }
        OrdenTueste tueste = tuesteService.buscar(empaque.getTuesteId());
        Lote lote = mongo.findById(tueste.getLoteId(), Lote.class);
        Compra compra = lote != null && lote.getCompraId() != null ? mongo.findById(lote.getCompraId(), Compra.class)
                : null;
        Proveedor proveedor = lote != null && lote.getProveedorId() != null
                ? mongo.findById(lote.getProveedorId(), Proveedor.class) : null;

        Map<String, Object> traza = new LinkedHashMap<>();
        traza.put("bolsa", codigoBolsa.trim().toUpperCase(Locale.ROOT));
        traza.put("empaque", mapa("codigo", empaque.getCodigo(), "fecha", empaque.getFecha(),
                "producto", empaque.getProductoNombre(), "gramos", empaque.getGramos(),
                "molienda", empaque.getMolienda(), "costoBolsa", empaque.getCostoUnitarioBolsa()));
        traza.put("tueste", mapa("codigo", tueste.getCodigo(), "fecha", tueste.getFecha(),
                "perfil", tueste.getPerfil(), "tostador", tueste.getTostadorNombre(),
                "kgEntrada", tueste.getKgEntrada(), "kgSalida", tueste.getKgSalida(),
                "mermaPorcentaje", tueste.getMermaPorcentaje()));
        if (lote != null) {
            traza.put("loteVerde", mapa("codigo", lote.getCodigo(), "variedad", lote.getVariedad(),
                    "proceso", lote.getProceso(), "humedad", lote.getHumedadGrano(),
                    "puntajeCatacion", lote.getPuntajeCatacion(), "precioKg", lote.getPrecioKg()));
        }
        if (compra != null) {
            traza.put("compra", mapa("factura", compra.getNumeroFactura(), "fecha", compra.getFecha()));
        }
        if (proveedor != null) {
            traza.put("origen", mapa("proveedor", proveedor.getNombre(), "productor", proveedor.getProductor(),
                    "municipio", proveedor.getMunicipio(), "vereda", proveedor.getVereda(),
                    "altitudMsnm", proveedor.getAltitudMsnm(), "certificaciones", proveedor.getCertificaciones()));
        }
        if (lote != null && lote.getFinca() != null) {
            traza.put("finca", lote.getFinca());
        }
        return traza;
    }

    private static String codigoBolsa(String codigoEmpaque, int numero) {
        return "%s-%04d".formatted(codigoEmpaque, numero);
    }

    private static Map<String, Object> mapa(Object... pares) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put((String) pares[i], pares[i + 1]);
        }
        return mapa;
    }
}
