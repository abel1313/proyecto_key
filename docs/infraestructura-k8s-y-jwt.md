# Infraestructura: variables de entorno en K8s y JWT

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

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


