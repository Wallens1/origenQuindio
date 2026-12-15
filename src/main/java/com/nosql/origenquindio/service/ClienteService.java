package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.dto.ClienteRequest;
import com.nosql.origenquindio.entity.Cliente;
import com.nosql.origenquindio.entity.Pedido;
import com.nosql.origenquindio.exception.ConflictoException;
import com.nosql.origenquindio.exception.RecursoNoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ClienteService {

    private final MongoTemplate mongo;
    private final ReferenciaService referencias;
    private final SedeService sedeService;

    public Cliente crear(ClienteRequest request) {
        Cliente cliente = new Cliente();
        cliente.setCreadoEn(Instant.now());
        return mongo.insert(aplicar(cliente, request));
    }

    public List<Cliente> listar(String municipio, String nombre) {
        Query query = new Query().with(Sort.by("nombre"));
        if (municipio != null) {
            query.addCriteria(Criteria.where("municipio").is(municipio));
        }
        if (nombre != null) {
            query.addCriteria(Criteria.where("nombre").regex(Pattern.quote(nombre), "i"));
        }
        return mongo.find(query, Cliente.class);
    }

    public Cliente buscar(String id) {
        referencias.exigirIdValido("clienteId", id);
        Cliente cliente = mongo.findById(id, Cliente.class);
        if (cliente == null) {
            throw new RecursoNoEncontradoException("cliente", id);
        }
        return cliente;
    }

    public List<Pedido> historial(String id) {
        buscar(id);
        return mongo.find(Query.query(Criteria.where("clienteId").is(new ObjectId(id)))
                .with(Sort.by(Sort.Direction.DESC, "fecha")), Pedido.class);
    }

    public Cliente actualizar(String id, ClienteRequest request) {
        return mongo.save(aplicar(buscar(id), request));
    }

    public void eliminar(String id) {
        Cliente cliente = buscar(id);
        if (referencias.hayReferencias(Colecciones.PEDIDOS, "clienteId", id)
                || referencias.hayReferencias(Colecciones.SUSCRIPCIONES, "clienteId", id)) {
            throw new ConflictoException("El cliente tiene pedidos o suscripciones");
        }
        mongo.remove(cliente);
    }

    private Cliente aplicar(Cliente cliente, ClienteRequest request) {
        if (request.tiendaHabitualId() != null) {
            sedeService.buscar(request.tiendaHabitualId());
        }
        cliente.setNombre(request.nombre());
        cliente.setDocumento(request.documento().trim());
        cliente.setFechaNacimiento(request.fechaNacimiento());
        cliente.setMunicipio(request.municipio());
        cliente.setTelefono(request.telefono());
        cliente.setEmail(request.email());
        cliente.setDireccion(request.direccion());
        cliente.setTiendaHabitualId(request.tiendaHabitualId());
        return cliente;
    }
}
