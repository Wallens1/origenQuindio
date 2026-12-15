# Origen Quindío

Sistema de gestión para una tostadora de café de especialidad: proveedores y compras, lotes y trazabilidad, tueste, empaque, inventario, ventas y suscripciones. Incluye una interfaz web y una API REST con MongoDB.

## Requisitos

- Java 25
- Docker con Docker Compose, para usar MongoDB local
- O una instancia propia de MongoDB Atlas

## Ejecutar con MongoDB local en Docker

La configuración predeterminada usa el contenedor MongoDB definido en `docker-compose.yml`, publicado solo en `localhost:27027`. El contenedor inicia un replica set de un nodo, necesario para las transacciones de inventario.

Desde la raíz del proyecto:

```bash
docker compose up -d
./gradlew bootRun
```

En Windows PowerShell:

```powershell
docker compose up -d
.\gradlew.bat bootRun
```

La aplicación usa la base local `origen_quindio`. La interfaz queda en <http://localhost:8080> y la documentación Swagger en <http://localhost:8080/swagger-ui/index.html>.

Para detener MongoDB sin borrar sus datos:

```bash
docker compose down
```

No agregues `-v` si deseas conservar el volumen local.

## Ejecutar el dataset de investigación

El perfil `investigacion` carga en MongoDB local una copia anonimizada y fija del dataset de investigación: 20 colecciones y 76.879 documentos. Es un snapshot, no se conecta a Atlas ni se sincroniza con cambios posteriores. Este perfil selecciona `localhost:27027` y la base `origenquindio_investigacion`, incluso si existe un `.env` configurado para Atlas.

Inicia MongoDB y la aplicación desde la raíz del proyecto:

```bash
docker compose up -d
./gradlew bootRun --args='--spring.profiles.active=investigacion'
```

En Windows PowerShell:

```powershell
docker compose up -d
.\gradlew.bat bootRun --args="--spring.profiles.active=investigacion"
```

La primera ejecución importa el snapshot por lotes. La carga solo se realiza si la base no contiene documentos; al terminar se guarda un marcador para evitar duplicados. Si la base ya tiene datos, el importador no los borra ni los modifica y omite la carga. Para conservar este comportamiento seguro, no ejecutes el perfil contra una base con datos que quieras reemplazar.

## Ejecutar con MongoDB Atlas

Puedes configurar Atlas con variables de entorno o mediante un archivo `.env` local en la raíz del proyecto. El archivo `.env` está excluido de Git; no lo compartas ni lo subas.

Contenido de ejemplo para `.env` (reemplaza los valores con tus propias credenciales):

```properties
ORIGEN_MONGODB_URI=mongodb+srv://USUARIO:CONTRASENA@TU_CLUSTER/?retryWrites=true&w=majority
ORIGEN_MONGODB_DATABASE=origen_quindio
```

También puedes definir las variables directamente.

Linux/macOS:

```bash
export ORIGEN_MONGODB_URI='mongodb+srv://USUARIO:CONTRASENA@TU_CLUSTER/?retryWrites=true&w=majority'
export ORIGEN_MONGODB_DATABASE='origen_quindio'
./gradlew bootRun
```

Windows PowerShell:

```powershell
$env:ORIGEN_MONGODB_URI = 'mongodb+srv://USUARIO:CONTRASENA@TU_CLUSTER/?retryWrites=true&w=majority'
$env:ORIGEN_MONGODB_DATABASE = 'origen_quindio'
.\gradlew.bat bootRun
```

Configura en Atlas el acceso de red para la IP del equipo que ejecuta la aplicación. Si la contraseña contiene caracteres reservados de URI, codifícala para URL. Las variables del entorno tienen prioridad sobre `.env`. No configures la URI en archivos versionados.

## Funcionalidades

| Área | API principal |
|---|---|
| Sedes e inventario | `/api/sedes`, `/api/inventario`, `/api/inventario/traslados`, `/api/inventario/movimientos` |
| Fincas, clima y cataciones | `/api/fincas`, `/api/clima`, `/api/catas` |
| Proveedores, compras y lotes | `/api/proveedores`, `/api/compras`, `/api/lotes` |
| Productos, tueste y empaque | `/api/productos`, `/api/tuestes`, `/api/empaques`, `/api/trazabilidad/bolsas/{codigo}` |
| Clientes, pedidos y suscripciones | `/api/clientes`, `/api/pedidos`, `/api/suscripciones` |
| Devoluciones | `/api/devoluciones` |
| Calidad y frescura | `/api/calidad` |
| Reportes | `/api/reportes/...` |

Las rutas de consulta y los esquemas de entrada se pueden explorar en Swagger. La aplicación sirve la interfaz web desde `/`.

- `/api/devoluciones`: devolución con reembolso o reemplazo; reingresa al inventario o se da de baja según el motivo.
- `/api/calidad`: revisión de frescura (promoción y retiro), bajas con motivo y costo, alertas del café verde.
- `/api/catas`: además de la consulta por lote, permite filtrar por catador y por rango de fechas; cada cata actualiza el resumen de puntajes del lote.
- `/api/reportes/...`: `inventario`, `costo-inventario`, `ventas`, `proveedores`, `produccion`, `calidad`, `fincas`, `clientes` y `clima`. El reporte `clima` resume temperatura y lluvia por finca y por mes, y lo cruza con el puntaje de catación de los lotes de cada finca.

`/api/usuarios` administra el equipo (tostadores, catadores, productores y vendedores).

### Tareas programadas

Todos los días a las 5:00 la aplicación revisa la frescura y genera los pedidos de las suscripciones. Las mismas tareas se pueden correr a mano con `POST /api/calidad/revision` y `POST /api/suscripciones/generar-pedidos`. Los días de promoción y retiro, la humedad aceptada y los meses de temporada alta se configuran en `application.properties`.

### Aplicación web

La aplicación web está en `src/main/resources/static` y usa HTML, CSS y JavaScript sin compilación. Cada pantalla es un módulo de `js/vistas`. Las fotos son de Unsplash, se cargan desde su servidor y cada una muestra el crédito de su autor.

## Datos de demostración

Para llenar una base vacía con doce meses de datos sintéticos relacionados, arranca con el perfil `demo` (si tienes configurado Atlas, esto escribirá datos en la nube):

```bash
./gradlew bootRun --args='--spring.profiles.active=demo'
```

En Windows PowerShell:

```powershell
.\gradlew.bat bootRun --args='--spring.profiles.active=demo'
```

La base de datos se crea automáticamente al insertar los primeros datos. No ejecutes el perfil `demo` si quieres mantenerla vacía. El cargador demo no reemplaza datos: solo carga si todas las colecciones del sistema están vacías. Incluye cinco fincas de los municipios de Pijao, Génova, Buenavista, Córdoba y Filandia, un año de clima y compras con precios variables, dos cataciones por lote, perfiles de clientes y demanda reforzada en temporada alta de Salento y Filandia.

## Pruebas

Las pruebas usan MongoDB local en la base aislada `origen_quindio_test`; no escriben en Atlas. Inicia el contenedor antes de ejecutarlas:

```bash
docker compose up -d
./gradlew test
```

En Windows PowerShell:

```powershell
docker compose up -d
.\gradlew.bat test
```
