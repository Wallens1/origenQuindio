package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.dto.TuesteRequest;
import com.nosql.origenquindio.entity.*;
import com.nosql.origenquindio.exception.RecursoNoEncontradoException;
import com.nosql.origenquindio.exception.ReglaNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import static com.nosql.origenquindio.util.Bson.oid;
import static com.nosql.origenquindio.util.Bson.redondear;

/** Órdenes de tueste: transforman café verde en café tostado y calculan el costo real según la merma. */
@Service
@RequiredArgsConstructor
public class TuesteService {

    /** Rango de merma aceptado. En la práctica está entre 15 % y 20 %. */
    public static final double MERMA_MINIMA = 5;
    public static final double MERMA_MAXIMA = 30;

    private final MongoTemplate mongo;
    private final InventarioService inventarioService;
    private final UsuarioService usuarioService;
    private final ContadorService contadores;

    public OrdenTueste crear(TuesteRequest request) {
        Existencia verde = inventarioService.buscar(request.existenciaVerdeId());
        if (verde.getTipo() != TipoInventario.CAFE_VERDE || verde.getEstado() == EstadoExistencia.RETIRADO) {
            throw new ReglaNegocioException("La existencia indicada no es café verde disponible");
        }
        if (verde.getCantidad() < request.kgEntrada()) {
            throw new ReglaNegocioException("Solo hay " + verde.getCantidad() + " kg del lote "
                    + verde.getLoteCodigo());
        }
        Usuario tostador = usuarioService.buscar(request.tostadorId());
        if (tostador.getRol() != Rol.TOSTADOR && tostador.getRol() != Rol.ADMIN) {
            throw new ReglaNegocioException("El usuario " + tostador.getNombre() + " no es tostador");
        }
        return mongo.insert(OrdenTueste.builder().codigo(contadores.siguiente("TU"))
                .existenciaVerdeId(verde.getId()).loteId(verde.getLoteId()).loteCodigo(verde.getLoteCodigo())
                .fecha(request.fecha()).perfil(request.perfil()).tostadorId(tostador.getId())
                .tostadorNombre(tostador.getNombre()).kgEntrada(request.kgEntrada())
                .costoKgVerde(verde.getCostoUnitario()).estado(EstadoTueste.ABIERTA).build());
    }

    /** Al cerrar descuenta el verde, crea el tostado y calcula la merma, todo en una transacción. */
    @Transactional
    public OrdenTueste cerrar(String id, double kgSalida) {
        OrdenTueste orden = buscar(id);
        if (orden.getEstado() == EstadoTueste.CERRADA) {
            throw new ReglaNegocioException("La orden " + orden.getCodigo() + " ya está cerrada");
        }
        double merma = (1 - kgSalida / orden.getKgEntrada()) * 100;
        if (merma < MERMA_MINIMA || merma > MERMA_MAXIMA) {
            throw new ReglaNegocioException("La merma de %.1f %% está fuera del rango esperado (%.0f %% a %.0f %%)"
                    .formatted(merma, MERMA_MINIMA, MERMA_MAXIMA));
        }
        Existencia verde = inventarioService.buscar(orden.getExistenciaVerdeId());
        inventarioService.descontar(verde, orden.getKgEntrada(), TipoMovimiento.TUESTE_CONSUMO,
                Colecciones.TUESTES, orden.getId());
        double costoTostado = orden.getKgEntrada() * orden.getCostoKgVerde() / kgSalida;
        Existencia tostado = inventarioService.ingresar(Existencia.builder().tipo(TipoInventario.CAFE_TOSTADO)
                        .sedeId(verde.getSedeId()).sedeNombre(verde.getSedeNombre())
                        .descripcion("Café tostado %s, lote %s".formatted(
                                orden.getPerfil().name().toLowerCase(Locale.ROOT), orden.getLoteCodigo()))
                        .unidad("kg").cantidad(kgSalida).costoUnitario(redondear(costoTostado))
                        .fechaIngreso(orden.getFecha()).loteId(orden.getLoteId()).loteCodigo(orden.getLoteCodigo())
                        .tuesteId(orden.getId()).perfilTueste(orden.getPerfil()).fechaTueste(orden.getFecha())
                        .build(),
                TipoMovimiento.TUESTE_PRODUCCION, Colecciones.TUESTES, orden.getId());
        orden.setKgSalida(kgSalida);
        orden.setMermaPorcentaje(redondear(merma));
        orden.setCostoKgTostado(redondear(costoTostado));
        orden.setEstado(EstadoTueste.CERRADA);
        orden.setExistenciaTostadoId(tostado.getId());
        orden.setCerradaEn(Instant.now());
        return mongo.save(orden);
    }

    public List<OrdenTueste> listar(EstadoTueste estado, LocalDate desde, LocalDate hasta) {
        Query query = new Query().with(Sort.by(Sort.Direction.DESC, "fecha"));
        if (estado != null) {
            query.addCriteria(Criteria.where("estado").is(estado));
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
        return mongo.find(query, OrdenTueste.class);
    }

    public OrdenTueste buscar(String id) {
        oid("tuesteId", id);
        OrdenTueste orden = mongo.findById(id, OrdenTueste.class);
        if (orden == null) {
            throw new RecursoNoEncontradoException("orden de tueste", id);
        }
        return orden;
    }
}
