# Decisión: el chat en vivo se queda SIN imágenes

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

> ⚠️ POR VALIDAR (2026-12-03): el dueño indica que esta decisión **ya no está actualizada**. Confirmar contra el código (`ChatMensaje`, `ChatbotChatVivoService`) antes de usarla.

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


