package com.nosql.origenquindio.controllers;

import com.nosql.origenquindio.dto.*;
import com.nosql.origenquindio.entity.*;
import com.nosql.origenquindio.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/reportes")
@RequiredArgsConstructor
public class ReporteController {

    private final ReporteService reporteService;

    @GetMapping("/inventario")
    public Map<String, Object> inventario(@RequestParam(required = false) String productoId) {
        return reporteService.inventario(productoId);
    }

    @GetMapping("/costo-inventario")
    public Map<String, Object> costoInventario() {
        return reporteService.costoInventario();
    }

    @GetMapping("/ventas")
    public Map<String, Object> ventas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta, @RequestParam(required = false) String sedeId,
            @RequestParam(required = false) Canal canal) {
        return reporteService.ventas(desde, hasta, sedeId, canal);
    }

    @GetMapping("/proveedores")
    public Map<String, Object> proveedores() {
        return reporteService.proveedores();
    }

    @GetMapping("/produccion")
    public Map<String, Object> produccion(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reporteService.produccion(desde, hasta);
    }

    @GetMapping("/calidad")
    public Map<String, Object> calidad(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reporteService.calidad(fecha != null ? fecha : LocalDate.now(), desde, hasta);
    }

    @GetMapping("/fincas")
    public Map<String, Object> fincas(@RequestParam(required = false) Integer anio) {
        return reporteService.fincas(anio != null ? anio : LocalDate.now().getYear());
    }

    @GetMapping("/clientes")
    public Map<String, Object> clientes(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reporteService.clientes(desde, hasta);
    }

    @GetMapping("/clima")
    public Map<String, Object> clima(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde, @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reporteService.clima(desde, hasta);
    }
}
