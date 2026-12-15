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
@Document(collection = Colecciones.PEDIDOS)
public class Pedido {

    @Id
    private String id;
    private String numero;
    private LocalDate fecha;
    @Field(targetType = FieldType.OBJECT_ID)
    private String clienteId;
    private String clienteNombre;
    @Field(targetType = FieldType.OBJECT_ID)
    private String sedeId;
    private String sedeNombre;
    private Canal canal;
    private TipoEntrega entrega;
    private String direccionEntrega;
    private EstadoPedido estado;
    private Temporada temporada;
    @Field(targetType = FieldType.OBJECT_ID)
    private String suscripcionId;
    /** Si es un reemplazo por devolución, el pedido original. */
    @Field(targetType = FieldType.OBJECT_ID)
    private String pedidoOrigenId;
    private List<Item> items;
    private Double total;
    private Double costoTotal;
    private List<CambioEstado> historial;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        @Field(targetType = FieldType.OBJECT_ID)
        private String productoId;
        private String productoNombre;
        private Integer gramos;
        private Molienda molienda;
        private PerfilTueste perfilTueste;
        private Integer amargor;
        private Integer acidez;
        private Integer cuerpo;
        private Integer cantidad;
        private Double precioUnitario;
        private Double subtotal;
        private Double costo;
        private List<Asignacion> asignaciones;
    }

    /** De qué existencia salió cada bolsa: así se despacha primero el tueste más antiguo. */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Asignacion {
        @Field(targetType = FieldType.OBJECT_ID)
        private String existenciaId;
        private String empaqueCodigo;
        private LocalDate fechaTueste;
        private Integer cantidad;
        private Double precio;
        private Double costoUnitario;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CambioEstado {
        private EstadoPedido estado;
        private Instant fecha;
    }
}
