package com.nosql.origenquindio.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "origen")
public record OrigenProperties(Frescura frescura, Suscripciones suscripciones, Temporada temporada) {

    public record Frescura(int diasPromocion, int diasRetiro, int diasLimiteBebidas, double descuentoPromocion,
            double humedadMinima, double humedadMaxima, int diasMaximosVerde) {
    }

    public record Suscripciones(int diasAnticipacion) {
    }

    public record Temporada(List<Integer> mesesAlta) {
    }
}
