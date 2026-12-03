# SafeOps Web

Front-end en Angular 21 de **SafeOps**, el sistema de gestión de riesgos operacionales.
Consume la API REST de Spring Boot (carpeta `backend`) con autenticación JWT.

## Requisitos

- Node.js 20.19 o superior (probado con Node 24)
- La API (carpeta `backend`) en ejecución en `http://localhost:8080`

## Cómo ejecutar

```powershell
# 1. Levantar la API (en la carpeta backend)
.\mvnw.cmd spring-boot:run

# 2. Levantar el front-end (en la carpeta frontend)
npm install
npm start
```

Abrir `http://localhost:4200`.

El front-end llama a `/api` y el servidor de desarrollo reenvía esas peticiones a
`http://localhost:8080` (ver `proxy.conf.json`). La ruta base se configura en
`src/environments/environment.ts`.

## Estructura

```text
src/
├── environments/environment.ts   Dirección de la API
├── styles/                       SASS global: variables, base y componentes
└── app/
    ├── app.routes.ts             Rutas y guards
    ├── app.config.ts             Router, HttpClient e interceptor
    ├── core/                     Servicios, interceptor JWT, guards, modelos y validaciones
    ├── layout/shell              Cabecera y navegación de las vistas con sesión
    ├── shared/                   Matriz de riesgo, insignia de nivel, avisos y botón de tema
    └── features/
        ├── auth/                 Login y registro
        ├── inicio/               Panel de inicio con el resumen de riesgos
        ├── areas/                Lista y formulario de áreas
        ├── riesgos/              Lista, formulario y detalle de riesgos
        └── usuarios/             Lista de cuentas (solo ADMIN)
```

## Vistas y rutas

| Ruta | Vista | Acceso |
|---|---|---|
| `/login` | Inicio de sesión | Sin sesión |
| `/registro` | Crear cuenta | Sin sesión |
| `/inicio` | Panel de inicio: riesgos por nivel, por celda de la matriz y por área | Todos los roles |
| `/areas` | Lista de áreas (tarjetas) | Todos los roles |
| `/areas/nueva`, `/areas/:id/editar` | Formulario de área | ADMIN, USER |
| `/areas/:areaId/riesgos` | Riesgos de un área (tabla) | Todos los roles |
| `/areas/:areaId/riesgos/nuevo` | Formulario de riesgo | ADMIN, USER |
| `/riesgos` | Todos los riesgos, con búsqueda, filtros y orden por columna | Todos los roles |
| `/riesgos/:id` | Detalle del riesgo | Todos los roles |
| `/riesgos/:id/editar` | Formulario de riesgo | ADMIN, USER |
| `/usuarios` | Lista de cuentas | ADMIN |

## Autenticación y roles

- El login guarda el token JWT, el usuario y el rol en `localStorage`.
- `auth.interceptor.ts` agrega `Authorization: Bearer <token>` a cada petición a la API.
  Si la API responde 401, cierra la sesión y redirige a `/login`.
- `auth.guard.ts` protege las rutas: sin sesión se redirige a `/login`; un invitado
  que intenta abrir un formulario vuelve a su vista inicial.
- Después del login, ADMIN y USER entran a `/inicio` y GUEST a `/riesgos`.
- Los botones de registrar, editar y eliminar se muestran según el rol
  (GUEST solo consulta, USER registra y edita, ADMIN además elimina).
  La API valida los mismos permisos.

## Consumo de la API

| Método | Endpoint | Dónde se usa |
|---|---|---|
| POST | `/api/auth/login`, `/api/auth/register` | Login y registro |
| GET | `/api/areas`, `/api/areas/{id}` | Lista y edición de áreas |
| POST / PUT / DELETE | `/api/areas`, `/api/areas/{id}` | Formulario y lista de áreas |
| GET | `/api/riesgos`, `/api/riesgos/{id}` | Tabla y detalle |
| GET | `/api/areas/{areaId}/riesgos` | Riesgos de un área |
| GET | `/api/riesgos/nivel/{nivel}` | Filtro por nivel (JPQL) |
| GET | `/api/riesgos/impacto-minimo/{impacto}` | Filtro por impacto mínimo (JPQL) |
| POST | `/api/areas/{areaId}/riesgos` | Registrar riesgo |
| PUT / DELETE | `/api/riesgos/{id}` | Editar y eliminar riesgo |
| GET / DELETE | `/api/usuarios`, `/api/usuarios/{id}` | Lista y eliminación de cuentas (ADMIN) |

## Validaciones de los formularios

Formularios reactivos. Los mensajes aparecen debajo de cada campo y los errores
que devuelve la API (400, 404, 409) se muestran en la misma vista.

| Formulario | Reglas |
|---|---|
| Login | Usuario y contraseña obligatorios |
| Registro | Usuario de 4 a 30 caracteres (letras, números, `.`, `-`, `_`); contraseña de 8 a 72; confirmación igual a la contraseña |
| Área | Nombre obligatorio, de 3 a 100 caracteres; ubicación obligatoria, hasta 150 |
| Riesgo | Peligro de 3 a 120 caracteres; descripción de 10 a 255; probabilidad e impacto obligatorios, de 1 a 5 |

## Otras funciones

- **Tema claro y oscuro.** El botón de la cabecera cambia el tema; la elección se guarda
  en `localStorage` y, si no hay ninguna, se usa la preferencia del sistema.
- **Búsqueda y orden.** La tabla de riesgos busca por peligro, descripción o área
  (sin distinguir tildes ni mayúsculas) y se ordena al hacer clic en los encabezados.
- **Avisos.** Registrar, guardar y eliminar muestran una notificación que se cierra sola.

## Fotos y actualización en vivo

