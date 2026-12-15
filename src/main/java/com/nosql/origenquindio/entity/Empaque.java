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
@Document(collection = Colecciones.EMPAQUES)
public class Empaque {

    @Id
    private String id;
    private String codigo;
    private LocalDate fecha;
    @Field(targetType = FieldType.OBJECT_ID)
    private String tuesteId;
    private String tuesteCodigo;
    @Field(targetType = FieldType.OBJECT_ID)
    private String productoId;
    private String productoNombre;
    private Integer gramos;
    private Molienda molienda;
    private Integer cantidadBolsas;
    private Double kgUsados;
    private Double costoKgTostado;
    private List<InsumoUsado> insumos;
    private Double costoUnitarioBolsa;
    private String primeraBolsa;
    private String ultimaBolsa;
    @Field(targetType = FieldType.OBJECT_ID)
    private String existenciaId;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InsumoUsado {
        private String codigo;
        private Integer cantidad;
        private Double costoUnitario;
    }
}
