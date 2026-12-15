
---

## ✅ BACK — respuesta consolidada: bug de `/config` confirmado, campos de mapa implementados, y las 2 preguntas pendientes (2026-08-22)

> Continuación de `CAMBIOS_FRONT.md`, que llegó a un tamaño donde ya no puede actualizarse en un
> solo commit sin credenciales de git normales. Revisar ambos archivos para el historial completo.

Responde en un solo lugar a todo lo que quedó pendiente en las 2 entradas de arriba (en `CAMBIOS_FRONT.md`: "FRONT — 2026-08-21 · Ojo: `/v1/negocio/config` NO responde plano" y "FRONT — 2026-08-22 · Petición de mapas").

### 1. Bug de `ResponseGeneric` — confirmado, y una alerta real sobre datos ya guardados

Confirmado: `GET /v1/negocio/config`, `/estado` y `/contactos` **siempre han ido envueltos** en
`ResponseGeneric` (`{ "data": {...} }`), nunca planos. El documento aparte
`NEGOCIO_INSTAGRAM_TIKTOK_HORARIO.md` traía el ejemplo mal (sin el envoltorio) — quedó corregido
aquí, que es la fuente de verdad. El ejemplo correcto:

```json
{
  "mensaje": "La peticion fue exitosa",
  "code": 200,
  "data": {
    "abierto": true,
    "whatsappUrl": "https://wa.me/5215512345678?text=Hola!",
    "facebookUrl": "https://facebook.com/NovedadesJade",
    "instagramUrl": "https://instagram.com/novedades_bolsas_jade",
    "tiktokUrl": "https://tiktok.com/@novedadesjade8",
    "horaApertura": "09:00",
    "horaCierre": "21:00"
  },
  "lista": null
}
```

**⚠️ Acción real pendiente — no de código, de datos:** ustedes señalaron que el bug (leer el nivel
equivocado, guardar con el form vacío, `PUT` con `""` borrando lo ya guardado) puede haber dejado
`whatsappUrl: ""` en QA. **No pudimos verificar esto desde la sesión de trabajo** — se necesita
correr manualmente contra la base de datos real:
```sql
SELECT whatsapp_url, facebook_url, instagram_url, tiktok_url FROM configuracion_negocio;
```
en `inventario_key_qa` (QA) y en `inventario_key` (prod), **antes de que alguien vuelva a guardar
el formulario y lo pise**. Si algún campo aparece vacío sin que el dueño lo haya vaciado a
propósito, hay que restaurarlo a mano con el valor real (ustedes ya bloquearon el guardado hasta
que el form sepa qué hay cargado, así que no debería volver a pasar).

### 2. `ColorFlor`/`AccesorioRamo`/`FraseListonPredefinida` — confirmado, coincide con lo que ya construyeron

Preguntaron si lo que están armando en su rama (fotos guardadas en el producto interno de cada
color/accesorio/frase, con los endpoints normales de producto) coincide con lo nuestro. **Sí,
coincide exactamente** — es el mismo mecanismo (`variante.id` + `POST /tienda/v1/guardarConImagenes`
+ `GET /tienda/v1/imagenes/{varianteId}`), documentado desde el 2026-08-16 en `CAMBIOS_FRONT.md`.
**No hay que rehacer nada.** Sobre `RamoArmado` (el ramo ya armado completo): ver la sección
"🌹 Nuevo — fotos reales del ramo ya armado" en `CAMBIOS_FRONT.md` — mismo mecanismo, ya con su
detalle de request/response.

### 3. Bot de comentarios — ¿necesita el `varianteId` guardado, o le basta el código de barras del texto?

Verificado en el código (`FacebookCommentBotService.procesarComentario` /
`InstagramCommentBotService`), no supuesto:

```java
Variantes variante = publicacionSocialRepository.findByPostIdFacebook(postId)
        .map(PublicacionSocial::getVariante)
        .orElse(null);
respuesta = chatbotService.responderComentarioRedSocial(comentarioTexto, variante, esPrimeraVez)...
```

**Respuesta con matices — no es todo o nada:**

- **Sí usa el `varianteId` guardado en la publicación** (vía `PublicacionSocial`, buscado por
  `postId`) para saber de qué producto es *ese post específico* — con eso el modelo prioriza ese
  producto en preguntas implícitas como "¿cuánto cuesta?" sin que el cliente tenga que repetir el
  código de barras.
- **Pero además, siempre** (con o sin ese link) el bot recibe como contexto un listado general del
  catálogo con hasta **100 variantes con stock**, cada una con su código de barras si lo tiene
  (`ChatbotService.obtenerContextoVariantes()`). Por eso, si el cliente **sí escribe el código de
  barras exacto** en el comentario, el bot puede encontrarlo igual aunque el post no tenga
  `PublicacionSocial` — siempre que ese producto esté entre los primeros 100 con stock.
- **Conclusión práctica:** publicaciones viejas (sin `PublicacionSocial`) **quedan parcialmente
  cubiertas** — funcionan si el cliente escribe el código de barras exacto, pero no para preguntas
  implícitas tipo "¿cuánto cuesta esto?" bajo ese post en particular, y tampoco si el catálogo ya
  pasa de 100 variantes con stock y el producto no cae en ese primer bloque.

### 4. ¿A qué correo llega el aviso cuando el bot no sabe contestar?

Es un valor de configuración del servidor (`chat.admin-email`, variable de entorno
`CHAT_ADMIN_EMAIL`), **no** es el mismo mecanismo que `/admin/negocio` (que no tiene ningún campo
de correo, solo links de WhatsApp/Facebook/Instagram/TikTok) — son dos cosas separadas.

| Ambiente | Correo configurado (default si no se sobreescribe la variable) |
|---|---|
| QA | `admin@novedades-jade.com.mx` |
| Prod (docker) | `admin@novedades-jade.com.mx` |
| Dev local | `qa.boutique.bolsas@novedades-jade.com.mx` |

Mismo correo para Facebook e Instagram (ambos bots leen la misma variable). Si quieren que sea otro
correo, o que sea configurable desde el panel de admin en vez de una variable de entorno del
servidor, avisen y lo cambiamos — hoy es fijo por ambiente.

