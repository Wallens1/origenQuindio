import { get, post, qs } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, tabla, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, barraFiltros, fmt, hoy, presentacion, estado, campo,
} from '../ui.js';

export default {
  ruta: 'devoluciones', titulo: 'Devoluciones', grupo: 'Ventas', icono: 'undo-2',
  async render(el) {
    const zonaForm = h('div');
    const listaEl = h('div');
    const filtros = barraFiltros([{ nombre: 'motivo', etiqueta: 'Motivo', tipo: 'select', opciones: opcionesEnum(['EMPAQUE_DANADO', 'ERROR_PEDIDO', 'CALIDAD']), vacioTexto: 'Todos' }], () => cargar());

    vaciar(el,
      encabezado({
        titulo: 'Devoluciones', foto: 'tienda',
        acciones: [boton('Registrar devolución', () => abrir(), { tipo: 'claro', ic: 'plus' })],
      }),
      h('div', { class: 'seccion' }, zonaForm, filtros, panel({ cuerpo: listaEl })));

    async function abrir() {
      const pedidos = (await get('/api/pedidos' + qs({ desde: hoy(-120) }))).filter((p) => ['PAGADO', 'DESPACHADO', 'ENTREGADO'].includes(p.estado));
      const zonaItems = h('div', { class: 'campo ancho-total' });
      let cantidades = [];
      const elegir = (id) => {
        const p = pedidos.find((x) => x.id === id);
        cantidades = (p?.items || []).map((i) => ({ i, c: campo({ nombre: 'cantidad', etiqueta: `${i.productoNombre} · ${presentacion(i.gramos, i.molienda)} (vendidas ${i.cantidad})`, tipo: 'number', min: 0, max: i.cantidad, paso: 1 }) }));
        vaciar(zonaItems, p ? [h('span', { class: 'etiqueta', text: 'Bolsas que devuelve' }), h('div', { class: 'campos' }, cantidades.map((x) => x.c))] : null);
      };
      const form = formulario({
        campos: [
          { nombre: 'pedidoId', etiqueta: 'Pedido', tipo: 'select', requerido: true, ancho: 2, alCambiar: elegir, opciones: pedidos.map((p) => ({ valor: p.id, texto: `${p.numero} · ${fmt.fecha(p.fecha)} · ${p.clienteNombre || 'Mostrador'} · ${fmt.pesos(p.total)}` })) },
          { nombre: 'motivo', etiqueta: 'Motivo', tipo: 'select', requerido: true, opciones: opcionesEnum(['ERROR_PEDIDO', 'EMPAQUE_DANADO', 'CALIDAD']) },
          { nombre: 'resolucion', etiqueta: 'Resolución', tipo: 'select', requerido: true, opciones: opcionesEnum(['REEMBOLSO', 'REEMPLAZO']) },
          { nombre: 'fecha', etiqueta: 'Fecha', tipo: 'date', requerido: true },
          zonaItems,
          { nombre: 'observaciones', etiqueta: 'Observaciones', tipo: 'textarea', ancho: 'total' },
        ],
        valores: { fecha: hoy() },
        textoEnviar: 'Registrar devolución',
        cancelar: () => vaciar(zonaForm),
        enviar: async (d) => {
          const items = cantidades.filter((x) => x.c.leer() > 0).map(({ i, c }) => ({ productoId: i.productoId, gramos: i.gramos, molienda: i.molienda, cantidad: c.leer() }));
          if (!items.length) throw new Error('Indique cuántas bolsas devuelve de al menos un café.');
          const r = await post('/api/devoluciones', { ...d, items });
          aviso(r.resolucion === 'REEMBOLSO' ? `Devolución registrada: reembolsar ${fmt.pesos(r.montoReembolso)}` : 'Devolución registrada con pedido de reemplazo');
          vaciar(zonaForm);
          cargar();
        },
      });
      vaciar(zonaForm, panelFormulario('Registrar devolución', pedidos.length ? form
        : h('p', { class: 'suave', text: 'No hay pedidos pagados o entregados en los últimos 120 días.' }), () => vaciar(zonaForm)));
    }

    async function cargar() {
      vaciar(listaEl, esqueleto(5));
      try {
        const lista = await get('/api/devoluciones' + qs(filtros.valores()));
        vaciar(listaEl, tabla({
          filas: lista,
          vacio: { ic: 'undo-2', titulo: 'Sin devoluciones', texto: 'Cuando un cliente devuelva una bolsa, regístrela aquí desde su pedido.' },
          columnas: [
            { titulo: 'Fecha', valor: (d) => fmt.fecha(d.fecha) },
            { titulo: 'Pedido', valor: (d) => h('a', { class: 'codigo', href: `#/pedidos/${d.pedidoId}`, text: d.pedidoNumero }) },
            { titulo: 'Sede', valor: (d) => d.sedeNombre },
            { titulo: 'Café', valor: (d) => d.items.map((i) => `${i.cantidad} × ${i.productoNombre} ${presentacion(i.gramos, i.molienda)}`).join(', ') },
            { titulo: 'Motivo', valor: (d) => nombre(d.motivo) },
            { titulo: 'Inventario', valor: (d) => (d.reingresaInventario ? estado('Reingresó', 'exito', 'undo-2') : estado('Dada de baja', 'peligro', 'archive')) },
            { titulo: 'Resolución', valor: (d) => (d.resolucion === 'REEMBOLSO' ? `Reembolso ${fmt.pesos(d.montoReembolso)}` : h('a', { href: `#/pedidos/${d.pedidoReemplazoId}`, text: 'Reemplazo' })) },
          ],
        }));
      } catch (e) {
        vaciar(listaEl, errorCarga(e, cargar));
      }
    }
    cargar();
  },
};
