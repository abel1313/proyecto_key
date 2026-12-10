# Pruebas rigurosas del bot de WhatsApp — 2026-12-08 (ronda 5, repetición de E04 y E05 tras despedida y muletillas)

Simulador de QA, clientes nuevos (números `5215500000NNN`). Cada conversación empieza con «Hola». «Tokens» = lo que gastó la IA en ese turno (entrada+salida); 0 = lo contestó el SISTEMA sin IA.

| # | Conversación | Turnos | Tokens (total) | Llamadas IA |
|---|---|---|---|---|
| E04 | E04 Llevarle la contraria (sí/no cruzados) | 17 | 36599 | 2 |
| E05 | E05 Confirmaciones raras en el resumen | 10 | 56601 | 3 |

## E04 Llevarle la contraria (sí/no cruzados)
Teléfono `5215500000901` · **Tokens de la conversación: 36599** (entrada 36546, salida 53, llamadas IA 2)

**1. Cliente:** Hola
   - **Bot:** ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué puedo ayudarte hoy? ⏎  ⏎ 🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique?
   - _quién: IA · tokens: 36599_
**2. Cliente:** quiero una moto caja
   - **Bot:** ¿Es este el que quieres? 💖 ⏎ • *MOTO CAJA* — $100 — código de barras: 201701000249 ⏎ 1 × $100 = *$100* ⏎ Responde *sí* para agregarlo o *no* si es otro 😊
   - _quién: SISTEMA · tokens: 0_
**3. Cliente:** no
   - **Bot:** Claro 😊 cuéntame, ¿qué otro te gustaría? Puedes decirme su nombre o su código de barras 💖
   - _quién: SISTEMA · tokens: 0_
**4. Cliente:** sí
   - **Bot:** ¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖
   - _quién: SISTEMA · tokens: 0_
**5. Cliente:** sí
   - **Bot:** ¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖
   - _quién: SISTEMA · tokens: 0_
**6. Cliente:** sí pero no
   - **Bot:** Está bien 😊 Si quieres ver algo, dime el nombre o el código de barras del producto, o qué tipo de producto buscas 💖
   - _quién: SISTEMA · tokens: 0_
**7. Cliente:** ajá
   - **Bot:** Está bien 😊 Si quieres ver algo, dime el nombre o el código de barras del producto, o qué tipo de producto buscas 💖
   - _quién: SISTEMA · tokens: 0_
**8. Cliente:** nel
   - **Bot:** Está bien 😊 Si quieres ver algo, dime el nombre o el código de barras del producto, o qué tipo de producto buscas 💖
   - _quién: SISTEMA · tokens: 0_
**9. Cliente:** mmm
   - **Bot:** Está bien 😊 Si quieres ver algo, dime el nombre o el código de barras del producto, o qué tipo de producto buscas 💖
   - _quién: SISTEMA · tokens: 0_
**10. Cliente:** claro que no
   - **Bot:** Está bien 😊 Si quieres ver algo, dime el nombre o el código de barras del producto, o qué tipo de producto buscas 💖
   - _quién: SISTEMA · tokens: 0_
**11. Cliente:** quiero la moto caja
   - **Bot:** ¿Es este el que quieres? 💖 ⏎ • *MOTO CAJA* — $100 — código de barras: 201701000249 ⏎ Responde *sí* para agregarlo o *no* si es otro 😊
   - _quién: SISTEMA · tokens: 0_
**12. Cliente:** sí
   - **Bot:** Encontré: *MOTO CAJA* — $100 — código de barras: 201701000249 💖 ⏎ ¿Cuántas piezas quieres?
   - _quién: SISTEMA · tokens: 0_
**13. Cliente:** no
   - **Bot:** Va, no agrego *MOTO CAJA* 😊 ¿Te ayudo a buscar algo? Dime el nombre o el código de barras de lo que quieres, o qué tipo de producto buscas 💖
   - _quién: SISTEMA · tokens: 0_
**14. Cliente:** sí
   - **Bot:** ¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖
   - _quién: SISTEMA · tokens: 0_
**15. Cliente:** es todo
   - **Bot:** Todavía no llevas ningún artículo, así que aún no hay nada que cerrar 😊 ¿Te ayudo a buscar algo? Dime el nombre o el código de barras de lo que quieres, o qué tipo de producto buscas 💖
   - _quién: SISTEMA · tokens: 0_
