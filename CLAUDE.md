
# 🖥️ PROYECTO: BACKEND (proyecto_key)

**Repositorio:** https://github.com/abel1313/proyecto_key

Este es el **backend/API** del sistema. Expone endpoints REST que el frontend (`producto_venta_online`) consume.

## Endpoints principales por módulo

### Productos y Variantes
- `GET /v1/productos/obtenerProductos` - listado paginado de productos
- `GET /v1/productos/buscarNombreOrCodigoBarra` - búsqueda por nombre o código
- `POST /v1/productos/save` - crear producto
- `PUT /v1/productos/update` - actualizar producto
- `GET /v1/variantes/buscar` - búsqueda de variantes con imagen
- `GET /v1/variantes/porProducto/{id}` - variantes de un producto

### Clientes y Auth
- `POST /auth/login` - acceso con usuario/contraseña
- `POST /auth/refresh` - renovar token JWT
- `POST /auth/logout` - cerrar sesión
- `GET /v1/clientes/search` - búsqueda de clientes
- `POST /v1/clientes/save` - crear cliente

### Imágenes
- Se consume el microservicio `micro_imagenes` internamente
- `GET /v1/imagenes/file/{id}` - descargar imagen completa
- `GET /v1/imagenes/thumbnail/{id}` - miniatura de imagen

### Chat y Gestión
- `POST /chatbot/mensaje` - enviar mensaje al chatbot
- `GET /admin/configuracion-negocio` - config del negocio
- `POST /admin/gestion-roles` - permisos de roles

---

# Instrucciones de comportamiento

- **Todo se le explica al dueño en español**: respuestas, avisos de avance mientras se trabaja, resúmenes y preguntas. Nunca en inglés (pedido 2026-10-13). Lo refuerza un hook `UserPromptSubmit` y `"language": "spanish"` en `.claude/settings.json`.
- No pidas confirmación antes de hacer cambios en el código
- No preguntes si puedes proceder con cambios en el código
- Ejecuta directamente y muestra el resultado
- Solo pregunta si hay ambigüedad real en el requerimiento
- **NO hacer git commit ni git push automáticamente** — hacer los cambios en los archivos localmente y esperar a que el usuario diga explícitamente "sube" o "haz commit" para ejecutar git commit y/o push.

## Regla — no escribir tests automáticos: se anotan en `TESTS_PENDIENTES.md` (2026-10-06)

Decisión del dueño: *"ya no sigas haciendo tests, ni Angular ni Spring, porque a cada rato cambian;
lo que sí necesito es un doc con las pruebas que faltan: se hace algo nuevo y se apunta 'esto
necesita un test que compruebe esto y esto'"*.

- **No se escriben ni se actualizan tests automáticos**: ni JUnit/Mockito/Spring en el back, ni
  Jasmine/Karma ni Playwright (`e2e/`) en el front. El código cambia tan seguido que se reescribían
  a cada rato.
- **Cada cambio nuevo deja su entrada en `TESTS_PENDIENTES.md`** (raíz del repo), en el mismo
  cambio que el código: fecha, qué se hizo, dónde vive (clase y método, o componente) y la lista
  **"Debe comprobar"** con casos concretos — qué entra y qué tiene que salir, incluidos los casos
  de error (ej. *"cambiar 4 piezas de una línea de 3 → 400 'Solo hay 3'"*). Así, el día que se
  escriban, ya está todo dicho.
- **Sí se sigue comprobando que compile** antes de entregar: `mvn -q compile` en el back,
  `ng build --configuration development` en el front.
- **Los tests que ya existen no se borran.** Si un cambio rompe uno, no se arregla: se anota en
  `TESTS_PENDIENTES.md`, sección "Tests existentes que quedaron viejos". Los deploys no corren
  tests (`-DskipTests` en el Dockerfile del back; el front solo hace `ng build`), así que no bloquean.
- **Esto no quita** la guía de pruebas manuales para QA (skill `pruebas-de-impacto`) ni la regla de
  correr cada `.sql` en una base desechable antes de entregarlo: eso es comprobar el script, no un test.
- Cuando el dueño diga que ya se escriban, se toman de `TESTS_PENDIENTES.md`.

## Regla — cada prueba de QA trae su botón 🧪 que da de alta lo que necesita (2026-10-13)

Pedido del dueño: *"que ya estén los pedidos de las pruebas como los pedí… dar de alta lo que se
necesita para las pruebas"*.

- **Ninguna prueba de `PRUEBAS_PENDIENTES_*.md` le pide al dueño que busque, anote o arme datos.** Si
  su "Antes de empezar" necesita algo en un estado dado (un artículo de $100, un modelo deshabilitado,
  un Ir pagando con $40, un pedido cancelado…), la prueba lleva su botón **🧪 Preparar prueba N**
  (Sistema → 🗑️ Limpiar caché → 🧪 Datos de prueba) y el documento dice *"toca 🧪 Preparar prueba N"*
  con la tabla de lo que crea. También existe **🧪 Preparar todas las pruebas**.
- Pedidos, ventas y abonos salen de los **servicios reales**, nunca de un `INSERT`. El catálogo, del
  generador de prueba y solo sobre modelos de marca "Prueba QA". Solo funciona en `inventario_key_qa`.
- **El nombre exacto de la prueba va en la venta (R20):** el cliente de cada pedido se llama "Prueba 24 K4" y los
  modelos "QA Prueba 17 Art-A". El documento de pruebas busca esos nombres, nunca una clave suelta (K4) ni nada de
  menos de 3 letras (regla de los buscadores).
- **Si una prueba sale mal se reinicia (R21):** tocar **🧪 Preparar prueba N** otra vez quita lo de esa prueba
  (pedidos cancelados con el servicio real, modelos dados de baja; nada se borra) y la vuelve a crear. **🗑 Quitar**
  solo quita.
- **También rifas, códigos de compra y usuarios de prueba (R23, 2026-10-14):** si una prueba pide "un usuario con tal rol",
  el 🧪 crea `qa.prueba{N}` con el rol `ROLE_QA_PRUEBA_{N}` y los permisos exactos; **la contraseña nunca la pone ni
  la muestra el código**: el documento dice *"Sistema → Usuarios → qa.pruebaN → Resetear contraseña"*.
- Cómo se agrega una prueba: skill **`preparar-prueba`**. Reglas: `hexagonal/datosprueba/README.md` (R16–R23).
- **Cuando el dueño pida "dame el caso", "la prueba", "lo que falta y lo que llevo" o "no entiendo el paso N"**: skill **`dar-el-caso`**. El caso se da **completo en el chat**, cada paso con *Dónde* (menú → submenú → pantalla), *Haz* (botón exacto y valor a escribir) y *Debes ver* (texto exacto), con ✅ en lo que ya pasó. Nunca una tabla de títulos ni "sigue el documento" (pedido del 2026-10-14).
- **Al terminar cualquier cambio, y antes de decir "ya quedó documentado" o de ofrecer "sube"**: skill **`documentar`** (qué documento recibe cada cosa —`CAMBIOS_FRONT.md`, `TESTS_PENDIENTES.md`, `PLAN_*.md`, `PRUEBAS_PENDIENTES_*.md`, README del dominio, inventario de tablas, registro de migraciones, bitácora de trámites— con su formato y el checklist). Reúne las reglas de documentación de este archivo; si chocan, gana este archivo.

## Flujo Git — cómo hacer los merges

### Orden de ramas
```
dev → qa → main/master
```
El código siempre sube de izquierda a derecha. Nunca al revés en el flujo normal.

### Flujo del día a día
```
1. Desarrollas en dev
2. Pruebas OK  →  merge dev → qa
3. QA aprueba  →  merge qa → main
```

### Comandos
```bash
# dev → qa
git checkout qa && git pull origin qa
git merge dev --no-ff -m "Merge dev → qa: descripción"
git push origin qa

# qa → main
git checkout main && git pull origin main
git merge qa --no-ff -m "Merge qa → main: descripción"
git push origin main
```

### Excepción — hotfix directo en main
Si se arregla algo en main que dev y qa necesitan:
```bash
# Bajar a dev
git checkout dev && git merge main --no-ff && git push origin dev

# Bajar a qa
git checkout qa && git merge main --no-ff && git push origin qa
```

### Regla importante
`main` no tiene RabbitMQ configurado — los YMLs de cada rama son independientes.
El merge solo mueve código Java, nunca sobreescribe los YMLs del ambiente destino.

### Feature que no va a llegar a main junto con el resto → rama propia (feature branch)

**Por qué existe esta regla:** el 2026-08-21 hubo que llevar `qa` a `main` con una excepción (todo
menos el módulo de redes sociales, bloqueado por credenciales de prod sin definir y App Review de
Meta sin aprobar). Como redes sociales se había desarrollado directo en `dev` mezclado commit a
commit con todo lo demás durante semanas, promoverlo a `main` significó revisar a mano archivo por
archivo qué sacar de un merge de 164 archivos — lento y con riesgo de error. Para que esto no se
repita:

**Regla:** si una feature tiene una razón conocida por la que NO va a poder subir a `main` junto
con el resto en el próximo ciclo (depende de credenciales que faltan, de una aprobación externa
pendiente, de una decisión de negocio sin cerrar, etc.), se desarrolla en su propia rama
(`feature/nombre-corto`, creada desde `dev`), **no directo en `dev`**. Solo se mergea esa rama a
`dev` (y de ahí sigue el flujo normal a `qa`/`main`) cuando ya se sabe que va a poder subir junto
con todo lo demás. Mientras siga bloqueada, se prueba en la rama propia (o se levanta un ambiente
aparte si hace falta probarla desplegada) sin contaminar `dev`/`qa`.

Si una feature bloqueada **ya** se mezcló en `dev`/`qa` antes de saber que iba a bloquear (como
pasó con redes sociales), no hay que deshacer el historial — simplemente el día que toque promover
a `main` se hace la exclusión a mano una vez (como el 2026-08-21) y, desde ahí en adelante, esa
feature específica se sigue tratando en su propia rama hasta que se resuelva.

**Consecuencia práctica para cambios chicos que SÍ van directo a `main`** (como agregar dos campos
a un endpoint que ya existe): si en ese momento `dev`/`qa` cargan por delante una feature bloqueada
que `main` no tiene (caso redes sociales hoy), promoverlos a `main` **no puede ser un
`git merge qa` normal** — eso traería de vuelta la feature bloqueada. Hay que promoverlos con
`git cherry-pick` de los commits puntuales del cambio chico directo a `main`, no con merge del
branch completo, hasta que la feature bloqueada se resuelva y vuelva a quedar todo parejo.

### Mapeo rama → base de datos

| Rama | Base de datos |
|---|---|
| `dev` | `inventario_key_qa` |
| `qa` | `inventario_key_qa` |
| `main` / `master` | `inventario_key` (sin sufijo) |

`dev` y `qa` apuntan a la misma BD (`inventario_key_qa`). **Aclaración del dueño (2026-11-11): `dev` no tiene base propia; la única base de pruebas es la de QA** (las migraciones se corren ahí). `main` apunta a la BD de producción (`inventario_key`).

---

## Estrategia de versionado — URLs y Spring Boot

### Regla de versionado en `proyecto_key`

**PATRÓN A SEGUIR:** El versionado se hace mediante prefijos URL (`/v1/`, `/v2/`, etc.). El `/v1/` SIEMPRE va en el `@RequestMapping` a nivel de **clase**, nunca en decoradores de métodos.

#### Cómo crear un nuevo controller

```java
// ✅ CORRECTO
@RestController
@RequestMapping("/v1/mi-recurso")  // ← /v1/ aquí, a nivel de clase
public class MiRecursoController {
    
    @GetMapping("/buscar")  // ← sin /v1/, solo la ruta del método
    public ResponseEntity<?> buscar() { ... }
    
    @PostMapping("/save")
    public ResponseEntity<?> save() { ... }
}
// Resultado: GET /v1/mi-recurso/buscar, POST /v1/mi-recurso/save
```

```java
// ❌ INCORRECTO
@RestController
@RequestMapping("/mi-recurso")  // ← /v1/ falta aquí
public class MiRecursoController {
    
    @GetMapping("/v1/buscar")  // ← nunca aquí
    public ResponseEntity<?> buscar() { ... }
}
// Resultado: GET /mi-recurso/v1/buscar  (ruta confusa)
```

### ¿Por qué `/v1/` en la clase y no en el método?

- **Claridad:** la versión es responsabilidad del recurso completo, no de cada operación.
- **Consistencia:** todos los endpoints del recurso quedan bajo la misma versión.
- **Mantenibilidad:** si mañana sube a `/v2/`, cambias UN decorador (@RequestMapping), no todos los métodos.
- **Routing correcto:** Spring construye la URL concatenando: `/v1/mi-recurso` + `/buscar` = `/v1/mi-recurso/buscar`.

### Opciones de versionado en Spring Boot

Spring Boot no impone una estrategia única. Las más comunes son:

