# Dominio: whatsapp (el bot y la bandeja de WhatsApp con la API de Meta)

Recibe los mensajes que los clientes escriben al WhatsApp del negocio, los guarda, deja que conteste el
bot (el mismo cerebro del chatbot de la tienda, con reglas propias de WhatsApp) y permite que una persona
los conteste a mano desde la pantalla **Mensajes de clientes → WhatsApp** (`admin/whatsapp`).

No reemplaza a `botredes` (Facebook e Instagram): `botredes` está hecho para comentarios y mensajes
directos con una pausa de 30 min; WhatsApp necesita historial, la ventana de 24 h, plantillas y respuesta
manual, que ahí no encajan. Sí **reusa** de `botredes` el filtro de "algo interno" (`PoliticaDeRespuesta`),
el cerebro (`ChatbotBase`) y el control de abuso (`ChatbotBlockService`).

Cómo se configura y se conecta con Meta: `WHATSAPP_CLOUD_API.md` (raíz del repo). Plantillas: `WHATSAPP_PLANTILLAS.md`.

## Reglas

**R1 — La ventana de 24 h se abre con cada mensaje ENTRANTE y se cuenta desde el ÚLTIMO.** Se guarda por
cliente (`whatsapp_cliente.ultimo_entrante_at`) con la hora que manda Meta en el webhook, no la hora en que
lo procesamos ni la de nuestra respuesta. Se actualiza con cada mensaje entrante y **nunca hacia atrás**
(si Meta entrega dos mensajes en desorden, gana el más reciente). Si el cliente escribe de nuevo, aunque sea
a la hora 25 o después, se abre una ventana nueva. Vive en `VentanaDe24Horas`.

**R2 — Mensaje libre (texto, imagen, enlace, botones) solo con la ventana abierta**, o sea con **menos de
24 h** desde el último mensaje del cliente. Con 24 h o más **no** se envía mensaje libre. Se valida justo
antes de enviar, con la hora de ese momento y la marca más reciente del cliente (se vuelve a leer), no la de
cuando empezó a procesarse. Todo envío (bot y personas) pasa por `EnvioConVentanaService`; no hay otra puerta.

**R3 — Fuera de la ventana solo se puede enviar una plantilla aprobada por Meta, y solo con método de pago
válido en la cuenta.** Si no hay plantilla o no hay método de pago, no se envía nada. El método de pago no se
puede consultar por API: se declara con `WHATSAPP_METODO_PAGO_ACTIVO` (por defecto `false`) y se pone en
`true` solo cuando Meta ya lo tenga y haya plantillas aprobadas.

**R4 — Todo queda en el historial, enviado o no, con su motivo** (`whatsapp_mensaje.estado` y `motivo`):
`ENVIADO`, `ENTREGADO`, `LEIDO`, `FALLIDO` (con `codigo_error`), `BLOQUEADO_VENTANA`, `BLOQUEADO_SIN_PAGO` y
`PENDIENTE_PLANTILLA`. Un mensaje que no salió marca la conversación como "requiere atención".

**R5 — Si el bot tarda y, cuando su respuesta está lista, ya pasaron 24 h** del mensaje del cliente, no se
manda mensaje libre: la respuesta queda `PENDIENTE_PLANTILLA` (con el borrador a la vista) y la conversación
queda marcada para una persona. Si el mensaje del cliente ya llega con más de 24 h (Meta lo entregó tarde),
ni siquiera se consulta a la IA.

**R6 — Error 131047 ("Re-engagement message") y cualquier otro rechazo de Meta: se registra y NO se
reintenta, nunca en bucle.** Vale igual si el error llega al enviar (HTTP 400) o después, en el aviso
`statuses: failed` del webhook. Reenviar lo decide una persona. Tampoco se reintenta ante un tiempo agotado
(el mensaje pudo haber salido y se duplicaría).

**R7 — Un mismo mensaje no se procesa dos veces.** Meta reenvía. `whatsapp_mensaje.wa_message_id` es único en
la base: el primero gana y los reenvíos se ignoran, incluso si llegan al mismo tiempo.

**R8 — El webhook valida la firma, responde 200 y procesa aparte.** `X-Hub-Signature-256` (HMAC-SHA256 del
cuerpo exacto con el App Secret); sin App Secret configurado todo se rechaza. Se responde 200 enseguida y el
mensaje se procesa en un pool aparte. Los mensajes de un mismo número se procesan de uno en uno. Si la cola se
llena responde 503 y Meta reintenta (R7 evita duplicados). Alcanza con un solo pod, igual que `botredes`.

**R9 — El bot de WhatsApp (`ChatbotWhatsappService`).** Mismas reglas de respeto y de "nada interno" que los
demás bots (`REGLAS_DE_RESPETO`). Se presenta **solo en el primer mensaje**, con el texto único `PoliticaDeRespuestaWhatsapp.PRESENTACION` (R22). Si el
cliente pide una persona, o falta un dato, el bot lo dice con amabilidad y marca `##HUMANO##`: se manda el
saludo (sin la marca) y la conversación pasa a una persona. Foto, audio, sticker, ubicación o contacto sin
texto: no van a la IA, se saluda y pasa a una persona. Si la IA falla o menciona algo interno, también.
**Fase 1: solo texto** (nada de prometer fotos; manda a la tienda en línea). Las reglas propias de este canal
se editan en `REGLAS_WHATSAPP` y `seccionMostrarProductos()` de esa clase.

**R10 — Quién atiende (2026-11-28: ventana de 5 min).** Cuando una persona contesta desde la pantalla, el bot se aparta una
**ventana de `whatsapp.bot.pausa-minutos` (5 por defecto)** contada desde esa respuesta; cada respuesta nueva de la persona
la **renueva** otros 5 min. Si el bot escaló a una persona (`##HUMANO##`) y nadie contesta, la ventana cuenta 5 min desde que
escaló (desde 2026-12-03 solo se aparta si el CLIENTE pidió una persona; una pregunta que la IA no sabe ya no lo aparta: R43). Mientras el bot está apartado, los mensajes del cliente solo se guardan y marcan la conversación. Pasada la ventana el
bot **retoma** solo (R23). «Tomar» apaga el bot de forma permanente (`bot_fijo_humano`) hasta que alguien pulse «Devolver al bot»:
esa no vence nunca. Fuera del horario de atención el bot ya no se aparta al escalar (R12).

**R11 — Control de abuso (cambiado 2026-12-02: el tope es por ventana de 12 h desde el primer mensaje, no por día; no aplica en medio de una compra —resumen, pregunta pendiente, carrito visto, identidad o datos—; el bloqueo por «no entendí» de la IA (cooldown 45 s y 30 h a la tercera) se CONSERVA por decisión del dueño; una excepción responde «repítelo» y queda `SIN_RESPUESTA motivo=EXCEPCION» en el log) (antes, 2026-11-28):** los mismos bloqueos y cooldown del chat del sitio
(`ChatbotBlockService`), con la clave `whatsapp:<número>`, y un tope de mensajes **propio de WhatsApp: 20 por día y por número**
(`whatsapp.bot.max-mensajes-por-dia`, variable `WHATSAPP_BOT_MAX_MENSAJES_POR_DIA`). El día es el de **México** y el contador se
reinicia a las 00:00; no bloquea a nadie, solo el bot deja de contestar hasta el día siguiente. Cuando un cliente escribe **después**
de gastar sus 20 (y no está en medio de una venta) el bot le manda **un solo mensaje al día**: «un administrador te seguirá atendiendo»; luego: la conversación queda marcada en la pantalla y llega **un correo al administrador por número y por día**
(`AvisoAlAdministradorPort.clienteLlegoAlLimiteDelDia`). **Cambiado 2026-12-11 (pedido del dueño): ya no hay exención total en medio de una venta** (se podía platicar sin fin con algo en el carrito). Si en la ventana de 12 h el número tuvo una venta en curso (`PedidoPorWhatsappCasoUso.hayVentaEnProgreso`: resumen esperando su «sí», pregunta pendiente, carrito, identidad o datos, o un artículo ya confirmado, R24), aplica un tope más alto: `whatsapp.bot.max-mensajes-con-venta` (variable `WHATSAPP_BOT_MAX_MENSAJES_CON_VENTA`, **40**) y lo conserva el resto de la ventana, así después de crear o cancelar el pedido todavía puede preguntar por él. Pasado ese tope el bot se detiene igual: un solo mensaje al cliente, la conversación marcada y un correo al administrador que dice «venía en medio de una compra». El límite por hora (200) del sitio y de Facebook/Instagram no cambia.
Los contadores viven en memoria (un reinicio del servidor los reinicia). Sin respuesta del bot, el mensaje igual se guarda.

**R50 — Preguntas por un pedido ya hecho (2026-12-11, pedido del dueño).** El bot no sabe nada de pedidos hechos (saldo, entrega, cancelar, cambiar). Si el cliente tiene un pedido hecho (apartados abiertos o el último que creó), NO va armando otra compra y pregunta por él («cuánto debo», «ya pagué», «dónde está mi pedido», «cuándo me lo entregan», «mi pedido», «pedido 242»), el SISTEMA contesta con un texto fijo cordial («en un momento un administrador se comunica contigo por aquí») y avisa al administrador: conversación marcada con el motivo `PREGUNTO_POR_SU_PEDIDO` y correo (traza `SISTEMA:pregunta_de_pedido_hecho`, 0 tokens). El bot no se aparta. «Quiero hacer otro pedido» no cuenta. Lectura: `LecturaDeCompra.preguntaPorUnPedidoYaHecho`.

**R24 — Venta en curso del bot (2026-11-28).** Mientras el cliente pide, cada artículo que **confirma** («¿es este?» → «sí») se guarda en
`whatsapp_venta_en_curso` (una fila por conversación y artículo; `VentasEnCursoPort`, adaptador JDBC; migración
`migration_whatsapp_venta_en_curso.sql`). El modelo lo pide con la marca `##ARTICULO{"ref":N,"cantidad":K}##` (K = el total de piezas de
ese artículo) y `##VACIAR##` para empezar de nuevo; el sistema contesta con texto fijo (lo que lleva, con precios de la base).
- **No descuenta stock.** El stock se descuenta solo cuando se crea el Apartado, con las validaciones de siempre (R16–R19), que se repiten ahí:
  si pasó el tiempo y algo ya no hay, no se vende y se le dice.
- **Persistente:** sobrevive a un reinicio y se puede retomar otro día. Al volver, el modelo recibe lo que llevaba y si cada artículo sigue
  disponible (contexto del pedido) y le pregunta si sigue o empieza de nuevo.
- **Al decir «es todo»** se piden los datos y el modelo manda `##PEDIDO{..}##` **sin** `articulos`: el sistema usa la venta en curso. Si trae
  `articulos`, esos mandan. Al crearse el Apartado, la venta en curso se borra. Descartar un resumen (pausa, escalar) NO la borra.
- Máximo 10 artículos distintos; cantidad 1–999; el artículo debe existir, estar habilitado, tener imagen, no ser interno y alcanzar el stock.
- «Venta en progreso» (excepción del tope diario, R11) = resumen vigente **o** al menos una línea en la venta en curso.
- Sin la tabla (migración sin correr) guardar un artículo falla y el bot pasa a una persona; solo importa con `whatsapp.bot.pedidos-habilitado=true`.
- **Caducidad (cambiada 2026-12-02):** la compra del bot (carrito y estado) vive **12 h** sin moverse. `VentasEnCursoCaducidadJob` corre cada hora y borra lo que lleva `whatsapp.bot.venta-en-curso-horas` (12) horas sin moverse, y `alRetomar` lo hace al instante cuando el cliente escribe. Si regresa antes de las 12 h (y pasaron 30 min o más), el sistema revalida su carrito (existe, habilitado, stock, foto) y recalcula los precios de campaña con la campaña de HOY. No libera stock porque nunca lo aparta.
- Pendiente: pantalla del administrador «Ventas en curso del bot».

**R25 — Campaña en el bot (2026-11-28).** Con una campaña vigente (`CampanaParaElBotPort` → casos de uso de `hexagonal/campana`, solo lectura) el contexto que recibe
el modelo incluye: cómo funciona, la meta, los juguetes con precio de venta → precio de campaña y **el avance de ESTE número de WhatsApp**.
- **Explicarla una vez**, antes de pedir artículos; decir para qué es el QR (llega al correo con el primer pedido; en la próxima compra se pasa para seguir sumando) y para qué es el correo.
- **El precio de campaña solo a quien ya cumplió la meta** (lo decide el sistema por el número, con `acumuladoDelCliente`; el modelo solo lo repite): entonces el juguete se muestra con el precio de venta tachado y el de campaña (`~$250~ *$200*`). Si no cumplió, solo el precio de venta. El cobro real lo decide `saveVentaDetalle` (R19): un cliente reconocido que cumplió recibe el precio de campaña aunque el resumen muestre el de catálogo.
- **Quién es el cliente:** se reconoce por el número desde el que escribe (Meta lo garantiza), nunca por un nombre. El bot nunca da el avance, el QR ni datos de otra persona; si piden consultar con otro teléfono o correo, pasa con una persona (`##HUMANO##`).
- **Aviso de privacidad:** antes del resumen se le pregunta si lo acepta («sí, acepto»); solo entonces la marca `##PEDIDO##` lleva `"aceptaPrivacidad":true`, el Apartado manda `campana.aceptaPrivacidad` y el servicio de ventas crea su QR y se lo manda por correo. Sin aceptar, el pedido se hace igual pero sin QR. El bot nunca manda código ni «recurrente manual».
- **Aviso de la campaña (2026-11-29):** el bloque se manda SIEMPRE que haya campaña vigente, **aunque el bot no tome pedidos** (`ContextoDeCampana`, nuevo parámetro
  `contextoDeCampana` del cerebro). En una **visita nueva** —el primer mensaje, o cuando el cliente vuelve tras **6 horas o más** sin escribir— el bot, después de saludar y
  contestar lo que preguntó, la menciona en UNA línea y pregunta si quiere que se la explique; solo si dice que sí la explica completa; si no, sigue normal. En el resto de
  los mensajes no la ofrece (solo si el cliente la menciona). Sin pedidos no habla de QR por correo ni de privacidad y manda a una persona para comprar.
- **«No hay campaña» ≠ «no sé» (2026-11-29):** si se consultó y de verdad no hay vigente, el modelo recibe `ContextoDeCampana.SIN_CAMPANA` (lo dice con amabilidad y no inventa); si la consulta FALLÓ (base caída, dominio de campañas no disponible) recibe `NO_SE_PUDO_CONSULTAR` y NO afirma nada (una persona se lo confirma, `##HUMANO##`). Antes, sin información, el modelo decía «no hay campañas» aunque la hubiera. «Vigente» = encendida (`activa`) y la fecha de hoy entre su inicio y su fin, ambos incluidos.

