package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record SedeRequest(
        @NotBlank String nombre,
        @NotNull TipoSede tipo,
        @NotBlank String municipio,
        String direccion,
        Boolean turistica) {
}