| Opción | Implementación | Ejemplo | Ventajas | Desventajas |
|---|---|---|---|---|
| **URL-based (la que usamos)** | `/v1/`, `/v2/` en @RequestMapping | GET `/v1/productos` | Obvio, fácil de versionar por recurso, cacheable | URLs largas, más rutas para mantener |
| **Header-based** | Accept header o custom header | `Accept: application/vnd.company.v1+json` | URLs limpias, clientes explícitos | Menos obvio, más complejo en cliente |
| **Query parameter** | ?version=1 en la URL | GET `/productos?version=1` | Opcional, flexible | Confuso si se mezcla con otros params |
| **Subdomain** | api.v1.dominio.com vs api.v2.dominio.com | Requiere DNS | URLs limpias por versión | Infraestructura DNS más compleja |

**Nuestra elección (URL-based)** es la más simple, más estándar en la industria y más fácil de probar en clientes (curl, Postman, navegador). Si en el futuro necesitas cambiar, la migración es sencilla (cambiar decoradores y documentación).

### Referencia de conversión

Cuando hayas heredado código con `/v1/` en métodos, el patrón de conversión es:

```java
// Antes (migración v1 completada)
@RequestMapping("/imagen")
public class ImageneController {
    @GetMapping("/v1/{id}")
    public ResponseEntity<byte[]> getImagen(@PathVariable Integer id) { ... }
}

// Después
@RequestMapping("/v1/imagenes")
public class ImageneController {
    @GetMapping("/{id}")
    public ResponseEntity<byte[]> getImagen(@PathVariable Integer id) { ... }
}
```

Controllers ya corregidos (2026-09-17): `ImageneController`, `ImagenPresentacionController`, `VarianteController`.

---

## Deployment automático — CI/CD en GitHub Actions

### Workflows configurados

| Rama | Workflow | Deploy a | Docker tags |
|---|---|---|---|
| `main` | `producto-actions.yml` | **Producción** (default) | `latest`, `v<run_number>` |
| `qa` | `producto-actions-qa.yml` | **QA** | `qa` |

### Cómo funciona el deployment

1. **Push a rama → GitHub Actions se dispara automáticamente**
   - Push a `main` → dispara `producto-actions.yml`
   - Push a `qa` → dispara `producto-actions-qa.yml`

2. **Cada workflow:**
   - Checkout del código
   - Build de imagen Docker
   - Push a Docker Hub con etiquetas específicas
   - Deploy automático via SSH + kubectl:
     - Prod: `kubectl rollout restart deployment proyecto-key-deployment -n default`
     - QA: `kubectl rollout restart deployment proyecto-key-deployment -n qa`

3. **Resultado:** El container se reinicia con la imagen nueva en ~1-2 minutos después del push

### Nota para hotfixes

Cuando hagas un hotfix directo en `main` (ej. producción está rota):
- El push a `main` dispara `producto-actions.yml` automáticamente
- **No esperes a que bajemos a `dev`/`qa` después** — el deploy a prod es inmediato
- Luego el hotfix se baja a `qa` y `dev` con los merges normales (`main → qa → dev`)

---

## Regla — documentar migración de endpoints en CAMBIOS_FRONT.md

`CAMBIOS_FRONT.md` es la **única fuente de verdad** para endpoints y cambios de contrato de cara
al front. Otros archivos `.md` de endpoints en la raíz del proyecto (`API_CONTRATOS.md`,
`ENDPOINTS_FRONT.md`, `ENDPOINT_FRONT.md`, `cambios_y_endpoints.md`, `endpoints_palabras_clave.md`,
`ENDPOINTS_MIGRACION_V1.md`) están marcados como desactualizados — no se mantienen, no confiar en
ellos, y no crear documentos nuevos de este tipo: todo va en `CAMBIOS_FRONT.md`.

Cada vez que se migre un endpoint (se cree una versión v2), documentar en `CAMBIOS_FRONT.md`:
- **Request:** método HTTP + URL completa con contexto (`/mis-productos/...`) + params si aplica
- **Response:** solo los campos que el front necesita consumir; si el response es grande, recortar al mínimo útil (omitir campos internos, IDs de disco, rutas de servidor). Si es binario (bytes), indicar el Content-Type y que el body son bytes, no JSON.
- Indicar claramente qué cambia respecto a la versión anterior (diferencia clave)
- Si hay 204/404/500 posibles, documentarlos con una línea cada uno

### Checklist obligatorio antes de decir "ya quedó documentado"

No basta con documentar lo último que se dijo. Antes de dar por cerrada la documentación de una
sesión de cambios de backend:
1. Releer **toda** la conversación de la sesión (no solo el último mensaje) y listar mentalmente
   cada endpoint, campo, flujo o comportamiento que se haya mencionado como necesario para el front.
2. Verificar, uno por uno, que cada punto de esa lista tenga su párrafo correspondiente en
   `CAMBIOS_FRONT.md` — no asumir que "ya quedó" sin releer el archivo.
3. Si algo del código ya se comportaba de cierta forma antes de la sesión (no fue un cambio nuevo)
   pero el usuario preguntó por eso explícitamente, documentarlo igual — evita que se vuelva a
   preguntar después.
4. Si se corrige un bug de autorización/seguridad, documentar también el "antes" (qué fallaba) y
   el "después", no solo el endpoint nuevo — el front necesita saber qué comportamiento cambia.

### Regla — CAMBIOS_FRONT.md es espejo bidireccional con el repo del front (documentos_front_back_nodevedaades_jade)

`CAMBIOS_FRONT.md` vive en dos lugares y **debe quedar idéntico en ambos cuando se sincroniza**:
- Aquí: `D:\proyectos\proyecto_key_new\CAMBIOS_FRONT.md`
- Repo del front: `D:\proyectos\documentos_front_back_nodevedaades_jade\CAMBIOS_FRONT.md` (rama `main`, sin dev/qa)

**⚠️ NO tocar el repo del front (ningún archivo, incluido `CAMBIOS_FRONT.md`) sin que el usuario lo
pida explícitamente en ese momento.** No hay autorización permanente ni automática — ni para
sincronizar el doc, ni para pushear commits del front que estén sin subir, ni para ningún otro
`cp`/`git add`/`git commit`/`git push` ahí. Esto revierte una autorización anterior que sí era
automática; se dejó así a propósito después de dos incidentes donde tocar ese repo por cuenta
propia generó fricción (ver memoria `feedback_no_tocar_repo_front_sin_permiso`).

**Lo que sí se puede hacer sin pedir permiso:** leer el repo del front (`git log`, `git diff`,
`git show`, comparar contra la copia local) para informar al usuario si hay contenido nuevo o
diferencias — la restricción es sobre escribir/modificar/pushear, no sobre consultar.

**Cuando el usuario SÍ pida sincronizar**, seguir este procedimiento:
1. Revisar primero cuál de los dos tiene el cambio más reciente (`git fetch origin` +
   `git log -1` **comparando contra `origin/main`, no solo el HEAD local** — un commit puede
   existir localmente en el repo del front sin haberse pusheado nunca).
2. **Si el cambio se originó aquí:** copiar el archivo completo a la ruta del repo del front,
   sobrescribiendo el destino (no fusionar a mano), confirmar con `diff` que quedaron idénticos, y
   hacer commit + push a `main` de ese repo.
3. **Si el cambio se originó en el repo del front:** copiar ese archivo de vuelta a
   `proyecto_key_new/CAMBIOS_FRONT.md`, sobrescribiendo el de aquí.
4. El resto de ese repo (`CLAUDE.md`, `README.md`, otros archivos que ya existan ahí) no se toca —
   solo `CAMBIOS_FRONT.md`.
5. Si **ambos lados tienen cambios distintos y no triviales a la vez** (conflicto real, no solo
   uno más nuevo que el otro), no se sobrescribe nada solo: mostrar el diff al usuario y preguntar
   cuál gana antes de pisar contenido.

## Regla — variables de entorno nuevas en un deployment de K8s

El deployment del back lee **cada variable por separado** (`secretKeyRef`): agregar una llave a
`db-secret` no basta, también hay que darla de alta en el deployment (`kubectl set env ...
--from=secret/db-secret --keys=...`) y reiniciar el pod. Para verificar, **medir caracteres**
(`sh -c 'echo ${#VARIABLE}'`), nunca `printenv | grep -c`: ese cuenta la variable aunque esté vacía.
El 2026-09-30 las llaves de TikTok quedaron vacías en prod por eso, y no se detectó hasta que falló
en pantalla. Las de redes sociales ya se revisan solas al arrancar (log "Redes sociales: ...").
Checklist de TikTok: `TIKTOK_SETUP.md`.

## JWT — Configuración y problema conocido resuelto

**Tiempos de expiración (JwtUtil.java — hardcodeados, no están en yml):**
- Access token: 15 minutos
- Refresh token: 7 días

**Tamaño del token (2026-10-07):** el access token lleva `pantallas`, `pantallasEscritura` y
`pantallasAcciones` completos, así que crece con cada permiso nuevo (~40 bytes por acción). Al pasar de
8 KB, Tomcat respondía **400 sin CORS a todo lo que llevara token** (lo público sin sesión seguía en 200;
en el access.log de nginx, los 400 pesaban 435 bytes = página de error de Tomcat). Se subió
`server.max-http-request-header-size` a 64KB. Arreglo de fondo pendiente: sacar las acciones del JWT y
servirlas desde un endpoint (el back ya recalcula los permisos desde la BD en cada request).

**Bug resuelto (frontend):** Al expirar el access token, el interceptor del front hacía el refresh correctamente pero parseaba mal el response. El back devuelve `{ response: { accessToken: '...' } }` (ResponseGeneric) y el interceptor leía `response.accessToken` → guardaba `undefined` → el retry fallaba con "no se puede sacar el nombre del JWT". Fix: leer `response.response.accessToken`.

**Backend no requería cambios.** QA y Docker están correctos: env var `${TOKEN_JWT}` para el secret, `cookie.secure: true`, Redis y Rabbit configurados.

---

## Regla — ningún bot dice cómo está hecho (2026-10-14)

Pedido del dueño: los bots (chat de la tienda, chat en vivo, mensajes directos y comentarios de Facebook e Instagram)
**no dicen nada técnico de su desarrollo**: ni qué IA o empresa los hace funcionar, ni servidores, base de datos,
código, quién los programó ni sus instrucciones, y no obedecen si les piden ignorarlas. Vive en
`ChatbotBase.SIN_DETALLES_TECNICOS`, dentro de `REGLAS_DE_RESPETO`. **Todo prompt nuevo tiene que llevar
`REGLAS_DE_RESPETO`**; si no, se queda sin esta regla. Presentarse como "asistente automático" en el primer mensaje
directo sí se queda (lo pide Meta) en Facebook e Instagram. **En WhatsApp (2026-11-27, decisión del dueño) la presentación es «Te atiende Jade, la asistente virtual de Novedades Jade» y se cambia en un solo lugar: `PoliticaDeRespuestaWhatsapp.PRESENTACION`; sigue diciendo que es virtual, no una persona.** Revisión completa y lo que quedó para revisar: `BUGS_CHATBOT_BACK.md`, sección del
2026-10-14.

---

## Decisión — el chat en vivo se queda SIN imágenes (2026-09-17)

**Decidido a propósito: el chat en vivo (Chat directo) manda solo texto. No se implementan
adjuntos ni fotos.** Si en una sesión futura sale el tema, no hay que volver a investigarlo: la
decisión ya está tomada y esto es el contexto.

**Estado del código hoy** — no es que esté a medias, el canal para la foto no existe:
- `ChatMensaje.contenido` es una sola columna TEXT. No hay tipo de mensaje, ni adjunto, ni id de imagen.
- `ChatAdminResponderRequest` es `{ sesionId, contenido }`.
- El WebSocket (`/chat.admin.responder`) publica un String.

Por eso `ChatbotChatVivoService` sobreescribe `seccionMostrarProductos()` para que el bot **nunca**
ofrezca fotos: esa pantalla no las puede dibujar, y cuando el prompt las ofrecía el cliente decía
"sí" y se quedaba esperando una imagen que no llega.

**Lo que se hace en su lugar:** el admin pega el link del producto en el chat como texto, y el
cliente lo abre en la tienda. El bot ya dirige para allá ("lo puedes ver en la tienda en línea") o
ofrece pasar la conversación a una persona. Cero desarrollo y el cliente descarga desde la tienda,
que ya sirve miniaturas.

**Si algún día se retoma, tres cosas que ya se investigaron:**
1. **URL, nunca base64.** El micro de imágenes ya expone `v1/imagenes/file/{id}` y
   `v1/imagenes/thumbnail/{id}`. Incrustar base64 en el mensaje infla 33%, el navegador no lo
   cachea nunca y `chat_mensaje.contenido` se llena de blobs que se rebajan en cada carga del
   historial. Ya se limpió ese patrón en las rifas.
2. **Redimensionar es obligatorio, no opcional.** `max-file-size` está en 200MB
   (`application.yml`), así que nada impide mandarle al cliente una foto de 8 MB sin darse cuenta
   — y los datos móviles los paga él. Referencia: foto cruda 2–5 MB, redimensionada ~1000px
   100–300 KB, miniatura 20–50 KB.
