package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record DevolucionRequest(
        @NotBlank String pedidoId,
        @NotNull MotivoDevolucion motivo,
        @NotNull Resolucion resolucion,
        @PastOrPresent LocalDate fecha,
        @NotEmpty @Valid List<ItemDevolucionRequest> items,
        String observaciones) {
}
