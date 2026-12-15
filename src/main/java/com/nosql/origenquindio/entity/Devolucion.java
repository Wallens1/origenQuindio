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
@Document(collection = Colecciones.DEVOLUCIONES)
public class Devolucion {

    @Id
    private String id;
    @Field(targetType = FieldType.OBJECT_ID)
    private String pedidoId;
    private String pedidoNumero;
    @Field(targetType = FieldType.OBJECT_ID)
    private String sedeId;
    private String sedeNombre;
    private LocalDate fecha;
    private MotivoDevolucion motivo;
    private Resolucion resolucion;
    private List<Item> items;
    private boolean reingresaInventario;
    private Double montoReembolso;
    @Field(targetType = FieldType.OBJECT_ID)
    private String pedidoReemplazoId;
    private String observaciones;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        @Field(targetType = FieldType.OBJECT_ID)
        private String productoId;
        private String productoNombre;
        private Integer gramos;
        private Molienda molienda;
        private Integer cantidad;
        private Double valor;
    }
}