3. **El limpiador nocturno las borraría.** `ReconciliacionImagenService.limpiarDiscoDia()` corre a
   las 4 AM y elimina todo archivo de `ruta_imagenes` que no esté registrado en `imagen`,
   `imagen_presentacion` o `logo`. Una tabla nueva de imágenes de chat hay que agregarla a esa
   lista o las fotos desaparecen cada noche (es el bug que ya pasó con las imágenes de
   presentación).

Alcance completo estimado: migración de `chat_mensaje`, endpoint de subida para el admin, campo
nuevo en el payload del WebSocket, redimensionado, alta en el limpiador nocturno, más la pantalla
del admin y la burbuja del cliente en el repo del front.

---

Micro servicio que permite compras de bolsas, pantalones faldas de mujer
1.- controlador AbstractController permite generar un CRUD generico
2.- AdminController permite eliminar la cache de redis
3.- AuthController 
    1.1 loginpermite acceder al sistema, incluye seguridad al intentar acceder varias veces y la contrasena incorrecta, genera el token y el refresh token ademas de
         utilizas las cokies para no alamacenar en el navegador y devuelve el token
    1.2 refresh permite validar el token y renovarlo
    1.3.- logout limpia el token y cierra la sesion

4.- controlador ChatbotController
    4.1- mensaje valida que la ip no este bloqueada, si esta bloqueada lo hace que espero unos minutos para volver a enviar mensaje, 
    el chat bot analiza loq ue poregunto y obtiene los productos de la base de datos para dar una respuesta en caso de que pregunto por algo de lo que vendemos
5.- controlador ClienteControllerImpl extiende AbstractController para obtener el CRUD y contiene mas endpoint para save que sobreewscribe al del abtract
    buscar cliente por id y puscar clientes paginados por nombre

6.- controlador ProductosControllerImpl maneja productos
    6.1 GET /productos/obtenerProductos - lista paginada de productos (publica)
    6.2 GET /productos/buscarNombreOrCodigoBarra - busqueda paginada por nombre o codigo de barras (publica)
    6.3 POST /productos/save y PUT /productos/update - guardan/actualizan producto; al enviar imagenes se guardan automaticamente en las variantes que ya tenga el producto
    6.4 GET /productos/findById/{id} - detalle del producto
    6.5 DELETE /productos/deleteBy/{id} - elimina producto con sus variantes e imagenes
    6.6 GET /productos/admin/diagnostico-imagenes/{productoId} - ADMIN: diagnostica por que no aparece la imagen de un producto en el listado
        Responde:
        - totalImagenesLocalDB: cuantas imagenes tiene el producto en la BD local (tabla producto_imagen_copy)
        - imagenesLocalDB: detalle de cada imagen (id, nombre, extension, rutaDisco)
        - imagenPresenteEnMicroservicio: si el microservicio externo devuelve imagen al hacer el listado
        - detalleExternoLista: "imagen presente con datos" / "null - el microservicio no devolvio respuesta" / "error: ..."
        Casos posibles:
          totalImagenesLocalDB=0 → nunca se guardo la imagen en BD
          totalImagenesLocalDB>0 y imagenPresenteEnMicroservicio=false → BD tiene el registro pero el microservicio no tiene el archivo
          totalImagenesLocalDB>0 y imagenPresenteEnMicroservicio=true → todo correcto, revisar cache

7.- controlador VarianteController maneja variantes de productos
    7.1 GET /variantes/buscar - busqueda paginada de variantes con imagen incluida (publica)
    7.2 GET /variantes/porProducto/{productoId} - variantes de un producto
    7.3 POST /variantes/guardarConImagenes - guarda variantes con sus imagenes
    7.4 POST /variantes/inicializarDesdeProducto - crea variantes en lote desde un producto con imagenes opcionales
    7.5 GET /variantes/imagenes/{varianteId} - imagenes de una variante especifica
    7.6 DELETE /variantes/{varianteId}/imagenes - elimina imagenes especificas de una variante
    7.7 GET /variantes/admin/diagnostico-imagenes/{varianteId} - ADMIN: diagnostica por que no aparece la imagen de una variante en el listado
        Responde:
        - totalImagenesLocalDB: cuantas imagenes tiene la variante en BD local (tabla variante_imagen)
        - imagenesLocalDB: detalle de cada imagen (id, nombre, extension, rutaDisco)
        - idsConDatosEnMicroservicio: IDs cuyo archivo existe en el microservicio de imagenes
        - idsSinDatosEnMicroservicio: IDs que estan en BD pero el microservicio no tiene el archivo
        - consistente: true si todos los IDs de BD tienen archivo en el microservicio
        Casos posibles:
          totalImagenesLocalDB=0 → nunca se guardo la imagen en BD
          idsSinDatosEnMicroservicio no vacio → BD tiene el registro pero el archivo se perdio en el microservicio
          consistente=true → todo correcto, revisar cache
---

## Reglas de comportamiento del catálogo y los buscadores

Descubierto en la validación de QA del 2026-09-17. Anotado para no volver a investigarlo.

### El nombre del archivo tiene que coincidir con los bytes al subir al micro

`micro_imagenes` valida cada subida con `ValidadorImagenSubida`: compara los **magic bytes** del
archivo contra la extensión del nombre y contra el Content-Type declarado. Si no coinciden,
responde **400** y no guarda nada.

El front recorta las fotos en un canvas, que **siempre saca JPEG**, pero conserva el nombre
original que eligió el usuario. Una foto `logo.png` llega con bytes JPEG y nombre `.png`, y el
micro la rechaza. Por eso todo lo que sube al micro pasa primero por
`Utils/NombreArchivoImagen.normalizar(nombre, bytes)`, que renombra según los bytes reales
(detección idéntica a la del micro). Son 3 puntos: `VarianteServiceImpl.subirImagenes()`,
`VarianteServiceImpl.subirImagenesMultipart()` y `ProductosServiceImpl.relacionProductoImagen()`.

Renombrar arregla las dos validaciones de un tiro, porque Spring deduce el Content-Type de la
parte a partir de la extensión del filename al escribir el multipart.

**Si se agrega otro punto que suba al micro, tiene que llamar a `normalizar()`.**

### Un 400 del micro tiene que llegar con su mensaje

`ImageneClienteDisco.save()` desempaqueta el `message` del `MensajeError` del micro y lo propaga
como `ExceptionErrorInesperado` (→ 400 con ese texto). Antes el admin veía solo
`"400 Bad Request from POST .../v1/imagenes"` y el motivo real se perdía.

### El catálogo público exige 4 condiciones — un producto sin imagen NO aparece

`IVarianteRepository.buscarVariantesPublicoFiltrado` filtra por:

```sql
WHERE v.stock > 0 AND p.habilitado = '1' AND v.habilitado = '1' AND p.esCatalogoInterno = false
  AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)
```

Las 4 se cumplen o el modelo no se ve en la tienda. **No hay que darlo de alta dos veces:** si se
creó en el admin y no aparece en `tienda/buscar`, es que le falta stock, habilitado o imagen.
Un fallo al subir la imagen se manifiesta como "el producto no aparece en la tienda" y como
"aparece en el listado pero sin miniatura" (`producto_imagen_copy` nunca se escribe, así que el
listado no tiene `imagenId`).

### Eliminar = baja lógica, nunca DELETE de la fila

Hay **13 tablas** que apuntan a `variante` (`detalle_pedido`, `detalle_venta_variante`, `resena`,
`favorito`, `promocion_detalle`, `configurar_rifa_variante`, `ramo_armado`, `lugar_entrega`...).
Borrar la fila dejaría el historial de ventas y pedidos apuntando a algo que no existe.

Tanto `ProductosServiceImpl.deleteByIdProducto()` como
`VarianteServiceImpl.deleteByIdVariante()` dejan `habilitado = 0` y borran solo las imágenes.
El stock del producto padre no se toca. En la interfaz el texto dice **"dar de baja"**, no
"eliminar", y no promete que sea irreversible: se puede volver a habilitar, lo único que no
vuelve son las fotos.

**`AbstractController.delete` (`DELETE /<recurso>/delete`) es un stub vacío** —
`CrudAbstractServiceImpl.delete()` no hace nada y devuelve `null`. No cablear nada nuevo ahí;
cada recurso necesita su propio `deleteBy/{id}`. Ya existen para productos y variantes.

### Los buscadores de texto exigen 3 caracteres, y vacío recarga todo

**Todas las reglas de buscadores (espera de 400 ms, mínimo, vacío, `switchMap`, qué puede ofrecer un
buscador de venta/pedido) están en la skill `buscadores`. Leerla antes de crear o tocar uno.**

Regla: **menos de 3 caracteres no sale al back** (con 1 o 2 el `LIKE '%x%'` barre casi todo el
catálogo y el resultado no le sirve a nadie). **Vacío SÍ dispara** y significa "quitar el filtro
y traer todo de nuevo". No aplica a buscadores por número (número de pedido), donde 1 dígito es
válido.

En el front la constante es `Constants.MIN_CARACTERES_BUSQUEDA`. Dos trampas que ya se pagaron:
- Un `filter(t => t.length >= 3)` antes del `debounceTime` **también descarta el vacío**, así que
  limpiar el input no recarga nada y queda en pantalla el resultado anterior. El caso vacío se
  atiende aparte, antes del subject.
- Si el guard se salta cuando hay filtros activos, el término corto se cuela por el parámetro del
  filtro. El término que viaja al back se calcula una sola vez y ya filtrado por el mínimo.

### `catchError` va DENTRO del `switchMap`, no en el `subscribe`

El back contesta **404/400 cuando una búsqueda no encuentra nada**. Si ese error llega al
`subscribe`, RxJS **termina la suscripción para siempre** y el buscador queda muerto hasta
recargar la pantalla — un handler `error:` en el `subscribe` apaga el spinner pero no la revive.
El `catchError` tiene que ir en el observable interno del `switchMap`.

Pasó en `tienda/venta` y estaba igual en `tienda/update`, Reportes y el autocomplete de palabras
clave. **Cualquier buscador nuevo con `switchMap` tiene que llevarlo.**

---

## Renombrado: `modelo` → `producto` en pantalla (2026-10-20)

**Vocabulario vigente:** **Producto** = el producto base que agrupa (entidad `Producto`, tabla `producto`);
**Artículo** = lo que se vende (entidad `Variantes`, tabla `variantes`). El cliente final sigue leyendo
«producto» para lo que compra.

**Alcance: solo textos visibles** (pantallas del front, mensajes del back, nombres de menú y de acciones
en la BD). **No** se renombran: tablas, rutas, clases, campos JSON (`modelos`, `modeloId`, `tipo:"MODELO"`),
claves de permiso (`ver-todos-los-modelos`, `crear-variantes`; viajan en el JWT) ni la carpeta
`dominio/modelo` (es el «modelo» de la arquitectura, no del negocio).

Los nombres de Gestión de roles salen de `submenu`/`accion_submenu`: los cambia
`migration_renombre_producto_etiquetas.sql` (idempotente, crea respaldos `*_bkp_modelo_producto`).
No cambia claves de permiso, así que no hace falta volver a entrar; basta recargar la pantalla.
Detalle completo en `RENOMBRE_MODELO_A_PRODUCTO.md`.

---

## Renombrado en curso: `variante` → `artículo` (2026-09-22)

**El nombre real del negocio es "artículo", no "variante".** `variante` fue un nombre técnico que se
filtró hasta la pantalla, y hoy el admin lee "variante" donde piensa "artículo". Se está renombrando,
pero **no de golpe**: un rename masivo de `variantes` toca 13 tablas con FK, todos los endpoints
`/v1/variantes/...` y medio front.

### Cómo se hace

**Oportunista, no como tarea aparte.** Cada vez que se toque un archivo por cualquier otra razón y
ahí aparezca `variante`, se aprovecha y se renombra **lo que sea seguro renombrar en ese archivo**.
No se abre un PR "de renombrado" ni se barre el repo entero.

### Qué SÍ se renombra

- Textos de pantalla en el front: labels, títulos, botones, mensajes de error, tooltips, breadcrumbs.
- Mensajes que el back manda al usuario (`ExceptionErrorInesperado`, mensajes de validación).
- Comentarios y nombres de variables locales cuando ya se está editando ese bloque.
- Documentación nueva.

### Qué NO se renombra todavía

- **Nombres de tablas y columnas** (`variantes`, `variante_imagen`, `producto_id`…). Eso necesita
  migración coordinada con los 13 FKs.
- **Quitar las rutas viejas** (`/v1/variantes/...`). Desde 2026-10-06 (rama
  `rename/variante-a-articulo`) existe `/v2/articulos/...` conviviendo con `/v1/variantes/...` (mismo
  controller, mismas reglas de seguridad en espejo) y el front de esa rama ya llama a `/v2`. Las `/v1`
  se quedan hasta que el front de prod deje de usarlas. **Toda regla nueva de `/v1/variantes` en
  `SecurityConfig` va también con `/v2/articulos`**: si no, la ruta `/v2` cae en el GET público.
  Inventario y pruebas: `RENOMBRE_VARIANTE_A_ARTICULO.md`.
