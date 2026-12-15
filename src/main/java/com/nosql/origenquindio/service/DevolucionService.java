package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.dto.DevolucionRequest;
import com.nosql.origenquindio.dto.ItemDevolucionRequest;
import com.nosql.origenquindio.dto.ItemPedidoRequest;
import com.nosql.origenquindio.dto.PedidoRequest;
import com.nosql.origenquindio.entity.*;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.nosql.origenquindio.util.Bson.oid;
import static com.nosql.origenquindio.util.Bson.redondear;

/**
 * Devoluciones por empaque dañado, error en el pedido o problemas de calidad. Una bolsa por error en el pedido
 * vuelve al inventario; las otras se dan de baja. Se resuelven con reembolso o con un pedido de reemplazo.
 */
@Service
@RequiredArgsConstructor
public class DevolucionService {

    private static final Set<EstadoPedido> DEVOLVIBLES = Set.of(EstadoPedido.PAGADO, EstadoPedido.DESPACHADO,
            EstadoPedido.ENTREGADO);

    private final MongoTemplate mongo;
    private final PedidoService pedidoService;
    private final InventarioService inventarioService;
    private final CalidadService calidadService;

    @Transactional
    public Devolucion crear(DevolucionRequest request) {
        Pedido pedido = pedidoService.buscar(request.pedidoId());
        if (!DEVOLVIBLES.contains(pedido.getEstado())) {
            throw new ReglaNegocioException("Un pedido " + pedido.getEstado() + " no admite devoluciones");
        }
        LocalDate fecha = request.fecha() != null ? request.fecha() : LocalDate.now();
        boolean reingresa = request.motivo() == MotivoDevolucion.ERROR_PEDIDO;
        String devolucionId = new ObjectId().toHexString();
        List<Devolucion> anteriores = listar(pedido.getId(), null);
        List<Devolucion.Item> items = new ArrayList<>();

        for (ItemDevolucionRequest solicitado : request.items()) {
            Pedido.Item vendido = pedido.getItems().stream()
                    .filter(i -> i.getProductoId().equals(solicitado.productoId())
                            && i.getGramos().equals(solicitado.gramos()) && i.getMolienda() == solicitado.molienda())
                    .findFirst()
                    .orElseThrow(() -> new ReglaNegocioException("El pedido no incluye ese producto y presentación"));
            int devueltas = anteriores.stream().flatMap(d -> d.getItems().stream())
                    .filter(i -> i.getProductoId().equals(vendido.getProductoId())
                            && i.getGramos().equals(vendido.getGramos()) && i.getMolienda() == vendido.getMolienda())
                    .mapToInt(Devolucion.Item::getCantidad).sum();
            if (solicitado.cantidad() > vendido.getCantidad() - devueltas) {
                throw new ReglaNegocioException("Se pueden devolver como máximo " + (vendido.getCantidad() - devueltas)
                        + " bolsas de " + vendido.getProductoNombre());
            }
            int restante = solicitado.cantidad();
            // Se devuelven primero las bolsas de la última asignación.
            for (int i = vendido.getAsignaciones().size() - 1; i >= 0 && restante > 0; i--) {
                Pedido.Asignacion asignacion = vendido.getAsignaciones().get(i);
                int cantidad = Math.min(restante, asignacion.getCantidad());
                if (reingresa) {
                    inventarioService.reponer(asignacion.getExistenciaId(), cantidad, TipoMovimiento.DEVOLUCION,
                            Colecciones.DEVOLUCIONES, devolucionId);
                } else {
                    Existencia existencia = inventarioService.buscar(asignacion.getExistenciaId());
                    calidadService.registrarBajaSinDescontar(existencia, cantidad, asignacion.getCostoUnitario(),
                            MotivoBaja.DEVOLUCION,
                            request.motivo() == MotivoDevolucion.CALIDAD ? DestinoBaja.DESCARTE : DestinoBaja.BEBIDAS,
                            fecha, devolucionId);
                }
                restante -= cantidad;
            }
            items.add(new Devolucion.Item(vendido.getProductoId(), vendido.getProductoNombre(), vendido.getGramos(),
                    vendido.getMolienda(), solicitado.cantidad(),
                    redondear(vendido.getPrecioUnitario() * solicitado.cantidad())));
        }

        double valor = items.stream().mapToDouble(Devolucion.Item::getValor).sum();
        String reemplazoId = null;
        if (request.resolucion() == Resolucion.REEMPLAZO) {
            PedidoRequest reemplazo = new PedidoRequest(pedido.getClienteId(), pedido.getSedeId(),
                    pedido.getCanal() == Canal.SUSCRIPCION ? Canal.TIENDA : pedido.getCanal(), pedido.getEntrega(),
                    pedido.getDireccionEntrega(), fecha,
                    items.stream().map(i -> new ItemPedidoRequest(i.getProductoId(), i.getGramos(), i.getMolienda(),
                            i.getCantidad())).toList());
            reemplazoId = pedidoService.registrar(reemplazo, EstadoPedido.PAGADO, null, pedido.getId(), true).getId();
        }
        return mongo.insert(Devolucion.builder().id(devolucionId).pedidoId(pedido.getId())
                .pedidoNumero(pedido.getNumero()).sedeId(pedido.getSedeId()).sedeNombre(pedido.getSedeNombre())
                .fecha(fecha).motivo(request.motivo()).resolucion(request.resolucion()).items(items)
                .reingresaInventario(reingresa)
                .montoReembolso(request.resolucion() == Resolucion.REEMBOLSO ? redondear(valor) : 0.0)
                .pedidoReemplazoId(reemplazoId).observaciones(request.observaciones()).build());
    }

    public List<Devolucion> listar(String pedidoId, MotivoDevolucion motivo) {
        Query query = new Query().with(Sort.by(Sort.Direction.DESC, "fecha"));
        if (pedidoId != null) {
            query.addCriteria(Criteria.where("pedidoId").is(oid("pedidoId", pedidoId)));
        }
        if (motivo != null) {
            query.addCriteria(Criteria.where("motivo").is(motivo));
        }
        return mongo.find(query, Devolucion.class);
    }
}
