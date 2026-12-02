# Paso a producción — WhatsApp con la API de Meta (bot + pantalla)

Estado al 2026-11-27: todo vive en `dev` y `qa` (back y front) y en la rama `feature/whatsapp-cloud-api` de cada repo. **Nada está en `main`/`master`.**
Contexto y fases: `PLAN_WHATSAPP_BOT.md`. Reglas del módulo: `src/main/java/com/ventas/key/hexagonal/whatsapp/README.md` (R1–R22+).

> Regla de oro: **primero la migración, luego el back, luego el front** (CLAUDE.md, «llevar lo de QA a prod SIN borrar nada»). Jamás restaurar un dump en prod.

## 0. Antes de empezar (lo que tiene que estar listo)
- [ ] Probado en QA: webhook verificado, el bot contesta, pantalla Sistema → WhatsApp, horario con días, ubicación (solo dirección + login), pregunta desconocida → pasa con una persona. Casos en `TESTS_PENDIENTES.md`.
- [ ] Decisiones del dueño abiertas (ver §6) contestadas.
- [ ] Respaldo: `mysqldump -u root -p --single-transaction --routines --triggers inventario_key | gzip > ~/prod_antes_$(date +%Y%m%d_%H%M).sql.gz` y confirmar que pesa megas.

## 1. Migraciones SQL en `inventario_key` (prod), en este orden
El archivo `.sql` NO está en el VPS: llevarlo con `scp` desde la PC del dueño (o `cat > ... <<'EOF'`) y comprobar con `ls -l`. Comprobar la base: `SELECT DATABASE();` debe decir `inventario_key` (sin sufijo). Prompt `ubuntu@vps…$` para `mysql -u root -p inventario_key < archivo.sql`; el prompt `mysql>` solo para SQL.

| # | Script | Qué hace | Verificación |
|---|---|---|---|
| 1 | `migration_whatsapp_cloud.sql` | Tablas `whatsapp_cliente` y `whatsapp_mensaje` (utf8mb4) y la pantalla `admin/whatsapp` (Ver y Editar para ROLE_ADMIN). Corrida en QA con MySQL real (2026-11-27) | El `SELECT` del final del script |
| 2 | `migration_horario_fin_semana.sql` | Columnas `hora_apertura_fin_semana` y `hora_cierre_fin_semana` en `configuracion_negocio` (vacías = igual que entre semana). **Probada en MySQL en QA (2026-11-27): 2 filas** | 2 filas en `information_schema` |

| 3 | `migration_whatsapp_venta_en_curso.sql` | Tabla `whatsapp_venta_en_curso` (artículos que el cliente confirmó por WhatsApp antes de «es todo»; no descuenta stock). Requiere la #1. Probada dos veces en base desechable (H2 modo MySQL); **corrida en QA con MySQL real el 2026-11-28 (1 tabla, 6 columnas)** | El `SELECT` del final: 1 tabla y 6 columnas |

| 4 | `migration_campana_descripcion.sql` | Columna `campana.descripcion` (TEXT NULL): la descripción que el dueño escribe para la campaña y que el bot usa tal cual. **Obligatoria ANTES del back**: la entidad `CampanaEntidad` ya la mapea y sin ella falla cualquier consulta de campañas (Venta directa, Campañas, bot). Probada 2 veces en MariaDB desechable | 1 fila `descripcion / text` |

| 5 | `migration_whatsapp_estado_compra.sql` | Tabla `whatsapp_estado_compra` (estado de la compra del bot por cliente: carrito mostrado, datos, resumen pendiente; no guarda stock ni dinero). Requiere la #1. **Corrida en QA con MySQL real el 2026-12-02 (1 tabla, 5 columnas)**. Sin ella el bot no recuerda el estado entre mensajes | El `SELECT` del final: 1 tabla y 5 columnas |

