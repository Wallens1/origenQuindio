// Piezas de interfaz compartidas por todas las vistas.

/** Crea un elemento. props admite class, text, on:{evento}, dataset y cualquier atributo. */
export function h(etiqueta, props = {}, ...hijos) {
  const el = document.createElement(etiqueta);
  for (const [k, v] of Object.entries(props || {})) {
    if (v === null || v === undefined || v === false) continue;
    if (k === 'class') el.className = v;
    else if (k === 'text') el.textContent = v;
    else if (k === 'on') Object.entries(v).forEach(([e, f]) => el.addEventListener(e, f));
    else if (k === 'dataset') Object.assign(el.dataset, v);
    else if (k in el && typeof v !== 'string') el[k] = v;
    else el.setAttribute(k, v === true ? '' : v);
  }
  agregar(el, hijos);
  return el;
}

function agregar(el, hijos) {
  for (const hijo of hijos.flat(Infinity)) {
    if (hijo === null || hijo === undefined || hijo === false) continue;
    el.append(hijo instanceof Node ? hijo : document.createTextNode(String(hijo)));
  }
}

export function vaciar(el, ...hijos) {
  el.replaceChildren();
  agregar(el, hijos);
  return el;
}

export function icono(nombre) {
  return h('i', { 'data-lucide': nombre, 'aria-hidden': 'true' });
}

// Lucide reemplaza los <i data-lucide> por SVG cada vez que cambia el DOM.
let pendienteIconos = false;
new MutationObserver(() => {
  if (pendienteIconos) return;
  pendienteIconos = true;
  requestAnimationFrame(() => {
    pendienteIconos = false;
    window.lucide?.createIcons({ attrs: { 'aria-hidden': 'true' } });
  });
}).observe(document.documentElement, { childList: true, subtree: true });

/* ---------- Formatos ---------- */

const pesos = new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 });
const MESES = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic'];

export const fmt = {
  pesos: (n) => (n === null || n === undefined ? '—' : pesos.format(n)),
  num: (n, d = 0) => (n === null || n === undefined ? '—'
    : Number(n).toLocaleString('es-CO', { minimumFractionDigits: d, maximumFractionDigits: d })),
  kg: (n) => (n === null || n === undefined ? '—' : `${fmt.num(n, n % 1 ? 1 : 0)} kg`),
  pct: (n) => (n === null || n === undefined ? '—' : `${fmt.num(n, 1)} %`),
  fecha: (f) => {
    if (!f) return '—';
    const [a, m, d] = String(f).slice(0, 10).split('-').map(Number);
    return `${d} ${MESES[m - 1]} ${a}`;
  },
  mes: (f) => {
    const [a, m] = String(f).split('-').map(Number);
    return `${MESES[m - 1]} ${String(a).slice(2)}`;
  },
  diasDesde: (f) => {
    if (!f) return null;
    const [a, m, d] = String(f).slice(0, 10).split('-').map(Number);
    return Math.round((hoyFecha() - new Date(a, m - 1, d)) / 86400000);
  },
};

function hoyFecha() {
  const n = new Date();
  return new Date(n.getFullYear(), n.getMonth(), n.getDate());
}

