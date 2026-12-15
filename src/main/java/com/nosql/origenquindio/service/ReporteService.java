package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.config.OrigenProperties;
import com.nosql.origenquindio.entity.*;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.nosql.origenquindio.util.Bson.*;

/** Los nueve reportes. Cada uno es una agregación de MongoDB; Java solo completa lo que no cabe en el pipeline. */
@Service
@RequiredArgsConstructor
public class ReporteService {

    private static final List<String> ESTADOS_VENTA = List.of(EstadoPedido.PAGADO.name(),
            EstadoPedido.DESPACHADO.name(), EstadoPedido.ENTREGADO.name());

    private final MongoTemplate mongo;
    private final ProductoService productoService;
    private final SedeService sedeService;
    private final CalidadService calidadService;
    private final OrigenProperties propiedades;

    /** Stock de producto terminado por sede, disponibilidad de un producto y productos bajo el mínimo. */
    public Map<String, Object> inventario(String productoId) {
        Document filtro = doc("tipo", TipoInventario.PRODUCTO_TERMINADO.name(),
                "estado", doc("$ne", EstadoExistencia.RETIRADO.name()));
        if (productoId != null) {
            filtro.append("productoId", oid("productoId", productoId));
        }
        List<Document> stock = agregar(Colecciones.INVENTARIO, List.of(
                doc("$match", filtro),
                doc("$group", doc("_id", doc("sedeId", "$sedeId", "productoId", "$productoId", "gramos", "$gramos",
                                "molienda", "$molienda"),
                        "bolsas", doc("$sum", "$cantidad"),
                        "enPromocion", doc("$sum", doc("$cond", List.of(doc("$eq", List.of("$estado", "PROMOCION")),
                                "$cantidad", 0))),
                        "tuesteMasAntiguo", doc("$min", "$fechaTueste"))),
                doc("$lookup", doc("from", Colecciones.SEDES, "localField", "_id.sedeId", "foreignField", "_id",
                        "as", "sede")),
                doc("$lookup", doc("from", Colecciones.PRODUCTOS, "localField", "_id.productoId",
                        "foreignField", "_id", "as", "producto")),
                doc("$project", doc("_id", 0, "sedeId", "$_id.sedeId", "sede", doc("$first", "$sede.nombre"),
                        "tipoSede", doc("$first", "$sede.tipo"), "productoId", "$_id.productoId",
                        "producto", doc("$first", "$producto.nombre"), "gramos", "$_id.gramos",
                        "molienda", "$_id.molienda", "bolsas", 1, "enPromocion", 1, "tuesteMasAntiguo", 1)),
                doc("$sort", doc("sede", 1, "producto", 1, "gramos", 1))));

        Map<String, Object> reporte = new LinkedHashMap<>();
        reporte.put("stockPorSede", stock.stream().collect(Collectors.groupingBy(d -> d.getString("sede"),
                LinkedHashMap::new, Collectors.mapping(d -> limpiar(d), Collectors.toList()))));
        if (productoId != null) {
            reporte.put("disponibilidadPorSede", limpiar(stock));
        }
        Map<String, Double> bolsas = new HashMap<>();
        stock.forEach(d -> bolsas.put(clave(d.get("sedeId").toString(), d.get("productoId").toString(),
                d.getInteger("gramos"), d.getString("molienda")), ((Number) d.get("bolsas")).doubleValue()));
        List<Map<String, Object>> bajoMinimo = new ArrayList<>();
        for (Sede sede : sedeService.listar(null)) {
            if (sede.getTipo() == TipoSede.PLANTA) {
                continue;
            }
            for (Producto producto : productoService.listar(true)) {
                if (productoId != null && !producto.getId().equals(productoId)) {
                    continue;
                }
                for (Producto.Presentacion p : producto.getPresentaciones()) {
                    double hay = bolsas.getOrDefault(clave(sede.getId(), producto.getId(), p.getGramos(),
                            p.getMolienda().name()), 0.0);
                    if (hay < p.getStockMinimo()) {
                        Map<String, Object> fila = new LinkedHashMap<>();
                        fila.put("sede", sede.getNombre());
                        fila.put("producto", producto.getNombre());
                        fila.put("gramos", p.getGramos());
                        fila.put("molienda", p.getMolienda());
                        fila.put("bolsas", (int) hay);
                        fila.put("stockMinimo", p.getStockMinimo());
                        fila.put("faltan", p.getStockMinimo() - (int) hay);
                        bajoMinimo.add(fila);
                    }
                }
            }
        }
        reporte.put("bajoStockMinimo", bajoMinimo);
        return reporte;
    }

