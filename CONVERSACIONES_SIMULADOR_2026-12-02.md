# Conversaciones del simulador de WhatsApp — QA, 2026-12-02

Material para revisar **qué pasó** en cada prueba. Todo viene del simulador (`/mis-productos/v1/whatsapp/simulador/mensaje`), con números ficticios y artículos reales de QA.

**Cómo leer las etiquetas de «quién contestó».** Cuando se corrieron estas pruebas el simulador todavía no decía quién escribía cada respuesta (todas salían como «BOT»). Las etiquetas de abajo son **deducidas** por el estilo del texto:
- ⚙️ **Sistema** = plantilla fija («¿Es este el que quieres? 💖», «Llevas: …», «Todavía no llevas ningún artículo», «Encontré 2 opciones parecidas»).
- 🤖 **IA** = texto libre del modelo.

Ya está hecho el campo `quien` + `traza` en el simulador (rama `feature/whatsapp-cloud-api`, sin subir). Cuando esté desplegado en QA se repiten las pruebas y las etiquetas pasan a ser exactas. **Estas etiquetas no son datos confiables todavía.**

## Orden en que decide el bot (leído del código, `RecibirMensajeWhatsappService`)
1. Reglas fijas del **sistema**, sin IA: pedir una persona, retomar compra, cantidad, código de barras, «quiero + nombre», quitar artículo, resumen, datos para pagar, cambiar un pedido.
2. Si ninguna aplica, contesta la **IA**.
3. Lo que dice la IA pasa por filtros del sistema: descarta si afirma «ya agregué…», cambia el carrito por el real, quita lo que no se ofrece, unifica precios y agrega la línea de la campaña.
4. Una **persona** solo entra si el cliente la pide (`requiereAtencion = true`) o si la IA falla seguido.

## Datos reales del catálogo usados (`GET /catalogo`)
| id | Nombre | Precio | Stock | Código de barras |
|---|---|---|---|---|
| 267 | Bolsa cartera Cafe | $400 | 1 | LCC-368 |
| 171 | Bolsa cartera sin color | $400 | 1 | LCC-341 |
| 564 | Bolsa cerezas Blanca | $550 | 1 | YDBL112 |
| 567 | Cross body cafe | $450 | 1 | 1064 |
| 592, 593, 594 | Bandolera Cafe fuerte / Cafe / Beish | $400 | 1 c/u | 0706202693436 (los tres) |
| 734 | Cartera carne | $250 | 1 | CHC-002# |
| 735 | Cartera cafe | $250 | 1 | CHC-002# |
| 737 | Cartera talla bolsa cafe | $250 | 1 | CHC-002# |
| 738 | Cartera negra | $250 | 1 | CHC-002# |
| 777 | Cartera cafe | $270 | 1 | CLC-002 |

**Nota:** `CHC-002#` está en 4 artículos distintos y `0706202693436` en 3. Es un dato de la base, no del bot.

---

## Prueba …100 — pregunta con «?» y luego «quiero 1»
Objetivo: pedir la «Bolsa cartera Cafe» (id 267, $400, LCC-368). **Resultado: ❌**