| 6 | `migration_whatsapp_atencion_motivo.sql` | Columnas `whatsapp_cliente.atencion_motivo` (VARCHAR 40) y `atencion_desde` (DATETIME), NULL: por qué y desde cuándo una conversación necesita a una persona (la pantalla lo muestra). **Obligatoria ANTES del back**: la entidad ya mapea las columnas. Requiere la #1. **Corrida en QA con MySQL real el 2026-12-02 (2 filas)** | El `SELECT` del final: 2 filas |

- Son idempotentes y solo agregan. Si dice «ya existe», es normal.
- La #2 es obligatoria antes del back: la entidad ya mapea las columnas y sin ellas **fallan las consultas de Negocio** (login/estado del negocio).
- Después de la #1: **volver a entrar** (las pantallas viajan en el JWT) y comprobar que ROLE_ADMIN ve «WhatsApp».
- Anotarlas en la tabla «Migraciones ya corridas» de `CLAUDE.md` con fecha.

## 2. Variables de entorno del deployment de prod (`-n default`)
El deployment lee **cada variable por separado** (`secretKeyRef`): no basta con agregarla al Secret. Verificar midiendo caracteres, nunca `printenv | grep`:
`kubectl exec -n default deploy/proyecto-key-deployment -- sh -c 'echo ${#WHATSAPP_CLOUD_TOKEN}'`

| Variable | Qué es | Notas |
|---|---|---|
| `WHATSAPP_CLOUD_TOKEN` | Token **permanente** de un usuario del sistema de Meta | Un token temporal da error 190 en cada envío. Se carga con `read -rsp` en la terminal del VPS, nunca en el chat ni en el repo |
| `WHATSAPP_PHONE_NUMBER_ID` | Id del número en Meta | Del número real de producción |
| `WHATSAPP_VERIFY_TOKEN` | Texto aleatorio para verificar el webhook | Se pone igual en Meta. **No** usar uno adivinable |
| `WHATSAPP_APP_SECRET` | Secreto de la app de Meta (firma del webhook) | Sin él el webhook rechaza (403) |
| `WHATSAPP_API_VERSION` | Versión de Graph API | Default `v26.0` |
| `WHATSAPP_METODO_PAGO_ACTIVO` | `true` solo cuando Meta ya tiene método de pago | Sin él no se mandan plantillas |
| `WHATSAPP_BOT_PEDIDOS_HABILITADO` | Interruptor de que el bot genere Apartados | **Dejar `false`** al subir; encender solo cuando el dueño lo decida |
| `WHATSAPP_BOT_MAX_APARTADOS_ABIERTOS` | Tope de Apartados por número | **Default 3** (decisión del dueño); 0 = sin tope |
| `WHATSAPP_BOT_MAX_MENSAJES_POR_DIA` | Mensajes por número y por día (México, reinicia a las 00:00) antes de que el bot se detenga | Default 20. Con venta en curso el bot sigue; sin ella manda un aviso al cliente, correo al admin y marca la conversación |
| `WHATSAPP_BOT_CAMPANA_VENTANA_MINUTOS` | Cuánto dura «ya se le mencionó la campaña al cliente»; solo vuelve a anunciarla si saluda pasado ese tiempo | **360 (6 h) en producción** (default de `application-docker.yml`); en QA es 2 min para probar. No definirla en prod |
| `WHATSAPP_AVISO_EMAIL` | Destino de los correos de WhatsApp («necesita una persona», tope diario) | Opcional; si no existe usa `CHAT_ADMIN_EMAIL`. Medir con `echo ${#WHATSAPP_AVISO_EMAIL}` |
| `WHATSAPP_BOT_USUARIO_ID` | Usuario con el que el bot registra las ventas | Definir cuál (ver §6) |
| `WHATSAPP_BOT_PAUSA_MINUTOS` | Ventana en que el bot se aparta cuando una persona contesta o él escala; vencida, el bot retoma y contesta lo pendiente (R10/R23) | **Default 5** (antes 30, 2026-11-28). Si el deployment la tiene fijada en 30, quitarla o ponerla en 5. Opcionales: `WHATSAPP_BOT_RETOMAR_HABILITADO`/`whatsapp.bot.retomar-habilitado` (default true) y `whatsapp.bot.retomar-cada-ms` (60000) |
| `APP_TIENDA_BASE_URL` | Base de la tienda (`https://shop.novedades-jade.com.mx`) | Sin ella el bot no sabe a dónde mandar al login/privacidad |
| `WHATSAPP_AVISO_EMAIL` | A dónde llegan los avisos de WhatsApp («necesita una persona», límite diario). Si no se define, usa `CHAT_ADMIN_EMAIL` | Poner el correo que se revise seguido (p. ej. contacto@…). Medir con `echo ${#WHATSAPP_AVISO_EMAIL}` |
| `CHAT_ADMIN_EMAIL` | Respaldo del anterior y destino de otros avisos (chat en vivo, pedidos del bot) | Confirmar que la lee alguien |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | Cuenta SMTP | Necesarias para los avisos por correo |

