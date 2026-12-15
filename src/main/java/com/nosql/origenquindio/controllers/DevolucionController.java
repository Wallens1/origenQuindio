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
@RequestMapping("/api/devoluciones")
@RequiredArgsConstructor
public class DevolucionController {

    private final DevolucionService devolucionService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Devolucion crear(@Valid @RequestBody DevolucionRequest request) {
        return devolucionService.crear(request);
    }

    @GetMapping
    public List<Devolucion> listar(@RequestParam(required = false) String pedidoId,
            @RequestParam(required = false) MotivoDevolucion motivo) {
        return devolucionService.listar(pedidoId, motivo);
    }
}