- El formulario de riesgo permite adjuntar una **foto de evidencia** desde la computadora.
  Se reduce a 1280 px en el navegador y se sube con `POST /api/riesgos/{id}/foto` (multipart).
  La ficha del riesgo la muestra.
- **`/en-vivo`**: monitor que muestra cada riesgo registrado al instante y alerta los de nivel
  alto (con sonido opcional). Las tablas y el panel de inicio también se actualizan solos.

Por dentro, la API mantiene una conexión **Server-Sent Events** (`GET /api/eventos`) con cada
navegador y le envía los eventos `riesgo-creado`, `riesgo-actualizado`, `riesgo-foto` y
`riesgo-eliminado`. `core/en-vivo.service.ts` la abre con `fetch` (para enviar el token JWT) y
reconecta sola si se corta.

## Seguimiento, impresión y exportación

- **Estado del riesgo**: cada riesgo está *Abierto*, *En tratamiento* o *Cerrado*, con una
  **acción correctiva** opcional. Para cerrarlo, la acción correctiva es obligatoria (la regla
  está en el formulario y en la API con `@AssertTrue`). Los riesgos antiguos se leen como abiertos.
- La lista de riesgos tiene la columna **Estado** y un filtro por estado.
- **Exportar a Excel**: descarga un CSV (UTF-8 con BOM, para que Excel lea las tildes) con lo que
  muestra la tabla, ya filtrado y ordenado. Código en `core/exportar.ts`.
- **Imprimir ficha**: en el detalle del riesgo. Usa el diálogo de impresión del navegador, donde
  también se puede guardar como PDF. Los estilos `@media print` ocultan la navegación y siempre
  imprimen en papel claro, aunque esté activo el tema oscuro.
- **Avance del tratamiento** (Inicio): porcentaje de riesgos cerrados y una barra por nivel con
  cuántos siguen abiertos, en tratamiento o cerrados. Los riesgos altos ya cerrados salen de la
  lista de pendientes.

## Diseño

Inspirado en apple.com y en derivative.ca (TouchDesigner):

- **Base al estilo Apple**: lienzo gris claro, bloques blancos redondeados, barra de navegación
  translúcida, titulares grandes y botones en forma de píldora. Fuente **Geist**, instalada como
  paquete npm (`@fontsource-variable/geist`), así que funciona sin internet.
- **La consola** (Inicio): un panel oscuro con una red de nodos como las de TouchDesigner.
  Las áreas se conectan con sus riesgos y cada riesgo con su nivel; los cables toman el color
  del nivel y los de nivel alto llevan un pulso. Al pasar el puntero por un nodo se resaltan
  sus conexiones; al hacer clic se abre. Componente: `shared/red-nodos.ts`.
- **Tema oscuro** en grafito. Al imprimir, la ficha siempre sale en claro.
- Los colores están en `styles/_base.scss` y los componentes comunes en `styles/_componentes.scss`.

## Tratamiento con evidencias

En la ficha de cada riesgo, el bloque **Tratamiento** muestra los tres pasos
(Abierto → En tratamiento → Cerrado) unidos por un cable:

- **Iniciar tratamiento** (riesgo abierto) y **Cerrar riesgo** (riesgo en tratamiento) abren una
  ventana que pide una **foto de evidencia** y una nota. Sin foto no se puede avanzar. Al cerrar,
  la nota queda como acción correctiva.
- **Antes y después**: la foto del reporte junto a la del último paso.
- **Historial**: cada paso con quién lo hizo, cuándo, la nota y su foto.
- El estado ya no se cambia desde *Editar*: solo avanza con este flujo.

API: `POST /api/riesgos/{id}/tratamiento` y `POST /api/riesgos/{id}/cierre` (multipart con
`nota` y `foto`; 409 si el riesgo no está en el estado correcto, 400 si falta la foto o la nota),
`GET /api/riesgos/{id}/seguimientos` y `GET /api/seguimientos/{id}/foto`.

Imágenes de ejemplo: los 9 riesgos de prueba tienen fotos hechas con IA (Figma) del antes, el
tratamiento y el después. Al arrancar, la API las descarga en `backend/demo/imagenes/` y las
aplica a los riesgos de prueba que aún no tienen foto ni historial. Se desactiva con
`safeops.demo.cargar=false` en `application.properties`.

## Responsables, alertas, inspecciones e incidentes

- **Responsable y plazo**: al iniciar el tratamiento se elige un responsable (ADMIN o USER) y una
  fecha límite. Si el plazo pasa, el riesgo aparece **vencido** en rojo en la ficha, la lista y el Inicio.
- **Mis tareas** (`/mis-tareas`): tratamientos y acciones preventivas asignados al usuario,
  ordenados por plazo.
- **Alertas** (campanita): asignaciones, plazos por vencer (2 días) y vencidos, riesgos altos nuevos,
  incidentes e inspecciones con hallazgos. Se actualizan en vivo.
- **Inspecciones** (`/inspecciones`): lista de verificación de 8 puntos por área. Cada «No» crea un
  riesgo con su foto, o se enlaza con uno igual que siga abierto. Muestra el % de cumplimiento.
- **Incidentes** (`/incidentes`): accidentes y casi accidentes, registrados desde la ficha del
  riesgo. Si el riesgo estaba cerrado, el incidente lo **reabre**. Incluye el contador de días sin accidentes.
- **Acciones preventivas**: en la ficha del riesgo, con responsable y fecha límite, además de la
  acción correctiva.

API nueva: `/api/alertas`, `/api/inspecciones`, `/api/areas/{id}/inspecciones`,
`/api/riesgos/{id}/incidentes`, `/api/incidentes`, `/api/riesgos/{id}/preventivas`,
`/api/preventivas/{id}/completar`, `/api/preventivas/mias` y `/api/usuarios/responsables`.