**R26 — Aviso en la aplicación: icono de sobre ✉️ (2026-11-29).** `GET /v1/whatsapp/pendientes` → `{cantidad, dentroDeHorario, mostrarIcono}`:
`cantidad` = conversaciones marcadas «requiere atención» (piden a una persona, llegaron al tope diario…), `dentroDeHorario` = el horario configurado del negocio
(el mismo que usa el bot; sin horario se trata como abierto; **el botón Abrir/Cerrar no cuenta**), `mostrarIcono` = `cantidad > 0 && dentroDeHorario`.
Fuera de horario NO hay icono: llega solo el correo. Dentro de horario hay correo **y** icono. Se protege como el resto de `GET /v1/whatsapp/**`: pantalla
`admin/whatsapp` (ROLE_ADMIN la tiene; otros roles desde Gestión de roles). El front lo consulta cada 15 s y el sonido es una preferencia de cada navegador.

**R27 — Fotos y código de barras (2026-11-29).** El bot SÍ manda fotos. El modelo solo escribe `##FOTO{"ref":N}##` (la «ref» del catálogo; hasta 3 por respuesta, sin repetir) y el
**sistema** (`FotosDeArticuloPort`/`FotosDeArticuloJpaAdapter`) valida que el artículo exista y se ofrezca (stock, habilitado, imagen), toma su primera imagen, arma la liga
pública `<app.public-base-url>/v1/imagenes/file/<id>` (ese GET es público; Meta la descarga) y la manda con el pie `FotoDeArticulo.pie()`: nombre, precio de la base y **código de barras**
(si lo tiene). Va con `EnvioConVentanaService.enviarImagen` (ventana de 24 h como todo mensaje libre) y queda en el historial. Un artículo que no se puede mandar simplemente se
omite; una foto que falla nunca tira la respuesta de texto. Para que el modelo sepa cuál es cada artículo, el catálogo de WhatsApp lleva **siempre** la `[ref N]` y el `[cód. barras: …]`
(antes solo con pedidos encendidos) y la regla común «nunca digas el código de barras» se reemplaza, solo en este canal, por «sí, el del artículo que le muestras y solo si está en el
catálogo». Las fotos que el bot MANDA son del catálogo y ya están registradas (no necesitan nada del limpiador de las 4 a.m.); las que el cliente MANDE (fase 4b) sí tendrán que darse de alta ahí.
Sin `app.public-base-url` HTTPS no se manda foto. **Pendiente:** fotos que manda el cliente.

**R28 — Descripción de la campaña, saludo y ventana (2026-11-30).** (1) La campaña tiene un campo **`descripcion`** (tabla `campana`, `migration_campana_descripcion.sql`; el dueño lo escribe en
Catálogo → Campañas, hasta 3000 letras). El bot lo dice **tal cual** y es lo ÚNICO que sabe de en qué consiste; sin descripción solo dice nombre, fechas, meta y juguetes con su precio. Nunca inventa
beneficios (REGLA DE ORO en `ContextoDeCampana`). (2) La campaña se anuncia en el **primer mensaje** o cuando el cliente **SALUDA** (`ContextoDeCampana.esSaludo`) y el bot no se la ha mencionado dentro de la
ventana; con una pregunta cualquiera NO se anuncia. (3) La ventana es `whatsapp.bot.campana-ventana-minutos` (`WHATSAPP_BOT_CAMPANA_VENTANA_MINUTOS`): **360 (6 h) en producción, 2 min en QA/dev** para poder probarlo.

**R12 — Horario de atención (2026-11-27).** Hay una persona disponible solo dentro del horario del negocio
(Sistema → Negocio y contactos: hora de apertura y de cierre, la de apertura cuenta y la de cierre no; mismo horario
todos los días; hora de México). Cuando el cliente pide una persona, manda un archivo que el bot no lee o el bot no
puede contestar: **dentro del horario** el bot avisa que lo atienden, se aparta (R10), la conversación queda marcada y
se avisa por correo (R13). **Fuera del horario** el bot NO se aparta ni promete que "en un momento" lo atienden: le dice
el horario y le ofrece seguir con el asistente o esperar; la conversación queda marcada para verla al abrir **y, desde 2026-11-28, también llega el correo** (una vez, la primera que lo pide: si ya estaba marcada no se repite). El correo tampoco depende de que el mensaje al cliente haya salido. Destino: `whatsapp.aviso-email` (`WHATSAPP_AVISO_EMAIL`; si no existe, `CHAT_ADMIN_EMAIL`).
**Horario con días (2026-11-27):** lunes a viernes tiene su horario y sábado/domingo puede tener otro (`hora_apertura_fin_semana` /
`hora_cierre_fin_semana` en `configuracion_negocio`, migración `migration_horario_fin_semana.sql`; vacíos = igual que entre semana).
El bot dice los días tal cual; «¿abierto ahora?» (`HorarioDeAtencion.abiertoEn(Instant)`) usa el horario del día.
**Ubicación (2026-11-27):** el bot dice SOLO dónde es (la dirección), nunca manda liga de mapa; si quiere ver la ubicación o
cómo llegar, lo manda a `{tienda}/login` (la aplicación la muestra).
**No inventa (2026-11-27):** si no sabe un dato (precio, existencia, medida, fecha, política, promoción) no lo supone:
dice que una persona se lo confirma y escribe `##HUMANO##`, dentro o fuera del horario (desde 2026-12-03 eso marca la conversación pero ya no aparta al bot: R43).
Si el negocio no tiene horario, se trata como abierto y el bot no da ninguna hora. El bot solo puede decir ese horario.
Fuera del horario, el modelo recibe «ahorita no hay nadie» y no debe escribir `##HUMANO##`; si aun así lo escribe y el cliente
insiste, el aviso del horario **no se repite**: se le confirma que lo atienden desde la apertura. Si el asistente falló (no
fue el cliente quien pidió una persona), el texto no pregunta «¿qué prefieres?». El horario se lee del negocio con caché de 1 min.
El «¡Hola!» y la presentación salen solo en el primer mensaje.

**R13 — Aviso por correo.** Cuando una conversación necesita a una persona dentro del horario, se manda un correo a
`chat.admin-email` (variable `CHAT_ADMIN_EMAIL`, el mismo del chat en vivo) con el cliente, el motivo y su último
mensaje. Si el correo falla, no pasa nada más: la conversación ya quedó marcada en la pantalla. Se manda en un hilo aparte (una cola de 50): un SMTP lento nunca retiene el procesamiento del mensaje.

**R14 — Solo se muestran artículos con imagen.** El catálogo que ve el bot de WhatsApp deja fuera los artículos sin
imagen (igual que la tienda en línea). Vive en `ChatbotWhatsappService.filtrarCatalogoDelCanal`; el gancho de
`ChatbotBase` devuelve la lista tal cual, así que los demás bots no cambian.

**R15 — Entregas, ubicación y privacidad en este canal.** El bot no habla por su cuenta de fines de semana ni da
fechas: pregunta en qué lugar se entrega; si es una zona de la lista, dice que una persona se pondrá en contacto para
acordar día y hora; si no, que ahí no se entrega y que puede recoger. La ubicación del local la da con los datos del negocio (R22; solo si no hay dirección ni mapa remite a la liga del
login de la tienda); el aviso de privacidad con la liga de `/privacidad`.

**R16 — El bot genera el Apartado: la IA propone, el sistema decide (fase 2, 2026-11-27).** Interruptor
`whatsapp.bot.pedidos-habilitado` (`WHATSAPP_BOT_PEDIDOS_HABILITADO`, **apagado por defecto**): apagado, el bot ni menciona los
pedidos y cualquier marca que escriba el modelo se borra antes de llegar al cliente. Encendido, el modelo, cuando ya tiene los
datos, termina su respuesta con `##PEDIDO{json}##` (artículos por su «ref», nombre, teléfono, correo, quién recibe, dirección,
lugar, observaciones, «ir pagando»). **El modelo nunca decide un precio, un total, el resumen ni la confirmación:** el sistema
lee la marca (`InterpreteDeMarcas`, Java puro, sin Jackson), valida los datos (`ValidadorDeSolicitud`), busca cada artículo en
la base y arma él mismo el **resumen** (`TextosDePedido`) con precios de la base. Ese resumen se guarda como borrador
(`BorradoresDePedidoPort`, en memoria, un borrador por conversación, caduca a los 30 min) **solo cuando el resumen de verdad
salió hacia el cliente** (el mensaje devuelto por `EnvioConVentanaService` quedó `ENVIADO`; si Meta lo rechazó o la ventana se
cerró no queda ningún borrador vivo y la conversación se marca) y con la **hora de envío**. El «sí» lo decide `Confirmacion` con
reglas fijas, no la IA: solo vale un sí limpio escrito **después** de que salió el resumen (el `enviadoEn` del mensaje del
cliente debe ser al menos 3 s posterior al envío; un «sí» o «ok» escrito antes, por ejemplo la respuesta a «¿este es tu
correo?», no cuenta: se le contesta «responde solo SÍ para confirmar» y el resumen sigue vivo; un «sí» nunca se pierde en silencio). Un texto con «?» (`ok?`, «¿ya está listo?») nunca confirma: se contesta
«responde solo SÍ» y el resumen sigue vivo. «sí pero en talla M» tampoco. El borrador se usa **una sola vez** al confirmarse o
al contestar otra cosa; se descarta también si el bot se pausa, si una persona toma la conversación («Tomar») o si contesta desde la pantalla (aunque el bot reanude después). Un «sí» que llega cuando ya no hay
resumen (venció o el servidor se reinició) y el último mensaje del bot era la pregunta «¿Confirmas tu pedido?» se contesta con un
texto fijo («tu resumen venció»): nunca se deja al modelo, que podría decir «quedó apartado». Si entre el resumen y el «sí» cambió
el precio de algo, no se crea nada ni se manda correo de error: se arma un resumen nuevo con los precios de hoy; si algo se agotó,
se dice sin números. Si el modelo escribe `##PEDIDO` y `##HUMANO##` juntos, gana la persona y el pedido se descarta; el JSON
debe empezar inmediatamente después de `##PEDIDO`. Si el servidor se reinicia a media conversación el borrador se pierde y el
cliente solo repite su «sí» (el bot vuelve a proponer); es un costo aceptado para no crear tablas ni migración.

**R17 — Qué se valida antes de proponer.** Todo en `PedidoPorWhatsappService.proponer`: artículo que existe en la base, **no**
de catálogo interno (flores), habilitado (él y su producto), **con imagen** y con stock para la cantidad pedida (si el mismo
artículo viene dos veces se suman); precio = el que cobra la tienda hoy (`Variantes.precioACobrar`, nunca el que diga la IA);
nombre ≥ 3 letras, teléfono de 10 dígitos (el de WhatsApp si el cliente confirmó usarlo, o el que dio; **sin teléfono no se
cierra el pedido** y se le explica por qué), correo con formato, nombre de quien recibe, dirección y **lugar de entrega: solo uno
del catálogo de zonas** (`lugares_entrega`, comparado sin acentos ni mayúsculas); si es otro: «ahí no llevamos» y se ofrece
recoger en el local con la lista real de zonas. Recoger en el local no pide dirección. Cualquier cantidad es válida mientras
haya stock (tope técnico 999 por línea solo contra cifras absurdas). Lo que falta se le pide con un texto fijo; el pedido no se
crea. Máximo **10 artículos distintos** por pedido (el resumen tiene que caber en un mensaje de WhatsApp con su pregunta de
confirmación y el aviso de privacidad; los nombres largos se recortan a 80 caracteres). Cantidades y ids de la marca: solo enteros
limpios (`"1 o 2"` o `"-7"` se rechazan). Si el número de WhatsApp no es de México (no se puede sacar un teléfono de 10 dígitos),
el modelo no debe proponerlo: se pide el teléfono una sola vez y, si falta otra vez, se pasa a una persona (sin bucle).
Datos previos: **solo** los de pedidos hechos desde ESE mismo número de WhatsApp (se reconocen por las observaciones
«Pedido hecho por WhatsApp +número»); el teléfono que alguien escribió en su propio pedido no cuenta, así el correo de A nunca se
le propone a V. El modelo los ve **enmascarados** (`a***@correo.com`, dirección solo el inicio) y, si el cliente confirma, escribe
`"usarDatosPrevios":true`: el sistema pone los reales. Si no hay datos de ese número, se piden desde cero. Lo que escribió el cliente
se limpia (sin saltos de línea ni caracteres de control, con tope de largo) antes de guardarse.

**R18 — El pedido se crea con el servicio real de ventas, nunca con un INSERT ni con un endpoint nuevo.**
`PedidosApartadoVentaAdapter` llama a `VentaServiceImpl.saveVentaDetalle` (el mismo de «Venta directa») con tipo `APARTADO`,
un cliente sin registro y el precio de la base; así el stock, la validación de precio, las reglas del Apartado, el caché y la
versión de las listas de pedidos los pone el código de siempre. No hay ninguna ruta HTTP nueva: nadie de afuera llega a ese
camino. El precio que se muestra en el resumen es el de la base (`precioACobrar`); **el cobro final puede ser menor** si el servicio aplica
una campaña vigente o un precio de grupo por cantidad («gana el más bajo»). Por eso el mensaje «¡Listo!», el ticket al cliente y el
correo al dueño se arman con las líneas y el total **REALES** que devuelve el servicio (`resp.getRenglones()`), nunca con las del
resumen. Todo (cliente + pedido) va en una sola transacción. Si el mismo teléfono ya tiene un cliente sin registro con el
mismo nombre y correo, se reutiliza; si no, se crea uno nuevo (con el correo **sin verificar**: se confirmó en la conversación,
no con un código). El «vendedor» que pide el servicio es la cuenta `whatsapp.bot.usuario-id` (`WHATSAPP_BOT_USUARIO_ID`); con 0
(por defecto) se usa la primera cuenta ROLE_ADMIN activa. Un Apartado no genera venta; solo se valida que la cuenta exista.

**R19 — Sin dinero (cambiado 2026-12-02, Fase B).** El bot nunca anota dinero. El pedido nace **Apartado**, o **Ir pagando** (`tipoPedido = FIADO`, con `entregado = false`
porque la entrega se acuerda después) si el cliente lo eligió; con Ir pagando el servicio de ventas NO aplica campaña. Antes todo nacía Apartado y la campaña se cobraba aunque el bot
la hubiera mostrado sin ella. Observaciones del pedido: «Pedido hecho por WhatsApp +<número>» (+ la nota del
cliente, + «Pedido Ir pagando: sin precio de campaña…» si aplica). El campo «link» del pedido (`url_facebook`) lleva la liga directa a su WhatsApp
(`https://wa.me/<número>`). El administrador abona a mano cuando ve la transferencia (reglas de pedidos, 2.1). Si se pasó el
tiempo y el artículo se agotó entre el resumen y el «sí», no se crea nada y se le dice al cliente («ya no está disponible en esa
cantidad»); eso no es un error del sistema y no manda correo.

