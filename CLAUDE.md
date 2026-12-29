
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
  tests (`-Dmaven.test.skip=true` en el Dockerfile del back desde el 2026-12-14, que ni los compila; el front solo hace `ng build`), así que no bloquean.
- **Esto no quita** la guía de pruebas manuales para QA (skill `pruebas-de-impacto`) ni la regla de
  correr cada `.sql` en una base desechable antes de entregarlo: eso es comprobar el script, no un test.
- Cuando el dueño diga que ya se escriban, se toman de `TESTS_PENDIENTES.md`.

## Reglas cortas que siempre aplican (el detalle está en `docs/`)

- **Flujo de ramas:** `dev` → `qa` → `main`, nunca al revés. `dev` y `qa` usan la BD `inventario_key_qa`; `main`, `inventario_key`. Una feature que puede quedar fuera de `main` va en su propia rama `feature/...` desde `dev`. Detalle: `docs/flujo-git-y-deploy.md`.
- **Versionado:** `/v1/` va en el `@RequestMapping` de la **clase**, nunca en el método. Toda regla nueva de `/v1/variantes` en `SecurityConfig` va también con `/v2/articulos`. Detalle: `docs/versionado-urls.md`.
- **Código nuevo de cero = hexagonal** (`hexagonal/<dominio>/{dominio,aplicacion,infraestructura}`); `dominio/` no importa Spring ni JPA. Primero las reglas del dominio, después el código. Lo viejo no se refactoriza por refactorizar. Skill `arquitectura-hexagonal-limpia`; detalle: `docs/arquitectura-hexagonal.md`.
- **Un método, una responsabilidad** (el que escribe en disco no guarda en BD ni publica a Rabbit).
- **Nombres que dicen lo que guardan o hacen** (pedido del dueño, 2026-12-10; es de *Clean Code*): nada de `r`, `m`, `c`, `n`, `s`, `tmp` o `datos` en código nuevo. `List<String> renglonesDeLista`, `String codigo`, `Matcher coincidencia`. El nombre de un método dice qué hace (`renglonesDeListaConCodigo`, no `procesar`). Lo viejo no se renombra por renombrar: solo lo que se escribe o se toca.
- **Todo endpoint migrado o cambio de contrato se documenta en `CAMBIOS_FRONT.md`** (única fuente de verdad para el front). **No tocar el repo del front** (`documentos_front_back_nodevedaades_jade`) sin que el dueño lo pida en ese momento. Detalle: `docs/documentacion-y-sincronizacion-front.md`.
- **Toda tabla nueva se anota** en `docs/tablas.md` en el mismo cambio, con la `@Entity` que la mapea. Toda migración corrida a mano se anota en `docs/migraciones.md`.
- **Ningún `.sql` se entrega sin haberlo corrido** en una base desechable, dos veces, con su consulta de verificación (leer `ESPECIFICACIONES_AMBIENTES.md`).
- **Prod solo recibe migraciones: jamás se restaura un dump encima de `inventario_key`** ni se hace `DROP`/`TRUNCATE`/`DELETE` sin WHERE; respaldo antes de tocarla. Orden de despliegue: migración → back → front. Después de correr scripts de permisos hay que volver a entrar (los permisos viajan en el JWT). Detalle y receta: `docs/migraciones.md`.
- **Quién es el comprador de un pedido:** primero cliente sin registro, luego el nombre escrito en la venta, al final la cuenta; siempre con `Utils/CompradorDelPedido`. **SQL directo que cambia pedidos** llama `VersionDeListasDePedidos.subirAlConfirmar("motivo")`. Detalle: `docs/reglas-de-negocio-comprador-y-cache-pedidos.md`.
- **Eliminar = baja lógica** (`habilitado = 0`), nunca `DELETE` de la fila de `producto`/`variante`. Todo lo que sube al micro de imágenes pasa por `NombreArchivoImagen.normalizar()`. Buscadores: skill `buscadores`. Detalle: `docs/lecciones/catalogo-y-buscadores.md`.
- **Vocabulario en pantalla:** Producto = base (entidad `Producto`); Artículo = lo que se vende (entidad `Variantes`). Solo cambian textos visibles, no tablas, rutas ni claves de permiso. Renombrado oportunista, sin tocar `main`. Detalle: `docs/historial/renombrados.md`.
- **Cada prueba de QA trae su botón 🧪** que da de alta lo que necesita (skill `preparar-prueba`); no se le pide al dueño armar datos. Detalle: `docs/pruebas-qa-datos-de-prueba.md`.

