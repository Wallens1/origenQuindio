// Navegación por hash. Cada vista es un módulo de js/vistas; si un módulo no existe se omite del menú.
import { h, icono, vaciar, errorCarga } from './ui.js';

const MODULOS = ['inicio', 'proveedores', 'compras', 'tueste', 'empaque', 'productos', 'equipo', 'inventario', 'sedes',
  'pedidos', 'clientes', 'suscripciones', 'devoluciones', 'calidad', 'reportes'];
const GRUPOS = ['Resumen', 'Origen', 'Producción', 'Inventario', 'Ventas', 'Calidad y análisis'];
// Color de puerta de cada grupo: [relleno, variante para texto blanco].
const COLORES = {
  Resumen: ['var(--madera)', 'var(--madera)'], Origen: ['var(--verde)', 'var(--verde-fuerte)'], Producción: ['var(--rojo)', 'var(--rojo)'],
  Inventario: ['var(--ocre)', 'var(--ocre-fuerte)'], Ventas: ['var(--cobalto)', 'var(--cobalto)'], 'Calidad y análisis': ['var(--violeta)', 'var(--violeta)'],
};

const vistas = (await Promise.all(MODULOS.map((m) => import(`./vistas/${m}.js`).then((r) => r.default).catch(() => null))))
  .filter(Boolean);

const menu = document.getElementById('menu');
const contenido = document.getElementById('contenido');
const lateral = document.getElementById('lateral');
const abrirMenu = document.getElementById('abrir-menu');

GRUPOS.forEach((grupo) => {
  const items = vistas.filter((v) => v.grupo === grupo);
  if (!items.length) return;
  menu.append(h('div', { class: 'menu-grupo', style: `--color-grupo:${COLORES[grupo][0]};--color-grupo-fuerte:${COLORES[grupo][1]}` },
    h('h2', { text: grupo }),
    h('ul', {}, items.map((v) => h('li', {}, h('a', { class: 'menu-enlace', href: `#/${v.ruta}`, dataset: { ruta: v.ruta } }, icono(v.icono), v.titulo))))));
});

abrirMenu.addEventListener('click', () => {
  const abierto = lateral.classList.toggle('abierto');
  abrirMenu.setAttribute('aria-expanded', String(abierto));
});

let renderActual = 0;

async function navegar() {
  const [ruta = '', ...resto] = location.hash.replace(/^#\/?/, '').split('/');
  const vista = vistas.find((v) => v.ruta === ruta) || vistas[0];
  if (!vista) {
    vaciar(contenido, h('p', { text: 'No hay módulos instalados.' }));
    return;
  }
  menu.querySelectorAll('.menu-enlace').forEach((a) => a.toggleAttribute('aria-current', a.dataset.ruta === vista.ruta));
  menu.querySelectorAll('[aria-current]').forEach((a) => a.setAttribute('aria-current', 'page'));
  document.body.dataset.grupo = vista.grupo;
  document.title = `${vista.titulo} · Origen Quindío`;
  document.getElementById('barra-titulo').textContent = vista.titulo;
  lateral.classList.remove('abierto');
  abrirMenu.setAttribute('aria-expanded', 'false');
  const turno = ++renderActual;
  const lienzo = h('div');
  vaciar(contenido, lienzo);
  try {
    await vista.render(lienzo, resto.map(decodeURIComponent));
  } catch (e) {
    if (turno === renderActual) vaciar(lienzo, errorCarga(e, navegar));
    console.error(e);
  }
  window.scrollTo(0, 0);
}

window.addEventListener('hashchange', navegar);
navegar();