export function hoy(desplazamientoDias = 0) {
  const d = hoyFecha();
  d.setDate(d.getDate() + desplazamientoDias);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

/* ---------- Vocabulario ---------- */

const NOMBRES = {
  PLANTA: 'Planta', TIENDA: 'Tienda', EN_LINEA: 'En línea', SUSCRIPCION: 'Suscripción',
  FINCA: 'Finca', INSUMOS: 'Insumos', CAFE_VERDE: 'Café verde', CAFE_TOSTADO: 'Café tostado',
  PRODUCTO_TERMINADO: 'Producto terminado', INSUMO: 'Insumo',
  DISPONIBLE: 'Disponible', PROMOCION: 'En promoción', RETIRADO: 'Retirado',
  CLARO: 'Claro', MEDIO: 'Medio', OSCURO: 'Oscuro', GRANO: 'Grano', MOLIDO: 'Molido',
  ABIERTA: 'En curso', CERRADA: 'Cerrada', RECOGIDA: 'Recoge en tienda', DOMICILIO: 'Domicilio',
  RESERVADO: 'Reservado', PAGADO: 'Pagado', DESPACHADO: 'Despachado', ENTREGADO: 'Entregado', CANCELADO: 'Cancelado',
  ALTA: 'Temporada alta', BAJA: 'Temporada baja', ACTIVA: 'Activa', PAUSADA: 'Pausada', CANCELADA: 'Cancelada',
  QUINCENAL: 'Quincenal', MENSUAL: 'Mensual', BIMESTRAL: 'Bimestral',
  EMPAQUE_DANADO: 'Empaque dañado', ERROR_PEDIDO: 'Error en el pedido', CALIDAD: 'Calidad',
  REEMBOLSO: 'Reembolso', REEMPLAZO: 'Reemplazo', VENCIDO: 'Vencido', DEVOLUCION: 'Devolución', DANO: 'Daño',
  HUMEDAD: 'Humedad', OTRO: 'Otro', BEBIDAS: 'Bebidas en tienda', DESCARTE: 'Descarte',
  LAVADO: 'Lavado', NATURAL: 'Natural', HONEY: 'Honey',
  COMPRA: 'Compra', TUESTE_CONSUMO: 'Consumo en tueste', TUESTE_PRODUCCION: 'Producción de tueste',
  EMPAQUE_CONSUMO: 'Consumo en empaque', EMPAQUE_PRODUCCION: 'Producción de empaque',
  TRASLADO_SALIDA: 'Traslado (salida)', TRASLADO_ENTRADA: 'Traslado (entrada)', VENTA: 'Venta', CANCELACION: 'Cancelación',
  ADMIN: 'Administración', PRODUCTOR: 'Productor', CATADOR: 'Catador', TOSTADOR: 'Tostador', VENDEDOR: 'Vendedor',
};

export const nombre = (v) => (v === null || v === undefined ? '—' : NOMBRES[v] || String(v));
export const opcionesEnum = (valores) => valores.map((v) => ({ valor: v, texto: nombre(v) }));

const TONOS = {
  PAGADO: ['info', 'wallet'], RESERVADO: ['alerta', 'clock'], DESPACHADO: ['info', 'truck'],
  ENTREGADO: ['exito', 'circle-check'], CANCELADO: ['peligro', 'circle-x'],
  DISPONIBLE: ['exito', 'circle-check'], PROMOCION: ['alerta', 'tag'], RETIRADO: ['peligro', 'archive'],
  ABIERTA: ['alerta', 'flame'], CERRADA: ['exito', 'circle-check'],
  ACTIVA: ['exito', 'repeat'], PAUSADA: ['alerta', 'pause'], CANCELADA: ['peligro', 'circle-x'],
};

/** Píldora de estado con ícono y texto: el color nunca va solo. */
export function estado(valor, tono, ic) {
  const [t, i] = TONOS[valor] || [tono || '', ic];
  return h('span', { class: `estado ${tono || t}` }, (ic || i) ? icono(ic || i) : null, nombre(valor));
}

export const presentacion = (g, m) => `${g >= 1000 ? `${g / 1000} kg` : `${g} g`} · ${nombre(m).toLowerCase()}`;

/* ---------- Encabezado: título, ventana con foto y zócalo del color del grupo ---------- */

const FOTOS = {
  tostadora: ['photo-1741994042855-48baa6a524b6', 'Zoshua Colah', 'GWPLtRdsaHo'],
  tueste: ['photo-1773118360548-a46d54c0962a', 'Ichsan Chairul', 'SglrJr6M7jI'],
  finca: ['photo-1772228616071-aa344913b93e', 'Candes J', 'we5u09a0AxA'],
  cosecha: ['photo-1791570924033-b5d1edbba93a', 'David Maillard', 'YVqG6vOIoYA'],
  granos: ['photo-1753837787691-84a06d715d24', 'Indra Projects', 'H80RH1Hhvu8'],
  tienda: ['photo-1644754889084-0a3d4e923d66', 'Syauqy Ayyash', 'R3TrW4teHOc'],
  semillas: ['photo-1531711964235-a035b2c9e440', 'Gregory Hayes', 'MjvOQ__XFgI'],
};

export function encabezado({ titulo, texto, foto, acciones = [], grande = false }) {
  const [id, autor, pagina] = FOTOS[foto] || FOTOS.granos;
  return h('header', { class: `encabezado${grande ? ' grande' : ''}` },
    h('div', { class: 'encabezado-texto' }, h('h1', { text: titulo }), texto ? h('p', { text: texto }) : null,
      acciones.length ? h('div', { class: 'encabezado-acciones' }, acciones) : null),
    h('figure', { class: 'ventana', style: 'margin:0' },
      h('div', { class: 'ventana-marco' }, h('img', { src: `https://images.unsplash.com/${id}?auto=format&fit=crop&w=720&q=70`, alt: '', loading: 'eager', decoding: 'async' })),
      h('figcaption', {}, h('a', { class: 'credito', href: `https://unsplash.com/photos/${pagina}`, target: '_blank', rel: 'noopener' }, `Foto: ${autor} · Unsplash`))),
    h('div', { class: 'zocalo', 'aria-hidden': 'true' }));
}

/* ---------- Botones, avisos, estados vacíos ---------- */

export function boton(texto, alClic, { tipo = '', ic, chico = false, submit = false, etiqueta } = {}) {
  return h('button', {
    class: `boton ${tipo}${chico ? ' chico' : ''}`, type: submit ? 'submit' : 'button',
    'aria-label': etiqueta, on: alClic ? { click: alClic } : null,
  }, ic ? icono(ic) : null, texto);
}

/** Ejecuta una acción asíncrona con el botón ocupado y muestra el resultado. */
export async function conBoton(btn, accion, exito) {
  btn.disabled = true;
  btn.setAttribute('aria-busy', 'true');
  try {
    const r = await accion();
    if (exito) aviso(typeof exito === 'function' ? exito(r) : exito);
    return r;
  } catch (e) {
    aviso(e.message, 'error');
    return undefined;
  } finally {
    btn.disabled = false;
    btn.removeAttribute('aria-busy');
  }
}

export function aviso(texto, tipo = 'exito') {
  const el = h('div', { class: `aviso ${tipo}` }, icono(tipo === 'error' ? 'circle-alert' : 'circle-check'), h('span', { text: texto }));
  document.getElementById('avisos').append(el);
  setTimeout(() => el.remove(), tipo === 'error' ? 7000 : 3800);
}

export function vacio({ ic = 'coffee', titulo, texto, accion }) {
  return h('div', { class: 'vacio' }, icono(ic), h('strong', { text: titulo }), texto ? h('p', { text: texto }) : null, accion || null);
}

export function errorCarga(e, reintentar) {
  return vacio({
    ic: 'cloud-off', titulo: 'No se pudo cargar la información', texto: e.message,
    accion: reintentar ? boton('Reintentar', reintentar, { tipo: 'secundario', ic: 'rotate-cw' }) : null,
  });
}

export function esqueleto(filas = 5) {
  return h('div', { class: 'panel-cuerpo', style: 'display:grid;gap:14px;padding-top:16px', 'aria-label': 'Cargando' },
    Array.from({ length: filas }, (_, i) => h('div', { class: 'esqueleto', style: `width:${92 - (i % 3) * 14}%` })));
}

export function panel({ titulo, texto, acciones, cuerpo, clase = '' }) {
  return h('section', { class: `panel ${clase}` },
    (titulo || acciones) ? h('div', { class: 'panel-cabeza' },
      titulo ? h('h2', { text: titulo }) : null,
      acciones ? h('div', { class: 'acciones fila' }, acciones) : null,
      texto ? h('p', { class: 'suave pequeno', text: texto }) : null) : null,
    cuerpo);
}

/* ---------- Pestañas ---------- */

export function pestanas(lista, activa, alCambiar) {
  const nav = h('div', { class: 'pestanas', role: 'tablist' });
  lista.forEach(({ id, texto }) => nav.append(h('button', {
    class: 'pestana', role: 'tab', type: 'button', 'aria-selected': String(id === activa),
    on: { click: () => { nav.querySelectorAll('.pestana').forEach((b) => b.setAttribute('aria-selected', 'false')); nav.querySelector(`[data-id="${id}"]`).setAttribute('aria-selected', 'true'); alCambiar(id); } },
    dataset: { id },
  }, texto)));
  return nav;
}

/* ---------- Tablas ---------- */

/**
 * columnas: [{ titulo, valor: fila => texto|nodo, num }]
 * detalle: fila => nodo|Promise<nodo> (abre una fila debajo al hacer clic)
 */
export function tabla({ columnas, filas, vacio: v, detalle }) {
  if (!filas || !filas.length) return vacio(v || { titulo: 'Sin registros', texto: 'Todavía no hay datos para mostrar.' });
  const cuerpo = h('tbody');
  filas.forEach((fila) => {
    const tr = h('tr', {}, columnas.map((c) => {
      const val = c.valor(fila);
      return h('td', { class: c.num ? 'num' : c.clase || '' }, val instanceof Node || Array.isArray(val) ? val : (val ?? '—'));
    }));
    cuerpo.append(tr);
    if (detalle) {
      tr.classList.add('clicable');
      tr.tabIndex = 0;
      tr.setAttribute('aria-expanded', 'false');
      const abrir = async (ev) => {
        if (ev.target.closest('button, a, input, select, form')) return;
        const siguiente = tr.nextElementSibling;
        if (siguiente?.classList.contains('detalle')) {
          siguiente.remove();
          tr.classList.remove('abierta');
          tr.setAttribute('aria-expanded', 'false');
          return;
        }
        const celda = h('td', { colspan: columnas.length }, h('div', { class: 'esqueleto', style: 'width:40%' }));
        tr.after(h('tr', { class: 'detalle' }, celda));
        tr.classList.add('abierta');
        tr.setAttribute('aria-expanded', 'true');
        try {
          vaciar(celda, await detalle(fila));
        } catch (e) {
          vaciar(celda, h('p', { class: 'suave', text: e.message }));
        }
      };
      tr.addEventListener('click', abrir);
      tr.addEventListener('keydown', (e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); abrir(e); } });
    }
  });
  return h('div', { class: 'tabla-caja' },
    h('table', {},
      h('thead', {}, h('tr', {}, columnas.map((c) => h('th', { class: c.num ? 'num' : '', scope: 'col', text: c.titulo })))),
      cuerpo));
}

