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

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = Colecciones.LOTES)
public class Lote {

    @Id
    private String id;
    private String codigo;
    private FincaResumen finca;
    private String variedad;
    private Proceso proceso;
    private LocalDate fechaCosecha;
    private Double pesoKg;
    private Double humedadGrano;
    private List<Etapa> etapas;
    private ResumenCatas resumenCatas;
    /** Lotes comprados por la tostadora: compra que los creó, proveedor, precio y puntaje de catación. */
    @Field(targetType = FieldType.OBJECT_ID)
    private String compraId;
    @Field(targetType = FieldType.OBJECT_ID)
    private String proveedorId;
    private Double precioKg;
    private Double puntajeCatacion;
    private Instant creadoEn;
}
