package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record TrasladoRequest(
        @NotBlank String existenciaId,
        @NotBlank String sedeDestinoId,
        @NotNull @Positive Integer cantidad) {
}
