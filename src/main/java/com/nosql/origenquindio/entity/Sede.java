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
@Document(collection = Colecciones.SEDES)
public class Sede {

    @Id
    private String id;
    private String nombre;
    private TipoSede tipo;
    private String municipio;
    private String direccion;
    /** Salento y Filandia: la demanda sube en temporada alta. */
    private boolean turistica;
    private Instant creadoEn;
}