    /** Costo del inventario por tipo y margen por producto según el costo real de producción. */
    public Map<String, Object> costoInventario() {
        List<Document> porTipo = agregar(Colecciones.INVENTARIO, List.of(
                doc("$match", doc("cantidad", doc("$gt", 0), "estado", doc("$ne", "RETIRADO"))),
                doc("$group", doc("_id", "$tipo", "existencias", doc("$sum", 1),
                        "cantidad", doc("$sum", "$cantidad"),
                        "costo", doc("$sum", doc("$multiply", List.of("$cantidad", "$costoUnitario"))))),
                doc("$project", doc("_id", 0, "tipo", "$_id", "existencias", 1, "cantidad", 1, "costo", 1)),
                doc("$sort", doc("tipo", 1))));
        // Costo promedio ponderado de cada presentación, según lo que costó empacarla.
        List<Document> costos = agregar(Colecciones.EMPAQUES, List.of(
                doc("$group", doc("_id", doc("productoId", "$productoId", "gramos", "$gramos",
                                "molienda", "$molienda"),
                        "bolsas", doc("$sum", "$cantidadBolsas"),
                        "costoTotal", doc("$sum", doc("$multiply", List.of("$cantidadBolsas", "$costoUnitarioBolsa")))))));
        Map<String, Document> costoPorPresentacion = costos.stream().collect(Collectors.toMap(
                d -> clave("", d.get("_id", Document.class).get("productoId").toString(),
                        d.get("_id", Document.class).getInteger("gramos"),
                        d.get("_id", Document.class).getString("molienda")), Function.identity()));
        List<Map<String, Object>> margenes = new ArrayList<>();
        for (Producto producto : productoService.listar(null)) {
            for (Producto.Presentacion p : producto.getPresentaciones()) {
                Document costo = costoPorPresentacion.get(clave("", producto.getId(), p.getGramos(),
                        p.getMolienda().name()));
                if (costo == null) {
                    continue;
                }
                double unitario = costo.getDouble("costoTotal") / ((Number) costo.get("bolsas")).doubleValue();
                Map<String, Object> fila = new LinkedHashMap<>();
                fila.put("producto", producto.getNombre());
                fila.put("gramos", p.getGramos());
                fila.put("molienda", p.getMolienda());
                fila.put("precio", p.getPrecio());
                fila.put("costoProduccion", redondear(unitario));
                fila.put("margen", redondear(p.getPrecio() - unitario));
                fila.put("margenPorcentaje", redondear((p.getPrecio() - unitario) / p.getPrecio() * 100));
                margenes.add(fila);
            }
        }
        margenes.sort(Comparator.comparing(m -> -((Double) m.get("margenPorcentaje"))));
        Map<String, Object> reporte = new LinkedHashMap<>();
        reporte.put("porTipo", limpiar(porTipo));
        reporte.put("costoTotal", redondear(porTipo.stream().mapToDouble(d -> d.getDouble("costo")).sum()));
        reporte.put("margenPorProducto", margenes);
        return reporte;
    }

