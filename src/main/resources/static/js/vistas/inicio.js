import { get, qs } from '../api.js';
import { h, vaciar, encabezado, panel, icono, fmt, hoy, esqueleto, estado, tablaSimple, vacio } from '../ui.js';
import { barras } from '../graficas.js';

const DIAS = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'];
const MESES = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];

const enlace = (href, texto, ic) => h('a', { class: 'boton secundario', href }, icono(ic), texto);

// La cadena del café, de la finca al cliente. Cada paso usa el color de puerta de su grupo.
const PASOS = [
  ['fincas', 'Fincas', 'trees', 'var(--verde-fuerte)', '#/proveedores', 'que nos venden café verde'],
  ['compras', 'Compras', 'receipt-text', 'var(--verde-fuerte)', '#/compras', 'de café verde en 30 días'],
  ['tuestes', 'Tueste', 'flame', 'var(--rojo)', '#/tueste', 'órdenes en 30 días'],
  ['empaques', 'Empaque', 'package', 'var(--rojo)', '#/empaque', 'empaques en 30 días'],
  ['tiendas', 'Tiendas', 'store', 'var(--ocre-fuerte)', '#/inventario', 'sedes que venden'],
  ['pedidos', 'Pedidos', 'shopping-bag', 'var(--cobalto)', '#/pedidos', 'ventas en 30 días'],
];

function cadena() {
  const cifras = {};
  const el = h('ol', { class: 'cadena', 'aria-label': 'La cadena del café, de la finca al cliente' },
    PASOS.map(([clave, titulo, ic, color, href, nota]) => {
      cifras[clave] = h('span', { class: 'cadena-cifra', text: '…' });
      return h('li', {}, h('a', { href, style: `--c:${color}` },
        h('span', { class: 'cadena-paso' }, icono(ic), titulo),
        h('span', {}, cifras[clave], h('span', { class: 'cadena-nota', text: nota }))));
    }));
  return { el, cifras };
}

