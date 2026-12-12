# Plan — el bot de WhatsApp (seguimiento)

> Documento vivo: aquí se anota lo que se decidió, lo que ya está y lo que falta. Reglas técnicas del dominio:
> `src/main/java/com/ventas/key/hexagonal/whatsapp/README.md` (R1–R15). Conexión con Meta: `WHATSAPP_CLOUD_API.md`.
> Última actualización: 2026-11-27. **Aquí nunca van tokens, IDs de la cuenta ni el número** (repositorio público).

Leyenda: ✅ hecho y probado · 🟡 hecho en local, sin subir · ⏳ pendiente · ❓ falta decidir

## 1. Objetivo
El cliente escribe por WhatsApp → contesta el bot (24/7) → si pide una persona y es horario de atención, pasa a una
persona; si el cliente quiere comprar, el bot toma los datos y **genera el pedido** (Apartado) para que el
administrador lo revise y se contacte. Lo demás lo hace una persona desde **Sistema → WhatsApp**.

## 2. Decisiones del dueño (ya no se vuelven a preguntar)
| Tema | Decisión |
|---|---|
| Bot | Contesta 24/7. Solo habla de lo acordado; todo lo demás está bloqueado. |
| Horario de atención con persona | El **horario del negocio** (Sistema → Negocio y contactos), el mismo todos los días. Si no hay horario configurado, el bot no da ninguno. |
| Pide un admin dentro del horario | Pasa a una persona: el bot se aparta, la conversación queda marcada y llega **correo**. |
| Pide un admin fuera del horario | El bot NO pasa la conversación: dice el horario con amabilidad y pregunta si quiere seguir con él. Queda marcada para verla al abrir **y llega el correo** (cambio 2026-11-28: el dueño no está todo el día en la pantalla; una vez por conversación marcada). |
| Si el administrador no contesta | El bot se aparta una ventana de 5 min desde que una persona contesta (la renueva cada respuesta suya; si escaló y nadie contesta, 5 min desde que escaló) y al vencer **retoma y contesta lo que el cliente dejó sin respuesta** (R10 y R23, 2026-11-28). «Tomar» sigue siendo permanente. |
| Fuera de tema / abuso | Los mismos bloqueos del chat de la tienda (cooldown, bloqueo) y un tope propio de WhatsApp: **20 mensajes por día por número**, reinicia cada día a las 00:00 (México), no bloquea; al pasarlo llega un correo al administrador (uno por número y día) y el bot sigue solo si el cliente está en medio de una venta (2026-11-28). |
| Entregas | El bot **no** habla de fines de semana por su cuenta. Pregunta **en qué lugar** se lo llevamos; solo los lugares del catálogo de zonas. Si está: «una persona se pondrá en contacto para acordar día y hora». Si no: no se entrega ahí, puede recoger en el local. |
| Ubicación del local | El bot da la liga del login de la tienda (ahí está la ubicación). Sin mapa por WhatsApp. |
| Privacidad | El bot menciona el aviso de privacidad (`/privacidad`) cuando pida datos o pregunten por ellos. |
| Pagos | Solo efectivo y transferencia. |
| Productos que muestra | Solo con **stock e imagen** (como la tienda en línea). |
| Precio | **Nunca lo decide el bot**: sale del artículo en la base. |
| Pedido creado por el bot | Siempre **Apartado** (sin dinero). Si el cliente dice que quiere **Ir pagando**, igual se crea Apartado y en observaciones va la nota «cambiar a Ir pagando cuando llegue el enganche». Si no lo dice, sin esa nota. El bot **nunca anota dinero**: el administrador abona a mano cuando ve la transferencia. |
| Cantidad | Se puede pedir cualquier cantidad con los datos completos. No caduca solo: el administrador cancela a mano si el cliente ya no contesta. |
| Cuál artículo | El bot busca y muestra opciones. Si dicen «quiero este» y no dan código ni nombre, el bot pregunta cuál; propone **uno solo** y espera un sí. Antes de crear, repite el resumen y espera confirmación. |
| Datos del pedido | Nombre (obligatorio) · teléfono (el de WhatsApp si confirma, o el que den; sin teléfono no se cierra y se les explica) · correo (obligatorio, confirmado con «¿este es tu correo?»; le llega el ticket) · nombre de quien recibe · dirección · lugar de entrega (del selector) · link (liga directa a su WhatsApp) · observaciones («lo pidió por WhatsApp»). Si ya dio sus datos antes, se reutilizan. |
| Después de crear | Le llega el ticket al cliente por correo y **al administrador el correo de la venta**. |
| Si algo falla | No se hace la venta y llega un correo al administrador con lo ocurrido y los datos que ya se tenían. |
| Cancelar / buscar pedidos | El bot **no busca ni cancela pedidos**. Si el cliente quiere cancelar, pide el número del pedido que le llegó por correo, lo anota y avisa al administrador, que cancela. |
| Campañas | **Decidido 2026-11-28:** ver la sección «Decisiones del dueño 2026-11-28» (flujo de campaña, QR y validación). |
| Otros bots | **No se modifican** (sitio web, chat en vivo, Facebook, Instagram). |

### Decisiones del dueño 2026-11-28 (campaña, QR, pedidos abiertos, fotos, icono) — respondidas por el dueño en el chat

**Horario.** El bot toma SIEMPRE el horario configurado en Sistema → Negocio y contactos (entre semana y fin de semana). Si está mal, se corrige ahí; el bot no tiene horas propias.

**Tope de 20 mensajes por día (R11).** Reinicia cada día. Si hay una **venta en progreso** el bot sigue; si no, se detiene. Al detenerse: **correo al admin** y, si es **dentro de horario**, además el **icono de sobre parpadeando** en la app. Venta en progreso = hay al menos un artículo ya confirmado por el cliente para el pedido; hoy el código solo reconoce «resumen esperando el sí» (pendiente ajustar cuando exista el artículo confirmado).

**Aviso en la aplicación (pendiente de construir).** Icono de **sobre ✉️** (distinto del icono de WhatsApp de redes), parpadeante, en todas las páginas, solo ROLE_ADMIN por ahora (como permiso configurable), solo **dentro del horario** cuando alguien pide una persona o llega al tope; **sonido configurable** (con o sin). Fuera de horario: solo correo (el correo sale siempre). Lleva a Sistema → WhatsApp.

