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
@Document(collection = Colecciones.PROVEEDORES)
public class Proveedor {

    @Id
    private String id;
    private TipoProveedor tipo;
    private String nombre;
    private String nit;
    private Contacto contacto;
    private String municipio;
    private String vereda;
    /** Para proveedores tipo FINCA: la finca registrada en la colección fincas, si existe. */
    @Field(targetType = FieldType.OBJECT_ID)
    private String fincaId;
    private String productor;
    private Integer altitudMsnm;
    private List<String> variedades;
    private List<Proceso> procesos;
    private List<String> certificaciones;
    private List<ProductoOfrecido> productos;
    private String terminosEntrega;
    private String condicionesPago;
    private Integer diasCredito;
    private Instant creadoEn;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Contacto {
        private String nombre;
        private String telefono;
        private String email;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductoOfrecido {
        private String codigo;
        private String nombre;
        private String unidad;
        private Double precio;
    }
}
