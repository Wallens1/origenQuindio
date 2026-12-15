package com.nosql.origenquindio.util;

import com.nosql.origenquindio.exception.ReglaNegocioException;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

/** Utilidades para consultas y agregaciones escritas directamente en BSON. */
public final class Bson {

    private Bson() {
    }

    public static ObjectId oid(String campo, String id) {
        if (id == null || !ObjectId.isValid(id)) {
            throw new ReglaNegocioException(campo + " no es un ObjectId válido");
        }
        return new ObjectId(id);
    }

    public static Date fecha(LocalDate fecha) {
        return Date.from(fecha.atStartOfDay(ZoneOffset.UTC).toInstant());
    }

    public static Document doc(Object... pares) {
        Document d = new Document();
        for (int i = 0; i < pares.length; i += 2) {
            d.append((String) pares[i], pares[i + 1]);
        }
        return d;
    }

    /** Convierte ObjectId y fechas a texto para que la respuesta JSON quede legible. */
    public static Object limpiar(Object valor) {
        if (valor instanceof ObjectId id) {
            return id.toHexString();
        }
        if (valor instanceof Date d) {
            return d.toInstant().atZone(ZoneOffset.UTC).toLocalDate().toString();
        }
        if (valor instanceof Map<?, ?> mapa) {
            Map<String, Object> copia = new LinkedHashMap<>();
            mapa.forEach((k, v) -> copia.put(String.valueOf(k), limpiar(v)));
            return copia;
        }
        if (valor instanceof Collection<?> lista) {
            return lista.stream().map(Bson::limpiar).toList();
        }
        if (valor instanceof Double d) {
            return Math.round(d * 100.0) / 100.0;
        }
        return valor;
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> limpiar(List<Document> documentos) {
        return documentos.stream().map(d -> (Map<String, Object>) limpiar(d)).toList();
    }

    public static double redondear(double valor) {
        return Math.round(valor * 100.0) / 100.0;
    }
}
