package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record ClienteRequest(
        @NotBlank String nombre,
        @NotBlank String documento,
        @Past LocalDate fechaNacimiento,
        @NotBlank String municipio,
        String telefono,
        @Email String email,
        String direccion,
        String tiendaHabitualId) {
}