**Flujo de la primera venta por WhatsApp con campaña vigente**
1. Con campaña vigente, el bot **primero explica la campaña** (de qué trata, meta, fechas, juguetes con precio de campaña, que el QR llegará a su correo y para qué sirve: acumular hacia la meta y pasarlo en su próxima compra para seguir sumando).
2. Luego el cliente empieza a pedir. **Cada artículo se valida antes**: si dice «quiero este» sin código ni nombre, el bot pregunta cuál; el cliente da el **código de barras o el nombre**, el bot propone UNO («¿es este?») y solo con su «sí» queda confirmado y se agrega a la venta. Así hasta terminar.
3. Se piden los datos del pedido (nombre, teléfono, **correo**, quien recibe, dirección, lugar de entrega). Se le explica **para qué es el correo**: ahí le llega el QR y su ticket; si da uno que no es, nunca le llegará.
4. Se le pregunta si **acepta el aviso de privacidad** («sí, acepto»). Sin aceptar: el pedido se hace, pero **no se crea QR ni persona de campaña**.
5. Resumen → «sí» → se crea el Apartado y, con la aceptación, se manda `campana` a la venta: el QR sale **por correo** (con el primer Apartado).
6. **El precio de campaña solo se da cuando el cliente ya cumplió la meta** (lo ya pagado, igual que en la tienda). En la primera venta se cobra normal.
7. **Precios con línea (como el ticket):** precio normal tachado y precio de campaña, solo a quien ya cumplió la meta.

**Cuánto lleva / ver QR (validación).** El bot **nunca** da el QR ni los puntos de «una persona» por su nombre. Primero se pregunta si el cliente de verdad quiere ver su avance o su QR; si sí, se valida con **teléfono o correo** (el nombre es solo cortesía y NO valida) o con que **pase su QR**. Con correo inválido pero teléfono correcto, **vale el teléfono**; si ninguno coincide con una persona o pedidos existentes, no se da nada. Antes de la venta los datos se pueden corregir; **ya hecha la venta quedan** y se consulta con los que se dieron. El correo **no se verifica con código** (decisión previa): por eso se explica para qué es.

**Pedidos abiertos por número.** Tope **3** Apartados abiertos por número; al pedir un 4.º se explica que debe terminar o cancelar uno pendiente. Hoy el bot **no tiene carrito**: el borrador (resumen esperando el «sí») vive en memoria y caduca; el stock **solo se descuenta al crear el Apartado**. Un resumen que nadie confirma no aparta nada; un Apartado ya creado sí aparta stock hasta que se cancele. Regla pedida: si un cliente vuelve otro día y tiene un Apartado abierto, el bot pregunta «¿seguimos con él o lo cancelamos?» y hace lo que diga, y luego agrega lo nuevo. ❓ Por confirmar: el bot cancelaría **solo los Apartados creados por el bot para ese mismo número** y **sin abonos**; con abonos o de otra persona, pasa con el admin (hoy el bot no cancela: anota el número y avisa — R21).

**Fotos (Fase 4).** ❓ Sin decidir si se manda la **imagen** o la **liga**. Las fotos que el cliente MANDA (descargadas desde Meta) se guardan y se **dan de alta en el limpiador nocturno** (`ReconciliacionImagenService.limpiarDiscoDia`); las del catálogo que el bot MANDA ya están registradas.

### Decisiones del dueño 2026-11-28 (segunda ronda) — «Ventas en curso del bot»

**Aviso de «piden a una persona».** Dentro del horario del negocio aparece en la app (sobre ✉️ parpadeante); fuera de horario va por correo. (El correo sigue saliendo siempre; ❓ confirmar si dentro de horario el dueño lo quiere SOLO en pantalla, sin correo.)

**Un lugar propio para lo que el cliente va pidiendo (nuevo).** Mientras el cliente pide por WhatsApp, cada artículo que **confirma** («¿es este?» → «sí») se guarda en una **venta en curso del bot**: una tabla aparte, **persistente** (sobrevive reinicios y se puede retomar otro día), que **NO descuenta stock**. Solo cuando el cliente dice «es todo» se piden los datos y se genera el Apartado con las **validaciones que ya existen** (stock, habilitado, imagen, precio de la base); **ahí** se descuenta el stock y la venta en curso se borra.
- Como pasa tiempo entre «lo agregué» y «es todo», **antes de crear el Apartado se vuelve a validar cada artículo guardado** (¿existe? ¿hay stock?). Si ya no hay, se le dice y no se vende.
- Si el cliente vuelve otro día y tiene una venta en curso, el bot **primero valida que sus artículos sigan existiendo** y luego pregunta «¿quieres seguir con lo que ya tenías?»; si dice que no, se vacía y se empieza de nuevo.
- **«Venta en progreso» (la excepción del tope de 20 mensajes) = existe una venta en curso con al menos un artículo confirmado.**
- Debe poder verse en la aplicación (pantalla dentro de Sistema → WhatsApp: «Ventas en curso del bot») por el administrador. ❓ Detalle de la pantalla por definir.

**El bot NO cancela.** Si el cliente quiere cancelar un pedido, el bot anota el número y manda un **correo URGENTE** al administrador («quiere cancelar el pedido N»); no se cancela solo (se mantiene R21; antes solo se avisaba, ahora el asunto dice URGENTE).

**Información de un artículo.** Cuando el cliente **no ha cumplido la meta** de la campaña, el bot da **código de barras, nombre y precio de venta** (sin precio de campaña). Al cumplirla: precio normal tachado + precio de campaña. ❓ Se asume que va con la imagen del artículo y esos datos de pie (no se confirmó la imagen).

**Validar quién es.** Se usa el **número de WhatsApp desde el que escribe** (Meta lo garantiza) para reconocer al cliente y su avance de campaña; además teléfono o correo dados en el chat, o su QR. Nunca por nombre.

### Decisiones del dueño 2026-11-29 (tercera ronda)
- **El botón Abrir/Cerrar negocio NO cuenta para el bot.** Manda solo el **horario configurado**: si el negocio está «cerrado» por el botón pero la hora cae dentro del horario, se trata como DENTRO de horario (correo **y** icono de sobre en la app). (Cierra la duda del hallazgo 5.)
- **Dentro del horario: correo + icono de sobre.** Fuera del horario: solo correo. Aplica a «piden a una persona» y a «llegó al tope de mensajes».
- **Tope de Apartados abiertos por número: 3** (ya es el valor por defecto en código). Al pedir el 4.º, el bot no crea otro y avisa que una persona se pondrá en contacto.
- **Tope de 20 mensajes por día, sin venta en curso:** el bot manda UNA vez al día «un administrador te seguirá atendiendo», manda el correo y deja la conversación marcada (icono dentro de horario). Antes se quedaba en silencio.

### Decisiones del dueño 2026-11-29 (cuarta ronda, tras la primera prueba en QA)
- **La campaña se menciona sola, sin esperar a que el cliente arme un pedido:** al saludar (primer mensaje) y cuando el cliente vuelve después de unas horas, el bot dice en una línea que hay una campaña y pregunta si quiere que se la explique; solo si dice que sí la explica; si no, sigue normal. Esto no depende de que el bot tome pedidos.
- **Pedir una persona FUERA de horario:** el bot NO insiste en que «no hay nadie». Dice que ya avisó al equipo y que en cuanto una persona vea su mensaje le responde por aquí; el correo sale igual (uno) y la conversación queda marcada para verla después. Si insiste, confirma que ya se avisó.

