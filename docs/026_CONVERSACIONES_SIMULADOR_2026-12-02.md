# Conversaciones del simulador de WhatsApp — QA, 2026-12-02 (con «quién contestó» exacto)

Cinco pruebas corridas contra QA con números ficticios nuevos (…136 a …140) y artículos reales. Cada respuesta trae lo que devolvió el simulador: **quién contestó** (campo `quien`) y la **traza** (qué pasos hubo). Sustituye a la versión anterior de este documento, que tenía las etiquetas deducidas.

## Cómo leer «Quién contestó» y la traza
- **IA** = el modelo escribió la respuesta. **SISTEMA** = una regla fija contestó, sin IA.
- Traza: `IA` (se llamó a la IA) · `SISTEMA:pedido` (una regla del carrito/pedido envió el texto) · `SISTEMA_ANEXO:campana` (el sistema pegó la línea de la campaña) · `IA_RETOCADA:…` (el sistema le cambió partes a lo que dijo la IA) · `IA_DESCARTADA:…` (el sistema tiró lo de la IA).
- ⚠️ **Límite conocido del campo `quien`:** cuando la traza dice `IA, SISTEMA:pedido` el texto final es una plantilla del sistema, pero **la IA fue consultada antes** y casi seguro fue ella quien le dijo al sistema qué artículo confirmar. El campo lo marca como «IA». Hay que corregirlo para que diga «SISTEMA tras consultar a la IA». Mientras tanto, **la traza manda sobre la etiqueta**.
- La IA **no es determinista**: la misma pregunta, en dos corridas, dio listas distintas (compara P1 con la prueba …100 del 2026-12-02 y con P3).

## Orden en que decide el bot (leído del código, `RecibirMensajeWhatsappService`)
1. Reglas fijas del sistema, sin IA: pedir una persona, retomar compra, cantidad, código de barras, «quiero + nombre», quitar artículo, resumen, datos para pagar, cambiar un pedido.
2. Si ninguna aplica, contesta la IA, y lo que dice pasa por filtros del sistema.
3. Una persona solo entra si el cliente la pide o si la IA falla seguido.

## Datos reales del catálogo (`GET /catalogo`)
| id | Nombre | Precio | Stock | Código de barras |
|---|---|---|---|---|
| 267 | Bolsa cartera Cafe | $400 | 1 | LCC-368 |
| 171 | Bolsa cartera sin color | $400 | 1 | LCC-341 |
| 564 | Bolsa cerezas Blanca | $550 | 1 | YDBL112 |
| 567 | Cross body cafe | $450 | 1 | 1064 |
| 734, 735, 737, 738 | Cartera carne / cafe / talla bolsa cafe / negra | $250 | 1 c/u | **CHC-002#** (los cuatro) |
| 777 | Cartera cafe | $270 | 1 | CLC-002 |
| 592, 593, 594 | Bandolera Cafe fuerte / Cafe / Beish | $400 | 1 c/u | **0706202693436** (los tres) |

Los códigos repetidos son un dato de la base, no del bot.

## P1 — Pregunta con «?» y luego «quiero 1» (el caso que falló al principio)
Número 5215500000136 · Objetivo: Pedir la «Bolsa cartera Cafe» (id 267, $400, LCC-368). · **Resultado: ❌**

