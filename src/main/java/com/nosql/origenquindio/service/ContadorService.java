package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/** Consecutivos legibles para facturas, lotes, tuestes, empaques y pedidos. */
@Service
@RequiredArgsConstructor
public class ContadorService {

    private final MongoTemplate mongo;

    public String siguiente(String serie) {
        Document contador = mongo.findAndModify(Query.query(Criteria.where("_id").is(serie)),
                new Update().inc("valor", 1L), FindAndModifyOptions.options().upsert(true).returnNew(true),
                Document.class, Colecciones.CONTADORES);
        return "%s-%04d".formatted(serie, ((Number) contador.get("valor")).longValue());
    }
}
