package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.config.OrigenProperties;
import com.nosql.origenquindio.dto.ItemPedidoRequest;
import com.nosql.origenquindio.dto.PedidoRequest;
import com.nosql.origenquindio.entity.*;
import com.nosql.origenquindio.exception.RecursoNoEncontradoException;
import com.nosql.origenquindio.exception.ReglaNegocioException;
import lombok.RequiredArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.nosql.origenquindio.util.Bson.oid;
import static com.nosql.origenquindio.util.Bson.redondear;

/**
 * Pedidos en tienda, en línea y de suscripción. Al crearse descuentan el stock de la sede, tomando primero las
 * bolsas con la fecha de tueste más antigua.
 */
@Service
@RequiredArgsConstructor
public class PedidoService {

    private static final Map<EstadoPedido, Set<EstadoPedido>> TRANSICIONES = Map.of(
            EstadoPedido.RESERVADO, Set.of(EstadoPedido.PAGADO),
            EstadoPedido.PAGADO, Set.of(EstadoPedido.DESPACHADO, EstadoPedido.ENTREGADO),
            EstadoPedido.DESPACHADO, Set.of(EstadoPedido.ENTREGADO));

    private final MongoTemplate mongo;
    private final SedeService sedeService;
    private final ClienteService clienteService;
    private final ProductoService productoService;
    private final InventarioService inventarioService;
    private final ContadorService contadores;
    private final OrigenProperties propiedades;

    @Transactional
    public Pedido crear(PedidoRequest request) {
        if (request.canal() == Canal.SUSCRIPCION) {
            throw new ReglaNegocioException("Los pedidos de suscripción se generan desde la suscripción");
        }
        return registrar(request, EstadoPedido.PAGADO, null, null, false);
    }

    /**
     * Crea el pedido y descuenta el stock. Lo usan también las suscripciones (pedido reservado) y las devoluciones
     * (reemplazo sin costo para el cliente).
     */
    public Pedido registrar(PedidoRequest request, EstadoPedido estado, String suscripcionId, String pedidoOrigenId,
            boolean sinCosto) {
        Sede sede = sedeService.buscar(request.sedeId());
        if (sede.getTipo() == TipoSede.PLANTA) {
            throw new ReglaNegocioException("La planta no vende; el pedido va a una tienda o a la tienda en línea");
        }
        if (request.canal() == Canal.EN_LINEA && sede.getTipo() != TipoSede.EN_LINEA) {
            throw new ReglaNegocioException("Los pedidos en línea se despachan desde la sede en línea");
        }
        Cliente cliente = request.clienteId() != null ? clienteService.buscar(request.clienteId()) : null;
        if (cliente == null && request.canal() != Canal.TIENDA) {
            throw new ReglaNegocioException("Los pedidos en línea y de suscripción necesitan un cliente");
        }
        String direccion = request.direccionEntrega();
        if (request.entrega() == TipoEntrega.DOMICILIO) {
            if (direccion == null && cliente != null) {
                direccion = cliente.getDireccion();
            }
            if (direccion == null || direccion.isBlank()) {
                throw new ReglaNegocioException("La entrega a domicilio necesita una dirección");
            }
        }
        LocalDate fecha = request.fecha() != null ? request.fecha() : LocalDate.now();
        String pedidoId = new ObjectId().toHexString();
        double descuento = propiedades.frescura().descuentoPromocion();

        List<Pedido.Item> items = new ArrayList<>();
        for (ItemPedidoRequest item : request.items()) {
            Producto producto = productoService.buscar(item.productoId());
            if (!producto.isActivo()) {
                throw new ReglaNegocioException(producto.getNombre() + " no está a la venta");
            }
            Producto.Presentacion presentacion = productoService.presentacion(producto, item.gramos(),
                    item.molienda());
            double precio = sinCosto ? 0 : presentacion.getPrecio();
            List<Pedido.Asignacion> asignaciones = inventarioService.asignarPorAntiguedad(sede.getId(),
                    producto.getId(), item.gramos(), item.molienda(), item.cantidad(), precio, descuento,
                    "%s %d g %s".formatted(producto.getNombre(), item.gramos(), item.molienda()), pedidoId);
            double subtotal = asignaciones.stream().mapToDouble(a -> a.getCantidad() * a.getPrecio()).sum();
            double costo = asignaciones.stream().mapToDouble(a -> a.getCantidad() * a.getCostoUnitario()).sum();
            Producto.PerfilSabor perfil = producto.getPerfil();
            items.add(Pedido.Item.builder().productoId(producto.getId()).productoNombre(producto.getNombre())
                    .gramos(item.gramos()).molienda(item.molienda()).perfilTueste(perfil.getTueste())
                    .amargor(perfil.getAmargor()).acidez(perfil.getAcidez()).cuerpo(perfil.getCuerpo())
                    .cantidad(item.cantidad()).precioUnitario(redondear(subtotal / item.cantidad()))
                    .subtotal(redondear(subtotal)).costo(redondear(costo)).asignaciones(asignaciones).build());
        }
        return mongo.insert(Pedido.builder().id(pedidoId).numero(contadores.siguiente("PE")).fecha(fecha)
                .clienteId(cliente != null ? cliente.getId() : null)
                .clienteNombre(cliente != null ? cliente.getNombre() : null).sedeId(sede.getId())
                .sedeNombre(sede.getNombre()).canal(request.canal()).entrega(request.entrega())
                .direccionEntrega(direccion).estado(estado).temporada(temporada(fecha)).suscripcionId(suscripcionId)
                .pedidoOrigenId(pedidoOrigenId).items(items)
                .total(redondear(items.stream().mapToDouble(Pedido.Item::getSubtotal).sum()))
                .costoTotal(redondear(items.stream().mapToDouble(Pedido.Item::getCosto).sum()))
                .historial(new ArrayList<>(List.of(new Pedido.CambioEstado(estado, Instant.now())))).build());
    }

