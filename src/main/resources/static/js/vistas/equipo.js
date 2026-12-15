import { get, post, borrar, qs } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, tabla, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, barraFiltros, fmt,
} from '../ui.js';

const ROLES = ['ADMIN', 'TOSTADOR', 'VENDEDOR', 'CATADOR', 'PRODUCTOR'];

export default {
  ruta: 'equipo', titulo: 'Equipo', grupo: 'Producción', icono: 'users',
  async render(el) {
    const zonaForm = h('div');
    const listaEl = h('div');
    const filtros = barraFiltros([{ nombre: 'rol', etiqueta: 'Rol', tipo: 'select', opciones: opcionesEnum(ROLES), vacioTexto: 'Todos' }], () => cargar());
    const abrir = () => vaciar(zonaForm, panelFormulario('Nueva persona', formulario({
      campos: [
        { nombre: 'nombre', etiqueta: 'Nombre', requerido: true },
        { nombre: 'email', etiqueta: 'Correo', tipo: 'email', requerido: true },
        { nombre: 'telefono', etiqueta: 'Teléfono', tipo: 'tel' },
        { nombre: 'rol', etiqueta: 'Rol', tipo: 'select', requerido: true, opciones: opcionesEnum(ROLES) },
        { nombre: 'password', etiqueta: 'Contraseña', tipo: 'password', requerido: true, ayuda: 'Mínimo 8 caracteres' },
      ],
      textoEnviar: 'Crear',
      cancelar: () => vaciar(zonaForm),
      enviar: async (d) => { await post('/api/usuarios', d); aviso(`${d.nombre} agregado al equipo`); vaciar(zonaForm); cargar(); },
    }), () => vaciar(zonaForm)));

    vaciar(el,
      encabezado({
        titulo: 'Equipo', foto: 'tostadora',
        acciones: [boton('Agregar persona', abrir, { tipo: 'claro', ic: 'user-plus' })],
      }),
      h('div', { class: 'seccion' }, zonaForm, filtros, panel({ cuerpo: listaEl })));

    async function cargar() {
      vaciar(listaEl, esqueleto(4));
      try {
        const usuarios = await get('/api/usuarios' + qs(filtros.valores()));
        vaciar(listaEl, tabla({
          filas: usuarios,
          vacio: { ic: 'users', titulo: 'Sin personas', texto: 'Agregue al menos un tostador para poder registrar tuestes.' },
          columnas: [
            { titulo: 'Nombre', valor: (u) => h('strong', { text: u.nombre }) },
            { titulo: 'Rol', valor: (u) => nombre(u.rol) },
            { titulo: 'Correo', valor: (u) => u.email },
            { titulo: 'Teléfono', valor: (u) => u.telefono || '—' },
            { titulo: 'Desde', valor: (u) => fmt.fecha(u.creadoEn) },
            {
              titulo: '', valor: (u) => h('div', { class: 'acciones' }, boton('Quitar', async () => {
                if (!confirm(`¿Quitar a ${u.nombre}? No se puede si tiene tuestes, fincas o catas a su nombre.`)) return;
                try { await borrar(`/api/usuarios/${u.id}`); aviso('Persona eliminada'); cargar(); } catch (e) { aviso(e.message, 'error'); }
              }, { tipo: 'peligro', chico: true, ic: 'user-minus', etiqueta: `Quitar a ${u.nombre}` })),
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
