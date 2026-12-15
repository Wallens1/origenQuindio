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
@Document(collection = Colecciones.BAJAS)
public class Baja {

    @Id
    private String id;
    private LocalDate fecha;
    @Field(targetType = FieldType.OBJECT_ID)
    private String existenciaId;
    private TipoInventario tipoInventario;
    @Field(targetType = FieldType.OBJECT_ID)
    private String sedeId;
    @Field(targetType = FieldType.OBJECT_ID)
    private String productoId;
    private String descripcion;
    private Double cantidad;
    private Double costoUnitario;
    private Double costoTotal;
    private MotivoBaja motivo;
    private DestinoBaja destino;
    private String referenciaId;
}
