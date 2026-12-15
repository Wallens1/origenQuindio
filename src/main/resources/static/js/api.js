// Cliente de la API REST. Convierte los ProblemDetail del backend en errores legibles.

export class ErrorApi extends Error {
  constructor(mensaje, estado, campos) {
    super(mensaje);
    this.estado = estado;
    this.campos = campos || {};
  }
}

export async function api(metodo, ruta, cuerpo) {
  let respuesta;
  try {
    respuesta = await fetch(ruta, {
      method: metodo,
      headers: cuerpo !== undefined ? { 'Content-Type': 'application/json' } : {},
      body: cuerpo !== undefined ? JSON.stringify(cuerpo) : undefined,
    });
  } catch {
    throw new ErrorApi('No hay conexión con el servidor. Revise que la aplicación esté corriendo.', 0);
  }
  const texto = await respuesta.text();
  const datos = texto ? JSON.parse(texto) : null;
  if (!respuesta.ok) {
    const campos = datos?.campos || {};
    let mensaje = datos?.detail || `Error ${respuesta.status}`;
    if (Object.keys(campos).length) {
      mensaje = 'Revise los campos marcados: ' + Object.entries(campos).map(([c, m]) => `${c} ${m}`).join('; ');
    }
    throw new ErrorApi(mensaje, respuesta.status, campos);
  }
  return datos;
}

export const get = (ruta) => api('GET', ruta);
export const post = (ruta, cuerpo) => api('POST', ruta, cuerpo ?? undefined);
export const put = (ruta, cuerpo) => api('PUT', ruta, cuerpo);
export const patch = (ruta, cuerpo) => api('PATCH', ruta, cuerpo);
export const borrar = (ruta) => api('DELETE', ruta);

/** Arma la cadena de consulta omitiendo valores vacíos. */
export function qs(parametros = {}) {
  const p = new URLSearchParams();
  Object.entries(parametros).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') p.set(k, v);
  });
  const s = p.toString();
  return s ? `?${s}` : '';
}

/** Catálogos usados por varios formularios. */
export const catalogo = {
  sedes: (tipo) => get('/api/sedes' + qs({ tipo })),
  productos: (activo = true) => get('/api/productos' + qs({ activo })),
  proveedores: (tipo) => get('/api/proveedores' + qs({ tipo })),
  clientes: () => get('/api/clientes'),
  usuarios: (rol) => get('/api/usuarios' + qs({ rol })),
  existencias: (filtros) => get('/api/inventario' + qs(filtros)),
};