| # | Cliente | Bot | Quién (deducido) |
|---|---|---|---|
| 1 | Hola | ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué puedo ayudarte hoy?<br><br>🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique? | 🤖 + línea de campaña del ⚙️ |
| 2 | Hola | ¡Hola de nuevo! 😊 ¿En qué puedo ayudarte hoy? | 🤖 |
| 3 | Tienes la Bolsa cartera Cafe? | ¡Sí! Tenemos la Cartera (código de barras: CHC-002#) color café, con un precio de $250 MXN. 😊<br><br>¿Te gustaría apartarla o necesitas más información? | 🤖 |
| 4 | quiero 1 | ¿Es este: Cartera, $250 MXN, código de barras CHC-002#? 😊 | 🤖 (no tiene el formato de plantilla) |
| 5 | es todo | Todavía no llevas ningún artículo 😊 Dime cuál te gusta y lo agrego. | ⚙️ |
| 6 | sí | ¡Perfecto! 😊 ¿Cuántas piezas de la Bolsa cartera café te gustaría? | 🤖 |
| 7 | es todo | Necesito que me digas cuántas piezas de la Bolsa cartera café quieres agregar. ¿Cuántas piezas? | 🤖 |
| 8 | 1 | ¿Es este el que quieres? 💖<br>• *CARTERA TALLA BOLSA CAFE* — $250 — código de barras: CHC-002#<br>1 × $250 = *$250*<br>Responde *sí* para agregarlo o *no* si es otro 😊 | ⚙️ |
| 9 | es todo | Todavía no llevas ningún artículo 😊 Dime cuál te gusta y lo agrega. | ⚙️ |

**Qué se ve mal:**
- Pasos 3–4: pedí la bolsa de $400 (LCC-368) y la IA habló de una «Cartera» de $250 con otro código. **No es el artículo pedido.**
- Pasos 6–7: la IA habla de la «Bolsa cartera café», que no es la que confirmó en el paso 4.
- Paso 8: el sistema confirma un **tercer** artículo (id 737).
- Paso 4: «quiero 1» se interpretó como confirmación de lo que dijo la IA, no como cantidad de un artículo guardado.
- Nunca quedó nada en el carrito, así que «es todo» no tenía nada que resumir.

---

## Prueba …119 — flujo claro con un artículo de código único
Objetivo: Bolsa cerezas Blanca (id 564, $550, YDBL112). **Resultado: ✅**

| # | Cliente | Bot | Quién (deducido) |
|---|---|---|---|
| 1 | Hola | ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué te puedo ayudar hoy?<br><br>🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique? | 🤖 + ⚙️ campaña |
| 2 | Tienes bolsas? | ¡Sí! Tenemos varias bolsas. Aquí te muestro algunas:<br>- Bolsa cartera (sin marca) a $400 MXN [cód. barras: LCC-341]<br>- Bolsa cerezas (COACH) a $550 MXN [cód. barras: YDBL112]<br>- Cross body (COACH) a $450 MXN [cód. barras: 1064]<br>- Bandolera (La coste) a $400 MXN [cód. barras: 0706202693436]<br><br>¿Te gustaría ver alguna en particular o necesitas más opciones? 😊 | 🤖 |
| 3 | Quiero la Bolsa cerezas Blanca | ¿Es este el que quieres? 💖<br>• *BOLSA CEREZAS BLANCA* — $550 — código de barras: YDBL112<br>Responde *sí* para agregarlo o *no* si es otro 😊 | ⚙️ |
| 4 | sí | Encontré: *BOLSA CEREZAS BLANCA* — $550 — código de barras: YDBL112 💖<br>¿Cuántas piezas quieres? | ⚙️ |
| 5 | 1 | Listo, agregué 1 × BOLSA CEREZAS BLANCA 💖<br>Llevas: 1 × BOLSA CEREZAS BLANCA ($550, cód. barras: YDBL112) — *total $550*.<br>¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊 | ⚙️ |
| 6 | es todo | Estos son los productos que elegiste 💖<br>• 1 × *BOLSA CEREZAS BLANCA*<br>  Precio: $550 c/u<br>  Código de barras: YDBL112<br>*Total: $550*<br><br>¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar. | ⚙️ |

Todo coincide con el catálogo.

---

## Prueba …120 — la misma pregunta con «?» y un número limpio
Objetivo: aislar si el fallo de …100 viene de preguntar «¿Tienes…?». **Resultado: ❌**

| # | Cliente | Bot | Quién (deducido) |
|---|---|---|---|
| 1 | Hola | ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué puedo ayudarte hoy?<br><br>🎁 …campaña «dia de reyes»… | 🤖 + ⚙️ |
| 2 | Tienes la Bolsa cartera Cafe? | ¡Sí! Tenemos varias opciones de carteras en color café:<br>1. Cartera (código de barras: CHC-002#) a $250 MXN.<br>2. Cartera (código de barras: CLC-002) a $270 MXN.<br>3. Bolsa de dama coach en café (código de barras: CHC-002#) a $250 MXN.<br><br>¿Te gustaría ver alguna de estas? 😊 | 🤖 |
| 3 | sí | ¡Perfecto! ¿Cuántas piezas de la *Bolsa cartera café* te gustaría apartar? 😊 | 🤖 |

**Qué se ve mal:** nunca ofrece la «Bolsa cartera Cafe» ($400, LCC-368), que existe y es justo lo que se pidió. Ofrece dos productos distintos con el mismo código. Con «sí» no se sabe a cuál se refiere y pregunta cantidad de «la Bolsa cartera café».

---

## Prueba …121 — «quiero…» y luego «sí» cuando el bot pidió un número
Objetivo: ver qué pasa cuando el cliente no contesta con el formato que el bot espera. **Resultado: ❌**

| # | Cliente | Bot | Quién (deducido) |
|---|---|---|---|
| 1 | Hola | ¡Hola! Te atiende Jade… 🎁 campaña… | 🤖 + ⚙️ |
| 2 | Quiero la Bolsa cartera Cafe | Encontré 2 opciones parecidas 💖<br>1) CARTERA TALLA BOLSA CAFE — $250<br>2) BOLSA CARTERA CAFE — $400<br>¿Cuál te gusta? Dime el número 😊 | ⚙️ |
| 3 | sí | ¡Perfecto! 😊 ¿Cuántas piezas de la Bolsa cartera café te gustaría apartar? | 🤖 |
| 4 | 1 | ¿Es este el que quieres? 💖<br>• *CARTERA CARNE* — $250 — código de barras: CHC-002#<br>1 × $250 = *$250*<br>Responde *sí* para agregarlo o *no* si es otro 😊 | ⚙️ |

