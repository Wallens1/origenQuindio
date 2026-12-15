import { get, qs, catalogo } from '../api.js';
import {
  h, vaciar, encabezado, panel, estado, nombre, opcionesEnum, esqueleto, errorCarga, barraFiltros, fmt, hoy,
  presentacion, tablaSimple, pestanas,
} from '../ui.js';
import { barras, lineas, SERIES } from '../graficas.js';

const REPORTES = [
  ['inventario', 'Inventario'], ['costo-inventario', 'Costo del inventario'], ['ventas', 'Ventas'], ['proveedores', 'Proveedores'],
  ['produccion', 'Producción'], ['calidad', 'Calidad'], ['fincas', 'Fincas'], ['clima', 'Clima'], ['clientes', 'Clientes'],
];

const cuerpo = (...hijos) => h('div', { class: 'panel-cuerpo' }, hijos);
const cifras = (pares) => h('div', { class: 'resumen-dia' }, pares.map(([k, v]) => h('div', {}, h('span', { class: 'suave pequeno', text: k }), h('span', { class: 'cifra', text: v }))));
const presentacionDe = (f) => presentacion(f.gramos, f.molienda);

export default {
  ruta: 'reportes', titulo: 'Reportes', grupo: 'Calidad y análisis', icono: 'chart-column',
  async render(el, [reporte = 'ventas']) {
    const [sedes, productos] = await Promise.all([catalogo.sedes(), catalogo.productos(null)]);
    const zona = h('div');
    vaciar(el,
      encabezado({
        titulo: 'Reportes', foto: 'tostadora',
      }),
      pestanas(REPORTES.map(([id, texto]) => ({ id, texto })), reporte, (id) => { history.replaceState(null, '', `#/reportes/${id}`); mostrar(id); }),
      zona);

    function mostrar(id) {
      const filtros = FILTROS[id]?.() || null;
      const resultado = h('div', { class: 'seccion' });
      const cargar = async () => {
        vaciar(resultado, panel({ cuerpo: esqueleto(6) }));
        try {
          const datos = await get(`/api/reportes/${id}` + qs(filtros?.valores() || {}));
          vaciar(resultado, VISTAS[id](datos));
        } catch (e) {
          vaciar(resultado, panel({ cuerpo: errorCarga(e, cargar) }));
        }
      };
      if (filtros) filtros.addEventListener('change', cargar);
      vaciar(zona, filtros, resultado);
      cargar();
    }

    const rango = (dias) => [
      { nombre: 'desde', etiqueta: 'Desde', tipo: 'date', valor: hoy(-dias) },
      { nombre: 'hasta', etiqueta: 'Hasta', tipo: 'date', valor: hoy() },
    ];
    const FILTROS = {
      inventario: () => barraFiltros([{ nombre: 'productoId', etiqueta: 'Producto', tipo: 'select', opciones: productos.map((p) => ({ valor: p.id, texto: p.nombre })), vacioTexto: 'Todos los productos' }], () => {}),
      ventas: () => barraFiltros([...rango(180),
        { nombre: 'sedeId', etiqueta: 'Sede', tipo: 'select', opciones: sedes.filter((s) => s.tipo !== 'PLANTA').map((s) => ({ valor: s.id, texto: s.nombre })), vacioTexto: 'Todas' },
        { nombre: 'canal', etiqueta: 'Canal', tipo: 'select', opciones: opcionesEnum(['TIENDA', 'EN_LINEA', 'SUSCRIPCION']), vacioTexto: 'Todos' }], () => {}),
      produccion: () => barraFiltros(rango(180), () => {}),
      calidad: () => barraFiltros([{ nombre: 'fecha', etiqueta: 'Revisar frescura al', tipo: 'date', valor: hoy() }, ...rango(180)], () => {}),
      fincas: () => barraFiltros([{ nombre: 'anio', etiqueta: 'Año', tipo: 'select', sinVacio: true, requerido: true, valor: String(new Date().getFullYear()), opciones: [0, 1, 2].map((k) => { const a = new Date().getFullYear() - k; return { valor: a, texto: String(a) }; }) }], () => {}),
      clientes: () => barraFiltros(rango(365), () => {}),
      clima: () => barraFiltros(rango(364), () => {}),
    };

    const VISTAS = {
      inventario(d) {
        const filas = Object.values(d.stockPorSede).flat();
        const porSede = Object.entries(d.stockPorSede).map(([sede, xs]) => ({ etiqueta: sede, valor: xs.reduce((s, x) => s + x.bolsas, 0) }));
        return [
          h('div', { class: 'rejilla-2' },
            panel({ titulo: 'Bolsas por sede', cuerpo: cuerpo(barras(porSede, { formato: (n) => `${fmt.num(n)} bolsas` })) }),
            panel({
              titulo: 'Por debajo del mínimo',
              cuerpo: tablaSimple([['Sede', 'sede'], ['Producto', 'producto'], ['Presentación', presentacionDe], ['Hay', (f) => fmt.num(f.bolsas), true], ['Faltan', (f) => h('strong', { text: fmt.num(f.faltan) }), true]],
                d.bajoStockMinimo, { ic: 'circle-check', titulo: 'Todas las tiendas cumplen el mínimo', texto: '' }),
            })),
          panel({
            titulo: 'Existencias de producto terminado',
            cuerpo: tablaSimple([['Sede', 'sede'], ['Producto', 'producto'], ['Presentación', presentacionDe], ['Bolsas', (f) => fmt.num(f.bolsas), true],
              ['En promoción', (f) => (f.enPromocion ? estado(`${fmt.num(f.enPromocion)}`, 'alerta', 'tag') : '—'), true], ['Tueste más antiguo', (f) => fmt.fecha(f.tuesteMasAntiguo)]], filas),
          })];
      },
      'costo-inventario'(d) {
        return [
          h('div', { class: 'rejilla-2' },
            panel({
              titulo: 'Valor del inventario al costo', cuerpo: [cifras([['Total', fmt.pesos(d.costoTotal)]]),
                cuerpo(barras(d.porTipo.map((t) => ({ etiqueta: nombre(t.tipo), valor: t.costo, detalle: [`${fmt.num(t.existencias)} existencias`] })), { formato: fmt.pesos }))],
            }),
            panel({
              titulo: 'Margen por presentación', texto: 'Precio de venta contra el costo real promedio de empacar cada bolsa.',
              cuerpo: cuerpo(barras(d.margenPorProducto.map((m) => ({ etiqueta: `${m.producto} ${presentacionDe(m)}`, valor: m.margenPorcentaje, color: 'var(--serie-2)', detalle: [`Precio ${fmt.pesos(m.precio)}`, `Costo ${fmt.pesos(m.costoProduccion)}`] })), { formato: fmt.pct })),
            })),
          panel({
            titulo: 'Detalle de márgenes',
            cuerpo: tablaSimple([['Producto', 'producto'], ['Presentación', presentacionDe], ['Precio', (m) => fmt.pesos(m.precio), true], ['Costo', (m) => fmt.pesos(m.costoProduccion), true],
              ['Margen', (m) => fmt.pesos(m.margen), true], ['Margen %', (m) => fmt.pct(m.margenPorcentaje), true]], d.margenPorProducto),
          })];
      },
      ventas(d) {
        const t = d.totales || {};
        const vendidos = (xs) => tablaSimple([['Producto', 'producto'], ['Presentación', presentacionDe], ['Bolsas', (f) => fmt.num(f.bolsas), true], ['Ingresos', (f) => fmt.pesos(f.ingresos), true]], xs);
        const grupo = (xs, campo, f = (x) => x) => barras(xs.map((x) => ({ etiqueta: f(x[campo]) ?? '—', valor: x.ingresos, detalle: [`${fmt.num(x.pedidos)} pedidos`] })), { formato: fmt.pesos });
        return [
          panel({
            titulo: `Ventas del ${fmt.fecha(d.desde)} al ${fmt.fecha(d.hasta)}`,
            cuerpo: cifras([['Pedidos', fmt.num(t.pedidos || 0)], ['Ingresos', fmt.pesos(t.ingresos || 0)], ['Costo de lo vendido', fmt.pesos(t.costo || 0)], ['Margen bruto', fmt.pesos((t.ingresos || 0) - (t.costo || 0))]]),
          }),
          h('div', { class: 'rejilla-3' },
            panel({ titulo: 'Por tienda', cuerpo: cuerpo(grupo(d.porTienda, 'tienda')) }),
            panel({ titulo: 'Por canal', cuerpo: cuerpo(grupo(d.porCanal, 'canal', nombre)) }),
            panel({ titulo: 'Por temporada', texto: 'Alta: enero, junio, julio y diciembre.', cuerpo: cuerpo(grupo(d.porTemporada, 'temporada', nombre)) })),
          h('div', { class: 'rejilla-2' },
            panel({ titulo: 'Los cinco más vendidos', cuerpo: vendidos(d.masVendidos) }),
            panel({ titulo: 'Los cinco menos vendidos', cuerpo: vendidos(d.menosVendidos) })),
          panel({ titulo: 'Todas las presentaciones vendidas', cuerpo: cuerpo(barras(d.productos.map((p) => ({ etiqueta: `${p.producto} ${presentacionDe(p)}`, valor: p.bolsas, detalle: [fmt.pesos(p.ingresos)] })), { formato: (n) => `${fmt.num(n)} bolsas` })) })];
      },
      proveedores(d) {
        return [
          panel({ titulo: 'Cuentas por pagar', cuerpo: cifras([['Saldo pendiente', fmt.pesos(d.saldoPendienteTotal)], ['Facturas vencidas', fmt.num(d.proveedores.flatMap((p) => p.facturasPendientes).filter((f) => f.vencida).length)]]) }),
          panel({
            titulo: 'Proveedores',
            cuerpo: (() => {
              const t = tablaSimple([['Proveedor', (p) => h('strong', { text: p.nombre })], ['Tipo', (p) => nombre(p.tipo)], ['Municipio', 'municipio'], ['Compras', (p) => fmt.num(p.comprasRealizadas), true],
                ['Total comprado', (p) => fmt.pesos(p.totalComprado), true], ['Última compra', (p) => fmt.fecha(p.ultimaCompra)],
                ['Por pagar', (p) => (p.saldoPendiente ? h('span', { class: 'fila' }, fmt.pesos(p.saldoPendiente), p.facturasPendientes.some((f) => f.vencida) ? estado('Vencida', 'peligro', 'triangle-alert') : null) : '—'), true]], d.proveedores);
              return t;
            })(),
          }),
          panel({
            titulo: 'Facturas pendientes',
            cuerpo: tablaSimple([['Factura', (f) => h('span', { class: 'codigo', text: f.numeroFactura })], ['Proveedor', 'proveedor'], ['Fecha', (f) => fmt.fecha(f.fecha)], ['Vence', (f) => fmt.fecha(f.vence)],
              ['Total', (f) => fmt.pesos(f.total), true], ['Estado', (f) => (f.vencida ? estado('Vencida', 'peligro', 'triangle-alert') : estado('Al día', 'alerta', 'clock'))]],
            d.proveedores.flatMap((p) => p.facturasPendientes.map((f) => ({ ...f, proveedor: p.nombre }))), { ic: 'circle-check', titulo: 'No hay facturas pendientes', texto: '' }),
          }),
          panel({
            titulo: 'Productos y precios de los proveedores de insumos',
            cuerpo: tablaSimple([['Proveedor', 'proveedor'], ['Código', (x) => h('span', { class: 'codigo', text: x.codigo })], ['Producto', 'nombre'], ['Precio', (x) => fmt.pesos(x.precio), true]],
              d.proveedores.flatMap((p) => (p.productos || []).map((x) => ({ ...x, proveedor: p.nombre })))),
          })];
      },
      produccion(d) {
        const t = d.totales || {};
        const grupo = (xs, f = (x) => x) => tablaSimple([['', (x) => h('strong', { text: f(x._id) })], ['Órdenes', (x) => fmt.num(x.ordenes), true], ['Kg verde', (x) => fmt.kg(x.kgEntrada), true],
          ['Kg tostado', (x) => fmt.kg(x.kgSalida), true], ['Merma media', (x) => fmt.pct(x.mermaPromedio), true], ['Costo kg tostado', (x) => fmt.pesos(x.costoKgTostadoPromedio), true]], xs);
        const meses = d.porMes.map((x) => x._id);
        return [
          panel({
            titulo: 'Tueste en el periodo',
            cuerpo: cifras([['Órdenes cerradas', fmt.num(t.ordenes || 0)], ['Café verde', fmt.kg(t.kgEntrada || 0)], ['Café tostado', fmt.kg(t.kgSalida || 0)],
              ['Rendimiento', t.kgEntrada ? fmt.pct((t.kgSalida / t.kgEntrada) * 100) : '—'], ['Merma media', fmt.pct(t.mermaPromedio)]]),
          }),
          panel({
            titulo: 'Kilos tostados por mes', cuerpo: cuerpo(lineas([{ nombre: 'Kg tostados', puntos: new Map(d.porMes.map((x) => [x._id, x.kgSalida])) }], meses,
              { formato: (n) => fmt.kg(Math.round(n)), etiquetaCategoria: fmt.mes })),
          }),
          h('div', { class: 'rejilla-2' },
            panel({ titulo: 'Por perfil de tueste', cuerpo: grupo(d.porPerfil, nombre) }),
            panel({ titulo: 'Por tostador', cuerpo: grupo(d.porTostador) })),
          panel({
            titulo: 'Bolsas empacadas',
            cuerpo: tablaSimple([['Producto', 'producto'], ['Presentación', presentacionDe], ['Bolsas', (x) => fmt.num(x.bolsas), true], ['Café usado', (x) => fmt.kg(x.kg), true]], d.empaque),
          })];
      },
      calidad(d) {
        const v = d.ventanaFrescura;
        return [
          panel({
            titulo: 'Próximos a salir de la ventana de frescura',
            texto: `Promoción desde el día ${v.promocionDesdeDia} después del tueste; retiro desde el día ${v.retiroDesdeDia}.`,
            cuerpo: tablaSimple([['Sede', 'sede'], ['Producto', 'descripcion'], ['Bolsas o kg', (x) => fmt.num(x.cantidad, x.cantidad % 1 ? 1 : 0), true], ['Tostado', (x) => fmt.fecha(x.fechaTueste)],
              ['Días', (x) => fmt.num(x.diasDesdeTueste), true], ['Quedan', (x) => (x.diasRestantes <= 0 ? estado('Retirar', 'peligro', 'archive') : estado(`${x.diasRestantes} días`, x.diasRestantes <= 7 ? 'alerta' : '', 'clock'))], ['Estado', (x) => estado(x.estado)]],
            d.proximosAVencer, { ic: 'circle-check', titulo: 'Todo el café está fresco', texto: '' }),
          }),
          h('div', { class: 'rejilla-2' },
            panel({ titulo: 'Bajas por motivo', cuerpo: cuerpo(barras(d.bajas.porMotivo.map((b) => ({ etiqueta: nombre(b._id), valor: b.costo, detalle: [`${fmt.num(b.registros)} registros`] })), { formato: fmt.pesos, color: 'var(--serie-5)' })) }),
            panel({ titulo: 'Destino de lo dado de baja', cuerpo: cuerpo(barras(d.bajas.porDestino.map((b) => ({ etiqueta: nombre(b._id), valor: b.costo })), { formato: fmt.pesos, color: 'var(--serie-3)' })) })),
          h('div', { class: 'rejilla-3' },
            panel({ titulo: 'Devoluciones por motivo', cuerpo: cuerpo(barras(d.devoluciones.porMotivo.map((x) => ({ etiqueta: nombre(x._id), valor: x.devoluciones })), { formato: (n) => fmt.num(n) })) }),
            panel({ titulo: 'Por tienda', cuerpo: cuerpo(barras(d.devoluciones.porTienda.map((x) => ({ etiqueta: x._id, valor: x.devoluciones })), { formato: (n) => fmt.num(n) })) }),
            panel({ titulo: 'Por producto', cuerpo: cuerpo(barras(d.devoluciones.porProducto.map((x) => ({ etiqueta: x._id, valor: x.bolsas, detalle: [fmt.pesos(x.valor)] })), { formato: (n) => `${fmt.num(n)} bolsas` })) })),
          panel({
            titulo: 'Alertas del café verde', texto: 'Humedad fuera del rango 10 % a 12,5 % o almacenado demasiado tiempo.',
            cuerpo: tablaSimple([['Lote', (a) => h('span', { class: 'codigo', text: a.lote })], ['Café', 'descripcion'], ['Kg', (a) => fmt.kg(a.kg), true], ['Días en bodega', (a) => fmt.num(a.diasAlmacenado), true], ['Motivo', (a) => estado(a.motivo, 'alerta', 'droplets')]],
              d.alertasCafeVerde, { ic: 'circle-check', titulo: 'Sin alertas', texto: '' }),
          })];
      },
      fincas(d) {
        const fila = (x) => ({ etiqueta: typeof x._id === 'object' ? `${x._id.proveedor} · ${x._id.municipio}` : nombre(x._id), valor: x.kg, detalle: [`${fmt.pesos(x.precioKgPromedio)} por kg`, `Puntaje ${fmt.num(x.puntajePromedio, 2)}`] });
        const tablaGrupo = (xs, titulo) => tablaSimple([[titulo, (x) => h('strong', { text: typeof x._id === 'object' ? x._id.proveedor : nombre(x._id) })], ['Compras', (x) => fmt.num(x.compras), true], ['Kg', (x) => fmt.kg(x.kg), true],
          ['Precio/kg', (x) => fmt.pesos(x.precioKgPromedio), true], ['Rango', (x) => `${fmt.pesos(x.precioMinimo)}–${fmt.pesos(x.precioMaximo)}`, true], ['Puntaje', (x) => fmt.num(x.puntajePromedio, 2), true]], xs);
        // Precio por kilo por mes y municipio, ponderado por los kilos comprados.
        const acumulado = new Map();
        d.evolucionPrecio.forEach((x) => {
          const k = `${x._id.municipio}|${x._id.mes}`;
          const a = acumulado.get(k) || { valor: 0, kg: 0 };
          acumulado.set(k, { valor: a.valor + x.valor, kg: a.kg + x.kg });
        });
        const meses = [...new Set(d.evolucionPrecio.map((x) => x._id.mes))].sort();
        const municipios = [...new Set(d.evolucionPrecio.map((x) => x._id.municipio))].sort().slice(0, SERIES.length);
        const series = municipios.map((m) => ({ nombre: m, puntos: new Map(meses.filter((mes) => acumulado.has(`${m}|${mes}`)).map((mes) => { const a = acumulado.get(`${m}|${mes}`); return [mes, a.valor / a.kg]; })) }));
        return [
          panel({ titulo: `Precio del café verde por kilo en ${d.anio}`, texto: 'Promedio ponderado por kilos, por municipio de origen.', cuerpo: cuerpo(lineas(series, meses, { formato: (n) => fmt.pesos(n), etiquetaCategoria: fmt.mes })) }),
          h('div', { class: 'rejilla-2' },
            panel({ titulo: 'Kilos comprados por finca', cuerpo: cuerpo(barras(d.porFinca.map(fila), { formato: fmt.kg })) }),
            panel({ titulo: 'Por municipio', cuerpo: cuerpo(barras(d.porMunicipio.map(fila), { formato: fmt.kg, color: 'var(--serie-2)' })) })),
          panel({ titulo: 'Fincas', cuerpo: tablaGrupo(d.porFinca, 'Finca') }),
          h('div', { class: 'rejilla-2' },
            panel({ titulo: 'Por variedad', cuerpo: tablaGrupo(d.porVariedad, 'Variedad') }),
            panel({ titulo: 'Por proceso', cuerpo: tablaGrupo(d.porProceso, 'Proceso') }))];
      },
      clima(d) {
        const meses = [...new Set(d.porMes.map((x) => x.mes))].sort();
        const fincas = [...new Set(d.porMes.map((x) => x.finca))].slice(0, SERIES.length);
        const serie = (campo) => fincas.map((f) => ({ nombre: f, puntos: new Map(d.porMes.filter((x) => x.finca === f).map((x) => [x.mes, x[campo]])) }));
        return [
          panel({ titulo: 'Lluvia mensual por finca', cuerpo: cuerpo(lineas(serie('lluviaMm'), meses, { formato: (n) => `${fmt.num(Math.round(n))} mm`, etiquetaCategoria: fmt.mes })) }),
          h('div', { class: 'rejilla-2' },
            panel({ titulo: 'Lluvia del periodo', cuerpo: cuerpo(barras(d.porFinca.map((x) => ({ etiqueta: `${x.finca} · ${x.municipio}`, valor: x.lluviaMm, color: 'var(--serie-2)', detalle: [`${fmt.num(x.diasLluvia)} días con lluvia`] })), { formato: (n) => `${fmt.num(n)} mm` })) }),
            panel({ titulo: 'Puntaje de catación por finca', texto: 'Promedio de las catas de los lotes comprados a cada finca.', cuerpo: cuerpo(barras(d.porFinca.filter((x) => x.puntajePromedio).map((x) => ({ etiqueta: `${x.finca} · ${fmt.num(x.altitudMsnm)} m`, valor: x.puntajePromedio, detalle: [`${fmt.num(x.lotes)} lotes`] })), { formato: (n) => fmt.num(n, 2) })) })),
          panel({
            titulo: 'Resumen por finca',
            cuerpo: tablaSimple([['Finca', (x) => h('strong', { text: x.finca })], ['Municipio', 'municipio'], ['Altitud', (x) => `${fmt.num(x.altitudMsnm)} m`, true],
              ['Mínima media', (x) => `${fmt.num(x.temperaturaMin, 1)} °C`, true], ['Máxima media', (x) => `${fmt.num(x.temperaturaMax, 1)} °C`, true],
              ['Lluvia', (x) => `${fmt.num(x.lluviaMm)} mm`, true], ['Días con lluvia', (x) => fmt.num(x.diasLluvia), true], ['Humedad', (x) => fmt.pct(x.humedadRelativa), true],
              ['Lotes', (x) => fmt.num(x.lotes), true], ['Puntaje', (x) => (x.puntajePromedio ? fmt.num(x.puntajePromedio, 2) : '—'), true]],
            d.porFinca, { ic: 'cloud-rain', titulo: 'Sin registros de clima en este periodo', texto: '' }),
          })];
      },
      clientes(d) {
        const patron = (xs, campo, titulo) => tablaSimple([[titulo, (x) => h('strong', { text: x[campo] })], ['Clientes', (x) => fmt.num(x.clientes), true], ['Ventas', (x) => fmt.pesos(x.ventas), true],
          ['Tueste preferido', (x) => nombre(x.perfilTuestePreferido)], ['Presentación preferida', (x) => x.presentacionPreferida?.replace('GRANO', 'grano').replace('MOLIDO', 'molido')], ['Amargor medio', (x) => fmt.num(x.amargorPromedio, 1), true]], xs);
        return [
          h('div', { class: 'rejilla-2' },
            panel({ titulo: 'Ventas por segmento', texto: 'A: el 20 % que más compra. B: el 30 % siguiente. C: el resto.', cuerpo: cuerpo(barras(d.patronesPorSegmento.map((x, i) => ({ etiqueta: `Segmento ${x.segmento}`, valor: x.ventas, color: SERIES[i], detalle: [`${x.clientes} clientes`] })), { formato: fmt.pesos })) }),
            panel({ titulo: 'Ventas por edad', cuerpo: cuerpo(barras(d.patronesPorEdad.map((x) => ({ etiqueta: x.grupoEdad, valor: x.ventas, detalle: [`${x.clientes} clientes`] })), { formato: fmt.pesos, color: 'var(--serie-4)' })) })),
          panel({ titulo: 'Patrones de consumo por segmento', cuerpo: patron(d.patronesPorSegmento, 'segmento', 'Segmento') }),
          panel({ titulo: 'Patrones por grupo de edad', cuerpo: patron(d.patronesPorEdad, 'grupoEdad', 'Edad') }),
          panel({
            titulo: 'Clientes',
            cuerpo: tablaSimple([['Seg.', (c) => h('strong', { text: c.segmento })], ['Cliente', 'nombre'], ['Municipio', 'municipio'], ['Edad', 'grupoEdad'], ['Pedidos', (c) => fmt.num(c.pedidos), true],
              ['Total', (c) => fmt.pesos(c.totalComprado), true], ['Tueste', (c) => nombre(c.perfilPreferido)], ['Presentación', (c) => c.presentacionPreferida?.replace('GRANO', 'grano').replace('MOLIDO', 'molido')],
              ['Amargor', (c) => fmt.num(c.amargorPromedio, 1), true], ['Acidez', (c) => fmt.num(c.acidezPromedio, 1), true], ['Cuerpo', (c) => fmt.num(c.cuerpoPromedio, 1), true]], d.clientes),
          })];
      },
    };

    mostrar(REPORTES.some(([id]) => id === reporte) ? reporte : 'ventas');
  },
};
