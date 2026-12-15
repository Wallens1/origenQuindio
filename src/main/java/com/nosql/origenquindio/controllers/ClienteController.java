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
@RequestMapping("/api/clientes")
@RequiredArgsConstructor
public class ClienteController {

    private final ClienteService clienteService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Cliente crear(@Valid @RequestBody ClienteRequest request) {
        return clienteService.crear(request);
    }

    @GetMapping
    public List<Cliente> listar(@RequestParam(required = false) String municipio,
            @RequestParam(required = false) String nombre) {
        return clienteService.listar(municipio, nombre);
    }

    @GetMapping("/{id}")
    public Cliente buscar(@PathVariable String id) {
        return clienteService.buscar(id);
    }

    @PutMapping("/{id}")
    public Cliente actualizar(@PathVariable String id, @Valid @RequestBody ClienteRequest request) {
        return clienteService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable String id) {
        clienteService.eliminar(id);
    }

    @GetMapping("/{id}/pedidos")
    public List<Pedido> historial(@PathVariable String id) {
        return clienteService.historial(id);
    }
}
