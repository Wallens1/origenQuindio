// Gráficas sin librerías: barras horizontales en HTML y líneas en SVG, con tooltip al pasar el cursor.
import { h } from './ui.js';

/** Paleta categórica validada (orden fijo; el color sigue a la entidad, no a su posición). */
export const SERIES = ['var(--serie-1)', 'var(--serie-2)', 'var(--serie-3)', 'var(--serie-4)', 'var(--serie-5)'];

const tooltip = () => document.getElementById('tooltip');

function mostrar(ev, titulo, lineas) {
  const t = tooltip();
  t.replaceChildren(h('strong', { text: titulo }), ...lineas.map((l) => h('div', { text: l })));
  t.hidden = false;
  const x = Math.min(ev.clientX + 14, window.innerWidth - t.offsetWidth - 8);
  const y = Math.min(ev.clientY + 14, window.innerHeight - t.offsetHeight - 8);
  t.style.left = `${x}px`;
  t.style.top = `${y}px`;
}

const ocultar = () => { tooltip().hidden = true; };

/**
 * Barras horizontales de una sola serie.
 * filas: [{ etiqueta, valor, detalle?: [texto] }]; formato: n => texto
 */
export function barras(filas, { formato = String, color = 'var(--cafe-700)', titulo } = {}) {
  if (!filas.length) return h('p', { class: 'suave pequeno', text: 'Sin datos en este periodo.' });
  const max = Math.max(...filas.map((f) => f.valor), 0) || 1;
  return h('div', { class: 'grafica barras', role: 'img', 'aria-label': titulo || 'Gráfica de barras' },
    filas.map((f) => h('div', {
      class: 'barra-fila',
      on: { mousemove: (ev) => mostrar(ev, f.etiqueta, [formato(f.valor), ...(f.detalle || [])]), mouseleave: ocultar },
    },
    h('span', { class: 'etiqueta-barra', title: f.etiqueta, text: f.etiqueta }),
    h('span', { class: 'barra-pista' }, h('span', { class: 'barra-relleno', style: `width:${(Math.max(f.valor, 0) / max) * 100}%;background:${f.color || color}` })),
    h('span', { class: 'valor', text: formato(f.valor) }))));
}

/**
 * Líneas sobre un eje de categorías ordenadas (meses).
 * series: [{ nombre, puntos: Map(categoria -> valor) }]; categorias: [texto]
 */
export function lineas(series, categorias, { formato = String, etiquetaCategoria = String, alto = 240 } = {}) {
  if (!series.length || !categorias.length) return h('p', { class: 'suave pequeno', text: 'Sin datos en este periodo.' });
  const ns = 'http://www.w3.org/2000/svg';
  const s = (tag, attrs = {}, ...hijos) => {
    const el = document.createElementNS(ns, tag);
    Object.entries(attrs).forEach(([k, v]) => el.setAttribute(k, v));
    hijos.forEach((x) => el.append(x));
    return el;
  };
  const ancho = 720;
  const m = { izq: 72, der: 120, arr: 12, aba: 28 };
  const valores = series.flatMap((x) => [...x.puntos.values()]);
  let min = Math.min(...valores);
  let max = Math.max(...valores);
  const holgura = (max - min) * 0.12 || max * 0.1 || 1;
  min = Math.max(0, min - holgura);
  max += holgura;
  const X = (i) => m.izq + (categorias.length === 1 ? (ancho - m.izq - m.der) / 2 : (i * (ancho - m.izq - m.der)) / (categorias.length - 1));
  const Y = (v) => m.arr + (1 - (v - min) / (max - min)) * (alto - m.arr - m.aba);
  const svg = s('svg', { viewBox: `0 0 ${ancho} ${alto}`, role: 'img', 'aria-label': 'Gráfica de líneas' });
  const rejilla = s('g', { class: 'rejilla' });
  const eje = s('g', { class: 'eje' });
  for (let k = 0; k <= 4; k += 1) {
    const v = min + ((max - min) * k) / 4;
    rejilla.append(s('line', { x1: m.izq, x2: ancho - m.der, y1: Y(v), y2: Y(v) }));
    const t = s('text', { x: m.izq - 8, y: Y(v) + 4, 'text-anchor': 'end' });
    t.textContent = formato(v);
    eje.append(t);
  }
  categorias.forEach((c, i) => {
    if (categorias.length > 8 && i % 2) return;
    const t = s('text', { x: X(i), y: alto - 8, 'text-anchor': 'middle' });
    t.textContent = etiquetaCategoria(c);
    eje.append(t);
  });
  svg.append(rejilla, eje);
  const guia = s('line', { y1: m.arr, y2: alto - m.aba, stroke: 'var(--cafe-300)', 'stroke-width': 1, visibility: 'hidden' });
  svg.append(guia);
  const etiquetas = [];
  series.forEach((serie, idx) => {
    const color = SERIES[idx % SERIES.length];
    const pts = categorias.map((c, i) => [i, serie.puntos.get(c)]).filter(([, v]) => v !== undefined);
    if (!pts.length) return;
    const d = pts.map(([i, v], k) => `${k ? 'L' : 'M'}${X(i)},${Y(v)}`).join(' ');
    svg.append(s('path', { d, fill: 'none', stroke: color, 'stroke-width': 2, 'stroke-linejoin': 'round', 'stroke-linecap': 'round' }));
    pts.forEach(([i, v]) => svg.append(s('circle', { cx: X(i), cy: Y(v), r: 4, fill: color, stroke: '#fff', 'stroke-width': 2 })));
    const [ui, uv] = pts[pts.length - 1];
    if (series.length <= 4) etiquetas.push({ y: Y(uv), x: X(ui) + 8, texto: serie.nombre, color });
  });
  // Etiquetas directas al final de cada línea, separadas para que no se encimen.
  etiquetas.sort((a, b) => a.y - b.y).forEach((e, k, arr) => {
    if (k && e.y - arr[k - 1].y < 14) e.y = arr[k - 1].y + 14;
    const t = s('text', { x: e.x, y: e.y + 4, fill: 'var(--texto)', 'font-size': 11 });
    t.textContent = e.texto;
    svg.append(t);
  });
  const zona = s('rect', { x: m.izq, y: m.arr, width: ancho - m.izq - m.der, height: alto - m.arr - m.aba, fill: 'transparent' });
  zona.addEventListener('mousemove', (ev) => {
    const caja = svg.getBoundingClientRect();
    const xs = ((ev.clientX - caja.left) / caja.width) * ancho;
    let i = 0;
    categorias.forEach((_, k) => { if (Math.abs(X(k) - xs) < Math.abs(X(i) - xs)) i = k; });
    guia.setAttribute('x1', X(i));
    guia.setAttribute('x2', X(i));
    guia.setAttribute('visibility', 'visible');
    mostrar(ev, etiquetaCategoria(categorias[i]), series.filter((x) => x.puntos.has(categorias[i])).map((x) => `${x.nombre}: ${formato(x.puntos.get(categorias[i]))}`));
  });
  zona.addEventListener('mouseleave', () => { guia.setAttribute('visibility', 'hidden'); ocultar(); });
  svg.append(zona);
  return h('div', { class: 'grafica lineas' },
    series.length > 1 ? h('div', { class: 'leyenda' }, series.map((x, i) => h('span', {}, h('i', { style: `background:${SERIES[i % SERIES.length]}` }), x.nombre))) : null,
    svg);
}
