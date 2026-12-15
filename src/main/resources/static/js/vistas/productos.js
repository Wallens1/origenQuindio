import { get, post, put, borrar } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, tabla, estado, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, renglones, fmt, puntos, presentacion,
} from '../ui.js';

export function perfilSabor(p) {
  return h('div', { class: 'medidor' },
    'Amargor', puntos(p.amargor), 'Acidez', puntos(p.acidez), 'Cuerpo', puntos(p.cuerpo));
}

export default {
  ruta: 'productos', titulo: 'Productos', grupo: 'Producción', icono: 'coffee',
  async render(el) {
    const zonaForm = h('div');
    const listaEl = h('div');
    vaciar(el,
      encabezado({
        titulo: 'Productos', foto: 'semillas',
        acciones: [boton('Nuevo producto', () => abrir(), { tipo: 'claro', ic: 'plus' })],
      }),
      h('div', { class: 'seccion' }, zonaForm, panel({ cuerpo: listaEl })));

    function abrir(producto) {
      const p = producto || {};
      const presentaciones = renglones({
        inicial: p.presentaciones?.length ? p.presentaciones : [{ gramos: 250, molienda: 'GRANO' }],
        textoAgregar: 'Agregar presentación',
        definir: () => [
          { nombre: 'gramos', etiqueta: 'Tamaño', tipo: 'select', requerido: true, sinVacio: true, opciones: [250, 500, 1000].map((g) => ({ valor: g, texto: g === 1000 ? '1 kg' : `${g} g` })) },
          { nombre: 'molienda', etiqueta: 'Molienda', tipo: 'select', requerido: true, sinVacio: true, opciones: opcionesEnum(['GRANO', 'MOLIDO']) },
          { nombre: 'precio', etiqueta: 'Precio de venta', tipo: 'number', min: 0, requerido: true },
          { nombre: 'stockMinimo', etiqueta: 'Mínimo por tienda', tipo: 'number', min: 0, paso: 1 },
        ],
      });
      const form = formulario({
        campos: [
          { nombre: 'nombre', etiqueta: 'Nombre', requerido: true, placeholder: 'Génova Honey' },
          { nombre: 'origen', etiqueta: 'Origen', requerido: true, placeholder: 'Génova, honey' },
          { nombre: 'tueste', etiqueta: 'Tueste', tipo: 'select', requerido: true, opciones: opcionesEnum(['CLARO', 'MEDIO', 'OSCURO']) },
          { nombre: 'activo', etiqueta: 'A la venta', tipo: 'checkbox' },
          { nombre: 'amargor', etiqueta: 'Amargor (1 a 5)', tipo: 'range', min: 1, max: 5, paso: 1 },
          { nombre: 'acidez', etiqueta: 'Acidez (1 a 5)', tipo: 'range', min: 1, max: 5, paso: 1 },
          { nombre: 'cuerpo', etiqueta: 'Cuerpo (1 a 5)', tipo: 'range', min: 1, max: 5, paso: 1 },
          { nombre: 'notas', etiqueta: 'Notas de sabor', placeholder: 'panela, naranja', ayuda: 'Separadas por comas' },
          { nombre: 'descripcion', etiqueta: 'Descripción', tipo: 'textarea', ancho: 'total' },
          h('div', { class: 'campo ancho-total' }, h('span', { class: 'etiqueta', text: 'Presentaciones' }), presentaciones),
        ],
        valores: {
          ...p, activo: p.activo ?? true, tueste: p.perfil?.tueste, amargor: p.perfil?.amargor ?? 3, acidez: p.perfil?.acidez ?? 3,
          cuerpo: p.perfil?.cuerpo ?? 3, notas: (p.perfil?.notas || []).join(', '),
        },
        textoEnviar: producto ? 'Guardar cambios' : 'Crear producto',
        cancelar: () => vaciar(zonaForm),
        enviar: async (d) => {
          const cuerpo = {
            nombre: d.nombre, origen: d.origen, descripcion: d.descripcion, activo: d.activo,
            perfil: { tueste: d.tueste, amargor: d.amargor, acidez: d.acidez, cuerpo: d.cuerpo, notas: (d.notas || '').split(',').map((n) => n.trim()).filter(Boolean) },
            presentaciones: presentaciones.datos().map((x) => ({ ...x, gramos: Number(x.gramos), stockMinimo: x.stockMinimo ?? 0 })),
          };
          if (producto) await put(`/api/productos/${producto.id}`, cuerpo); else await post('/api/productos', cuerpo);
          aviso(producto ? 'Producto actualizado' : `Producto ${d.nombre} creado`);
          vaciar(zonaForm);
          cargar();
        },
      });
      vaciar(zonaForm, panelFormulario(producto ? `Editar ${producto.nombre}` : 'Nuevo producto', form, () => vaciar(zonaForm)));
      zonaForm.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }

    async function cargar() {
      vaciar(listaEl, esqueleto(5));
      try {
        const productos = await get('/api/productos');
        vaciar(listaEl, tabla({
          filas: productos,
          vacio: { ic: 'coffee', titulo: 'Sin productos', texto: 'Cree el primer café con su perfil y sus presentaciones para poder empacarlo y venderlo.' },
          columnas: [
            { titulo: 'Café', valor: (p) => h('div', {}, h('strong', { text: p.nombre }), h('div', { class: 'suave pequeno', text: p.origen })) },
            { titulo: 'Tueste', valor: (p) => nombre(p.perfil?.tueste) },
            { titulo: 'Perfil', valor: (p) => perfilSabor(p.perfil || {}) },
            { titulo: 'Notas', valor: (p) => (p.perfil?.notas || []).join(', ') || '—' },
            { titulo: 'Presentaciones', valor: (p) => h('div', { class: 'chips' }, p.presentaciones.map((x) => h('span', { class: 'chip' }, `${presentacion(x.gramos, x.molienda)} · ${fmt.pesos(x.precio)}`))) },
            { titulo: 'Estado', valor: (p) => (p.activo ? estado('A la venta', 'exito', 'circle-check') : estado('Inactivo', '', 'circle-pause')) },
            {
              titulo: '', valor: (p) => h('div', { class: 'acciones' },
                boton('Editar', () => abrir(p), { tipo: 'secundario', chico: true, ic: 'pencil' }),
                boton('Eliminar', async () => {
                  if (!confirm(`¿Eliminar ${p.nombre}? Si ya tiene inventario o ventas, desactívelo en su lugar.`)) return;
                  try { await borrar(`/api/productos/${p.id}`); aviso('Producto eliminado'); cargar(); } catch (e) { aviso(e.message, 'error'); }
                }, { tipo: 'peligro', chico: true, ic: 'trash-2', etiqueta: `Eliminar ${p.nombre}` })),
            },
          ],
        }));
      } catch (e) {
        vaciar(listaEl, errorCarga(e, cargar));
      }
    }
    cargar();
  },
};
