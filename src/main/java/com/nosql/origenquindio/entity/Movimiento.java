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
@Document(collection = Colecciones.MOVIMIENTOS)
public class Movimiento {

    @Id
    private String id;
    private Instant fecha;
    private TipoMovimiento tipo;
    @Field(targetType = FieldType.OBJECT_ID)
    private String existenciaId;
    private TipoInventario tipoInventario;
    @Field(targetType = FieldType.OBJECT_ID)
    private String sedeId;
    @Field(targetType = FieldType.OBJECT_ID)
    private String productoId;
    private String descripcion;
    /** Positiva si entra al inventario, negativa si sale. */
    private Double cantidad;
    private Double costoUnitario;
    private String referenciaColeccion;
    private String referenciaId;
}
