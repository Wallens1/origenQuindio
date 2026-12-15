package com.nosql.origenquindio.dto;

import com.nosql.origenquindio.entity.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record PresentacionRequest(
        @NotNull Integer gramos,
        @NotNull Molienda molienda,
        @NotNull @Positive Double precio,
        @NotNull @PositiveOrZero Integer stockMinimo) {
}
