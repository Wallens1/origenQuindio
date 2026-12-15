import { get, post, qs, catalogo } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, tabla, estado, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, barraFiltros, fmt, hoy, conBoton, definiciones,
} from '../ui.js';

export default {
  ruta: 'tueste', titulo: 'Tueste', grupo: 'Producción', icono: 'flame',
  async render(el) {
    const zonaForm = h('div');
    const listaEl = h('div');
    const filtros = barraFiltros([
      { nombre: 'estado', etiqueta: 'Estado', tipo: 'select', opciones: opcionesEnum(['ABIERTA', 'CERRADA']), vacioTexto: 'Todas' },
      { nombre: 'desde', etiqueta: 'Desde', tipo: 'date' },
      { nombre: 'hasta', etiqueta: 'Hasta', tipo: 'date' },
    ], () => cargar());

    vaciar(el,
      encabezado({
        titulo: 'Tueste', foto: 'tueste',
        acciones: [boton('Nueva orden de tueste', () => abrir(), { tipo: 'claro', ic: 'plus' })],
      }),
      h('div', { class: 'seccion' }, zonaForm, filtros, panel({ cuerpo: listaEl })));

    async function abrir() {
      const planta = (await catalogo.sedes('PLANTA'))[0];
      if (!planta) { aviso('Primero cree la sede de tipo planta.', 'error'); return; }
      const [verdes, tostadores, admins] = await Promise.all([
        catalogo.existencias({ sedeId: planta.id, tipo: 'CAFE_VERDE' }), catalogo.usuarios('TOSTADOR'), catalogo.usuarios('ADMIN'),
      ]);
      const ayudaKg = (id) => {
        const v = verdes.find((x) => x.id === id);
        return v ? `Disponible: ${fmt.kg(v.cantidad)} a ${fmt.pesos(v.costoUnitario)} el kilo` : '';
      };
      const form = formulario({
        campos: [
          {
            nombre: 'existenciaVerdeId', etiqueta: 'Lote de café verde', tipo: 'select', requerido: true, ancho: 2,
            opciones: verdes.map((v) => ({ valor: v.id, texto: `${v.loteCodigo} · ${v.descripcion} · ${fmt.kg(v.cantidad)}` })),
            alCambiar: (id) => { form.campos.kgEntrada.querySelector('.ayuda').textContent = ayudaKg(id); },
          },
          { nombre: 'kgEntrada', etiqueta: 'Kilos a tostar', tipo: 'number', requerido: true, min: 0.5, paso: 0.1, ayuda: ' ' },
          { nombre: 'perfil', etiqueta: 'Perfil de tueste', tipo: 'select', requerido: true, opciones: opcionesEnum(['CLARO', 'MEDIO', 'OSCURO']) },
          { nombre: 'tostadorId', etiqueta: 'Tostador', tipo: 'select', requerido: true, opciones: [...tostadores, ...admins].map((u) => ({ valor: u.id, texto: `${u.nombre} · ${nombre(u.rol)}` })) },
          { nombre: 'fecha', etiqueta: 'Fecha', tipo: 'date', requerido: true },
        ],
        valores: { fecha: hoy() },
        textoEnviar: 'Abrir orden',
        cancelar: () => vaciar(zonaForm),
        enviar: async (d) => {
          const o = await post('/api/tuestes', d);
          aviso(`Orden ${o.codigo} abierta. Ciérrela al pesar el café tostado.`);
          vaciar(zonaForm);
          cargar();
        },
      });
      vaciar(zonaForm, panelFormulario('Nueva orden de tueste',
        verdes.length ? form : h('p', { class: 'suave', text: 'No hay café verde en la planta. Registre una compra a una finca primero.' }),
        () => vaciar(zonaForm)));
    }

    function cierre(o) {
      const entrada = h('input', { type: 'number', min: 0, step: 0.1, 'aria-label': `Kilos tostados de ${o.codigo}`, placeholder: `${fmt.num(o.kgEntrada * 0.78, 1)}–${fmt.num(o.kgEntrada * 0.9, 1)}`, style: 'width:110px;min-height:30px;padding:4px 8px' });
      const btn = boton('Cerrar', () => {
        if (!entrada.value) { entrada.focus(); entrada.setAttribute('aria-invalid', 'true'); return; }
        conBoton(btn, async () => { const r = await post(`/api/tuestes/${o.id}/cierre`, { kgSalida: Number(entrada.value) }); cargar(); return r; },
          (r) => `${r.codigo} cerrada: merma ${fmt.pct(r.mermaPorcentaje)}, ${fmt.pesos(r.costoKgTostado)} por kilo tostado`);
      }, { chico: true, ic: 'scale' });
      return h('div', { class: 'acciones' }, entrada, btn);
    }

    async function cargar() {
      vaciar(listaEl, esqueleto(5));
      try {
        const ordenes = await get('/api/tuestes' + qs(filtros.valores()));
        vaciar(listaEl, tabla({
          filas: ordenes,
          vacio: { ic: 'flame', titulo: 'Sin órdenes de tueste', texto: 'Abra una orden eligiendo un lote de café verde de la planta.' },
          columnas: [
            { titulo: 'Orden', valor: (o) => h('span', { class: 'codigo', text: o.codigo }) },
            { titulo: 'Fecha', valor: (o) => fmt.fecha(o.fecha) },
            { titulo: 'Lote', valor: (o) => h('span', { class: 'codigo', text: o.loteCodigo }) },
            { titulo: 'Perfil', valor: (o) => nombre(o.perfil) },
            { titulo: 'Tostador', valor: (o) => o.tostadorNombre },
            { titulo: 'Entrada', valor: (o) => fmt.kg(o.kgEntrada), num: true },
            { titulo: 'Salida', valor: (o) => fmt.kg(o.kgSalida), num: true },
            { titulo: 'Merma', valor: (o) => fmt.pct(o.mermaPorcentaje), num: true },
            { titulo: 'Costo kg tostado', valor: (o) => fmt.pesos(o.costoKgTostado), num: true },
            { titulo: 'Estado', valor: (o) => (o.estado === 'ABIERTA' ? cierre(o) : estado(o.estado)) },
          ],
          detalle: (o) => definiciones([
            ['Costo del kilo verde', fmt.pesos(o.costoKgVerde)],
            ['Costo del kilo tostado', fmt.pesos(o.costoKgTostado)],
            ['Rendimiento', o.kgSalida ? fmt.pct((o.kgSalida / o.kgEntrada) * 100) : null],
            ['Cerrada', o.cerradaEn ? new Date(o.cerradaEn).toLocaleString('es-CO') : 'Pendiente de pesar'],
          ]),
        }));
      } catch (e) {
        vaciar(listaEl, errorCarga(e, cargar));
      }
    }
    cargar();
  },
};
