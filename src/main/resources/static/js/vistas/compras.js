import { get, post, qs, catalogo } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, tabla, estado, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, barraFiltros, renglones, fmt, tablaSimple, hoy, conBoton,
} from '../ui.js';

function estadoFactura(c) {
  if (c.pagada) return estado('Pagada', 'exito', 'circle-check');
  if (c.fechaVencimiento && c.fechaVencimiento < hoy()) return estado('Vencida', 'peligro', 'triangle-alert');
  return estado('Por pagar', 'alerta', 'clock');
}

export default {
  ruta: 'compras', titulo: 'Compras', grupo: 'Origen', icono: 'receipt-text',
  async render(el) {
    const proveedores = await catalogo.proveedores();
    const zonaForm = h('div');
    const listaEl = h('div');
    const resumen = h('p', { class: 'suave pequeno' });
    const filtros = barraFiltros([
      { nombre: 'proveedorId', etiqueta: 'Proveedor', tipo: 'select', opciones: proveedores.map((p) => ({ valor: p.id, texto: p.nombre })), vacioTexto: 'Todos' },
      { nombre: 'pagada', etiqueta: 'Estado', tipo: 'select', opciones: [{ valor: 'false', texto: 'Por pagar' }, { valor: 'true', texto: 'Pagadas' }], vacioTexto: 'Todas' },
      { nombre: 'desde', etiqueta: 'Desde', tipo: 'date' },
      { nombre: 'hasta', etiqueta: 'Hasta', tipo: 'date' },
    ], () => cargar());

    vaciar(el,
      encabezado({
        titulo: 'Compras', foto: 'cosecha',
        acciones: [boton('Registrar compra', () => abrir(), { tipo: 'claro', ic: 'plus' })],
      }),
      h('div', { class: 'seccion' }, zonaForm, filtros, panel({ titulo: 'Facturas', acciones: [resumen], cuerpo: listaEl })));

    function abrir() {
      const zonaItems = h('div', { class: 'campo ancho-total' });
      const total = h('strong', { class: 'total num', text: fmt.pesos(0) });
      let items = null;
      let proveedor = null;
      const recalcular = () => {
        const suma = (items?.datos() || []).reduce((s, i) => s + (i.cantidad || 0) * (i.precioUnitario || 0), 0);
        total.textContent = `Total ${fmt.pesos(suma)}`;
      };
      const elegirProveedor = (id) => {
        proveedor = proveedores.find((p) => p.id === id);
        if (!proveedor) { vaciar(zonaItems); items = null; recalcular(); return; }
        const esFinca = proveedor.tipo === 'FINCA';
        const ofertas = proveedor.productos || [];
        items = renglones({
          textoAgregar: esFinca ? 'Agregar otro lote' : 'Agregar insumo',
          alCambiar: recalcular,
          definir: () => (esFinca ? [
            { nombre: 'cantidad', etiqueta: 'Kilos', tipo: 'number', min: 0.1, requerido: true },
            { nombre: 'precioUnitario', etiqueta: 'Precio por kg', tipo: 'number', min: 0, requerido: true },
            { nombre: 'variedad', etiqueta: 'Variedad', tipo: 'select', requerido: true, opciones: (proveedor.variedades?.length ? proveedor.variedades : ['Castillo', 'Caturra', 'Colombia', 'Geisha']).map((v) => ({ valor: v, texto: v })) },
            { nombre: 'proceso', etiqueta: 'Proceso', tipo: 'select', requerido: true, opciones: opcionesEnum(proveedor.procesos?.length ? proveedor.procesos : ['LAVADO', 'NATURAL', 'HONEY']) },
            { nombre: 'humedad', etiqueta: 'Humedad %', tipo: 'number', min: 0, max: 30, paso: 0.1 },
            { nombre: 'puntajeCatacion', etiqueta: 'Puntaje SCA', tipo: 'number', min: 0, max: 100, paso: 0.25 },
            { nombre: 'fechaCosecha', etiqueta: 'Cosecha', tipo: 'date' },
          ] : [
            {
              nombre: 'codigo', etiqueta: 'Insumo', tipo: 'select', requerido: true, opciones: ofertas.map((o) => ({ valor: o.codigo, texto: `${o.nombre} (${o.codigo})` })),
              alCambiar: (v, fila) => { const o = ofertas.find((x) => x.codigo === v); if (o) fila.campos.precioUnitario.asignar(o.precio); },
            },
            { nombre: 'cantidad', etiqueta: 'Cantidad', tipo: 'number', min: 1, paso: 1, requerido: true },
            { nombre: 'precioUnitario', etiqueta: 'Precio unitario', tipo: 'number', min: 0, requerido: true },
          ]),
        });
        vaciar(zonaItems, h('span', { class: 'etiqueta', text: esFinca ? 'Café verde comprado' : 'Insumos comprados' }), items);
        recalcular();
      };
      const form = formulario({
        campos: [
          { nombre: 'proveedorId', etiqueta: 'Proveedor', tipo: 'select', requerido: true, ancho: 2, opciones: proveedores.map((p) => ({ valor: p.id, texto: `${p.nombre} · ${nombre(p.tipo)}` })), alCambiar: elegirProveedor },
          { nombre: 'fecha', etiqueta: 'Fecha', tipo: 'date', requerido: true },
          zonaItems,
        ],
        valores: { fecha: hoy() },
        textoEnviar: 'Registrar compra',
        total,
        cancelar: () => vaciar(zonaForm),
        enviar: async (d) => {
          if (!items) throw new Error('Elija el proveedor y agregue al menos un renglón.');
          const tipo = proveedor.tipo === 'FINCA' ? 'CAFE_VERDE' : 'INSUMO';
          const lineas = items.datos().filter((i) => i.cantidad).map((i) => ({ ...i, tipo }));
          if (!lineas.length) throw new Error('Agregue al menos un renglón con cantidad.');
          const compra = await post('/api/compras', { ...d, items: lineas });
          aviso(`Factura ${compra.numeroFactura} registrada por ${fmt.pesos(compra.total)}`);
          vaciar(zonaForm);
          cargar();
        },
      });
      vaciar(zonaForm, panelFormulario('Registrar compra', form, () => vaciar(zonaForm)));
    }

    async function cargar() {
      vaciar(listaEl, esqueleto(5));
      try {
        const compras = await get('/api/compras' + qs(filtros.valores()));
        const pendiente = compras.filter((c) => !c.pagada).reduce((s, c) => s + c.total, 0);
        resumen.textContent = `${compras.length} facturas · por pagar ${fmt.pesos(pendiente)}`;
        vaciar(listaEl, tabla({
          filas: compras,
          vacio: { ic: 'receipt', titulo: 'Sin compras', texto: 'Registre la primera compra de café verde o de insumos.' },
          columnas: [
            { titulo: 'Factura', valor: (c) => h('span', { class: 'codigo', text: c.numeroFactura }) },
            { titulo: 'Fecha', valor: (c) => fmt.fecha(c.fecha) },
            { titulo: 'Proveedor', valor: (c) => h('div', {}, h('strong', { text: c.proveedorNombre }), h('div', { class: 'suave pequeno', text: c.municipio })) },
            { titulo: 'Contenido', valor: (c) => (c.proveedorTipo === 'FINCA' ? fmt.kg(c.items.reduce((s, i) => s + i.cantidad, 0)) + ' de café verde' : `${c.items.length} insumos`) },
            { titulo: 'Total', valor: (c) => fmt.pesos(c.total), num: true },
            { titulo: 'Vence', valor: (c) => fmt.fecha(c.fechaVencimiento) },
            { titulo: 'Estado', valor: estadoFactura },
            {
              titulo: '', valor: (c) => (c.pagada ? h('span', { class: 'suave pequeno', text: `Pagada ${fmt.fecha(c.fechaPago)}` })
                : h('div', { class: 'acciones' }, boton('Registrar pago', (ev) => conBoton(ev.currentTarget, async () => { await post(`/api/compras/${c.id}/pago`, { fechaPago: hoy() }); cargar(); }, `Factura ${c.numeroFactura} pagada`), { tipo: 'secundario', chico: true, ic: 'wallet' }))),
            },
          ],
          detalle: (c) => tablaSimple(c.proveedorTipo === 'FINCA' ? [
            ['Lote', (i) => i.descripcion], ['Variedad', 'variedad'], ['Proceso', (i) => nombre(i.proceso)],
            ['Humedad', (i) => (i.humedad ? fmt.pct(i.humedad) : '—'), true], ['Puntaje', (i) => fmt.num(i.puntajeCatacion, 2), true],
            ['Kilos', (i) => fmt.kg(i.cantidad), true], ['Precio/kg', (i) => fmt.pesos(i.precioUnitario), true], ['Subtotal', (i) => fmt.pesos(i.subtotal), true],
          ] : [
            ['Código', (i) => h('span', { class: 'codigo', text: i.codigo })], ['Descripción', 'descripcion'],
            ['Cantidad', (i) => fmt.num(i.cantidad), true], ['Precio', (i) => fmt.pesos(i.precioUnitario), true], ['Subtotal', (i) => fmt.pesos(i.subtotal), true],
          ], c.items),
        }));
      } catch (e) {
        vaciar(listaEl, errorCarga(e, cargar));
      }
    }
    cargar();
  },
};
