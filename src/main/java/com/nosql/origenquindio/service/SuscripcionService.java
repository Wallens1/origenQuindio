package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.OrigenProperties;
import com.nosql.origenquindio.dto.ItemPedidoRequest;
import com.nosql.origenquindio.dto.PedidoRequest;
import com.nosql.origenquindio.dto.SuscripcionRequest;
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
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

import static com.nosql.origenquindio.util.Bson.oid;

/**
 * Suscripciones mensuales. Cada día se generan los pedidos de los ciclos que vencen en los próximos días y se
 * reserva el stock con anticipación.
 */
@Service
@RequiredArgsConstructor
public class SuscripcionService {

    private static final int CICLOS_GUARDADOS = 12;

    private final MongoTemplate mongo;
    private final ClienteService clienteService;
    private final ProductoService productoService;
    private final SedeService sedeService;
    private final PedidoService pedidoService;
    private final InventarioService inventarioService;
    private final TransactionTemplate transacciones;
    private final OrigenProperties propiedades;

    public Suscripcion crear(SuscripcionRequest request) {
        Cliente cliente = clienteService.buscar(request.clienteId());
        if (request.productoId() != null) {
            productoService.presentacion(productoService.buscar(request.productoId()), request.gramos(),
                    request.molienda());
        } else if (!ProductoService.GRAMOS_VALIDOS.contains(request.gramos())) {
            throw new ReglaNegocioException("Las presentaciones son de 250 g, 500 g o 1000 g");
        }
        Sede sede = sedeService.buscar(request.sedeId());
        if (sede.getTipo() == TipoSede.PLANTA) {
            throw new ReglaNegocioException("La suscripción se despacha desde una tienda o desde la sede en línea");
        }
        String direccion = request.direccion() != null ? request.direccion() : cliente.getDireccion();
        if (request.entrega() == TipoEntrega.DOMICILIO && (direccion == null || direccion.isBlank())) {
            throw new ReglaNegocioException("La entrega a domicilio necesita una dirección");
        }
        return mongo.insert(Suscripcion.builder().clienteId(cliente.getId()).clienteNombre(cliente.getNombre())
                .productoId(request.productoId()).preferenciaOrigen(request.preferenciaOrigen())
                .gramos(request.gramos()).molienda(request.molienda()).cantidad(request.cantidad())
                .frecuencia(request.frecuencia()).sedeId(sede.getId()).entrega(request.entrega()).direccion(direccion)
                .estado(EstadoSuscripcion.ACTIVA)
                .proximoCiclo(request.inicio() != null ? request.inicio() : LocalDate.now())
                .ciclos(new ArrayList<>()).creadaEn(Instant.now()).build());
    }

    public List<Suscripcion> listar(String clienteId, EstadoSuscripcion estado) {
        Query query = new Query().with(Sort.by("proximoCiclo"));
        if (clienteId != null) {
            query.addCriteria(Criteria.where("clienteId").is(oid("clienteId", clienteId)));
        }
        if (estado != null) {
            query.addCriteria(Criteria.where("estado").is(estado));
        }
        return mongo.find(query, Suscripcion.class);
    }

    public Suscripcion buscar(String id) {
        oid("suscripcionId", id);
        Suscripcion suscripcion = mongo.findById(id, Suscripcion.class);
        if (suscripcion == null) {
            throw new RecursoNoEncontradoException("suscripción", id);
        }
        return suscripcion;
    }

    public Suscripcion pausar(String id, LocalDate hasta) {
        Suscripcion suscripcion = buscar(id);
        if (suscripcion.getEstado() != EstadoSuscripcion.ACTIVA) {
            throw new ReglaNegocioException("Solo se pausa una suscripción activa");
        }
        suscripcion.setEstado(EstadoSuscripcion.PAUSADA);
        suscripcion.setPausadaHasta(hasta);
        return mongo.save(suscripcion);
    }

    public Suscripcion reanudar(String id) {
        Suscripcion suscripcion = buscar(id);
        if (suscripcion.getEstado() != EstadoSuscripcion.PAUSADA) {
            throw new ReglaNegocioException("La suscripción no está pausada");
        }
        suscripcion.setEstado(EstadoSuscripcion.ACTIVA);
        suscripcion.setPausadaHasta(null);
        if (suscripcion.getProximoCiclo().isBefore(LocalDate.now())) {
            suscripcion.setProximoCiclo(LocalDate.now());
        }
        return mongo.save(suscripcion);
    }

