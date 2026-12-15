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

Las rutas de consulta y los esquemas de entrada se pueden explorar en Swagger. La aplicación sirve la interfaz web desde `/`.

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
