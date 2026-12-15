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
@RequiredArgsConstructor
public class EmpaqueController {

    private final EmpaqueService empaqueService;

    @PostMapping("/api/empaques")
    @ResponseStatus(HttpStatus.CREATED)
    public Empaque crear(@Valid @RequestBody EmpaqueRequest request) {
        return empaqueService.crear(request);
    }

    @GetMapping("/api/empaques")
    public List<Empaque> listar(@RequestParam(required = false) String productoId, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return empaqueService.listar(productoId, desde, hasta);
    }

    @GetMapping("/api/empaques/{id}")
    public Empaque buscar(@PathVariable String id) {
        return empaqueService.buscar(id);
    }

    @GetMapping("/api/trazabilidad/bolsas/{codigo}")
    public Map<String, Object> trazabilidad(@PathVariable String codigo) {
        return empaqueService.trazabilidad(codigo);
    }
}
