package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record PedidoRequest(
        String clienteId,
        @NotBlank String sedeId,
        @NotNull Canal canal,
        @NotNull TipoEntrega entrega,
        String direccionEntrega,
        @PastOrPresent LocalDate fecha,
        @NotEmpty @Valid List<ItemPedidoRequest> items) {
}
