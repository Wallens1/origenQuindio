import { get, post, qs, catalogo } from '../api.js';
import {
  h, vaciar, encabezado, panel, tabla, estado, nombre, opcionesEnum, formulario, aviso, esqueleto, errorCarga,
  pestanas, barraFiltros, fmt, presentacion, tablaSimple,
} from '../ui.js';

const TIPOS = ['PRODUCTO_TERMINADO', 'CAFE_TOSTADO', 'CAFE_VERDE', 'INSUMO'];
const MOVIMIENTOS = ['COMPRA', 'TUESTE_CONSUMO', 'TUESTE_PRODUCCION', 'EMPAQUE_CONSUMO', 'EMPAQUE_PRODUCCION', 'TRASLADO_SALIDA',
  'TRASLADO_ENTRADA', 'VENTA', 'CANCELACION', 'DEVOLUCION', 'BAJA'];

export const cantidadConUnidad = (e) => (e.unidad === 'kg' ? fmt.kg(e.cantidad) : `${fmt.num(e.cantidad)} ${e.unidad || ''}`.trim());

export function detalleExistencia(e) {
  if (e.tipo === 'PRODUCTO_TERMINADO') return [presentacion(e.gramos, e.molienda), e.empaqueCodigo].filter(Boolean).join(' · ');
  if (e.tipo === 'CAFE_VERDE') return [e.loteCodigo, e.humedad ? `humedad ${fmt.num(e.humedad, 1)} %` : null].filter(Boolean).join(' · ');
  if (e.tipo === 'CAFE_TOSTADO') return [nombre(e.perfilTueste), e.loteCodigo].filter(Boolean).join(' · ');
  return e.insumoCodigo || '';
}