/** Tabla simple de pares título/valor para detalles y reportes. */
export function tablaSimple(columnas, filas, v) {
  return tabla({ columnas: columnas.map(([titulo, valor, num]) => ({ titulo, valor: typeof valor === 'function' ? valor : (f) => f[valor], num })), filas, vacio: v });
}

/* ---------- Formularios ---------- */

let contadorCampos = 0;

/**
 * Crea un control con su etiqueta. tipo: text, email, tel, number, date, select, textarea, checkbox, multi, range.
 */
export function campo(def, valorInicial) {
  const id = `c${++contadorCampos}`;
  const { nombre: n, etiqueta, tipo = 'text', opciones = [], requerido, ayuda, ancho, min, max, paso, placeholder, alCambiar } = def;
  let control;
  if (tipo === 'select') {
    control = h('select', { id, name: n, required: requerido },
      requerido && def.sinVacio ? null : h('option', { value: '', text: def.vacioTexto || (requerido ? 'Seleccione…' : 'Todos') }),
      opciones.map((o) => h('option', { value: o.valor, text: o.texto })));
  } else if (tipo === 'textarea') {
    control = h('textarea', { id, name: n, required: requerido, placeholder });
  } else if (tipo === 'checkbox') {
    control = h('input', { id, name: n, type: 'checkbox' });
  } else if (tipo === 'multi') {
    control = h('div', { class: 'opciones-multiples', id, role: 'group', 'aria-label': etiqueta, dataset: { multi: n } },
      opciones.map((o) => h('label', { class: 'casilla' }, h('input', { type: 'checkbox', value: o.valor }), o.texto)));
  } else {
    control = h('input', { id, name: n, type: tipo, required: requerido, min, max, step: paso ?? (tipo === 'number' ? 'any' : null), placeholder, autocomplete: 'off' });
  }
  if (valorInicial !== undefined && valorInicial !== null) asignar(control, tipo, valorInicial);
  if (alCambiar) control.addEventListener(tipo === 'multi' || tipo === 'select' || tipo === 'checkbox' ? 'change' : 'input', () => alCambiar(leer(control, tipo)));
  const envoltura = h('div', { class: `campo${ancho === 2 ? ' ancho-2' : ancho === 'total' ? ' ancho-total' : ''}`, dataset: { campo: n } },
    tipo === 'checkbox'
      ? h('label', { class: 'casilla', for: id }, control, etiqueta)
      : [h(tipo === 'multi' ? 'span' : 'label', { for: tipo === 'multi' ? null : id, class: tipo === 'multi' ? 'etiqueta' : null }, etiqueta, requerido ? h('span', { 'aria-hidden': 'true', class: 'suave' }, ' *') : null), control],
    ayuda ? h('span', { class: 'ayuda', text: ayuda }) : null);
  envoltura.control = control;
  envoltura.tipo = tipo;
  envoltura.leer = () => leer(control, tipo);
  envoltura.asignar = (v) => asignar(control, tipo, v);
  return envoltura;
}

