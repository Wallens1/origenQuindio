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
@RequestMapping("/api/suscripciones")
@RequiredArgsConstructor
public class SuscripcionController {

    private final SuscripcionService suscripcionService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Suscripcion crear(@Valid @RequestBody SuscripcionRequest request) {
        return suscripcionService.crear(request);
    }

    @GetMapping
    public List<Suscripcion> listar(@RequestParam(required = false) String clienteId,
            @RequestParam(required = false) EstadoSuscripcion estado) {
        return suscripcionService.listar(clienteId, estado);
    }

    @GetMapping("/{id}")
    public Suscripcion buscar(@PathVariable String id) {
        return suscripcionService.buscar(id);
    }

    @PostMapping("/{id}/pausa")
    public Suscripcion pausar(@PathVariable String id, @Valid @RequestBody PausaRequest request) {
        return suscripcionService.pausar(id, request.hasta());
    }

    @PostMapping("/{id}/reanudar")
    public Suscripcion reanudar(@PathVariable String id) {
        return suscripcionService.reanudar(id);
    }

    @PostMapping("/{id}/cancelar")
    public Suscripcion cancelar(@PathVariable String id) {
        return suscripcionService.cancelar(id);
    }

    /** La tarea diaria hace lo mismo; este endpoint permite ejecutarla a mano o para una fecha dada. */
    @PostMapping("/generar-pedidos")
    public Map<String, Object> generar(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return suscripcionService.generar(fecha != null ? fecha : LocalDate.now());
    }
}