### 5. 🆕 Implementado — 3 campos de ubicación exacta en el pedido (`latitud`, `longitud`, `referencias`)

Tal como lo pidieron: en el **pedido**, no en `LugarEntrega`. Los 3 son opcionales/nullable.

**`PUT /v1/pedidos/{id}/entrega`** — acepta los 3 campos nuevos junto con los que ya recibía:
```json
{
  "nombreReceptor": "Juan Pérez",
  "direccionEntrega": "Calle Reforma 123",
  "latitud": 18.916234,
  "longitud": -100.143567,
  "referencias": "Portón verde, junto a la tienda",
  "lugarEntregaId": 3,
  "fechaEntrega": "2026-08-25"
}
```
Mismo comportamiento que el resto de los campos de este endpoint: si un campo viene `null`, no se
toca el valor ya guardado (no hay forma de "limpiar" `latitud`/`longitud` mandando `null` — si
necesitan poder borrarlos, avisen y agregamos ese caso).

**`GET /v1/pedidos/{id}/detalle`** — los devuelve junto con `direccionEntrega` (agregados justo
después, el resto de la respuesta no cambia):
```json
{
  "data": {
    "pedidoId": 55,
    "nombreReceptor": "Juan Pérez",
    "direccionEntrega": "Calle Reforma 123",
    "latitud": 18.916234,
    "longitud": -100.143567,
    "referencias": "Portón verde, junto a la tienda",
    "lugarEntregaId": 3,
    "lugarEntregaNombre": "Tejupilco",
    "...": "resto de la respuesta sin cambios"
  }
}
```
Como el DTO usa `@JsonInclude(NON_NULL)`, si nunca se capturó ubicación, los 3 campos simplemente
**no aparecen** en el JSON (en vez de venir `null` explícito) — cubran ese caso igual que ya cubren
`motivoCancelacion`/`fechaCancelacion` ausentes.

**`POST /v1/ventas/save` y `POST /v1/pedidos/savePedido`** — también aceptan los 3 campos opcionales
desde la creación, mismo nombre y tipo que arriba, junto a `direccionEntrega`/`nombreReceptor` que
ya recibían.

**⚠️ Requiere migración de base de datos antes de desplegar** — la tabla `pedidos` no tiene las
columnas `latitud`/`longitud`/`referencias` todavía en ningún ambiente (`ddl-auto: none`). Correr
`src/main/resources/static/migration_pedido_ubicacion_entrega.sql` en QA/prod antes del deploy.

**Confirmado sin costo de servicio externo** — no hicimos nada del lado del back más que las 3
columnas; el link de navegación (`google.com/maps/dir/?api=1&destination=...`) y el picker
(Leaflet+OpenStreetMap) los arma el front como ya tenían planeado.

---

## 🆕 Filtro por fecha de creación — productos y variantes (2026-08-22)

### Por qué existe

La carga rápida de imágenes (ver arriba) crea cada producto borrador con un **código de barras
al azar** (`BRD-XXXXXXXXXXXX`) hasta que se completa a mano. Con un catálogo grande, buscar "el
que acabo de subir" por nombre o código no sirve — no tiene nombre real todavía y el código es
ilegible. La solución: poder filtrar "los que se crearon hoy" (o en un rango de días).

### Qué cambia

Se agregan 2 parámetros opcionales — `fechaDesde` y `fechaHasta` (día calendario,
formato `yyyy-MM-dd`) — a los 2 endpoints de filtro admin que ya existían. Se combinan con los
filtros que ya había (`nombreOCodigo`, `conStock`, `conImagenes`, `habilitado`, `codigoGenerado`)
con AND. Para "solo hoy", mandar el mismo valor en ambos.

**`GET /v1/productos/admin/filtrar`**
```
GET /mis-productos/v1/productos/admin/filtrar?fechaDesde=2026-08-22&fechaHasta=2026-08-22&page=1&size=10
```

**`GET /variantes/v1/admin/filtrar`**
```
GET /mis-productos/variantes/v1/admin/filtrar?fechaDesde=2026-08-22&fechaHasta=2026-08-22&pagina=1&size=10
```

Ambos parámetros son opcionales e independientes entre sí — se puede mandar solo `fechaDesde`
(todo desde esa fecha en adelante), solo `fechaHasta` (todo hasta esa fecha), o ninguno (sin
filtro de fecha, comportamiento igual al de antes).

### Response — campo nuevo `fechaCreacion`

Ambos endpoints ahora devuelven `fechaCreacion` (formato ISO `yyyy-MM-ddTHH:mm:ss`) en cada
elemento, para que se vea junto al resultado sin tener que abrir el detalle:

```json
{
  "data": {
    "t": [
      {
        "idProducto": 512,
        "nombre": "",
        "codigoBarras": "BRD-A1B2C3D4E5F6",
        "fechaCreacion": "2026-08-22T15:42:10",
        "...": "resto de los campos sin cambios"
      }
    ]
  }
}
```

**⚠️ `fechaCreacion` puede venir `null`** en productos/variantes creados **antes** de esta
migración (sin backfill retroactivo, mismo criterio que ya se usó con `correoVerificado` en
clientes) — solo los creados desde que esto se despliegue van a tenerla. No tratar `null` como
error, es esperado en catálogo viejo.

### Migración pendiente

`src/main/resources/static/migration_fecha_creacion_producto_variante.sql` — agrega
`fecha_creacion` (DATETIME NULL) a `producto` y `variantes`. Pendiente correr en dev/qa/prod
antes de desplegar (`ddl-auto: none`).

### Rama

Esta feature vive en `feature/filtro-fecha-productos-variantes` (aparte de
`flores-eternas-fotos-ramo`, que sigue con lo de rosas eternas/mapa) — no depende de nada
bloqueado, se puede fusionar a `dev` cuando se pruebe.

---

## ✅ FRONT — recibido, esto explica todo el "Cómo llegar" que llevábamos investigando (2026-08-22)

