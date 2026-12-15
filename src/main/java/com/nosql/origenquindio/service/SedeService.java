package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.dto.SedeRequest;
import com.nosql.origenquindio.entity.Sede;
import com.nosql.origenquindio.entity.TipoSede;
import com.nosql.origenquindio.exception.ConflictoException;
import com.nosql.origenquindio.exception.RecursoNoEncontradoException;
import com.nosql.origenquindio.exception.ReglaNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SedeService {

    private final MongoTemplate mongo;
    private final ReferenciaService referencias;

    public Sede crear(SedeRequest request) {
        if (request.tipo() == TipoSede.PLANTA && mongo.exists(porTipo(TipoSede.PLANTA), Sede.class)) {
            throw new ConflictoException("Ya hay una planta registrada");
        }
        Sede sede = new Sede();
        sede.setCreadoEn(Instant.now());
        return mongo.insert(aplicar(sede, request));
    }

    public List<Sede> listar(TipoSede tipo) {
        Query query = tipo == null ? new Query() : porTipo(tipo);
        return mongo.find(query.with(Sort.by("tipo", "nombre")), Sede.class);
    }

    public Sede buscar(String id) {
        referencias.exigirIdValido("sedeId", id);
        Sede sede = mongo.findById(id, Sede.class);
        if (sede == null) {
            throw new RecursoNoEncontradoException("sede", id);
        }
        return sede;
    }

    /** Las compras, el tueste y el empaque se hacen en la planta de Armenia. */
    public Sede planta() {
        Sede planta = mongo.findOne(porTipo(TipoSede.PLANTA), Sede.class);
        if (planta == null) {
            throw new ReglaNegocioException("Primero se debe registrar la planta");
        }
        return planta;
    }

    public Sede actualizar(String id, SedeRequest request) {
        Sede sede = buscar(id);
        if (sede.getTipo() != request.tipo()) {
            throw new ReglaNegocioException("El tipo de una sede no se puede cambiar");
        }
        return mongo.save(aplicar(sede, request));
    }

    public void eliminar(String id) {
        Sede sede = buscar(id);
        if (referencias.hayReferencias(Colecciones.INVENTARIO, "sedeId", id)
                || referencias.hayReferencias(Colecciones.PEDIDOS, "sedeId", id)) {
            throw new ConflictoException("La sede tiene inventario o pedidos registrados");
        }
        mongo.remove(sede);
    }

    private Sede aplicar(Sede sede, SedeRequest request) {
        sede.setNombre(request.nombre());
        sede.setTipo(request.tipo());
        sede.setMunicipio(request.municipio());
        sede.setDireccion(request.direccion());
        sede.setTuristica(Boolean.TRUE.equals(request.turistica()));
        return sede;
    }

    private Query porTipo(TipoSede tipo) {
        return Query.query(Criteria.where("tipo").is(tipo));
    }
}