function leer(control, tipo) {
  if (tipo === 'checkbox') return control.checked;
  if (tipo === 'multi') return [...control.querySelectorAll('input:checked')].map((i) => i.value);
  const v = control.value.trim();
  if (v === '') return null;
  if (tipo === 'number' || tipo === 'range') return Number(v);
  return v;
}

function asignar(control, tipo, v) {
  if (tipo === 'checkbox') control.checked = !!v;
  else if (tipo === 'multi') control.querySelectorAll('input').forEach((i) => { i.checked = (v || []).includes(i.value); });
  else control.value = v ?? '';
}

/** Rellena un select con nuevas opciones conservando la etiqueta vacía. */
export function opcionesSelect(envoltura, opciones, textoVacio = 'Seleccione…') {
  const sel = envoltura.control;
  vaciar(sel, h('option', { value: '', text: textoVacio }), opciones.map((o) => h('option', { value: o.valor, text: o.texto })));
}

/**
 * Formulario con envío asíncrono. enviar(datos) debe devolver una promesa; los errores del servidor se
 * muestran arriba de los botones y marcan los campos que el backend señaló.
 */
export function formulario({ campos: defs, valores = {}, enviar, textoEnviar = 'Guardar', cancelar, extra, total }) {
  const campos = defs.map((d) => (d instanceof Node ? d : campo(d, valores[d.nombre])));
  const error = h('div', { class: 'form-error', role: 'alert', hidden: true });
  const btn = boton(textoEnviar, null, { submit: true, ic: 'check' });
  const form = h('form', { class: 'formulario', novalidate: true },
    h('div', { class: 'campos' }, campos),
    extra || null,
    error,
    h('div', { class: 'form-acciones' }, btn, cancelar ? boton('Cancelar', cancelar, { tipo: 'secundario' }) : null, total || null));
  form.campos = Object.fromEntries(campos.filter((c) => c.dataset?.campo).map((c) => [c.dataset.campo, c]));
  form.datos = () => Object.fromEntries(Object.entries(form.campos).map(([k, c]) => [k, c.leer()]));
  form.addEventListener('submit', async (ev) => {
    ev.preventDefault();
    error.hidden = true;
    form.querySelectorAll('[aria-invalid]').forEach((c) => c.removeAttribute('aria-invalid'));
    const faltan = Object.values(form.campos).filter((c) => c.control.required && (c.leer() === null || c.leer() === ''));
    if (faltan.length) {
      faltan.forEach((c) => c.control.setAttribute('aria-invalid', 'true'));
      vaciar(error, icono('circle-alert'), h('span', { text: `Complete: ${faltan.map((c) => c.querySelector('label, .etiqueta')?.firstChild?.textContent).join(', ')}.` }));
      error.hidden = false;
      faltan[0].control.focus();
      return;
    }
    btn.disabled = true;
    btn.setAttribute('aria-busy', 'true');
    try {
      await enviar(form.datos(), form);
    } catch (e) {
      Object.keys(e.campos || {}).forEach((k) => {
        const base = k.split('.')[0].replace(/\[\d+\]/, '');
        form.campos[base]?.control.setAttribute('aria-invalid', 'true');
      });
      vaciar(error, icono('circle-alert'), h('span', { text: e.message }));
      error.hidden = false;
    } finally {
      btn.disabled = false;
      btn.removeAttribute('aria-busy');
    }
  });
  return form;
}