**R20 — Correos y fallos.** Pedido creado: ticket al correo del cliente y correo al administrador (`chat.admin-email`) con la
venta; ninguno tira el pedido si falla. El ticket sale en otro hilo (R20c): el bot dice «te mandamos el ticket» cuando el correo quedó en la cola; si el SMTP falla después, solo queda en el log y la conversación se marca para que una persona lo revise. Si falla **algo del sistema** al
crear: no se crea nada, el bot le dice que una persona lo contactará, la conversación queda marcada y al administrador le llega
un correo con lo ocurrido y los datos que ya se tenían (sin tokens ni claves). Un fallo de la IA o una marca mal escrita no crea
nada: se le pide al cliente que repita sus datos.

**R20b — Tope de Apartados por número.** `whatsapp.bot.max-apartados-abiertos` (`WHATSAPP_BOT_MAX_APARTADOS_ABIERTOS`, **3 por defecto** (decisión del dueño, 2026-11-28; 0 = sin tope). Con un valor mayor a 0 se cuentan los Apartados
abiertos (no cancelados, no entregados) hechos por el bot desde ese número y, si ya llegó al tope, no se crea otro, se pasa a una
persona y se avisa por correo; se revisa al proponer y otra vez al confirmar.

**R20c — Los correos del pedido salen en otro hilo (el ticket «sale» cuando se encola)** (uno solo, cola corta, se descarta si se llena), igual que el aviso de R13: un SMTP
lento no retiene el candado del número. El ticket dice «te mandamos» cuando quedó en la cola. En el log no se escriben nombres.
El texto de fallo dice «te va a contactar muy pronto» solo si hay una persona en horario; fuera de horario da el horario.

**Límites conocidos de R17/R20b (decisiones del dueño ❓):** (1) el tope y los datos previos reconocen los pedidos por las
observaciones «Pedido hecho por WhatsApp +número»; **editar esas observaciones saca el pedido de esos conteos**. El estado se
compara sin distinguir mayúsculas. (2) Con un **número de WhatsApp reasignado** a otra persona, el nuevo dueño vería el correo y
la dirección de la anterior si usa `usarDatosPrevios`: al modelo solo llegan enmascarados y los datos reales aparecen únicamente
en el resumen que el cliente confirma, pero sigue siendo un riesgo de privacidad aceptado por ahora. (3) El tope de Apartados está
apagado (0) hasta que el dueño decida su valor (recomendado 3). Un correo con «*» (el enmascarado) nunca se acepta como real:
se pide de nuevo.

**R21 — Cancelar.** El bot **no** busca ni cancela pedidos y no da ninguna información de ellos (ni si existen, ni estado, ni
total). Si el cliente quiere cancelar, pide el número del pedido (el que le llegó en el correo del ticket), escribe
`##CANCELAR[número]##` y el sistema solo anota el número, avisa al administrador por correo y marca la conversación. No se
comprueba que el pedido sea de esa persona: lo revisa el administrador antes de cancelar.

**R22 — Datos del negocio, ubicación ≠ entregas y presentación (2026-11-27).** (a) El bot **lee** de Sistema → Negocio y
contactos la dirección, el punto del mapa (latitud/longitud), el horario y los links de WhatsApp, Facebook, Instagram y TikTok, y
los pone en el prompt en la sección «DATOS DEL NEGOCIO» (`ChatbotWhatsappService.seccionDatosDelNegocio`) con sus valores
exactos; la liga del mapa es `https://www.google.com/maps/search/?api=1&query=<lat>,<lng>` (solo con coordenadas válidas). Un dato
que no existe **no se menciona ni se inventa**; solo se listan las redes configuradas. Con dirección o mapa, el bot **nunca** dice
que no hay ubicación; sin ninguna de las dos no afirma ni niega un local: remite a `{{TIENDA}}/login`. La lectura es **solo de
lectura** (`InformacionDelNegocioPort` → `InformacionDelNegocioJpaAdapter`, un `findAll` ordenado, sin pasar por
`NegocioService.obtenerConfig()` que puede crear o borrar filas) y con caché de 1 min; a diferencia de `getEstado()`, las redes se
leen siempre, no solo con el negocio cerrado. Si la lectura falla, el bot sigue sin esos datos (remite al login). (b) **Ubicación
y entregas son dos preguntas distintas**: «¿dónde te ubicas / dónde están / cómo llego?» → ubicación del local (no se listan las
zonas de entrega); «¿entregan en X? / ¿hacen envíos?» → zonas de entrega. Las reglas y los ejemplos están en `REGLAS_WHATSAPP` y
en la sección de datos. (c) **La presentación vive en un solo lugar:** `PoliticaDeRespuestaWhatsapp.PRESENTACION`
(**decidido por el dueño el 2026-11-27: «Te atiende Jade, la asistente virtual de Novedades Jade 💖»**; debe seguir diciendo que es virtual, no
una persona). La usan `saludo(...)` (todas las respuestas del dominio y los textos de fuera de horario) y `PRIMER_MENSAJE`
(instrucción al modelo). Para cambiarla se edita **solo esa constante**. Opciones que propuso el dueño: «Soy la ayuda virtual de
Novedades Jade», «Soy Jade, la ayuda virtual de Novedades Jade», «Te atiende Jade, la asistente virtual de Novedades Jade».
(d) **Si los envíos fallan** (p. ej. error 190 de token vencido), `esPrimeraVez` se calcula con mensajes **ENVIADOS**, así que el
bot cree que es la primera vez y se vuelve a presentar en cada mensaje; se arregla el token, no esta lógica.

**R23 — El bot RETOMA al vencer la ventana (2026-11-28).** Un job (`WhatsappRetomarJob`, `@Scheduled` cada 60 s,
`whatsapp.bot.retomar-cada-ms`; se apaga con `whatsapp.bot.retomar-habilitado=false`) busca las conversaciones con pausa vencida
(`pausa_bot_desde` + 5 min ya pasó, no tomadas a mano) y, **en el pool y con el candado por número del webhook**
(`WhatsappProcesador`), llama `RecibirMensajeWhatsappService.retomarConversacion`: (1) apaga la pausa con un `UPDATE` atómico
condicionado a que siga vencida (`limpiarPausaVencida`): solo quien lo logra continúa, así dos corridas del job, dos pods o una
persona que renovó justo antes no producen doble respuesta ni pisan la ventana; (2) si el cliente tiene mensajes **sin
respuesta** (ENTRANTES posteriores al último saliente que sí salió) **y la ventana de 24 h sigue abierta**, el bot contesta **solo
el ÚLTIMO** por el mismo camino de un mensaje nuevo (`atenderConElBot`: abuso, horario, pedidos…) con **todo el historial** (los
anteriores sin responder y los de personas, marcados «(persona del negocio)»), no uno por uno; (3) apaga la marca «requiere
atención» antes de contestar (si el bot escala otra vez o el envío falla, se vuelve a encender sola). Casos: **escalado sin
respuesta y el cliente no escribió más** → solo se apaga la pausa (el bot ya le había contestado; no se vuelve a escalar ni a
mandar correo cada 5 min) y la marca sigue para una persona; **ventana de 24 h cerrada** → no se contesta ni se deja pendiente, solo
se apaga la pausa (queda para una persona); **conversación sin pausa previa** → el job ni la ve; **pausa vencida pero llega un
mensaje antes de que corra el job** → `recibir` contesta de inmediato y apaga la marca vieja, así el job no repite. **Fallos de envío (sin bucle):** si el aviso de escalado NO salió (Meta lo rechazó, ventana…), el bot no se aparta ni se manda correo
(solo queda la marca); y al retomar, si ya hay un mensaje del bot (en cualquier estado) después del pendiente, no se contesta de
nuevo: solo se apaga la pausa. La marca «requiere atención» se apaga únicamente si el bot de verdad mandó algo; si no contestó
(bloqueo, límite por hora) se restaura. El job toma máximo 20 conversaciones por vuelta y no re-encola una que ya espera en la
cola; el mensaje que se contesta no se repite en el historial que ve la IA. Un reenvío de
Meta no duplica (R7: no se vuelve a guardar el mensaje). Si el bot falla a media respuesta, la pausa ya está apagada y no se
reintenta (mismo criterio que un mensaje nuevo; la conversación queda marcada). Sin migración: usa `pausa_bot_desde` que ya existe.

**R29 — Datos del pedido por WhatsApp: el mismo formulario de «Venta directa» (decisión del dueño, 2026-12-01).** El pedido del bot pide
**los mismos datos que la pantalla Tienda → Venta directa**, no más (captura: `docs/venta-directa-datos-de-entrega.webp`). Reglas:
- **Obligatorios:** artículo(s) con cantidad (de 1 a 999 y que alcance el stock), **nombre** del cliente, **un solo teléfono de 10 dígitos**,
  **correo obligatorio** con formato válido, **nombre de quien recibe** (se pregunta siempre: «¿es el mismo nombre o es otra persona?») y
  **lugar de entrega, elegido SOLO del catálogo** (Sistema → lugares de entrega; el mismo `select` «Lugar de entrega» de Venta directa).
- **Sin dirección abierta:** el cliente NO escribe una dirección ni «llévalo a tal parte». El bot enumera las zonas del catálogo, dice que en
  esos lugares se entrega y que **un administrador se comunica para acordar la hora de entrega** en la zona elegida. Nunca promete «hoy» ni «ahorita».
- **Aviso:** al crearse el pedido salen los correos de siempre (ticket al cliente y aviso al administrador, R20).
- **«Link de Facebook» de Venta directa = el link de WhatsApp del cliente:** en pedidos del bot el origen ya se sabe, no se pregunta; el link es el
  del número que escribe (`Telefonos.ligaDeWhatsapp`, el que ya va en `urlWhatsapp` del borrador).
- **Fecha de entrega y observaciones:** la fecha no la elige el bot (la acuerda el administrador); las observaciones son opcionales.
- **Cada dato se valida en cuanto el cliente lo da** (cantidad y stock, teléfono, correo): si no vale, el sistema contesta con el motivo exacto y la IA no
  puede decir «anotado» ni pedir «¿es correcto?» sobre un dato inválido. El aviso de privacidad se pide UNA sola vez, al final.
- **Forma de pago:** el bot no cobra ni pide forma de pago. El pedido nace **Apartado** (también con «ir pagando», con una nota para el dueño) y
  el administrador acuerda el pago por contacto (solo efectivo o transferencia). Con «Ir pagando» no entra el precio de campaña (regla de Venta directa).
Estado: **construido en parte (2026-12-01)**: sin dirección abierta (solo el lugar del catálogo), quién recibe siempre se pregunta, correo/teléfono/cantidad con motivo exacto (`TextosDePedido.faltan(faltas, solicitud)`), la IA escribe `##ARTICULO##` con la cantidad que dijo para que el sistema valide el stock. Falta: ver `PLAN_WHATSAPP_BOT.md`, «Avance».

**R30 — Forma de pago y datos del cliente en el bot (decisión del dueño, 2026-12-01; captura: `docs/venta-directa-registrar-cliente-campana.webp`).**
- **Formas de pago por WhatsApp: solo Apartado e Ir pagando.** El bot NO ofrece Contado ni efectivo: por la API el cliente no puede pagar en el momento. El bot **explica
  las dos opciones** (Apartado: sin dinero por adelantado; Ir pagando: da un enganche o va abonando) y el cliente elige cuál quiere. El pago real lo acuerda el administrador.
- **Venta directa se comporta igual en las tres formas de pago:** el aviso «¿Registrar los datos del cliente?» sale al cobrar sin cliente con campaña vigente, sea Contado,
  Apartado o Ir pagando (`VentaDirectaComponent.cobrar`, no depende del tipo de pedido). Lo que cambia es el precio: **con Ir pagando nunca se aplica el precio de campaña**
  (aviso «con Ir pagando no entra el descuento»). Por eso el bot, si el cliente elige Ir pagando, le avisa que ese pedido no lleva precio de campaña.
- **Datos del cliente (los de «Cliente sin registro»), en este orden:**
  - **Obligatorios, se piden primero:** nombre, correo, teléfono (10 dígitos) y **aceptar el aviso de privacidad**.
  - **Opcionales, se preguntan al FINAL** («¿quieres darnos también tu segundo nombre y tus apellidos?»): segundo nombre, apellido paterno y apellido materno. Si dice que sí, se
    llenan; si dice que no, no se insiste.
  - **No se piden ni se mencionan** otros datos personales del formulario de la pantalla: el bot no los pregunta (decisión del dueño).
- El correo NO se verifica con código por WhatsApp (decisión del 2026-11-27); el QR sale al correo que dé.
- Orden de la conversación: artículos → datos obligatorios → entrega (zona del catálogo) → forma de pago → opcionales → resumen y «sí» → aviso de privacidad una sola vez.
Estado: **decidido y documentado; pendiente de construir.**
**Cambio 2026-12-01 (R35):** el nombre, el segundo nombre, los apellidos y quién recibe ya NO se piden al final ni los pide la IA: los pregunta el sistema
con pasos fijos justo después del «sí» al carrito (ver R35). Después siguen lugar, forma de apartado, teléfono, correo, nota y privacidad.


**R31 — Modo de prueba: el bot solo atiende al número de prueba (decisión del dueño, 2026-12-01).** Este WhatsApp todavía es de prueba. Mientras dure:
- El bot **solo contesta con IA** (y toma pedidos) a los números de una **lista de números de prueba** (variable de entorno, por ejemplo `WHATSAPP_BOT_NUMEROS_DE_PRUEBA`, 10 dígitos
  separados por coma; **vacía = sin restricción**, que es como queda en producción).
- **Cualquier otro número recibe solo un saludo** (una vez por conversación, sin IA, sin catálogo, sin pedidos ni campaña) y **llega un correo al correo registrado en la aplicación**
  (`whatsapp.aviso-email`) con el número y el mensaje, para que el dueño le conteste a mano. El mensaje se guarda en la pantalla de WhatsApp como siempre.
- No cuenta para el tope de 20 mensajes del bot, porque el bot no contesta. Dentro de horario también puede salir el sobre ✉️ (R26).
Estado: **construido (2026-12-01)**: `RecibirMensajeWhatsappService.atiendeElBot` / `soloSaludarYAvisar`, propiedad `whatsapp.bot.numeros-de-prueba` (`WHATSAPP_BOT_NUMEROS_DE_PRUEBA`).

**R32 — El carrito lo dirige el SISTEMA, no la IA (decisión del dueño, 2026-12-01).** La IA ignoraba las instrucciones del carrito (decía «apartamos», pedía los datos sin guardar el artículo ni preguntar «¿algo más?»), así que estos pasos se resuelven con reglas fijas ANTES de llamar a la IA (`PedidoPorWhatsappService.alRecibirCodigoDeBarras`, `LecturaDeCompra`):
- El cliente escribe un **código de barras** (con o sin el «#» final) y, si trae cantidad («quiero 1 de este 8151…», «dos del LCC-236», «mil piezas»), el sistema lo agrega de una vez (validando existencia, stock y tope) y contesta lo que lleva, el total y «¿quieres algo más?». Sin cantidad pregunta «¿Cuántas piezas quieres?» una vez; con un número lo agrega y con «sí»/«ok» sin número toma 1.
- Un código ambiguo (el producto tiene varias tallas o colores a la venta) o que no existe lo deja a la IA.
- **«Es todo», «nada más», «no, gracias»** (solos) con artículos guardados: el sistema muestra el carrito (nombre, cantidad, precio, código y total) y pregunta si está seguro. Nunca se da por hecho que no quiere más.
- Lo que no es un código ni un fin de compra sigue en la IA (con las fases del contexto `FASE: ELEGIR ARTÍCULOS / DATOS`).

**R33 — Último candado: lo que no se ofrece no se le muestra al cliente (2026-12-01).** Después de que la IA redacta, el sistema revisa cada línea de su respuesta; si trae el código de barras de un artículo que hoy NO se ofrece (sin foto, sin stock o deshabilitado) la línea se quita (`LecturaDeCompra.sinLineasDeLoQueNoSeOfrece`, `PedidoPorWhatsappService.quitarLoQueNoSeOfrece`). Motivo: la IA repetía de memoria (historial de la conversación) un artículo que ya no está en el catálogo (caso «carro spray», sin imagen). Si la respuesta se queda vacía se pide al cliente que lo repita. El catálogo, la lista de la campaña y la búsqueda por código ya usaban el mismo filtro de la tienda.

**R34 — Orden de la búsqueda y de la compra (2026-12-01, pedido del dueño).**
1. **Qué busca el cliente.** No existe un dato «niño/niña» en los productos. Lo que pide («carros para niño») se busca en el nombre, la descripción y la categoría de lo que SÍ se ofrece (filtro de la tienda). Si un producto está dentro de la categoría Juguetes, es correcto que salga aunque no sea un juguete de verdad. Para que «carro de niño» encuentre algo, el artículo lo debe decir en su nombre o descripción (ej. «hot wheels» sin la palabra «carro» no sale). Si no hay nada: «De momento no contamos con eso…», sin afirmar nada.
2. **Pidió uno por nombre o código** («quiero el carro X», «quiero 1 con este 8151…», «quiero 1 bolsa tote bag»): el sistema (no la IA) identifica el artículo (`LecturaDeCompra.codigoDeLoMostrado` lee los renglones que el bot acaba de mostrar; solo si dijo «quiero/dame/me llevo…», preguntar un precio no agrega nada) y confirma cuál es.
3. **Si dijo la cantidad** («1», «2», «uno», «dos»): NO se vuelve a preguntar; se muestra el artículo con precio, cantidad y el cálculo (total).
4. **Si no dijo la cantidad:** «¿Cuántas piezas quieres?» (un «sí» = 1).
5. **Después** siempre: «¿Quieres algo más?». Si dice que sí, se le pregunta qué más busca; si dice que no («es todo»), se muestra el carrito y sigue el flujo de datos. Nunca se piden datos mientras el carrito esté vacío ni antes de preguntar si quiere algo más.
6. **Nunca se da por hecho** que no quiere más cosas, que el que recibe es el cliente, ni un nombre que no dio en esta compra (ni el del perfil de WhatsApp ni el de un pedido anterior sin preguntarle).

Construido (2026-12-01, segundo arreglo; el primero, `9a7122f7`, no bastó en QA):
- **Causa del fallo «quiero 1 bolsa tote bag de favor»:** el sistema sí sacaba el código del renglón mostrado, pero (a) si el código de barras lo comparten
  **varias opciones a la venta** (el mismo producto en varios colores o tallas) `CatalogoParaPedidoJpaAdapter.porCodigoDeBarras` lo daba por
  «ambiguo» y devolvía vacío, y la conversación caía en la IA; (b) el renglón solo se reconocía con el formato exacto `*NOMBRE* (código de barras: X)`
  (con «Código» en mayúscula, sin negritas, «cód. barras», el pie de una foto, el «Encontré:» o el carrito del sistema, o un espacio invisible, no se
  reconocía) y solo si el cliente escribía el nombre COMPLETO; (c) ya en la IA, nada impedía que pidiera los datos con el carrito vacío.
- **Varias opciones con el mismo código:** el sistema las enumera («1) BOLSA TOTE BAG rosa — $300…») y pregunta cuál; guarda la cantidad que ya dijo.
  Acepta «2», «la 2», «la segunda», «la rosa»/«la negra». Si el cliente ya nombró el color/talla, no pregunta. Si todas se ven igual (mismo nombre y precio)
  toma la de más piezas. (`CatalogoParaPedidoPort.opcionesPorCodigoDeBarras`, `PedidoPorWhatsappService.alRecibirCodigoDeBarras`, `LecturaDeCompra.eleccion`.)
- **Lectura de lo mostrado** (`LecturaDeCompra.articulosMostrados` / `codigoDeLoMostrado`): todos los formatos de arriba; cuenta si todas las palabras
  del nombre mostrado están en lo que escribió, o si lo que escribió (sin «quiero», «de favor», la cantidad…) son palabras de un solo artículo mostrado
  («quiero 1 tote bag»). Dos artículos distintos que empatan → no se adivina.
- **Candado de respaldo** (`RecibirMensajeWhatsappService.candadoDeDatosSinArticulos`, `LecturaDeCompra.pideDatosDelPedido`): si la IA pregunta quién
  recibe, el lugar, el nombre, correo, teléfono, forma de apartado o aviso de privacidad (o dice «ya tengo tu nombre») y la venta en curso está VACÍA y
  no hay resumen esperando, su respuesta NO sale. Si el cliente dijo «quiero…» y se sabe cuál artículo (lo mostrado, o el ÚNICO que la IA nombró en esa
  respuesta) el sistema lo agrega por el camino normal (cantidad, «¿algo más?»); si no, contesta `TextosDePedido.primeroElArticulo()`. Solo revisa
  PREGUNTAS: una respuesta que solo dice en qué lugares entregamos sí sale. Como el texto de la IA no se manda, el «¿algo más?» no se duplica.

**R34-b (2026-12-01, pedido del dueño): SIEMPRE se confirma el artículo antes de agregarlo.** El sistema muestra «¿Es este el que quieres?» con nombre, precio y código de barras (nunca el ID) (y, si ya dijo cuántas piezas, el cálculo cantidad × precio = total, sin volver a preguntar la cantidad). «Sí» lo agrega y pregunta «¿Quieres algo más?»; «no» pregunta cuál quiere entonces. Si un mismo código de barras tiene varios artículos a la venta (distinto color/talla, o hasta repetidos por error), se muestran 3 numeradas 1, 2, 3… (el ID real del artículo NUNCA se le dice al cliente: es fácil de adivinar; el sistema lo guarda internamente) y el cliente elige por número o color/talla; después se confirma ese. Si el artículo no se puede vender (sin foto, sin stock…) solo se dice «De momento no contamos con este producto», sin explicar el motivo. Código: `PedidoPorWhatsappService.conArticuloElegido` / `confirmacionPendiente`, `TextosDePedido.confirmaArticulo` / `cualOpcion`, `LecturaDeCompra.eleccionPorId` / `esNegacion`.

**R35 — La identidad (quién hace el pedido y quién lo recibe) la pregunta el SISTEMA con pasos fijos, no la IA (decisión del dueño, 2026-12-01).**
Motivo: por prompt la IA se saltaba pasos o repetía preguntas (el cliente dio «Abel Tiburcio Felipe» como quien recibe y al final se le volvió a pedir
segundo nombre y apellidos). Ahora es una máquina de estados por cliente (`PreguntasDeIdentidad`, Java puro; estado en `IdentidadDelPedido`, pasos en
`PasoDeIdentidad`; textos en `TextosDePedido`, sección R35) que corre ANTES de la IA (`PedidoPorWhatsappService.alDarSuIdentidad`, llamado desde
`RecibirMensajeWhatsappService.atenderConElBot` después de las fotos y antes del código de barras).
- **Cuándo arranca:** solo con artículos en la venta en curso, con el carrito ya mostrado (`##CARRITO##` / «es todo») y con el «sí» del cliente a ese
  carrito, sin otra pregunta del sistema pendiente («¿es este?», «¿cuál opción?», «¿cuántas piezas?», resumen). Respeta R34: sin artículos o sin carrito
  aceptado nunca se pide identidad.
- **Pasos (estados) y transiciones:**
  1. `MISMO_QUE_RECIBE` «¿Tú haces el pedido y tú mismo lo recibes?» — sí («sí», «soy yo», «yo lo recibo») → paso 3, y quien recibe = el nombre completo
     de quien pide al terminar; no («no», «otra persona», «lo recibe…») → paso 2 (si ya dijo el nombre, «no, lo recibe María López», se toma).
  2. `NOMBRE_DE_QUIEN_RECIBE` «¿Cómo se llama la persona que lo recibe?» — UN texto libre (`recibe` → «Nombre de quien recibe», `nombreReceptor`); no se parte.
  3. `NOMBRE` «¿Cuál es tu nombre? Solo tu primer nombre…» (`nombre` → `nombrePersona`).
     - Una palabra → paso 4. **Varias palabras → NO se adivina cómo partirlas:** se guarda TODO lo que escribió en `nombre` y se pregunta
       `NOMBRE_TRAE_APELLIDOS` «Anoté «X» ¿Ahí ya vienen tus apellidos?»: sí → TERMINA (no se pregunta nada más); no → lo que escribió son sus nombres
       (no se pregunta segundo nombre) → paso 6.
  4. `TIENE_SEGUNDO_NOMBRE` «¿Tienes segundo nombre?» — no → paso 6; sí → paso 5 (si ya lo trae, «sí, Tiburcio», o lo escribe directo, se toma).
  5. `SEGUNDO_NOMBRE` «¿Cuál es tu segundo nombre?» (`segundoNombre`).
  6. `QUIERE_APELLIDOS` «¿Quieres darnos tus apellidos? Es opcional» — no → TERMINA (apellidos vacíos, no se vuelven a pedir); sí → paso 7 (una sola palabra
     escrita directo = paterno; dos o más se pregunta el paterno por separado, sin adivinar).
  7. `APELLIDO_PATERNO` (`apellidoPaterno` → `apeidoPaterno`) y 8. `APELLIDO_MATERNO` (`apellidoMaterno` → `apeidoMaterno`); «no tengo» = vacío.
- **Al terminar** el sistema confirma «¡Gracias! 💖 Anoté: • Pedido a nombre de: … • Lo recibe: …» y pregunta el lugar de entrega con las zonas reales del
  catálogo (así la conversación no se queda parada). Desde ahí sigue la IA: lugar, forma de apartado, teléfono, correo, nota y privacidad al final. La IA recibe
  «DATOS YA CONFIRMADOS POR EL SISTEMA» y la orden de no pedirlos.
- **Validación de cada nombre:** solo letras (con acentos), espacios, guion y apóstrofo; 1 a 60 caracteres; máximo 6 palabras; nombre y quien recibe con al menos
  2 letras (`ValidadorDeSolicitud` bajó de 3 a 2 letras por eso: «Bo», «Al»); se rechazan palabras que no son de un nombre («quiero», «foto», «mi», «mamá»…);
  «De la Cruz», «José-María», «O’Neil» valen; «abel» se guarda «Abel». Se quitan «me llamo», «soy», «se llama», emojis y el punto final. Si no vale: «Perdón,
  no pude anotarlo así 🙈 Escríbelo solo con letras…» + la misma pregunta.
- **Respuestas inesperadas:** una pregunta («¿para qué?») → «Con gusto te ayudo con eso en cuanto terminemos de anotar tu nombre» + la misma pregunta; «espera»
  → «Claro, aquí te espero» + la misma pregunta; un sí/no que no se entiende → «Perdón, no te entendí» + la misma pregunta. **Se suelta la máquina** (queda
  en pausa, conserva lo dado, el mensaje lo atiende el flujo normal) con: quitar/eliminar/borrar, vaciar, cancelar, agregar/cambiar/«quiero otro…», un código
  de barras (4+ dígitos) o pedir una persona. Retoma con el siguiente «sí» al carrito, en la primera pregunta que falte (nunca repite lo ya dado). «Me equivoqué
  en el nombre» empieza la identidad desde cero.
- **El sistema manda en la marca:** en `proponer`, con la identidad completa, `nombre`, `segundoNombre`, `apellidoPaterno`, `apellidoMaterno` y `recibe` se
  sobrescriben con los del sistema (`SolicitudDePedido.conIdentidad`): la IA no los puede cambiar ni borrar. Si la IA manda `##PEDIDO##` sin la identidad
  completa: venta vacía → «primero elegimos tus artículos»; sin carrito mostrado → se muestra el carrito; con carrito → arranca/retoma la identidad. Nunca sale
  un resumen sin identidad. El resumen muestra «A nombre de:» con el nombre completo (antes decía «Contacto:», que se confundía con el teléfono).
- **Candado sobre la IA:** si la IA pregunta un nombre, apellidos o quién recibe (oraciones con «?»), esa oración se quita (`PreguntasDeIdentidad.sinPreguntasDeIdentidad`);
  si no queda nada, sale «Tu nombre y quién lo recibe ya quedaron anotados 💖 ¿Seguimos con lo que falta de tu pedido?». La IA ya no ve el nombre de un pedido
  anterior (solo el correo enmascarado).
- **Dónde vive el estado:** en memoria, por cliente (como `carritoMostrado`). Se borra con `##VACIAR##`, al crear el Apartado y a las **12 h** sin moverse
  (`IdentidadDelPedido.VIGENCIA`); si una persona toma la conversación o el bot se pausa queda en pausa. Un reinicio del servidor lo pierde: el cliente vuelve a
  ver su carrito y se le pregunta de nuevo (costo aceptado, igual que el borrador; sin tabla ni migración).
- **Pendiente:** ofrecer la identidad de un pedido anterior («¿Sigues siendo Abel Tiburcio Felipe?»). No se hizo porque `DatosConocidosPort` solo trae nombre,
  correo y dirección (no segundo nombre ni apellidos) y el número de WhatsApp puede estar reasignado (riesgo de privacidad, R17-límite 2). Tampoco se actualizan
  los apellidos de un cliente sin registro que se reutiliza (`PedidosApartadoVentaAdapter.clienteDelPedido` lo reconoce por teléfono, correo y nombre).

## Capas

```
dominio/          Java puro (sin Spring): VentanaDe24Horas, PoliticaDeEnvio, PoliticaDeRespuestaWhatsapp,
                  modelos, puertos · fase 2: InterpreteDeMarcas, ValidadorDeSolicitud, Confirmacion, TextosDePedido
aplicacion/       EnvioConVentanaService (único camino de salida) · RecibirMensajeWhatsappService (webhook) ·
                  AdministrarConversacionesService (pantalla) · PedidoPorWhatsappService (fase 2: el Apartado)
infraestructura/
  entrada/rest    WhatsappWebhookController (/v1/whatsapp/webhook, público con firma)
                  WhatsappConversacionesController (/v1/whatsapp/..., pantalla admin/whatsapp)
  salida/         persistencia (JPA) · meta (WhatsappCloudClient) · chatbot · abuso · correo · negocio ·
                  pedido (fase 2: catálogo, lugares, borradores en memoria, crear el Apartado con VentaServiceImpl, correos)
  config          WhatsappBeans
```

Las entidades JPA (`WhatsappClienteEntidad`, `WhatsappMensajeEntidad`) y sus repositorios están en
`mis/productos/entity` y `mis/productos/repository` porque el escaneo de JPA solo cubre ese paquete.
Todas las fechas se guardan **en UTC**; la API las entrega en ISO-8601 con «Z».

## Casos que ya se sabe que pasan

- **El número del cliente se contesta tal como llegó.** En México, Meta ha mandado el número con y sin el «1»
  después del 52; se responde al mismo valor que trajo el webhook (`from`), sin normalizarlo.
- **Un aviso `statuses` de un mensaje que no es nuestro** (o de otro número) se ignora.
- **Reacciones y avisos del sistema** no se contestan.
- **Respuesta a un botón de plantilla o a una lista** se lee como si el cliente la hubiera escrito.

## Pendiente (fases siguientes)

- Fotos del catálogo con pie y botón «Ver en la tienda» (hoy el bot solo manda texto y el enlace de la tienda).
- Mostrar en la pantalla las fotos y audios que manda el cliente.
- Aviso por correo al administrador cuando una conversación necesita a una persona (hoy solo la marca).
- «BAJA»: que un cliente pida no recibir más plantillas de promoción (requisito de las plantillas de marketing).

### R36 — El stock del carrito se revisa en cada paso (2026-12-02)
`PedidoPorWhatsappService.depurarCarrito`: antes de mostrar el carrito, de aceptar el «sí» al carrito (identidad), de armar el resumen
(`proponer`), de preguntar «¿algo más?» y de crear el Apartado (`crear`), cada línea de la venta en curso se compara con la base.
Sin stock, deshabilitado o inexistente → se quita del carrito; con menos piezas que las pedidas → se ajusta a las que hay. Se avisa
al cliente (`TextosDePedido.carritoSinStock`), el carrito deja de estar «mostrado» y el resumen pendiente se descarta: debe ver su
carrito y aceptarlo de nuevo. Si pasa entre el resumen y el «sí», NO se crea el pedido ("Todavía no hice tu pedido").

### R37 — El estado de la compra se guarda en la base (Fase A, 2026-12-02)
Carrito ya mostrado, identidad (R35), forma de pago elegida, confirmación «¿es este?», elección entre opciones, cantidad pendiente, intentos de
teléfono y el borrador del resumen viven en `whatsapp_estado_compra` (una fila por conversación y clave, valor JSON; `EstadoDeCompraPort`,
`EstadoDeCompraJdbcAdapter`), ya no en mapas en memoria: un deploy a mitad de una compra no los pierde. Migración `migration_whatsapp_estado_compra.sql`
(solo QA primero). Si la tabla falta, el bot no se cae: loguea y actúa como si no hubiera estado. El barrido de las 4:15 a. m. borra lo que lleva más de 2 días sin moverse.
La vigencia del resumen (30 min) y de la identidad (12 h) se siguen revisando al leer. Reemplaza lo dicho en R35 sobre «un reinicio lo pierde».

### R38 — Precio y meta de campaña: se calcula al aceptar el carrito (Fase B, 2026-12-02, decisión del dueño)
- **Armando el carrito = todo precio de venta** (el precio establecido del artículo, en un solo precio; ver R42). No se consulta la campaña ni se muestra ningún aviso («al cumplir tu meta…» ya no existe).
- **La meta se calcula cuando el cliente acepta su carrito** («es todo» → `resumenDelCarritoSinRevisar`): cuenta lo **ya pagado + este carrito** (los artículos de la campaña no
  cuentan para calificarse a sí mismos; el carrito sí cuenta aunque lo que haga pasar la meta no sea un juguete). Misma regla que el servicio de ventas, que desde hoy también cuenta el
  carrito en **Apartado** (antes solo en Contado). Resultado guardado en `whatsapp_estado_compra` (clave `preciosCampana`): no se consulta en cada mensaje (ya no gasta el límite de intentos de campaña).
- **Si cumplió:** los artículos de la campaña salen `~venta~ *campaña*` en carrito, resumen, mensaje final y ticket, y el total suma la campaña. Si el carrito cambia (agrega, quita, vacía) se borra
  el cálculo y vuelve a «armando».
- **Ir pagando = nunca campaña** (ni tachado en ningún lado). Al elegir (o salir de) Ir pagando, si cumplió la meta y lleva juguetes de la campaña, el sistema avisa, descarta el resumen y muestra
  lo que lleva con los precios de ahora (`TextosDePedido.cambioDeFormaDePago`). El pedido se crea como Ir pagando (R19).
- La lista de juguetes de la campaña («ver descuentos») muestra precio de venta; tachado solo si ya cumplió con su carrito (`PedidoPorWhatsappCasoUso.cumplioLaMetaConSuCarrito`).
- Pendiente (Fase D): que el cliente pregunte «¿ya cumplí la meta?» (solo sí/no) y calcule en ese momento; acumulado y faltante en correo/ticket.

### R39 — Los datos del pedido los pregunta el SISTEMA con pasos fijos (Fase C, 2026-12-02)
Después de la identidad (R35) y del «sí» al carrito, una segunda máquina de estados (`PreguntasDeDatos`, Java puro; estado en `DatosDelPedido`, pasos en `PasoDeDatos`, textos en
`TextosDePedido`; se guarda en `whatsapp_estado_compra`, clave `datos`) pregunta, en este orden: **1) lugar** (lista numerada del catálogo; «recoger en el local» al final; acepta el
número o el nombre), **2) forma de pago** (1 Apartado / 2 Ir pagando), **3) teléfono** («sí» = este WhatsApp, o 10 dígitos), **4) correo** (se escribe y se confirma «¿está bien?»),
**5) nota** (opcional, «no» = sin nota) y **6) aviso de privacidad** (sí). Con todo completo **el sistema arma el resumen** (`armarResumen` → `proponer`) y guarda su borrador al enviarlo;
el «sí» lo atiende `alResponder` como siempre. La IA ya no pide ni escribe nada de esto: su contexto lo dice, `sinPreguntasDeDatos` quita sus preguntas de datos y
`reemplazarCarritoDeLaIa` cambia cualquier carrito/resumen que escriba por el del sistema cuando el cliente ya vio su carrito.
- **Cambiar algo en cualquier momento:** «quiero cambiar la forma de pago / el lugar / el teléfono / el correo / la nota» (`PreguntasDeDatos.quiereCambiar`; también «me equivoqué en el correo»,
  «mejor ir pagando», «quiero agregar una nota») → el sistema descarta el resumen, vuelve a preguntar ESE dato y al terminar arma el resumen de nuevo. El nombre y quién recibe se corrigen con
  la máquina de identidad (descarta el resumen y, al terminar, regresa al resumen). «Quita la bolsa roja» (o su código) lo quita el sistema si reconoce UN solo artículo del carrito
  (`alQuitarArticulo`); el cliente vuelve a ver su carrito y, con su «sí», se retoman los datos que falten.