Después de cambiar variables: `kubectl rollout restart deployment proyecto-key-deployment -n default`.

## 3. Meta (lo hace el dueño en developers.facebook.com / Business Manager)
- [ ] Webhook de prod: URL `https://<backend prod>/mis-productos/v1/whatsapp/webhook` (misma que se usó en QA, cambiando el host) + el `WHATSAPP_VERIFY_TOKEN` de prod; suscribir `messages`.
- [ ] App en modo **Publicada**; token permanente del usuario del sistema con permisos de WhatsApp.
- [ ] **Método de pago** en la cuenta de WhatsApp Business (para plantillas) y luego `WHATSAPP_METODO_PAGO_ACTIVO=true`.
- [ ] Plantillas enviadas a aprobación (promo solo con **BAJA** disponible antes — Fase 5).
- [ ] **Nunca borrar ni desvincular el número** de WhatsApp.
- [ ] Datos del negocio capturados en Sistema → Negocio y contactos: dirección, horario lunes–viernes **y sábado/domingo**, redes.

## 4. Git: cómo subir SIN arrastrar otras cosas
`dev`/`qa` llevan por delante trabajo de otros (renombrados, redes sociales, etc.) que `main` no tiene. Por eso **no** es un `git merge qa` normal:
1. Revisar qué commits de WhatsApp hay: back `git log origin/qa --oneline --grep=WhatsApp` y la rama `feature/whatsapp-cloud-api` de cada repo.
2. Back: `git checkout main && git pull`, `git checkout -b promo/whatsapp`, `git cherry-pick` de los commits de la rama `feature/whatsapp-cloud-api` (en orden), `mvn -q compile`, merge `--no-ff` a `main`, push. Dispara `producto-actions.yml` (deploy en ~1–2 min).
3. Front: lo mismo hacia `master` (`ng build --configuration=production`), dispara `proyecto-front-actions.yml`.
4. Bajar lo que cambió en `main` a `qa` y `dev` si hubo hotfix en medio.
5. Orden de despliegue: migraciones → variables → back → front. Si el back sube sin variables, WhatsApp falla pero **el resto del sistema sigue** (se vio en QA: sin token solo falla WhatsApp).

