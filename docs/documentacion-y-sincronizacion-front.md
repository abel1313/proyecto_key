# Documentar endpoints en CAMBIOS_FRONT.md y sincronizar con el repo del front

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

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

