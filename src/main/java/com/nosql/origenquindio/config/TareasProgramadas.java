package com.nosql.origenquindio.config;

import com.nosql.origenquindio.service.CalidadService;
import com.nosql.origenquindio.service.SuscripcionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Tareas diarias. Las pruebas las apagan con origen.tareas.activas=false. */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "origen.tareas.activas", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class TareasProgramadas {

    private final CalidadService calidadService;
    private final SuscripcionService suscripcionService;

    @Scheduled(cron = "${origen.tareas.cron}")
    public void ejecutar() {
        LocalDate hoy = LocalDate.now();
        log.info("Revisión de frescura: {}", calidadService.revisar(hoy));
        log.info("Pedidos de suscripción: {}", suscripcionService.generar(hoy));
    }
}
