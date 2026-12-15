package com.nosql.origenquindio;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Flujo de la tostadora: compra, tueste, empaque, traslado, venta, devolución, frescura y suscripción. */
class TostadoraApiTest extends PruebaApi {

    private static final LocalDate HOY = LocalDate.now();

    private String planta;
    private String tienda;
    private String enLinea;
    private String finca;
    private String producto;
    private String tostador;
    private String cliente;

    @BeforeEach
    void base() throws Exception {
        planta = id(crear("/api/sedes", "{\"nombre\":\"Planta Armenia\",\"tipo\":\"PLANTA\",\"municipio\":\"Armenia\"}"));
        tienda = id(crear("/api/sedes",
                "{\"nombre\":\"Tienda Salento\",\"tipo\":\"TIENDA\",\"municipio\":\"Salento\",\"turistica\":true}"));
        enLinea = id(crear("/api/sedes", "{\"nombre\":\"En línea\",\"tipo\":\"EN_LINEA\",\"municipio\":\"Armenia\"}"));
        finca = id(crear("/api/proveedores", """
                {"tipo":"FINCA","nombre":"Finca El Edén","municipio":"Génova","vereda":"San Juan",
                 "productor":"Rosa Cardona","altitudMsnm":1900,"procesos":["HONEY"]}"""));
        String insumos = id(crear("/api/proveedores", """
                {"tipo":"INSUMOS","nombre":"Empaques del Eje","municipio":"Armenia","diasCredito":30,
                 "productos":[{"codigo":"bolsa-250","nombre":"Bolsa 250 g","unidad":"unidad","precio":1000}]}"""));
        producto = id(crear("/api/productos", producto("Génova Honey", "Génova, honey")));
        tostador = crearUsuario("tostador@correo.co", "TOSTADOR");
        cliente = id(crear("/api/clientes", """
                {"nombre":"Ana Ríos","documento":"1094000001","municipio":"Armenia","direccion":"Calle 1 #2-3"}"""));
        JsonNode compra = crear("/api/compras", """
                {"proveedorId":"%s","items":[
                  {"tipo":"INSUMO","codigo":"BOLSA-250","cantidad":100,"precioUnitario":1000},
                  {"tipo":"INSUMO","codigo":"ETIQUETA","cantidad":100,"precioUnitario":200}]}""".formatted(insumos));
        assertFalse(compra.get("pagada").asBoolean());
        assertEquals(HOY.plusDays(30).toString(), compra.get("fechaVencimiento").asString());
    }

    @Test
    void compraTuesteEmpaqueTrasladoYVenta() throws Exception {
        JsonNode compra = crear("/api/compras", compraVerde(100, 20000));
        assertEquals(2_000_000, compra.get("total").asDouble());
        assertTrue(compra.get("pagada").asBoolean());
        String verde = existencia("CAFE_VERDE", planta);

        enviar(HttpMethod.POST, "/api/tuestes", tueste(verde, HOY, 500), 400);
        String orden = id(crear("/api/tuestes", tueste(verde, HOY, 50)));
        enviar(HttpMethod.POST, "/api/tuestes/" + orden + "/cierre", "{\"kgSalida\":49}", 400);
        JsonNode cerrada = enviar(HttpMethod.POST, "/api/tuestes/" + orden + "/cierre", "{\"kgSalida\":41}", 200);
        assertEquals(18.0, cerrada.get("mermaPorcentaje").asDouble(), 0.01);
        assertEquals(24390.24, cerrada.get("costoKgTostado").asDouble(), 0.01);
        assertEquals(50, obtener("/api/inventario/" + verde).get("cantidad").asDouble(), 0.001);

        String tostado = cerrada.get("existenciaTostadoId").asString();
        JsonNode empaque = crear("/api/empaques", empaque(tostado, 40, HOY));
        assertEquals("EM-0001-0040", empaque.get("ultimaBolsa").asString());
        assertEquals(7297.56, empaque.get("costoUnitarioBolsa").asDouble(), 0.01);
        assertEquals(31, obtener("/api/inventario/" + tostado).get("cantidad").asDouble(), 0.001);

        String terminado = empaque.get("existenciaId").asString();
        crear("/api/inventario/traslados", traslado(terminado, tienda, 30));
        JsonNode pedido = crear("/api/pedidos", pedido(tienda, null, "TIENDA", 3));
        assertEquals(90000, pedido.get("total").asDouble());
        assertTrue(Set.of("ALTA", "BAJA").contains(pedido.get("temporada").asString()));
        assertEquals(27, bolsas(tienda));
        assertEquals(10, obtener("/api/inventario/" + terminado).get("cantidad").asDouble(), 0.001);

        JsonNode traza = obtener("/api/trazabilidad/bolsas/em-0001-0003");
        assertEquals("Finca El Edén", traza.get("origen").get("proveedor").asString());
        assertEquals("HONEY", traza.get("loteVerde").get("proceso").asString());
        assertEquals("CLARO", traza.get("tueste").get("perfil").asString());
        enviar(HttpMethod.GET, "/api/trazabilidad/bolsas/EM-0001-0041", null, 404);

        JsonNode movimientos = obtener("/api/inventario/movimientos?existenciaId=" + terminado);
        assertEquals(2, movimientos.size());
        enviar(HttpMethod.DELETE, "/api/proveedores/" + finca, null, 409);
    }