    /** Ventas en un rango de fechas por producto, tienda, canal y temporada; más y menos vendidos. */
    public Map<String, Object> ventas(LocalDate desde, LocalDate hasta, String sedeId, Canal canal) {
        Document filtro = doc("estado", doc("$in", ESTADOS_VENTA), "fecha", rango(desde, hasta));
        if (sedeId != null) {
            filtro.append("sedeId", oid("sedeId", sedeId));
        }
        if (canal != null) {
            filtro.append("canal", canal.name());
        }
        Document resultado = agregar(Colecciones.PEDIDOS, List.of(
                doc("$match", filtro),
                doc("$facet", doc(
                        "totales", List.of(doc("$group", doc("_id", null, "pedidos", doc("$sum", 1),
                                "ingresos", doc("$sum", "$total"), "costo", doc("$sum", "$costoTotal"))),
                                doc("$project", doc("_id", 0))),
                        "productos", List.of(doc("$unwind", "$items"),
                                doc("$group", doc("_id", doc("producto", "$items.productoNombre",
                                                "gramos", "$items.gramos", "molienda", "$items.molienda"),
                                        "bolsas", doc("$sum", "$items.cantidad"),
                                        "ingresos", doc("$sum", "$items.subtotal"))),
                                doc("$project", doc("_id", 0, "producto", "$_id.producto", "gramos", "$_id.gramos",
                                        "molienda", "$_id.molienda", "bolsas", 1, "ingresos", 1)),
                                doc("$sort", doc("bolsas", -1, "ingresos", -1))),
                        "porTienda", agrupar("$sedeNombre", "tienda"),
                        "porCanal", agrupar("$canal", "canal"),
                        "porTemporada", agrupar("$temporada", "temporada"))))).getFirst();

        @SuppressWarnings("unchecked")
        List<Document> productos = (List<Document>) resultado.get("productos");
        Map<String, Object> reporte = new LinkedHashMap<>();
        reporte.put("desde", desde);
        reporte.put("hasta", hasta);
        reporte.put("totales", limpiar(primero(resultado, "totales")));
        reporte.put("masVendidos", limpiar(productos.stream().limit(5).toList()));
        List<Document> menos = new ArrayList<>(productos.subList(Math.max(0, productos.size() - 5), productos.size()));
        Collections.reverse(menos);
        reporte.put("menosVendidos", limpiar(menos));
        reporte.put("productos", limpiar(productos));
        reporte.put("porTienda", limpiar(resultado.get("porTienda")));
        reporte.put("porCanal", limpiar(resultado.get("porCanal")));
        reporte.put("porTemporada", limpiar(resultado.get("porTemporada")));
        return reporte;
    }

    /** Proveedores con sus productos y precios, compras realizadas y facturas pendientes de pago. */
    public Map<String, Object> proveedores() {
        Date hoy = fecha(LocalDate.now());
        List<Document> proveedores = agregar(Colecciones.PROVEEDORES, List.of(
                doc("$lookup", doc("from", Colecciones.COMPRAS, "localField", "_id", "foreignField", "proveedorId",
                        "as", "compras")),
                doc("$project", doc("_id", 0, "proveedorId", "$_id", "nombre", 1, "tipo", 1, "municipio", 1,
                        "condicionesPago", 1, "productos", 1,
                        "comprasRealizadas", doc("$size", "$compras"),
                        "totalComprado", doc("$sum", "$compras.total"),
                        "ultimaCompra", doc("$max", "$compras.fecha"),
                        "facturasPendientes", doc("$map", doc("input", doc("$filter", doc("input", "$compras",
                                        "as", "c", "cond", doc("$eq", List.of("$$c.pagada", false)))),
                                "as", "f", "in", doc("numeroFactura", "$$f.numeroFactura", "fecha", "$$f.fecha",
                                        "vence", "$$f.fechaVencimiento", "total", "$$f.total",
                                        "vencida", doc("$lt", List.of("$$f.fechaVencimiento", hoy))))))),
                doc("$addFields", doc("saldoPendiente", doc("$sum", "$facturasPendientes.total"))),
                doc("$sort", doc("tipo", 1, "totalComprado", -1))));
        Map<String, Object> reporte = new LinkedHashMap<>();
        reporte.put("proveedores", limpiar(proveedores));
        reporte.put("saldoPendienteTotal", redondear(proveedores.stream()
                .mapToDouble(d -> ((Number) d.get("saldoPendiente")).doubleValue()).sum()));
        return reporte;
    }