| # | Cliente | Bot (texto exacto) | Quién contestó | Traza |
|---|---|---|---|---|
| 1 | Hola | ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué puedo ayudarte hoy?<br><br>🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique? | **IA** | IA, SISTEMA_ANEXO:campana |
| 2 | Hola | ¡Hola de nuevo! 😊 ¿En qué puedo ayudarte hoy? | **IA** | IA |
| 3 | Tienes la Bolsa cartera Cafe? | ¡Sí! Tenemos varias opciones de cartera y bolsa café:<br><br>1. **Cartera** (código de barras: CHC-002#) - Precio: $250 MXN<br>2. **Bolsa coach color café** (código de barras: CHC-002#) - Precio: $250 MXN<br><br>¿Te gustaría apartar alguna de estas? 😊 | **IA** | IA |
| 4 | quiero 1 | ¡Claro! ¿Es esta: Cartera (código de barras: CHC-002), $250 MXN? 😊 ¿Cuántas piezas? | **IA** | IA |
| 5 | es todo | Todavía no llevas ningún artículo 😊 Dime cuál te gusta y lo agrego. | **IA** | IA, SISTEMA:pedido |
| 6 | sí | Perfecto, para confirmar, ¿quieres 1 de la *Bolsa cartera color café*? | **IA** | IA |
| 7 | es todo | ¿Es este el que quieres? 💖<br>• *CARTERA TALLA BOLSA CAFE* — $250 — código de barras: CHC-002#<br>1 × $250 = *$250*<br>Responde *sí* para agregarlo o *no* si es otro 😊 | **IA** | IA, SISTEMA:pedido |
| 8 | 1 | Todavía NO agregué *CARTERA TALLA BOLSA CAFE* porque no entendí si lo quieres 😅<br>Escribe *sí* para agregarlo, *no* si es otro, o dime «mi carrito» para ver lo que llevas. | **SISTEMA** | SISTEMA:pedido |
| 9 | es todo | Todavía no llevas ningún artículo 😊 Dime cuál te gusta y lo agrego. | **IA** | IA, SISTEMA:pedido |

## P2 — Flujo claro con un artículo de código único
Número 5215500000137 · Objetivo: Bolsa cerezas Blanca (id 564, $550, YDBL112). · **Resultado: ✅**

| # | Cliente | Bot (texto exacto) | Quién contestó | Traza |
|---|---|---|---|---|
| 1 | Hola | ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué puedo ayudarte hoy?<br><br>🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique? | **IA** | IA, SISTEMA_ANEXO:campana |
| 2 | Tienes bolsas? | ¡Sí! Tenemos varias bolsas. Aquí te dejo algunas opciones:<br><br>- Bolsa cartera (sin marca) a $400 MXN [cód. barras: LCC-341]<br>- Bolsa cerezas (COACH) a $550 MXN [cód. barras: YDBL112]<br>- Cross body (COACH) a $450 MXN [cód. barras: 1064]<br>- Bolsa guess a $400 MXN [cód. barras: LGS-395]<br><br>¿Te gustaría ver alguna foto o saber más sobre alguna de ellas? 😊 | **IA (retocada por el sistema)** | IA, IA_RETOCADA:catalogo_precios_o_lista_recortada |
| 3 | Quiero la Bolsa cerezas Blanca | ¿Es este el que quieres? 💖<br>• *BOLSA CEREZAS BLANCA* — $550 — código de barras: YDBL112<br>Responde *sí* para agregarlo o *no* si es otro 😊 | **SISTEMA** | SISTEMA:pedido |
| 4 | sí | Encontré: *BOLSA CEREZAS BLANCA* — $550 — código de barras: YDBL112 💖<br>¿Cuántas piezas quieres? | **SISTEMA** | SISTEMA:pedido |
| 5 | 1 | Listo, agregué 1 × BOLSA CEREZAS BLANCA 💖<br>Llevas: 1 × BOLSA CEREZAS BLANCA ($550, cód. barras: YDBL112) — *total $550*.<br>¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊 | **SISTEMA** | SISTEMA:pedido |
| 6 | es todo | Estos son los productos que elegiste 💖<br>• 1 × *BOLSA CEREZAS BLANCA*<br>  Precio: $550 c/u<br>  Código de barras: YDBL112<br>*Total: $550*<br><br>¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar. | **SISTEMA** | SISTEMA:pedido |

## P3 — Solo la pregunta con «?» y un «sí»
Número 5215500000138 · Objetivo: Ver si la IA encuentra la Bolsa cartera Cafe (id 267, $400, LCC-368) al preguntarla. · **Resultado: ❌**

| # | Cliente | Bot (texto exacto) | Quién contestó | Traza |
|---|---|---|---|---|
| 1 | Hola | ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué te puedo ayudar hoy?<br><br>🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique? | **IA** | IA, SISTEMA_ANEXO:campana |
| 2 | Tienes la Bolsa cartera Cafe? | ¡Sí! Tenemos varias opciones de carteras y bolsas en color café. Aquí te muestro algunas:<br><br>1. **Cartera Coach con jaca** <br> Precio: $270 MXN <br> Código de barras: CLC-002 <br><br>2. **Bolsa Coach color café** <br> Precio: $250 MXN <br> Código de barras: CHC-002# <br><br>3. **Bolsa Coach color café** <br> Precio: $250 MXN <br> Código de barras: CHC-002# <br><br>¿Te gustaría apartar alguna de estas? 😊 | **IA** | IA |
| 3 | sí | ¡Genial! 😊 ¿Cuántas piezas de la cartera o bolsa en café deseas apartar? | **IA** | IA |

## P4 — «Quiero…», el bot pide un número y el cliente contesta «sí»
Número 5215500000139 · Objetivo: Ver qué pasa cuando el cliente no contesta con el formato esperado. · **Resultado: ❌**

| # | Cliente | Bot (texto exacto) | Quién contestó | Traza |
|---|---|---|---|---|
| 1 | Hola | ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué te puedo ayudar?<br><br>🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique? | **IA** | IA, SISTEMA_ANEXO:campana |
| 2 | Quiero la Bolsa cartera Cafe | Encontré 2 opciones parecidas 💖<br>1) CARTERA TALLA BOLSA CAFE — $250<br>2) BOLSA CARTERA CAFE — $400<br>¿Cuál te gusta? Dime el número 😊 | **SISTEMA** | SISTEMA:pedido |
| 3 | sí | ¿Te refieres a la CARTERA TALLA BOLSA CAFE por $250? <br><br>¿Cuántas piezas quieres? 😊 | **IA** | IA |
| 4 | 1 | ¿Es este el que quieres? 💖<br>• *CARTERA TALLA BOLSA CAFE* — $250 — código de barras: CHC-002#<br>1 × $250 = *$250*<br>Responde *sí* para agregarlo o *no* si es otro 😊 | **IA** | IA, SISTEMA:pedido |

