package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record EmpaqueRequest(
        @NotBlank String existenciaTostadoId,
        @NotBlank String productoId,
        @NotNull Integer gramos,
        @NotNull Molienda molienda,
        @NotNull @Positive Integer cantidadBolsas,
        String bolsaCodigo,
        String etiquetaCodigo,
        @PastOrPresent LocalDate fecha) {
}