export default {
  ruta: 'inventario', titulo: 'Inventario', grupo: 'Inventario', icono: 'boxes',
  async render(el, [pestanaInicial]) {
    const sedes = await catalogo.sedes();
    const nombreSede = Object.fromEntries(sedes.map((s) => [s.id, s.nombre]));
    const opcionesSedes = sedes.map((s) => ({ valor: s.id, texto: s.nombre }));
    const zona = h('div');

    vaciar(el,
      encabezado({
        titulo: 'Inventario', foto: 'granos',
        texto: 'Existencias en tiempo real en la planta, las cuatro tiendas y el canal en línea. Cada entrada y salida queda en el historial.',
      }),
      pestanas([{ id: 'existencias', texto: 'Existencias' }, { id: 'movimientos', texto: 'Movimientos' }], pestanaInicial || 'existencias',
        (id) => (id === 'existencias' ? existencias() : movimientos())),
      zona);

    function existencias() {
      const lista = h('div');
      const resumen = h('p', { class: 'suave pequeno' });
      const filtros = barraFiltros([
        { nombre: 'sedeId', etiqueta: 'Sede', tipo: 'select', opciones: opcionesSedes, vacioTexto: 'Todas las sedes' },
        { nombre: 'tipo', etiqueta: 'Tipo', tipo: 'select', opciones: opcionesEnum(TIPOS), vacioTexto: 'Todos los tipos' },
        { nombre: 'incluirAgotadas', etiqueta: 'Mostrar agotadas', tipo: 'checkbox' },
      ], cargar);
      vaciar(zona, filtros, panel({
        titulo: 'Existencias', texto: 'Seleccione una fila para ver su historial o trasladar bolsas a otra sede.', acciones: [resumen],
        cuerpo: lista,
      }));

      async function cargar() {
        vaciar(lista, esqueleto(6));
        try {
          const f = filtros.valores();
          const filas = await get('/api/inventario' + qs({ ...f, incluirAgotadas: f.incluirAgotadas || null }));
          const valor = filas.reduce((s, e) => s + (e.cantidad || 0) * (e.costoUnitario || 0), 0);
          resumen.textContent = `${filas.length} existencias · valor al costo ${fmt.pesos(valor)}`;
          vaciar(lista, tabla({
            filas,
            vacio: { ic: 'package-open', titulo: 'No hay existencias con estos filtros', texto: 'Las compras de café verde e insumos llenan el inventario de la planta; el empaque crea las bolsas.' },
            columnas: [
              { titulo: 'Existencia', valor: (e) => h('div', {}, h('strong', { text: e.descripcion }), h('div', { class: 'suave pequeno', text: detalleExistencia(e) })) },
              { titulo: 'Sede', valor: (e) => e.sedeNombre },
              { titulo: 'Tipo', valor: (e) => nombre(e.tipo) },
              { titulo: 'Cantidad', valor: cantidadConUnidad, num: true },
              { titulo: 'Costo unitario', valor: (e) => fmt.pesos(e.costoUnitario), num: true },
              { titulo: 'Tueste', valor: (e) => (e.fechaTueste ? h('div', {}, fmt.fecha(e.fechaTueste), h('div', { class: 'suave pequeno', text: `hace ${fmt.diasDesde(e.fechaTueste)} días` })) : '—') },
              { titulo: 'Estado', valor: (e) => estado(e.estado) },
            ],
            detalle: (e) => detalle(e),
          }));
        } catch (e) {
          vaciar(lista, errorCarga(e, cargar));
        }
      }

      async function detalle(e) {
        const movs = await get('/api/inventario/movimientos' + qs({ existenciaId: e.id }));
        const historial = tablaSimple([
          ['Fecha', (m) => new Date(m.fecha).toLocaleString('es-CO', { dateStyle: 'medium', timeStyle: 'short' })],
          ['Movimiento', (m) => nombre(m.tipo)],
          ['Cantidad', (m) => `${m.cantidad > 0 ? '+' : ''}${fmt.num(m.cantidad, m.cantidad % 1 ? 2 : 0)}`, true],
        ], movs, { titulo: 'Sin movimientos', texto: '' });
        if (e.tipo !== 'PRODUCTO_TERMINADO' || !e.cantidad) return h('div', { class: 'rejilla-2' }, h('div', {}, h('h3', { text: 'Historial' }), historial));
        const traslado = formulario({
          campos: [
            { nombre: 'sedeDestinoId', etiqueta: 'Sede destino', tipo: 'select', requerido: true, opciones: opcionesSedes.filter((o) => o.valor !== e.sedeId) },
            { nombre: 'cantidad', etiqueta: `Bolsas (hay ${fmt.num(e.cantidad)})`, tipo: 'number', requerido: true, min: 1, max: e.cantidad, paso: 1 },
          ],
          textoEnviar: 'Trasladar',
          enviar: async (d) => {
            await post('/api/inventario/traslados', { existenciaId: e.id, ...d });
            aviso(`${d.cantidad} bolsas trasladadas a ${nombreSede[d.sedeDestinoId]}`);
            cargar();
          },
        });
        return h('div', { class: 'rejilla-2' }, h('div', {}, h('h3', { text: 'Trasladar a otra sede', style: 'margin-bottom:12px' }), traslado), h('div', {}, h('h3', { text: 'Historial' }), historial));
      }
      cargar();
    }

    function movimientos() {
      const lista = h('div');
      const filtros = barraFiltros([
        { nombre: 'sedeId', etiqueta: 'Sede', tipo: 'select', opciones: opcionesSedes, vacioTexto: 'Todas las sedes' },
        { nombre: 'tipo', etiqueta: 'Movimiento', tipo: 'select', opciones: opcionesEnum(MOVIMIENTOS), vacioTexto: 'Todos' },
        { nombre: 'desde', etiqueta: 'Desde', tipo: 'date' },
        { nombre: 'hasta', etiqueta: 'Hasta', tipo: 'date' },
      ], cargar);
      vaciar(zona, filtros, panel({ titulo: 'Historial de movimientos', texto: 'Se muestran los últimos 500 movimientos que cumplen los filtros.', cuerpo: lista }));

      async function cargar() {
        vaciar(lista, esqueleto(6));
        try {
          const movs = await get('/api/inventario/movimientos' + qs(filtros.valores()));
          vaciar(lista, tabla({
            filas: movs,
            vacio: { ic: 'history', titulo: 'Sin movimientos', texto: 'Pruebe con otro rango de fechas o con otra sede.' },
            columnas: [
              { titulo: 'Fecha', valor: (m) => new Date(m.fecha).toLocaleString('es-CO', { dateStyle: 'medium', timeStyle: 'short' }) },
              { titulo: 'Movimiento', valor: (m) => nombre(m.tipo) },
              { titulo: 'Detalle', valor: (m) => m.descripcion },
              { titulo: 'Sede', valor: (m) => nombreSede[m.sedeId] || '—' },
              { titulo: 'Cantidad', valor: (m) => `${m.cantidad > 0 ? '+' : ''}${fmt.num(m.cantidad, m.cantidad % 1 ? 2 : 0)}`, num: true },
              { titulo: 'Costo unitario', valor: (m) => fmt.pesos(m.costoUnitario), num: true },
            ],
          }));
        } catch (e) {
          vaciar(lista, errorCarga(e, cargar));
        }
      }
      cargar();
    }

    if (pestanaInicial === 'movimientos') movimientos(); else existencias();
  },
};
