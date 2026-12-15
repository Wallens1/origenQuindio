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
@RequestMapping("/api/inventario")
@RequiredArgsConstructor
public class InventarioController {

    private final InventarioService inventarioService;

    @GetMapping
    public List<Existencia> listar(@RequestParam(required = false) String sedeId,
            @RequestParam(required = false) TipoInventario tipo, @RequestParam(required = false) String productoId,
            @RequestParam(defaultValue = "false") boolean incluirAgotadas) {
        return inventarioService.listar(sedeId, tipo, productoId, incluirAgotadas);
    }

    @GetMapping("/{id}")
    public Existencia buscar(@PathVariable String id) {
        return inventarioService.buscar(id);
    }

    @PostMapping("/traslados")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> trasladar(@Valid @RequestBody TrasladoRequest request) {
        return inventarioService.trasladar(request);
    }

    @GetMapping("/movimientos")
    public List<Movimiento> movimientos(@RequestParam(required = false) String existenciaId,
            @RequestParam(required = false) String productoId, @RequestParam(required = false) String sedeId,
            @RequestParam(required = false) TipoMovimiento tipo, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return inventarioService.movimientos(existenciaId, productoId, sedeId, tipo, desde, hasta);
    }
}