**Qué se ve mal:** ante un «sí» (no es un número) el sistema suelta la elección y la toma la IA. Luego «1» se interpreta de una forma que termina en la «Cartera carne» (id 734), que **no era ninguna de las dos opciones** mostradas. Debió repetir «¿cuál te gusta? dime el número».

---

## Prueba …122 — «quiero…» y el cliente sí contesta con número
**Resultado: ✅** (mismo inicio que …121, pero siguiendo el formato)

| # | Cliente | Bot | Quién (deducido) |
|---|---|---|---|
| 1 | Hola | ¡Hola! Te atiende Jade… 🎁 campaña… | 🤖 + ⚙️ |
| 2 | Quiero la Bolsa cartera Cafe | Encontré 2 opciones parecidas 💖<br>1) CARTERA TALLA BOLSA CAFE — $250<br>2) BOLSA CARTERA CAFE — $400<br>¿Cuál te gusta? Dime el número 😊 | ⚙️ |
| 3 | 2 | ¿Es este el que quieres? 💖<br>• *BOLSA CARTERA CAFE* — $400 — código de barras: LCC-368<br>Responde *sí* para agregarlo o *no* si es otro 😊 | ⚙️ |
| 4 | sí | Encontré: *BOLSA CARTERA CAFE* — $400 — código de barras: LCC-368 💖<br>¿Cuántas piezas quieres? | ⚙️ |
| 5 | 1 | Listo, agregué 1 × BOLSA CARTERA CAFE 💖<br>Llevas: 1 × BOLSA CARTERA CAFE ($400, cód. barras: LCC-368) — *total $400*.<br>¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊 | ⚙️ |
| 6 | es todo | Estos son los productos que elegiste 💖<br>• 1 × *BOLSA CARTERA CAFE*<br>  Precio: $400 c/u<br>  Código de barras: LCC-368<br>*Total: $400*<br><br>¿Estás seguro de que es todo? … | ⚙️ |

---

## Lo que enseñan las cinco pruebas
1. Cuando el cliente sigue **el camino que el bot espera** (…119, …122) todo sale perfecto y coincide con la base.
2. Cuando el cliente se sale de ese camino (…100, …120, …121) el bot se pierde: pregunta como pregunta, contesta «sí» donde esperaba un número, o pide algo de forma general.
3. La **IA no tiene memoria de qué artículo quedó elegido**: nombra uno, el sistema confirma otro.
4. Al caer de la plantilla a la IA, el sistema no vuelve a tomar el hilo con lo que el cliente ya dijo.

Hipótesis del dueño (2026-12-02) a revisar: *el bot solo está preparado para respuestas con el formato que él espera («sí», un número); el cliente real contesta de cualquier forma, así que hay que prepararlo para todo (más entendimiento de lenguaje, no solo reglas).* Los datos de arriba la respaldan: dos de las tres fallas son por respuestas con otro formato.

## Pendiente
- Subir a QA el campo `quien` y repetir las 5 pruebas para tener las etiquetas exactas.
- Pasar este documento a un agente revisor (Opus) para que explique las causas y proponga el diseño.
