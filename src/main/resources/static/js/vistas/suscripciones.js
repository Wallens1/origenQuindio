import { get, post, qs, catalogo } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, tabla, estado, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, barraFiltros, fmt, hoy, presentacion, tablaSimple, conBoton, vacio,
} from '../ui.js';

export default {
  ruta: 'suscripciones', titulo: 'Suscripciones', grupo: 'Ventas', icono: 'repeat',
  async render(el) {
    const [sedes, clientes, productos] = await Promise.all([catalogo.sedes(), catalogo.clientes(), catalogo.productos(true)]);
    const puntos = sedes.filter((s) => s.tipo !== 'PLANTA');
    const nombreSede = Object.fromEntries(sedes.map((s) => [s.id, s.nombre]));
    const nombreProducto = Object.fromEntries(productos.map((p) => [p.id, p.nombre]));
    const zonaForm = h('div');
    const zonaResultado = h('div');
    const listaEl = h('div');
    const filtros = barraFiltros([
      { nombre: 'estado', etiqueta: 'Estado', tipo: 'select', opciones: opcionesEnum(['ACTIVA', 'PAUSADA', 'CANCELADA']), vacioTexto: 'Todas' },
      { nombre: 'clienteId', etiqueta: 'Cliente', tipo: 'select', opciones: clientes.map((c) => ({ valor: c.id, texto: c.nombre })), vacioTexto: 'Todos' },
    ], () => cargar());

    const generar = boton('Generar pedidos de hoy', (ev) => conBoton(ev.currentTarget, async () => {
      const r = await post('/api/suscripciones/generar-pedidos' + qs({ fecha: hoy() }));
      vaciar(zonaResultado, panel({
        titulo: 'Resultado de la generación',
        acciones: [boton('', () => vaciar(zonaResultado), { tipo: 'secundario', chico: true, ic: 'x', etiqueta: 'Cerrar' })],
        texto: `${r.pedidosGenerados.length} pedidos reservados · ${r.sinStock.length} sin stock · ${r.reactivadas} pausas vencidas reactivadas.`,
        cuerpo: h('div', { class: 'panel-cuerpo chips' },
          r.pedidosGenerados.map((n) => h('span', { class: 'chip codigo', text: n })),
          r.sinStock.map((n) => estado(`Sin stock: ${n}`, 'peligro', 'package-x'))),
      }));
      cargar();
    }), { tipo: 'claro', ic: 'calendar-check' });

    const abrir = () => {
      const form = formulario({
        campos: [
          { nombre: 'clienteId', etiqueta: 'Cliente', tipo: 'select', requerido: true, opciones: clientes.map((c) => ({ valor: c.id, texto: `${c.nombre} · ${c.documento}` })) },
          { nombre: 'productoId', etiqueta: 'Café fijo', tipo: 'select', opciones: productos.map((p) => ({ valor: p.id, texto: p.nombre })), vacioTexto: 'Según preferencia', ayuda: 'Déjelo vacío para elegir cada ciclo según la preferencia' },
          { nombre: 'preferenciaOrigen', etiqueta: 'Preferencia de origen', placeholder: 'honey, Génova…' },
          { nombre: 'gramos', etiqueta: 'Tamaño', tipo: 'select', requerido: true, sinVacio: true, opciones: [250, 500, 1000].map((g) => ({ valor: g, texto: g === 1000 ? '1 kg' : `${g} g` })) },
          { nombre: 'molienda', etiqueta: 'Molienda', tipo: 'select', requerido: true, sinVacio: true, opciones: opcionesEnum(['GRANO', 'MOLIDO']) },
          { nombre: 'cantidad', etiqueta: 'Bolsas por ciclo', tipo: 'number', requerido: true, min: 1, paso: 1 },
          { nombre: 'frecuencia', etiqueta: 'Frecuencia', tipo: 'select', requerido: true, sinVacio: true, opciones: opcionesEnum(['QUINCENAL', 'MENSUAL', 'BIMESTRAL']) },
          { nombre: 'sedeId', etiqueta: 'Despacha desde', tipo: 'select', requerido: true, opciones: puntos.map((s) => ({ valor: s.id, texto: s.nombre })) },
          { nombre: 'entrega', etiqueta: 'Entrega', tipo: 'select', requerido: true, sinVacio: true, opciones: opcionesEnum(['DOMICILIO', 'RECOGIDA']) },
          { nombre: 'direccion', etiqueta: 'Dirección', ayuda: 'Vacía usa la del cliente' },
          { nombre: 'inicio', etiqueta: 'Primer ciclo', tipo: 'date', requerido: true },
        ],
        valores: { cantidad: 1, gramos: 250, molienda: 'GRANO', frecuencia: 'MENSUAL', entrega: 'DOMICILIO', inicio: hoy(3) },
        textoEnviar: 'Crear suscripción',
        cancelar: () => vaciar(zonaForm),
        enviar: async (d) => {
          await post('/api/suscripciones', { ...d, gramos: Number(d.gramos) });
          aviso('Suscripción creada. El pedido se reserva tres días antes de cada ciclo.');
          vaciar(zonaForm);
          cargar();
        },
      });
      vaciar(zonaForm, panelFormulario('Nueva suscripción', form, () => vaciar(zonaForm)));
    };

    vaciar(el,
      encabezado({
        titulo: 'Suscripciones', foto: 'semillas',
        acciones: [generar, boton('Nueva suscripción', abrir, { tipo: 'claro', ic: 'plus' })],
      }),
      h('div', { class: 'seccion' }, zonaForm, zonaResultado, filtros, panel({ cuerpo: listaEl })));

    function acciones(s) {
      if (s.estado === 'CANCELADA') return '';
      const fecha = h('input', { type: 'date', value: hoy(30), min: hoy(1), 'aria-label': 'Pausar hasta', style: 'width:150px;min-height:30px;padding:4px 8px' });
      const pausar = s.estado === 'ACTIVA'
        ? [fecha, boton('Pausar', (ev) => conBoton(ev.currentTarget, async () => { await post(`/api/suscripciones/${s.id}/pausa`, { hasta: fecha.value }); cargar(); }, `Pausada hasta ${fmt.fecha(fecha.value)}`), { tipo: 'secundario', chico: true, ic: 'pause' })]
        : [boton('Reanudar', (ev) => conBoton(ev.currentTarget, async () => { await post(`/api/suscripciones/${s.id}/reanudar`); cargar(); }, 'Suscripción reanudada'), { tipo: 'secundario', chico: true, ic: 'play' })];
      return h('div', { class: 'acciones' }, pausar, boton('Cancelar', (ev) => {
        if (!confirm(`¿Cancelar la suscripción de ${s.clienteNombre}? Los pedidos reservados se liberan.`)) return;
        conBoton(ev.currentTarget, async () => { await post(`/api/suscripciones/${s.id}/cancelar`); cargar(); }, 'Suscripción cancelada');
      }, { tipo: 'peligro', chico: true, ic: 'x' }));
    }

    async function cargar() {
      vaciar(listaEl, esqueleto(5));
      try {
        const subs = await get('/api/suscripciones' + qs(filtros.valores()));
        vaciar(listaEl, tabla({
          filas: subs,
          vacio: { ic: 'repeat', titulo: 'Sin suscripciones', texto: 'Cree una para que los pedidos del cliente se generen solos.' },
          columnas: [
            { titulo: 'Cliente', valor: (s) => h('strong', { text: s.clienteNombre }) },
            { titulo: 'Café', valor: (s) => h('div', {}, nombreProducto[s.productoId] || (s.preferenciaOrigen ? `Preferencia: ${s.preferenciaOrigen}` : 'El que haya'), h('div', { class: 'suave pequeno', text: `${s.cantidad} × ${presentacion(s.gramos, s.molienda)}` })) },
            { titulo: 'Frecuencia', valor: (s) => nombre(s.frecuencia) },
            { titulo: 'Sede', valor: (s) => h('div', {}, nombreSede[s.sedeId] || '—', h('div', { class: 'suave pequeno', text: nombre(s.entrega) })) },
            { titulo: 'Próximo ciclo', valor: (s) => (s.estado === 'PAUSADA' ? `Pausada hasta ${fmt.fecha(s.pausadaHasta)}` : s.estado === 'CANCELADA' ? '—' : fmt.fecha(s.proximoCiclo)) },
            { titulo: 'Estado', valor: (s) => estado(s.estado) },
            { titulo: '', valor: acciones },
          ],
          detalle: (s) => (s.ciclos?.length ? tablaSimple([
            ['Ciclo', (c) => fmt.fecha(c.fecha)],
            ['Resultado', (c) => (c.pedidoId ? h('a', { href: `#/pedidos/${c.pedidoId}`, text: c.resultado }) : estado(c.resultado, 'peligro', 'package-x'))],
          ], [...s.ciclos].reverse()) : vacio({ ic: 'calendar', titulo: 'Aún no se ha generado ningún ciclo', texto: `El primero se reserva tres días antes del ${fmt.fecha(s.proximoCiclo)}.` })),
        }));
      } catch (e) {
        vaciar(listaEl, errorCarga(e, cargar));
      }
    }
    cargar();
  },
};
