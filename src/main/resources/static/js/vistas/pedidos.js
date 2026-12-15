import { get, post, patch, qs, catalogo } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, tabla, estado, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, barraFiltros, renglones, fmt, hoy, presentacion, tablaSimple, conBoton, definiciones, opcionesSelect, icono,
} from '../ui.js';

const ESTADOS = ['RESERVADO', 'PAGADO', 'DESPACHADO', 'ENTREGADO', 'CANCELADO'];

/** Acciones que permite cada estado; DESPACHADO solo aplica a domicilios. */
function siguientes(p) {
  if (p.estado === 'RESERVADO') return [['PAGADO', 'Marcar pagado', 'wallet']];
  if (p.estado === 'PAGADO') return p.entrega === 'DOMICILIO' ? [['DESPACHADO', 'Despachar', 'truck'], ['ENTREGADO', 'Entregado', 'circle-check']] : [['ENTREGADO', 'Entregado', 'circle-check']];
  if (p.estado === 'DESPACHADO') return [['ENTREGADO', 'Entregado', 'circle-check']];
  return [];
}

export function detallePedido(p) {
  return h('div', { class: 'seccion', style: 'margin:0' },
    definiciones([
      ['Cliente', p.clienteNombre || 'Venta de mostrador'], ['Entrega', nombre(p.entrega)], ['Dirección', p.direccionEntrega],
      ['Temporada', nombre(p.temporada)], ['Costo de lo vendido', fmt.pesos(p.costoTotal)], ['Margen', fmt.pesos(p.total - p.costoTotal)],
      ['Origen', p.suscripcionId ? 'Suscripción' : p.pedidoOrigenId ? 'Reemplazo por devolución' : null],
    ]),
    tablaSimple([
      ['Café', (i) => h('div', {}, h('strong', { text: i.productoNombre }), h('div', { class: 'suave pequeno', text: `${presentacion(i.gramos, i.molienda)} · tueste ${nombre(i.perfilTueste).toLowerCase()}` }))],
      ['Bolsas despachadas (primero el tueste más antiguo)', (i) => h('div', { class: 'chips' }, i.asignaciones.map((a) => h('a', { class: 'chip codigo', href: `#/empaque/rastrear/${a.empaqueCodigo}-0001`, title: 'Rastrear el empaque' }, `${a.cantidad} × ${a.empaqueCodigo} · ${fmt.fecha(a.fechaTueste)}`)))],
      ['Cantidad', (i) => fmt.num(i.cantidad), true], ['Precio', (i) => fmt.pesos(i.precioUnitario), true], ['Subtotal', (i) => fmt.pesos(i.subtotal), true],
    ], p.items),
    h('p', { class: 'suave pequeno' }, 'Historial: ', (p.historial || []).map((c) => `${nombre(c.estado)} ${new Date(c.fecha).toLocaleString('es-CO', { dateStyle: 'short', timeStyle: 'short' })}`).join(' → ')));
}

