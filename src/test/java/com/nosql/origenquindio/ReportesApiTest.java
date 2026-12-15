package com.nosql.origenquindio;

import com.nosql.origenquindio.service.DatosDemo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Carga los datos de demostración y consulta los ocho reportes. */
class ReportesApiTest extends PruebaApi {

    @Autowired
    private DatosDemo datosDemo;

    @Test
    void losNueveReportesRespondenConDatos() throws Exception {
        LocalDate hoy = LocalDate.now();
        Map<String, Object> resumen = datosDemo.cargar(hoy);
        assertTrue((Integer) resumen.get("pedidosDeVenta") > 200, resumen.toString());
        assertTrue(datosDemo.hayDatos());

        JsonNode inventario = obtener("/api/reportes/inventario");
        assertTrue(inventario.get("stockPorSede").size() >= 4);
        assertTrue(inventario.has("bajoStockMinimo"));

        JsonNode costo = obtener("/api/reportes/costo-inventario");
        assertTrue(costo.get("costoTotal").asDouble() > 0);
        assertFalse(costo.get("margenPorProducto").isEmpty());

        JsonNode ventas = obtener("/api/reportes/ventas?desde=" + hoy.minusMonths(7) + "&hasta=" + hoy);
        assertTrue(ventas.get("totales").get("ingresos").asDouble() > 0);
        assertEquals(5, ventas.get("masVendidos").size());
        assertFalse(ventas.get("porTemporada").isEmpty());
        assertTrue(ventas.get("porCanal").size() >= 2);

        JsonNode proveedores = obtener("/api/reportes/proveedores");
        assertEquals(6, proveedores.get("proveedores").size());

        JsonNode produccion = obtener("/api/reportes/produccion");
        assertTrue(produccion.get("totales").get("ordenes").asInt() >= 24);
        assertFalse(produccion.get("porTostador").isEmpty());

        JsonNode calidad = obtener("/api/reportes/calidad?fecha=" + hoy);
        assertFalse(calidad.get("bajas").get("porMotivo").isEmpty());
        assertFalse(calidad.get("devoluciones").get("porMotivo").isEmpty());
        assertFalse(calidad.get("alertasCafeVerde").isEmpty());

        JsonNode fincas = obtener("/api/reportes/fincas?anio=" + hoy.getYear());
        assertFalse(fincas.get("porFinca").isEmpty());
        assertTrue(fincas.get("porFinca").get(0).get("puntajePromedio").asDouble() > 80);

        JsonNode clientes = obtener("/api/reportes/clientes");
        assertEquals("A", clientes.get("clientes").get(0).get("segmento").asString());
        assertEquals(3, clientes.get("patronesPorSegmento").size());

        JsonNode clima = obtener("/api/reportes/clima");
        assertEquals(5, clima.get("porFinca").size());
        assertEquals(365, clima.get("porFinca").get(0).get("registros").asInt());
        assertTrue(clima.get("porFinca").get(0).get("puntajePromedio").asDouble() > 80);
        assertTrue(clima.get("porMes").size() >= 5 * 12);

        String proveedorFinca = obtener("/api/proveedores?tipo=FINCA").get(0).get("id").asString();
        JsonNode lotes = obtener("/api/lotes?proveedorId=" + proveedorFinca + "&cosechaDesde=" + hoy.minusYears(2));
        assertFalse(lotes.isEmpty());
        assertEquals(2, lotes.get(0).get("resumenCatas").get("cantidad").asInt());

        String catador = obtener("/api/usuarios?rol=CATADOR").get(0).get("id").asString();
        JsonNode catas = obtener("/api/catas?catadorId=" + catador + "&desde=" + hoy.minusMonths(3) + "&hasta=" + hoy);
        assertFalse(catas.isEmpty());
        assertTrue(catas.size() < obtener("/api/catas").size());

        String bolsa = obtener("/api/empaques").get(0).get("primeraBolsa").asString();
        assertNotNull(obtener("/api/trazabilidad/bolsas/" + bolsa).get("origen"));
    }
}