### Decisiones del dueño 2026-12-01 (datos del pedido, tras la prueba de «1000 piezas» en QA)
- **Los datos del pedido son los de Venta directa y nada más** (captura en `hexagonal/whatsapp/docs/venta-directa-datos-de-entrega.webp`): artículo y cantidad, nombre,
  **un solo teléfono de 10 dígitos**, **correo obligatorio**, nombre de quien recibe (siempre se pregunta si es el mismo u otro) y **lugar de entrega del select**.
- **No hay dirección abierta.** Solo las zonas del catálogo; el bot dice en qué lugares entrega y que un administrador se comunica para acordar la hora en la
  zona elegida. Al crear el pedido se avisa por correo (cliente y administrador).
- **«Link» (en Venta directa «Link de Facebook») = el link de WhatsApp del número que escribe.** No se pregunta.
- **Validar cada dato al recibirlo** (cantidad/stock, teléfono, correo) y que el «me falta…» diga el motivo; privacidad una sola vez, al final. Esto es lo que se construye.
- **Forma de pago:** el bot no la pide; el pedido nace Apartado y el administrador acuerda el pago (efectivo o transferencia).
- **Forma de pago y datos del cliente (R30):** por WhatsApp solo **Apartado** e **Ir pagando** (no se puede pagar por la API); el bot explica las dos y el cliente elige. Con Ir pagando no entra
  el precio de campaña. Datos obligatorios: **nombre, correo, teléfono y aceptar el aviso de privacidad**; opcionales (se preguntan al final): segundo nombre, apellido paterno y materno.
  Venta directa muestra el aviso «¿Registrar los datos del cliente?» igual en Contado, Apartado e Ir pagando.

- **Modo de prueba (R31):** mientras el WhatsApp sea de prueba, el bot solo atiende (IA y pedidos) al número de prueba; cualquier otro número recibe solo un saludo y llega un correo al correo
  registrado en la app (`whatsapp.aviso-email`) para contestarle a mano. En producción la lista va vacía = sin restricción.

### Plan de trabajo 2026-12-01 — flujo del pedido por WhatsApp (NADA construido todavía; no se implementa hasta que el dueño diga «hazlo»)

**Flujo acordado, paso a paso**
1. **Saludo.** Con campaña vigente, el sistema agrega la línea «🎁 Por cierto, tenemos la campaña…» (nombre y fechas) y ofrece explicarla. Si pide «explícame», se dice la descripción del dueño con sus marcadores.
2. **QR de la campaña.** El sistema revisa **por el número de WhatsApp** (nunca por nombre) si ya existe su código. Si existe, el bot sabe su avance y los precios que le tocan. Si no lo encuentra y el cliente dice «ya tengo mi QR», se le pide el código; propuesta: solo vale si es del mismo número, si no se avisa a un administrador por correo para validarlo a mano *(por confirmar con el dueño)*.
3. **Artículos.** Foto, nombre, precio y código de barras. Al confirmar cada uno se valida **en ese momento** que exista, se ofrezca y alcance el stock, con cantidad de 1 a 999 (si no alcanza, el sistema dice cuántas hay y no avanza). «¿Algo más?» hasta «es todo». Máximo 10 artículos distintos.
4. **Datos obligatorios, uno por uno y validados al recibirlos:** nombre, correo con formato válido, un solo teléfono de 10 dígitos. Si no vale, el sistema contesta con el motivo exacto; la IA no puede decir «anotado» ni pedir «¿es correcto?» sobre un dato inválido.
5. **Quién recibe:** se pregunta siempre si es el mismo nombre u otra persona.
6. **Entrega:** solo las zonas del catálogo (select «Lugar de entrega»), sin dirección abierta; se dice que en esos lugares se entrega y que un administrador se comunica para acordar la hora en la zona elegida. Nunca «hoy» ni «ahorita». (Recoger en el local solo si está en el catálogo.)
7. **Forma de pago:** solo **Apartado** (se paga completo de una vez) e **Ir pagando** (a abonos; puede ser sin anticipo). El bot explica las dos y el cliente elige. Con Ir pagando no entra el precio de campaña. Pago **solo por transferencia**: el bot da los datos bancarios (variables del VPS, nunca en el repositorio), el cliente transfiere y manda su **clave de rastreo**, que se guarda en el pedido. El pedido se finaliza y se le dice que una persona lo contactará cuando se valide la transferencia. Al dueño le llega un correo «valida este pedido pagado con transferencia» (monto y clave); revisa su banco y marca el pedido pagado, y al cliente se le explica qué pasó por WhatsApp o correo. La aplicación NO sabe cuándo cae un depósito (no hay conexión con el banco): la validación es manual.
8. **Datos opcionales, al final:** «¿quieres darnos también tu segundo nombre y tus apellidos?»; si dice que no, no se insiste.
9. **Resumen y «sí»** (lo manda el sistema con precios reales).
10. **Aviso de privacidad, una sola vez, al final y obligatorio.** Sin aceptarlo no se crea el pedido.
11. **Se crea el Apartado** (el stock se descuenta aquí, con validación final), salen los correos al cliente y al administrador y el link del pedido es el de WhatsApp del número que escribe.

**Modo de prueba (R31).** Variable `WHATSAPP_BOT_NUMEROS_DE_PRUEBA` (lista de números de 10 dígitos separados por coma; vacía = todos, como en producción). Números ajenos: solo el saludo «¡Hola! 💖 Gracias por escribirnos a Novedades Jade. En un momento una persona te atiende.» (una vez) y un correo al `aviso-email` para contestar a mano. Se le entrega al dueño el comando `kubectl set env` con su número para pegarlo en el VPS.

**Lo que el bot hace hoy y cambia (revisado contra `REGLAS_PEDIDO` y `ValidadorDeSolicitud`)**
| Hoy | Plan |
|---|---|
| El aviso de privacidad se comparte **antes** de pedir los datos | Al **final**, una sola vez, obligatorio |
| Pide «dirección completa con referencias» | Solo la zona del catálogo; un administrador acuerda la hora |
| «NUNCA pidas dinero ni comprobantes»; pago «efectivo o transferencia» | Solo transferencia; se pide la clave de rastreo |
| «Ir pagando» solo si el cliente lo dice; no se menciona | Se explican Apartado e Ir pagando para que elija |
| Quién recibe: «si es él mismo, usa su nombre» | Se pregunta siempre |
| Valida al final, con la marca `##PEDIDO##`; la IA conversa sin validar | Cada dato se valida al recibirlo; el «me falta…» dice el motivo |
| No hay paso del QR | Paso 2: revisar por número |
| No hay datos opcionales | Segundo nombre y apellidos, al final |
| No hay modo de prueba | R31 |

**Orden de construcción propuesto:** (A) modo de prueba + (B) validación dato por dato y entrega por zonas; (C) campaña, QR, opcionales y privacidad al final; (D) transferencia (necesita los datos bancarios y definir cómo se marca pagado).