- **Un «no» al resumen** ya no lo borra: pregunta qué quiere cambiar (`queQuiereCambiar`). Lo que no es «sí» (preguntas, otro tema) tampoco lo borra; se descarta solo al confirmar, al
  cambiar un dato, al cambiar el carrito o a los 30 min. Por eso «tu resumen ya venció» solo sale cuando de verdad venció.
- **Forma de pago y campaña (B4):** al elegir/cambiar entre Apartado e Ir pagando con la meta cumplida y juguetes de campaña en el carrito, el sistema avisa antes de la siguiente pregunta.
- **Se suelta la máquina** (queda en pausa, conserva lo dado) con: quitar/agregar/vaciar/cancelar/«cambiar» sin decir qué dato, un código de barras (8+ dígitos; en el teléfono, 10 dígitos son la respuesta)
  o pedir a una persona. Una pregunta fuera de lugar se contesta «con gusto te ayudo en cuanto terminemos» y se repite la pregunta; una respuesta que sirve como dato (aunque lleve «?») se toma.
- **Validación antes de vender:** cada mensaje de esta fase pasa por `depurarCarrito` (R36) y `proponer` revalida existencia, habilitado, imagen, stock y precio contra la base.
- Pendiente: ofrecer los datos de un pedido anterior del mismo número (Fase F).

