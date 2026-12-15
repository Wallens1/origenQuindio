package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record ProveedorRequest(
        @NotNull TipoProveedor tipo,
        @NotBlank String nombre,
        String nit,
        String contactoNombre,
        String telefono,
        @Email String email,
        @NotBlank String municipio,
        String vereda,
        String fincaId,
        String productor,
        @Positive Integer altitudMsnm,
        List<String> variedades,
        List<Proceso> procesos,
        List<String> certificaciones,
        @Valid List<ProductoOfrecidoRequest> productos,
        String terminosEntrega,
        String condicionesPago,
        @PositiveOrZero Integer diasCredito) {
}
