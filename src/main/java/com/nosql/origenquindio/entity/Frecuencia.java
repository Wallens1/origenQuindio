package com.nosql.origenquindio.entity;

import java.time.LocalDate;

public enum Frecuencia {
    QUINCENAL, MENSUAL, BIMESTRAL;

    public LocalDate siguiente(LocalDate fecha) {
        return switch (this) {
            case QUINCENAL -> fecha.plusDays(15);
            case MENSUAL -> fecha.plusMonths(1);
            case BIMESTRAL -> fecha.plusMonths(2);
        };
    }
}
