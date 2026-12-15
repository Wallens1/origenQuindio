package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record BajaRequest(
        @NotBlank String existenciaId,
        @NotNull @Positive Double cantidad,
        @NotNull MotivoBaja motivo,
        @NotNull DestinoBaja destino,
        @PastOrPresent LocalDate fecha) {
}
