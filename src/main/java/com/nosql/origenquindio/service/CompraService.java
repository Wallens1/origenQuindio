package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.dto.CompraRequest;
import com.nosql.origenquindio.dto.ItemCompraRequest;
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

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.nosql.origenquindio.util.Bson.oid;
import static com.nosql.origenquindio.util.Bson.redondear;

/** Una compra genera su factura y sube el inventario de la planta en la misma transacción. */
@Service
@RequiredArgsConstructor
public class CompraService {

    private final MongoTemplate mongo;
    private final ProveedorService proveedorService;
    private final SedeService sedeService;
    private final InventarioService inventarioService;
    private final FincaService fincaService;
    private final ContadorService contadores;

    @Transactional
    public Compra crear(CompraRequest request) {
        Proveedor proveedor = proveedorService.buscar(request.proveedorId());
        Sede planta = sedeService.planta();
        LocalDate fecha = request.fecha() != null ? request.fecha() : LocalDate.now();
        String compraId = new ObjectId().toHexString();
        List<Compra.Item> items = new ArrayList<>();
        for (ItemCompraRequest item : request.items()) {
            items.add(switch (item.tipo()) {
                case CAFE_VERDE -> comprarCafeVerde(proveedor, planta, fecha, compraId, item);
                case INSUMO -> comprarInsumo(proveedor, planta, compraId, item);
                default -> throw new ReglaNegocioException("Solo se compra café verde o insumos");
            });
        }
        double total = items.stream().mapToDouble(Compra.Item::getSubtotal).sum();
        int credito = proveedor.getDiasCredito() == null ? 0 : proveedor.getDiasCredito();
        return mongo.insert(Compra.builder().id(compraId).numeroFactura(contadores.siguiente("FAC"))
                .proveedorId(proveedor.getId()).proveedorNombre(proveedor.getNombre())
                .proveedorTipo(proveedor.getTipo()).municipio(proveedor.getMunicipio()).fecha(fecha)
                .fechaVencimiento(fecha.plusDays(credito)).pagada(credito == 0)
                .fechaPago(credito == 0 ? fecha : null).total(redondear(total)).items(items)
                .creadoEn(Instant.now()).build());
    }

    public List<Compra> listar(String proveedorId, Boolean pagada, LocalDate desde, LocalDate hasta) {
        Query query = new Query().with(Sort.by(Sort.Direction.DESC, "fecha"));
        if (proveedorId != null) {
            query.addCriteria(Criteria.where("proveedorId").is(oid("proveedorId", proveedorId)));
        }
        if (pagada != null) {
            query.addCriteria(Criteria.where("pagada").is(pagada));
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
        return mongo.find(query, Compra.class);
    }

    public Compra buscar(String id) {
        oid("compraId", id);
        Compra compra = mongo.findById(id, Compra.class);
        if (compra == null) {
            throw new RecursoNoEncontradoException("compra", id);
        }
        return compra;
    }

    public Compra pagar(String id, LocalDate fechaPago) {
        Compra compra = buscar(id);
        if (compra.isPagada()) {
            throw new ReglaNegocioException("La factura " + compra.getNumeroFactura() + " ya está pagada");
        }
        compra.setPagada(true);
        compra.setFechaPago(fechaPago != null ? fechaPago : LocalDate.now());
        return mongo.save(compra);
    }

    private Compra.Item comprarCafeVerde(Proveedor proveedor, Sede planta, LocalDate fecha, String compraId,
            ItemCompraRequest item) {
        if (proveedor.getTipo() != TipoProveedor.FINCA) {
            throw new ReglaNegocioException("El café verde se compra a proveedores tipo FINCA");
        }
        if (item.variedad() == null || item.proceso() == null) {
            throw new ReglaNegocioException("El café verde necesita variedad y proceso");
        }
        FincaResumen finca = null;
        if (proveedor.getFincaId() != null) {
            Finca registrada = fincaService.buscar(proveedor.getFincaId());
            finca = new FincaResumen(registrada.getId(), registrada.getNombre(), registrada.getMunicipio(),
                    registrada.getAltitudMsnm());
        }
        Lote lote = mongo.insert(Lote.builder().codigo(contadores.siguiente("LV")).finca(finca)
                .variedad(item.variedad()).proceso(item.proceso()).fechaCosecha(item.fechaCosecha())
                .pesoKg(item.cantidad()).humedadGrano(item.humedad()).etapas(List.of())
                .resumenCatas(new ResumenCatas(0, null)).compraId(compraId).proveedorId(proveedor.getId())
                .precioKg(item.precioUnitario()).puntajeCatacion(item.puntajeCatacion()).creadoEn(Instant.now())
                .build());
        String descripcion = "Café verde %s %s, %s".formatted(item.variedad(),
                item.proceso().name().toLowerCase(Locale.ROOT), proveedor.getNombre());
        inventarioService.ingresar(Existencia.builder().tipo(TipoInventario.CAFE_VERDE).sedeId(planta.getId())
                        .sedeNombre(planta.getNombre()).descripcion(descripcion).unidad("kg")
                        .cantidad(item.cantidad()).costoUnitario(item.precioUnitario()).fechaIngreso(fecha)
                        .loteId(lote.getId()).loteCodigo(lote.getCodigo()).humedad(item.humedad()).build(),
                TipoMovimiento.COMPRA, Colecciones.COMPRAS, compraId);
        return Compra.Item.builder().tipo(TipoInventario.CAFE_VERDE).codigo(lote.getCodigo())
                .descripcion(descripcion).unidad("kg").cantidad(item.cantidad())
                .precioUnitario(item.precioUnitario()).subtotal(redondear(item.cantidad() * item.precioUnitario()))
                .variedad(item.variedad()).proceso(item.proceso()).humedad(item.humedad())
                .puntajeCatacion(item.puntajeCatacion()).loteId(lote.getId()).build();
    }

    private Compra.Item comprarInsumo(Proveedor proveedor, Sede planta, String compraId, ItemCompraRequest item) {
        if (proveedor.getTipo() != TipoProveedor.INSUMOS) {
            throw new ReglaNegocioException("Los insumos se compran a proveedores tipo INSUMOS");
        }
        if (item.codigo() == null || item.codigo().isBlank()) {
            throw new ReglaNegocioException("El insumo necesita un código, por ejemplo BOLSA-250");
        }
        String codigo = item.codigo().trim().toUpperCase(Locale.ROOT);
        String descripcion = item.descripcion() != null ? item.descripcion() : codigo;
        inventarioService.sumarInsumo(planta, codigo, descripcion, item.cantidad(), item.precioUnitario(),
                Colecciones.COMPRAS, compraId);
        return Compra.Item.builder().tipo(TipoInventario.INSUMO).codigo(codigo).descripcion(descripcion)
                .unidad("unidad").cantidad(item.cantidad()).precioUnitario(item.precioUnitario())
                .subtotal(redondear(item.cantidad() * item.precioUnitario())).build();
    }
}