**Avance 2026-12-01 (lo que ya está construido y lo que falta)**
- ✅ A — Modo de prueba (R31).
- ✅ B — Cantidad/stock: la IA escribe `##ARTICULO##` con la cantidad que dijo y el sistema valida; correo, teléfono (10 dígitos) y piezas con motivo exacto en el «me falta…»; quién recibe siempre se pregunta; entrega solo por zona (sin dirección).
- ✅ C (parcial) — aviso de privacidad al final y obligatorio; Apartado e Ir pagando explicados (con Ir pagando sin precio de campaña).
- ✅ Paso del QR (versión segura): si el número ya tiene código el bot lo usa; si el cliente dice que tiene QR y no hay avance para ese número, no se da precio de campaña y se pasa a una persona (`##HUMANO##`). Pregunta «¿ya tienes tu QR?» una vez al hacer un pedido sin avance.
- ✅ Orden del dueño (2026-12-01): primero los datos de ENTREGA (quién recibe, zona), luego forma de apartado, luego los de contacto (nombre —si es quien recibe no se repite—, teléfono, correo), luego los opcionales y al final la privacidad; después se crea el pedido.
- ✅ Datos opcionales (segundo nombre, apellido paterno y materno): se preguntan una vez al final y se guardan en el cliente sin registro (el borrador vive en memoria, no se rompió nada).
- ✅ D (versión inicial): al crear el Apartado el bot manda los datos para transferir (variables `WHATSAPP_BOT_TRANSFERENCIA_BANCO/TITULAR/CLABE/CUENTA`; sin CLABE ni cuenta no muestra nada) y pide la clave de rastreo; cuando el cliente la manda, el bot dice que una persona la valida y escribe `##HUMANO##` (llega el correo de «necesita a una persona» y el sobre ✉️).
- ⏳ Falta: correo propio «valida este pedido pagado con transferencia» con número de pedido, monto y clave; marcar el pedido pagado; identificar a la persona por correo, otro teléfono o código QR para acumular (ver dudas).

**Decisiones del dueño 2026-12-01 (respuestas):** el QR se valida por correo, otro teléfono o el código del QR (para acumular compras hechas con otro número); el código se valida estricto (formato fijo, nunca se repite ni se ejecuta lo que escriba el cliente); los datos bancarios van en variables del VPS; la fecha de entrega NO se pone por el bot ni por el admin al vender: la pasa el admin cuando entrega.

**Validación de la persona con compras/puntos en la campaña (decidido 2026-12-01, por construir).**
- Nunca se cree en «ya tengo compras»: siempre se valida. Cuándo se pregunta: si el cliente lo menciona antes («ya compré», «tengo promoción») se valida en ese momento; si no dice nada, el bot pregunta UNA vez antes de pedir los datos de contacto: «¿ya tienes compras o puntos en esta campaña?». Si dice que no, se piden los datos normales.
- Método principal: el cliente da un correo o un teléfono; el sistema lo busca y, si existe, manda un **código de 6 dígitos al correo registrado** de esa persona (al cliente solo se le muestra tapado, `a***@correo.com`). El cliente escribe el código en WhatsApp. No se muestra ningún monto ni dato (esto es una excepción deliberada a «no verificar el correo con código»: sirve para identificar a quien ya existe, no para dar de alta).
- Alternativas: el **código del QR** (largo e imposible de adivinar; solo se acepta con formato fijo, nunca se repite ni se ejecuta lo que escriba el cliente) y el **número de pedido del ticket** de una compra anterior. Si nada funciona, se pasa a una persona.
- Ya validado, se ofrecen los datos previos con el correo tapado («¿usamos tus datos de siempre?»); si dice que no, se piden de nuevo.
- El bot no puede leer una foto de QR; puede recibir el código escrito (el texto bajo el QR).
- Transferencia: se pide la clave de rastreo o la foto del comprobante (lo que el cliente pueda); la foto pasa a una persona y queda en la conversación. No se lee la imagen con IA: aun con la clave correcta solo el dueño confirma el depósito en su banco.

**Carrito del bot (decidido y construido 2026-12-01).** El cliente pregunta por artículos y el bot muestra algunos; al elegir uno, SIEMPRE se dicen nombre, precio y **código de barras** y se pide confirmación; con el «sí» se agrega (`##ARTICULO##`). Con «es todo» el bot escribe `##CARRITO##` y el SISTEMA muestra los productos (nombre, cantidad, precio, código de barras y total) y pregunta «¿estás seguro?». Para quitar uno: confirma con datos completos y escribe `##QUITAR{"ref":N}##`; el sistema dice cómo queda el pedido. Solo con el «sí» al carrito se pasa a los datos de entrega/contacto.
**Carrito dirigido por el sistema (2026-12-01, R32):** código de barras con o sin cantidad y «es todo» se resuelven con reglas fijas antes de la IA; la IA conversa y atiende lo demás (nombres, dudas, datos).
**Regla de la meta (revisada contra el código, 2026-12-01).** El avance es lo **PAGADO** entre las fechas de la campaña (contado y abonos de Apartado/Ir pagando), de cualquier producto, juguetes ya pagados incluidos; un Apartado sin pagar no suma; los juguetes de la MISMA compra con la que se quiere cumplir la meta no cuentan para cumplirla (`ReglasCampana.califica`). **Cambio del dueño 2026-12-01:** la persona se reconoce por su **teléfono, su correo o su QR**, aunque el nombre cambie: se suman los pedidos ligados a ella, a su cliente (registrado o sin registro) y los de cualquier cliente sin registro con su mismo teléfono (últimos 10 dígitos) o su mismo correo. Antes solo sumaban los ligados o del mismo cliente, y cada venta sin cliente guardado crea un cliente sin registro nuevo, por eso un teléfono con varias ventas no acumulaba.

**Por confirmar con el dueño:** (1) cómo se prueba la identidad al buscar por correo/otro teléfono sin dar datos de otra persona (propuesta: solo decir «encontré tu registro», sin montos); (2) en el pago por transferencia, si el pedido se marca pagado completo o parcial al validarlo y si en Ir pagando se registra como un abono; (3) los datos bancarios que se guardarán en variables del VPS.

## 3. Fases
### Fase 0 — Conexión ✅
- [x] Back y front en `dev` y `qa`; migración corrida en QA; variables cargadas; webhook verificado con Meta.
- [x] Pantalla Sistema → WhatsApp (lista, chat, ventana de 24 h, plantillas, tomar/devolver al bot).
- [x] Prueba real: el mensaje entra y el bot contesta.