- **Nombres de clases y DTOs** (`Variantes`, `VarianteDto`, `VarianteServiceImpl`) mientras las rutas
  sigan diciendo `variantes` — que el código y la URL se llamen distinto confunde más de lo que ayuda.
- **Campos de request/response** (`varianteId`, `variantes: []`). Son contrato con el front.

### Dónde se hace — solo `dev` y `qa` por ahora

El renombrado se acumula en `dev` y `qa`. **A `main` no sube renombrado suelto**: los hotfixes que
van directo a prod llevan únicamente el arreglo, sin aprovechar para renombrar de paso — si no, cada
hotfix arrastra ruido a producción y el cherry-pick se vuelve imposible de revisar.

Cuando el renombrado esté completo y probado en QA, se promueve a `main` como un cambio propio.

### Aplica igual en el front (`producto_venta_online`)

Misma regla y mismo alcance: textos de pantalla sí, rutas de Angular y nombres de interfaces que
espejean el contrato del back todavía no.

---

---

## Paso a producción del 2026-10-15 (hecho)

- **Back:** `qa` → `main` (merge `--no-ff`), deploy verde. **Front:** `qa` → `master`, deploy verde.
- **SQL en `inventario_key`:** los 10 scripts del paso corridos (1–7 antes del deploy, 8–10 —diseño Jade— después del back y antes del front).
- **Todos los usuarios tuvieron que volver a entrar** (los permisos viajan en el JWT).
- Plan y bitácora: `PLAN_PASO_A_PROD_2026-10-15.md` y `PROD_SQL_2026-10-15.md`.

## Hotfix a producción del 2026-11-26 (hecho)

Tres hotfix directos a `main` (se bajaron a `qa` y a `dev` con `git cherry-pick`, no con merge, para no arrastrar lo que `main` no tiene):

| # | Commit en `main` | `qa` / `dev` | Qué cerró |
|---|---|---|---|
| 1 | `a2db9413` | `034c309f` / `155434fd` | El cobro ya no se cae si falta la tabla `detalle_pedido_precio_grupo` o su columna `origen`; tope de `size` en listados públicos (200) y `findAll` (1000); swagger y api-docs apagados en `application-docker.yml`; se quita un origen CORS viejo; `/auth/refresh` y `/auth/logout` exigen el header `X-Requested-With` (solo con el perfil de producción). |
| 2 | `8e7fe414` | `3cf5aee3` / `c46adaf9` | Se borra el endpoint `POST /v1/mp/test/simular-pago/{intentId}` (existía en prod y marcaba un pedido como pagado sin cobrar); el webhook de Facebook rechaza con 403 si `FACEBOOK_APP_SECRET` está vacío. |
| 3 | `8b220639` | `123431fa` / `22993432` | Reportes atorados (PENDIENTE/GENERANDO de más de 15 min) pasan solos a ERROR y ya no bloquean al admin; un margen fuera de [0,100) ya no tumba «Precios calculados». Sin migración. |

- **Prod se revisó con `VERIFICAR_MIGRACIONES_PROD.sql`** (en la raíz de este repo; son puros `SELECT` de solo lectura a `information_schema` y `submenu`, no cambia nada). Resultado del 2026-11-26: **32 objetos revisados, ninguno falta**. Es la forma de comprobar que prod tiene todo lo que usa el código de `main`; si algún día falta algo, el script dice qué migración correr (columna `migracion`, mismo número de la lista «Pendiente para prod»).
- La consulta de márgenes fuera de rango en `producto_calculo_precio` de prod dio **0 filas** (no había datos que el hotfix 3 tuviera que omitir).
- Detalle de contrato y casos a probar: `CAMBIOS_FRONT.md` y `TESTS_PENDIENTES.md`.

## Regla — credenciales: nunca en el repositorio (2026-10-15)

`proyecto_key` y `producto_venta_online` son **repositorios públicos**. Una contraseña o llave escrita en cualquier archivo
queda a la vista de todos y en el historial, aunque se borre después.

- Las llaves y contraseñas viven en **variables de entorno de Kubernetes** (`kubectl set env`) o en el Secret, nunca en código ni en `.md`.
- `k8s/*/secret.yaml` está en `.gitignore`; en el repo solo van las plantillas `secret.example.yaml`.
- **DipoMex:** variable `DIPOMEX_API_KEY` (la lee `DopoMexService`). Sin ella el código postal se pide a mano.
- **RabbitMQ:** el micro de imágenes tiene **dos juegos** de variables (`RABBITMQ_*` y `SPRING_RABBITMQ_*`): al cambiar la contraseña hay que cambiar los dos.
- AWS ya no se usa. Procedimiento de rotación y bitácora: `SEGURIDAD_CREDENCIALES_2026-10-15.md`.
- Gitleaks (`gitleaks detect --source . --redact`) antes de un cambio grande; falsos positivos conocidos en ese documento.

## Regla — llevar lo de QA a prod SIN borrar nada (lección del 2026-11-08)

Al copiar prod → QA con un dump completo, QA perdió todo lo que solo existía en QA (tablas, columnas, pantallas del menú y permisos) y el menú de Campañas dejó de salir
hasta volver a correr las migraciones. En prod eso **no debe pasar nunca**:

1. **Jamás se restaura un dump encima de prod** ni se hace `DROP DATABASE` / `DROP TABLE` / `TRUNCATE` / `DELETE` sin WHERE en `inventario_key`. Prod solo recibe migraciones.
2. **Antes de tocar prod: respaldo** `mysqldump -u root -p --single-transaction --routines --triggers inventario_key | gzip > ~/prod_antes_$(date +%Y%m%d_%H%M).sql.gz`, y comprobar que pesa megas.
3. Las migraciones de QA pendientes en prod **no borran datos** (revisado 2026-11-08: 0 DROP/DELETE/TRUNCATE; solo CREATE TABLE IF NOT EXISTS, INSERT ... WHERE NOT EXISTS y ALTER ... ADD COLUMN;
   `migration_renombre_articulo_etiquetas.sql` solo hace UPDATE de textos del menú). Se corren completas y **en este orden**, cada una antes que el front/back que la usa:
   `migration_pago_tarjeta.sql` → `migration_submenu_corte_caja.sql` → `migration_grupo_precio_cantidad.sql` → `migration_precio_base_linea_grupo.sql` → `migration_campana.sql` → `migration_campana_personas.sql`.
   `migration_renombre_articulo_etiquetas.sql` solo cuando el front del renombrado (`variante` → `artículo`) llegue a prod.
4. Los scripts `script_categoria_por_fecha.sql`, `datos_prueba_*`, `limpiar_*` y `qa_neutralizar_contactos.sql` **no van a prod** sin orden expresa del dueño; `qa_neutralizar_contactos.sql` **nunca** (borra correos y teléfonos reales).
5. Después de correr migraciones en prod: **volver a entrar** (las pantallas viajan en el JWT) y comprobar con `SELECT` que existen las pantallas y los permisos de ROLE_ADMIN.
6. Orden de despliegue: primero la migración, luego el back, luego el front (el back sin la migración sigue vendiendo; el front sin el back no tiene a quién llamarle).

### Receta para correr un `.sql` en el VPS (errores que pasaron el 2026-11-08 y cómo evitarlos)

El 2026-11-08 la migración de QA falló tres veces por el procedimiento, no por el script. Para prod se hace **así**:

1. **El archivo `.sql` NO está en el VPS** (vive en el repo). Hay que llevarlo: `scp migration_xxx.sql ubuntu@vps-da9a48f5:~/` **desde la PC del dueño** (no desde el VPS), o crearlo en el VPS con `cat > ~/migration_xxx.sql <<'EOF' … EOF`.
   Comprobar que llegó: `ls -l ~/migration_xxx.sql` (que pese más de 0).
2. **Dos terminales distintas, no mezclar:**
   - Prompt `ubuntu@vps…$` (bash): aquí van `mysql -u root -p inventario_key < ~/migration_xxx.sql`, `mysqldump`, `kubectl`, `scp`. **Nunca** un `SELECT` aquí.
   - Prompt `mysql>`: aquí solo SQL (`SELECT …`, `USE …`). **Nunca** escribir `mysql -u root -p …` ahí (da error 1064). Para salir: `exit`.
3. **La base correcta:** QA = `inventario_key_qa`, prod = `inventario_key` (sin sufijo). Antes de correr, comprobarlo: `mysql -u root -p -e "SELECT DATABASE();" inventario_key`.
4. Si dice «ya existe», es normal (los scripts son idempotentes): se sigue.
5. **Verificar siempre** con el `SELECT` de verificación que trae el script al final, y anotar el resultado en el registro de migraciones de este archivo.
6. En prod: respaldo antes (punto 2 de arriba) y **jamás** la restauración de un dump.

### Qué se subió el 2026-11-08 y qué falta para prod (campañas de juguetes)

- QA ya tiene (back `7008db7`, front `0e96617`, ramas `dev` y `qa`): campañas con código/QR por cliente, meta por fechas, ticket con descuento, modal que no se cierra con campaña.
- Al 2026-11-08, QA ya había corrido las migraciones 14 a 17 de la lista «Pendiente para prod» (antes de renumerarla el 2026-11-26 eran la 13 a la 16) y en prod no estaba ninguna. **Desde el 2026-11-26 todas están verificadas en prod** (ver «Pendiente para prod»). Se corrían en el orden del punto 3, solo cuando el dueño ordenara pasar campañas a prod, y después de que las pruebas de `PRUEBAS_QA_2026-11-08_CAMPANAS_FLUJO.md` estuvieran todas en verde.
- Para prod: migración 17 incluida (antes de subir el back); la categoría «Juguetes» de los productos se pone en prod **solo** con `script_categoria_por_fecha.sql` y solo si el dueño lo ordena (con vista previa y solo a los que están en NULL).
- Pendiente antes de prod: textos legales (aviso de privacidad y términos) y decidir qué pasa con las devoluciones (entrega 4).

## Migraciones ya corridas — registro

Cuando se corra una migración a mano en un ambiente, anotarla aquí con la fecha, para no volver
a preguntarse si ya se ejecutó ni correrla dos veces por las dudas.

