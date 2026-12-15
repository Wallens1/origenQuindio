# Origen Quindío

API REST con MongoDB para una tostadora de café de especialidad del Quindío. Cubre la planta de tueste en Armenia, cuatro tiendas (Armenia, Calarcá, Salento y Filandia) y la venta en línea. Proyecto de Bases de datos NoSQL, Universidad del Valle.

## Ejecutar con MongoDB Atlas

Necesita Java 25 y acceso de red al cluster Atlas `univalle.ouwavpd.mongodb.net`. La URI se pasa por variable de entorno o por el archivo `.env`; no se guardan credenciales en el repositorio. Usa un usuario de base de datos con permisos de lectura y escritura sobre `origenquindio`.

Puedes definir las variables en el archivo local `.env` (está ignorado por Git):

```properties
ORIGEN_MONGODB_URI=mongodb+srv://USUARIO:CONTRASENA@univalle.ouwavpd.mongodb.net/?retryWrites=true&w=majority&appName=Univalle
ORIGEN_MONGODB_DATABASE=origenquindio
```

La aplicación carga ese archivo automáticamente; si la misma variable está definida en el entorno, gana la del entorno. Reemplaza usuario y contraseña por tus credenciales de Atlas y no compartas ni subas el archivo.

Linux/macOS:

```bash
export ORIGEN_MONGODB_URI='mongodb+srv://USUARIO:CONTRASENA@univalle.ouwavpd.mongodb.net/?retryWrites=true&w=majority&appName=Univalle'
export ORIGEN_MONGODB_DATABASE='origenquindio'
./gradlew bootRun
```

Windows PowerShell:

```powershell
$env:ORIGEN_MONGODB_URI = 'mongodb+srv://USUARIO:CONTRASENA@univalle.ouwavpd.mongodb.net/?retryWrites=true&w=majority&appName=Univalle'
$env:ORIGEN_MONGODB_DATABASE = 'origenquindio'
.\gradlew.bat bootRun
```

Reemplaza `USUARIO` y `CONTRASENA` por las credenciales creadas en Atlas. Si la contraseña contiene caracteres reservados de URI, codifícala para URL. Configura también en Atlas el acceso de red para la IP desde la que se ejecuta la aplicación. No publiques la URI ni la contraseña.

Sin `ORIGEN_MONGODB_URI` la aplicación usa el MongoDB local de `docker-compose.yml` (`docker compose up -d`).

La aplicación web queda en http://localhost:8080 y Swagger en http://localhost:8080/swagger-ui/index.html.

La aplicación web está en `src/main/resources/static` y usa HTML, CSS y JavaScript sin compilación. Cada pantalla es un módulo de `js/vistas`. Las fotos son de Unsplash, se cargan desde su servidor y cada una muestra el crédito de su autor.

Para llenar la base Atlas vacía con doce meses de datos sintéticos relacionados (esto escribirá datos en la nube):

```bash
./gradlew bootRun --args='--spring.profiles.active=demo'
```

La base de datos se crea automáticamente al insertar los primeros datos. No ejecutes el perfil `demo` si quieres mantenerla vacía.
El cargador demo no reemplaza datos: solo carga si todas las colecciones del sistema están vacías. Incluye cinco fincas de los municipios de Pijao, Génova, Buenavista, Córdoba y Filandia, un año de clima y compras con precios variables, dos cataciones por lote, perfiles de clientes y demanda reforzada en temporada alta de Salento y Filandia.

## Módulos

| Ruta | Qué hace |
|---|---|
| `/api/sedes` | Planta, tiendas y sede en línea |
| `/api/proveedores` | Fincas y proveedores de insumos, con productos, precios y condiciones de pago |
| `/api/compras` | Factura de compra; crea el lote de café verde o suma insumos al inventario de la planta. `POST /{id}/pago` la marca pagada |
| `/api/tuestes` | Orden de tueste; `POST /{id}/cierre` registra los kilos de salida, la merma y el costo real |
| `/api/productos` | Cafés con su perfil de sabor y presentaciones (250 g, 500 g, 1 kg; grano o molido) |
| `/api/empaques` | Empaca café tostado, descuenta bolsas y etiquetas y numera cada bolsa |
| `/api/trazabilidad/bolsas/{codigo}` | Recorre una bolsa hasta el tueste, el lote, la compra y la finca |
| `/api/inventario` | Existencias por sede, traslados (`/traslados`) e historial de movimientos (`/movimientos`) |
| `/api/clientes` | Clientes e historial de pedidos |
| `/api/pedidos` | Venta en tienda o en línea; asigna primero las bolsas de tueste más antiguo. Cambio de estado y cancelación |
| `/api/suscripciones` | Pedidos automáticos por ciclo con reserva de stock, pausa, reanudación y cancelación |
| `/api/devoluciones` | Devolución con reembolso o reemplazo; reingresa al inventario o se da de baja según el motivo |
| `/api/calidad` | Revisión de frescura (promoción y retiro), bajas con motivo y costo, alertas del café verde |
| `/api/fincas` | CRUD de fincas, consulta por municipio y búsqueda geográfica |
| `/api/lotes` | Consulta de lotes verdes por finca, proveedor, variedad, proceso, altitud y fecha de cosecha. Los lotes del inventario se originan desde compras para conservar el costo y la trazabilidad |
| `/api/catas` | Cataciones por lote y consulta por lote, catador o fechas; cada cata actualiza el resumen de puntajes del lote |
| `/api/fincas/{fincaId}/clima` | Registro y consulta de clima por finca y fecha, con corrección y eliminación de observaciones |
| `/api/reportes/...` | `inventario`, `costo-inventario`, `ventas`, `proveedores`, `produccion`, `calidad`, `fincas`, `clientes` y `clima` |

`/api/usuarios` administra el equipo (tostadores, catadores, productores y vendedores). El reporte `clima` resume temperatura y lluvia por finca y por mes, y lo cruza con el puntaje de catación de los lotes de cada finca.

Todos los días a las 5:00 la aplicación revisa la frescura y genera los pedidos de las suscripciones. Las mismas tareas se pueden correr a mano con `POST /api/calidad/revision` y `POST /api/suscripciones/generar-pedidos`. Los días de promoción y retiro, la humedad aceptada y los meses de temporada alta se configuran en `application.properties`.

## Pruebas

Las pruebas usan la base aislada `origen_quindio_test` del MongoDB local en Docker (no modifican Atlas). Inicia el replica set local:

```powershell
docker compose up -d
.\gradlew.bat test
```
