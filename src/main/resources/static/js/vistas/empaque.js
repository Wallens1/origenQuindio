import { get, post, qs, catalogo } from '../api.js';
import {
  h, vaciar, encabezado, boton, panel, tabla, nombre, opcionesEnum, formulario, panelFormulario, aviso, esqueleto,
  errorCarga, fmt, hoy, presentacion, pestanas, icono, definiciones, opcionesSelect, tablaSimple, vacio,
} from '../ui.js';

export default {
  ruta: 'empaque', titulo: 'Empaque y trazabilidad', grupo: 'Producción', icono: 'package',
  async render(el, [pestana, codigo]) {
    const zona = h('div');
    vaciar(el,
      encabezado({
        titulo: 'Empaque y trazabilidad', foto: 'granos',
      }),
      pestanas([{ id: 'ordenes', texto: 'Órdenes de empaque' }, { id: 'rastrear', texto: 'Rastrear una bolsa' }], pestana === 'rastrear' ? 'rastrear' : 'ordenes',
        (id) => (id === 'ordenes' ? ordenes() : rastrear())),
      zona);

    function ordenes() {
      const zonaForm = h('div');
      const listaEl = h('div');
      vaciar(zona, h('div', { class: 'seccion' },
        h('div', { class: 'fila' }, boton('Empacar café', () => abrir(), { ic: 'plus' })),
        zonaForm, panel({ titulo: 'Órdenes de empaque', cuerpo: listaEl })));

      async function abrir() {
        const planta = (await catalogo.sedes('PLANTA'))[0];
        const [tostados, productos] = await Promise.all([
          planta ? catalogo.existencias({ sedeId: planta.id, tipo: 'CAFE_TOSTADO' }) : [], catalogo.productos(true),
        ]);
        const necesario = h('strong', { class: 'total num' });
        const recalcular = () => {
          const d = form.datos();
          const [g] = (d.presentacion || '').split('|');
          const t = tostados.find((x) => x.id === d.existenciaTostadoId);
          const kg = (Number(g) || 0) * (d.cantidadBolsas || 0) / 1000;
          necesario.textContent = kg ? `Usa ${fmt.kg(kg)}${t ? ` de ${fmt.kg(t.cantidad)}` : ''}` : '';
        };
        const form = formulario({
          campos: [
            {
              nombre: 'existenciaTostadoId', etiqueta: 'Café tostado', tipo: 'select', requerido: true, ancho: 2, alCambiar: () => recalcular(),
              opciones: tostados.map((t) => ({ valor: t.id, texto: `${t.descripcion} · ${fmt.kg(t.cantidad)} · tostado ${fmt.fecha(t.fechaTueste)}` })),
            },
            {
              nombre: 'productoId', etiqueta: 'Producto', tipo: 'select', requerido: true, opciones: productos.map((p) => ({ valor: p.id, texto: p.nombre })),
              alCambiar: (id) => {
                const p = productos.find((x) => x.id === id);
                opcionesSelect(form.campos.presentacion, (p?.presentaciones || []).map((x) => ({ valor: `${x.gramos}|${x.molienda}`, texto: presentacion(x.gramos, x.molienda) })));
                recalcular();
              },
            },
            { nombre: 'presentacion', etiqueta: 'Presentación', tipo: 'select', requerido: true, opciones: [], alCambiar: () => recalcular() },
            { nombre: 'cantidadBolsas', etiqueta: 'Bolsas', tipo: 'number', requerido: true, min: 1, paso: 1, alCambiar: () => recalcular() },
            { nombre: 'fecha', etiqueta: 'Fecha', tipo: 'date', requerido: true },
          ],
          valores: { fecha: hoy() },
          textoEnviar: 'Empacar',
          total: necesario,
          cancelar: () => vaciar(zonaForm),
          enviar: async (d) => {
            const [gramos, molienda] = d.presentacion.split('|');
            const e = await post('/api/empaques', {
              existenciaTostadoId: d.existenciaTostadoId, productoId: d.productoId, gramos: Number(gramos), molienda,
              cantidadBolsas: d.cantidadBolsas, fecha: d.fecha,
            });
            aviso(`${e.cantidadBolsas} bolsas empacadas: ${e.primeraBolsa} a ${e.ultimaBolsa}`);
            vaciar(zonaForm);
            cargar();
          },
        });
        vaciar(zonaForm, panelFormulario('Empacar café', tostados.length ? form
          : h('p', { class: 'suave', text: 'No hay café tostado en la planta. Cierre una orden de tueste primero.' }), () => vaciar(zonaForm)));
      }

      async function cargar() {
        vaciar(listaEl, esqueleto(5));
        try {
          const empaques = await get('/api/empaques');
          vaciar(listaEl, tabla({
            filas: empaques,
            vacio: { ic: 'package', titulo: 'Sin empaques', texto: 'Empaque café tostado para crear bolsas con código y llevarlas a las tiendas.' },
            columnas: [
              { titulo: 'Orden', valor: (e) => h('span', { class: 'codigo', text: e.codigo }) },
              { titulo: 'Fecha', valor: (e) => fmt.fecha(e.fecha) },
              { titulo: 'Producto', valor: (e) => h('div', {}, h('strong', { text: e.productoNombre }), h('div', { class: 'suave pequeno', text: presentacion(e.gramos, e.molienda) })) },
              { titulo: 'Tueste', valor: (e) => h('span', { class: 'codigo', text: e.tuesteCodigo }) },
              { titulo: 'Bolsas', valor: (e) => fmt.num(e.cantidadBolsas), num: true },
              { titulo: 'Café usado', valor: (e) => fmt.kg(e.kgUsados), num: true },
              { titulo: 'Costo por bolsa', valor: (e) => fmt.pesos(e.costoUnitarioBolsa), num: true },
              { titulo: 'Códigos', valor: (e) => h('a', { class: 'codigo', href: `#/empaque/rastrear/${e.primeraBolsa}` }, `${e.primeraBolsa} → ${e.ultimaBolsa.slice(-4)}`) },
            ],
            detalle: (e) => h('div', {}, h('h3', { text: 'Insumos usados', style: 'margin-bottom:8px' }), tablaSimple([
              ['Insumo', (i) => h('span', { class: 'codigo', text: i.codigo })], ['Cantidad', (i) => fmt.num(i.cantidad), true], ['Costo unitario', (i) => fmt.pesos(i.costoUnitario), true],
            ], [{ codigo: 'Café tostado (kg)', cantidad: e.kgUsados, costoUnitario: e.costoKgTostado }, ...(e.insumos || [])])),
          }));
        } catch (e) {
          vaciar(listaEl, errorCarga(e, cargar));
        }
      }
      cargar();
    }

    function rastrear() {
      const resultado = h('div');
      const entrada = h('input', { type: 'search', placeholder: 'EM-0001-0001', 'aria-label': 'Código de la bolsa', value: codigo || '', class: 'codigo', style: 'max-width:280px' });
      const buscar = async () => {
        const c = entrada.value.trim();
        if (!c) { entrada.focus(); return; }
        history.replaceState(null, '', `#/empaque/rastrear/${encodeURIComponent(c)}`);
        vaciar(resultado, esqueleto(4));
        try {
          vaciar(resultado, linea(await get(`/api/trazabilidad/bolsas/${encodeURIComponent(c)}`)));
        } catch (e) {
          vaciar(resultado, vacio({ ic: 'search-x', titulo: 'No encontramos esa bolsa', texto: e.message }));
        }
      };
      vaciar(zona, panel({
        titulo: 'Rastrear una bolsa',
        cuerpo: h('div', { class: 'panel-cuerpo' },
          h('form', { class: 'fila', style: 'margin-bottom:24px', on: { submit: (e) => { e.preventDefault(); buscar(); } } }, entrada, boton('Rastrear', null, { submit: true, ic: 'search' })),
          resultado),
      }));
      if (codigo) buscar(); else vaciar(resultado, vacio({ ic: 'scan-barcode', titulo: 'Escriba un código de bolsa', texto: 'Los códigos tienen la forma EM-0001-0001: orden de empaque y número de bolsa.' }));
    }

    function linea(t) {
      const hitos = [
        t.origen || t.finca ? ['sprout', `Finca: ${t.origen?.proveedor || t.finca?.nombre}`, [
          ['Productor', t.origen?.productor], ['Municipio', t.origen?.municipio || t.finca?.municipio], ['Vereda', t.origen?.vereda],
          ['Altitud', (t.origen?.altitudMsnm || t.finca?.altitudMsnm) ? `${fmt.num(t.origen?.altitudMsnm || t.finca?.altitudMsnm)} m` : null],
          ['Certificaciones', (t.origen?.certificaciones || []).join(', ')],
        ]] : null,
        t.compra ? ['receipt-text', `Compra ${t.compra.factura}`, [['Fecha', fmt.fecha(t.compra.fecha)]]] : null,
        t.loteVerde ? ['bean', `Lote verde ${t.loteVerde.codigo}`, [
          ['Variedad', t.loteVerde.variedad], ['Proceso', nombre(t.loteVerde.proceso)], ['Humedad', t.loteVerde.humedad ? fmt.pct(t.loteVerde.humedad) : null],
          ['Puntaje', t.loteVerde.puntajeCatacion ? fmt.num(t.loteVerde.puntajeCatacion, 2) : null], ['Precio por kg', fmt.pesos(t.loteVerde.precioKg)],
        ]] : null,
        ['flame', `Tueste ${t.tueste.codigo}`, [
          ['Fecha', fmt.fecha(t.tueste.fecha)], ['Perfil', nombre(t.tueste.perfil)], ['Tostador', t.tueste.tostador],
          ['Kilos', `${fmt.kg(t.tueste.kgEntrada)} → ${fmt.kg(t.tueste.kgSalida)}`], ['Merma', fmt.pct(t.tueste.mermaPorcentaje)],
        ]],
        ['package', `Bolsa ${t.bolsa}`, [
          ['Producto', t.empaque.producto], ['Presentación', presentacion(t.empaque.gramos, t.empaque.molienda)],
          ['Empacada', fmt.fecha(t.empaque.fecha)], ['Costo', fmt.pesos(t.empaque.costoBolsa)],
        ]],
      ].filter(Boolean);
      return h('ol', { class: 'traza' }, hitos.map(([ic, titulo, datos]) => h('li', {},
        h('span', { class: 'hito' }, icono(ic)), h('div', {}, h('h3', { text: titulo }), definiciones(datos)))));
    }

    if (pestana === 'rastrear') rastrear(); else ordenes();
  },
};