### R40 — «¿Ya cumplí la meta?» solo sí/no; el avance va en el correo, el ticket y el pedido (Fase D, 2026-12-02)
- **En el chat nunca hay montos.** Si el cliente pregunta «¿ya cumplí la meta?», «¿ya tengo el descuento?» o «¿cuánto llevo / me falta?», contesta el SISTEMA (`PedidoPorWhatsappService.alPreguntarPorSuMeta`,
  antes de la identidad y los datos, en cualquier paso): «Sí, ya cumpliste…» o «Todavía no…», más la aclaración de que el detalle le llega a su correo. La IA ya NO recibe el avance del cliente
  (`ContextoDeCampana.bloque` sin avance: no da cifras, no calcula ni escribe precios de campaña).
- **Preguntar es uno de los dos momentos en que se calcula la meta** (el otro es aceptar «es todo»): cuenta lo ya pagado + su carrito de ese momento, queda guardada (`preciosCampana`, `metaConsultada`)
  y desde ahí los precios de campaña se le muestran tachados. Si el carrito cambia, se borra y vuelve a precio de venta hasta que pregunte o acepte otra vez. Sin campaña vigente no contesta el sistema: responde la IA («no hay campaña»).
- **Correo/ticket y pedido:** el borrador lleva `AvanceEnCampana` (ya pagado, meta, lo que le falta y si con este pedido ya cumple). El ticket al cliente muestra «Llevas $X pagado de la meta de $Y (te faltan $Z). Con este pedido ya cumples / todavía no cumples»
  y las observaciones del pedido (que ve el administrador, también en su correo) llevan «Campaña: lleva… (le faltan…); con este pedido…». Con Ir pagando no hay bloque de campaña. El mensaje final del chat sigue sin montos.
- «Pagado» = contado y abonos entre las fechas de la campaña (un Apartado suma hasta que se paga), igual que el servicio de ventas.

### R41 — Búsqueda por nombre con errores de dedo, «quiero hablar con una persona» y catálogo que no falla abierto (Fase E, 2026-12-02)
- **Nombre con errores de dedo:** «quiero 2 hotweels» / «dame un hot weels» / «tote bagg» los resuelve el SISTEMA (`BusquedaDeArticulos`, Java puro; `CatalogoParaPedidoPort.buscarPorNombre`, adaptador con un listado de lo que se
  ofrece guardado 2 min y cada resultado revalidado contra la base). Quita «quiero/dame/busco…» y la cantidad; compara por palabras, palabras pegadas («hotwheels») y parecido (distancia de edición 1–2 según el largo).
  **Un solo artículo** → «¿Es este?» (con la cantidad que dijo); **de 2 a 3** → lista numerada (`cualOpcionPorNombre`); **ninguno o más de 3** (una categoría, como «bolsas») → sigue la IA con su catálogo. «Quiero ver…», «muéstrame…», «qué tienes» no
  se resuelven por aquí (es navegar). Solo se ofrece lo que se ve en la tienda (stock, habilitado, foto).
- **Pedir una persona lo decide el sistema** (`LecturaDeCompra.pidePersona`: «quiero hablar con una persona / un administrador / un asesor», «pásame con el dueño», «hay alguien real?»), antes de cualquier otra cosa y sin depender de que la IA escriba
  `##HUMANO##`; negado («no quiero hablar con una persona») o «lo recibe otra persona» no cuenta. Usa el mismo flujo de escalada (horario, correo, pausa del bot).
- **Pedido ya confirmado:** el mensaje final dice que ya no se modifica por aquí y que, si quiere cambiar algo, pida hablar con una persona; si escribe «quiero cambiar mi pedido» sin estar armando otro, el bot repite eso (`alQuererCambiarUnPedidoConfirmado`).
- **Fail-closed (H14):** si no se puede comprobar que los artículos del catálogo de la IA tienen foto, no se le manda ninguno; si no se puede comprobar un juguete de la lista de la campaña, no se muestra; y la lista de la campaña revisa el
  artículo concreto por su código de barras (no basta con que otro artículo del mismo producto se ofrezca).

### R42 — Pendientes menores (Fase F, 2026-12-02)
- **`##SALUDO##`:** la IA escribe la marca cuando el cliente saluda (aunque lo escriba mal: «gola», «wenas»); el sistema la quita (`PoliticaDeRespuestaWhatsapp.MARCAS`) y con ella anuncia la campaña (R25/R28). La lista de palabras (`ContextoDeCampana.esSaludo`) queda solo de respaldo.
- **Datos del pedido anterior, sin enseñar nada sensible:** después de que el cliente escribe su nombre, si coincide (mismo primer nombre y todo lo que escribió está entre el nombre, segundo nombre y apellidos) con el del último pedido hecho DESDE ESE número
  (`DatosConocidos.coincideCon`), el sistema solo pregunta «¿uso los mismos datos de ese pedido (tu nombre completo y tu correo)?». «Sí» → identidad completa con esos nombres y el correo anterior precargado (ya no se pregunta ni se confirma);
  «no» → se anotan de nuevo. Nunca se muestra correo, dirección ni apellidos (el número pudo cambiar de dueño). Una sola oferta por pedido (`datosAnteriores` en `whatsapp_estado_compra`).
