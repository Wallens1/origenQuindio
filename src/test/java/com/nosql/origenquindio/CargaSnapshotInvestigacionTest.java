package com.nosql.origenquindio;

import com.nosql.origenquindio.config.Colecciones;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.mongodb.uri=mongodb://localhost:27027/?directConnection=true",
                "spring.mongodb.database=origenquindio_snapshot_test"
        })
@ActiveProfiles("investigacion")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CargaSnapshotInvestigacionTest {

    private static final String TEST_DATABASE = "origenquindio_snapshot_test";

    @Autowired
    private MongoTemplate mongo;

    @Autowired
    @Qualifier("cargarSnapshot")
    private CommandLineRunner cargarSnapshot;

    @Test
    void importaElSnapshotYNoDuplicaAlEjecutarloDeNuevo() throws Exception {
        long documentosAntes = contarDocumentos();
        assertEquals(76880, documentosAntes);
        Document marcador = mongo.getCollection("cargas")
                .find(new Document("_id", "investigacion-snapshot-anonimizado-v1")).first();
        assertNotNull(marcador);
        assertEquals(76879L, marcador.getLong("documentos"));

        cargarSnapshot.run();

        assertEquals(documentosAntes, contarDocumentos());
    }

    @AfterAll
    void eliminarSoloLaBaseTemporalDeEstaPrueba() {
        if (!TEST_DATABASE.equals(mongo.getDb().getName())) {
            throw new IllegalStateException("La prueba se conectó a una base de datos inesperada.");
        }
        mongo.getDb().drop();
    }

    private long contarDocumentos() {
        return Arrays.stream(Colecciones.TODAS)
                .mapToLong(nombre -> mongo.getCollection(nombre).countDocuments())
                .sum()
                + mongo.getCollection("cargas").countDocuments();
    }
}