| Migración | dev / qa | prod | Fecha |
|---|---|---|---|
| `migration_submenu_ayuda_contextual.sql` | ⚠️ corrida, 0 filas (sin efecto) | ⚠️ corrida, 0 filas (sin efecto) | 2026-09-17 |
| `migration_submenu_ayuda_contextual_fix.sql` | ✅ corrida | ✅ corrida | 2026-09-17 |
| `migration_qr_destino.sql` | ✅ corrida | ✅ corrida | 2026-09-17 |
| `migration_accion_tienda_eliminar.sql` | ✅ corrida | ✅ corrida | 2026-09-22 |
| `migration_accion_pedido_cambiar_tipo.sql` | ✅ corrida | ✅ corrida | 2026-09-22 |
| `migration_accion_pedido_articulos.sql` | ✅ corrida | ✅ corrida | 2026-09-22 |
| `migration_accion_rifa_boletos_agrupados.sql` | ✅ corrida | ✅ corrida | 2026-09-22 |
| `backfill_variantes_carga_rapida.sql` | ✅ corrida | ✅ corrida | 2026-09-22 (hotfix) |
| `migration_accion_tienda_cambiar_precio.sql` | ✅ corrida | ✅ corrida | 2026-09-23 |
| `migration_grupo_pedido.sql` | ✅ corrida | ✅ corrida | 2026-09-23 |
| `migration_mensaje_directo.sql` | ✅ corrida | ✅ corrida | 2026-09-23 |
| `migration_mensaje_directo_mid.sql` | ✅ corrida | ✅ corrida | 2026-09-24 |
| `migration_pago_tarjeta.sql` (rama `feature/pago-tarjeta`: tablas `pago_tarjeta_intento` y `pago_tarjeta_devolucion` + casilla `acepta_msi` en `producto` y `variantes`) | ✅ corrida y verificada en QA (2026-10-21, versión con `estado`/`confirmada_en` en la devolución) | ⏳ después de validar en QA | 2026-10-21 |
| `migration_renombre_producto_etiquetas.sql` | ✅ corrida | ✅ corrida | 2026-10-20 |
| `migration_sesion_refresh_gracia.sql` (ventana de gracia del refresh token: `jti_anterior`, `rotado_en`) | ✅ corrida (2 columnas verificadas) | ✅ corrida en prod (2026-10-15) | 2026-10-14 |
| `backfill_estado_pedido_tipo.sql` | ✅ corrida | ✅ corrida (0 filas, nada que reparar) | 2026-09-29 / prod 2026-09-30 |
| `migration_preferencia_filtro.sql` | ✅ corrida | ✅ corrida | 2026-09-29 |
| `migration_precio_variante.sql` | ✅ corrida | ✅ corrida | 2026-09-29 (hotfix, antes del deploy) |
| `migration_usar_descuento_variante.sql` | ✅ corrida | ✅ corrida | 2026-09-29 / prod 2026-09-30 |
| `migration_accion_pedidos_filtros_y_cobro.sql` (permisos de ⚙️ Filtros y del cobro desde la card) | ✅ corrida (verificación sin_admin = 0) | ✅ corrida antes que el front (sin_admin = 0; las claves no cambian, solo textos — ver nota) | 2026-10-06 |
| `migration_tema_jade.sql` (diseño Jade por default) | ✅ corrida (estilo = jade, respaldo con 39 filas) | ✅ corrida en prod (2026-10-15) | qa 2026-10-07 |
| `datos_prueba_qa_catalogo.sql` (datos de prueba) | ⏳ pendiente | 🚫 nunca | 2026-09-29 |
| `limpiar_datos_prueba_qa_catalogo.sql` (quita lo anterior) | cuando se quiera | 🚫 nunca | — |
| `limpiar_datos_e2e_qa.sql` (da de baja lo que crean las pruebas E2E) | cuando se quiera | 🚫 nunca | — |
| `script_categoria_por_fecha.sql` (poner una categoría a los productos SIN categoría desde una fecha hasta hoy, por `producto.fecha_creacion`; con vista previa) | ✅ corrido en QA 2026-11-08 (categoría «Juguetes», desde 2026-09-12) | pendiente solo si el dueño lo ordena | 2026-11-08 |
| `qa_neutralizar_contactos.sql` (SOLO QA, NUNCA prod: quita correos y teléfonos reales después de copiar prod a QA) | cuando se copie prod a QA | 🚫 nunca | 2026-11-08 |
| `migration_entrega_pedido.sql` (entrega aparte del pago, 📦 Entregar) | ✅ corrida (columnas creadas; 846 entregados y 285 en 0; entregar=21 y regresar-entrega=22 con admin) | ✅ corrida en prod (2026-10-15) | qa 2026-10-07 |
| `migration_submenu_corte_caja.sql` (pantalla «🧾 Corte de caja» del menú, grupo Reportes, solo ROLE_ADMIN) | ✅ corrida en QA por el dueño (2026-11-05; probada 2 veces en base desechable con `MigracionSubmenuCorteCajaTest`) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-05 |
| `migration_grupo_precio_cantidad.sql` (grupos de precio por cantidad: tablas `grupo_precio_cantidad` y `grupo_precio_cantidad_producto` + pantalla «Grupos de precio por cantidad», solo ROLE_ADMIN) | ✅ qa ejecutada 2026-11-08 (probada 2 veces en H2 con `MigracionGrupoPrecioCantidadTest`) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-07 |
| `migration_precio_base_linea_grupo.sql` (tabla `detalle_pedido_precio_grupo`: el precio de antes de las líneas cobradas con precio de grupo; Fase 1b, al editar un pedido se recalcula) | ✅ qa ejecutada 2026-11-08 (probada 2 veces en H2 con `MigracionPrecioBaseLineaGrupoTest`) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-07 |
| `migration_campana.sql` (campañas: tablas `campana` y `campana_producto` + pantalla «Campañas», solo ROLE_ADMIN, después de «Grupos de precio por cantidad») | ✅ qa ejecutada 2026-11-08 (probada 2 veces en H2 con `MigracionCampanaTest`) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-07 |
| `migration_campana_personas.sql` (personas con código de campaña: tablas `campana_persona` y `campana_persona_pedido`; requiere `migration_campana.sql`) | ✅ qa ejecutada 2026-11-08 (probada 2 veces en H2 con `MigracionCampanaPersonasTest`) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-07 |
| `migration_campana_persona_cliente.sql` (columnas `cliente_id` y `cliente_sin_registro_id` en `campana_persona`, con llaves `ON DELETE SET NULL`: a qué cliente pertenece el código, para llenar sus datos al escanear el QR; solo agrega, no borra; requiere `migration_campana_personas.sql`) | ✅ qa ejecutada por el dueño 2026-11-08 (verificado: 2 columnas `cliente_id` y `cliente_sin_registro_id` y 2 llaves `fk_cper_cliente` / `fk_cper_sin_registro`; probada 2 veces en MySQL 8 desechable) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-08 |
| `migration_pedido_datos_visibles.sql` (columna `datos_visibles` en `pedidos`: cuál dato se muestra, el del cliente o el de quien recibe; solo agrega) | sin verificar en QA (correr `VERIFICAR_MIGRACIONES_PROD.sql` en `inventario_key_qa`) (2026-11-16) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | dev/qa 2026-11-16 |
| `migration_calculo_precio.sql` (historial de cálculos de precio de un producto: tabla `producto_calculo_precio`; sin ella la calculadora funciona igual, solo no guarda el historial) | sin verificar en QA (correr `VERIFICAR_MIGRACIONES_PROD.sql` en `inventario_key_qa`) (probada 2 veces en H2 el 2026-11-09 con una prueba temporal) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | dev/qa 2026-11-09 |
| `migration_reporte_categoria.sql` (tabla `reporte_generado`: reportes Excel/PDF por categoría en segundo plano; el código está en `main` desde `f8cd64ae`, 2026-11-10) | ✅ corrida en QA (2026-11-10) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-10 |
| `migration_tipo_precio_venta.sql` (columna `detalle_venta_variantes.tipo_precio`; código en `main` desde `ff06dc83`, 2026-11-11) | corrida en QA (fecha sin verificar) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-11 |
| `migration_flete_lote.sql` (viajes de compra: `compra_lote`, `compra_lote_gasto`, `compra_lote_producto` + pantalla «Fletes»; código en `main` desde `5915bc12`, 2026-11-12) | ✅ corrida en QA (2026-11-11) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-11 |
| `migration_flete_venta.sql` (tabla `venta_detalle_lote`: de qué viaje salió cada pieza vendida; requiere `migration_flete_lote.sql`) | ✅ corrida en QA (2026-11-11) | ✅ verificada en prod con consultas a `information_schema` (2026-11-26) | qa 2026-11-11 |
| `migration_accion_gastos_admin.sql` (admin puede agregar/editar/eliminar gastos) | ✅ corrida (3 acciones con admin) | ✅ corrida en prod (2026-10-15) | qa 2026-10-07 |
| `migration_datos_legales.sql` (datos legales del negocio + aceptación de Términos) | ✅ corrida | ✅ corrida en prod (2026-10-15) | qa 2026-10-07 |
| `migration_tema_filtros.sql` (fondo del recuadro de filtros y de cada filtro, en Personalización → Formularios) | ✅ corrida | ✅ corrida en prod (2026-10-15) | qa 2026-10-07 |
| `migration_tema_modal.sql` (velo detrás de una ventana abierta, en Personalización → Página) | ✅ corrida (1 fila `modal-backdrop`) | ✅ corrida en prod (2026-10-15) | qa 2026-10-08 |
| `migration_accion_tienda_venta_ver_todos.sql` (permiso "Ver todos los modelos" en Agregar artículo) | ✅ corrida (1 acción con ROLE_ADMIN) | ✅ corrida en prod (2026-10-15) | qa 2026-10-08 |
| `migration_renombre_articulo_etiquetas.sql` (solo en la rama `rename/variante-a-articulo`: menú "Agregar artículo" y textos de Gestión de roles sin "variante") | ✅ corrida (2026-10-20; versión con segundo barrido) | ⏳ cuando la rama llegue a `main` | qa 2026-10-20 |
| `migration_whatsapp_cloud.sql` (WhatsApp con la API de Meta: tablas `whatsapp_cliente` y `whatsapp_mensaje` y la pantalla `admin/whatsapp` en el menú Sistema, con Ver y Editar para ROLE_ADMIN; sin ella el resto del sistema sigue igual, solo falla WhatsApp. **Volver a entrar** después de correrla) | ✅ corrida en QA (2026-11-27, MySQL real) | ⏳ cuando `feature/whatsapp-cloud-api` llegue a `main` | feature/whatsapp-cloud-api 2026-11-26 |
| `migration_campana_descripcion.sql` (columna `campana.descripcion` TEXT NULL: texto del dueño sobre la campaña que usa el bot de WhatsApp; solo agrega; **correrla ANTES del back**, la entidad ya la mapea) | ✅ corrida en QA por el dueño (2026-12-01; probada antes 2 veces en MariaDB desechable) | ⏳ cuando `feature/whatsapp-cloud-api` llegue a `main` (antes del back) | feature/whatsapp-cloud-api 2026-11-30 |
| `migration_whatsapp_venta_en_curso.sql` (tabla `whatsapp_venta_en_curso`: artículos que el cliente confirmó por WhatsApp antes de «es todo»; solo agrega; requiere `migration_whatsapp_cloud.sql`; sin ella el bot no puede guardar artículos) | ✅ corrida en QA por el dueño (2026-11-28, MySQL real: 1 tabla y 6 columnas; antes probada 2 veces en base desechable H2) | ⏳ cuando `feature/whatsapp-cloud-api` llegue a `main` | feature/whatsapp-cloud-api 2026-11-28 |
| `migration_whatsapp_estado_compra.sql` (tabla `whatsapp_estado_compra`: estado de la compra del bot, Fase A; solo agrega; requiere `migration_whatsapp_cloud.sql`; sin ella el bot no recuerda el estado entre mensajes) | ✅ corrida en QA por el dueño (2026-12-02, MySQL real: tabla_creada = 1 y columnas = 5) | ⏳ cuando `feature/whatsapp-cloud-api` llegue a `main` (antes del back; requiere `migration_whatsapp_cloud.sql` y `migration_whatsapp_venta_en_curso.sql` ya en prod) | feature/whatsapp-cloud-api 2026-12-02 |
| `migration_whatsapp_atencion_motivo.sql` (columnas `whatsapp_cliente.atencion_motivo` VARCHAR(40) y `atencion_desde` DATETIME, ambas NULL: por qué y desde cuándo una conversación necesita a una persona; solo agrega; **correrla ANTES del back**, la entidad ya las mapea) | ✅ corrida en QA por el dueño (2026-12-02, MySQL real: 2 filas, `atencion_desde` datetime y `atencion_motivo` varchar) | ⏳ cuando `feature/whatsapp-cloud-api` llegue a `main` (antes del back; requiere `migration_whatsapp_cloud.sql`) | feature/whatsapp-cloud-api 2026-12-02 |
| `migration_horario_fin_semana.sql` (horario de sábado y domingo: columnas `hora_apertura_fin_semana` y `hora_cierre_fin_semana` en `configuracion_negocio`; solo agrega; correrla ANTES del back) | ✅ corrida en QA (2026-11-27, verificación = 2 filas) | ⏳ cuando WhatsApp llegue a `main` (ver `PASO_A_PROD_WHATSAPP.md`) | 2026-11-27 |
| `migration_codigo_postal.sql` | ✅ corrida (tabla `codigo_postal` creada) | ✅ corrida en prod (2026-10-15) | qa 2026-10-14 (antes, probada 2 veces en base desechable) |
| `migration_filtros_defecto.sql` (filtros por defecto de tienda/buscar y productos/buscar: columna `configuracion_negocio.filtros_defecto_json` + pantalla «Filtros por defecto» `admin/filtros-defecto`, solo ROLE_ADMIN, en Sistema después de «Negocio & Contactos») | ✅ corrida por el dueño en QA (verificado: submenu id 54, menu 9, orden 3; `rol_submenu` solo ROLE_ADMIN). La consulta de `filtros_defecto_json` no se pegó en el reporte | ⏳ pendiente (**antes** del back; respaldo antes; después volver a entrar) | qa 2026-12-02 |

### Pendiente para prod — lista de lo que hay que correr cuando `dev`/`qa` suban a `main`

> **✅ Verificado el 2026-11-26: las migraciones 11 a la 22 de esta lista YA ESTÁN en prod (`inventario_key`).**
> Se comprobó con `VERIFICAR_MIGRACIONES_PROD.sql` (consultas de solo lectura a `information_schema` y `submenu`): 32 objetos revisados
> (tablas, columnas, llaves y pantallas de corte de caja, grupos de precio, campañas, fletes, reporte por categoría, `tipo_precio`,
> `datos_visibles`, `origen`, `cliente_id`) y **ninguno falta**. Lo comprobado es que existen; no se revisó que `ROLE_ADMIN` tenga
> permiso en cada pantalla nueva. La tabla de abajo se conserva como **orden de referencia** (a quien monte otro ambiente): para prod, esas migraciones ya están corridas.

*(Numeración alineada el 2026-11-26 con la columna `migracion` de `VERIFICAR_MIGRACIONES_PROD.sql`: antes había dos filas «17» y la de `calculo_precio` iba después de `datos_visibles`.)*

Se mantiene al día en cada cambio: cuando algo se corre en prod, se quita de aquí y se marca ✅ en la
tabla de arriba. Orden en que se corren en `inventario_key` (prod), **antes** del deploy del back:

