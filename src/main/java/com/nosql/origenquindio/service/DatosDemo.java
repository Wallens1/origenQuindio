package com.nosql.origenquindio.service;

import com.nosql.origenquindio.config.Colecciones;
import com.nosql.origenquindio.config.OrigenProperties;
import com.nosql.origenquindio.dto.*;
import com.nosql.origenquindio.entity.*;
import com.nosql.origenquindio.exception.ReglaNegocioException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

/**
 * Carga doce meses de operación de ejemplo usando los mismos servicios de la API: fincas con su clima diario,
 * compras con precios variables, dos cataciones por lote, tueste, empaque, traslados, ventas según el perfil de cada
 * cliente (con más demanda en temporada alta en Salento y Filandia), suscripciones, devoluciones y la revisión de
 * frescura. Los datos son inventados.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DatosDemo {

    private static final int MESES = 12;

    private final MongoTemplate mongo;
    private final OrigenProperties propiedades;
    private final UsuarioService usuarioService;
    private final FincaService fincaService;
    private final CataService cataService;
    private final SedeService sedeService;
    private final ProveedorService proveedorService;
    private final CompraService compraService;
    private final TuesteService tuesteService;
    private final ProductoService productoService;
    private final EmpaqueService empaqueService;
    private final InventarioService inventarioService;
    private final ClienteService clienteService;
    private final PedidoService pedidoService;
    private final SuscripcionService suscripcionService;
    private final DevolucionService devolucionService;
    private final CalidadService calidadService;

    /** Colecciones del sistema que ya tienen documentos. La carga solo corre si la lista está vacía. */
    public List<String> coleccionesConDatos() {
        return Arrays.stream(Colecciones.TODAS)
                .filter(c -> mongo.collectionExists(c) && mongo.exists(new Query(), c))
                .toList();
    }

    public boolean hayDatos() {
        return !coleccionesConDatos().isEmpty();
    }

    /** Una finca de ejemplo: datos del predio, su proveedor y el café que se vende con su nombre. */
    private record DatosFinca(String finca, String municipio, String vereda, String productor, String correo,
            double longitud, double latitud, int altitud, double hectareas, String variedad, Proceso proceso,
            List<String> certificaciones, double precioBase, String producto, PerfilTueste tueste, int amargor,
            int acidez, int cuerpo, List<String> notas, double precio250) {
    }

    private record Origen(Finca finca, Proveedor proveedor, DatosFinca datos, Producto producto) {
    }

    /** Preferencias de compra de un cliente: café, tamaño, molienda y tienda habitual. */
    private record Perfil(Cliente cliente, int origen, int gramos, Molienda molienda, Sede tienda) {
    }

    public Map<String, Object> cargar(LocalDate hoy) {
        Random azar = new Random(7);
        Usuario tostador = usuarioService.crear(new UsuarioRequest("Laura Tostadora", "tostador@origenquindio.co",
                "tostador-2026", null, Rol.TOSTADOR));
        Usuario catador = usuarioService.crear(new UsuarioRequest("Diana Catadora", "catador@origenquindio.co",
                "catador-2026", null, Rol.CATADOR));
        Usuario catadorInvitado = usuarioService.crear(new UsuarioRequest("Óscar Catador", "oscar@origenquindio.co",
                "catador-2026", null, Rol.CATADOR));

        Sede planta = sedeService.crear(new SedeRequest("Planta Armenia", TipoSede.PLANTA, "Armenia",
                "Zona industrial", false));
        List<Sede> tiendas = List.of(
                sedeService.crear(new SedeRequest("Tienda Armenia", TipoSede.TIENDA, "Armenia", "Calle 21 #14-30", false)),
                sedeService.crear(new SedeRequest("Tienda Calarcá", TipoSede.TIENDA, "Calarcá", "Carrera 25 #39-10", false)),
                sedeService.crear(new SedeRequest("Tienda Salento", TipoSede.TIENDA, "Salento", "Calle Real #6-20", true)),
                sedeService.crear(new SedeRequest("Tienda Filandia", TipoSede.TIENDA, "Filandia", "Carrera 6 #7-15", true)));
        Sede enLinea = sedeService.crear(new SedeRequest("Tienda en línea", TipoSede.EN_LINEA, "Armenia", null, false));
        List<Sede> puntosDeVenta = new ArrayList<>(tiendas);
        puntosDeVenta.add(enLinea);
        List<Sede> turisticas = tiendas.stream().filter(Sede::isTuristica).toList();

        List<DatosFinca> fincas = List.of(
                new DatosFinca("Finca La Palma", "Pijao", "La Mariela", "Héctor Ospina", "hector@fincalapalma.co",
                        -75.70, 4.33, 1750, 6.0, "Castillo", Proceso.LAVADO, List.of("Rainforest Alliance"), 21500,
                        "Pijao Lavado", PerfilTueste.MEDIO, 3, 4, 3, List.of("panela", "naranja"), 26000),
                new DatosFinca("Finca El Edén", "Génova", "San Juan", "Rosa Cardona", "rosa@fincaeleden.co",
                        -75.79, 4.21, 1900, 4.5, "Caturra", Proceso.HONEY, List.of(), 24000,
                        "Génova Honey", PerfilTueste.CLARO, 2, 5, 3, List.of("durazno", "miel"), 31000),
                new DatosFinca("Finca Buenavista Alta", "Buenavista", "El Balso", "Jorge Quintero",
                        "jorge@buenavistaalta.co", -75.74, 4.36, 1600, 8.0, "Colombia", Proceso.NATURAL,
                        List.of("Orgánico"), 23000, "Buenavista Natural", PerfilTueste.MEDIO, 2, 4, 4,
                        List.of("frutos rojos", "cacao"), 29000),
                new DatosFinca("Finca La Cristalina", "Córdoba", "Río Verde", "Amparo Giraldo",
                        "amparo@lacristalina.co", -75.69, 4.39, 1550, 5.0, "Castillo", Proceso.LAVADO, List.of(),
                        19500, "Córdoba Oscuro", PerfilTueste.OSCURO, 5, 2, 5, List.of("chocolate amargo", "nuez"),
                        23000),
                new DatosFinca("Finca Las Acacias", "Filandia", "La Cauchera", "Gilberto Arango",
                        "gilberto@lasacacias.co", -75.66, 4.68, 1950, 3.5, "Caturra", Proceso.LAVADO,
                        List.of("Café de Colombia"), 25000, "Filandia de Altura", PerfilTueste.CLARO, 2, 5, 2,
                        List.of("flores", "limón"), 33000));
        List<Origen> origenes = new ArrayList<>();
        for (DatosFinca d : fincas) {
            Usuario productor = usuarioService.crear(new UsuarioRequest(d.productor(), d.correo(), "productor-2026",
                    null, Rol.PRODUCTOR));
            Finca finca = fincaService.crear(new FincaRequest(d.finca().replace("Finca ", ""), productor.getId(),
                    d.municipio(), d.vereda(), d.longitud(), d.latitud(), d.altitud(), d.hectareas(),
                    List.of(d.variedad(), "Castillo")));
            Proveedor proveedor = proveedorService.crear(new ProveedorRequest(TipoProveedor.FINCA, d.finca(), null,
                    d.productor(), "3120000000", d.correo(), d.municipio(), d.vereda(), finca.getId(), d.productor(),
                    d.altitud(), List.of("Castillo", "Caturra", "Colombia"), List.of(d.proceso()),
                    d.certificaciones(), List.of(), "Entrega en planta, sacos de 60 kg", "Contado contra entrega", 0));
            origenes.add(new Origen(finca, proveedor, d, producto(d)));
        }
        int registrosClima = cargarClima(origenes, hoy, azar);

        Proveedor empaques = proveedorService.crear(new ProveedorRequest(TipoProveedor.INSUMOS, "Empaques del Eje",
                "900123456-1", "Carlos Mejía", "3001234567", "ventas@empaquesdeleje.co", "Armenia", null, null, null,
                null, null, null, null, List.of(
                        new ProductoOfrecidoRequest("BOLSA-250", "Bolsa con válvula 250 g", "unidad", 900.0),
                        new ProductoOfrecidoRequest("BOLSA-500", "Bolsa con válvula 500 g", "unidad", 1300.0),
                        new ProductoOfrecidoRequest("BOLSA-1000", "Bolsa con válvula 1 kg", "unidad", 1800.0),
                        new ProductoOfrecidoRequest("ETIQUETA", "Etiqueta impresa", "unidad", 150.0)),
                "Entrega en planta a los 5 días", "Crédito a 30 días", 30));

        String[][] datosClientes = {
                {"Valentina Restrepo", "1094001001", "1998-03-14", "Armenia"},
                {"Andrés Giraldo", "1094001002", "1985-07-22", "Calarcá"},
                {"Camila Ocampo", "1094001003", "2001-11-02", "Armenia"},
                {"Julián Marín", "1094001004", "1972-01-30", "Salento"},
                {"Luisa Fernanda Arias", "1094001005", "1990-05-18", "Filandia"},
                {"Mateo Henao", "1094001006", "1995-09-09", "Armenia"},
                {"Sofía Cárdenas", "1094001007", "1966-12-12", "Calarcá"},
                {"Daniel Zuluaga", "1094001008", "1988-04-25", "Armenia"},
                {"Paula Londoño", "1094001009", "2003-06-06", "Salento"},
                {"Ricardo Muñoz", "1094001010", "1958-08-19", "Filandia"},
                {"Natalia Vélez", "1094001011", "1993-02-27", "Armenia"},
                {"Felipe Castaño", "1094001012", "1979-10-03", "Calarcá"},
                {"Mariana Botero", "1094001013", "1984-09-15", "Salento"},
                {"Esteban Cifuentes", "1094001014", "2000-01-21", "Filandia"},
                {"Gloria Patiño", "1094001015", "1961-04-08", "Armenia"},
                {"Sebastián Rendón", "1094001016", "1997-12-01", "Calarcá"}};
        int[] gramosPerfil = {250, 250, 500, 250, 1000, 250, 500, 250};
        List<Perfil> perfiles = new ArrayList<>();
        for (int i = 0; i < datosClientes.length; i++) {
            String[] c = datosClientes[i];
            Sede habitual = tiendas.stream().filter(t -> t.getMunicipio().equals(c[3])).findFirst()
                    .orElse(tiendas.getFirst());
            Cliente cliente = clienteService.crear(new ClienteRequest(c[0], c[1], LocalDate.parse(c[2]), c[3],
                    "310" + c[1].substring(4), "cliente" + (i + 1) + "@correo.co", "Calle " + (10 + i) + " #" + i
                    + "-20, " + c[3], habitual.getId()));
            int gramos = gramosPerfil[i % gramosPerfil.length];
            Molienda molienda = gramos == 250 && i % 3 == 0 ? Molienda.MOLIDO : Molienda.GRANO;
            perfiles.add(new Perfil(cliente, i % origenes.size(), gramos, molienda,
                    i % 4 == 0 ? enLinea : habitual));
        }

        int pedidos = 0;
        int catas = 0;
        for (int mes = 0; mes < MESES; mes++) {
            LocalDate inicio = hoy.minusDays(30L * (MESES - mes));
            boolean temporadaAlta = propiedades.temporada().mesesAlta().contains(inicio.plusDays(15).getMonthValue());
            int compras = temporadaAlta ? 3 : 2;
            compraService.crear(new CompraRequest(empaques.getId(), inicio, List.of(
                    insumo("BOLSA-250", 160 * compras, 900), insumo("BOLSA-500", 45 * compras, 1300 + mes * 10),
                    insumo("BOLSA-1000", 22 * compras, 1800), insumo("ETIQUETA", 230 * compras, 150))));
            for (int j = 0; j < compras; j++) {
                Origen origen = origenes.get((mes * 2 + j) % origenes.size());
                double humedad = mes == MESES - 1 && j == 1 ? 13.1 : 10.8 + azar.nextDouble();
                // Precio por kilo: tendencia al alza, ciclo de cosecha y variación de cada negociación.
                double precio = origen.datos().precioBase() + mes * 380
                        + 900 * Math.sin(2 * Math.PI * inicio.getMonthValue() / 12.0) + azar.nextInt(700);
                Compra compra = compraService.crear(new CompraRequest(origen.proveedor().getId(), inicio, List.of(
                        new ItemCompraRequest(TipoInventario.CAFE_VERDE, null, null, 120.0, (double) Math.round(precio),
                                origen.datos().variedad(), origen.datos().proceso(), Math.round(humedad * 10) / 10.0,
                                84 + azar.nextInt(30) / 10.0, inicio.minusDays(40)))));
                String loteId = compra.getItems().getFirst().getLoteId();
                for (Usuario quien : List.of(catador, catadorInvitado)) {
                    cataService.crear(cata(loteId, quien.getId(), inicio.plusDays(1), origen.datos().altitud(),
                            azar));
                    catas++;
                }
                Existencia verde = inventarioService.listar(planta.getId(), TipoInventario.CAFE_VERDE, null, false)
                        .stream().filter(e -> e.getLoteId().equals(loteId)).findFirst().orElseThrow();
                OrdenTueste orden = tuesteService.crear(new TuesteRequest(verde.getId(), inicio.plusDays(2),
                        origen.producto().getPerfil().getTueste(), tostador.getId(), 100.0));
                orden = tuesteService.cerrar(orden.getId(), 82 + azar.nextInt(40) / 10.0);
                for (Object[] p : new Object[][] {{250, Molienda.GRANO, 80}, {250, Molienda.MOLIDO, 60},
                        {500, Molienda.GRANO, 40}, {1000, Molienda.GRANO, 20}}) {
                    Empaque empaque = empaqueService.crear(new EmpaqueRequest(orden.getExistenciaTostadoId(),
                            origen.producto().getId(), (Integer) p[0], (Molienda) p[1], (Integer) p[2], null, null,
                            inicio.plusDays(3)));
                    // En temporada alta las tiendas turísticas reciben el doble que las demás.
                    List<Sede> destinos = new ArrayList<>(puntosDeVenta);
                    if (temporadaAlta) {
                        destinos.addAll(turisticas);
                    }
                    int porSede = (Integer) p[2] / destinos.size();
                    for (Sede sede : destinos) {
                        inventarioService.trasladar(new TrasladoRequest(empaque.getExistenciaId(), sede.getId(),
                                porSede));
                    }
                }
            }
            int ventas = 26 + (temporadaAlta ? 18 : 0);
            for (int v = 0; v < ventas; v++) {
                LocalDate fecha = inicio.plusDays(5 + azar.nextInt(24));
                if (fecha.isAfter(hoy)) {
                    fecha = hoy;
                }
                Perfil perfil = azar.nextInt(4) > 0 ? perfiles.get(azar.nextInt(perfiles.size())) : null;
                Sede sede;
                if (v >= 26) {
                    sede = turisticas.get(azar.nextInt(turisticas.size()));
                } else if (perfil != null && azar.nextInt(10) < 7) {
                    sede = perfil.tienda();
                } else {
                    sede = puntosDeVenta.get(azar.nextInt(puntosDeVenta.size()));
                }
                boolean enLineaPedido = sede.getTipo() == TipoSede.EN_LINEA;
                if (enLineaPedido && perfil == null) {
                    perfil = perfiles.get(azar.nextInt(perfiles.size()));
                }
                List<ItemPedidoRequest> items = new ArrayList<>();
                for (int k = 0; k <= azar.nextInt(2); k++) {
                    boolean habitual = perfil != null && azar.nextInt(10) < 7;
                    Origen origen = origenes.get(habitual ? perfil.origen() : azar.nextInt(origenes.size()));
                    int[] gramos = {250, 250, 250, 500, 1000};
                    int g = habitual ? perfil.gramos() : gramos[azar.nextInt(gramos.length)];
                    Molienda molienda = habitual ? perfil.molienda()
                            : g == 250 && azar.nextBoolean() ? Molienda.MOLIDO : Molienda.GRANO;
                    if (items.stream().noneMatch(i -> i.productoId().equals(origen.producto().getId())
                            && i.gramos() == g && i.molienda() == molienda)) {
                        items.add(new ItemPedidoRequest(origen.producto().getId(), g, molienda, 1 + azar.nextInt(2)));
                    }
                }
                try {
                    Pedido pedido = pedidoService.crear(new PedidoRequest(
                            perfil != null ? perfil.cliente().getId() : null, sede.getId(),
                            enLineaPedido ? Canal.EN_LINEA : Canal.TIENDA,
                            enLineaPedido ? TipoEntrega.DOMICILIO : TipoEntrega.RECOGIDA, null, fecha, items));
                    if (enLineaPedido) {
                        pedidoService.cambiarEstado(pedido.getId(), EstadoPedido.DESPACHADO);
                    }
                    pedidoService.cambiarEstado(pedido.getId(), EstadoPedido.ENTREGADO);
                    pedidos++;
                } catch (ReglaNegocioException e) {
                    log.debug("Venta de ejemplo omitida: {}", e.getMessage());
                }
            }
        }

        // Facturas: se pagan las que ya vencieron, salvo la más reciente.
        compraService.listar(null, false, null, hoy.minusDays(31)).stream().skip(1)
                .forEach(c -> compraService.pagar(c.getId(), c.getFechaVencimiento()));

        List<Pedido> vendidos = pedidoService.listar(null, null, EstadoPedido.ENTREGADO, null, null, null);
        MotivoDevolucion[] motivos = {MotivoDevolucion.ERROR_PEDIDO, MotivoDevolucion.EMPAQUE_DANADO,
                MotivoDevolucion.CALIDAD};
        for (int i = 0; i < motivos.length && i * 3 < vendidos.size(); i++) {
            Pedido pedido = vendidos.get(i * 3);
            Pedido.Item item = pedido.getItems().getFirst();
            try {
                devolucionService.crear(new DevolucionRequest(pedido.getId(), motivos[i],
                        motivos[i] == MotivoDevolucion.EMPAQUE_DANADO ? Resolucion.REEMPLAZO : Resolucion.REEMBOLSO,
                        pedido.getFecha(), List.of(new ItemDevolucionRequest(item.getProductoId(), item.getGramos(),
                                item.getMolienda(), 1)), "Registro de ejemplo"));
            } catch (ReglaNegocioException e) {
                log.debug("Devolución de ejemplo omitida: {}", e.getMessage());
            }
        }

        suscripcionService.crear(new SuscripcionRequest(perfiles.get(0).cliente().getId(), null, "honey", 250,
                Molienda.MOLIDO, 2, Frecuencia.MENSUAL, enLinea.getId(), TipoEntrega.DOMICILIO, null, hoy.plusDays(1)));
        suscripcionService.crear(new SuscripcionRequest(perfiles.get(3).cliente().getId(),
                origenes.get(3).producto().getId(), null, 500, Molienda.GRANO, 1, Frecuencia.QUINCENAL,
                tiendas.get(2).getId(), TipoEntrega.RECOGIDA, null, hoy));
        Suscripcion pausada = suscripcionService.crear(new SuscripcionRequest(perfiles.get(6).cliente().getId(), null,
                "pijao", 250, Molienda.GRANO, 1, Frecuencia.MENSUAL, tiendas.get(1).getId(), TipoEntrega.RECOGIDA,
                null, hoy.plusDays(10)));
        suscripcionService.pausar(pausada.getId(), hoy.plusMonths(1));
        Map<String, Object> suscripciones = suscripcionService.generar(hoy);
        Map<String, Object> revision = calidadService.revisar(hoy);

        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("pedidosDeVenta", pedidos);
        resumen.put("catas", catas);
        resumen.put("registrosClima", registrosClima);
        resumen.put("suscripciones", suscripciones);
        resumen.put("revisionFrescura", revision);
        log.info("Datos de ejemplo cargados: {}", resumen);
        return resumen;
    }

    /**
     * Un año de clima diario por finca. La temperatura baja con la altitud y la lluvia sigue las dos temporadas
     * lluviosas del Quindío (abril-mayo y octubre-noviembre).
     */
    private int cargarClima(List<Origen> origenes, LocalDate hoy, Random azar) {
        List<RegistroClima> registros = new ArrayList<>();
        for (Origen origen : origenes) {
            double media = 27.5 - 0.0055 * origen.datos().altitud();
            for (LocalDate dia = hoy.minusDays(364); !dia.isAfter(hoy); dia = dia.plusDays(1)) {
                int mes = dia.getMonthValue();
                boolean lluviosa = mes == 4 || mes == 5 || mes == 10 || mes == 11;
                double lluvia = azar.nextDouble() < (lluviosa ? 0.65 : 0.35) ? -Math.log(1 - azar.nextDouble())
                        * (lluviosa ? 14 : 7) : 0;
                double minima = media - 4 - azar.nextDouble() * 1.5;
                double maxima = media + 4.5 + azar.nextDouble() * 2 - (lluvia > 10 ? 1.5 : 0);
                registros.add(RegistroClima.builder().fincaId(origen.finca().getId()).fecha(dia)
                        .temperaturaMinC(redondear(minima)).temperaturaMaxC(redondear(maxima))
                        .precipitacionMm(redondear(lluvia))
                        .humedadRelativa(redondear(Math.min(98, 72 + lluvia * 0.8 + azar.nextDouble() * 8)))
                        .fuente("Estación de la finca").build());
            }
        }
        mongo.insertAll(registros);
        return registros.size();
    }

    /** Catación con puntajes alrededor de 8; las fincas más altas tienden a puntuar mejor. */
    private static CataRequest cata(String loteId, String catadorId, LocalDate fecha, int altitud, Random azar) {
        double base = 7.4 + (altitud - 1500) / 1000.0;
        double[] a = new double[10];
        for (int i = 0; i < a.length; i++) {
            a[i] = Math.min(10, Math.round((base + azar.nextDouble() * 0.9) * 4) / 4.0);
        }
        a[6] = 10;
        a[7] = 10;
        a[8] = 10;
        return new CataRequest(loteId, catadorId, fecha, new AtributosCata(a[0], a[1], a[2], a[3], a[4], a[5],
                a[6], a[7], a[8], a[9]), azar.nextInt(3) == 0 ? 2.0 : 0.0, List.of("Registro de ejemplo"));
    }

    private Producto producto(DatosFinca d) {
        return productoService.crear(new ProductoRequest(d.producto(), d.municipio() + ", "
                + d.proceso().name().toLowerCase(), "Café de especialidad de " + d.finca() + ", " + d.municipio(),
                new PerfilSaborRequest(d.tueste(), d.amargor(), d.acidez(), d.cuerpo(), d.notas()), List.of(
                        new PresentacionRequest(250, Molienda.GRANO, d.precio250(), 10),
                        new PresentacionRequest(250, Molienda.MOLIDO, d.precio250(), 8),
                        new PresentacionRequest(500, Molienda.GRANO, d.precio250() * 1.85, 5),
                        new PresentacionRequest(1000, Molienda.GRANO, d.precio250() * 3.4, 3)), true));
    }

    private static double redondear(double valor) {
        return Math.round(valor * 10) / 10.0;
    }

    private static ItemCompraRequest insumo(String codigo, double cantidad, double precio) {
        return new ItemCompraRequest(TipoInventario.INSUMO, codigo, null, cantidad, precio, null, null, null, null,
                null);
    }
}
