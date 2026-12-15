import { get, post, borrar, qs } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, tabla, estado, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, barraFiltros, renglones, fmt, tablaSimple, definiciones, campo,
} from '../ui.js';

const lista = (texto) => (texto ? texto.split(',').map((t) => t.trim()).filter(Boolean) : []);

export default {
  ruta: 'proveedores', titulo: 'Proveedores', grupo: 'Origen', icono: 'handshake',
  async render(el) {
    const zonaForm = h('div');
    const listaEl = h('div');
    const filtros = barraFiltros([
      { nombre: 'tipo', etiqueta: 'Tipo', tipo: 'select', opciones: opcionesEnum(['FINCA', 'INSUMOS']), vacioTexto: 'Fincas e insumos' },
      { nombre: 'municipio', etiqueta: 'Municipio', placeholder: 'Pijao, Génova…' },
    ], () => cargar());

    vaciar(el,
      encabezado({
        titulo: 'Proveedores', foto: 'finca',
        acciones: [boton('Nuevo proveedor', () => abrir(), { tipo: 'claro', ic: 'plus' })],
      }),
      h('div', { class: 'seccion' }, zonaForm, filtros, panel({ cuerpo: listaEl })));

    async function abrir() {
      const fincas = await get('/api/fincas').catch(() => []);
      const productos = renglones({
        inicial: [{}],
        textoAgregar: 'Agregar producto',
        definir: () => [
          { nombre: 'codigo', etiqueta: 'Código', placeholder: 'BOLSA-250' },
          { nombre: 'nombre', etiqueta: 'Producto', placeholder: 'Bolsa con válvula 250 g' },
          { nombre: 'unidad', etiqueta: 'Unidad', placeholder: 'unidad' },
          { nombre: 'precio', etiqueta: 'Precio', tipo: 'number', min: 0 },
        ],
      });
      const bloqueProductos = h('div', { class: 'campo ancho-total', dataset: { solo: 'INSUMOS' } },
        h('span', { class: 'etiqueta', text: 'Productos que ofrece' }), productos);
      const form = formulario({
        campos: [
          { nombre: 'tipo', etiqueta: 'Tipo de proveedor', tipo: 'select', requerido: true, opciones: opcionesEnum(['FINCA', 'INSUMOS']), alCambiar: (v) => mostrar(v) },
          { nombre: 'nombre', etiqueta: 'Nombre', requerido: true },
          { nombre: 'nit', etiqueta: 'NIT o cédula' },
          { nombre: 'municipio', etiqueta: 'Municipio', requerido: true },
          { nombre: 'contactoNombre', etiqueta: 'Contacto' },
          { nombre: 'telefono', etiqueta: 'Teléfono', tipo: 'tel' },
          { nombre: 'email', etiqueta: 'Correo', tipo: 'email' },
          { nombre: 'productor', etiqueta: 'Productor', solo: 'FINCA' },
          { nombre: 'vereda', etiqueta: 'Vereda', solo: 'FINCA' },
          { nombre: 'altitudMsnm', etiqueta: 'Altitud (m s. n. m.)', tipo: 'number', min: 0, solo: 'FINCA' },
          { nombre: 'fincaId', etiqueta: 'Finca registrada', tipo: 'select', opciones: fincas.map((f) => ({ valor: f.id, texto: `${f.nombre} · ${f.municipio}` })), vacioTexto: 'Ninguna', solo: 'FINCA', ayuda: 'Enlaza el proveedor con una finca del módulo de trazabilidad.' },
          { nombre: 'variedades', etiqueta: 'Variedades', placeholder: 'Castillo, Caturra', ayuda: 'Separadas por comas', solo: 'FINCA' },
          { nombre: 'procesos', etiqueta: 'Procesos', tipo: 'multi', opciones: opcionesEnum(['LAVADO', 'NATURAL', 'HONEY']), solo: 'FINCA', ancho: 2 },
          { nombre: 'certificaciones', etiqueta: 'Certificaciones', placeholder: 'Orgánico, Rainforest', solo: 'FINCA' },
          { nombre: 'terminosEntrega', etiqueta: 'Términos de entrega', ancho: 2 },
          { nombre: 'condicionesPago', etiqueta: 'Condiciones de pago', placeholder: 'Crédito a 30 días' },
          { nombre: 'diasCredito', etiqueta: 'Días de crédito', tipo: 'number', min: 0, paso: 1, ayuda: '0 si se paga de contado' },
        ].map((d) => { const c = campo(d); if (d.solo) c.dataset.solo = d.solo; return c; }).concat(bloqueProductos),
        textoEnviar: 'Crear proveedor',
        cancelar: () => vaciar(zonaForm),
        enviar: async (d) => {
          const cuerpo = {
            ...d, variedades: lista(d.variedades), certificaciones: lista(d.certificaciones),
            productos: d.tipo === 'INSUMOS' ? productos.datos().filter((p) => p.codigo) : [],
          };
          if (d.tipo !== 'FINCA') Object.assign(cuerpo, { productor: null, vereda: null, altitudMsnm: null, fincaId: null, procesos: [], variedades: [] });
          await post('/api/proveedores', cuerpo);
          aviso(`Proveedor ${d.nombre} creado`);
          vaciar(zonaForm);
          cargar();
        },
      });
      const mostrar = (tipo) => form.querySelectorAll('[data-solo]').forEach((c) => { c.hidden = c.dataset.solo !== tipo; });
      mostrar(null);
      vaciar(zonaForm, panelFormulario('Nuevo proveedor', form, () => vaciar(zonaForm)));
    }

    async function cargar() {
      vaciar(listaEl, esqueleto(5));
      try {
        const provs = await get('/api/proveedores' + qs(filtros.valores()));
        vaciar(listaEl, tabla({
          filas: provs,
          vacio: { ic: 'sprout', titulo: 'Sin proveedores', texto: 'Registre las fincas que le venden café verde y quien le vende bolsas y etiquetas.' },
          columnas: [
            { titulo: 'Proveedor', valor: (p) => h('div', {}, h('strong', { text: p.nombre }), h('div', { class: 'suave pequeno', text: p.tipo === 'FINCA' ? [p.productor, p.vereda].filter(Boolean).join(' · ') : p.nit || '' })) },
            { titulo: 'Tipo', valor: (p) => estado(p.tipo, p.tipo === 'FINCA' ? 'exito' : 'info', p.tipo === 'FINCA' ? 'sprout' : 'package') },
            { titulo: 'Municipio', valor: (p) => p.municipio },
            { titulo: 'Contacto', valor: (p) => [p.contacto?.nombre, p.contacto?.telefono].filter(Boolean).join(' · ') || '—' },
            { titulo: 'Pago', valor: (p) => p.condicionesPago || (p.diasCredito ? `${p.diasCredito} días` : 'Contado') },
            { titulo: 'Oferta', valor: (p) => (p.tipo === 'FINCA' ? (p.procesos || []).map(nombre).join(', ') || '—' : `${(p.productos || []).length} productos`) },
          ],
          detalle: (p) => h('div', { class: 'rejilla-2' },
            h('div', {}, h('h3', { text: 'Ficha' }), definiciones([
              ['Altitud', p.altitudMsnm ? `${fmt.num(p.altitudMsnm)} m` : null],
              ['Variedades', (p.variedades || []).join(', ')],
              ['Certificaciones', (p.certificaciones || []).join(', ')],
              ['Entrega', p.terminosEntrega], ['Correo', p.contacto?.email],
              ['Crédito', p.diasCredito ? `${p.diasCredito} días` : 'Contado'],
            ]),
            h('div', { class: 'fila', style: 'margin-top:12px' }, boton('Eliminar proveedor', async (ev) => {
              if (!confirm(`¿Eliminar a ${p.nombre}? No se puede si tiene compras registradas.`)) return;
              try { await borrar(`/api/proveedores/${p.id}`); aviso('Proveedor eliminado'); cargar(); } catch (e) { aviso(e.message, 'error'); }
            }, { tipo: 'peligro', chico: true, ic: 'trash-2' }))),
            p.tipo === 'INSUMOS' ? h('div', {}, h('h3', { text: 'Productos y precios' }), tablaSimple([
              ['Código', (x) => h('span', { class: 'codigo', text: x.codigo })], ['Producto', 'nombre'], ['Unidad', 'unidad'], ['Precio', (x) => fmt.pesos(x.precio), true],
            ], p.productos, { titulo: 'Sin productos', texto: '' })) : null),
        }));
      } catch (e) {
        vaciar(listaEl, errorCarga(e, cargar));
      }
    }
    cargar();
  },
};