    /** Kilos tostados, rendimiento por perfil, tostador y mes, y bolsas empacadas en el rango. */
    public Map<String, Object> produccion(LocalDate desde, LocalDate hasta) {
        Document resultado = agregar(Colecciones.TUESTES, List.of(
                doc("$match", doc("estado", EstadoTueste.CERRADA.name(), "fecha", rango(desde, hasta))),
                doc("$facet", doc(
                        "totales", List.of(grupoTueste(null)),
                        "porPerfil", List.of(grupoTueste("$perfil"), doc("$sort", doc("_id", 1))),
                        "porTostador", List.of(grupoTueste("$tostadorNombre"), doc("$sort", doc("kgSalida", -1))),
                        "porMes", List.of(grupoTueste(doc("$dateToString", doc("format", "%Y-%m", "date", "$fecha"))),
                                doc("$sort", doc("_id", 1))))))).getFirst();
        List<Document> empaques = agregar(Colecciones.EMPAQUES, List.of(
                doc("$match", doc("fecha", rango(desde, hasta))),
                doc("$group", doc("_id", doc("producto", "$productoNombre", "gramos", "$gramos",
                                "molienda", "$molienda"),
                        "bolsas", doc("$sum", "$cantidadBolsas"), "kg", doc("$sum", "$kgUsados"))),
                doc("$project", doc("_id", 0, "producto", "$_id.producto", "gramos", "$_id.gramos",
                        "molienda", "$_id.molienda", "bolsas", 1, "kg", 1)),
                doc("$sort", doc("bolsas", -1))));
        Map<String, Object> reporte = new LinkedHashMap<>();
        reporte.put("desde", desde);
        reporte.put("hasta", hasta);
        reporte.put("totales", limpiar(primero(resultado, "totales")));
        reporte.put("porPerfil", limpiar(resultado.get("porPerfil")));
        reporte.put("porTostador", limpiar(resultado.get("porTostador")));
        reporte.put("porMes", limpiar(resultado.get("porMes")));
        reporte.put("empaque", limpiar(empaques));
        reporte.put("trazabilidad", "GET /api/trazabilidad/bolsas/{codigo} recorre una bolsa hasta su finca");
        return reporte;
    }

