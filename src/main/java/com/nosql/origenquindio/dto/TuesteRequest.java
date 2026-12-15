package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record TuesteRequest(
        @NotBlank String existenciaVerdeId,
        @NotNull @PastOrPresent LocalDate fecha,
        @NotNull PerfilTueste perfil,
        @NotBlank String tostadorId,
        @NotNull @Positive Double kgEntrada) {
}
