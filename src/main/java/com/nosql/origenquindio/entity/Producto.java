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
@Document(collection = Colecciones.PRODUCTOS)
public class Producto {

    @Id
    private String id;
    private String nombre;
    /** Origen que se muestra al cliente, por ejemplo "Pijao, lavado". */
    private String origen;
    private String descripcion;
    private PerfilSabor perfil;
    private List<Presentacion> presentaciones;
    private boolean activo;
    private Instant creadoEn;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PerfilSabor {
        private PerfilTueste tueste;
        private Integer amargor;
        private Integer acidez;
        private Integer cuerpo;
        private List<String> notas;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Presentacion {
        private Integer gramos;
        private Molienda molienda;
        private Double precio;
        private Integer stockMinimo;
    }

    public Presentacion presentacion(int gramos, Molienda molienda) {
        return presentaciones.stream().filter(p -> p.getGramos() == gramos && p.getMolienda() == molienda)
                .findFirst().orElse(null);
    }
}