### Fase 1 — Horario, correo e imagen 🟡
- [x] Horario de atención (R12), aviso por correo (R13), solo artículos con imagen (R14), entregas/ubicación/privacidad (R15).
- [x] Pruebas temporales con datos simulados (35/35).
- [x] Revisión independiente (agente revisor, 2026-11-27): 12 hallazgos. Corregidos: 1 (aviso repetido fuera de horario), 2 y 3 (promesas y contradicciones del prompt de entregas), 4 (correo en hilo aparte + tiempos SMTP en dev), 8 (motivo correcto), 9 (horario con caché de 1 min), 10 (asunto limpio), 11 (ligas de la tienda por ambiente), 12 («¡Hola!» solo la primera vez). Sin corregir, ver abajo.
- [ ] Subir a `dev` y `qa` (solo cuando el dueño diga «sube»).
- ❓ **Botón «Abrir/Cerrar negocio» (hallazgo 5):** hoy el bot usa solo la hora de apertura y cierre. Si el dueño cierra el negocio a mano un martes a las 12:00, el bot sigue pasando conversaciones a una persona; y si lo abre fuera de horario, dice que no hay nadie. ¿El bot debe respetar también ese botón?
- ⚠️ **Catálogo recortado (hallazgo 6):** el bot lee las primeras 1000 variantes con stock y filtra por imagen después; con más de 1000 con stock, algunas con imagen podrían quedar fuera. Arreglo: consulta propia con `EXISTS` imagen. Pendiente, bajo riesgo hoy.
- ⚠️ Hallazgo 7: si no hubiera repositorio de imágenes (solo pasa en pruebas) se muestra todo; si la consulta falla, el bot recibe «Catálogo temporalmente no disponible».
- [ ] En QA con mensajes reales: dentro y fuera de horario, correo, artículo sin imagen.
- [x] **Ajuste tras la prueba de QA del dueño (2026-11-27, R22):** el bot confundía «¿dónde te ubicas?» con las zonas de entrega y decía que no había ubicación. Ahora lee dirección, mapa, horario y redes del negocio (solo lectura, caché 1 min), separa ubicación de entregas en las reglas, y la presentación vive en una sola constante (`PoliticaDeRespuestaWhatsapp.PRESENTACION`, hoy «Soy la ayuda virtual de Novedades Jade 💖», ya sin «asistente automático»).
- [x] **Presentación decidida (2026-11-27):** «Te atiende Jade, la asistente virtual de Novedades Jade 💖» (constante `PRESENTACION`). Ubicación («dónde te ubicas / tienes local / algo físico») y entregas («dónde entregas / zonas / envíos») se separan; los datos del negocio y las redes se dan siempre, esté abierto o cerrado.
- [ ] En QA: con la dirección capturada, «¿dónde te ubicas?» da dirección + mapa + horario sin listar zonas; «¿entregan en Tejupilco?» da las zonas; el token de WhatsApp vigente (si falla el envío, el bot se vuelve a presentar en cada mensaje).

### Ajuste 2026-11-28 — Ventana de 5 min y retomado automático ✅ (sin subir)
- [x] `whatsapp.bot.pausa-minutos` pasa de 30 a **5** (R10). [x] Job `WhatsappRetomarJob` cada 60 s que retoma las conversaciones con pausa vencida y contesta el último mensaje sin responder (R23). Detalle de decisiones en el README del dominio.
- ❓ Las pruebas P-131 y P-140 de `PRUEBAS_BOT_WHATSAPP.md` hablan de 30 min: quedaron viejas (ver `TESTS_PENDIENTES.md`).

### Fase 2 — El bot genera el Apartado 🟡 (construida el 2026-11-27, sin subir)
- [x] Flujo: identificar artículo → confirmar → pedir datos → confirmar correo → resumen → crear (R16 a R19). El modelo solo propone (`##PEDIDO{..}##`); el sistema valida, arma el resumen con precios de la base y espera el «sí» (regla fija, no IA).
- [x] Crear el pedido con el servicio real de ventas (`saveVentaDetalle`, nunca un INSERT ni un endpoint nuevo), tipo Apartado, con datos de entrega y observaciones (R18, R19).
- [x] Ticket al cliente y correo al administrador; error → no se crea + correo con lo ocurrido (R20).
- [x] El precio de catálogo siempre de la base (el cobro final puede bajar por campaña o precio de grupo y lo que se informa al cliente al final, el ticket y el correo al dueño es lo REAL que cobró el servicio); valida existencia, habilitado, no interno, **imagen** y stock; sin dinero.
- [x] Reutilizar los datos de un teléfono que ya los dio (se le proponen al cliente para confirmar; se reutiliza su registro de cliente sin cuenta).
- [x] Cancelar: pide el número, lo anota y avisa por correo (R21). *(Se adelantó de la fase 3 porque costó poco.)*
- [x] Probado con programas temporales: 178 comprobaciones del dominio y los servicios con puertos falsos (+5 de adaptadores), y de punta a punta con el back completo arrancado sobre H2 (crea el Apartado de verdad con `VentaServiceImpl`).
- [x] Revisión independiente de la fase 2 (2026-11-27): hallazgos **corregidos** el mismo día, cada uno con su prueba temporal:
  - C1 resumen sin leer / sin salir (borrador solo si el resumen salió ENVIADO, hora de envío y «sí» anterior ignorado) ✅
  - I1 total y líneas reales en ticket, «¡Listo!» y correo; precio que cambió → se vuelve a proponer sin correo de error ✅
  - I2 sin número de piezas ✅ · I3 «sí» con resumen perdido → texto fijo + regla «NUNCA digas que quedó hecho» ✅
  - I4 «?» nunca confirma, máximo 8 palabras, ambiguo conserva el borrador ✅ · I5 borrador descartado al pausarse el bot ✅
  - I6 tope `whatsapp.bot.max-apartados-abiertos` (0 = sin tope) ✅ (ver ❓ abajo) · I7 datos previos solo del mismo número de WhatsApp y enmascarados ✅
  - M1 máximo 10 líneas y resumen que cabe en 4096 ✅ · M2 enteros limpios ✅ · M3 correos asíncronos y sin nombres en el log ✅
  - M4 «ref» en todas sus formas ✅ · M5 gana la persona y el JSON debe ir pegado a `##PEDIDO` ✅ · M6 (fase 1) el tercer intento también recibe el aviso corto ✅
  - M7 número no mexicano sin bucle, vendedor determinista, `CerebroWhatsappAdapter` con `Clock` ✅ · M8 fallo fuera de horario, `descartado()` borrado, README/plan corregidos ✅
- [x] Verificación del revisor (13/16 bien) y cierre de lo que faltaba: I5 completo (también al contestar o «Tomar» desde la pantalla), N1 (un «sí» temprano recibe «responde solo SÍ», nunca silencio), N2 (correo con «*» rechazado), N4 (estado sin distinguir mayúsculas) y documentación coherente (M3, N3) ✅
- [ ] Segunda revisión independiente (si el dueño la quiere).
- [ ] Subir a `dev` y `qa` (solo cuando el dueño diga «sube»). **Interruptor apagado por defecto:** en QA poner `WHATSAPP_BOT_PEDIDOS_HABILITADO=true` (y, si se quiere, `WHATSAPP_BOT_USUARIO_ID` con la cuenta que figura como vendedor; con 0 se usa la primera ROLE_ADMIN activa).
- [ ] En QA con mensajes reales y la IA de verdad: flujo completo, un teléfono que ya pidió antes, lugar fuera de la lista, artículo sin imagen, cantidad mayor al stock, correo saliendo de verdad.

