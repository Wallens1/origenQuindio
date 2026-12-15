package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record ItemCompraRequest(
        @NotNull TipoInventario tipo,
        String codigo,
        String descripcion,
        @NotNull @Positive Double cantidad,
        @NotNull @Positive Double precioUnitario,
        String variedad,
        Proceso proceso,
        @DecimalMin("0") @DecimalMax("100") Double humedad,
        @DecimalMin("0") @DecimalMax("100") Double puntajeCatacion,
        @PastOrPresent LocalDate fechaCosecha) {
}