export default {
  ruta: 'inicio', titulo: 'Hoy', grupo: 'Resumen', icono: 'sun',
  async render(el) {
    const ahora = new Date();
    const pendientes = h('div', {}, esqueleto(6));
    const ventas = h('div', {}, esqueleto(5));
    const ultimos = h('div', {}, esqueleto(4));
    const pasos = cadena();
    vaciar(el,
      encabezado({
        titulo: `Hoy, ${DIAS[ahora.getDay()]} ${ahora.getDate()} de ${MESES[ahora.getMonth()]}`, foto: 'tostadora', grande: true,
        acciones: [enlace('#/pedidos', 'Pedidos', 'shopping-bag'), enlace('#/compras', 'Compras', 'receipt-text'), enlace('#/empaque/rastrear', 'Rastrear bolsa', 'scan-barcode')],
      }),
      pasos.el,
      h('div', { class: 'seccion' },
        h('div', { class: 'rejilla-2' },
          panel({ titulo: 'Pendientes', cuerpo: h('div', { class: 'panel-cuerpo' }, pendientes) }),
          panel({ titulo: 'Ventas de los últimos 30 días', cuerpo: ventas })),
        panel({ titulo: 'Últimos pedidos', cuerpo: ultimos })));

    const [reservados, pagados, tuestes, inventario, calidad, proveedores, reporteVentas] = await Promise.allSettled([
      get('/api/pedidos' + qs({ estado: 'RESERVADO' })), get('/api/pedidos' + qs({ estado: 'PAGADO' })), get('/api/tuestes' + qs({ estado: 'ABIERTA' })),
      get('/api/reportes/inventario'), get('/api/reportes/calidad' + qs({ fecha: hoy() })), get('/api/reportes/proveedores'),
      get('/api/reportes/ventas' + qs({ desde: hoy(-30), hasta: hoy() })),
    ]).then((rs) => rs.map((r) => (r.status === 'fulfilled' ? r.value : null)));

    const vencidas = (proveedores?.proveedores || []).flatMap((p) => p.facturasPendientes).filter((f) => f.vencida);
    const porRetirar = (calidad?.proximosAVencer || []).filter((x) => x.diasRestantes <= 0);
    const porVencer = (calidad?.proximosAVencer || []).filter((x) => x.diasRestantes > 0 && x.diasRestantes <= 7);
    const domicilios = (pagados || []).filter((p) => p.entrega === 'DOMICILIO');
    const items = [
      [reservados?.length, 'clock', 'pedidos de suscripción reservados por cobrar', '#/pedidos'],
      [domicilios.length, 'truck', 'domicilios pagados por despachar', '#/pedidos'],
      [tuestes?.length, 'flame', 'órdenes de tueste sin pesar', '#/tueste'],
      [inventario?.bajoStockMinimo?.length, 'package-x', 'presentaciones por debajo del mínimo en tiendas', '#/reportes/inventario'],
      [porRetirar.length, 'archive', 'existencias que ya deben retirarse', '#/calidad'],
      [porVencer.length, 'hourglass', 'existencias que vencen en una semana', '#/calidad'],
      [calidad?.alertasCafeVerde?.length, 'droplets', 'lotes de café verde con alerta', '#/calidad/verde'],
      [vencidas.length, 'triangle-alert', `facturas vencidas (${fmt.pesos(vencidas.reduce((s, f) => s + f.total, 0))})`, '#/compras'],
    ].filter(([n]) => n);
    vaciar(pendientes, items.length
      ? h('ul', { class: 'pendientes' }, items.map(([n, ic, texto, href]) => h('li', {}, icono(ic), h('a', { href }, texto), h('strong', { class: 'num', text: fmt.num(n) }))))
      : vacio({ ic: 'circle-check', titulo: 'Nada pendiente', texto: 'No hay pedidos por cobrar, tuestes abiertos ni alertas de frescura.' }));

    const t = reporteVentas?.totales || {};
    vaciar(ventas,
      h('p', { class: 'frase-cifras' }, 'Entraron ', h('strong', { text: fmt.pesos(t.ingresos || 0) }), ' en ', h('strong', { text: fmt.num(t.pedidos || 0) }),
        ' pedidos, con un margen bruto de ', h('strong', { text: fmt.pesos((t.ingresos || 0) - (t.costo || 0)) }), '. Así se reparten por sede:'),
      h('div', { class: 'panel-cuerpo' }, barras((reporteVentas?.porTienda || []).map((x) => ({ etiqueta: x.tienda, valor: x.ingresos, detalle: [`${fmt.num(x.pedidos)} pedidos`] })), { formato: fmt.pesos }),
        h('p', { class: 'pequeno', style: 'margin-top:12px' }, h('a', { href: '#/reportes/ventas', text: 'Ver el reporte de ventas completo' }))));

    const mes = { desde: hoy(-30), hasta: hoy() };
    const contar = (ruta, filtro = () => true) => get(ruta).then((xs) => xs.filter(filtro).length).catch(() => null);
    const conteos = await Promise.all([
      contar('/api/fincas'), contar('/api/compras' + qs(mes)), contar('/api/tuestes' + qs(mes)), contar('/api/empaques' + qs(mes)),
      contar('/api/sedes', (s) => s.tipo !== 'PLANTA'), contar('/api/pedidos' + qs(mes)),
    ]);
    PASOS.forEach(([clave], i) => { pasos.cifras[clave].textContent = conteos[i] === null ? '—' : fmt.num(conteos[i]); });

    const recientes = await get('/api/pedidos' + qs({ desde: hoy(-7) })).catch(() => []);
    vaciar(ultimos, tablaSimple([
      ['Pedido', (p) => h('a', { class: 'codigo', href: `#/pedidos/${p.id}`, text: p.numero })], ['Fecha', (p) => fmt.fecha(p.fecha)],
      ['Cliente', (p) => p.clienteNombre || 'Mostrador'], ['Sede', 'sedeNombre'], ['Total', (p) => fmt.pesos(p.total), true], ['Estado', (p) => estado(p.estado)],
    ], [...recientes].sort((a, b) => (b.fecha + b.numero).localeCompare(a.fecha + a.numero)).slice(0, 8), { ic: 'shopping-bag', titulo: 'Sin pedidos esta semana', texto: '' }));
  },
};
