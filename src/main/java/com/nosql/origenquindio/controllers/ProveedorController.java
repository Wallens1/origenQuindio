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
@RequestMapping("/api/proveedores")
@RequiredArgsConstructor
public class ProveedorController {

    private final ProveedorService proveedorService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Proveedor crear(@Valid @RequestBody ProveedorRequest request) {
        return proveedorService.crear(request);
    }

    @GetMapping
    public List<Proveedor> listar(@RequestParam(required = false) TipoProveedor tipo,
            @RequestParam(required = false) String municipio) {
        return proveedorService.listar(tipo, municipio);
    }

    @GetMapping("/{id}")
    public Proveedor buscar(@PathVariable String id) {
        return proveedorService.buscar(id);
    }

    @PutMapping("/{id}")
    public Proveedor actualizar(@PathVariable String id, @Valid @RequestBody ProveedorRequest request) {
        return proveedorService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable String id) {
        proveedorService.eliminar(id);
    }
}