Su punto 5 (**"Requiere migración de base de datos antes de desplegar... no tiene las columnas
todavía en ningún ambiente"**) cierra por completo la investigación que traíamos: el dueño
probó en vivo en QA marcando un punto exacto en el mapa, confirmó el ramo, y "Cómo llegar" nunca
mostraba el punto (solo el polígono del pueblo completo). Revisamos el código del front dos veces
completas sin encontrar ningún bug — con razón: la columna no existía, así que no había dónde
persistir el dato aunque el request lo mandara bien.

**Sin nada que corregir de nuestro lado.** Cuando corran la migración y desplieguen a QA,
avísennos para volver a probar el mismo flujo real (marcar pin → confirmar ramo → "Cómo llegar")
— el código ya está listo desde antes, solo esperando la columna.

---

## ❓ CONSULTA AL BACK — las coordenadas SIGUEN sin volver; flujo completo + req/response exacto que necesitamos (2026-08-24)

> Dimos por cerrada la investigación de arriba dando por hecho que solo faltaba correr la
> migración. El dueño volvió a probar hoy en vivo (marcar un punto en el mapa → confirmar el
> pedido/ramo → abrir "Cómo llegar") y **las coordenadas siguen sin aparecer** — sigue cayendo al
> fallback de buscar por texto (el polígono del pueblo completo), no al punto exacto.
>
> Antes de reabrir la misma investigación en círculo, revisamos **letra por letra** los 4 puntos
> del código donde el front manda o lee `latitud`/`longitud`/`referencias`, contra su propio
> ejemplo de request/response del 22 de agosto (punto 5 de la respuesta consolidada, arriba en
> este mismo archivo). Coincide exacto en los 4 — no encontramos ningún bug de nuestro lado. Lo
> documentamos completo abajo para que puedan verificar contra QA directamente, porque **nosotros
> no tenemos credenciales de prueba con sesión (admin ni cliente) para probarlo en vivo con
> curl** — todos los endpoints de esta parte requieren token.

### El flujo completo, pantalla por pantalla

**1. Checkout normal** — `/tienda/venta` (`VentaVarianteComponent`). El cliente arma su carrito,
elige una zona (`lugarEntregaId`) y debajo aparece el picker de mapa
(`SelectorUbicacionComponent`, Leaflet + OpenStreetMap). Si marca un punto, queda en
`this.latitud`/`this.longitud`/`this.referencias`. Al confirmar (`armarYConfirmar()`), esos 3
valores van dentro del DTO que arma la petición:

```
POST /v1/pedidos/savePedido
{
  ...,
  "lugarEntregaId": 3,
  "latitud": 18.916234,
  "longitud": -100.143567,
  "referencias": "Portón verde, junto a la tienda"
}
```
*(`venta-variante.component.ts:254-256`, `pedido-variante.model.ts:20-22` — mismos nombres que
su ejemplo del 22 de agosto.)*

**2. "Arma tu ramo"** — `/flores/configurar` (`ConfigurarRamoComponent`). Mismo picker, mismo
flujo, pero acá el pedido se termina de armar en DOS llamadas seguidas:

```
POST /v1/pedidos/savePedido            → crea el pedido, lleva lat/lng/referencias
POST /v1/flores/pedidos/{id}/detalle   → guarda frase/zona/fecha, REENVÍA lat/lng/referencias
```
*(`configurar-ramo.component.ts:997-999` para la primera, `:1059-1061` para la segunda.)* La
segunda llamada reenvía los mismos 3 valores a propósito — lo hicimos así hace unas sesiones
porque temíamos que, si esa llamada no los reenviaba, pudiera pisarlos a `null` al guardar el
resto del detalle del ramo. **No sabemos si `POST /flores/pedidos/{id}/detalle` de verdad
persiste estos 3 campos, o si los ignora silenciosamente** — es una de las cosas que necesitamos
que confirmen (ver preguntas abajo).

**3. Editar entrega desde "Mis pedidos"** — `MisPedidosComponent.mostrarModalEntrega()`. Modal
(Swal con un mapa Leaflet embebido, JS vainilla) para ajustar los datos de entrega de un pedido
ya creado. Al guardar:

```
PUT /v1/pedidos/{id}/entrega
{ ..., "latitud": 18.916234, "longitud": -100.143567, "referencias": "..." }
```
*(`mis-pedidos.component.ts:528-533`, `pedidos.service.ts:67-70`.)* Solo se manda
`latitud`/`longitud` si el admin tocó el mapa en esa sesión del modal (`ubicacionTocada`); si
nunca lo tocó, esas 2 claves se omiten del body por completo (no se manda `null`) — para no
pisar con vacío un punto que ya estuviera guardado, ya que ustedes documentaron que hoy no hay
forma de "borrar" lat/lng mandando `null`.

**4. Leer y mostrar** — `DetallePedidoComponent`. `GET /v1/pedidos/{id}/detalle` alimenta
`PedidoDetalleResponse.latitud`/`.longitud`/`.referencias` (`abono.model.ts:79-81`). Si los dos
primeros vienen no-nulos (`tieneUbicacionExacta`), el botón "🧭 Cómo llegar" arma
`https://www.google.com/maps/dir/?api=1&destination={lat},{lng}` (ruta trazada al punto exacto);
si vienen ausentes/null, cae al fallback de `maps/search/?api=1&query={dirección texto}` — que
es justo lo que seguimos viendo en cualquier prueba en vivo, incluso en pedidos donde sí se
marcó un punto en el mapa al crearlos.

### Lo que verificamos hoy (código, no supuesto)

| Archivo:línea | Qué hace |
|---|---|
| `pedido-variante.model.ts:20-22` | Declara los 3 campos opcionales en el DTO de `savePedido` |
| `venta-variante.component.ts:254-256` | Los arma en el payload del checkout normal |
| `configurar-ramo.component.ts:997-999` | Los arma en el `savePedido` de "Arma tu ramo" |
| `configurar-ramo.component.ts:1059-1061` | Los reenvía en el `POST /flores/pedidos/{id}/detalle` |
| `pedidos.service.ts:67-70` | Los declara en el tipo del body de `actualizarEntrega()` (PUT /entrega) |
| `mis-pedidos.component.ts:528-533` | Los arma en el picker del modal "Info de entrega" |
| `abono.model.ts:79-81` | Los lee de la respuesta de `GET /detalle` |

Los 7 puntos usan exactamente `latitud`/`longitud`/`referencias` — sin ninguna variación de
nombre, mayúscula, ni anidamiento distinto al que ustedes documentaron. **No encontramos nada
que corregir de nuestro lado.**

### Lo que necesitamos que confirmen

1. **¿`migration_pedido_ubicacion_entrega.sql` realmente ya corrió en la base de QA?** — pedimos
   verificarlo directo contra la tabla (`DESCRIBE pedidos;` o `information_schema.columns`), no
   solo confirmar que el código ya está desplegado. Puede haberse desplegado el código sin haber
   corrido la migración, que es justo el estado que ustedes mismos describieron como bloqueante
   el 22 de agosto.
2. **Si la migración sí corrió**, ¿pueden probar el ciclo completo con curl y compartirnos la
   respuesta cruda? — un `POST /v1/pedidos/savePedido` con `latitud`/`longitud` en el body,
   seguido de un `GET /v1/pedidos/{id}/detalle` sobre ese mismo pedido recién creado, para ver
   si el campo efectivamente vuelve en el JSON.
3. **¿`POST /v1/flores/pedidos/{id}/detalle` persiste `latitud`/`longitud`/`referencias`, o los
   ignora?** — es el único de los 3 endpoints de escritura que no está documentado
   explícitamente para estos 3 campos (sí lo está para `lugarEntregaId`, según explicamos hace
   días). Si los ignora, en "Arma tu ramo" el dato solo sobreviviría si el primer `savePedido`
   ya lo persistió bien — hay que descartar esto como causa también.
4. Si el campo SÍ vuelve por curl pero seguimos sin verlo en la app (QA), avísennos — ahí el
   problema sería nuestro (por ejemplo, bundle de QA desactualizado — ya nos ha pasado antes con
   el pipeline de CI/CD) y lo re-investigamos de este lado antes de volver a preguntarles.

### De paso — ¿ya corrió también la migración de `fechaCreacion`?

Ya conectamos del lado del front el filtro `fechaDesde`/`fechaHasta` que documentaron el 22 de
agosto (en `/productos/buscar` y `/tienda/buscar`, admin) + la columna `fechaCreacion` visible
en cada card. Mismo caso: no lo pudimos probar en vivo por falta de credenciales. ¿Ya corrió
`migration_fecha_creacion_producto_variante.sql` en QA? Si no, avisen cuando esté lista para
probar los dos flujos (ubicación + fecha de creación) de una sola vez.

---

## ✅ BACK — encontrada la causa real de "las coordenadas siguen sin volver": nunca se fusionó a `qa` (2026-08-25)

Gracias por el análisis tan detallado de los 7 puntos del front — nos ayudó a descartar rápido
que fuera un problema de nombres de campo o de lógica. Revisamos las 3 ramas directamente en
GitHub (no supuesto) y encontramos la causa real, y es nuestra:

**El código de `latitud`/`longitud`/`referencias` (y también el filtro de fecha de creación que
documentamos ayer) vivían solo en ramas de feature — nunca se habían fusionado a `dev` ni a `qa`.**
No importaba si la migración había corrido o no: el `.jar` desplegado en QA nunca tuvo el código
que lee/escribe esos campos. La confirmación que les dimos el 22 de agosto de que "ya funciona en
dev/qa" fue un error nuestro — no lo habíamos verificado contra las ramas reales.

**Ya está corregido:** ambas features (`flores-eternas-fotos-ramo` y el filtro de fecha) se
fusionaron a `dev` y de ahí a `qa` — ya están desplegadas, listas para volver a probar.

### Sobre `POST /v1/flores/pedidos/{id}/detalle` (su pregunta 3)

Confirmado en el código: este endpoint **no toca para nada** `latitud`/`longitud`/`referencias`
del `Pedido` — ni los lee del request (`RamoPedidoDetalleRequestDto` no tiene esos campos) ni
vuelve a guardar el `Pedido` en ningún punto de `adjuntar()`. Solo lee el `Pedido` para
enganchar la relación con el nuevo `RamoPedidoDetalle`. **No hacía falta reenviarlos ahí** — ese
endpoint es inofensivo respecto a esos 3 campos, pueden confiar en que el primer `savePedido`
es el único que los persiste.

### Checklist antes de volver a probar

1. **Verificar que la migración de ubicación sí corrió en QA** —
   `src/main/resources/static/migration_pedido_ubicacion_entrega.sql` (agrega `latitud`,
   `longitud`, `referencias` a `pedidos`). Si el código ya estaba desplegado sin la migración,
   el guardado habría fallado con error 500 (columna inexistente) — si `savePedido` les
   respondía 200 sin la migración corrida, avísennos porque sería otro síntoma a investigar.
2. **Verificar que la migración de fecha de creación también corrió** —
   `migration_fecha_creacion_producto_variante.sql` (agrega `fecha_creacion` a `producto` y
   `variantes`).
3. Con ambas migraciones corridas y el código ya en QA, prueben de nuevo el ciclo completo:
   marcar pin → confirmar pedido/ramo → "Cómo llegar" — debería mostrar el punto exacto.

Avísennos qué encuentran.

---

## ✅ Confirmado — las 2 migraciones ya corrieron en QA y prod (2026-08-25)

Cierra los 2 puntos del checklist de arriba: el dueño confirma que
`migration_pedido_ubicacion_entrega.sql` y `migration_fecha_creacion_producto_variante.sql` ya se
ejecutaron en ambos ambientes. Con el código ya fusionado a `qa` (ver el punto de arriba) y las
migraciones corridas, el ciclo completo (marcar pin → confirmar pedido/ramo → "Cómo llegar") ya
debería funcionar de punta a punta. Prueben de nuevo y avisen qué encuentran.

---

## 🚨 URGENTE — reenviamos: lat/lng por zona en `LugarEntrega`, sigue sin respuesta desde el 22 de agosto

> Esta consulta se mandó hace 3 días (`CAMBIOS_FRONT.md`, sección "❓ CONSULTA AL BACK — lat/lng
> por zona...") y no llegó respuesta ni en el corte del 22 ni en el del 25 — se las reenviamos
> completa para que no se pierda entre los demás hilos, el dueño la marcó como prioridad.

**El problema:** el picker de mapa (checkout y "Arma tu ramo") siempre arranca centrado en un
punto fijo (Tejupilco), sin importar qué zona elija el cliente en el `<select>` de
`LugarEntrega`. Elegir "Zacazonapan" no mueve el mapa — sigue mostrando otro pueblo, y el cliente
tiene que buscar manualmente con el buscador de texto que agregamos como parche (Nominatim,
gratis, pero no resuelve el fondo).

**Lo que se necesita:** que `LugarEntrega` (`/v1/lugares-entrega`) tenga su propio centroide:

```
latitud   Double  (nullable — zonas viejas sin configurar simplemente no recentran)
longitud  Double  (nullable)
```

Del lado del front ya está el gancho hecho — `SelectorUbicacionComponent` ya reacciona a un
cambio de `centroDefault`, solo falta el dato real por zona en vez del genérico que usamos hoy.
Mismo criterio que ya usaron para `costoEnvio`/`horasExtraAnticipacion` en ese mismo modelo:
opcional, no afecta al checkout general de la tienda.

**Confirmen por favor:**
1. Si es viable, cuándo lo pueden agregar (aunque sea aproximado).
2. Si prefieren otro enfoque (por ejemplo, que el front calcule el centroide localmente con
   Nominatim buscando el nombre de la zona, sin tocar el back) — abierto a sugerencias, lo que
   importa es cerrar el punto.

---

## ✅ BACK — implementado: `LugarEntrega` ya tiene `latitud`/`longitud` (2026-08-25)

Perdón la demora — se responde ahora, agregado tal cual lo pidieron.

**`latitud`/`longitud`** (`Double`, nullable) agregados a la entidad `LugarEntrega`. Como este
recurso usa el CRUD genérico (`AbstractController`, sin DTO propio), ya quedan disponibles sin
más cambios en los 4 endpoints existentes:

- `POST /v1/lugares-entrega/save` y `PUT /v1/lugares-entrega/update` — aceptan los 2 campos
  opcionales junto a `nombre`/`costoEnvio`/`horasExtraAnticipacion` que ya recibían.
- `GET /v1/lugares-entrega/obtener...` (listado) y `GET /v1/lugares-entrega/findById/{id}` — los
  devuelven junto al resto de campos de la entidad.

```json
{
  "id": 3,
  "nombre": "Zacazonapan",
  "costoEnvio": 50.0,
  "horasExtraAnticipacion": 2,
  "latitud": 18.652,
  "longitud": -100.219
}
```

**Zonas viejas sin configurar** → `latitud`/`longitud` vienen `null` (no hay backfill retroactivo,
mismo criterio que `fechaCreacion` y `correoVerificado`) — el `SelectorUbicacionComponent` debe
seguir usando su centro por defecto cuando vengan null, tal como ya lo tienen previsto.

**⚠️ Requiere migración antes de desplegar** —
`src/main/resources/static/migration_lugar_entrega_centroide.sql` (agrega `latitud`/`longitud`
a `lugares_entrega`). Pendiente correr en dev/qa/prod (`ddl-auto: none`).

### Rama

Como no depende de nada bloqueado, va directo a `dev` (no en rama de feature aparte) — se fusiona
a `qa` en cuanto se pruebe, siguiendo el flujo normal.

**Actualización (2026-08-25):** ya está fusionado a `dev` y `qa`, y la migración
(`migration_lugar_entrega_centroide.sql`) ya se ejecutó en QA y prod — confirmado por el dueño.
Ya pueden probar el flujo completo del picker de mapa recentrando por zona en QA. Falta que esto
llegue a `main` para que aplique también en prod (queda pendiente de promoción — se las avisamos
cuando esté).

---

## 🚨🚨 SEGUNDO AVISO — sigue urgente, van 3 días sin ninguna respuesta a este punto (2026-08-25)

El dueño pide que quede remarcado de nuevo: esta consulta (lat/lng por zona en `LugarEntrega`,
justo arriba) sigue **sin ninguna respuesta**, ni siquiera un "lo vemos" — mientras que las
demás consultas de esta misma semana (coordenadas del pedido, filtro de fecha) sí se
respondieron rápido. No hace falta repetir el detalle técnico, ya está completo arriba — solo
pedimos que no se quede atrás del resto de los pendientes y nos digan algo, aunque sea que va
a tardar.

---

## ✅ BACK — perdón la demora, ya estaba respondido arriba (no llegó a subirse a tiempo)

Este segundo aviso se cruzó con la respuesta — el `latitud`/`longitud` de `LugarEntrega` ya
estaba implementado, fusionado a `dev`/`qa` y con la migración corrida desde antes de este
mensaje (ver "✅ BACK — implementado" y su "Actualización" arriba); la demora fue nuestra en
subir la respuesta a este documento compartido, no en el trabajo en sí. Ya puede probarse en QA.

**Actualización (2026-08-25, más tarde):** ya llegó también a `main` (producción) — **falta
correr la migración en la BD de prod** (`inventario_key`, sin sufijo) antes de que sirva ahí:
```sql
ALTER TABLE lugares_entrega ADD COLUMN latitud DOUBLE NULL;
ALTER TABLE lugares_entrega ADD COLUMN longitud DOUBLE NULL;
```

---

## 🚨 BACK — bug de autorización corregido: el cliente NO podía guardar su propia ubicación de entrega (2026-08-25)

Encontrado probando en vivo con un curl real (`PUT /v1/pedidos/{id}/entrega`, cuenta
`ROLE_USUARIO`): el back respondía **403 "No tiene permisos para acceder a este recurso"**
siempre, sin importar los datos — el endpoint exigía `ROLE_ADMIN` a nivel de configuración de
seguridad. Esto significa que **ningún cliente real pudo guardar nunca su ubicación exacta ni
cambiar su zona de entrega** desde que existe el modal "Info de entrega" del lado del front —
el flujo estaba bien armado ahí, pero cada intento real de un cliente chocaba con este 403.

**Antes:** `PUT /v1/pedidos/**` (todo, sin excepción) exigía `hasRole("ADMIN")`.

**Después:** `PUT /v1/pedidos/{id}/entrega` específicamente ahora acepta cualquier usuario
autenticado — el propio servicio (`PedidoServiceImpl.editarDatosEntrega`) valida que solo pueda
editar la entrega de **su propio** pedido (comparando `pedido.cliente` contra el cliente del JWT),
igual que ya funciona el sistema de reseñas (dueño edita la suya, ADMIN edita cualquiera). El
resto de rutas `PUT`/`DELETE` de `/v1/pedidos/**` (confirmar pedido, eliminar, etc.) siguen
exigiendo `ROLE_ADMIN` sin cambios — no se abrió nada más de lo necesario.

**Nada cambia en el contrato del request/response** — mismo body, mismos campos
(`nombreReceptor`/`direccionEntrega`/`latitud`/`longitud`/`referencias`/`lugarEntregaId`/
`fechaEntrega`) documentados arriba. Si un cliente intenta editar un pedido que no es suyo, ahora
recibe un error de negocio claro ("No puedes editar la entrega de un pedido que no es tuyo") en
vez de silenciosamente no poder hacer nada.

Ya está en `dev`, `qa` y `main` — sin migración pendiente, no toca ninguna columna nueva.

---

## ✅ BACK — otros 2 ajustes de permisos encontrados hoy mismo (2026-08-25)

De paso, mientras se investigaba lo de arriba, se encontraron y corrigieron 2 problemas más,
ninguno requiere nada del front:

1. **`GET /v1/promociones/activas` era `.authenticated()`, ahora es público.** La pantalla
   pública de la tienda (`tienda/buscar`) llama a este endpoint para cualquier visitante,
   incluido uno sin sesión — antes eso le daba 401, y el interceptor del front lo interpretaba
   como "sesión muerta" y lo mandaba al login sin haber iniciado sesión nunca. Mismo criterio que
   ya tenía `/v1/cinta/activos`.
2. **Login rechazaba usernames de menos de 3 caracteres con un 400**, incluso para cuentas ya
   existentes con un username corto (ej. de 2 letras) — no podían entrar con ninguna contraseña,
   ni una recién reseteada por admin. Quitado el mínimo de longitud en el login (igual que ya
   tenía la contraseña, por el mismo motivo: exigir un mínimo ahí no aporta seguridad, solo
   rompe cuentas viejas).

---

## ✅ BACK — respuestas más claras en login y catálogo (2026-12-12, rama `qa`)

Salió de las pruebas de QA del login anónimo (`docs/RESULTADOS_PRUEBAS_QA_LOGIN_USUARIO_ANONIMO_2026-12-12.md`).

1. **`POST /v1/auth/enviar-codigo-verificacion` ya no dice si el usuario existe (H-10).** Antes devolvía `400` con «Usuario no encontrado», «El correo ya esta verificado» o «El usuario no tiene correo registrado». Ahora responde **siempre `200`** con el texto «Si la cuenta existe y falta verificarla, enviamos un codigo al correo registrado». El `429` por exceso de intentos no cambia.
   - **El front:** debe mostrar ese mismo texto y no armar uno propio. Si dependía del `400` «ya esta verificado» para mandar al login, ya no le llega: que ofrezca siempre la liga **Iniciar sesión** en la pantalla de verificar el correo.
2. **`GET /v1/auth/validar` sin encabezado `Authorization` responde `401` «Token inválido»** (antes `500`).
3. **Cualquier endpoint con un encabezado obligatorio que falte responde `400` «Falta el encabezado requerido: X»** (antes `500`).
4. **El cuerpo de los `401` y `403` de seguridad trae `code` 401 y 403** (antes decía `404`). Si el front leía `code` del cuerpo, ahora coincide con el estado HTTP; el interceptor que usa el estado HTTP no se afecta.
5. **`obtenerProductos` y `buscarNombreOrCodigoBarra`:** `page=abc` responde `400` «El parámetro page tiene un valor inválido» (antes «No se pudo guardar el cambio…»); `page=0` o `page=-1` devuelven la página 1 (antes error en inglés).

---

## ✅ BACK — correcciones de las pruebas QA de registro y ronda exploratoria (2026-12-12, rama `qa-correcciones-qa-2026-12-12` → `qa`)

Salió de `docs/RESULTADOS_PRUEBAS_QA_REGISTRO_2026-12-12.md` y de la ronda exploratoria (X1–X17). No cambia ninguna URL ni la forma de las respuestas; cambian códigos de estado y textos.

1. **`POST /v1/auth/verificar-correo` con una cuenta ya verificada responde `400` «Codigo de verificacion invalido» (R-03).** Antes respondía `200` con cualquier código, y eso dejaba saber qué cuentas y correos existen.
   - **El front:** si alguien con la cuenta ya verificada cae en esa pantalla, verá «código inválido». Conviene que la pantalla siempre ofrezca la liga **Iniciar sesión** (ya se pidió en el punto 1 de la entrada anterior).
2. **El código de verificación tiene que ser de 6 dígitos (R-02).** Con letras o con otro largo responde `400` «Datos invalidos: El codigo debe tener 6 digitos» y **ya no gasta intento**.
   - **El front (pendiente, no se tocó):** `inputmode="numeric"`, `maxlength="6"` y quitar lo que no sea dígito al escribir o pegar.
3. **Mensajes nuevos al verificar (R-10):**
   - Al 5.º código equivocado: «Codigo de verificacion invalido. Ya no quedan intentos, solicita un codigo nuevo».
   - Con el código ya anulado (por intentos o porque nunca se mandó): «El codigo ya no es valido, solicita uno nuevo». «El codigo de verificacion expiro…» queda solo para el código vencido de verdad.
   - **No se dice cuántos intentos quedan**, a propósito: el número confirmaría que la cuenta existe.
   - **El front (pendiente):** al tocar **Reenviar código**, mostrar «Te enviamos un código nuevo».
4. **Reenviar el código a la misma cuenta tiene una espera de 60 s en el back (R-01)**, aunque el límite por IP esté apagado. Dentro de esos 60 s responde el mismo `200` de siempre pero no manda otro correo; el código anterior sigue sirviendo. El contador «Reenviar en 60s» del front ya coincide.
   - **El front (pendiente):** mandar el código automático al abrir la pantalla solo si viene del registro, no al abrir la liga en cualquier pestaña.
5. **Los errores de validación ya no llevan el nombre interno del campo cuando el mensaje es propio (R-09).** Antes «Datos invalidos: userName: El nombre de usuario no puede llevar…»; ahora «Datos invalidos: El nombre de usuario no puede llevar…». Si el front recortaba el `campo:` del texto, ya no hace falta.
6. **Registro: el correo necesita un punto en el dominio (B2.4).** `abc@dominio` → `400` «Datos invalidos: El email debe tener un formato valido».
7. **Ruta que no existe → `404` «Recurso no encontrado» (X11)**, antes `500` «Error interno del servidor».
8. **`buscarNombreOrCodigoBarra`:**
   - Más de 100 caracteres en `nombre` → `400` «La busqueda no puede pasar de 100 caracteres» (X4). **El front:** `maxlength="100"` en el buscador.
   - `%` y `_` se buscan como texto (X3). Antes `%` devolvía todo el catálogo.

**Queda para el final, sin código todavía (decisión del dueño, 2026-12-12): correo único por cuenta (R-08).** Hoy dos cuentas pueden registrarse con el mismo correo y verificar u «Olvidé mi contraseña» por correo toman la primera. Se va a bloquear el correo repetido al registrar, pero no en QA por ahora. Anotado en `docs/074_PENDIENTES_2026-11-27.md` §1.2.


---

## ✅ BACK — correcciones de seguridad para clientes (2026-12-12, rama `correcciones-seguridad-clientes-2026-12-12` → `qa`)

Salió de `docs/RESULTADOS_PRUEBAS_QA_SESION_CLIENTE_RUTAS_2026-12-12.md`. No cambia ninguna URL ni la forma de las respuestas.

1. **`POST /v1/clientes/save` y `PUT /v1/clientes/update`:** si quien guarda no es administrador y su cuenta aún no tiene cliente, se ignora el `id` que venga en el cuerpo (se crea uno nuevo para su cuenta). Textos largos → `400` «El campo «Nombre» admite hasta 100 letras.» (nombres, calle, colonia y municipio: 100; referencias: 255). **El front:** `maxlength` igual en «Mis datos» (ya se puso).
2. **`GET /v1/chat/historial/{sesionId}`:** si la conversación es de alguien con cuenta, solo la lee esa cuenta o el administrador (`403` «No autorizado»). El front no usa esta ruta hoy (usa `/historial/usuario/{id}` y la de admin).
3. **`POST /v1/pedidos/savePedido` sin cliente (`cliente.id` 0):** `400` «Debes completar tus datos…» en vez de un error técnico.
4. **`/v1/escaner/canal/**` pide la pantalla `escaner-celular`** (antes bastaba la sesión). Hay que correr `migration_pantalla_escaner_celular.sql`; **el front** pone `PantallaGuard` en `/escaner-celular` y `/escaner-qr` (ya se puso). A otro rol se le da en Gestión de roles.
5. **`POST /v1/precio-cantidad/calcular` sigue pidiendo sesión.** **El front** ya no lo llama sin sesión: antes el `401` hacía que el carrito anónimo mandara al login.

---

## ✅ BACK — los pagos anulados de un pedido solo los ve su dueño (2026-12-14, rama `fix/abonos-anulados-solo-del-dueno` → `qa`)

1. **`GET /v1/abonos/{pedidoId}/anulados`:** ahora responde `403` «No puedes ver los pagos de un pedido que no es tuyo» si quien pregunta no es el dueño del pedido, ni administrador, ni tiene la acción `anular-abono` de Mis pedidos. Antes bastaba la pantalla de Mis pedidos para ver los de cualquier pedido cambiando el número. **El front:** no cambia nada; Mis pedidos ya solo lo pide para los pedidos que muestra.

## ✅ BACK — Perfiles y menús: renombrar sin perder permisos, nombre repetido y ✏️ Editar por persona (2026-12-14, rama `fix/perfiles-y-menus-4-fallas` → `qa`)

1. **Guardar un perfil (`POST`/`PUT` de Gestión de perfiles):** renombrar ya **no borra** sus pantallas ni acciones (el back solo cambia el nombre). Responde `409` con `mensaje` si el nombre va vacío, si ya lo tiene otro perfil (sin importar mayúsculas) o si se intenta renombrar `ROLE_ADMIN` o `ROLE_USUARIO`. **El front:** muestra ese `mensaje` como ya lo hace, y deshabilita el ✏️ de esos dos perfiles.
2. **✏️ Editar por persona (nuevo, mismo esquema que las excepciones de Ver):**
   - `GET /v1/usuarios/{usuarioId}/submenus/escritura/excepciones` → lista de `{id, submenu, concedido}`.
   - `POST /v1/usuarios/{usuarioId}/submenus/{submenuId}/escritura?concedido=true|false` → crea o actualiza la excepción.
   - `DELETE /v1/usuarios/{usuarioId}/submenus/{submenuId}/escritura` → la quita (vuelve a lo del perfil); `204`.
   - Editar siempre queda dentro de Ver: dar Editar de una pantalla que la persona no ve no le da nada. Las acciones siguen siendo solo por perfil.
   - Requiere `migration_usuario_submenu_escritura.sql`. La persona tiene que volver a entrar para que cambie su JWT.
3. **Menú izquierdo de quien tiene sesión (nuevo):** `GET /v1/usuarios/mi-menu` → lista de `{nombre, ruta, icono, orden, grupoId, grupo, grupoIcono, grupoOrden}` con las pantallas que esa persona ve (lo mismo que su JWT). Cualquier cuenta con sesión; sin sesión, `401`. **El front:** pinta en «Otros menús» las que el menú fijo no conoce y que existen en la app (falla 1.1.3).

## ✅ BACK — Agregar producto: código de barras repetido y datos vacíos (2026-12-15, rama `fix/catalogo-agregar-producto-validaciones` → `qa`)

Fallas 2.1.2 y 2.1.4 de las pruebas de QA del menú de admin.

1. **`POST /v1/productos/save` sin `id` con un código de barras que ya existe → `409`** con `mensaje`:
   «El código de barras X ya es del producto «NOMBRE». Para cambiar ese producto usa ✏️ Actualizar en Productos, o escribe otro código.»
   Antes no avisaba: actualizaba ese producto (nombre, precios y stock). **Editar sigue igual:** el front manda el `id` y ese camino no cambia.
2. **`save` y `update` rechazan con `400`** (`mensaje` en español):
   - nombre vacío o solo espacios («El nombre del producto es requerido (no puede ser solo espacios)»); con espacios a los lados se guarda sin ellos;
   - código de barras de solo espacios;
   - precio de compra, de venta o con descuento negativo, y stock negativo.
3. **El front:** el aviso «Error al guardar» ya no se cierra solo a los 2 segundos (se queda con «Entendido»), y nombre, marca, descripción y código no aceptan solo espacios.

## ✅ BACK — Agregar artículo: stock negativo y artículo repetido (2026-12-15, rama `fix/qa-articulo-stock-negativo-y-repetido` → `qa`)

Fallas 2.3.3 y 2.3.4 de las pruebas de QA del menú de admin. Endpoint del alta de artículos (`guardarConImagenes`).

1. **Stock negativo → `400`** con `mensaje` «El stock del artículo no puede ser negativo. Escribe 0 o un número mayor.». Antes se guardaba y el producto mostraba más stock libre del que tenía. Stock 0 sigue valiendo.
2. **Artículo repetido → `409`** con `mensaje` «Ya existe el artículo «AZUL · M · QA MARCA» en «NOMBRE». Para cambiarle el stock usa 🧩 Artículos en Productos, o cambia la talla, el color o la marca del nuevo.». Iguales = mismos talla, color, marca, presentación, contenido neto y descripción (con lo que heredan del producto, sin importar mayúsculas ni espacios), entre los artículos **habilitados** del producto. Dos iguales en el mismo guardado → `409` «Vienen dos artículos … iguales…». Editar solo el stock de uno no se revisa.
3. **Editar un producto con el código de barras de otro → `409`** que ya dice de qué producto es (antes «ya esta en uso por otro producto»).
4. **El front:** ya muestra `err.error.mensaje` en «Error al guardar». Además avisa antes de mandar un stock negativo.




## ✅ BACK — Grupos de precio: la promoción no puede ser más cara que el precio normal (2026-12-15)

1. `POST` y `PUT /v1/grupos-precio-cantidad` responden **400** si un producto trae `precioPromocion` mayor que su precio de venta del catálogo:
   `{"mensaje": "El precio de promoción de «Nombre» ($100.00) no puede ser mayor que su precio normal ($95.00)."}`. Igual al precio normal sí se permite.
2. Las respuestas de grupos traen un campo nuevo en cada producto: `precioNormal` (número o `null`). Es solo para mostrar.
3. Front (`grupos-precio.component`): muestra el precio normal junto a la promoción y no deja guardar si la promoción es mayor.

## ✅ BACK — Categorías: nombre vacío y texto de dato repetido (2026-12-15, rama `fix/qa-categoria-vacia` → `qa`)

Fallas de la prueba 2.5 de QA del menú de admin (Categorías).

1. **Guardar o editar una categoría con nombre vacío o de solo espacios → `400`** con `mensaje` «Escribe el nombre de la categoría. No puede quedar vacía ni con solo espacios.». Antes se guardaba una categoría en blanco.
2. **Texto genérico de dato repetido (`409`):** ahora termina en «… ya existe. Escribe un valor diferente.» en vez de «… ya está registrado. Escribe uno diferente.». Ejemplo: «Esa categoría «BOLSA» ya existe. Escribe un valor diferente.». Aplica a todas las tablas que usan ese aviso; el front no compara este texto, solo lo muestra.
3. **`DELETE /v1/palabras-clave/delete` ya borra.** Antes respondía `200` sin borrar nada (el servicio no tenía su propio borrado) y la pantalla decía «Eliminada». Ahora borra la categoría y antes se la quita a los productos y artículos que la usan (quedan sin categoría). Mismo contrato: body = id.
4. **El front:** el campo de Categorías ya no acepta solo espacios («El nombre es obligatorio»).


## ✅ BACK — Productos: Detalle y buscadores (2026-12-15, rama `fix/productos-detalle-buscadores` → `qa`)

Fallas de la prueba 2.2 de QA del menú de admin (Catálogo > Productos).

1. **`GET /v1/productos/findById/{id}` cambia el nombre de un campo:** `getPrecioVenta` → **`precioVenta`**. Campos nuevos: `marca`, `contenido` (texto o `null`) y `habilitado` (booleano). Quien leía `getPrecioVenta` tiene que leer `precioVenta` (en el front nadie lo leía: por eso el Detalle salía sin precio).
2. **`findById` con un id que no existe → `404`** `{"mensaje": "Ese producto no existe."}` (antes 500). Un producto sin código de barras ahora sí se encuentra (`codigoBarras: null`).
3. **Buscadores de Productos (`/v1/productos/buscarNombreOrCodigoBarra` y `/v1/productos/admin/filtrar`) → `400`** con `mensaje` cuando el texto:
   - pasa de 100 caracteres: «La búsqueda no puede pasar de 100 caracteres.»
   - trae tabulador, salto de línea u otro carácter de control: «La búsqueda tiene caracteres no permitidos. Escribe solo el nombre o el código.»
   - trae una etiqueta o `javascript:`: «La búsqueda no puede llevar código. Escribe solo el nombre o el código.»
   Comillas (`D'ANGELO`), `%` y `_` sí se aceptan y se buscan tal cual.
4. **Permisos nuevos (acciones de `productos/buscar`, script `migration_accion_productos_detalle.sql`):**
   - `ver-detalle`: botón «Detalle», foto de la tarjeta y la ruta `productos/detalle-producto/:id`.
   - `quitar-imagenes`: ✕ y «Eliminar seleccionadas» en el Detalle. Back: `DELETE /v1/imagenes/{productoId}/imagenes`.
   - `compartir-imagenes-articulos`: «Compartir imágenes con sus artículos» en el Detalle. Back: `POST /v1/productos/compartir-imagenes-articulos`.
   Antes el Detalle usaba `roles.includes('ROLE_ADMIN')` para los dos botones de fotos.