    /** Cancela la suscripción y libera el stock de los pedidos que seguían reservados. */
    public Suscripcion cancelar(String id) {
        Suscripcion suscripcion = buscar(id);
        if (suscripcion.getEstado() == EstadoSuscripcion.CANCELADA) {
            throw new ReglaNegocioException("La suscripción ya está cancelada");
        }
        mongo.find(Query.query(Criteria.where("suscripcionId").is(new ObjectId(id))
                .and("estado").is(EstadoPedido.RESERVADO)), Pedido.class)
                .forEach(pedido -> pedidoService.cancelar(pedido.getId()));
        suscripcion.setEstado(EstadoSuscripcion.CANCELADA);
        return mongo.save(suscripcion);
    }

    /** Genera los pedidos reservados de los ciclos que vencen hasta fecha + días de anticipación. */
    public Map<String, Object> generar(LocalDate fecha) {
        int reactivadas = (int) mongo.updateMulti(Query.query(Criteria.where("estado").is(EstadoSuscripcion.PAUSADA)
                        .and("pausadaHasta").lte(fecha)),
                new Update().set("estado", EstadoSuscripcion.ACTIVA).unset("pausadaHasta"), Suscripcion.class)
                .getModifiedCount();
        LocalDate limite = fecha.plusDays(propiedades.suscripciones().diasAnticipacion());
        List<Suscripcion> pendientes = mongo.find(Query.query(Criteria.where("estado").is(EstadoSuscripcion.ACTIVA)
                .and("proximoCiclo").lte(limite)), Suscripcion.class);
        List<String> generados = new ArrayList<>();
        List<String> sinStock = new ArrayList<>();
        for (Suscripcion suscripcion : pendientes) {
            LocalDate ciclo = suscripcion.getProximoCiclo();
            try {
                Producto producto = elegirProducto(suscripcion);
                PedidoRequest pedido = new PedidoRequest(suscripcion.getClienteId(), suscripcion.getSedeId(),
                        Canal.SUSCRIPCION, suscripcion.getEntrega(), suscripcion.getDireccion(), fecha,
                        List.of(new ItemPedidoRequest(producto.getId(), suscripcion.getGramos(),
                                suscripcion.getMolienda(), suscripcion.getCantidad())));
                Pedido creado = transacciones.execute(estado -> pedidoService.registrar(pedido,
                        EstadoPedido.RESERVADO, suscripcion.getId(), null, false));
                registrarCiclo(suscripcion, new Suscripcion.Ciclo(ciclo, creado.getId(), "GENERADO " + creado.getNumero()),
                        suscripcion.getFrecuencia().siguiente(ciclo));
                generados.add(creado.getNumero());
            } catch (ReglaNegocioException e) {
                // Sin stock no avanza el ciclo: se vuelve a intentar en la siguiente revisión.
                registrarCiclo(suscripcion, new Suscripcion.Ciclo(ciclo, null, "SIN STOCK: " + e.getMessage()),
                        ciclo);
                sinStock.add(suscripcion.getClienteNombre());
            }
        }
        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("fecha", fecha);
        resumen.put("reactivadas", reactivadas);
        resumen.put("pedidosGenerados", generados);
        resumen.put("sinStock", sinStock);
        return resumen;
    }

    /** Producto fijo, o el primero con stock cuyo nombre u origen coincide con la preferencia del cliente. */
    private Producto elegirProducto(Suscripcion suscripcion) {
        if (suscripcion.getProductoId() != null) {
            return productoService.buscar(suscripcion.getProductoId());
        }
        String preferencia = Optional.ofNullable(suscripcion.getPreferenciaOrigen()).orElse("")
                .toLowerCase(Locale.ROOT);
        List<Producto> candidatos = productoService.listar(true).stream()
                .filter(p -> p.presentacion(suscripcion.getGramos(), suscripcion.getMolienda()) != null)
                .filter(p -> inventarioService.disponible(suscripcion.getSedeId(), p.getId(), suscripcion.getGramos(),
                        suscripcion.getMolienda()) >= suscripcion.getCantidad())
                .toList();
        return candidatos.stream()
                .filter(p -> (p.getNombre() + " " + p.getOrigen()).toLowerCase(Locale.ROOT).contains(preferencia))
                .findFirst()
                .or(() -> candidatos.stream().findFirst())
                .orElseThrow(() -> new ReglaNegocioException("No hay café en " + suscripcion.getGramos() + " g "
                        + suscripcion.getMolienda() + " con stock para la suscripción"));
    }

    private void registrarCiclo(Suscripcion suscripcion, Suscripcion.Ciclo ciclo, LocalDate proximo) {
        mongo.updateFirst(Query.query(Criteria.where("id").is(suscripcion.getId())),
                new Update().push("ciclos").slice(-CICLOS_GUARDADOS).each(ciclo).set("proximoCiclo", proximo),
                Suscripcion.class);
    }
}
