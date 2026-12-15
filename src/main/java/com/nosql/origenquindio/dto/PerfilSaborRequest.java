package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record PerfilSaborRequest(
        @NotNull PerfilTueste tueste,
        @NotNull @Min(1) @Max(5) Integer amargor,
        @NotNull @Min(1) @Max(5) Integer acidez,
        @NotNull @Min(1) @Max(5) Integer cuerpo,
        List<String> notas) {
}