| # | Script | Por qué no puede faltar | Desde |
|---|---|---|---|
| 1 | `migration_entrega_pedido.sql` | La entidad `Pedido` mapea `entregado` y `fecha_entregado`: sin las columnas **truena cualquier consulta de pedidos**. Llena la entrega de los pedidos que ya existen (solo la primera vez) y da de alta `entregar` / `regresar-entrega`. Ya corrida en QA (2026-10-07) | 2026-10-07 |
| 2 | `migration_accion_gastos_admin.sql` | Sin ella el admin no ve el botón para agregar gastos. Ya corrida en QA (2026-10-07) | 2026-10-07 |
| 3 | `migration_tema_jade.sql` | Solo cuando el diseño Jade suba a `main` (cambia cómo se ve la app). Ya corrida en QA (2026-10-07) | 2026-10-01 |
| 4 | `migration_datos_legales.sql` | La entidad `Usuario` mapea `acepto_terminos`: **sin la columna falla el login**. Crea `datos_legales_negocio`. Ya corrida en QA (2026-10-07) | 2026-10-07 |
| 5 | `migration_tema_filtros.sql` | Sin ella el fondo de los filtros funciona (sale de `styles.scss`) pero **no aparece en Personalización** para cambiarlo. Solo agrega 2 filas; no cambia nada que exista. Va después de `migration_tema_jade.sql`. Ya corrida en QA (2026-10-07) | 2026-10-07 |
| 6 | `migration_tema_modal.sql` | Igual que la 5: sin ella el velo detrás de la ventana 🧩 Agregar artículos funciona (sale de `styles.scss`), solo no aparece en Personalización. Agrega 1 fila. Ya corrida en QA (2026-10-08) | 2026-10-08 |
| 7 | `migration_accion_tienda_venta_ver_todos.sql` | Sin ella solo el admin ve en Agregar artículo los modelos sin stock, deshabilitados o dados de baja (los demás roles no pueden recibir el permiso). Agrega 1 acción y se la da al admin. Ya corrida en QA (2026-10-08) | 2026-10-08 |
| 8 | `migration_accion_editar_entrega_direccion.sql` | Solo cambia el **texto** del permiso `editar-entrega` en Gestión de roles a *"Dirección (📍 en la tarjeta)"*, para que diga lo mismo que el botón de la tarjeta (antes "📍 Entrega", se confundía con "📦 Entregar"). Sin ella todo funciona; solo el nombre en Gestión de roles queda viejo. No cambia claves ni quién tiene el permiso: **no hace falta volver a entrar**. **Falta correrla en QA** (se corre cuando el front con el botón "Dirección" esté en QA) | 2026-10-13 |
| 9 | `migration_codigo_postal.sql` | Crea la tabla `codigo_postal`: sin ella falla la consulta de códigos postales. Ya corrida en QA (2026-10-14) | 2026-10-14 |
| 10 | `migration_sesion_refresh_gracia.sql` | Agrega `jti_anterior` y `rotado_en` a `sesion_refresh`: **sin ellas fallan el login y la renovación de sesión**. Ya corrida en QA (2026-10-14) | 2026-10-14 |
| 11 | `migration_submenu_corte_caja.sql` | Da de alta la pantalla `reportes/corte-caja` en `submenu` (mismo grupo que «Reportes de ventas») y se la da solo a `ROLE_ADMIN`. Sin ella el menú no muestra «🧾 Corte de caja» y el guard del front manda a `/tienda/buscar`; el endpoint `GET /v1/reportes/corte-caja` funciona igual. Requiere que el back del corte (`hexagonal/cortecaja`) y el front estén en prod. Ya corrida en QA (2026-11-05). **Después de correrla: volver a entrar** (las pantallas viajan en el JWT) | 2026-11-05 |
| 12 | `migration_calculo_precio.sql` | Crea `producto_calculo_precio` (por pieza: compra, transporte, otros, comisión de tarjeta elegida, margen, precio calculado y precio cobrado, casilla de si se actualizó el «Precio de compra», nota, usuario y fecha; se borra sola si se borra el producto). Sin ella la calculadora de precio funciona igual y solo no se guarda el historial | 2026-11-09 |
| 13 | `migration_grupo_precio_cantidad.sql` | Crea `grupo_precio_cantidad` y `grupo_precio_cantidad_producto` (un producto en un solo grupo: `producto_id` único; se borra solo si se borra el producto) y da de alta la pantalla `productos/grupos-precio` solo a `ROLE_ADMIN`. Sin ella no existen las tablas y los endpoints `/v1/grupos-precio-cantidad` fallan; el cálculo de precio por cantidad (`/v1/precio-cantidad/calcular`) y las ventas siguen funcionando porque los grupos vienen vacíos. **Después de correrla: volver a entrar** (las pantallas viajan en el JWT) | 2026-11-07 |
| 14 | `migration_precio_base_linea_grupo.sql` | Crea `detalle_pedido_precio_grupo` (una fila por línea de pedido cobrada con precio de grupo: el precio que tenía antes; se borra sola si se borra la línea). `detalle_pedidos` NO cambia. Sin ella las ventas y las ediciones funcionan como antes, pero al editar un pedido el precio de grupo **no se recalcula**. Requiere `migration_grupo_precio_cantidad.sql` | 2026-11-07 |
| 15 | `migration_campana.sql` | Crea `campana` y `campana_producto` (un producto no se repite dentro de una campaña; se borra solo si se borra la campaña o el producto) y da de alta la pantalla `productos/campanas` solo a `ROLE_ADMIN`. Sin ella `/v1/campanas` responde 500, pero `GET /v1/campanas/activa` no se usa en ventas todavía y todo lo demás sigue igual (el adaptador revisa si la tabla existe). **Después de correrla: volver a entrar** | 2026-11-07 |
| 16 | `migration_campana_personas.sql` | Crea `campana_persona` (uuid único, datos de contacto, consentimiento) y `campana_persona_pedido` (qué pedido es de quién y cuánto suma a la meta; se borra solo si se borra la persona, la campaña o el pedido). Requiere la 15. Sin ella la Venta directa **ignora la campaña** (no hay códigos ni precio de campaña) y todo lo demás sigue igual | 2026-11-07 |
| 17 | `migration_campana_persona_cliente.sql` | Agrega `cliente_id` y `cliente_sin_registro_id` (NULL, con índices y llaves `ON DELETE SET NULL` hacia `clientes` y `clientes_sin_registro`) a `campana_persona`. Solo agrega. Sin ella el back de campañas **falla al leer personas** (la entidad ya pide las columnas): correrla **antes** de subir el back que la usa. Requiere la 16 | 2026-11-08 |
| 18 | `migration_reporte_categoria.sql` | Crea `reporte_generado` (reportes Excel/PDF que el administrador pide y el back arma en segundo plano: estado, archivo en binario y vencimiento a 7 días; el job nocturno `ReporteLimpiezaScheduler` borra los vencidos). **Sin ella falla pedir el Excel/PDF**; el reporte en pantalla funciona igual. **Ya corrida en QA (2026-11-10). En prod: existe la tabla (verificado el 2026-11-26) y el código del reporte ya está en `main` desde `f8cd64ae` (2026-11-10).** | 2026-11-10 |
| 19 | `migration_tipo_precio_venta.sql` | Agrega `detalle_venta_variantes.tipo_precio` (VARCHAR 12, NULL): a qué precio se vendió cada línea — `VENTA`, `REBAJA`, `CAMPANA`, `GRUPO`, `PROMOCION` u `OTRO`. Idempotente. **Córrela ANTES de desplegar el back** (la entidad ya mapea la columna: sin ella fallan las ventas nuevas). Las ventas anteriores quedan en NULL y el reporte «Ventas» las estima | 2026-11-11 · **en prod verificada el 2026-11-26** (código en `main` desde `ff06dc83`, 2026-11-11) |
| 20 | `migration_flete_lote.sql` | Crea `compra_lote` (viaje de compra: nombre, fecha, flete total, nota), `compra_lote_gasto` (gastos extra opcionales; cada uno «cuenta para cubrir» sí/no) y `compra_lote_producto` (producto del viaje: piezas, costo y flete por pieza; un producto no se repite dentro de un viaje) + la pantalla «Fletes» (`productos/fletes`, solo ROLE_ADMIN, después de «Campañas»). Idempotente. **Fase 1: solo registra**, no toca ventas, stock ni reportes. Sin ella la pantalla Fletes da error al guardar/listar; nada más se rompe | 2026-11-11 · **corrida en QA (2026-11-11); en prod verificada el 2026-11-26** (el código de fletes ya está en `main` desde `5915bc12`, 2026-11-12) |
| 21 | `migration_flete_venta.sql` | Crea `venta_detalle_lote` (de qué viaje de compra salió cada pieza vendida: línea de venta + renglón del viaje + cantidad + flete por pieza; se borra sola si se borra la línea; el renglón del viaje no se puede borrar mientras tenga ventas). Correr **después** de la 20. Idempotente. **Sin ella las ventas siguen igual** y las piezas quedan «sin viaje» | 2026-11-11 · **corrida en QA (2026-11-11); en prod verificada el 2026-11-26** (código en `main` desde `5915bc12`, 2026-11-12) |
| 22 | `migration_pedido_datos_visibles.sql` | Agrega `pedidos.datos_visibles VARCHAR(10) NULL` (`CLIENTE` o `RECEPTOR`; NULL = se muestran los dos). Solo agrega. Sin ella las consultas de pedidos **fallan** (leen la columna): correrla **antes** de subir el back que la usa | 2026-11-16 |
| 23 | `migration_filtros_defecto.sql` | Agrega `configuracion_negocio.filtros_defecto_json` (TEXT, NULL) y da de alta la pantalla `admin/filtros-defecto` solo a `ROLE_ADMIN`. La primera vez deja la categoría JUGUETES en las dos pantallas (nada cambia hoy); idempotente, no pisa lo elegido después. **Sin la columna fallan las consultas de configuración del negocio** (la entidad `ConfiguracionNegocio` ya la mapea): correrla **antes** de subir el back. Ya corrida en QA (2026-12-02). Después: volver a entrar | 2026-12-02 |

Después de correrlas: **volver a entrar** (los permisos viajan en el JWT) y revisar con las consultas
de verificación que trae cada script al final.

**✅ El límite de encabezados de 64 KB ya está en `main` desde el 2026-10-07 (`282a530`).** Se subió
como hotfix porque en prod pasó lo mismo que en QA (ver Incidente 3 de `PASOS_SUBIDA_2026-10-07.md`).
La regla sigue: ningún script de permisos en un ambiente cuyo back no tenga ese límite.
El 2026-10-07 QA dejó de responder (400 a todo, con "blocked by CORS" en la consola) justo después de
correr `migration_entrega_pedido.sql`, `migration_accion_gastos_admin.sql` y
`migration_accion_pedidos_filtros_y_cobro.sql`: el token del admin lleva todas sus pantallas y acciones,
pasó de 8 KB y Tomcat lo rechazaba antes de llegar a la app. Arreglo:
`server.max-http-request-header-size: 64KB` en `application.yml`. En prod pasa lo mismo si se corren
esos scripts con el back viejo. Además, en la VPS, agregar `large_client_header_buffers 4 32k;` al
bloque `server` de `/etc/nginx/sites-available/backend` (prod) y `/etc/nginx/sites-enabled/backend-qa`,
y `sudo nginx -t && sudo systemctl reload nginx` (nginx corta cada encabezado en 8 KB por default).

**Ya en prod sin bajar todavía a `qa`/`dev`:** el hotfix "Crear artículos" (`f5ad4fb` en `main`,
2026-10-06) y el hotfix del 400 en 🧩 Productos (`282a530` en `main` y `161c0d4f` en `master`,
2026-10-07; al bajarlo, en `application.yml` ya está el límite de 64 KB en `dev`/`qa`: queda una
sola vez). Al bajarlo con merge: en `VarianteServiceImpl` gana lo de `dev` (ya heredaba del modelo
desde el 2026-09-30, solo cambia un comentario); en `CrudAbstractServiceImpl.typeError()` gana lo de
`main` (`dev` todavía dice "El codigo postal ya existe" para cualquier restricción de la base).

**Las tres de 2026-09-22** dan de alta los permisos de los botones nuevos: los del detalle de
pedido (`cambiar-tipo`, y `agregar-articulo`/`cambiar-articulo`/`quitar-promocion`) y los de
boletos de rifa agrupados (`cargar-boletos-agrupado`/`agregar-participacion`/`quitar-participacion`).
Sin correrlas, esos endpoints responden **403 a todo el mundo, incluido el admin**. La lista completa con los comandos
y la consulta de verificación está al final de `PRUEBAS_QA_STOCK.md`, sección
**"Scripts que hay que ejecutar"**.

Recordar que después de correrlas hay que **volver a entrar**: los permisos viajan dentro del JWT y
un token viejo no trae la autoridad nueva.

`migration_mensaje_directo.sql` crea `mensaje_directo_social` y `mensaje_directo_pausa`, las del bot
de mensajes directos de Instagram. Antes no existían en ninguna base, así que ese bot nunca contestó:
las respuestas por DM que recibían los clientes eran las automáticas de Meta Business Suite. Si
las dos quedan prendidas, el cliente recibe dos respuestas.