    /** Productos próximos a salir de la ventana de frescura, bajas por motivo y devoluciones. */
    public Map<String, Object> calidad(LocalDate fecha, LocalDate desde, LocalDate hasta) {
        OrigenProperties.Frescura frescura = propiedades.frescura();
        Date corte = fecha(fecha);
        List<Document> proximos = agregar(Colecciones.INVENTARIO, List.of(
                doc("$match", doc("tipo", doc("$in", List.of("CAFE_TOSTADO", "PRODUCTO_TERMINADO")),
                        "estado", doc("$ne", "RETIRADO"), "cantidad", doc("$gt", 0))),
                doc("$addFields", doc("diasDesdeTueste", doc("$dateDiff", doc("startDate", "$fechaTueste",
                        "endDate", corte, "unit", "day")))),
                doc("$match", doc("diasDesdeTueste", doc("$gte", frescura.diasPromocion() - 5))),
                doc("$project", doc("_id", 0, "existenciaId", "$_id", "sede", "$sedeNombre", "descripcion", 1,
                        "estado", 1, "cantidad", 1, "fechaTueste", 1, "diasDesdeTueste", 1,
                        "diasRestantes", doc("$subtract", List.of(frescura.diasRetiro(), "$diasDesdeTueste")))),
                doc("$sort", doc("diasRestantes", 1))));
        Document bajas = agregar(Colecciones.BAJAS, List.of(
                doc("$match", doc("fecha", rango(desde, hasta))),
                doc("$facet", doc(
                        "porMotivo", List.of(doc("$group", doc("_id", "$motivo", "registros", doc("$sum", 1),
                                        "cantidad", doc("$sum", "$cantidad"), "costo", doc("$sum", "$costoTotal"))),
                                doc("$sort", doc("costo", -1))),
                        "porDestino", List.of(doc("$group", doc("_id", "$destino", "costo", doc("$sum", "$costoTotal")))),
                        "detalle", List.of(doc("$sort", doc("fecha", -1)), doc("$limit", 50),
                                doc("$project", doc("_id", 0, "fecha", 1, "descripcion", 1, "cantidad", 1,
                                        "motivo", 1, "destino", 1, "costoTotal", 1))))))).getFirst();
        Document devoluciones = agregar(Colecciones.DEVOLUCIONES, List.of(
                doc("$match", doc("fecha", rango(desde, hasta))),
                doc("$facet", doc(
                        "porMotivo", List.of(doc("$group", doc("_id", "$motivo", "devoluciones", doc("$sum", 1))),
                                doc("$sort", doc("devoluciones", -1))),
                        "porTienda", List.of(doc("$group", doc("_id", "$sedeNombre", "devoluciones", doc("$sum", 1))),
                                doc("$sort", doc("devoluciones", -1))),
                        "porProducto", List.of(doc("$unwind", "$items"),
                                doc("$group", doc("_id", "$items.productoNombre",
                                        "bolsas", doc("$sum", "$items.cantidad"), "valor", doc("$sum", "$items.valor"))),
                                doc("$sort", doc("bolsas", -1))))))).getFirst();
        Map<String, Object> reporte = new LinkedHashMap<>();
        reporte.put("fecha", fecha);
        reporte.put("ventanaFrescura", Map.of("promocionDesdeDia", frescura.diasPromocion(),
                "retiroDesdeDia", frescura.diasRetiro()));
        reporte.put("proximosAVencer", limpiar(proximos));
        reporte.put("alertasCafeVerde", calidadService.alertasCafeVerde(fecha));
        reporte.put("bajas", limpiar(bajas));
        reporte.put("devoluciones", limpiar(devoluciones));
        return reporte;
    }

    /** Puntaje de catación promedio, volumen comprado en el año y evolución del precio por kilo. */
    public Map<String, Object> fincas(int anio) {
        Document resultado = agregar(Colecciones.COMPRAS, List.of(
                doc("$match", doc("fecha", rango(LocalDate.of(anio, 1, 1), LocalDate.of(anio, 12, 31)))),
                doc("$unwind", "$items"),
                doc("$match", doc("items.tipo", TipoInventario.CAFE_VERDE.name())),
                doc("$facet", doc(
                        "porFinca", grupoCafe(doc("proveedor", "$proveedorNombre", "municipio", "$municipio"),
                                doc("kg", -1)),
                        "porMunicipio", grupoCafe("$municipio", doc("kg", -1)),
                        "porVariedad", grupoCafe("$items.variedad", doc("kg", -1)),
                        "porProceso", grupoCafe("$items.proceso", doc("kg", -1)),
                        "evolucionPrecio", grupoCafe(doc("mes", doc("$dateToString",
                                        doc("format", "%Y-%m", "date", "$fecha")), "municipio", "$municipio",
                                "variedad", "$items.variedad", "proceso", "$items.proceso"),
                                doc("_id.mes", 1, "_id.municipio", 1)))))).getFirst();
        Map<String, Object> reporte = new LinkedHashMap<>();
        reporte.put("anio", anio);
        resultado.forEach((clave, valor) -> reporte.put(clave, limpiar(valor)));
        return reporte;
    }

