package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record SuscripcionRequest(
        @NotBlank String clienteId,
        String productoId,
        String preferenciaOrigen,
        @NotNull Integer gramos,
        @NotNull Molienda molienda,
        @NotNull @Positive Integer cantidad,
        @NotNull Frecuencia frecuencia,
        @NotBlank String sedeId,
        @NotNull TipoEntrega entrega,
        String direccion,
        LocalDate inicio) {
}