- **Apellidos de un cliente reutilizado:** `PedidosApartadoVentaAdapter.clienteDelPedido` completa segundo nombre y apellidos vacíos del cliente sin registro que reutiliza (mismo teléfono, correo y nombre); nunca pisa lo que ya había.
- **El bot no determina ni inventa descuentos (decisión del dueño, 2026-12-02):** los descuentos (por cantidad, por compras repetidas, el 💲 «Precio descuento» de un artículo) los pone el admin en el front/página web; el bot **solo muestra el precio de venta ya establecido**
  (`precioACobrar`), en un solo precio y sin tachado (`CatalogoParaPedidoJpaAdapter.aArticulo` ya no pasa `precioNormal`). La **única rebaja que muestra es el precio de campaña, solo con una campaña ACTIVA (vigente) y el cliente en la meta**
  (artículos cargados en la pestaña Campañas); sin campaña activa solo hay precio de venta. El **precio por cantidad (grupos)** SÍ se muestra, porque ya viene de su configuración (pantalla «Grupos de precio por cantidad»): `PreciosPorCantidadParaPedidoPort` lo lee (solo lectura, dominio `preciocantidad`) y aplica solo a los artículos que pertenecen a un grupo y cuando el carrito junta el mínimo de piezas (con 1 sola pieza no aparece); también en «Ir pagando»; no espera al «es todo». Se muestra `~venta~ *grupo*` y una línea que lo explica (`TextosDePedido.AVISO_PRECIO_POR_CANTIDAD`, en el carrito y en el resumen). Si un artículo tiene grupo y campaña a la vez, gana el precio MÁS BAJO, igual que el servicio de ventas. El 💲 «Precio descuento» del artículo sigue sin mostrarse ni tacharse.
- **Solo el bot de WhatsApp:** en A–F no se tocó ningún otro bot (`ChatbotBase`, chat de la tienda, chat en vivo, Facebook/Instagram). Lo compartido que se tocó: una consulta NUEVA en `IVarianteRepository` (`ofrecidasParaBuscarPorNombre`) y `ParticiparEnCampanaService` (el carrito cuenta para la meta en Apartado, acordado; afecta Venta directa del front).
- **Ventas en curso del bot (endpoint):** `GET /v1/whatsapp/ventas-en-curso` → lista (campo `lista` del `ResponseGeneric`) de `{clienteId, telefono, nombre, piezas, actualizadoEn, lineas:[{articuloId, nombre, cantidad}]}`, la más reciente primero; protegido con la pantalla `admin/whatsapp` como el resto de `GET /v1/whatsapp/**`. La pantalla Angular queda pendiente.

### R43 — El bot no se calla por error (2026-12-03, hallazgos #3, #4 y E09 de `PRUEBAS_RIGUROSAS_BOT_WHATSAPP_2026-12-03.md`)
- **Una pregunta que el bot no sabe NO es pedir una persona.** Si la IA escribe `##HUMANO##`/`##ESCALAR##` y el cliente no nombró a una persona (`LecturaDeCompra.mencionaUnaPersona`),
  contesta el SISTEMA con texto fijo (`PoliticaDeRespuestaWhatsapp.loRevisaUnaPersona` / `loRevisaUnaPersonaFueraDeHorario`: «Eso lo revisa y te lo confirma una persona del equipo… Mientras tanto sigo contigo»),
  la conversación queda marcada (motivo `PREGUNTA_PARA_UNA_PERSONA`; no pisa un motivo anterior) y sale el correo solo si no estaba marcada. **El bot NO se aparta** ni descarta el resumen.
  Si vuelve a pasar enseguida, el aviso es corto («Eso también…»).
- **Pedir una persona sí lo aparta (R10/R12 sin cambio):** `LecturaDeCompra.pidePersona` (también «quiero hablar con alguien», «¿hay alguien ahí?», «que me atienda alguien», «no quiero hablar con un robot»;
  se lee frase por frase: «no gracias, quiero hablar con una persona» sí cuenta); un «sí» a la última pregunta del bot que ofrece una persona (`ofreceUnaPersona`: sin « o » ni «horario», y el mensaje tuvo que salir);
  o `##HUMANO##` cuando el cliente nombró a una persona («un asesor, por favor»). «Es para otra persona», «lo recibe/recoge alguien», «¿atiende alguien los domingos?» no cuentan.
- **Salir de la pausa:** con la pausa por `PIDIO_UNA_PERSONA` y ANTES de que conteste una persona, «mejor no», «sigo contigo», «ya no», «contigo está bien», «no gracias, sigo con el bot»
  (`LecturaDeCompra.quiereSeguirConElBot`) quitan la pausa y la marca: si no dijo más, sale `SEGUIMOS_CONTIGO`; si trae una pregunta («sigo contigo, ¿tienes moto caja?»), se contesta normal.
  Nunca con «Tomar» (`bot_fijo_humano`), si ya contestó una persona, con pausa por adjunto o por falla, ni con el anti-abuso o el límite activos. «Mejor no, ¿tienes…?» no sale (ambiguo): lo contesta el retomado (R23).
- **Ningún silencio sin motivo:** cuando el bot no contesta a propósito, la traza del simulador (`TrazaDeTurno`, paso `SIN_RESPUESTA:<motivo>`) y el log (`SIN_RESPUESTA motivo=…`) dicen por qué:
  `bot_pausado(<motivo>, faltan N s)`, `conversacion_tomada_a_mano`, `cooldown_45s(faltan N s)`, `bloqueo_30h(faltan X h Y min)` (`ControlDeAbusoWhatsappPort.motivoDelBloqueo`), `limite_del_dia(…)`,
  `mensaje_repetido`, `ventana_24h_cerrada`, `modo_de_prueba`, `pedido_sin_texto`, `excepcion_y_ventana_cerrada`.
- **Anti-abuso sin cambios (decisión del dueño, R11):** «hola» o un emoji NO cuentan como «no entendido» (solo cuenta un `##FAREWELL##` de la IA, que el prompt prohíbe para saludos y emojis); lo que llega
  dentro de los 45 s después de un `##FAREWELL##` no se contesta nunca (ni después).

### R44 — Un precio no es una cantidad; «sí» a «¿algo más?», «es todo» y «cancela todo» sin nada, y el pago sin pedido (2026-12-03, #1, #7–#10 y E03 de `PRUEBAS_RIGUROSAS_BOT_WHATSAPP_2026-12-03.md`)
- **Un precio nunca es la cantidad** («a $10», «a 10» al final, «en 50 pesos», «por 80», «te doy 70», «cien pesos»: `LecturaDeCompra.preciosMencionados`/`sinPrecios`; «cámbialo por 2», «déjalo en 2», «súbele a 3» sí son cantidad).
  Si el precio que dijo **no es el del artículo** (ni el total de las piezas que dijo) es regateo: se le dice el precio real (`TextosDePedido.precioNoSeCambia`), **no se agrega nada ni se calcula un total con su precio**, y su «sí» agrega 1 pieza (o las que ya dijo) al precio real.
  Si **es su precio** y no dijo cuántas, se pregunta «¿te refieres al precio de $N o quieres N piezas?» (`precioOPiezas`): «N piezas» confirma con N, «el precio» pregunta cuántas, «N» solo se vuelve a preguntar (a la tercera no se agrega nada).
  Con varios códigos o varias opciones por nombre se listan los precios reales (`preciosNoSeCambian`, `preciosDeLaLista`). La cantidad que la IA pone en `##ARTICULO##` se revisa contra el texto del cliente (`confirmarArticuloDeLaIa(…, textoDelCliente)`).
- **Cantidades que no sirven:** «0», «cero», «-3», «1.5», «un montón», «muchas», «todas las que tengas», «una docena» → «La cantidad debe ser un número entero de 1 o más» y se vuelve a preguntar (nunca se supone 1); «ya» no es 1 pieza.
  Más de 999 («mil») → «De momento no contamos con esa cantidad» y se confirma sin cantidad. «dos», «una», «un» siguen igual. Un «sí» solo a «¿Cuántas piezas?» sigue siendo 1 pieza.
- **«Sí» a «¿Quieres algo más?»** (la última pregunta que salió del bot; con artículos y nada esperando respuesta) → «¿Qué más quieres agregar?», no «es todo» (`alQuererAlgoMas`).
- **«Es todo» sin artículos** (y sin pedido recién hecho) → «Todavía no llevas ningún artículo…» y se ofrece buscar; `##VACIAR##` sin nada ya no dice «quité todo» (`nadaQueVaciar`).
- **«Cancela todo» / «ya no quiero comprar»** con compra en curso (carrito, «¿Es este?», cantidad o elección esperando, datos a medias o resumen) → se vacía y se confirma (`alCancelarLaCompra`), **sin pedir número de pedido**;
  si además tiene un pedido hecho, se le dice que ese no se tocó. Sin compra ni pedido → «no hay nada que cancelar». Solo si habla de un pedido hecho y sí tiene uno, la IA pide el número (`##CANCELAR[n]##`); `##CANCELAR##` sin número y sin pedidos ya no pide un número que no existe.
- **Datos bancarios solo con un pedido hecho** (abierto por este WhatsApp, o hecho en esta compra). Sin pedido, «¿cuánto de anticipo?», «¿cómo te pago?» → se explica cómo es el pago (Apartado e Ir pagando, como R30, sin montos ni plazos) y se sigue con lo que estaba pendiente o se ofrece buscar (`comoSePaga`).

### R45 — Stock antes del «sí», preguntas con algo esperando, quitar solo unas piezas y la espera de la cantidad (2026-12-04, O3: E01, E02, E04 y E10 t8 de `PRUEBAS_RIGUROSAS_BOT_WHATSAPP_2026-12-03.md`)
- **Más piezas de las que hay se dicen ANTES del «sí»** (`siNoAlcanza`, `TextosDePedido.soloTengo`): «Me pediste 20, pero de *X* solo tengo 7 piezas 😕 ¿Te llevo las 7?» con la cuenta de las 7, nunca un total imposible.
  Es el único caso en que se dice cuántas hay (nunca «hay N disponibles», ni a «¿cuántas tienes?»). Cuenta lo que ya lleva (el carrito guarda el TOTAL): con 5 y «quiero 3 más» → «puedo agregarte 2 más (7 en total)»;
  si ya lleva todas → «Ya llevas 7… no tengo más piezas» y no se agrega. A la oferta, «sí», «dame todas» o un número de 1 a 7 agregan directo; «no» la suelta. «Otra más» / «N más» con un solo artículo en el carrito
  son piezas de más de ese (`piezasDeMasDelUnico`), y la cantidad de `##ARTICULO##` se corrige a lo que lleva + N.
- **Con «¿Es este?» o «¿cuántas piezas?» esperando, otra pregunta** («dime cuántas hay», «¿hacen envíos?», «¿me la dejas más barata?») la contesta la IA y lo pendiente **sigue vivo** sin contar como intento
  (`guardian=OTRA_PREGUNTA`). Si la IA vuelve a escribir `##ARTICULO##` del mismo artículo sin que el cliente diga otra cantidad, se manda solo su texto (`ARTICULO_YA_ESPERANDO`, `yaEsperaRespuestaDe`).
- **«Quita N» quita SOLO esas piezas y dice cuántas lleva** («quita 2», «quítale 2 a la moto caja», «saca 2», «réstale 1»; sin número se quita el artículo completo, como antes). Con varios artículos y sin decir de cuál →
  «¿De cuál quieres quitar 2 piezas?» (se repite una vez; luego «no quité nada»). Más de las que lleva → lo quita completo y lo dice. Si lo propuesto aún no está en el carrito, baja la propuesta («en lugar de 7 serían 5»).
  «Sí» a «¿Quitamos 2 de NOMBRE…?» de la IA lo hace (`ultimoTextoDelBot`), y `##QUITAR##` después de «quita 2» quita 2, no todo. «No le quites…» y «sácame una foto…» no quitan. Nunca se cambia el carrito sin decirlo.
- **Esperando la cantidad:** «no», «claro que no», «cancelar», «nada», «olvídalo» → «Va, no agrego *X* 😊» y se sigue (sin despedida ni `##FAREWELL##`); «es todo» con otros artículos → «dejo *X* sin agregar» + el carrito.
  Lo que no se entiende («mmm», «ya», «es todo» sin nada): 1.ª vez se pregunta, 2.ª con la salida clara (`salidaDeCantidad`: un número o «cancelar»), 3.ª se suelta con «no agregué». Una cantidad inválida
  («0», «-3») se explica siempre y no suelta; saludos y preguntas no cuentan. Estado nuevo: `ofertaStock`, `reintentosCantidad`, `quitarPendiente` (caducan con lo demás a los 30 min).

### R46 — Un saludo puro lo contesta el sistema, sin IA (ahorro de tokens, O2, 2026-12-09)
- **Qué:** «Hola», «buenas tardes», «buen día», «hola, ¿qué tal?» (`ContextoDeCampana.esSaludoPuro`) sin compra en curso (`hayVentaEnProgreso` falso) se contestan con texto fijo en `RecibirMensajeWhatsappService.atenderConElBot`, justo antes de llamar a `cerebro.responder`. En QA un «Hola» gastaba ≈ 19,700 tokens; ahora 0 y sin llamada a la IA.
- **Texto:** primera vez `¡Hola! <PRESENTACION> ¿En qué te puedo ayudar? 😊`; después `TEXTO_SALUDO_SIN_PREGUNTAS`. La línea de la campaña la sigue poniendo `anuncioDeCampana` (solo nombre y fechas, respeta la ventana de «ya se le mencionó»). Traza `SISTEMA:saludo_fijo`.
- **No cambia:** anti-abuso, tope diario, ventana de 24 h, pedir persona y horario corren antes. Un saludo cuenta como «entendido» (no suma al contador de no-entendidos).
- **«Hola, ¿tienes bolsas?» NO es saludo puro:** sigue a la IA. Un saludo con carrito, resumen, pregunta pendiente, identidad o datos en curso también sigue a la IA.
- **Bandera:** `whatsapp.bot.ahorro.saludo-fijo` (`WHATSAPP_BOT_AHORRO_SALUDO_FIJO`): `true` en dev y qa, `false` en docker (prod) hasta validar. Se aplica con `RecibirMensajeWhatsappService.conSaludoFijo` desde `WhatsappBeans`.

