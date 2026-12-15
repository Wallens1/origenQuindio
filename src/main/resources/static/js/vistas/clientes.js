import { get, post, borrar, qs, catalogo } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, tabla, estado, nombre, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, barraFiltros, fmt, tablaSimple, definiciones,
} from '../ui.js';

export default {
  ruta: 'clientes', titulo: 'Clientes', grupo: 'Ventas', icono: 'contact',
  async render(el) {
    const tiendas = (await catalogo.sedes()).filter((s) => s.tipo !== 'PLANTA');
    const nombreTienda = Object.fromEntries(tiendas.map((s) => [s.id, s.nombre]));
    const zonaForm = h('div');
    const listaEl = h('div');
    const filtros = barraFiltros([
      { nombre: 'nombre', etiqueta: 'Buscar por nombre', tipo: 'search', placeholder: 'Valentina…' },
      { nombre: 'municipio', etiqueta: 'Municipio', placeholder: 'Armenia' },
    ], () => { clearTimeout(filtros.espera); filtros.espera = setTimeout(cargar, 250); });

    const abrir = () => vaciar(zonaForm, panelFormulario('Nuevo cliente', formulario({
      campos: [
        { nombre: 'nombre', etiqueta: 'Nombre completo', requerido: true },
        { nombre: 'documento', etiqueta: 'Documento', requerido: true },
        { nombre: 'fechaNacimiento', etiqueta: 'Fecha de nacimiento', tipo: 'date', ayuda: 'Sirve para los grupos de edad del reporte de clientes' },
        { nombre: 'municipio', etiqueta: 'Municipio', requerido: true },
        { nombre: 'telefono', etiqueta: 'Teléfono', tipo: 'tel' },
        { nombre: 'email', etiqueta: 'Correo', tipo: 'email' },
        { nombre: 'direccion', etiqueta: 'Dirección de entrega', ancho: 2 },
        { nombre: 'tiendaHabitualId', etiqueta: 'Tienda habitual', tipo: 'select', opciones: tiendas.map((s) => ({ valor: s.id, texto: s.nombre })), vacioTexto: 'Ninguna' },
      ],
      textoEnviar: 'Crear cliente',
      cancelar: () => vaciar(zonaForm),
      enviar: async (d) => { await post('/api/clientes', d); aviso(`Cliente ${d.nombre} creado`); vaciar(zonaForm); cargar(); },
    }), () => vaciar(zonaForm)));

    vaciar(el,
      encabezado({
        titulo: 'Clientes', foto: 'tienda',
        acciones: [boton('Nuevo cliente', abrir, { tipo: 'claro', ic: 'user-plus' })],
      }),
      h('div', { class: 'seccion' }, zonaForm, filtros, panel({ cuerpo: listaEl })));

    async function historial(c) {
      const pedidos = await get(`/api/clientes/${c.id}/pedidos`);
      const validos = pedidos.filter((p) => p.estado !== 'CANCELADO');
      return h('div', { class: 'seccion', style: 'margin:0' },
        definiciones([
          ['Pedidos', fmt.num(validos.length)], ['Total comprado', fmt.pesos(validos.reduce((s, p) => s + p.total, 0))],
          ['Correo', c.email], ['Dirección', c.direccion], ['Nacimiento', c.fechaNacimiento ? fmt.fecha(c.fechaNacimiento) : null],
        ]),
        tablaSimple([
          ['Pedido', (p) => h('a', { class: 'codigo', href: `#/pedidos/${p.id}` }, p.numero)], ['Fecha', (p) => fmt.fecha(p.fecha)], ['Sede', 'sedeNombre'],
          ['Canal', (p) => nombre(p.canal)], ['Café', (p) => p.items.map((i) => `${i.cantidad} × ${i.productoNombre}`).join(', ')],
          ['Total', (p) => fmt.pesos(p.total), true], ['Estado', (p) => estado(p.estado)],
        ], pedidos, { ic: 'shopping-bag', titulo: 'Todavía no ha comprado', texto: '' }),
        h('div', {}, boton('Eliminar cliente', async () => {
          if (!confirm(`¿Eliminar a ${c.nombre}? No se puede si tiene pedidos o suscripciones.`)) return;
          try { await borrar(`/api/clientes/${c.id}`); aviso('Cliente eliminado'); cargar(); } catch (e) { aviso(e.message, 'error'); }
        }, { tipo: 'peligro', chico: true, ic: 'trash-2' })));
    }

    async function cargar() {
      vaciar(listaEl, esqueleto(5));
      try {
        const clientes = await get('/api/clientes' + qs(filtros.valores()));
        vaciar(listaEl, tabla({
          filas: clientes,
          vacio: { ic: 'contact', titulo: 'Sin clientes', texto: 'Los pedidos en línea y las suscripciones necesitan un cliente registrado.' },
          columnas: [
            { titulo: 'Cliente', valor: (c) => h('strong', { text: c.nombre }) },
            { titulo: 'Documento', valor: (c) => c.documento },
            { titulo: 'Municipio', valor: (c) => c.municipio },
            { titulo: 'Teléfono', valor: (c) => c.telefono || '—' },
            { titulo: 'Tienda habitual', valor: (c) => nombreTienda[c.tiendaHabitualId] || '—' },
          ],
          detalle: historial,
        }));
      } catch (e) {
        vaciar(listaEl, errorCarga(e, cargar));
      }
    }
    cargar();
  },
};