    public Pedido cambiarEstado(String id, EstadoPedido nuevo) {
        Pedido pedido = buscar(id);
        if (nuevo == EstadoPedido.CANCELADO) {
            throw new ReglaNegocioException("Para cancelar use POST /api/pedidos/{id}/cancelar");
        }
        if (!TRANSICIONES.getOrDefault(pedido.getEstado(), Set.of()).contains(nuevo)) {
            throw new ReglaNegocioException("Un pedido " + pedido.getEstado() + " no puede pasar a " + nuevo);
        }
        if (nuevo == EstadoPedido.DESPACHADO && pedido.getEntrega() != TipoEntrega.DOMICILIO) {
            throw new ReglaNegocioException("Solo se despachan los pedidos a domicilio");
        }
        return mongo.findAndModify(Query.query(Criteria.where("id").is(id).and("estado").is(pedido.getEstado())),
                new Update().set("estado", nuevo).push("historial", new Pedido.CambioEstado(nuevo, Instant.now())),
                FindAndModifyOptions.options().returnNew(true), Pedido.class);
    }

    /** Cancelar devuelve las bolsas a las mismas existencias de donde salieron. */
    @Transactional
    public Pedido cancelar(String id) {
        Pedido pedido = buscar(id);
        if (pedido.getEstado() != EstadoPedido.RESERVADO && pedido.getEstado() != EstadoPedido.PAGADO) {
            throw new ReglaNegocioException("Solo se cancela un pedido reservado o pagado");
        }
        for (Pedido.Item item : pedido.getItems()) {
            for (Pedido.Asignacion asignacion : item.getAsignaciones()) {
                inventarioService.reponer(asignacion.getExistenciaId(), asignacion.getCantidad(),
                        TipoMovimiento.CANCELACION, Colecciones.PEDIDOS, pedido.getId());
            }
        }
        pedido.setEstado(EstadoPedido.CANCELADO);
        pedido.getHistorial().add(new Pedido.CambioEstado(EstadoPedido.CANCELADO, Instant.now()));
        return mongo.save(pedido);
    }

    public List<Pedido> listar(String clienteId, String sedeId, EstadoPedido estado, Canal canal, LocalDate desde,
            LocalDate hasta) {
        Query query = new Query().with(Sort.by(Sort.Direction.DESC, "fecha", "numero"));
        if (clienteId != null) {
            query.addCriteria(Criteria.where("clienteId").is(oid("clienteId", clienteId)));
        }
        if (sedeId != null) {
            query.addCriteria(Criteria.where("sedeId").is(oid("sedeId", sedeId)));
        }
        if (estado != null) {
            query.addCriteria(Criteria.where("estado").is(estado));
        }
        if (canal != null) {
            query.addCriteria(Criteria.where("canal").is(canal));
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
        return mongo.find(query, Pedido.class);
    }

    public Pedido buscar(String id) {
        oid("pedidoId", id);
        Pedido pedido = mongo.findById(id, Pedido.class);
        if (pedido == null) {
            throw new RecursoNoEncontradoException("pedido", id);
        }
        return pedido;
    }

    public Temporada temporada(LocalDate fecha) {
        return propiedades.temporada().mesesAlta().contains(fecha.getMonthValue()) ? Temporada.ALTA : Temporada.BAJA;
    }
}
