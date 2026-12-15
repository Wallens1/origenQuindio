package com.nosql.origenquindio.config;

import org.bson.Document;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.CompoundIndexDefinition;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexType;
import org.springframework.data.mongodb.core.index.GeospatialIndex;
import org.springframework.data.mongodb.core.index.Index;

@Configuration
public class MongoIndexConfig {

    @Bean
    @Order(0)
    public CommandLineRunner crearIndices(MongoTemplate mongo) {
        return args -> {
            // Las colecciones se crean antes para que las transacciones no tengan que crearlas.
            for (String coleccion : Colecciones.TODAS) {
                if (!mongo.collectionExists(coleccion)) {
                    mongo.createCollection(coleccion);
                }
            }
            mongo.indexOps(Colecciones.USUARIOS).createIndex(new Index().on("email", Direction.ASC).unique());

            mongo.indexOps(Colecciones.FINCAS).createIndex(new Index().on("productorId", Direction.ASC));
            mongo.indexOps(Colecciones.FINCAS).createIndex(new Index().on("municipio", Direction.ASC));
            mongo.indexOps(Colecciones.FINCAS).createIndex(
                    new GeospatialIndex("ubicacion").typed(GeoSpatialIndexType.GEO_2DSPHERE));

            mongo.indexOps(Colecciones.LOTES).createIndex(new Index().on("codigo", Direction.ASC).unique());
            mongo.indexOps(Colecciones.LOTES).createIndex(compuesto("finca.fincaId", 1, "fechaCosecha", -1));
            mongo.indexOps(Colecciones.LOTES).createIndex(compuesto("variedad", 1, "proceso", 1));
            mongo.indexOps(Colecciones.LOTES).createIndex(new Index().on("proveedorId", Direction.ASC));

            mongo.indexOps(Colecciones.CATAS).createIndex(compuesto("loteId", 1, "fecha", -1));
            mongo.indexOps(Colecciones.CATAS).createIndex(new Index().on("catadorId", Direction.ASC));

            mongo.indexOps(Colecciones.REGISTROS_CLIMA).createIndex(
                    new Index().on("fincaId", Direction.ASC).on("fecha", Direction.DESC).unique());

            mongo.indexOps(Colecciones.SEDES).createIndex(new Index().on("tipo", Direction.ASC));
            mongo.indexOps(Colecciones.PROVEEDORES).createIndex(compuesto("tipo", 1, "municipio", 1));

            mongo.indexOps(Colecciones.COMPRAS).createIndex(new Index().on("numeroFactura", Direction.ASC).unique());
            mongo.indexOps(Colecciones.COMPRAS).createIndex(compuesto("proveedorId", 1, "fecha", -1));
            mongo.indexOps(Colecciones.COMPRAS).createIndex(compuesto("pagada", 1, "fechaVencimiento", 1));

            // Asignación por antigüedad: existencias de una presentación en una sede, ordenadas por tueste.
            mongo.indexOps(Colecciones.INVENTARIO).createIndex(compuesto("tipo", 1, "sedeId", 1, "productoId", 1,
                    "gramos", 1, "molienda", 1, "fechaTueste", 1));
            mongo.indexOps(Colecciones.INVENTARIO).createIndex(compuesto("tipo", 1, "estado", 1, "fechaTueste", 1));
            mongo.indexOps(Colecciones.INVENTARIO).createIndex(compuesto("empaqueId", 1, "sedeId", 1));
            mongo.indexOps(Colecciones.INVENTARIO).createIndex(compuesto("tipo", 1, "sedeId", 1, "insumoCodigo", 1));

            mongo.indexOps(Colecciones.MOVIMIENTOS).createIndex(compuesto("existenciaId", 1, "fecha", -1));
            mongo.indexOps(Colecciones.MOVIMIENTOS).createIndex(compuesto("productoId", 1, "fecha", -1));
            mongo.indexOps(Colecciones.MOVIMIENTOS).createIndex(compuesto("sedeId", 1, "fecha", -1));

            mongo.indexOps(Colecciones.TUESTES).createIndex(new Index().on("codigo", Direction.ASC).unique());
            mongo.indexOps(Colecciones.TUESTES).createIndex(compuesto("estado", 1, "fecha", -1));

            mongo.indexOps(Colecciones.EMPAQUES).createIndex(new Index().on("codigo", Direction.ASC).unique());
            mongo.indexOps(Colecciones.EMPAQUES).createIndex(compuesto("productoId", 1, "fecha", -1));

            mongo.indexOps(Colecciones.CLIENTES).createIndex(new Index().on("documento", Direction.ASC).unique());

            mongo.indexOps(Colecciones.PEDIDOS).createIndex(new Index().on("numero", Direction.ASC).unique());
            mongo.indexOps(Colecciones.PEDIDOS).createIndex(compuesto("estado", 1, "fecha", -1));
            mongo.indexOps(Colecciones.PEDIDOS).createIndex(compuesto("clienteId", 1, "fecha", -1));
            mongo.indexOps(Colecciones.PEDIDOS).createIndex(compuesto("suscripcionId", 1, "estado", 1));

            mongo.indexOps(Colecciones.SUSCRIPCIONES).createIndex(compuesto("estado", 1, "proximoCiclo", 1));
            mongo.indexOps(Colecciones.SUSCRIPCIONES).createIndex(new Index().on("clienteId", Direction.ASC));

            mongo.indexOps(Colecciones.DEVOLUCIONES).createIndex(compuesto("pedidoId", 1));
            mongo.indexOps(Colecciones.DEVOLUCIONES).createIndex(compuesto("fecha", -1));
            mongo.indexOps(Colecciones.BAJAS).createIndex(compuesto("fecha", -1, "motivo", 1));
        };
    }

    private static CompoundIndexDefinition compuesto(Object... campos) {
        Document claves = new Document();
        for (int i = 0; i < campos.length; i += 2) {
            claves.append((String) campos[i], campos[i + 1]);
        }
        return new CompoundIndexDefinition(claves);
    }
}