    @Test
    void unPedidoSinStockNoDescuentaNada() throws Exception {
        String otro = id(crear("/api/productos", producto("Pijao Lavado", "Pijao, lavado")));
        surtir(tienda, HOY.minusDays(2), 10);
        enviar(HttpMethod.POST, "/api/pedidos", """
                {"sedeId":"%s","canal":"TIENDA","entrega":"RECOGIDA","items":[
                  {"productoId":"%s","gramos":250,"molienda":"GRANO","cantidad":2},
                  {"productoId":"%s","gramos":250,"molienda":"GRANO","cantidad":1}]}"""
                .formatted(tienda, producto, otro), 400);
        assertEquals(10, bolsas(tienda));
        assertEquals(0, obtener("/api/pedidos").size());
        enviar(HttpMethod.POST, "/api/pedidos", pedido(planta, null, "TIENDA", 1), 400);
        enviar(HttpMethod.POST, "/api/pedidos", pedido(enLinea, null, "EN_LINEA", 1), 400);
    }

    @Test
    void despachaPrimeroElTuesteMasAntiguo() throws Exception {
        surtir(tienda, HOY.minusDays(3), 10);
        surtir(tienda, HOY.minusDays(12), 10);
        JsonNode asignaciones = crear("/api/pedidos", pedido(tienda, cliente, "TIENDA", 12))
                .get("items").get(0).get("asignaciones");
        assertEquals(HOY.minusDays(12).toString(), asignaciones.get(0).get("fechaTueste").asString());
        assertEquals(10, asignaciones.get(0).get("cantidad").asInt());
        assertEquals(HOY.minusDays(3).toString(), asignaciones.get(1).get("fechaTueste").asString());
        assertEquals(2, asignaciones.get(1).get("cantidad").asInt());
    }

