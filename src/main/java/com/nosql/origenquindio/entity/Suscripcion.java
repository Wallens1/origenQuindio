package com.nosql.origenquindio.entity;

import com.nosql.origenquindio.config.Colecciones;
import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = Colecciones.SUSCRIPCIONES)
public class Suscripcion {

    @Id
    private String id;
    @Field(targetType = FieldType.OBJECT_ID)
    private String clienteId;
    private String clienteNombre;
    /** Producto fijo, o nulo si el cliente solo indicó una preferencia de origen. */
    @Field(targetType = FieldType.OBJECT_ID)
    private String productoId;
    private String preferenciaOrigen;
    private Integer gramos;
    private Molienda molienda;
    private Integer cantidad;
    private Frecuencia frecuencia;
    @Field(targetType = FieldType.OBJECT_ID)
    private String sedeId;
    private TipoEntrega entrega;
    private String direccion;
    private EstadoSuscripcion estado;
    private LocalDate proximoCiclo;
    private LocalDate pausadaHasta;
    /** Últimos ciclos generados; se guardan los 12 más recientes. */
    private List<Ciclo> ciclos;
    private Instant creadaEn;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Ciclo {
        private LocalDate fecha;
        @Field(targetType = FieldType.OBJECT_ID)
        private String pedidoId;
        private String resultado;
    }
}