    /**
     * Clima de las fincas: resumen por finca y serie mensual de temperatura y lluvia. El resumen se cruza con los
     * lotes comprados a cada finca para comparar el clima con el puntaje de catación.
     */
    public Map<String, Object> clima(LocalDate desde, LocalDate hasta) {
        LocalDate fin = hasta != null ? hasta : LocalDate.now();
        LocalDate inicio = desde != null ? desde : fin.minusDays(364);
        Document resultado = agregar(Colecciones.REGISTROS_CLIMA, List.of(
                doc("$match", doc("fecha", rango(inicio, fin))),
                doc("$facet", doc(
                        "porFinca", List.of(
                                doc("$group", doc("_id", "$fincaId",
                                        "registros", doc("$sum", 1),
                                        "temperaturaMin", doc("$avg", "$temperaturaMinC"),
                                        "temperaturaMax", doc("$avg", "$temperaturaMaxC"),
                                        "lluviaMm", doc("$sum", "$precipitacionMm"),
                                        "diasLluvia", doc("$sum", doc("$cond",
                                                List.of(doc("$gte", List.of("$precipitacionMm", 1)), 1, 0))),
                                        "humedadRelativa", doc("$avg", "$humedadRelativa"))),
                                doc("$lookup", doc("from", Colecciones.FINCAS, "localField", "_id",
                                        "foreignField", "_id", "as", "finca")),
                                doc("$lookup", doc("from", Colecciones.LOTES, "localField", "_id",
                                        "foreignField", "finca.fincaId", "as", "lotes")),
                                doc("$project", doc("_id", 0, "fincaId", "$_id",
                                        "finca", doc("$first", "$finca.nombre"),
                                        "municipio", doc("$first", "$finca.municipio"),
                                        "altitudMsnm", doc("$first", "$finca.altitudMsnm"),
                                        "registros", 1, "diasLluvia", 1,
                                        "temperaturaMin", doc("$round", List.of("$temperaturaMin", 1)),
                                        "temperaturaMax", doc("$round", List.of("$temperaturaMax", 1)),
                                        "lluviaMm", doc("$round", List.of("$lluviaMm", 0)),
                                        "humedadRelativa", doc("$round", List.of("$humedadRelativa", 0)),
                                        "lotes", doc("$size", "$lotes"),
                                        "puntajePromedio", doc("$round", List.of(
                                                doc("$avg", "$lotes.resumenCatas.puntajePromedio"), 2)))),
                                doc("$sort", doc("lluviaMm", -1))),
                        "porMes", List.of(
                                doc("$group", doc("_id", doc("fincaId", "$fincaId", "mes", doc("$dateToString",
                                                doc("format", "%Y-%m", "date", "$fecha"))),
                                        "temperaturaMin", doc("$avg", "$temperaturaMinC"),
                                        "temperaturaMax", doc("$avg", "$temperaturaMaxC"),
                                        "lluviaMm", doc("$sum", "$precipitacionMm"))),
                                doc("$lookup", doc("from", Colecciones.FINCAS, "localField", "_id.fincaId",
                                        "foreignField", "_id", "as", "finca")),
                                doc("$project", doc("_id", 0, "fincaId", "$_id.fincaId", "mes", "$_id.mes",
                                        "finca", doc("$first", "$finca.nombre"),
                                        "municipio", doc("$first", "$finca.municipio"),
                                        "temperaturaMin", doc("$round", List.of("$temperaturaMin", 1)),
                                        "temperaturaMax", doc("$round", List.of("$temperaturaMax", 1)),
                                        "lluviaMm", doc("$round", List.of("$lluviaMm", 0)))),
                                doc("$sort", doc("mes", 1, "municipio", 1))))))).getFirst();
        Map<String, Object> reporte = new LinkedHashMap<>();
        reporte.put("desde", inicio);
        reporte.put("hasta", fin);
        resultado.forEach((clave, valor) -> reporte.put(clave, limpiar(valor)));
        return reporte;
    }