    @Test
    void devolucionYCancelacionReponenElInventario() throws Exception {
        surtir(tienda, HOY.minusDays(2), 10);
        String vendido = id(crear("/api/pedidos", pedido(tienda, cliente, "TIENDA", 3)));
        String devolucion = """
                {"pedidoId":"%s","motivo":"%s","resolucion":"%s",
                 "items":[{"productoId":"%s","gramos":250,"molienda":"GRANO","cantidad":%d}]}""";
        JsonNode reembolso = crear("/api/devoluciones",
                devolucion.formatted(vendido, "ERROR_PEDIDO", "REEMBOLSO", producto, 1));
        assertEquals(30000, reembolso.get("montoReembolso").asDouble());
        assertEquals(8, bolsas(tienda));
        JsonNode reemplazo = crear("/api/devoluciones",
                devolucion.formatted(vendido, "EMPAQUE_DANADO", "REEMPLAZO", producto, 1));
        assertNotNull(reemplazo.get("pedidoReemplazoId").asString());
        assertEquals(7, bolsas(tienda));
        assertEquals(1, obtener("/api/calidad/bajas").size());
        enviar(HttpMethod.POST, "/api/devoluciones",
                devolucion.formatted(vendido, "CALIDAD", "REEMBOLSO", producto, 2), 400);

        String otro = id(crear("/api/pedidos", pedido(tienda, null, "TIENDA", 4)));
        assertEquals(3, bolsas(tienda));
        assertEquals("CANCELADO", enviar(HttpMethod.POST, "/api/pedidos/" + otro + "/cancelar", null, 200)
                .get("estado").asString());
        assertEquals(7, bolsas(tienda));
        enviar(HttpMethod.POST, "/api/pedidos/" + otro + "/cancelar", null, 400);
        enviar(HttpMethod.PATCH, "/api/pedidos/" + vendido + "/estado", "{\"estado\":\"DESPACHADO\"}", 400);
        assertEquals("ENTREGADO", enviar(HttpMethod.PATCH, "/api/pedidos/" + vendido + "/estado",
                "{\"estado\":\"ENTREGADO\"}", 200).get("estado").asString());
    }

    @Test
    void laFrescuraPasaAPromocionYLuegoRetira() throws Exception {
        surtir(tienda, HOY.minusDays(30), 10);
        JsonNode revision = enviar(HttpMethod.POST, "/api/calidad/revision?fecha=" + HOY, null, 200);
        // Pasan a promoción las bolsas de la tienda y las que quedaron en la planta.
        assertEquals(2, revision.get("pasadasAPromocion").asInt());
        JsonNode pedido = crear("/api/pedidos", pedido(tienda, null, "TIENDA", 1));
        assertEquals(24000, pedido.get("total").asDouble());

        revision = enviar(HttpMethod.POST, "/api/calidad/revision?fecha=" + HOY.plusDays(20), null, 200);
        assertTrue(revision.get("retiradas").asInt() >= 2);
        assertEquals(0, bolsas(tienda));
        JsonNode bajas = obtener("/api/calidad/bajas?motivo=VENCIDO");
        assertTrue(bajas.size() >= 2);
        assertEquals("BEBIDAS", bajas.get(0).get("destino").asString());
    }

    @Test
    void laSuscripcionReservaStockYNoDuplicaElCiclo() throws Exception {
        surtir(enLinea, HOY.minusDays(1), 10);
        String suscripcion = id(crear("/api/suscripciones", """
                {"clienteId":"%s","preferenciaOrigen":"honey","gramos":250,"molienda":"GRANO","cantidad":2,
                 "frecuencia":"MENSUAL","sedeId":"%s","entrega":"DOMICILIO","inicio":"%s"}"""
                .formatted(cliente, enLinea, HOY.plusDays(2))));
        JsonNode generados = enviar(HttpMethod.POST, "/api/suscripciones/generar-pedidos?fecha=" + HOY, null, 200);
        assertEquals(1, generados.get("pedidosGenerados").size());
        assertEquals(8, bolsas(enLinea));
        JsonNode pedido = obtener("/api/pedidos?canal=SUSCRIPCION").get(0);
        assertEquals("RESERVADO", pedido.get("estado").asString());
        assertEquals("Calle 1 #2-3", pedido.get("direccionEntrega").asString());
        enviar(HttpMethod.POST, "/api/suscripciones/generar-pedidos?fecha=" + HOY, null, 200);
        assertEquals(1, obtener("/api/pedidos?canal=SUSCRIPCION").size());
        assertEquals(HOY.plusDays(2).plusMonths(1).toString(),
                obtener("/api/suscripciones/" + suscripcion).get("proximoCiclo").asString());

        enviar(HttpMethod.POST, "/api/suscripciones/" + suscripcion + "/cancelar", null, 200);
        assertEquals("CANCELADO", obtener("/api/pedidos/" + pedido.get("id").asString()).get("estado").asString());
        assertEquals(10, bolsas(enLinea));
    }

