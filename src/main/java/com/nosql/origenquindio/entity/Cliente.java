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
@Document(collection = Colecciones.CLIENTES)
public class Cliente {

    @Id
    private String id;
    private String nombre;
    private String documento;
    private LocalDate fechaNacimiento;
    private String municipio;
    private String telefono;
    private String email;
    private String direccion;
    @Field(targetType = FieldType.OBJECT_ID)
    private String tiendaHabitualId;
    private Instant creadoEn;
}
