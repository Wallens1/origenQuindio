import { get, post, qs, catalogo } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, estado, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, barraFiltros, fmt, hoy, tablaSimple, pestanas, conBoton, definiciones,
} from '../ui.js';

const MOTIVOS = ['VENCIDO', 'DEVOLUCION', 'DANO', 'HUMEDAD', 'OTRO'];

export default {
  ruta: 'calidad', titulo: 'Calidad y frescura', grupo: 'Calidad y análisis', icono: 'shield-check',
  async render(el, [pestanaInicial]) {
    const zona = h('div');
    const zonaResultado = h('div');
    const revisar = boton('Revisar frescura ahora', (ev) => conBoton(ev.currentTarget, async () => {
      const r = await post('/api/calidad/revision' + qs({ fecha: hoy() }));
      vaciar(zonaResultado, panel({
        titulo: 'Revisión de frescura', acciones: [boton('', () => vaciar(zonaResultado), { tipo: 'secundario', chico: true, ic: 'x', etiqueta: 'Cerrar' })],
        cuerpo: h('div', { class: 'panel-cuerpo' }, definiciones([
          ['Pasaron a promoción', fmt.num(r.pasadasAPromocion)], ['Retiradas', fmt.num(r.retiradas)],
          ['Costo de las bajas', fmt.pesos(r.costoBajas)], ['Alertas de café verde', fmt.num(r.alertasCafeVerde)],
        ])),
      }));
      mostrar(actual);
    }), { tipo: 'claro', ic: 'scan-search' });

    vaciar(el,
      encabezado({
        titulo: 'Calidad y frescura', foto: 'semillas',
        acciones: [revisar],
      }),
      zonaResultado,
      pestanas([{ id: 'frescura', texto: 'Frescura' }, { id: 'bajas', texto: 'Bajas' }, { id: 'verde', texto: 'Café verde' }], pestanaInicial || 'frescura', (id) => mostrar(id)),
      zona);

    let actual = pestanaInicial || 'frescura';

    async function mostrar(id) {
      actual = id;
      vaciar(zona, panel({ cuerpo: esqueleto(5) }));
      try {
        if (id === 'frescura') {
          const r = await get('/api/reportes/calidad' + qs({ fecha: hoy() }));
          vaciar(zona, panel({
            titulo: 'Café próximo a vencer', texto: 'Tostado y empacado desde el día 20 después del tueste, ordenado por los días que le quedan antes del retiro.',
            cuerpo: tablaSimple([['Sede', 'sede'], ['Producto', 'descripcion'], ['Cantidad', (x) => fmt.num(x.cantidad, x.cantidad % 1 ? 1 : 0), true], ['Tostado', (x) => fmt.fecha(x.fechaTueste)],
              ['Quedan', (x) => (x.diasRestantes <= 0 ? estado('Retirar hoy', 'peligro', 'archive') : estado(`${x.diasRestantes} días`, x.diasRestantes <= 7 ? 'alerta' : '', 'clock'))], ['Estado', (x) => estado(x.estado)]],
            r.proximosAVencer, { ic: 'leaf', titulo: 'Todo el café está fresco', texto: 'Ninguna bolsa está cerca de la promoción ni del retiro.' }),
          }));
        } else if (id === 'bajas') {
          await bajas();
        } else {
          const alertas = await get('/api/calidad/alertas-cafe-verde');
          vaciar(zona, panel({
            titulo: 'Alertas del café verde', texto: 'Lotes con humedad fuera del rango de 10 % a 12,5 % o almacenados más de 300 días.',
            cuerpo: tablaSimple([['Lote', (a) => h('span', { class: 'codigo', text: a.lote })], ['Café', 'descripcion'], ['Kg', (a) => fmt.kg(a.kg), true], ['Humedad', (a) => (a.humedad ? fmt.pct(a.humedad) : '—'), true],
              ['Días en bodega', (a) => fmt.num(a.diasAlmacenado), true], ['Motivo', (a) => estado(a.motivo, 'alerta', 'droplets')]],
            alertas, { ic: 'leaf', titulo: 'Sin alertas', texto: 'Todo el café verde está dentro de los rangos de humedad y almacenamiento.' }),
          }));
        }
      } catch (e) {
        vaciar(zona, panel({ cuerpo: errorCarga(e, () => mostrar(id)) }));
      }
    }

    async function bajas() {
      const zonaForm = h('div');
      const listaEl = h('div');
      const filtros = barraFiltros([
        { nombre: 'motivo', etiqueta: 'Motivo', tipo: 'select', opciones: opcionesEnum(MOTIVOS), vacioTexto: 'Todos' },
        { nombre: 'desde', etiqueta: 'Desde', tipo: 'date', valor: hoy(-90) },
        { nombre: 'hasta', etiqueta: 'Hasta', tipo: 'date' },
      ], () => cargar());
      const abrir = async () => {
        const existencias = (await catalogo.existencias({})).filter((e) => e.cantidad > 0);
        vaciar(zonaForm, panelFormulario('Registrar baja', formulario({
          campos: [
            { nombre: 'existenciaId', etiqueta: 'Existencia', tipo: 'select', requerido: true, ancho: 2, opciones: existencias.map((e) => ({ valor: e.id, texto: `${e.sedeNombre} · ${e.descripcion} · ${fmt.num(e.cantidad, e.cantidad % 1 ? 1 : 0)} ${e.unidad}` })) },
            { nombre: 'cantidad', etiqueta: 'Cantidad', tipo: 'number', requerido: true, min: 0.1 },
            { nombre: 'motivo', etiqueta: 'Motivo', tipo: 'select', requerido: true, opciones: opcionesEnum(MOTIVOS) },
            { nombre: 'destino', etiqueta: 'Destino', tipo: 'select', requerido: true, opciones: opcionesEnum(['BEBIDAS', 'DESCARTE']), ayuda: 'Bebidas: se usa para preparar café en la tienda' },
            { nombre: 'fecha', etiqueta: 'Fecha', tipo: 'date', requerido: true },
          ],
          valores: { fecha: hoy() },
          textoEnviar: 'Dar de baja',
          cancelar: () => vaciar(zonaForm),
          enviar: async (d) => { const b = await post('/api/calidad/bajas', d); aviso(`Baja registrada por ${fmt.pesos(b.costoTotal)}`); vaciar(zonaForm); cargar(); },
        }), () => vaciar(zonaForm)));
      };
      const total = h('p', { class: 'suave pequeno' });
      vaciar(zona, h('div', { class: 'seccion' },
        h('div', { class: 'fila' }, boton('Registrar baja', abrir, { ic: 'plus' })),
        zonaForm, filtros, panel({ titulo: 'Bajas registradas', acciones: [total], cuerpo: listaEl })));
      async function cargar() {
        vaciar(listaEl, esqueleto(5));
        try {
          const lista = await get('/api/calidad/bajas' + qs(filtros.valores()));
          total.textContent = `${lista.length} bajas · ${fmt.pesos(lista.reduce((s, b) => s + b.costoTotal, 0))}`;
          vaciar(listaEl, tablaSimple([['Fecha', (b) => fmt.fecha(b.fecha)], ['Qué', 'descripcion'], ['Cantidad', (b) => fmt.num(b.cantidad, b.cantidad % 1 ? 1 : 0), true],
            ['Motivo', (b) => nombre(b.motivo)], ['Destino', (b) => nombre(b.destino)], ['Costo', (b) => fmt.pesos(b.costoTotal), true]],
          lista, { ic: 'archive', titulo: 'Sin bajas en este periodo', texto: '' }));
        } catch (e) {
          vaciar(listaEl, errorCarga(e, cargar));
        }
      }
      cargar();
    }

    mostrar(actual);
  },
};