    /** Clasificación de clientes por ventas y patrones de consumo de cada grupo. */
    public Map<String, Object> clientes(LocalDate desde, LocalDate hasta) {
        List<Document> porCliente = agregar(Colecciones.PEDIDOS, List.of(
                doc("$match", doc("estado", doc("$in", ESTADOS_VENTA), "clienteId", doc("$ne", null),
                        "fecha", rango(desde, hasta))),
                doc("$unwind", "$items"),
                doc("$group", doc("_id", "$clienteId",
                        "pedidos", doc("$addToSet", "$_id"),
                        "totalComprado", doc("$sum", "$items.subtotal"),
                        "bolsas", doc("$sum", "$items.cantidad"),
                        "amargorPromedio", doc("$avg", "$items.amargor"),
                        "acidezPromedio", doc("$avg", "$items.acidez"),
                        "cuerpoPromedio", doc("$avg", "$items.cuerpo"),
                        "perfiles", doc("$push", "$items.perfilTueste"),
                        "presentaciones", doc("$push", doc("$concat", List.of(doc("$toString", "$items.gramos"),
                                " g ", "$items.molienda"))),
                        "canales", doc("$addToSet", "$canal"))),
                doc("$lookup", doc("from", Colecciones.CLIENTES, "localField", "_id", "foreignField", "_id",
                        "as", "cliente")),
                doc("$set", doc("cliente", doc("$first", "$cliente"))),
                doc("$project", doc("_id", 0, "clienteId", "$_id", "nombre", "$cliente.nombre",
                        "municipio", "$cliente.municipio", "fechaNacimiento", "$cliente.fechaNacimiento",
                        "pedidos", doc("$size", "$pedidos"), "totalComprado", 1, "bolsas", 1, "amargorPromedio", 1,
                        "acidezPromedio", 1, "cuerpoPromedio", 1, "perfiles", 1, "presentaciones", 1, "canales", 1)),
                doc("$sort", doc("totalComprado", -1))));

        int total = porCliente.size();
        List<Map<String, Object>> clientes = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            Document d = porCliente.get(i);
            // Segmentos por valor: 20 % que más compra, 30 % siguiente y el resto.
            String segmento = i < Math.ceil(total * 0.2) ? "A" : i < Math.ceil(total * 0.5) ? "B" : "C";
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("segmento", segmento);
            fila.put("clienteId", d.get("clienteId").toString());
            fila.put("nombre", d.getString("nombre"));
            fila.put("municipio", d.getString("municipio"));
            fila.put("grupoEdad", grupoEdad(d.getDate("fechaNacimiento"), hasta));
            fila.put("pedidos", d.get("pedidos"));
            fila.put("bolsas", d.get("bolsas"));
            fila.put("totalComprado", redondear(((Number) d.get("totalComprado")).doubleValue()));
            fila.put("perfilPreferido", moda(d.getList("perfiles", String.class)));
            fila.put("presentacionPreferida", moda(d.getList("presentaciones", String.class)));
            fila.put("amargorPromedio", redondear(numero(d, "amargorPromedio")));
            fila.put("acidezPromedio", redondear(numero(d, "acidezPromedio")));
            fila.put("cuerpoPromedio", redondear(numero(d, "cuerpoPromedio")));
            fila.put("canales", d.getList("canales", String.class));
            fila.put("perfiles", d.getList("perfiles", String.class));
            fila.put("presentacionesCompradas", d.getList("presentaciones", String.class));
            clientes.add(fila);
        }
        Map<String, Object> reporte = new LinkedHashMap<>();
        reporte.put("desde", desde);
        reporte.put("hasta", hasta);
        reporte.put("patronesPorSegmento", patrones(clientes, "segmento"));
        reporte.put("patronesPorEdad", patrones(clientes, "grupoEdad"));
        clientes.forEach(c -> {
            c.remove("perfiles");
            c.remove("presentacionesCompradas");
        });
        reporte.put("clientes", clientes);
        return reporte;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> patrones(List<Map<String, Object>> clientes, String campo) {
        Map<String, List<Map<String, Object>>> grupos = clientes.stream().collect(Collectors.groupingBy(
                c -> String.valueOf(c.get(campo)), TreeMap::new, Collectors.toList()));
        List<Map<String, Object>> patrones = new ArrayList<>();
        grupos.forEach((grupo, miembros) -> {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put(campo, grupo);
            fila.put("clientes", miembros.size());
            fila.put("ventas", redondear(miembros.stream().mapToDouble(c -> (Double) c.get("totalComprado")).sum()));
            fila.put("perfilTuestePreferido", moda(miembros.stream()
                    .flatMap(c -> ((List<String>) c.get("perfiles")).stream()).toList()));
            fila.put("presentacionPreferida", moda(miembros.stream()
                    .flatMap(c -> ((List<String>) c.get("presentacionesCompradas")).stream()).toList()));
            fila.put("amargorPromedio", redondear(miembros.stream()
                    .mapToDouble(c -> (Double) c.get("amargorPromedio")).average().orElse(0)));
            patrones.add(fila);
        });
        return patrones;
    }

