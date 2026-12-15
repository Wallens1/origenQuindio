package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record ProductoRequest(
        @NotBlank String nombre,
        @NotBlank String origen,
        String descripcion,
        @NotNull @Valid PerfilSaborRequest perfil,
        @NotEmpty @Valid List<PresentacionRequest> presentaciones,
        Boolean activo) {
}