**Decisiones de diseño tomadas (reversibles) y preguntas para el dueño:**
- ❓ **Campaña / precio de grupo:** `saveVentaDetalle` puede bajar el precio por una campaña vigente o por un grupo de precio por cantidad. El resumen muestra el precio de catálogo; el «¡Listo!», el ticket y el correo al dueño muestran las líneas y el total REALES que cobró el servicio (y el mensaje dice que «te quedó mejor por una promoción»). El cliente puede ver dos totales; se pulirá en la fase 3 (campañas). ¿Está bien mientras tanto?
- ❓ **Número de WhatsApp reasignado (N3):** con `usarDatosPrevios` el nuevo dueño del número vería el correo/dirección de la persona anterior (al modelo van enmascarados; los reales solo salen en el resumen que confirma). Riesgo conocido, sin cambio. ¿Se acepta?
- ❓ **Tope de Apartados abiertos por número (hallazgo I6):** `whatsapp.bot.max-apartados-abiertos` (`WHATSAPP_BOT_MAX_APARTADOS_ABIERTOS`) está en **0 = SIN tope**: hoy un solo número podría apartar todo el stock, porque los Apartados no caducan y el ticket sale a un correo sin verificar. **Recomendación: 3.** ¿Qué valor pone el dueño?
- ❓ **Recoger en el local:** no se pide dirección. ¿Está bien, o se pide igual el nombre de quien recoge? (Hoy sí se pide «quién recibe»; el bot usa el nombre del cliente si es él.)
- ❓ **Correo sin verificar:** el cliente confirma su correo en la conversación, pero no con un código. El ticket sale a ese correo. ¿Se acepta o se quiere verificarlo (más fricción)?
- ❓ **Cancelar:** el bot no comprueba que el pedido sea de esa persona (no da información de pedidos). El administrador revisa antes de cancelar. ¿Está bien?
- ❓ **Cuánto dura el resumen:** 30 min (`whatsapp.bot.pedido-vigencia-minutos`). ¿Más o menos?
- Borrador del pedido en memoria (no en tabla): si el servidor se reinicia a media conversación, el cliente repite su «sí». Se evitó una migración. Si se quiere que sobreviva a reinicios, hace falta una tabla.
- El pedido lleva como «vendedor» la cuenta ROLE_ADMIN activa con el id más bajo (o `WHATSAPP_BOT_USUARIO_ID`). Un Apartado no genera venta, solo valida que exista. ¿Se quiere una cuenta propia del bot?
- Un correo de aviso al administrador por cada pedido (a `CHAT_ADMIN_EMAIL`, el mismo del aviso de «necesita una persona»). Los administradores con cuenta no reciben copia.
- El mensaje del pedido (resumen y confirmaciones) lo escribe el sistema con texto fijo, no la IA: se ve menos «conversacional» a cambio de que precio y confirmación nunca dependan del modelo.

### Pendiente anotado 2026-11-28 — Aviso dentro de la aplicación cuando piden a una persona ⏳
Pedido del dueño (no está construido). Como no está todo el día en la pantalla de WhatsApp, debe verse en **cualquier página** de la app:
- Un **icono propio que parpadea**, **distinto** al icono de WhatsApp de las redes sociales que ya existe (junto a Facebook/Instagram), para no confundirlos: ese es el link al WhatsApp del negocio; este es «hay un mensaje que necesita a una persona».
- Aparece **solo cuando es dentro del horario del negocio** y una conversación pide a una persona (el bot se aparta y la conversación queda marcada, `requiere_atencion`). **Fuera de horario NO sale el icono: llega solo el correo** (el correo ya sale siempre, una vez por conversación marcada).
- Al tocarlo lleva a **Sistema → WhatsApp**; deja de parpadear cuando se atiende la conversación (`Marcar atendida` / se contesta).
- **Sonido configurable** (con sonido o sin sonido): cada persona elige; **debe ser una opción, no fijo**.
- **Solo para ROLE_ADMIN por ahora.** Ojo: queda como permiso configurable (Gestión de roles) para abrirlo a otros roles después, no como `if (esAdmin)` fijo.
- Hace falta: un endpoint ligero que diga cuántas conversaciones esperan a una persona (el front lo consulta cada pocos segundos, como la lista), el icono en el navbar/layout, y la preferencia de sonido (por persona, guardada; ver `preferencia_filtro` como ejemplo de preferencias por usuario).

### Pendiente anotado 2026-11-28 — Saber qué pedido vino de WhatsApp y llegar a su conversación ⏳
Pedido del dueño: poder **diferenciar un pedido hecho por WhatsApp de uno hecho de otra forma** para darle seguimiento (¿lo va a querer o no?) y, **desde el pedido, un link que abra la conversación** de WhatsApp de ese cliente.
- Hoy el pedido del bot ya lleva `observaciones` = «Pedido hecho por WhatsApp +número» y el campo «link» con la liga directa al WhatsApp del cliente; el administrador recibe el **correo de la venta** (`NotificacionesDePedidoPort.ventaAlAdministrador`) cada vez que el bot crea un Apartado.
- Falta: una marca de origen clara (etiqueta «WhatsApp» en la tarjeta y el detalle del pedido, filtro por origen) y el botón «Ver conversación» que lleve a Sistema → WhatsApp con ese número abierto (hace falta un endpoint que dé el id de la conversación por teléfono, y que la pantalla abra una conversación por parámetro).

### Fase 3 — Campañas y cancelación 🟡 (campaña construida el 2026-11-28, sin probar con la IA real; R25)
- [ ] El bot explica la campaña vigente. ❓ Aplicar el precio de campaña solo si la persona ya cumple la meta (se busca por teléfono). Revisar `hexagonal/campana` antes.
- [ ] Cancelar: pedir el número de pedido, anotarlo y avisar al administrador (el bot no cancela).

### Fase 4 — Fotos ⏳
- [ ] El bot manda la foto del artículo con pie (nombre, precio) para confirmar «¿es este?». Solo dentro de las 24 h.
- [ ] Mostrar en la pantalla las fotos y audios que manda el cliente (cuidar el limpiador nocturno de imágenes).

### Fase 5 — Plantillas, pago y producción ⏳
- [ ] «BAJA»: que un cliente pueda dejar de recibir promociones (antes de aprobar la plantilla de promoción).
- [ ] Mandar a aprobación las plantillas (autorización del dueño). Método de pago en Meta.
- [ ] Producción: migración → variables → despliegue (el número tiene **una sola** URL de webhook).

## 4. Acciones del dueño
- [ ] Poner el horario en Sistema → Negocio y contactos: apertura 10:00, cierre 18:00. ⚠️ El mismo horario cierra solo el negocio a esa hora.
- [ ] Verificar que `CHAT_ADMIN_EMAIL` apunta a su correo (por defecto `admin@novedades-jade.com.mx`).
- [ ] Confirmar que el token cargado es el **permanente** (Usuarios del sistema), no el temporal de 24 h.
- [ ] Agregar el método de pago en Meta cuando quiera usar plantillas.

