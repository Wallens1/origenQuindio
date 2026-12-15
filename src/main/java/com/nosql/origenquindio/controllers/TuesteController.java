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

@RestController
@RequestMapping("/api/tuestes")
@RequiredArgsConstructor
public class TuesteController {

    private final TuesteService tuesteService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrdenTueste crear(@Valid @RequestBody TuesteRequest request) {
        return tuesteService.crear(request);
    }

    @PostMapping("/{id}/cierre")
    public OrdenTueste cerrar(@PathVariable String id, @Valid @RequestBody CierreTuesteRequest request) {
        return tuesteService.cerrar(id, request.kgSalida());
    }

    @GetMapping
    public List<OrdenTueste> listar(@RequestParam(required = false) EstadoTueste estado, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return tuesteService.listar(estado, desde, hasta);
    }

    @GetMapping("/{id}")
    public OrdenTueste buscar(@PathVariable String id) {
        return tuesteService.buscar(id);
    }
}