### R47 — El tecleo sin sentido lo contesta el sistema, sin IA (ahorro de tokens, O3, 2026-12-09)
- **Qué:** «asdfgh», «qwerty», «qwrtyp», «sdfg», «asdjklasdjl», «jaja asdfgh» (`LecturaDeCompra.esTextoSinSentido`) sin compra en curso se contestan en `RecibirMensajeWhatsappService.atenderConElBot`, antes de llamar a `cerebro.responder`, con `TEXTO_PEDIR_QUE_LO_REPITA` («Perdón, no te entendí bien 🙈 ¿Me lo puedes decir de otra forma? 💖»); en el primer mensaje del cliente lleva antes `¡Hola! <PRESENTACION>`. Antes cada uno gastaba ≈ 19,700 tokens.
- **Detector estrecho:** hasta 6 palabras, sin groserías ni dígitos, todas basura (sin vocales ≥ 4, casi pura consonante ≥ 9, tecleo `asd/qwe/jkl/sdf` ≥ 7, o racha del teclado de 4+ teclas seguidas de una fila, al derecho o al revés) o muletilla/risa («mmm», «jaja», «xd»), y al menos una basura. Lista blanca de interjecciones («mhm», «hmm», «pff»). Es más estrecho que `pareceAbuso`, que no cambió.
- **Se conserva el anti-abuso (decisión del dueño 2026-12-02):** cada respuesta fija llama a `abuso.registrarNoEntendido` (cooldown de 45 s y, a la tercera, 30 h). No hay despedida ni `##FAREWELL##`.
- **Siguen a la IA:** groserías, mensajes largos, emojis solos, números, «asdfgh quiero bolsas» (hay una petición real) y cualquier mensaje con una compra en curso.
- **Bandera:** `whatsapp.bot.ahorro.sin-sentido-fijo` (`WHATSAPP_BOT_AHORRO_SIN_SENTIDO_FIJO`): `true` en dev y qa, `false` en docker (prod) hasta validar. `RecibirMensajeWhatsappService.conSinSentidoFijo` desde `WhatsappBeans`.

### R48 — Si el cliente repite el mismo mensaje, se le reenvía la respuesta de hace un momento, sin IA (ahorro de tokens, O4, 2026-12-09)
- **Qué:** el cliente manda lo MISMO (sin importar mayúsculas, acentos ni signos) que mandó justo antes, dentro de `whatsapp.bot.ahorro.repetido-minutos` (10 por defecto), sin compra en curso, y lo que se le contestó fue UN solo texto del bot. `RecibirMensajeWhatsappService.respuestaAnteriorSiElClienteRepite` lo reenvía antes de llamar a `cerebro.responder`. Antes la repetición gastaba ≈ 18,000 tokens.
- **Qué mensajes cuentan:** `LecturaDeCompra.esMensajeRepetible`: peticiones o preguntas con palabras («quiero juguetes», «¿tienen bolsas?»). NO: «sí», «no», «ok», «es todo», números, códigos, cantidades, saludos, despedidas, texto sin sentido, ni los que dependen de lo que se veía («dame todas», «el rojo», «ese», «el otro», «más»).
- **Candado de precios y stock:** el texto guardado se vuelve a pasar por `quitarLoQueNoSeOfrece` y `unificarPrecios` con el catálogo de AHORA; si cualquier renglón cambia (artículo agotado, deshabilitado, precio nuevo) NO se reenvía y contesta la IA. Sin pedidos habilitados, un texto con «$» tampoco se reenvía.
- **Siguen a la IA:** si entre los dos mensajes hubo fotos o más de un mensaje del bot, si la respuesta no era del bot o no salió al cliente, si traía marcas `##`, el aviso de fuera de horario, o si pasó la ventana.
- **Anti-abuso:** cuenta como mensaje entendido (`registrarEntendido`). Traza `SISTEMA:repetido_fijo`.
- **Bandera:** `whatsapp.bot.ahorro.repetido-fijo` (`WHATSAPP_BOT_AHORRO_REPETIDO_FIJO`): `true` en dev y qa, `false` en docker (prod) hasta validar. `conRepetidoFijo` desde `WhatsappBeans`.

### R49 — Prompt con el prefijo estable (ahorro de tokens, 2026-12-09)
- **Qué:** OpenAI y DeepSeek guardan en memoria el INICIO del prompt si se repite igual (≥ 1024 tokens) y cobran menos esos tokens. Antes el primer mensaje era «reglas + catálogo de la categoría» y el catálogo cambiaba, así que no se aprovechaba. Con `whatsapp.bot.ahorro.prompt-estable` el orden de los mensajes `system` en `ChatbotWhatsappService.responder` es: reglas (`promptBase`, sin la línea del catálogo) → `REGLAS_PEDIDO` → `reglaParaVer` → datos del negocio → **[desde aquí cambia]** catálogo (con su encabezado «CATÁLOGO ACTUAL…») → horario → contexto del pedido → campaña → primer mensaje → historial → mensaje. El TEXTO es el mismo; solo cambia el orden y que `REGLAS_PEDIDO` y el contexto del pedido van en mensajes separados.
- **No baja `prompt_tokens`**: lo que baja es el costo (tokens «en memoria»). Se ve en el simulador: `tokens.enMemoria` > 0 desde el 2.º mensaje seguido.
- **Bandera:** `whatsapp.bot.ahorro.prompt-estable` (`WHATSAPP_BOT_AHORRO_PROMPT_ESTABLE`): `true` en dev y qa, `false` en docker (prod) hasta validar que las respuestas no cambian.

### R50 — Historial corto para la IA (ahorro de tokens, 2026-12-09)
- **Qué:** a la IA se le mandan solo los últimos `whatsapp.bot.ahorro.historial-max` turnos (6 en dev y qa) en vez de los 12 de `MAX_HISTORIAL`. La categoría del catálogo (`detectarCategoriaEnConversacion`) y los artículos que coinciden (`coincidenciasConLoPedido`) se siguen sacando de los 12, así que acortar no hace que el catálogo pierda de qué se habla. El estado de la compra ya viaja en el contexto del pedido, no depende del historial.
- **Bandera:** `whatsapp.bot.ahorro.historial-max` (`WHATSAPP_BOT_AHORRO_HISTORIAL_MAX`): `6` en dev y qa, `0` (apagado, 12 turnos) en docker (prod) hasta validar.
- **Riesgo:** el modelo puede no recordar algo dicho hace más de 6 turnos (p. ej. un dato suelto); lo estructurado (carrito, lo que espera el sistema, categoría, artículos) no se pierde.

### R51 — Quitar un artículo: siempre se pregunta antes y «sí, quítame esa» no es un «sí» al carrito (F2, 2026-12-10, conversación del dueño en QA)
- **Qué pasó:** «me podrías quitar la bolsa?» no quitó nada (el sistema solo quitaba con el código o el nombre COMPLETO, y lo demás caía en la IA) y «si, quitame esa» se tomó como el «sí» al carrito: arrancó la captura de datos del pedido.
- **Arreglo 1 — `LecturaDeCompra.esConfirmacion`:** un «sí» que trae otra orden (quitar, borrar, sacar, eliminar, cambiar, cancelar o un «pero») ya NO es confirmación; se atiende como la orden. El «sí» sin revisar quedó en `empiezaAfirmando` y solo se usa donde la pregunta pendiente admite «sí, quítamelo».
- **Arreglo 2 — `PedidoPorWhatsappService.preguntarCualQuitar`:** si pide quitar sin nombrar completo («la bolsa», «esa», «el rojo»): con un «¿Es este?» esperando y sin nombrar otro artículo del carrito, se suelta esa propuesta; con un solo posible, «¿Quito esto de tu pedido? sí o no»; con varios, lista numerada. Nunca se quita sin su respuesta. Con nombre completo o código sigue quitando directo (como antes); «quita N» sigue quitando piezas.
- **Estado:** `QuitarPendiente.piezas == 0` significa «quitar el artículo completo» (con piezas > 0 es lo de siempre: «quita 2»). «quita todo/todos/todas» no entra aquí.
- **No cambia:** `Confirmacion.evaluar` (el resumen del Apartado), el resto de las reglas de quitar piezas (O3), ni el contrato con el front.

### R52 — «Me la apartas», «solo quiero 2», «muéstramelas» y «¿tienes bolsas?» (F3, F4, F6, F7, 2026-12-10, pruebas del dueño en QA)
- **F3 — `LecturaDeCompra.pideEseArticulo`:** «me gusta, me la podrías apartar», «me la apartas», «pásame esa», «lo quiero», «dame ese» pide quedarse con lo que YA se le mostró, sin nombrar nada ni decir cuántas. Antes el sistema buscaba lo que sobraba como si fuera un producto («¿Estás buscando *gusta podrias*?», «No encontré «gusta»»). Ahora: con un «¿Es este?» esperando es su «sí» (`confirma`); con UNA sola opción a la vista es esa (y se confirma con «¿Es este?», nunca directo); con varias se le repiten las opciones («¿cuál de estas quieres?»); sin nada a la vista sigue la IA (`alBuscarArticuloPorNombre` y `alNoEncontrarloPorNombre` ya no la toman como nombre).
- **F4 — «solo quiero 2», «quiero solo 2», «solamente 2», «nomas quiero 2»:** `DICE_CANTIDAD` los lee como cantidad. Con un «¿Es este?» esperando es la cantidad de ESE artículo (y si pasa del stock, se avisa en ese momento: «Me pediste 2, pero solo tengo 1»). Con una lista a la vista se aclara «¿opción 2 o 2 piezas?» (`QUIERE_UN_NUMERO`) o se repiten las opciones; ya no dice «No encontré «solo»».
- **F6 — `LecturaDeCompra.pideVerLaLista`:** «sí, muéstramelas», «enséñamelos», «quiero verlas», «a ver» con una lista a la vista pide VER más: se muestra la página siguiente (`ultimaBusqueda`) o, si no hay más, se suelta la lista y la IA le muestra. Ya no se busca «muestramelas» como producto.
- **F7 — `CatalogoParaPedidoJpaAdapter.buscarParaVer`:** si la categoría trae **menos de 5** artículos que se ofrecen, la lista se completa buscando esa misma palabra (la que dijo el cliente o, sin palabra, el nombre de la categoría) en el nombre y la descripción de TODO lo que se ofrece, con el mismo filtro (stock, foto, habilitado). Primero van los de la categoría. Constante `MINIMO_DE_LA_LISTA = 5`. Los «ver más» siguen igual (5 por página). Caso real: «¿tendrás bolsas?» mostraba 1 (CROSS BODY ROJO) y había 17 con «bolsa» en el nombre. **Efecto colateral:** la respuesta O6c «no hay esa palabra en la categoría» ahora solo sale si la palabra tampoco existe en ninguna otra categoría.
- **Prompt (`ChatbotWhatsappService.reglaParaVer`):** si el cliente PREGUNTA si hay un tipo de artículo («¿tienes bolsas?», también como primer mensaje), la IA ya no pregunta «¿quieres ver opciones?»: contesta en una frase y escribe `##LISTAR##` de una vez.
- **F10 (2026-12-10):** si el nombre que dijo el cliente coincide con **4 o más** artículos («bolsa cartera»), la lista numerada la arma el SISTEMA (`resolverPorNombre` → `paginaParaVer`), no la IA en texto libre. Así el sistema sabe qué opciones están a la vista y «me la apartas», «solo quiero 2» o el número no se confunden con otro artículo. Con 2 o 3 coincidencias sigue la elección corta; con 1, «¿Es este?».
- **Campaña en la lista (C1-03):** cuando la IA contesta con `##LISTAR##` en el primer mensaje (o un saludo sin campaña mencionada), `RecibirMensajeWhatsappService` añade la línea de la campaña a la lista del sistema (`ANUNCIO_PARA_LA_LISTA`).

### R53 — Preguntar el precio de un artículo y buscar por necesidad (A1/F16 y A2/F19, 2026-12-10)

- **A1 — `LecturaDeCompra.preguntaElPrecioDe`:** «¿cuánto cuesta la bolsa guess?», «precio del cross body rojo», «a cuánto está el termo» los contesta el SISTEMA («¿Es este?» o lista, 0 tokens), no la IA (con nombres ambiguos contestaba sobre otro artículo). `alBuscarArticuloPorNombre` ya no los trata como «solo mirando» (`NAVEGANDO`). Comprobado en QA con `4d7d24da`.
- **A2 — `##LISTAR{"categoria","palabra","palabras":[…]}##`:** `palabras` (opcional, máx. 8, de 3 a 30 letras) son nombres de artículos que resuelven una NECESIDAD («algo que guarde el agua caliente» → termo, botella, vaso térmico). El sistema las busca todas (cualquiera sirve) en nombre, descripción, marca, color y presentación (`buscarParaVer`, varias palabras separadas por «|»), dentro de la categoría y completando en todo lo que se ofrece si salen menos de 5. La IA no escribe artículos ni precios. No se agregó la descripción al catálogo compacto (costaría hasta ≈15 mil tokens por turno).
- **F13 — guardián de listas (`listaDelSistemaEnLugarDeLaDeLaIa`):** si la IA contesta SIN marca y escribe una lista (3 o más renglones con viñeta o número, con «$» y código de barras), el sistema lee los códigos, los busca en el catálogo y manda su propia lista con los datos reales (hasta 5, con elección por número). Un resumen de carrito o una lista de menos de 3 renglones no se toca. No cubre listas sin código.


### R54 — «Ya le avisé» siempre avisa (2026-12-25)

- Solo el sistema dice «lo revisa y te lo confirma una persona del equipo» o «ya le avisé». Si la IA lo escribe sin `##HUMANO##` (lo copiaba del historial), cuenta como si la hubiera puesto: se marca la conversación y sale el aviso (`PoliticaDeRespuestaWhatsapp.prometeAvisarSinLaMarca`).
- A la IA no le viaja lo que tiene prohibido decir: ni el número de piezas (`textoDeExistencias`) ni el precio de campaña (`ContextoDeCampana.bloque`).
- Datos fijos que sí contesta: no hay mayoreo, no se factura, Apartado hasta 30 días, abonos de alrededor del 20%, entregas solo en las zonas guardadas. Garantía, cambios y descuentos los ve una persona. Detalle: `docs/REVISION_PROMPT_WHATSAPP_2026-12-25.md`.

### R55 — «¿Y tienes termos?» con otra lista a la vista (2026-12-25)

- Si pregunta «¿tienes…?» por algo con más de 3 artículos y ninguno está en la lista a la vista, se le enseña lo que pidió (`paginaParaVer`) en vez de repetir la lista anterior.

### R56 — Una duda de la tienda con la lista a la vista la contesta la IA (2026-12-26)

- «¿A qué hora cierran?», «¿dónde están?», «¿cómo se paga?», «¿hacen envíos?», garantía, factura, mayoreo, descuentos, Apartado, Ir pagando o cuánto tiempo se guarda ya no se toman como el nombre de un artículo: las contesta la IA y la lista sigue esperando su número (`LecturaDeCompra.esDudaDeLaTienda`).
- «Me la apartas» sigue siendo querer un artículo. «¿Qué me recomiendas?» sigue igual (F21).
- «¿Tienes gorras?» sin resultado contesta «No encontré «gorras»», no «No entendí bien».

### R57 — «No» o «ninguno» sueltan la lista (2026-12-26)

