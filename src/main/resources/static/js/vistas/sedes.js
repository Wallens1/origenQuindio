import { get, post, borrar } from '../api.js';
import { h, vaciar, encabezado, boton, panel, tabla, estado, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto, errorCarga, icono } from '../ui.js';

export default {
  ruta: 'sedes', titulo: 'Sedes', grupo: 'Inventario', icono: 'map-pin',
  async render(el) {
    const zonaForm = h('div');
    const lista = h('div');
    const abrir = () => vaciar(zonaForm, panelFormulario('Nueva sede', formulario({
      campos: [
        { nombre: 'nombre', etiqueta: 'Nombre', requerido: true, placeholder: 'Tienda Salento' },
        { nombre: 'tipo', etiqueta: 'Tipo', tipo: 'select', requerido: true, opciones: opcionesEnum(['PLANTA', 'TIENDA', 'EN_LINEA']) },
        { nombre: 'municipio', etiqueta: 'Municipio', requerido: true },
        { nombre: 'direccion', etiqueta: 'Dirección' },
        { nombre: 'turistica', etiqueta: 'Zona turística', tipo: 'checkbox' },
      ],
      textoEnviar: 'Crear sede',
      cancelar: () => vaciar(zonaForm),
      enviar: async (d) => { await post('/api/sedes', d); aviso(`Sede ${d.nombre} creada`); vaciar(zonaForm); cargar(); },
    }), () => vaciar(zonaForm)));

    vaciar(el,
      encabezado({
        titulo: 'Sedes', foto: 'tienda',
        texto: 'La planta de Armenia tuesta y empaca; las tiendas y el canal en línea venden. Solo puede haber una planta.',
        acciones: [boton('Nueva sede', abrir, { tipo: 'claro', ic: 'plus' })],
      }),
      h('div', { class: 'seccion' }, zonaForm, panel({ cuerpo: lista })));

    async function cargar() {
      vaciar(lista, esqueleto(4));
      try {
        const sedes = await get('/api/sedes');
        vaciar(lista, tabla({
          filas: sedes,
          vacio: { ic: 'store', titulo: 'Aún no hay sedes', texto: 'Cree primero la planta y luego las tiendas para poder mover inventario.', accion: boton('Nueva sede', abrir, { ic: 'plus' }) },
          columnas: [
            { titulo: 'Sede', valor: (s) => h('strong', { text: s.nombre }) },
            { titulo: 'Tipo', valor: (s) => estado(s.tipo, s.tipo === 'PLANTA' ? 'info' : '', s.tipo === 'PLANTA' ? 'factory' : s.tipo === 'EN_LINEA' ? 'globe' : 'store') },
            { titulo: 'Municipio', valor: (s) => s.municipio },
            { titulo: 'Dirección', valor: (s) => s.direccion || '—' },
            { titulo: 'Turística', valor: (s) => (s.turistica ? h('span', { class: 'fila' }, icono('camera'), 'Sí') : 'No') },
            {
              titulo: '', valor: (s) => h('div', { class: 'acciones' }, boton('Eliminar', async (ev) => {
                if (!confirm(`¿Eliminar la sede ${s.nombre}? Solo se puede si no tiene inventario ni pedidos.`)) return;
                ev.currentTarget.disabled = true;
                try { await borrar(`/api/sedes/${s.id}`); aviso('Sede eliminada'); cargar(); } catch (e) { aviso(e.message, 'error'); ev.target.disabled = false; }
              }, { tipo: 'peligro', chico: true, ic: 'trash-2' })),
            },
          ],
        }));
      } catch (e) {
        vaciar(lista, errorCarga(e, cargar));
      }
    }
    cargar();
  },
};

export const etiquetaSede = (s) => `${s.nombre} · ${nombre(s.tipo)}`;
