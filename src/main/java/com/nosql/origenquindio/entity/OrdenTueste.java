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
@Document(collection = Colecciones.TUESTES)
public class OrdenTueste {

    @Id
    private String id;
    private String codigo;
    @Field(targetType = FieldType.OBJECT_ID)
    private String existenciaVerdeId;
    @Field(targetType = FieldType.OBJECT_ID)
    private String loteId;
    private String loteCodigo;
    private LocalDate fecha;
    private PerfilTueste perfil;
    @Field(targetType = FieldType.OBJECT_ID)
    private String tostadorId;
    private String tostadorNombre;
    private Double kgEntrada;
    private Double kgSalida;
    private Double mermaPorcentaje;
    private Double costoKgVerde;
    private Double costoKgTostado;
    private EstadoTueste estado;
    @Field(targetType = FieldType.OBJECT_ID)
    private String existenciaTostadoId;
    private Instant cerradaEn;
}
