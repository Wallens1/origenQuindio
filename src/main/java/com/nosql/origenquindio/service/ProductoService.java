package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.dto.PresentacionRequest;
import com.nosql.origenquindio.dto.ProductoRequest;
import com.nosql.origenquindio.entity.Molienda;
import com.nosql.origenquindio.entity.Producto;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Catálogo de cafés que se venden, con su perfil de sabor y sus presentaciones. */
@Service
@RequiredArgsConstructor
public class ProductoService {

    public static final Set<Integer> GRAMOS_VALIDOS = Set.of(250, 500, 1000);

    private final MongoTemplate mongo;
    private final ReferenciaService referencias;

    public Producto crear(ProductoRequest request) {
        Producto producto = new Producto();
        producto.setCreadoEn(Instant.now());
        return mongo.insert(aplicar(producto, request));
    }

    public List<Producto> listar(Boolean activo) {
        Query query = new Query().with(Sort.by("nombre"));
        if (activo != null) {
            query.addCriteria(Criteria.where("activo").is(activo));
        }
        return mongo.find(query, Producto.class);
    }

    public Producto buscar(String id) {
        referencias.exigirIdValido("productoId", id);
        Producto producto = mongo.findById(id, Producto.class);
        if (producto == null) {
            throw new RecursoNoEncontradoException("producto", id);
        }
        return producto;
    }

    public Producto.Presentacion presentacion(Producto producto, int gramos, Molienda molienda) {
        Producto.Presentacion presentacion = producto.presentacion(gramos, molienda);
        if (presentacion == null) {
            throw new ReglaNegocioException(producto.getNombre() + " no se vende en " + gramos + " g " + molienda);
        }
        return presentacion;
    }

    public Producto actualizar(String id, ProductoRequest request) {
        return mongo.save(aplicar(buscar(id), request));
    }

    public void eliminar(String id) {
        Producto producto = buscar(id);
        if (referencias.hayReferencias(Colecciones.INVENTARIO, "productoId", id)
                || referencias.hayReferencias(Colecciones.PEDIDOS, "items.productoId", id)) {
            throw new ConflictoException("El producto tiene inventario o ventas; se puede desactivar");
        }
        mongo.remove(producto);
    }

    private Producto aplicar(Producto producto, ProductoRequest request) {
        Set<String> vistas = new HashSet<>();
        for (PresentacionRequest p : request.presentaciones()) {
            if (!GRAMOS_VALIDOS.contains(p.gramos())) {
                throw new ReglaNegocioException("Las presentaciones son de 250 g, 500 g o 1000 g");
            }
            if (!vistas.add(p.gramos() + "-" + p.molienda())) {
                throw new ReglaNegocioException("La presentación " + p.gramos() + " g " + p.molienda()
                        + " está repetida");
            }
        }
        var perfil = request.perfil();
        producto.setNombre(request.nombre());
        producto.setOrigen(request.origen());
        producto.setDescripcion(request.descripcion());
        producto.setPerfil(new Producto.PerfilSabor(perfil.tueste(), perfil.amargor(), perfil.acidez(),
                perfil.cuerpo(), perfil.notas() == null ? List.of() : perfil.notas()));
        producto.setPresentaciones(request.presentaciones().stream()
                .map(p -> new Producto.Presentacion(p.gramos(), p.molienda(), p.precio(), p.stockMinimo()))
                .toList());
        producto.setActivo(request.activo() == null || request.activo());
        return producto;
    }
}