- El mensaje entero («no», «ninguno», «ninguna, gracias», «no quiero ninguno», «no me gustan», «esas no», «ya no», «nada»…) suelta la lista (`LecturaDeCompra.rechazaLaLista`). Con carrito, «no gracias», «nada» y «no» siguen cerrando la compra; «ninguna» solo suelta la lista.

### R58 — Buscar en singular si el plural no sale (2026-12-26)

- Si una palabra en plural no aparece en la descripción, marca, color ni presentación, se busca en singular («shorts» → «short»). Antes decía que no había.
- También con otra lista a la vista: «quiero ver shorts» enseña los shorts aunque ningún nombre lo diga (`guardian=OTRO_POR_DESCRIPCION`).

### R59 — El orden de la lista, los repetidos y para quién es (2026-12-26)

- **Primero lo que se llama así:** «bolsa» enseña primero lo de la categoría BOLSA y los nombres que empiezan con la palabra («BOLSA GUESS» antes que «ESCURRIDOR BOLSA»). Vive en `OrdenDeLaLista` y `CatalogoParaPedidoJpaAdapter.buscarParaVer`.
- **Un solo renglón por cada artículo que el cliente ve igual:** mismo código de barras, mismo nombre a la vista (con talla y color) y mismo precio. Se enseña el que tiene más piezas. Con otra talla, otro color u otro precio sale aparte. No suma las piezas: si están repartidas en varios artículos de 1 pieza, el bot solo puede ofrecer 1 por artículo. Para vender varias hay que dejarlas en un solo artículo.
- **Para quién:** «juguetes para niño» enseña la categoría; «niño», «niña» o «bebé» no se buscan en los nombres. Lo que dice ser para niña no se enseña a quien pidió para niño, ni al revés.

### R60 — Las negritas de WhatsApp llevan un solo asterisco (2026-12-26)

- «**así**» se cambia por «*así*» antes de mandar (`PoliticaDeRespuestaWhatsapp.negritasDeWhatsapp`), aunque la IA no siga la indicación.

### R61 — Preguntar por la foto no es prometerla (2026-12-26)

- «De momento no pude mandarte la foto» solo sale si el bot la prometió («te la mando 📸»). «¿Te mando la foto? 📸» y «si quieres te la mando» no cuentan (`PromesaDeFoto.esPromesa`).

### R62 — «Te lo confirma una persona» también avisa (2026-12-26)

- Amplía R54: si la IA dice que alguien lo revisa o lo confirma («eso te lo confirma una persona», «lo consulto con la encargada», «te aviso en cuanto me confirmen») sin `##HUMANO##`, cuenta como si la hubiera puesto. Preguntarlo u ofrecerlo («¿quieres que…?», «si quieres…») no cuenta.
- Los correos dicen el menú de hoy: «Mensajes de clientes → WhatsApp».

### R63 — Una duda de la campaña no es pedir la lista (2026-12-26)

- «Ya tengo mi QR, ¿ya me toca el precio?», «¿cuántos me faltan?», «¿cómo funciona?» los contesta la IA con lo que sabe de su avance. La lista de la campaña solo sale si pide verla (`ContextoDeCampana`).

### R64 — La foto por su número o su nombre (2026-12-26)

- «La foto de la 3», «fotos de la 1 y la 4», «foto de la bolsa guess» mandan la foto de ESE renglón de la lista a la vista (o de la última lista numerada que mandó el bot). Hasta 3 fotos de una vez. Si el número no está en la lista, se pregunta de cuál.

### R65 — «¿Cuántas hay de la 2?» y «¿alcanza para 6?» las contesta el sistema (2026-12-26)

- Con el stock leído en ese momento, por número, por nombre o por el «¿Es este?» que espera. Si dijo para cuántas, contesta si alcanza o no; si no, que sí hay y cuántas quiere. Nunca dice cuántas hay (R74). Queda esperando el «sí» o el número de ese artículo, y «no» regresa a la lista.
- Sin decir de cuál y con varias a la vista: «¿De cuál quieres saber?».
- «¿Me alcanza con $500?» y «¿ya me alcanza para la campaña?» no son de existencias.

### R66 — Pedir otra cosa con la lista a la vista (2026-12-26)

- «Quiero ver termos», «muéstrame los jeans», «mejor termos» o solo «termos» enseñan eso en vez de repetir la lista. «Otra cosa» la suelta y pregunta qué busca. Amplía R55.

### R67 — «¿Están abiertos ahorita?» la contesta el sistema (2026-12-26)

- Solo si el mensaje entero es esa pregunta («¿ya cerraron?», «¿siguen abiertos?»): sí o no según la hora de México y el horario configurado, y el horario con sus días. Fuera de horario también: antes salía «lo revisa una persona». «¿Abren el domingo?» es de R72; «¿a qué hora abren?», sin decir el día, sigue con la IA. Vive en `PreguntasDelNegocio`; sin horario configurado sigue la IA.

### R68 — Cuánto se guarda el Apartado, cuánto y cada cuándo se abona (2026-12-26)

- Siempre el mismo dato, sin la IA: el Apartado se guarda hasta que lo termine de pagar, máximo 30 días; los abonos dependen del total (como referencia, alrededor del 20% cada uno); las fechas se acuerdan con una persona. Es lo mismo que dicen las `REGLAS_PEDIDO`: si cambia uno, se cambia el otro.
- Con un artículo («¿cuánto sería de abono de la bolsa guess?») o sobre su compra («¿cuánto me falta?») no es de aquí.

### R69 — Garantía, cambios y devoluciones: siempre el mismo aviso (2026-12-26)

- «¿Dan garantía?», «¿puedo cambiarlo si no me queda?», «¿aceptan devoluciones?»: el sistema avisa a una persona (correo y marca) y lo dice; nunca da días ni condiciones, ni dice que sí hay o que no hay. «Puedo cambiarlo por otro color» es cambiar el artículo, no una devolución.
- Amplía R62: «esa información la maneja una persona del equipo» y «te avisaré para que te respondan», escritos por la IA, cuentan como `##HUMANO##`.

### R70 — «Explícame la campaña» la contesta el sistema (2026-12-26)

- Con el monto de la meta, las fechas, qué compras cuentan y para qué sirve el QR (`ContextoDeCampana.explicacionParaCliente`). Si el dueño escribió su descripción, va tal cual y solo se agrega lo que no diga. También con «sí» justo después de «¿Quieres que te la explique?». Cambia R63 en «¿cómo funciona la campaña?»; «ya tengo mi QR, ¿cómo lo uso?» y «¿cuánto llevo?» siguen con la IA.
- La IA ya puede explicar cómo se llega a la meta («cuando juntas $1,499…»); lo que sigue sin poder decir es cuánto lleva o cuánto le falta a ese cliente.

### R71 — «Me interesan los jeans» y «juguetes para un niño de 5 años» (2026-12-26)

- El sistema arma la lista con lo que dijo el cliente (`LecturaParaVer`), sin la IA, si hay algo de eso. Si no hay, o espera un «sí» o una cantidad, sigue como antes. Ropa para niño la sigue leyendo la IA.
- **Juguetes para niño o niña:** sale la categoría de juguetes, primero lo que más se pide para quien dijo (carros, motos, patrulla; muñecas, princesas); lo demás va después y nada se esconde. Si la IA pide la lista solo con «niño», también sale la categoría (antes salían termos «de niño»).
- **Categorías repetidas:** «BOLSA» y «BOLSAS», «JUGUETES» y «JUGETES» se enseñan juntas (`CategoriasDeLaTienda`). Solo singular, plural y faltas que no cambian la palabra; «CARTERA» y «CARRERA» no.

### R72 — «¿Abren el 1 de enero?» la contesta el sistema (2026-12-26)

- Solo si el mensaje entero pregunta si abren, si cierran o a qué hora, un día: una fecha, «mañana», «los domingos», «el fin de semana», «año nuevo», «días festivos». Contesta que ese día sí se abre y su horario, con el día de la semana que le toca a esa fecha («El viernes 1 de enero sí abrimos, de 11:00 a.m. a 6:00 p.m.»). La IA contestaba con lo de ahorita o decía «ahí está cerrado».
- Los festivos valen lo mismo que cualquier otro día de esa semana (decisión del dueño, 2026-12-25). Si algún día el negocio cierra en una fecha, hace falta guardarla en la configuración y revisarla aquí.
- Si el día es hoy y ya abrió o ya cerró, contesta como R67. Dos fechas en un mensaje, una fecha que no existe o que ya pasó, o algo más en la pregunta: sigue la IA. Vive en `PreguntaPorUnDia`.

### R73 — Descuento y costo de la entrega: siempre sale el aviso (2026-12-26)

- «¿Me haces un descuento en la bolsa guess?» y «¿cuánto cobran por llevarlo a Tejupilco?»: el sistema avisa a una persona (correo y marca) y lo dice, como R69. La IA lo contestaba distinto cada vez y a veces prometía que alguien lo vería sin que a nadie le llegara. Lo que estaba esperando (un «sí», una cantidad) no se pierde.
- No son de aquí y siguen con la IA: descuento por varias piezas (no hay mayoreo), el de la campaña o de un código, y el costo a un lugar que no es zona de entrega («no llegamos ahí» no necesita a nadie).
- Amplía R62 y R69: «solo lo puede ver una persona», «una persona te confirma el costo» y «no tengo ese dato, pero una persona se pone en contacto contigo», escritos por la IA, cuentan como `##HUMANO##`. Ofrecerlo («¿quieres que…?») y los pasos normales del pedido («una persona se pone en contacto para acordar la entrega») no cuentan.

### R74 — A «¿cuántas hay?» nunca se contesta con el número (2026-12-26)

- «¿Cuántas tienes de la 2?» → «Sí tengo *X* disponible 😊 ¿Cuántas quieres?». «¿Alcanza para 6?» → «¡Sí me alcanza!» o «no me alcanza para 6», sin el total. Aplica con la lista a la vista, con el «¿Es este?» y con la espera de la cantidad. Regresa a lo que ya decía R45: R65 había quedado dando el número.
- La única excepción sigue siendo la de R45: si PIDE más de las que hay, «de *X* solo tengo 7 piezas, ¿te llevo las 7?».

### R75 — Un mensaje enorme no tumba la lectura (2026-12-26)

- Un mensaje de miles de «y y y» desbordaba la memoria en «me interesan…» y en «otra cosa». Ahora esas repeticiones llevan un tope y, con más de 22 palabras, «me interesan…» ya no se compara.
- Lo que la IA promete («ya le avisé», «confirmará») se reconoce también cuando el acento llega como una letra aparte.
- No cambia ninguna respuesta del bot: lo marcó SonarQube en confiabilidad.

### R76 — El bot no ofrece piezas «de cualquier artículo» (2026-12-26)

- A «si compro 12 me das mayoreo?» la IA llegó a ofrecer «te aparto 12 piezas de cualquier artículo», y no de todos hay 12. Ahora dice que no hay mayoreo, que puede llevar varias piezas a su precio de venta y pregunta «¿De cuál artículo? Así reviso si alcanza».
- Si la IA lo ofrece de todos modos («12 piezas de cualquier artículo», «las piezas que quieras»), `GuardianDeRespuestaIa.sinPiezasDeCualquierArticulo` cambia esa oferta por la pregunta. Si la respuesta ya hablaba de un artículo, pregunta cuántas.
- No se tocan las frases que ya aclaran que depende de cuántas haya, ni las de la campaña. Al decir el artículo, el stock se revisa antes del «sí» como siempre (R45) y el número no se dice (R74).

### R77 — El bot recuerda las piezas que pidió antes de decir de cuál artículo (2026-12-26)

- «Si compro 12 piezas, ¿me das mayoreo?» no nombra ningún artículo y las 12 se perdían: a «de la bolsa guess» contestaba la IA y nadie revisaba si alcanzaban. Ahora `PiezasSinArticulo.leer` saca las 12 (también «una docena» y «12pz») y se guardan en `piezasDichas` sin artículo.
- «De la bolsa guess», «bolsa guess», «¿y de la guess?» ya cuentan como respuesta: el sistema busca el artículo (`alDecirDeCualArticulo`). Lo mismo si lo pide con «quiero…», con su código o con su número en una lista.
- Si dijo el artículo tal cual, el stock se revisa ahí mismo: «Me pediste 12, pero de *X* solo tengo 4 piezas» (R45). Si alcanza, sigue «¿Es este?» con las 12. Si el nombre solo se parece o lo puso la IA, primero «¿Es este?» y se revisa con su «sí». Lo que se pide directo («quiero 6 bolsas guess») sigue igual.
- «Mejor 5» cambia las piezas; si las dice con el artículo («2 bolsas guess») valen esas. Se olvidan con «gracias», «no», «surtidas», al agregar el artículo, al vaciar el pedido y a los 30 minutos sin escribir.
- Mientras no se revisen, la IA no le dice que puede llevar esas piezas. Si lo dice («puedes llevar 12 piezas a su precio de venta»), el guardián de R76 lo cambia por «¿De cuál artículo? Así reviso si alcanza», o por «¿Estás buscando *X*?» si ya había dicho de cuál.

### R78 — Factura, QR de la campaña, y la cantidad del artículo que tiene enfrente (2026-12-26)

- «¿Hacen factura?» la contesta el sistema: «Una disculpa, no facturamos». Antes a veces la IA lo pasaba a una persona. Con algo más en el mensaje («si compro 12 piezas, ¿dan factura?») sigue la IA; si aun así lo pasa a una persona y lo único pendiente era la factura, sale el mismo texto (`soloLeFaltaSaberDeLaFactura`). «¿Dan factura y garantía?» sí va a una persona.
- «Ya tengo mi QR de la campaña, ¿cómo lo uso?» manda siempre el aviso a una persona, que es quien lo valida (`Tema.USAR_EL_QR`). Si el cliente habla de su QR con otras palabras y la IA contesta que una persona lo valida, el aviso también sale (`diceQueUnaPersonaVeElQr`). «¿Para qué sirve el QR?» y ofrecerle una persona como pregunta no avisan.
- Si el bot enseñó UN artículo con su código y preguntó cuántas quiere, «5» son las piezas de ese artículo: «¿Es este?» con las 5, o «solo tengo N» si no alcanza (R45). Con dos artículos a la vista, o si no preguntó, no se adivina. Lo lee `CantidadSuelta`.
- «Varios» también es un color («BOLSA CARTERA VARIOS»). En «quiero 5 bolsas cartera varios» y «de la bolsa cartera varios» va justo después del nombre y hay un artículo que se llama así: es ese artículo y las 5 se conservan. En «varios peluches», «de varios colores» o «varios modelos» sigue siendo «surtidas» (`BusquedaDeArticulos.deColorVarios`).
