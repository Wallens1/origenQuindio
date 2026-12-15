package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.dto.ProveedorRequest;
import com.nosql.origenquindio.entity.Proveedor;
import com.nosql.origenquindio.entity.TipoProveedor;
import com.nosql.origenquindio.exception.ConflictoException;
import com.nosql.origenquindio.exception.RecursoNoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ProveedorService {

    private final MongoTemplate mongo;
    private final ReferenciaService referencias;
    private final FincaService fincaService;

    public Proveedor crear(ProveedorRequest request) {
        Proveedor proveedor = new Proveedor();
        proveedor.setCreadoEn(Instant.now());
        return mongo.insert(aplicar(proveedor, request));
    }

    public List<Proveedor> listar(TipoProveedor tipo, String municipio) {
        Query query = new Query().with(Sort.by("nombre"));
        if (tipo != null) {
            query.addCriteria(Criteria.where("tipo").is(tipo));
        }
        if (municipio != null) {
            query.addCriteria(Criteria.where("municipio").is(municipio));
        }
        return mongo.find(query, Proveedor.class);
    }

    public Proveedor buscar(String id) {
        referencias.exigirIdValido("proveedorId", id);
        Proveedor proveedor = mongo.findById(id, Proveedor.class);
        if (proveedor == null) {
            throw new RecursoNoEncontradoException("proveedor", id);
        }
        return proveedor;
    }

    public Proveedor actualizar(String id, ProveedorRequest request) {
        return mongo.save(aplicar(buscar(id), request));
    }

    public void eliminar(String id) {
        Proveedor proveedor = buscar(id);
        if (referencias.hayReferencias(Colecciones.COMPRAS, "proveedorId", id)) {
            throw new ConflictoException("El proveedor tiene compras registradas");
        }
        mongo.remove(proveedor);
    }

    private Proveedor aplicar(Proveedor proveedor, ProveedorRequest request) {
        if (request.fincaId() != null) {
            referencias.exigirIdValido("fincaId", request.fincaId());
            fincaService.buscar(request.fincaId());
        }
        proveedor.setTipo(request.tipo());
        proveedor.setNombre(request.nombre());
        proveedor.setNit(request.nit());
        proveedor.setContacto(new Proveedor.Contacto(request.contactoNombre(), request.telefono(), request.email()));
        proveedor.setMunicipio(request.municipio());
        proveedor.setVereda(request.vereda());
        proveedor.setFincaId(request.fincaId());
        proveedor.setProductor(request.productor());
        proveedor.setAltitudMsnm(request.altitudMsnm());
        proveedor.setVariedades(request.variedades() == null ? List.of() : request.variedades());
        proveedor.setProcesos(request.procesos() == null ? List.of() : request.procesos());
        proveedor.setCertificaciones(request.certificaciones() == null ? List.of() : request.certificaciones());
        proveedor.setProductos(request.productos() == null ? List.of() : request.productos().stream()
                .map(p -> new Proveedor.ProductoOfrecido(p.codigo().trim().toUpperCase(Locale.ROOT), p.nombre(),
                        p.unidad(), p.precio()))
                .toList());
        proveedor.setTerminosEntrega(request.terminosEntrega());
        proveedor.setCondicionesPago(request.condicionesPago());
        proveedor.setDiasCredito(request.diasCredito() == null ? 0 : request.diasCredito());
        return proveedor;
    }
}