    private Document grupoTueste(Object id) {
        return doc("$group", doc("_id", id, "ordenes", doc("$sum", 1), "kgEntrada", doc("$sum", "$kgEntrada"),
                "kgSalida", doc("$sum", "$kgSalida"), "mermaPromedio", doc("$avg", "$mermaPorcentaje"),
                "costoKgTostadoPromedio", doc("$avg", "$costoKgTostado")));
    }

    /** Agrupa compras de café verde: kilos, valor, precio por kilo y puntaje de catación promedio. */
    private List<Document> grupoCafe(Object id, Document orden) {
        return List.of(doc("$group", doc("_id", id, "compras", doc("$sum", 1), "kg", doc("$sum", "$items.cantidad"),
                        "valor", doc("$sum", "$items.subtotal"),
                        "puntajePromedio", doc("$avg", "$items.puntajeCatacion"),
                        "precioMinimo", doc("$min", "$items.precioUnitario"),
                        "precioMaximo", doc("$max", "$items.precioUnitario"))),
                doc("$addFields", doc("precioKgPromedio", doc("$divide", List.of("$valor", "$kg")))),
                doc("$sort", orden));
    }

    private List<Document> agrupar(String campo, String nombre) {
        return List.of(doc("$group", doc("_id", campo, "pedidos", doc("$sum", 1), "ingresos", doc("$sum", "$total"))),
                doc("$project", doc("_id", 0, nombre, "$_id", "pedidos", 1, "ingresos", 1)),
                doc("$sort", doc("ingresos", -1)));
    }

    private Document rango(LocalDate desde, LocalDate hasta) {
        Document rango = new Document();
        if (desde != null) {
            rango.append("$gte", fecha(desde));
        }
        rango.append("$lte", fecha(hasta != null ? hasta : LocalDate.now().plusYears(100)));
        return rango;
    }

    private List<Document> agregar(String coleccion, List<Document> pipeline) {
        return mongo.getCollection(coleccion).aggregate(pipeline).into(new ArrayList<>());
    }

    @SuppressWarnings("unchecked")
    private Object primero(Document facet, String campo) {
        List<Document> lista = (List<Document>) facet.get(campo);
        return lista.isEmpty() ? Map.of() : lista.getFirst();
    }

    private static String clave(String sedeId, String productoId, Integer gramos, String molienda) {
        return sedeId + "|" + productoId + "|" + gramos + "|" + molienda;
    }

    private static String moda(List<String> valores) {
        return valores.stream().filter(Objects::nonNull)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    private static double numero(Document d, String campo) {
        Object valor = d.get(campo);
        return valor == null ? 0 : ((Number) valor).doubleValue();
    }

    private static String grupoEdad(Date nacimiento, LocalDate referencia) {
        if (nacimiento == null) {
            return "Sin dato";
        }
        int edad = Period.between(nacimiento.toInstant().atZone(ZoneOffset.UTC).toLocalDate(),
                referencia != null ? referencia : LocalDate.now()).getYears();
        if (edad < 30) {
            return "18-29";
        }
        if (edad < 45) {
            return "30-44";
        }
        if (edad < 60) {
            return "45-59";
        }
        return "60+";
    }
}