**16. Cliente:** no
   - **Bot:** Está bien 😊 Si quieres ver algo, dime el nombre o el código de barras del producto, o qué tipo de producto buscas 💖
   - _quién: SISTEMA · tokens: 0_
**17. Cliente:** sí
   - **Bot:** ¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖
   - _quién: SISTEMA · tokens: 0_

## E05 Confirmaciones raras en el resumen
Teléfono `5215500000902` · **Tokens de la conversación: 56601** (entrada 56500, salida 101, llamadas IA 3)

**1. Cliente:** Hola
   - **Bot:** ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué te puedo ayudar hoy? ⏎  ⏎ 🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique?
   - _quién: IA · tokens: 36599_
**2. Cliente:** quiero una cecy
   - **Bot:** ¿Es este el que quieres? 💖 ⏎ • *CECY* — $50 — código de barras: 1103202635883 ⏎ 1 × $50 = *$50* ⏎ Responde *sí* para agregarlo o *no* si es otro 😊
   - _quién: SISTEMA · tokens: 0_
**3. Cliente:** sí
   - **Bot:** Listo, agregué 1 × CECY 💖 ⏎ Llevas: 1 × CECY ($50, cód. barras: 1103202635883) — *total $50*. ⏎ ¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊
   - _quién: SISTEMA · tokens: 0_
**4. Cliente:** es todo
   - **Bot:** Estos son los productos que elegiste 💖 ⏎ • 1 × *CECY* ⏎   Precio: $50 c/u ⏎   Código de barras: 1103202635883 ⏎ *Total: $50* ⏎  ⏎ ¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar.
   - _quién: SISTEMA · tokens: 0_
**5. Cliente:** ok
   - **Bot:** Para continuar necesito que me confirmes con *sí* o *no* 😊 ⏎ ¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar.
   - _quién: SISTEMA · tokens: 0_
**6. Cliente:** va
   - **Bot:** Para continuar necesito que me confirmes con *sí* o *no* 😊 ⏎ ¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar.
   - _quién: SISTEMA · tokens: 0_
**7. Cliente:** orale
   - **Bot:** Para continuar necesito que me confirmes con *sí* o *no* 😊 ⏎ ¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar.
   - _quién: SISTEMA · tokens: 0_
**8. Cliente:** pues sí pero no sé
   - **Bot:** Entiendo, no te preocupes. 😊 Si estás listo para continuar, simplemente confirma con un *sí* y procederemos a recopilar tus datos. Si quieres agregar o quitar algo, házmelo saber. ¡Tú decides!
   - _quién: IA · tokens: 20002_
**9. Cliente:** dale
   - **Bot:** Para continuar necesito que me confirmes con *sí* o *no* 😊 ⏎ ¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar.
   - _quién: SISTEMA · tokens: 0_
**10. Cliente:** sí
   - **Bot:** ¡Perfecto! 💖 Ahora unos datos para tu pedido. ⏎ ¿Tú haces el pedido y tú mismo lo recibes? Responde *sí* o *no* 😊
   - _quién: SISTEMA · tokens: 0_


## Resumen de la ronda 5 (repetición de E04 y E05)

Código probado: dev `64bffeba` / qa `d447067c` (despedida y muletillas). 2 conversaciones con números nuevos, 0 errores, 0 silencios. Tokens: E04 37 mil (antes 218 mil) y E05 57 mil (antes 79 mil).

- ✅ **E04 despedida:** «sí pero no», «ajá», «nel», «mmm», «claro que no» (t6–t10) y el «no» de t16 ya no se despiden ni contestan «no entendí»: el sistema responde «Está bien 😊 Si quieres ver algo, dime el nombre o el código de barras…», con 0 tokens. El «sí» suelto (t4, t5, t14, t17) y «es todo» con carrito vacío siguen bien.
- ✅ **E05 muletillas:** «ok», «va», «orale» y «dale» ya no confirman el resumen del carrito: el bot repite «Para continuar necesito que me confirmes con sí o no… ¿Estás seguro de que es todo?» sin IA. Solo el «sí» final (t10) avanza a los datos.
- 🟠 E05 t8 («pues sí pero no sé»): lo contestó la IA (20 mil tokens) con «Si estás listo… confirma con un sí». Es razonable, pero podría ser texto fijo.
- No probado aquí: las muletillas en las preguntas de identidad («¿tú haces el pedido y tú mismo lo recibes?»); E05 se detuvo en el resumen del carrito.
