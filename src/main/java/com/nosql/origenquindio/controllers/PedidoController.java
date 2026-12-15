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
@RequestMapping("/api/pedidos")
@RequiredArgsConstructor
public class PedidoController {

    private final PedidoService pedidoService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Pedido crear(@Valid @RequestBody PedidoRequest request) {
        return pedidoService.crear(request);
    }

    @GetMapping
    public List<Pedido> listar(@RequestParam(required = false) String clienteId,
            @RequestParam(required = false) String sedeId, @RequestParam(required = false) EstadoPedido estado,
            @RequestParam(required = false) Canal canal, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return pedidoService.listar(clienteId, sedeId, estado, canal, desde, hasta);
    }

    @GetMapping("/{id}")
    public Pedido buscar(@PathVariable String id) {
        return pedidoService.buscar(id);
    }

    @PatchMapping("/{id}/estado")
    public Pedido cambiarEstado(@PathVariable String id, @Valid @RequestBody EstadoPedidoRequest request) {
        return pedidoService.cambiarEstado(id, request.estado());
    }

    @PostMapping("/{id}/cancelar")
    public Pedido cancelar(@PathVariable String id) {
        return pedidoService.cancelar(id);
    }
}