## 5. Cómo se trabaja (agentes)
1. **Agente desarrollador (Sonnet)** construye una fase en una copia aislada del repo y la documenta.
2. **Agente revisor (independiente)** revisa sin haber visto las pruebas del desarrollador; no edita, solo reporta.
3. Se corrigen los hallazgos, se pasan las pruebas y **solo entonces** se pide «sube».
4. La validación final es en QA con mensajes reales.

### Decisión 2026-12-01 — orden de la búsqueda y la compra
**R34 — Orden de la búsqueda y de la compra (2026-12-01, pedido del dueño).**
1. **Qué busca el cliente.** No existe un dato «niño/niña» en los productos. Lo que pide («carros para niño») se busca en el nombre, la descripción y la categoría de lo que SÍ se ofrece (filtro de la tienda). Si un producto está dentro de la categoría Juguetes, es correcto que salga aunque no sea un juguete de verdad. Para que «carro de niño» encuentre algo, el artículo lo debe decir en su nombre o descripción (ej. «hot wheels» sin la palabra «carro» no sale). Si no hay nada: «De momento no contamos con eso…», sin afirmar nada.
2. **Pidió uno por nombre o código** («quiero el carro X», «quiero 1 con este 8151…», «quiero 1 bolsa tote bag»): el sistema (no la IA) identifica el artículo (`LecturaDeCompra.codigoDeLoMostrado` lee los renglones que el bot acaba de mostrar; solo si dijo «quiero/dame/me llevo…», preguntar un precio no agrega nada) y confirma cuál es.
3. **Si dijo la cantidad** («1», «2», «uno», «dos»): NO se vuelve a preguntar; se muestra el artículo con precio, cantidad y el cálculo (total).
4. **Si no dijo la cantidad:** «¿Cuántas piezas quieres?» (un «sí» = 1).
5. **Después** siempre: «¿Quieres algo más?». Si dice que sí, se le pregunta qué más busca; si dice que no («es todo»), se muestra el carrito y sigue el flujo de datos. Nunca se piden datos mientras el carrito esté vacío ni antes de preguntar si quiere algo más.
6. **Nunca se da por hecho** que no quiere más, que el que recibe es el cliente, ni un nombre que no dio en esta compra.

**Avance 2026-12-01 (segundo arreglo, después de que en QA la IA volvió a pedir datos con el carrito vacío):** ver README de `hexagonal/whatsapp`, R34,
«Construido». Resumen: el sistema ya pregunta cuál cuando un código lo comparten varias opciones (antes eso caía en la IA), reconoce el artículo mostrado
en cualquier formato y por nombre parcial, y un candado descarta cualquier respuesta de la IA que pida datos con la venta en curso vacía.
Pendiente: buscar por nombre en TODO el catálogo (hoy solo se reconoce por nombre lo que ya se le mostró al cliente en sus últimos 13 mensajes o lo
que la IA nombró en su respuesta).

**R34-b (2026-12-01, pedido del dueño): SIEMPRE se confirma el artículo antes de agregarlo.** El sistema muestra «¿Es este el que quieres?» con nombre, precio y código de barras (nunca el ID) (y, si ya dijo cuántas piezas, el cálculo cantidad × precio = total, sin volver a preguntar la cantidad). «Sí» lo agrega y pregunta «¿Quieres algo más?»; «no» pregunta cuál quiere entonces. Si un mismo código de barras tiene varios artículos a la venta (distinto color/talla, o hasta repetidos por error), se muestran 3 numeradas 1, 2, 3… (el ID real del artículo NUNCA se le dice al cliente: es fácil de adivinar; el sistema lo guarda internamente) y el cliente elige por número o color/talla; después se confirma ese. Si el artículo no se puede vender (sin foto, sin stock…) solo se dice «De momento no contamos con este producto», sin explicar el motivo. Código: `PedidoPorWhatsappService.conArticuloElegido` / `confirmacionPendiente`, `TextosDePedido.confirmaArticulo` / `cualOpcion`, `LecturaDeCompra.eleccionPorId` / `esNegacion`.

## Idea 2026-12-01 — ¿Entrenar una red neuronal para que el bot aprenda? (consulta del dueño)

**Pregunta:** el bot reconoce «hola», «ola», «hoolaaa» como saludo pero «gola» no; ¿se puede entrenar una red neuronal para que vaya aprendiendo sola y no haya que modificar el bot cada vez?

**Respuesta / decisión: NO se entrena una red propia. Se hace esto, en este orden:**

1. **(Siguiente a hacer) Que la IA decida cuándo es un saludo, no una lista de palabras.** El problema no era que el modelo no entendiera «gola»: la IA ya lo entiende. Lo que falló fue `ContextoDeCampana.esSaludo`, una lista fija de palabras que decide si se anuncia la campaña. Cambio propuesto: la respuesta de la IA lleva una marca interna `##SALUDO##` cuando el cliente saludó (igual que `##PEDIDO##`, `##FOTO##`…), `InterpreteDeMarcas.limpiar` la quita, y el sistema anuncia la campaña (R25) al ver la marca. La lista de palabras se queda solo como respaldo si la IA falla. Con esto «gola», «wenas», «qué onda» funcionan sin tocar código.
2. **Cuaderno de lo que no entendió.** Guardar los mensajes que hicieron escalar a una persona o pedir «¿me lo repites?» y revisarlos cada semana; lo que se repite se agrega como ejemplo en las instrucciones de la IA (`ChatbotWhatsappService`). El bot «aprende» pero el dueño decide qué.
3. **Ejemplos de cómo vender** en las instrucciones (estilo, respuestas a objeciones, cuándo ofrecer la campaña), como se le enseña a un vendedor nuevo.
4. **Fine-tuning de un modelo: solo más adelante** y solo si se juntan miles de conversaciones buenas ya revisadas. Hoy no hay datos suficientes.

**Por qué no una red entrenada ahora:** necesita miles de conversaciones etiquetadas, cuesta dinero y hay que reentrenarla cada vez que cambia algo; y un modelo **no aprende solo** de hablar con clientes (si lo hiciera, podría aprender cosas malas, p. ej. que un cliente le enseñe algo falso).

**Estado:** el punto 1 está propuesto y pendiente de que el dueño diga «hazlo». Los puntos 2 a 4 quedan como ideas. Mientras tanto, los errores de dedo más comunes del saludo («hols», «hoal», «holis», «hol», «hla», «olas») ya se agregaron a la lista (2026-12-01).

## Decisión 2026-12-01 — Cómo se piden el nombre, el segundo nombre y los apellidos (acordado con el dueño, sin código todavía)

No se adivina el nombre a partir de las palabras que escribió el cliente («Abel Tiburcio Felipe» puede ser 1 nombre + 2 apellidos o 2 nombres + 1 apellido). Se **pregunta**, en este orden, después de «es todo» y de confirmar el carrito:

1. **¿Quien hace el pedido es quien lo recibe?**
   - **Sí, soy yo** → se pide UNA identidad (pasos 2 a 5) y sirve para el pedido y para recibir; no se vuelve a pedir en los datos de contacto.
   - **No, lo recibe otra persona** → primero el nombre de quien recibe (pasos 2 a 5 para esa persona) y después los datos de contacto de quien hace el pedido (también pasos 2 a 5, si no son los mismos).
