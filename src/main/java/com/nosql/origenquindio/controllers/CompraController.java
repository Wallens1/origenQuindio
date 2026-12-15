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
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {

    private final CompraService compraService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Compra crear(@Valid @RequestBody CompraRequest request) {
        return compraService.crear(request);
    }

    @GetMapping
    public List<Compra> listar(@RequestParam(required = false) String proveedorId,
            @RequestParam(required = false) Boolean pagada, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return compraService.listar(proveedorId, pagada, desde, hasta);
    }

    @GetMapping("/{id}")
    public Compra buscar(@PathVariable String id) {
        return compraService.buscar(id);
    }

    @PostMapping("/{id}/pago")
    public Compra pagar(@PathVariable String id, @Valid @RequestBody(required = false) PagoRequest request) {
        return compraService.pagar(id, request != null ? request.fechaPago() : null);
    }
}