/** Panel desplegable que contiene un formulario de alta. */
export function panelFormulario(titulo, contenido, cerrar) {
  const el = h('section', { class: 'panel panel-form', 'aria-label': titulo },
    h('div', { class: 'panel-cabeza' }, h('h2', { text: titulo }),
      h('button', { class: 'boton-icono', type: 'button', 'aria-label': 'Cerrar', on: { click: cerrar } }, icono('x'))),
    h('div', { class: 'panel-cuerpo' }, contenido));
  requestAnimationFrame(() => el.querySelector('input, select, textarea')?.focus());
  return el;
}

/**
 * Lista editable de renglones (ítems de una compra, presentaciones, productos de un pedido).
 * definir(renglon) devuelve las definiciones de campos de un renglón.
 */
export function renglones({ definir, inicial = [{}], textoAgregar = 'Agregar renglón', alCambiar }) {
  const lista = h('div', { class: 'renglones' });
  const filas = [];
  const agregarFila = (valores = {}) => {
    const fila = { campos: {} };
    const el = h('div', { class: 'renglon' });
    definir(fila).forEach((d) => {
      const c = campo({ ...d, alCambiar: (v) => { d.alCambiar?.(v, fila); alCambiar?.(); } }, valores[d.nombre]);
      fila.campos[d.nombre] = c;
      el.append(c);
    });
    el.append(h('button', {
      class: 'boton-icono', type: 'button', 'aria-label': 'Quitar renglón',
      on: { click: () => { if (filas.length > 1) { filas.splice(filas.indexOf(fila), 1); el.remove(); alCambiar?.(); } } },
    }, icono('trash-2')));
    fila.el = el;
    fila.datos = () => Object.fromEntries(Object.entries(fila.campos).map(([k, c]) => [k, c.leer()]));
    filas.push(fila);
    lista.append(el);
    alCambiar?.();
    return fila;
  };
  inicial.forEach(agregarFila);
  const el = h('div', { class: 'bloque campo ancho-total' }, lista,
    h('div', {}, boton(textoAgregar, () => agregarFila(), { tipo: 'secundario', ic: 'plus', chico: true })));
  el.filas = filas;
  el.datos = () => filas.map((f) => f.datos());
  el.agregar = agregarFila;
  return el;
}

/** Medidor de 1 a 5 puntos para el perfil de sabor. */
export function puntos(valor) {
  return h('span', { class: 'puntos', role: 'img', 'aria-label': `${valor} de 5` },
    Array.from({ length: 5 }, (_, i) => h('i', { class: i < valor ? 'lleno' : '' })));
}

/** Filtros: devuelve la barra y una función que lee sus valores. */
export function barraFiltros(defs, alCambiar) {
  const campos = defs.map((d) => campo({ ...d, alCambiar: () => alCambiar(leerTodo()) }, d.valor));
  const leerTodo = () => Object.fromEntries(campos.map((c) => [c.dataset.campo, c.leer()]));
  const el = h('div', { class: 'filtros' }, campos);
  el.valores = leerTodo;
  el.campos = Object.fromEntries(campos.map((c) => [c.dataset.campo, c]));
  return el;
}

export function definiciones(pares) {
  return h('dl', { class: 'definiciones' }, pares.filter(([, v]) => v !== null && v !== undefined && v !== '').map(([k, v]) => h('div', {}, h('dt', { text: `${k}:` }), h('dd', {}, v))));
}
