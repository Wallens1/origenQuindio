package com.nosql.origenquindio.controllers;

import com.nosql.origenquindio.dto.*;
import com.nosql.origenquindio.entity.*;
import com.nosql.origenquindio.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/calidad")
@RequiredArgsConstructor
public class CalidadController {

    private final CalidadService calidadService;

    /** La tarea diaria hace lo mismo; este endpoint permite ejecutarla a mano o para una fecha dada. */
    @PostMapping("/revision")
    public Map<String, Object> revisar(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return calidadService.revisar(fecha != null ? fecha : LocalDate.now());
    }

    @PostMapping("/bajas")
    @ResponseStatus(HttpStatus.CREATED)
    public Baja registrarBaja(@Valid @RequestBody BajaRequest request) {
        return calidadService.registrarBaja(request);
    }

    @GetMapping("/bajas")
    public List<Baja> bajas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta, @RequestParam(required = false) MotivoBaja motivo) {
        return calidadService.listarBajas(desde, hasta, motivo);
    }

    @GetMapping("/alertas-cafe-verde")
    public List<Map<String, Object>> alertas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return calidadService.alertasCafeVerde(fecha != null ? fecha : LocalDate.now());
    }
}
