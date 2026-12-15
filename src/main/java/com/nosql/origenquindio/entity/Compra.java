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
@Document(collection = Colecciones.COMPRAS)
public class Compra {

    @Id
    private String id;
    private String numeroFactura;
    @Field(targetType = FieldType.OBJECT_ID)
    private String proveedorId;
    private String proveedorNombre;
    private TipoProveedor proveedorTipo;
    private String municipio;
    private LocalDate fecha;
    private LocalDate fechaVencimiento;
    private boolean pagada;
    private LocalDate fechaPago;
    private Double total;
    private List<Item> items;
    private Instant creadoEn;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        private TipoInventario tipo;
        /** Código del insumo, o del lote de café verde que se crea con la compra. */
        private String codigo;
        private String descripcion;
        private String unidad;
        private Double cantidad;
        private Double precioUnitario;
        private Double subtotal;
        private String variedad;
        private Proceso proceso;
        private Double humedad;
        private Double puntajeCatacion;
        @Field(targetType = FieldType.OBJECT_ID)
        private String loteId;
    }
}
