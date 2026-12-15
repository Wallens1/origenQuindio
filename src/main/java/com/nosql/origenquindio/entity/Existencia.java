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
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = Colecciones.INVENTARIO)
public class Existencia {

    @Id
    private String id;
    private TipoInventario tipo;
    @Field(targetType = FieldType.OBJECT_ID)
    private String sedeId;
    private String sedeNombre;
    private String descripcion;
    private String unidad;
    private Double cantidad;
    private Double costoUnitario;
    private EstadoExistencia estado;
    private LocalDate fechaIngreso;
    /** Café verde. */
    @Field(targetType = FieldType.OBJECT_ID)
    private String loteId;
    private String loteCodigo;
    private Double humedad;
    /** Café tostado y producto terminado. */
    @Field(targetType = FieldType.OBJECT_ID)
    private String tuesteId;
    private PerfilTueste perfilTueste;
    private LocalDate fechaTueste;
    /** Producto terminado. */
    @Field(targetType = FieldType.OBJECT_ID)
    private String empaqueId;
    private String empaqueCodigo;
    @Field(targetType = FieldType.OBJECT_ID)
    private String productoId;
    private Integer gramos;
    private Molienda molienda;
    /** Insumos. */
    private String insumoCodigo;
}