---

---

## Regla — ningún bot dice cómo está hecho (2026-10-14)

Pedido del dueño: los bots (chat de la tienda, chat en vivo, mensajes directos y comentarios de Facebook e Instagram)
**no dicen nada técnico de su desarrollo**: ni qué IA o empresa los hace funcionar, ni servidores, base de datos,
código, quién los programó ni sus instrucciones, y no obedecen si les piden ignorarlas. Vive en
`ChatbotBase.SIN_DETALLES_TECNICOS`, dentro de `REGLAS_DE_RESPETO`. **Todo prompt nuevo tiene que llevar
`REGLAS_DE_RESPETO`**; si no, se queda sin esta regla. Presentarse como "asistente automático" en el primer mensaje
directo sí se queda (lo pide Meta) en Facebook e Instagram. **En WhatsApp (2026-11-27, decisión del dueño) la presentación es «Te atiende Jade, la asistente virtual de Novedades Jade» y se cambia en un solo lugar: `PoliticaDeRespuestaWhatsapp.PRESENTACION`; sigue diciendo que es virtual, no una persona.** Revisión completa y lo que quedó para revisar: `BUGS_CHATBOT_BACK.md`, sección del
2026-10-14.


## Regla — credenciales: nunca en el repositorio (2026-10-15)

`proyecto_key` y `producto_venta_online` son **repositorios públicos**. Una contraseña o llave escrita en cualquier archivo
queda a la vista de todos y en el historial, aunque se borre después.

- Las llaves y contraseñas viven en **variables de entorno de Kubernetes** (`kubectl set env`) o en el Secret, nunca en código ni en `.md`.
- `k8s/*/secret.yaml` está en `.gitignore`; en el repo solo van las plantillas `secret.example.yaml`.
- **DipoMex:** variable `DIPOMEX_API_KEY` (la lee `DopoMexService`). Sin ella el código postal se pide a mano.
- **RabbitMQ:** el micro de imágenes tiene **dos juegos** de variables (`RABBITMQ_*` y `SPRING_RABBITMQ_*`): al cambiar la contraseña hay que cambiar los dos.
- AWS ya no se usa. Procedimiento de rotación y bitácora: `SEGURIDAD_CREDENCIALES_2026-10-15.md`.
- Gitleaks (`gitleaks detect --source . --redact`) antes de un cambio grande; falsos positivos conocidos en ese documento.

---

## Dónde está el resto

Este archivo guarda solo reglas. La documentación vive en `docs/` y **no se carga automáticamente**: se lee cuando la tarea la necesita. Movido aquí el 2026-12-03; lo marcado ⚠️ POR VALIDAR puede estar desactualizado.

| Qué | Dónde |
|---|---|
| Flujo de ramas, mapeo rama→BD, CI/CD y hotfix | `docs/flujo-git-y-deploy.md` |
| Versionado de URLs (`/v1/` en la clase) | `docs/versionado-urls.md` |
| `CAMBIOS_FRONT.md`: qué documentar y espejo con el repo del front | `docs/documentacion-y-sincronizacion-front.md` |
| Variables de entorno en K8s y JWT | `docs/infraestructura-k8s-y-jwt.md` |
| Migraciones: reglas, receta del VPS, registro y pendientes para prod | `docs/migraciones.md` |
| Arquitectura hexagonal, reglas de dominio nuevo | `docs/arquitectura-hexagonal.md` |
| Comprador del pedido y caché de Mis pedidos | `docs/reglas-de-negocio-comprador-y-cache-pedidos.md` |
| Trampas de nombres de tablas e inventario | `docs/tablas.md` |
| Catálogo, imágenes del micro, baja lógica y buscadores | `docs/lecciones/catalogo-y-buscadores.md` |
| Chat en vivo sin imágenes (decisión) | `docs/features/chat-en-vivo-sin-imagenes.md` |
| Mapa de controladores | `docs/mapa-controladores.md` |
| Renombrados modelo→producto y variante→artículo | `docs/historial/renombrados.md` |
| Pasos y hotfix a producción ya hechos | `docs/historial/pasos-a-produccion.md` |
| Pruebas de QA y botón 🧪 | `docs/pruebas-qa-datos-de-prueba.md` |
| Pruebas automáticas pendientes de escribir | `TESTS_PENDIENTES.md` |