export default {
  ruta: 'pedidos', titulo: 'Pedidos', grupo: 'Ventas', icono: 'shopping-bag',
  async render(el, [pedidoId]) {
    const [sedes, clientes, productos] = await Promise.all([catalogo.sedes(), catalogo.clientes(), catalogo.productos(true)]);
    const puntos = sedes.filter((s) => s.tipo !== 'PLANTA');
    const zonaForm = h('div');
    const zonaDetalle = h('div');
    const listaEl = h('div');
    const resumen = h('p', { class: 'suave pequeno' });
    const filtros = barraFiltros([
      { nombre: 'sedeId', etiqueta: 'Sede', tipo: 'select', opciones: puntos.map((s) => ({ valor: s.id, texto: s.nombre })), vacioTexto: 'Todas' },
      { nombre: 'estado', etiqueta: 'Estado', tipo: 'select', opciones: opcionesEnum(ESTADOS), vacioTexto: 'Todos' },
      { nombre: 'canal', etiqueta: 'Canal', tipo: 'select', opciones: opcionesEnum(['TIENDA', 'EN_LINEA', 'SUSCRIPCION']), vacioTexto: 'Todos' },
      { nombre: 'desde', etiqueta: 'Desde', tipo: 'date', valor: hoy(-30) },
      { nombre: 'hasta', etiqueta: 'Hasta', tipo: 'date' },
    ], () => cargar());

    vaciar(el,
      encabezado({
        titulo: 'Pedidos', foto: 'tienda',
        acciones: [boton('Nuevo pedido', () => abrir(), { tipo: 'claro', ic: 'plus' })],
      }),
      h('div', { class: 'seccion' }, zonaForm, zonaDetalle, filtros, panel({ titulo: 'Pedidos', acciones: [resumen], cuerpo: listaEl })));

    if (pedidoId) {
      get(`/api/pedidos/${pedidoId}`).then((p) => vaciar(zonaDetalle, panel({
        titulo: `Pedido ${p.numero}`, acciones: [estado(p.estado), boton('', () => vaciar(zonaDetalle), { tipo: 'secundario', chico: true, ic: 'x', etiqueta: 'Cerrar' })],
        cuerpo: h('div', { class: 'panel-cuerpo' }, detallePedido(p)),
      }))).catch((e) => aviso(e.message, 'error'));
    }

    async function abrir() {
      let stock = {};
      const clave = (p, g, m) => `${p}|${g}|${m}`;
      const total = h('strong', { class: 'total num' });
      const actualizarFila = (fila) => {
        const d = fila.datos();
        const [g, m] = (d.presentacion || '').split('|');
        const hay = stock[clave(d.productoId, g, m)] || 0;
        const ayuda = fila.campos.cantidad.querySelector('.ayuda');
        ayuda.textContent = d.presentacion ? `${fmt.num(hay)} bolsas en la sede` : ' ';
        ayuda.style.color = d.presentacion && hay < (d.cantidad || 1) ? 'var(--peligro-texto)' : '';
      };
      let items = null;
      const recalcular = () => {
        if (!items) return;
        let suma = 0;
        items.filas.forEach((f) => {
          const d = f.datos();
          const p = productos.find((x) => x.id === d.productoId);
          const [g, m] = (d.presentacion || '').split('|');
          const pres = p?.presentaciones.find((x) => String(x.gramos) === g && x.molienda === m);
          suma += (pres?.precio || 0) * (d.cantidad || 0);
          actualizarFila(f);
        });
        total.textContent = `Total ${fmt.pesos(suma)}`;
      };
      items = renglones({
        textoAgregar: 'Agregar café',
        alCambiar: () => recalcular(),
        definir: (fila) => [
          {
            nombre: 'productoId', etiqueta: 'Café', tipo: 'select', requerido: true, opciones: productos.map((p) => ({ valor: p.id, texto: p.nombre })),
            alCambiar: (id) => {
              const p = productos.find((x) => x.id === id);
              opcionesSelect(fila.campos.presentacion, (p?.presentaciones || []).map((x) => ({ valor: `${x.gramos}|${x.molienda}`, texto: `${presentacion(x.gramos, x.molienda)} · ${fmt.pesos(x.precio)}` })));
            },
          },
          { nombre: 'presentacion', etiqueta: 'Presentación', tipo: 'select', requerido: true, opciones: [] },
          { nombre: 'cantidad', etiqueta: 'Bolsas', tipo: 'number', min: 1, paso: 1, requerido: true, ayuda: ' ' },
        ],
      });
      const cargarStock = async (sedeId) => {
        stock = {};
        if (sedeId) {
          (await catalogo.existencias({ sedeId, tipo: 'PRODUCTO_TERMINADO' })).filter((e) => e.estado !== 'RETIRADO')
            .forEach((e) => { const k = clave(e.productoId, e.gramos, e.molienda); stock[k] = (stock[k] || 0) + e.cantidad; });
        }
        recalcular();
      };
      const form = formulario({
        campos: [
          {
            nombre: 'sedeId', etiqueta: 'Sede que vende', tipo: 'select', requerido: true, opciones: puntos.map((s) => ({ valor: s.id, texto: `${s.nombre} · ${nombre(s.tipo)}` })),
            alCambiar: (id) => {
              const s = puntos.find((x) => x.id === id);
              if (s?.tipo === 'EN_LINEA') form.campos.entrega.asignar('DOMICILIO');
              mostrarDireccion();
              cargarStock(id);
            },
          },
          { nombre: 'clienteId', etiqueta: 'Cliente', tipo: 'select', opciones: clientes.map((c) => ({ valor: c.id, texto: `${c.nombre} · ${c.documento}` })), vacioTexto: 'Venta de mostrador', ayuda: 'Obligatorio para pedidos en línea y domicilios' },
          { nombre: 'entrega', etiqueta: 'Entrega', tipo: 'select', requerido: true, sinVacio: true, opciones: opcionesEnum(['RECOGIDA', 'DOMICILIO']), alCambiar: () => mostrarDireccion() },
          { nombre: 'direccionEntrega', etiqueta: 'Dirección', ancho: 2, ayuda: 'Si se deja vacía se usa la del cliente' },
          { nombre: 'fecha', etiqueta: 'Fecha', tipo: 'date', requerido: true },
          h('div', { class: 'campo ancho-total' }, h('span', { class: 'etiqueta', text: 'Café del pedido' }), items),
        ],
        valores: { fecha: hoy(), entrega: 'RECOGIDA' },
        extra: h('p', { class: 'suave pequeno' }, icono('tag'), ' Las bolsas en promoción por frescura se cobran con 20 % de descuento al asignarse.'),
        textoEnviar: 'Registrar pedido',
        total,
        cancelar: () => vaciar(zonaForm),
        enviar: async (d) => {
          const sede = puntos.find((s) => s.id === d.sedeId);
          const lineas = items.datos().filter((i) => i.productoId && i.presentacion && i.cantidad).map((i) => {
            const [gramos, molienda] = i.presentacion.split('|');
            return { productoId: i.productoId, gramos: Number(gramos), molienda, cantidad: i.cantidad };
          });
          if (!lineas.length) throw new Error('Agregue al menos un café con presentación y cantidad.');
          const p = await post('/api/pedidos', {
            ...d, canal: sede.tipo === 'EN_LINEA' ? 'EN_LINEA' : 'TIENDA',
            direccionEntrega: d.entrega === 'DOMICILIO' ? d.direccionEntrega : null, items: lineas,
          });
          aviso(`Pedido ${p.numero} registrado por ${fmt.pesos(p.total)}`);
          vaciar(zonaForm);
          cargar();
        },
      });
      const mostrarDireccion = () => { form.campos.direccionEntrega.hidden = form.campos.entrega.leer() !== 'DOMICILIO'; };
      mostrarDireccion();
      recalcular();
      vaciar(zonaForm, panelFormulario('Nuevo pedido', form, () => vaciar(zonaForm)));
    }

    function acciones(p) {
      const botones = siguientes(p).map(([nuevo, texto, ic]) => boton(texto, (ev) => conBoton(ev.currentTarget,
        async () => { await patch(`/api/pedidos/${p.id}/estado`, { estado: nuevo }); cargar(); }, `${p.numero}: ${nombre(nuevo).toLowerCase()}`),
      { tipo: 'secundario', chico: true, ic }));
      if (p.estado === 'RESERVADO' || p.estado === 'PAGADO') {
        botones.push(boton('Cancelar', (ev) => {
          if (!confirm(`¿Cancelar el pedido ${p.numero}? Las bolsas vuelven al inventario de la sede.`)) return;
          conBoton(ev.currentTarget, async () => { await post(`/api/pedidos/${p.id}/cancelar`); cargar(); }, `${p.numero} cancelado`);
        }, { tipo: 'peligro', chico: true, ic: 'x' }));
      }
      return h('div', { class: 'acciones' }, botones);
    }

    async function cargar() {
      vaciar(listaEl, esqueleto(6));
      try {
        const pedidos = await get('/api/pedidos' + qs(filtros.valores()));
        const vendidos = pedidos.filter((p) => p.estado !== 'CANCELADO');
        resumen.textContent = `${pedidos.length} pedidos · ventas ${fmt.pesos(vendidos.reduce((s, p) => s + p.total, 0))}`;
        vaciar(listaEl, tabla({
          filas: pedidos,
          vacio: { ic: 'shopping-bag', titulo: 'Sin pedidos en este periodo', texto: 'Amplíe el rango de fechas o registre un pedido nuevo.' },
          columnas: [
            { titulo: 'Pedido', valor: (p) => h('span', { class: 'codigo', text: p.numero }) },
            { titulo: 'Fecha', valor: (p) => fmt.fecha(p.fecha) },
            { titulo: 'Cliente', valor: (p) => p.clienteNombre || h('span', { class: 'suave', text: 'Mostrador' }) },
            { titulo: 'Sede', valor: (p) => p.sedeNombre },
            { titulo: 'Canal', valor: (p) => h('div', {}, nombre(p.canal), h('div', { class: 'suave pequeno', text: nombre(p.entrega) })) },
            { titulo: 'Bolsas', valor: (p) => fmt.num(p.items.reduce((s, i) => s + i.cantidad, 0)), num: true },
            { titulo: 'Total', valor: (p) => fmt.pesos(p.total), num: true },
            { titulo: 'Estado', valor: (p) => estado(p.estado) },
            { titulo: '', valor: acciones },
          ],
          detalle: detallePedido,
        }));
      } catch (e) {
        vaciar(listaEl, errorCarga(e, cargar));
      }
    }
    cargar();
  },
};
