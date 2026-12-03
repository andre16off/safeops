# SafeOps

Sistema web para la gestión de riesgos operacionales por área de trabajo: registro de áreas y riesgos
con su nivel, tratamiento con fotos de evidencia, responsables y plazos, alertas, inspecciones con
lista de verificación, incidentes y acciones preventivas.

Proyecto final del curso **Desarrollo Web Integrado** (UTP), Unidad 3: integración de back-end y front-end.

**Integrantes:** Andre Villavicencio Morocho, Raul Eduardo Zurita Rodriguez, Fátima Zadith Ortega Silva,
Astrid Milenka Coveñas Ipanaque, Oscar Salomón Bustamante Calderón y Heydi Antonella Quispe Seminario.

## Estructura del repositorio

| Carpeta | Contenido | Tecnología |
|---|---|---|
| `backend/` | API REST con autenticación JWT y roles | Java 21, Spring Boot 4, Spring Security, Spring Data JPA, MySQL (H2 en local) |
| `frontend/` | Interfaz de usuario | Angular 21, TypeScript, SASS |
| `render.yaml` | Configuración opcional para desplegar la API en Render | — |

Otros archivos útiles: `backend/postman/SafeOps.postman_collection.json` (pruebas en Postman),
`backend/probar-endpoints.ps1` (misma verificación por consola) y `backend/Dockerfile` (imagen de la API).

## Requisitos

- JDK 21
- Node.js 20.19 o superior
- MySQL 8 (solo si se quiere usar MySQL; por defecto la API usa H2 en archivo)

## Configuración inicial

La clave JWT y las contraseñas de las cuentas iniciales no están en el repositorio.
Antes de ejecutar la API por primera vez:

1. En `backend/`, copia `application-local.properties.example` como `application-local.properties`.
2. Completa los tres valores (una clave JWT de al menos 32 caracteres y las contraseñas
   de las cuentas `superadmin` e `invitado`).

También se pueden definir como variables de entorno: `JWT_SECRET`,
`SAFEOPS_ADMIN_PASSWORD` y `SAFEOPS_INVITADO_PASSWORD`.

## Ejecución local

```powershell
# Terminal 1: API en http://localhost:8080
cd backend
.\mvnw.cmd spring-boot:run

# Terminal 2: interfaz en http://localhost:4200
cd frontend
npm install
npm start
```

Al iniciar, la API crea las cuentas `superadmin` (ADMIN) e `invitado` (GUEST) y, si la base está vacía,
carga datos de ejemplo con sus fotos (se desactiva con `safeops.demo.cargar=false`).
Las cuentas nuevas se crean desde la pantalla de registro con rol USER.

### Con MySQL

Por defecto la API guarda los datos en H2 (`backend/data/`). Para usar MySQL se activa el perfil `mysql`:

```powershell
cd backend
$env:DB_URL = "jdbc:mysql://localhost:3306/safeops?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true"
$env:DB_USER = "root"
$env:DB_PASSWORD = "tu-clave-de-mysql"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=mysql"
```

Hibernate crea las tablas solo (`ddl-auto=update`). Si no se definen las variables, se usa
`localhost:3306`, la base `safeops` y el usuario `root` sin contraseña.

## Documentación y pruebas de la API

- **Swagger UI:** `http://localhost:8080/swagger-ui.html`. Inicia sesión con `POST /api/auth/login`,
  copia el `token` de la respuesta y pégalo en el botón **Authorize**.
- **Postman:** importa `backend/postman/SafeOps.postman_collection.json`, escribe las contraseñas en las
  variables `adminPassword` y `guestPassword` y ejecuta la colección con **Runner**. Son 49 peticiones
  con sus verificaciones (login, roles 401/403, CRUD, validaciones 400, conflictos 409).
- **Pruebas automatizadas:** `cd backend` y `.\mvnw.cmd clean test` (usan una base H2 en memoria).
- **Verificación por consola:** `powershell -ExecutionPolicy Bypass -File .\backend\probar-endpoints.ps1`
  con la API en ejecución.

## Roles

| Rol | Consultar | Registrar y editar | Eliminar | Administrar usuarios |
|---|---|---|---|---|
| ADMIN | Sí | Sí | Sí | Sí |
| USER | Sí | Sí | No | No |
| GUEST | Sí | No | No | No |

## Despliegue

El despliegue tiene tres partes: la base de datos MySQL, el back-end y el front-end. Los nombres de
plataforma son ejemplos; sirve cualquiera que acepte Docker (back-end) y sitios estáticos (front-end).

### 1. Base de datos MySQL

Crea una base MySQL en la nube (cualquier proveedor) y anota el servidor, el puerto, el nombre de la
base, el usuario y la contraseña. La cadena de conexión tiene esta forma:
`jdbc:mysql://SERVIDOR:3306/BASE?useSSL=true&serverTimezone=America/Lima`

### 2. Back-end (por ejemplo en Render)

1. Crea un **Web Service** a partir de este repositorio con **Root Directory** `backend` y entorno **Docker**
   (o usa el archivo `render.yaml` como Blueprint).
2. Define estas variables de entorno (ver `backend/.env.example`):

   | Variable | Valor |
   |---|---|
   | `SPRING_PROFILES_ACTIVE` | `mysql` |
   | `DB_URL`, `DB_USER`, `DB_PASSWORD` | datos de la base MySQL |
   | `JWT_SECRET` | clave de al menos 32 caracteres |
   | `SAFEOPS_ADMIN_PASSWORD`, `SAFEOPS_INVITADO_PASSWORD` | contraseñas de las cuentas iniciales |
   | `CORS_ORIGENES` | dirección del front-end desplegado (paso 3) |

3. Cuando termine, abre `https://TU-API/swagger-ui.html` para comprobar que responde.

### 3. Front-end (por ejemplo en Vercel)

1. Edita `frontend/src/environments/environment.prod.ts` y escribe la URL del back-end, terminada en `/api`
   (por ejemplo `https://TU-API/api`). Sube el cambio al repositorio.
2. Crea un proyecto en Vercel con **Root Directory** `frontend`. El archivo `frontend/vercel.json` ya indica
   el comando de compilación, la carpeta de salida (`dist/safeops-web/browser`) y la redirección de las rutas
   de Angular.
3. Copia la dirección que te da Vercel y ponla en la variable `CORS_ORIGENES` del back-end; vuelve a
   desplegar el back-end.

### 4. Comprobación

Entra a la dirección del front-end, inicia sesión con `superadmin` o `invitado` y revisa que carguen las
áreas y los riesgos. Si aparece "No se pudo conectar con la API", revisa la URL de `environment.prod.ts`
y la variable `CORS_ORIGENES`.

Las fotos de ejemplo están en `backend/demo/imagenes/` y se incluyen en la imagen de Docker.

## Más información

La estructura, las rutas, la autenticación y las validaciones del front-end están en `frontend/README.md`.
