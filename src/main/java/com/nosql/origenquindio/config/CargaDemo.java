package com.nosql.origenquindio.config;

import com.nosql.origenquindio.service.DatosDemo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;

import java.time.LocalDate;
import java.util.List;

/**
 * Con el perfil demo, la base se llena con doce meses de operación de ejemplo. Solo carga si todas las colecciones
 * del sistema están vacías, para no mezclar ni reemplazar datos.
 */
@Configuration
@Slf4j
@Profile("demo")
public class CargaDemo {

    @Bean
    @Order(1)
    public CommandLineRunner cargarDatosDemo(DatosDemo datosDemo) {
        return args -> {
            List<String> conDatos = datosDemo.coleccionesConDatos();
            if (conDatos.isEmpty()) {
                datosDemo.cargar(LocalDate.now());
            } else {
                log.info("Datos de ejemplo no cargados: estas colecciones ya tienen documentos {}", conDatos);
            }
        };
    }
}