`migration_precio_variante.sql` agrega `variantes.precio_venta` y `variantes.precio_rebaja` (NULL =
el artículo usa el precio del producto): el 💲 de la card ahora cambia el precio de **un** artículo.
**Correrla antes del deploy**: la entidad `Variantes` ya mapea las dos columnas y sin ellas falla
cualquier consulta de artículos. Es idempotente y no mueve ningún precio.

`migration_usar_descuento_variante.sql` agrega `variantes.usar_descuento` (R8 del dominio precio:
el check "Precio descuento" del 💲 hace que el artículo se venda al descuento). **Correrla antes del
deploy**: la entidad `Variantes` ya mapea la columna y sin ella falla cualquier consulta de artículos.
Idempotente, no cambia ningún precio (todos nacen en 0). Probada dos veces en MySQL 8 local, también
con `--safe-updates`. **Ya corrida en qa y en prod** (prod 2026-09-30: columna creada,
0 artículos con descuento activo): el back con R8 ya puede desplegarse a prod sin romper consultas.

`datos_prueba_qa_catalogo.sql` crea 200 productos y 400 artículos de prueba (código de barras
`2099000000001`–`2099000000200`, marca "Prueba QA") para probar ventas, pedidos y tienda en QA.
Cada INSERT exige `DATABASE() = 'inventario_key_qa'`, así que en prod no hace nada. Reusa imágenes
de productos reales (no crea ni borra imágenes). `limpiar_datos_prueba_qa_catalogo.sql` los da de
baja y quita sus ligas de imagen. Ambos probados en MySQL 8 local antes de entregarlos.

`migration_accion_pedidos_filtros_y_cobro.sql` pone al día los permisos de **Mis pedidos** en
Gestión de roles (2026-10-06): da de alta 9 acciones para los bloques nuevos de ⚙️ Filtros (solo a
ROLE_ADMIN), corrige etiquetas y categorías de las viejas ("Normal" → "Contado", "Registrar abono" →
"Abonar y liquidar" porque también son los botones de la card) y renumera el `orden` para que
Gestión de roles no parta ni repita grupos. **Correrla antes o junto con el deploy del front**: el
front ya pide esas acciones, y sin ellas el administrador deja de ver los bloques nuevos hasta que se
corra y vuelva a entrar. Apaga Safe Updates solo durante el script. Probada dos veces en MySQL 8 local
con `--safe-updates`, sobre el catálogo de acciones reproducido con las migraciones anteriores, y con
un rol extra que conserva sus casillas.
**Prod (2026-10-06): se corrió antes de que el front nuevo llegue a `main`.** No rompe nada: prod
sigue usando las mismas claves (`filtro-normal`, `abonar`, `cobrar`...), que no cambian; las 9
acciones nuevas quedan dadas de alta sin que el front de prod las use. Lo único que se nota es en
Gestión de roles: los textos ya describen el panel ⚙️ Filtros y el cobro desde la card, que en prod
todavía no existen ("Filtro: Contado" es el botón "🛒 Normal" de prod). Se empareja solo cuando suba
el front. **No hay que volver a correrla** cuando se promueva a `main`.

`migration_tema_jade.sql` deja el diseño **Jade** por default: respalda `tema_variable` en
`tema_variable_bkp_20261001` (solo la primera vez), da de alta 32 variables nuevas (letra, tamaños,
botones, dorado, cristal, sombras, `estilo`) y pone las 27 que ya existían en los valores de Jade.
**Sí cambia cómo se ve la app** (es el objetivo); con un front viejo cambia los colores pero no la
letra. Correrla junto con el deploy del front de la rama. Probada dos veces en MySQL 8 local con
`--safe-updates`; trae al final las consultas para volver al diseño de antes (probadas: dejan las
filas idénticas). Ver la skill `diseno-componentes`, sección 0.

`limpiar_datos_e2e_qa.sql` da de baja (nunca DELETE) los modelos y artículos que crean las pruebas
automáticas de `e2e/` en el front: código de barras exactamente `E2E` + 13 dígitos. Solo actúa en
`inventario_key_qa`. Probado en MySQL 8 local dos veces, con Safe Updates, y con señuelos
(`E2EABC`, `7501234E2E00000`) que no toca.

`migration_mensaje_directo_mid.sql` agranda `mid` y `respuesta_mid` de `mensaje_directo_social` a
`VARCHAR(512)`: los ids de mensaje de Instagram miden ~180 caracteres y el primer mensaje directo de
Instagram que llegó a QA no se pudo guardar (`Data too long for column 'mid'`).

`backfill_estado_pedido_tipo.sql` repara pedidos a crédito cuyo `estado_pedido` quedó desfasado del
`tipo_pedido` (bug corregido en `PedidoServiceImpl.cambiarTipoPedido`, 2026-09-29). Solo toca filas
donde ambas columnas son tipos de crédito (APARTADO/FIADO) y no coinciden; no toca pedidos pagados,
entregados ni cancelados, y es idempotente. **Ejecutada en `inventario_key_qa` el 2026-09-29 (encontró
1 fila y la corrigió, verificación final = 0 pendientes).** **Ejecutada en `inventario_key` (prod) el
2026-09-30: no encontró filas desfasadas (0 cambios, verificación = 0).**

`backfill_variantes_carga_rapida.sql` repara los artículos que la Carga rápida dejó vacíos antes
del hotfix del 2026-09-22 (ver CAMBIOS_FRONT.md). Copia del producto a la variante solo las columnas
que estén vacías — descripción, color, marca, contenido neto y categoría — así que no pisa nada que
se haya escrito a mano y correrla dos veces no hace daño. **No toca stock**, ni el del producto ni
el de la variante: el descuadre de inventario es otro problema y se decide producto por producto.
Correrla primero en `inventario_key_qa` (cubre dev y qa), validar con sus consultas de verificación,
y recién entonces en prod.

`migration_submenu_ayuda_contextual.sql` da de alta el permiso **Ayuda contextual**, el que
decide qué roles ven el icono "?" que explica cada pantalla del admin. Es idempotente (todos sus
INSERT llevan `NOT EXISTS`), así que volver a correrla no duplica nada.

**Confirmado el 2026-09-17:** se corrió en qa y en prod, y quedó sin efecto en ambas. Volver a correrla hoy tampoco cambia nada ni duplica: su `NOT EXISTS` sobre `ruta = 'ayuda-contextual'` ya encuentra la fila que insertó la versión `_fix`. Se deja anotada en vez de borrarla porque es el rastro de por qué el permiso no aparecía.

**⚠️ No surtió efecto — usar `migration_submenu_ayuda_contextual_fix.sql` en su lugar.** El
INSERT original colgaba de una fila ancla (`WHERE gr.ruta = 'gestion-menu/roles'`): como en esta
base no existe esa fila, el `INSERT ... SELECT` insertó **0 filas sin marcar error**, así que se
dio por corrida y el permiso nunca apareció en Gestión de roles. La versión `_fix` no depende de
ninguna fila ancla (inserta siempre una vez, y si no hay grupo "Sistema" la deja sin grupo) y
trae consultas de diagnóstico y de verificación comentadas al principio y al final.

**Lección para las próximas migraciones:** un `INSERT ... SELECT ... FROM tabla WHERE <ancla>`
falla en silencio si el ancla no existe. Cuando la fila a insertar sea obligatoria, usar
`FROM (SELECT 1) AS dummy` y dejar la condición solo en el `NOT EXISTS` de idempotencia, y
cerrar siempre con un `SELECT` de verificación que deba devolver al menos una fila.

Recordar el mapeo de bases: `dev` y `qa` apuntan ambas a `inventario_key_qa`, `main` a
`inventario_key`. Correrla en "qa" cubre dev y qa a la vez.

**Lección — tabla de una sola fila con id fijo (2026-09-30):** si una tabla guarda una sola fila
con `id` fijo (p. ej. `tiktok_token`, id=1) y su columna es `id INT PRIMARY KEY` sin AUTO_INCREMENT,
la entidad **no puede heredar `BaseId`**: su `@GeneratedValue(IDENTITY)` hace que Hibernate mande el
INSERT sin id y MySQL falla con "Field 'id' doesn't have a default value". La entidad lleva su propio
`@Id` asignado. En QA no se notó porque la fila ya existía; tronó en prod, la primera vez que hubo
que insertarla.

### Regla — ningún script SQL se entrega sin haberlo corrido

Antes de pasar cualquier `.sql` (migración, backfill o datos de prueba), leer
**`ESPECIFICACIONES_AMBIENTES.md`** (versión de MySQL, diferencias entre entidades y base real,
convenciones de datos) y seguir su checklist (sección 5): correrlo en una base desechable con el
esquema real, dos veces, y con consultas de verificación. Si falta un dato del ambiente, se le pide
al usuario con la consulta que trae ese documento; no se supone.

**Por qué:** el 2026-09-29 se entregó un script de 200 productos de prueba escrito de memoria:
usaba columnas que no existen (`producto.codigo`, `creacion`, `palabra_clave.palabra`…) y todos sus
INSERT fallaban. No dañó nada porque MySQL rechaza la sentencia completa, pero se corrió en la base
de QA confiando en que estaba revisado.

---

## Arquitectura — Hexagonal + Clean para todo lo nuevo (2026-09-18)

**Regla:** todo lo que arranque **de cero** (un dominio nuevo, un controller nuevo, un
modelo nuevo) se escribe con arquitectura hexagonal y clean architecture, en
`src/main/java/com/ventas/key/hexagonal/`.

**Lo viejo no se toca por tocar.** `mis/productos/{controller,service,entity,repository}`
se queda como está. Se migra una pieza **solo cuando haya que modificarla por otra razón**
— nunca un refactor masivo de golpe.

### Dónde está documentado
- `hexagonal/README.md` — la arquitectura, la regla de dependencia, el mapeo entre los
  conceptos de Hexagonal y los de Clean
- `hexagonal/_plantilla/` — el molde a copiar para cada dominio nuevo, con un README por
  carpeta que dice qué va, qué no va, y a qué corresponde en cada arquitectura

### Estructura: primero el dominio, después la capa
```
hexagonal/
├── _plantilla/          ← molde: cp -r _plantilla/ <dominio>/
├── imagen/
│   ├── dominio/ aplicacion/ infraestructura/
└── presentacion/
    ├── dominio/ aplicacion/ infraestructura/
```
Cada dominio queda autocontenido: si mañana se muda a otro micro, se mueve la carpeta
entera.

### La regla de dependencia
```
infraestructura ──▶ aplicacion ──▶ dominio        (nunca al revés)
```
`dominio/` no importa Spring, ni JPA, ni Jackson. Si un archivo de `dominio/` tiene un
`import org.springframework.*` o `jakarta.persistence.*`, está mal ubicado.

### Cómo leer las marcas en los README
Cada carpeta dice a qué corresponde en ambas arquitecturas:
```
[Hexagonal: Driven Port]   [Clean: Interface Adapter]
```
Sirve para no perderse: son dos vocabularios para casi lo mismo. Hexagonal aporta
*puerto/adaptador*; Clean aporta *capas y regla de dependencia*.

---

## Regla — un método, una responsabilidad

Un método que escribe en disco **escribe en disco**. No guarda en BD, no publica a Rabbit,
no invalida caché. El que orquesta es otro, y llama a los tres.

Lo mismo para los puertos: un puerto llamado "cliente disco" no puede tener la mitad de
sus métodos consultando la base de datos.

**Por qué existe esta regla — dos casos reales de este proyecto:**

1. `ProductosServiceImpl.mappImagenes()` escribía la imagen en disco **y** después otro
   método la subía al micro. Cada imagen quedaba guardada **dos veces**
   (ver `DUPLICADO_IMAGENES_AGREGAR_MODELO.md`, corregido 2026-09-18).
2. `ClienteDiscoPort` en `micro_imagenes` se llama "cliente disco" pero
   `resolverArchivo()`, `readAll()`, `verificarExistentes()` e `isHuerfana()` consultan la
   BD, y `eliminarRelacionesDuplicadasVariante()` es SQL puro que ni toca disco. Resultado:
   no se puede reusar la escritura en disco sin arrastrar la base detrás.

---

## Regla — quién es el comprador de un pedido: el nombre de la venta primero (2026-10-13)

El dueño lo pidió dos veces (2026-09-22 en Mis pedidos y 2026-10-13 en Entregas por zona): *"se tiene que
tomar primero el nombre que se puso en la venta, y si no hay, entonces el de quien hizo la venta"*.

La Venta directa sin registrar al cliente guarda dos cosas en el pedido: la **cuenta del administrador**
que atendió (`cliente_id`; el pedido necesita una) y el **nombre escrito** (`nombre_receptor`). La cuenta
del admin **nunca** es el comprador. El orden es siempre:

1. cliente sin registro (`cliente_sin_registro`) → 2. nombre escrito (`nombre_receptor`) → 3. cuenta (`cliente`).

