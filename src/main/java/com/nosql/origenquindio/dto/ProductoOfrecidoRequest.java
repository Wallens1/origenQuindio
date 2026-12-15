package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record ProductoOfrecidoRequest(
        @NotBlank String codigo,
        @NotBlank String nombre,
        @NotBlank String unidad,
        @NotNull @Positive Double precio) {
}