    /** Compra, tuesta, empaca 20 bolsas y traslada 10 a la sede. */
    private void surtir(String sede, LocalDate fechaTueste, int bolsas) throws Exception {
        crear("/api/compras", compraVerde(30, 20000));
        String verde = obtener("/api/inventario?tipo=CAFE_VERDE").get(0).get("id").asString();
        String orden = id(crear("/api/tuestes", tueste(verde, fechaTueste, 20)));
        String tostado = enviar(HttpMethod.POST, "/api/tuestes/" + orden + "/cierre", "{\"kgSalida\":16.6}", 200)
                .get("existenciaTostadoId").asString();
        String terminado = crear("/api/empaques", empaque(tostado, 20, fechaTueste)).get("existenciaId").asString();
        crear("/api/inventario/traslados", traslado(terminado, sede, bolsas));
        mongo.getCollection("inventario").deleteMany(new org.bson.Document("tipo", "CAFE_VERDE")
                .append("cantidad", new org.bson.Document("$lte", 10)));
    }

    private int bolsas(String sede) throws Exception {
        int total = 0;
        for (JsonNode e : obtener("/api/inventario?tipo=PRODUCTO_TERMINADO&sedeId=" + sede)) {
            if (!"RETIRADO".equals(e.get("estado").asString())) {
                total += e.get("cantidad").asInt();
            }
        }
        return total;
    }

    private String existencia(String tipo, String sede) throws Exception {
        return obtener("/api/inventario?tipo=" + tipo + "&sedeId=" + sede).get(0).get("id").asString();
    }

    private String compraVerde(double kg, double precio) {
        return """
                {"proveedorId":"%s","items":[{"tipo":"CAFE_VERDE","cantidad":%s,"precioUnitario":%s,
                 "variedad":"Caturra","proceso":"HONEY","humedad":11.2,"puntajeCatacion":86.5}]}"""
                .formatted(finca, kg, precio);
    }

    private String tueste(String verde, LocalDate fecha, double kg) {
        return """
                {"existenciaVerdeId":"%s","fecha":"%s","perfil":"CLARO","tostadorId":"%s","kgEntrada":%s}"""
                .formatted(verde, fecha, tostador, kg);
    }

    private String empaque(String tostado, int bolsas, LocalDate fecha) {
        return """
                {"existenciaTostadoId":"%s","productoId":"%s","gramos":250,"molienda":"GRANO",
                 "cantidadBolsas":%d,"fecha":"%s"}""".formatted(tostado, producto, bolsas, fecha);
    }

    private String traslado(String existencia, String sede, int cantidad) {
        return "{\"existenciaId\":\"%s\",\"sedeDestinoId\":\"%s\",\"cantidad\":%d}"
                .formatted(existencia, sede, cantidad);
    }

    private String pedido(String sede, String clienteId, String canal, int cantidad) {
        return """
                {"clienteId":%s,"sedeId":"%s","canal":"%s","entrega":"RECOGIDA",
                 "items":[{"productoId":"%s","gramos":250,"molienda":"GRANO","cantidad":%d}]}"""
                .formatted(clienteId == null ? "null" : "\"" + clienteId + "\"", sede, canal, producto, cantidad);
    }

    private static String producto(String nombre, String origen) {
        return """
                {"nombre":"%s","origen":"%s","perfil":{"tueste":"CLARO","amargor":2,"acidez":5,"cuerpo":3,
                 "notas":["durazno"]},"presentaciones":[{"gramos":250,"molienda":"GRANO","precio":30000,
                 "stockMinimo":5}]}""".formatted(nombre, origen);
    }

    private static String id(JsonNode nodo) {
        return nodo.get("id").asString();
    }
}
