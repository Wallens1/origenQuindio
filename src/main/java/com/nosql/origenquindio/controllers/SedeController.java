package com.nosql.origenquindio.controllers;

import com.nosql.origenquindio.dto.*;
import com.nosql.origenquindio.entity.*;
import com.nosql.origenquindio.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sedes")
@RequiredArgsConstructor
public class SedeController {

    private final SedeService sedeService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Sede crear(@Valid @RequestBody SedeRequest request) {
        return sedeService.crear(request);
    }

    @GetMapping
    public List<Sede> listar(@RequestParam(required = false) TipoSede tipo) {
        return sedeService.listar(tipo);
    }

    @GetMapping("/{id}")
    public Sede buscar(@PathVariable String id) {
        return sedeService.buscar(id);
    }

    @PutMapping("/{id}")
    public Sede actualizar(@PathVariable String id, @Valid @RequestBody SedeRequest request) {
        return sedeService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable String id) {
        sedeService.eliminar(id);
    }
}