2. **Nombre** (solo el primer nombre).
3. **«¿Tienes segundo nombre?»** → si dice que sí, se le pide; el nombre queda «nombre + segundo nombre» en sus campos separados (`nombre`, `segundoNombre`).
4. **«¿Quieres ingresar tus apellidos?»** (opcional) → si dice que sí:
5. **Apellido paterno** y después **apellido materno** (`apellidoPaterno`, `apellidoMaterno`), cada uno por separado. Si dice que no, no se insiste.

Después siguen, como ya estaban: lugar de entrega, Apartado / Ir pagando, teléfono, correo, nota opcional y aviso de privacidad al final.

- No cambia el modelo de datos: la marca `##PEDIDO{}##` ya trae `nombre`, `segundoNombre`, `apellidoPaterno`, `apellidoMaterno` y `recibe`.
- Se cuida que NO se vuelva a pedir algo que ya dio (nombre, apellidos, teléfono o correo).
- ~~Pendiente de decidir~~ **Decidido por el dueño (2026-12-01): pasos fijos del sistema.** 🟡 Construido (sin subir): **R35** en el README de `hexagonal/whatsapp`.

**Cómo quedó (R35, 2026-12-01) 🟡**
- Una máquina de estados por cliente, en memoria, que corre antes que la IA: `PreguntasDeIdentidad` (dominio, Java puro), estado `IdentidadDelPedido`, pasos `PasoDeIdentidad`, textos en `TextosDePedido`.
- Arranca con el «sí» al carrito (nunca sin artículos ni sin carrito aceptado). Orden: ¿tú lo recibes? → (si no) nombre de quien recibe → tu nombre → ¿segundo nombre? → ¿apellidos? (opcional) → paterno → materno.
- **Regla para no adivinar:** si en «tu nombre» escribe varias palabras, se guarda todo como nombre y se pregunta «¿ahí ya vienen tus apellidos?»: sí → se termina; no → no se pregunta segundo nombre y sí los apellidos. Nada se parte a mano.
- Al terminar el sistema confirma lo anotado y pregunta el lugar de entrega; la IA sigue con forma de apartado, teléfono, correo, nota y privacidad. Los campos de identidad de `##PEDIDO##` los pone el sistema.
- Respuestas inesperadas: una pregunta o «espera» → texto fijo + la misma pregunta; quitar/vaciar/cancelar/otro artículo/una persona → la máquina se pone en pausa y retoma con el siguiente «sí» al carrito sin repetir lo ya dado.
- ⏳ Pendiente: ofrecer «¿Sigues siendo …?» con los datos de un pedido anterior (falta que `DatosConocidosPort` traiga segundo nombre y apellidos y decidir el riesgo del número reasignado); actualizar los apellidos de un cliente sin registro reutilizado.
- [ ] Probar en QA (ver la guía paso a paso que se le dio al dueño el 2026-12-01).

## Avance 2026-12-02 — Fase A (estado persistente) construida, sin subir
Plan completo y orden de fases (A estado persistente → B precio/meta → C pasos fijos → D meta sí/no y correo → E búsqueda/escalada → F menores): ver el plan aprobado del 2026-12-02.
Fase A hecha: tabla `whatsapp_estado_compra`, `EstadoDeCompraPort`, borradores persistentes. Falta correr la migración en una base desechable y luego en QA.
Decisiones del dueño del 2026-12-02: la meta se evalúa al aceptar el carrito o si pregunta (contando lo ya pagado + este pedido); Ir pagando nunca lleva campaña ni tachado; «¿ya cumplí?» solo sí/no; productos validados contra la base antes de cualquier venta.

## Avance 2026-12-02 — Fase B (precio y meta) construida, sin subir
Meta calculada al aceptar el carrito (lo pagado + el carrito), todo precio de venta mientras arma, sin avisos de campaña, Ir pagando real (FIADO, sin campaña, con aviso al elegirlo), un solo formateador de precio. Ver R38 y R19 del README. Falta: «¿ya cumplí?» sí/no (Fase D) y probar en QA.

## Avance 2026-12-02 — Fase C (pasos fijos de datos) construida, sin subir
Lugar numerado, forma de pago 1/2, teléfono, correo con confirmación, nota y privacidad los pregunta el sistema; el resumen lo arma el sistema y guarda su borrador; cambiar cualquier dato regresa al resumen; un «no» o una pregunta ya no borran el resumen; la IA ya no puede pedir datos ni escribir resúmenes. Ver R39. Falta probar en QA.

## Avance 2026-12-02 — Fase D (meta sí/no y avance en correo/ticket) construida, sin subir
«¿Ya cumplí?» lo contesta el sistema solo sí/no y calcula la meta en ese momento; la IA ya no ve ni da el avance; el ticket al cliente y las observaciones del pedido llevan lo pagado, la meta y lo que falta. Ver R40.

## Avance 2026-12-02 — Fase E (búsqueda difusa, pedir persona, fail-closed) construida, sin subir
Ver R41. Falta: Fase F (menores) y probar todo en QA.

## Avance 2026-12-02 — Fase F (pendientes menores) construida, sin subir
##SALUDO##, datos del pedido anterior sin enseñar nada sensible, apellidos de cliente reutilizado, precio por cantidad en carrito/resumen y endpoint de ventas en curso. Ver R42. Pendiente: pantalla Angular de ventas en curso, promociones antes del mensaje final, H15 (categoría de la lista de campaña) y H16 (miniaturas de QA).

## Corrección 2026-12-02 (dueño): el bot de WhatsApp no determina ni inventa descuentos
Se quitó el precio de grupo por cantidad y el tachado del descuento propio del bot: solo precio de venta establecido, y precio de campaña únicamente con campaña activa + meta. Los descuentos se aplican en el front/página web. No se tocó ningún otro bot.

### Corrección 2026-12-02 (2): el precio por cantidad SÍ se muestra
El dueño aclaró que el precio de grupo ya viene de su configuración y el bot lo debe mostrar tachado (`~venta~ *grupo*`), solo en artículos de un grupo y cuando el carrito junta el mínimo; aplica también en Ir pagando; con campaña gana el más bajo. Sigue sin mostrarse el 💲 descuento propio. Ver README R42 / TESTS_PENDIENTES.

## Plan 2026-12-10 — revisión del bot completo y «entendedor de frases» (por /goal)
Análisis del embudo saludo → pedido (12 etapas), huecos sin prueba (sobre todo el pedido real, pagos, correo/QR y post-venta) y lista de /goal G1–G13:
ver `PLAN_ENTENDEDOR_DE_FRASES_BOT_WHATSAPP_2026-12-10.md` (sección 0b, con el estado de cada /goal). Pendiente de corregir en este README: R16/R35 («estado en memoria») y R20b («3» vs «apagado (0)») están desactualizados.