## 5. Después de desplegar — verificación en prod
1. Entrar con ROLE_ADMIN (volver a iniciar sesión) → Sistema → WhatsApp carga sin error.
2. Sistema → Negocio y contactos carga (si no, falta la migración #2).
3. Mandar un WhatsApp al número de prod: llega al panel, el bot contesta con la presentación «Jade, la asistente virtual de Novedades Jade».
4. «¿Dónde se ubican?» → solo la dirección, sin mapa; «mándame la ubicación» → login de la tienda.
5. «¿Qué horario tienen?» → lunes a viernes y sábado/domingo como están capturados.
6. Algo que no sabe → **no inventa**, pasa con una persona (dentro de horario: correo al admin; fuera: texto del horario).
7. Revisar el log del pod: sin errores de firma, 190 o 131047.

## 6. Decisiones del dueño que siguen abiertas
- [x] ¿El bot respeta el botón Abrir/Cerrar negocio? **No: manda el horario configurado** (2026-11-29).
- [x] Tope de Apartados por número: **3** (por defecto en código). Falta decidir **cuándo** encender `WHATSAPP_BOT_PEDIDOS_HABILITADO` en prod (solo después de probarlo en QA).
- [ ] Horario de **sábado y domingo** (o si cierran).
- [ ] 6 dudas del agente de desarrollo (precio de catálogo vs campaña, «quién recibe» al recoger, verificación de correo con código, duración del resumen 30 min, usuario «vendedor» del bot, correo solo a `CHAT_ADMIN_EMAIL`).
- [ ] Fases 3 (campañas/cancelación), 4 (fotos) y 5 (BAJA/plantillas/pago): no están construidas; no bloquean subir Fases 0–2.

## 7. Si algo sale mal (marcha atrás)
- El bot hace daño o contesta mal: poner `WHATSAPP_BOT_PEDIDOS_HABILITADO=false` y reiniciar; o quitar el webhook en Meta (no se toca el número).
- Las migraciones solo agregan: no hace falta revertirlas; el back viejo las ignora.
- Revertir el deploy: `kubectl rollout undo deployment proyecto-key-deployment -n default`.

## 8. Limitaciones conocidas (por si preguntan)
No probado con IA real, correo real ni Meta real de punta a punta en prod; el catálogo se corta a 1000 artículos antes del filtro de imagen; `HorarioDeAtencionNegocioAdapter` lee con `obtenerConfig()` (puede escribir al leer); riesgo de privacidad N3 por número reasignado (documentado en el README).


## 9. Anotado durante QA para cuando terminemos (actualizado 2026-11-29)

**Migraciones en `inventario_key` (orden):** 1) `migration_whatsapp_cloud.sql` · 2) `migration_horario_fin_semana.sql` · 3) `migration_whatsapp_venta_en_curso.sql` (tabla `whatsapp_venta_en_curso`; QA ✅ MySQL real 2026-11-28) · 5) `migration_whatsapp_estado_compra.sql` (tabla `whatsapp_estado_compra`; QA ✅ MySQL real 2026-12-02; va después de la #3). 6) `migration_whatsapp_atencion_motivo.sql` (QA ✅ MySQL real 2026-12-02; antes del back). Todas solo agregan. Respaldo antes y comprobar `SELECT DATABASE()` = `inventario_key`. Volver a entrar después de la #1.

**Variables nuevas desde la última versión de este documento:** `WHATSAPP_BOT_MAX_MENSAJES_POR_DIA`, `WHATSAPP_AVISO_EMAIL`, `WHATSAPP_BOT_MAX_APARTADOS_ABIERTOS` (ahora default 3), `WHATSAPP_BOT_PAUSA_MINUTOS` (default 5; quitar el 30 si el deployment lo fija). **Nunca encender `WHATSAPP_BOT_PEDIDOS_HABILITADO=true` en prod hasta cerrar las pruebas de QA.**

**Dependencias a comprobar en `main` ANTES del cherry-pick** (el bot usa código de otros dominios; `feature/whatsapp-cloud-api` lleva 50 commits propios y `main` está ~1700 detrás):
- Dominio de **campañas** (`hexagonal/campana`: `ConsultarCampanaActivaCasoUso`, `ParticiparEnCampanaCasoUso`) y `VentaDirectaRequest.campana` / `CampanaVentaRequest` (el bot manda `aceptaPrivacidad`).
- `NegocioService`/`ConfiguracionNegocio` con las columnas de horario de fin de semana (migración #2) y el horario que lee `HorarioDeAtencionNegocioAdapter`.
- `EmailService.enviarTicket`, `VentaServiceImpl.saveVentaDetalle` (renglones reales), `ChatbotBlockService`, `ChatbotBase` y las reglas del prompt (`REGLAS_DE_RESPETO`).
- `SecurityConfig`: `/v1/whatsapp/webhook` público con firma; `/v1/whatsapp/**` por pantalla `admin/whatsapp`.
- Si falta algo de esto en `main`, se sube primero (como cambio propio), no dentro del cherry-pick de WhatsApp.

**Front (producto_venta_online) que todavía NO existe y hay que hacer antes o junto a prod:** icono de **sobre ✉️** parpadeante en todas las páginas (solo dentro del horario, sonido configurable, solo ROLE_ADMIN como permiso configurable) con su endpoint de conteo en el back · etiqueta «WhatsApp» en los pedidos y botón «Ver conversación» · pantalla «Ventas en curso del bot». La pantalla Sistema → WhatsApp ya está en la rama del front (`feature/whatsapp-cloud-api`, también en `dev`/`qa`).

**Pendiente de construir en el back:** correo urgente de cancelación (asunto URGENTE) · fotos (enviar la imagen con código, nombre y precio; guardar las que manda el cliente y darlas de alta en `ReconciliacionImagenService.limpiarDiscoDia`, que borra a las 4 AM todo lo no registrado) · caducidad de ventas en curso abandonadas · Fase 5 (BAJA, plantillas a aprobación, método de pago).

**Límites conocidos (decidir si se aceptan en prod):** catálogo del bot recortado a 1000 artículos antes de filtrar por imagen · número reasignado (N3) · contadores del tope diario y borrador del resumen viven en memoria (un reinicio los reinicia) · el correo del cliente no se verifica con código · el bot no cancela (solo avisa).

**Pruebas que deben quedar hechas en QA antes de prod:** venta en curso (stock no baja al guardar, baja al crear el Apartado), retomar otro día, campaña (explicación una vez, QR por correo, precio tachado solo a quien cumplió la meta), correo fuera de horario (uno solo), tope de 20 mensajes con y sin venta, tope de 3 Apartados, reinicio del pod a media venta, y el catálogo `PRUEBAS_BOT_WHATSAPP.md` (237 casos, hoy solo una lista).

**Meta (lo hace el dueño):** webhook de prod + `WHATSAPP_VERIFY_TOKEN`, token permanente, app Publicada, método de pago, plantillas a aprobación, número de producción sin desvincular.


## Variables nuevas del bot (2026-12-01)
- `WHATSAPP_BOT_NUMEROS_DE_PRUEBA` — números (10 dígitos, coma) que el bot atiende; **vacía en producción** = todos.
- `WHATSAPP_BOT_TRANSFERENCIA_BANCO`, `_TITULAR`, `_CLABE`, `_CUENTA` — datos para pagar por transferencia. Van en un Secret de Kubernetes (nunca en el repositorio, que es público) y, como el deployment lee cada llave por separado, cada una se da de alta con `kubectl set env ... --from=secret/... --keys=...` y se reinicia el pod. Verificar midiendo caracteres, no con `printenv | grep -c`.

## Variable nueva (2026-12-02): `WHATSAPP_BOT_IMAGENES_BASE_URL`
Base de las ligas de las fotos que el bot manda por WhatsApp (`<base>/v1/imagenes/file/<id>`). Meta exige que la liga declare `image/jpeg` o `image/png`. En QA/dev apunta por defecto al micro de imágenes (`https://qa.backend-imagenes.novedades-jade.com.mx/mis-productos`, verificado con curl: 200 e `image/jpeg`). En prod queda VACÍA (usa `app.public-base-url`, el back, que desde esta fecha también declara el tipo real); para usar el micro de prod: `kubectl set env deployment/proyecto-key-deployment -n default WHATSAPP_BOT_IMAGENES_BASE_URL="https://<host del micro de prod>/mis-productos"` (probar antes con `curl -s -D - -o /dev/null <base>/v1/imagenes/file/<id>`).