En Java hay **una sola implementación**: `Utils/CompradorDelPedido` (`nombre`, `nombreDelTitular`,
`correo`, `telefono`). Cualquier pantalla, reporte, ticket o correo que necesite "el nombre del cliente de
un pedido" **la usa**; no se vuelve a escribir un `if (pedido.getCliente() != null)` a mano. En SQL el
equivalente es `COALESCE(csr.nombre_persona, NULLIF(TRIM(p.nombre_receptor), ''), c.nombre_persona)`. El
correo y el teléfono, en cambio, **no** caen a los de la cuenta cuando la venta trae un cliente sin registro
(el aviso o el comprobante le llegaría a quien atendió). Una búsqueda por nombre de cliente busca también en
`nombre_receptor`.

Al probar algo así, la prueba usa **los mismos datos que la pantalla**
(`EscenariosPruebaPort.ventaDirectaConNombreEscrito()`, R22 de `datosprueba`): con un cliente sin registro
el pedido no lleva la cuenta del admin y el fallo no se reproduce.

---

## Regla — SQL directo que cambia pedidos: avisar al caché de Mis pedidos (2026-10-14)

La lista de Mis pedidos (`GET /v1/pedidos/buscar`) se guarda en Redis con una **versión** que sube con
cada cambio (R18 de `hexagonal/busquedapedido/README.md`). Los cambios por JPA y las peticiones POST/PUT/
PATCH/DELETE que salen bien ya suben la versión solos. **Lo que Hibernate no ve es el SQL directo**
(`JdbcTemplate`, `NamedParameterJdbcTemplate`, y cualquier `@Modifying @Query` — JPQL o nativo: un
`UPDATE Cliente c SET …` masivo tampoco dispara el listener). El interceptor de peticiones lo cubre solo
cuando entra por una petición que no sea `/auth/`, `/chatbot/` ni de filtros; un job `@Scheduled`, un
listener de Rabbit o un webhook no lo cubre nadie.

**Regla:** todo SQL directo que cambie algo que se ve en la tarjeta de Mis pedidos o que usan sus filtros
(`pedidos`, `detalle_pedidos`, `abono_pedido`, `grupo_pedido`, `grupo_pedido_miembro`, nombre/correo/
teléfono de `clientes` y `clientes_sin_registro`, `lugares_entrega`, nombre de `producto`) llama
`VersionDeListasDePedidos.subirAlConfirmar("motivo")` justo después del `UPDATE`/`INSERT`/`DELETE`. Si no,
la pantalla puede enseñar el saldo o el estado viejo hasta 120 s. Ya lo hacen:
`PedidosParaEntregarJdbcAdapter` (Entregado), `ClienteServiceImpl.verificarCorreo` y
`UsuarioVerificacionService` (correo del cliente, que entran por `/auth/`). No hace falta en lo que no sale
en la tarjeta (el stock de `producto`, códigos de verificación, huérfanos de `clientes_sin_registro`).

El caché se apaga sin tocar código con `pedidos.lista.cache.habilitado=false` (variable de entorno
`PEDIDOS_LISTA_CACHE_HABILITADO=false` en el deployment). No limpiar "solo la de Ir pagando" ni ninguna
otra parte: la versión invalida todo junto a propósito (R18).

---

## Regla — antes de crear un dominio: primero las reglas, después el código

No se modela hasta tener las reglas del dominio escritas y acordadas.

El pedido nunca llega completo. Llega como *"quiero vender carros, que el producto sea un
carro y que corra"* — y faltan las reglas que nadie dijo pero el dominio necesita: ¿un
carro apagado puede correr?, ¿se puede encender uno ya encendido?, ¿se puede apagar en
movimiento?

**Parte del trabajo es proponer esas reglas que no se dijeron**, no solo implementar lo
literal. El checklist completo (identidad, estados y transiciones, invariantes,
validaciones, efectos de borde, permisos) está en `hexagonal/_plantilla/README.md`.

Orden de construcción, siempre de adentro hacia afuera:
```
modelo → excepciones → puerto salida → puerto entrada → servicio → adaptadores → controller → DTOs
```
Arrancar por el controller hace que el diseño gire alrededor del JSON en vez del negocio.

---

## Regla — toda tabla nueva se anota aquí

Cada vez que se cree una tabla, se agrega a la lista de abajo **en el mismo cambio** que
la crea. Sin eso, la única forma de saber qué tabla usa una entidad es abrir el `@Table`
de cada `@Entity` a mano.

**Anotar siempre:** nombre real de la tabla, para qué es, y **qué `@Entity` la mapea** —
porque varias no coinciden en el nombre (`Imagen` → `imagenes_copy`, no `imagenes`).

### ⚠️ Trampa: nombres que no coinciden con la entidad

| Entidad Java | Tabla real | Ojo con |
|---|---|---|
| `Imagen` | **`imagenes_copy`** | existe también `imagenes` — es la vieja, **no se usa** |
| `ProductoImagen` | **`producto_imagen_copy`** | existe también `producto_imagen` — vieja, **no se usa** |
| `GrupoPrecioCantidadEntidad` / `GrupoPrecioCantidadProductoEntidad` | `grupo_precio_cantidad` / `grupo_precio_cantidad_producto` | los nombres coinciden; el dominio vive en `hexagonal/preciocantidad` (las entidades JPA están en `mis/productos/entity` porque el escaneo de JPA solo cubre ese paquete). `producto_id` es único: un producto, un grupo |
| `CampanaEntidad` / `CampanaProductoEntidad` | `campana` / `campana_producto` | los nombres coinciden; el dominio vive en `hexagonal/campana` (entidades en `mis/productos/entity` por el escaneo de JPA). Una sola campaña encendida a la vez (lo cuida `CampanasJpaAdapter.activarSola`); `(campana_id, producto_id)` único |
| `CompraLoteEntidad` / `CompraLoteGastoEntidad` / `CompraLoteProductoEntidad` | `compra_lote` / `compra_lote_gasto` / `compra_lote_producto` | los nombres coinciden (y `venta_detalle_lote`, sin entidad: se lee y escribe con JDBC en `LigasDeVentaJdbcAdapter` para que un fallo no tire la venta); el dominio vive en `hexagonal/flete` (viajes de compra y su flete, solo ROLE_ADMIN). OJO: NO es `lotes_productos` (`LotesProductos`, precio + stock por producto, sin uso en la lógica de negocio) |
| `ReporteGeneradoEntidad` | `reporte_generado` | los nombres coinciden; el dominio vive en `hexagonal/reportecategoria` (reporte por categoría / productos elegidos, solo ROLE_ADMIN) |
| `CampanaPersonaEntidad` / `CampanaPersonaPedidoEntidad` | `campana_persona` / `campana_persona_pedido` | persona con código (uuid único, teléfono guardado con los últimos 10 dígitos, `cliente_id` / `cliente_sin_registro_id` del cliente de su primera compra) y la liga persona↔pedido↔campaña. La meta ya NO usa el monto de la liga: se calcula al vuelo con lo pagado (ventas de contado y abonos) entre las fechas de la campaña. Ids simples, FKs en la migración |
| `ProductoCalculoPrecioEntidad` | `producto_calculo_precio` | un cálculo de precio del producto (costos por pieza, comisión de tarjeta elegida, margen, precio calculado vs. cobrado). Las reglas (ganancia y margen real) viven en `hexagonal/calculoprecio/dominio`; el último registro del producto es el vigente. Id simple, FK en la migración |
| `DetallePedidoPrecioGrupo` | `detalle_pedido_precio_grupo` | el id de la fila es el de la línea (`detalle_pedidos.id`), no se genera. La entidad de la línea (`DetallePedido`) no cambia: lleva un campo `@Transient precioAntesDeGrupo` que solo viaja del cobro al guardado |
| `WhatsappClienteEntidad` / `WhatsappMensajeEntidad` | `whatsapp_cliente` / `whatsapp_mensaje` | los nombres coinciden; el dominio vive en `hexagonal/whatsapp` (entidades en `mis/productos/entity` por el escaneo de JPA). **Todas las fechas están en UTC.** `whatsapp_mensaje.wa_message_id` es único (no se procesa dos veces el mismo mensaje de Meta). Tablas `utf8mb4` por los emojis. Alta: `migration_whatsapp_cloud.sql` |
| _(sin entidad)_ `VentasEnCursoJdbcAdapter` | `whatsapp_venta_en_curso` | artículos confirmados por el cliente en su venta en curso del bot (R24): `cliente_id` → `whatsapp_cliente` (ON DELETE CASCADE), `variante_id` SIN llave foránea a propósito, único `(cliente_id, variante_id)`. No descuenta stock. Fechas UTC. Alta: `migration_whatsapp_venta_en_curso.sql` |
| _(sin entidad)_ `EstadoDeCompraJdbcAdapter` | `whatsapp_estado_compra` | estado de la compra del bot por conversación y clave (carrito mostrado, identidad, forma de pago, confirmaciones, borrador del resumen), valor JSON: `cliente_id` → `whatsapp_cliente` (ON DELETE CASCADE), único `(cliente_id, clave)`. Fechas UTC. Alta: `migration_whatsapp_estado_compra.sql` |
| `ImagenPresentacion` | `imagen_presentacion` | la columna se llama `url_imagen` pero el campo Java es `nombreArchivo` |
| `Usuario` | **`usuario_modificacion`** | existe también `usuarios` — una FK a un usuario va a `usuario_modificacion(id)` |

Además, en `imagenes_copy` la columna **`base_64` guarda el NOMBRE DEL ARCHIVO**, no
base64 — nombre heredado de cuando sí se guardaba el binario en la BD.

### Inventario (83 tablas, `inventario_key_qa` al 2026-10-21)

**Productos y catálogo**
`producto` · `variantes` · `codigo_barras` · `palabra_clave` · `lotes_productos` · `favorito` · `resena`

**Imágenes**
`imagenes_copy` (entidad `Imagen`) · `producto_imagen_copy` (entidad `ProductoImagen`) · `variante_imagen` · `imagen_presentacion` · `logo`
*Muertas:* `imagenes` · `producto_imagen`
*Backups:* `producto_imagen_copy_bkp_20260811` · `variante_imagen_bkp_20260811`

**Ventas y pedidos**
`ventas` · `detalle_venta` · `detalle_venta_variantes` (columna `tipo_precio`: a qué precio se vendió la línea) · `pedidos` · `detalle_pedidos` · `abono_pedido` · `grupo_pedido` (entidad `GrupoPedido`) · `grupo_pedido_miembro` (entidad `GrupoPedidoMiembro`) · `detalle_pagos` · `tipo_pago` · `pagos_y_meses` · `meses_intereses` · `iva_terminal` · `tarifa_terminal` · `mp_payment_intent`

**Clientes**
`clientes` · `clientes_sin_registro` · `direcciones` · `codigo_postal` (entidad `CodigoPostalGuardado`: códigos postales ya consultados al servicio externo, con municipio, estado y colonias en JSON; dominio `codigopostal`)

**Usuarios, roles y permisos**
`usuarios` · `usuarios_roles` · `roles` · `permisos` · `usuario_permiso` · `rol_permiso` · `menu` · `submenu` · `usuario_submenu` · `rol_submenu` · `rol_submenu_escritura` · `accion_submenu` · `rol_accion` · `historial_acceso` · `sesion_refresh` · `usuario_modificacion` (entidad `Usuario`) · `preferencia_filtro` (entidad `PreferenciaFiltro`: filtros guardados de cada persona del personal en tienda/buscar y productos/buscar, dominio `preferenciafiltro`)

**Flores eternas**
`ramo_armado` · `ramo_armado_accesorio` · `ramo_pedido_detalle` · `ramo_pedido_detalle_color` · `accesorio_ramo` · `tipo_flor` · `color_flor` · `cantidad_flor_valida` · `frase_liston_predefinida` · `lugares_entrega` · `lugar_entrega_anillo`

**Rifas**
`configurar_rifa` · `configurar_rifa_variante` · `boletos_rifa` · `boleto_rifa_url_compartido` · `concursantes` · `ganador_rifa` · `historial_rifa_variante`

**Chat**
`chat_sesion` · `chat_mensaje`

**Pago con tarjeta** (rama `feature/pago-tarjeta`)
`pago_tarjeta_intento` (entidad `PagoTarjetaIntento`) · `pago_tarjeta_devolucion` (entidad `PagoTarjetaDevolucion`)

**Marketing y redes**
`promociones` · `promocion_detalle` · `cinta_promocion` · `hashtags_default` · `publicacion_social` · `comentario_social` · `comentario_pausa` · `mensaje_directo_social` (entidad `MensajeDirectoSocial`) · `mensaje_directo_pausa` (entidad `MensajePausa`) · `tiktok_token` · `qr_destino`

**Configuración y negocio**
`configuracion_negocio` · `datos_legales_negocio` (sin entidad: `DatosLegalesJdbcAdapter`, una fila con id = 1, dominio `datoslegales`) · `tema_variable` · `tema_variable_bkp_20261001` (respaldo de `tema_variable` antes del diseño Jade, lo crea `migration_tema_jade.sql`; sin entidad) · `gastos_surtir` · `inversion`