## P5 — «Quiero…» y el cliente contesta con el número
Número 5215500000140 · Objetivo: Mismo inicio que P4, pero contestando como el bot pide. · **Resultado: ✅**

| # | Cliente | Bot (texto exacto) | Quién contestó | Traza |
|---|---|---|---|---|
| 1 | Hola | ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué puedo ayudarte hoy?<br><br>🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique? | **IA** | IA, SISTEMA_ANEXO:campana |
| 2 | Quiero la Bolsa cartera Cafe | Encontré 2 opciones parecidas 💖<br>1) CARTERA TALLA BOLSA CAFE — $250<br>2) BOLSA CARTERA CAFE — $400<br>¿Cuál te gusta? Dime el número 😊 | **SISTEMA** | SISTEMA:pedido |
| 3 | 2 | ¿Es este el que quieres? 💖<br>• *BOLSA CARTERA CAFE* — $400 — código de barras: LCC-368<br>Responde *sí* para agregarlo o *no* si es otro 😊 | **SISTEMA** | SISTEMA:pedido |
| 4 | sí | Encontré: *BOLSA CARTERA CAFE* — $400 — código de barras: LCC-368 💖<br>¿Cuántas piezas quieres? | **SISTEMA** | SISTEMA:pedido |
| 5 | 1 | Listo, agregué 1 × BOLSA CARTERA CAFE 💖<br>Llevas: 1 × BOLSA CARTERA CAFE ($400, cód. barras: LCC-368) — *total $400*.<br>¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊 | **SISTEMA** | SISTEMA:pedido |
| 6 | es todo | Estos son los productos que elegiste 💖<br>• 1 × *BOLSA CARTERA CAFE*<br>  Precio: $400 c/u<br>  Código de barras: LCC-368<br>*Total: $400*<br><br>¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar. | **SISTEMA** | SISTEMA:pedido |

---

## Qué muestran las cinco pruebas (con datos exactos)

**Funciona cuando el sistema lleva el hilo (P2, P5).** Todo el flujo salió con `SISTEMA:pedido`: confirmar, pedir cantidad, agregar, resumen. Nombre, precio y código coinciden con la base en todos los pasos.

**P1 — nunca se agregó nada, y cada mensaje habló de un artículo distinto.**
- «¿Tienes la Bolsa cartera Cafe?» → la IA ofrece Carteras CHC-002# $250 y nunca la Bolsa cartera Cafe ($400, LCC-368).
- «quiero 1» → la IA propone «Cartera (código CHC-002)» — el código sin el «#», que **no existe**.
- «sí» → la IA habla de «la *Bolsa cartera color café*», otro artículo.
- «es todo» → el sistema confirma CARTERA TALLA BOLSA CAFE (id 737), un tercero (traza `IA, SISTEMA:pedido`: lo movió lo que dijo la IA).
- «1» → el sistema: «Todavía NO agregué… no entendí si lo quieres». **Contestó con un número donde esperaba «sí»**.
- Final: carrito vacío.

**P3 — la IA no ofrece el artículo pedido y repite uno.** Ofreció «Cartera Coach con jaca» $270 (CLC-002) y la «Bolsa Coach color café» $250 (CHC-002#) **dos veces**, igual. La Bolsa cartera Cafe $400 nunca salió. Con «sí» la IA pregunta cuántas piezas «de la cartera o bolsa en café», sin saber cuál.

**P4 — la IA decidió por el cliente.** El sistema preguntó «¿Cuál te gusta? Dime el número». El cliente dijo «sí». La IA, sin preguntar, **eligió la opción 1** (CARTERA TALLA BOLSA CAFE $250) y siguió con la cantidad. Después «1» (cantidad) llevó a una confirmación de ese artículo. El cliente nunca dijo cuál quería.

## Patrones
1. **Mientras el cliente siga el formato que el bot espera, todo bien. Cuando se sale, la IA toma el hilo y pierde el artículo.** Es lo que sospechó el dueño: tres de cinco pruebas (P1, P3, P4) fallan por una respuesta con otro formato o por preguntar en vez de pedir.
2. **Preguntar («¿tienes X?») va a la IA; pedir («quiero X») va al sistema.** El sistema busca bien por nombre; la IA no encuentra o inventa.
3. **La IA y el sistema no comparten una «memoria» clara del artículo elegido.** Cada uno nombra el suyo.
4. **La IA puede decir datos que no existen** (código «CHC-002» sin «#»).
5. **Cuando el sistema espera una respuesta cerrada («sí»/número) y el cliente dice otra cosa, a veces la IA decide por él (P4) y a veces el sistema contesta que no entendió (P1).** No hay una regla única.

## Pendiente
- Corregir la etiqueta `quien` para el caso IA + sistema (ver arriba).
- Revisar con un agente (Opus) las causas y proponer un diseño para que el bot entienda lo que el cliente dice sin depender de un formato fijo.
