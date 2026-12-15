package com.nosql.origenquindio.config;

import com.mongodb.client.MongoCollection;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

@Configuration
@Profile("investigacion")
public class CargaSnapshotInvestigacion {

    private static final Logger log = LoggerFactory.getLogger(CargaSnapshotInvestigacion.class);
    private static final String MANIFEST = "data/investigacion/manifest.tsv";
    private static final String COLECCION_CARGAS = "cargas";
    private static final String MARCADOR = "investigacion-snapshot-anonimizado-v1";
    private static final int TAMANO_LOTE = 500;
    private static final Pattern NOMBRE_COLECCION = Pattern.compile("[a-z_]+");

    @Bean
    @Order(1)
    public CommandLineRunner cargarSnapshot(MongoTemplate mongo) {
        return args -> {
            List<ColeccionSnapshot> colecciones = leerManifest();
            if (marcadorExiste(mongo)) {
                log.info("El snapshot de investigación ya fue cargado; no se realizarán cambios.");
                return;
            }
            if (!baseVacia(mongo)) {
                log.warn("No se cargó el snapshot: la base de datos ya contiene documentos.");
                return;
            }

            long total = 0;
            for (ColeccionSnapshot coleccion : colecciones) {
                total += importarColeccion(mongo, coleccion);
            }

            mongo.getCollection(COLECCION_CARGAS).insertOne(new Document("_id", MARCADOR)
                    .append("origen", "snapshot-anonimizado")
                    .append("colecciones", colecciones.size())
                    .append("documentos", total)
                    .append("cargadoEn", Date.from(Instant.now())));
            log.info("Snapshot de investigación cargado: {} colecciones, {} documentos.", colecciones.size(), total);
        };
    }

    private List<ColeccionSnapshot> leerManifest() throws IOException {
        List<ColeccionSnapshot> colecciones = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource(MANIFEST).getInputStream(), StandardCharsets.UTF_8))) {
            String linea;
            int numeroLinea = 0;
            while ((linea = reader.readLine()) != null) {
                numeroLinea++;
                String[] columnas = linea.split("\\t", -1);
                if (columnas.length != 2 || !NOMBRE_COLECCION.matcher(columnas[0]).matches()) {
                    throw new IllegalStateException("Entrada inválida en manifest.tsv, línea " + numeroLinea);
                }
                long documentos;
                try {
                    documentos = Long.parseLong(columnas[1]);
                } catch (NumberFormatException e) {
                    throw new IllegalStateException("Conteo inválido en manifest.tsv, línea " + numeroLinea, e);
                }
                if (documentos < 0) {
                    throw new IllegalStateException("Conteo negativo en manifest.tsv, línea " + numeroLinea);
                }
                colecciones.add(new ColeccionSnapshot(columnas[0], documentos));
            }
        }
        if (colecciones.isEmpty()) {
            throw new IllegalStateException("El manifest del snapshot está vacío.");
        }
        return colecciones;
    }

    private boolean marcadorExiste(MongoTemplate mongo) {
        return mongo.getCollection(COLECCION_CARGAS).find(new Document("_id", MARCADOR)).first() != null;
    }

    private boolean baseVacia(MongoTemplate mongo) {
        for (String nombre : mongo.getDb().listCollectionNames()) {
            if (mongo.getCollection(nombre).countDocuments() > 0) {
                return false;
            }
        }
        return true;
    }

    private long importarColeccion(MongoTemplate mongo, ColeccionSnapshot coleccion) throws IOException {
        MongoCollection<Document> destino = mongo.getCollection(coleccion.nombre());
        List<Document> lote = new ArrayList<>(TAMANO_LOTE);
        long importados = 0;
        String recurso = "data/investigacion/" + coleccion.nombre() + ".jsonl.gz";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(new ClassPathResource(recurso).getInputStream()), StandardCharsets.UTF_8))) {
            String linea;
            while ((linea = reader.readLine()) != null) {
                lote.add(Document.parse(linea));
                if (lote.size() == TAMANO_LOTE) {
                    destino.insertMany(lote);
                    importados += lote.size();
                    lote.clear();
                }
            }
        }
        if (!lote.isEmpty()) {
            destino.insertMany(lote);
            importados += lote.size();
        }
        if (importados != coleccion.documentosEsperados()) {
            throw new IllegalStateException("Conteo inesperado al cargar la colección " + coleccion.nombre()
                    + ": se esperaban " + coleccion.documentosEsperados() + " y se leyeron " + importados);
        }
        return importados;
    }

    private record ColeccionSnapshot(String nombre, long documentosEsperados) {
    }
}
