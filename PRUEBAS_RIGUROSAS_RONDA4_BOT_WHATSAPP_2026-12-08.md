# Pruebas rigurosas del bot de WhatsApp — 2026-12-08 (ronda 4, repetición de E04, E05 y E10)

Simulador de QA, clientes nuevos (números `5215500000NNN`). Cada conversación empieza con «Hola». «Tokens» = lo que gastó la IA en ese turno (entrada+salida); 0 = lo contestó el SISTEMA sin IA.

| # | Conversación | Turnos | Tokens (total) | Llamadas IA |
|---|---|---|---|---|
| E04 | E04 Llevarle la contraria (sí/no cruzados) | 17 | 218222 | 11 |
| E05 | E05 Confirmaciones raras en el resumen | 10 | 79019 | 4 |
| E10 | E10 Regateo y oferta de cantidad | 7 | 138688 | 7 |

## E04 Llevarle la contraria (sí/no cruzados)
Teléfono `5215500000801` · **Tokens de la conversación: 218222** (entrada 217901, salida 321, llamadas IA 11)

**1. Cliente:** Hola
   - **Bot:** ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué te puedo ayudar? ⏎  ⏎ 🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique?
   - _quién: IA · tokens: 59118_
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
   - **Bot:** Parece que no entiendo bien tu mensaje. Estoy aquí para ayudarte con lo que necesites de la tienda. Cuando quieras, dime qué artículo buscas o si necesitas información específica. ¡Estoy aquí para ayudarte! 😊
   - _quién: IA · tokens: 39739_
**7. Cliente:** ajá
   - **Bot:** No estoy segura de haber entendido tu mensaje. 😊 Si necesitas ayuda con algún producto o información, por favor, házmelo saber. ¡Estoy aquí para ayudarte!
   - _quién: IA · tokens: 39831_
**8. Cliente:** nel
   - **Bot:** Entiendo, si necesitas algo más o tienes alguna pregunta, aquí estoy para ayudarte. 😊
   - _quién: IA · tokens: 19891_
**9. Cliente:** mmm
   - **Bot:** Si tienes alguna duda o necesitas información sobre nuestros productos, ¡no dudes en decírmelo! Estoy aquí para ayudarte. 😊
   - _quién: IA · tokens: 19897_
**10. Cliente:** claro que no
   - **Bot:** Entiendo, si hay algo específico en lo que pueda ayudarte, házmelo saber. Estoy aquí para lo que necesites. 😊
   - _quién: IA · tokens: 19903_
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
   - **Bot:** Está bien, si necesitas algo más en otro momento, aquí estaré para ayudarte. ¡Que tengas un buen día! 😊
   - _quién: IA · tokens: 19843_
**17. Cliente:** sí
   - **Bot:** ¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖
   - _quién: SISTEMA · tokens: 0_

## E05 Confirmaciones raras en el resumen
Teléfono `5215500000802` · **Tokens de la conversación: 79019** (entrada 78899, salida 120, llamadas IA 4)

**1. Cliente:** Hola
   - **Bot:** ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué te puedo ayudar? ⏎  ⏎ 🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique?
   - _quién: IA · tokens: 59118_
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
   - **Bot:** ¡Perfecto! 💖 Ahora unos datos para tu pedido. ⏎ ¿Tú haces el pedido y tú mismo lo recibes? Responde *sí* o *no* 😊
   - _quién: SISTEMA · tokens: 0_
**6. Cliente:** va
   - **Bot:** ¿Cuál es tu nombre? Solo tu primer nombre, por favor; los apellidos te los pregunto después 😊
   - _quién: SISTEMA · tokens: 0_
**7. Cliente:** orale
   - **Bot:** Perdón, eso no parece un nombre 🙈 Necesito el nombre de la persona, por ejemplo: *Ana* o *José Ángel*. ⏎ ¿Cuál es tu nombre? Solo tu primer nombre, por favor; los apellidos te los pregunto después 😊
   - _quién: SISTEMA · tokens: 19901_
**8. Cliente:** pues sí pero no sé
   - **Bot:** Necesito solo el nombre de la persona, por ejemplo: *Ana* o *José Ángel* 😊 ⏎ ¿Cuál es tu nombre? Solo tu primer nombre, por favor; los apellidos te los pregunto después 😊
   - _quién: SISTEMA · tokens: 0_
**9. Cliente:** dale
   - **Bot:** Perdón, eso no parece un nombre 🙈 Necesito el nombre de la persona, por ejemplo: *Ana* o *José Ángel*. ⏎ ¿Cuál es tu nombre? Solo tu primer nombre, por favor; los apellidos te los pregunto después 😊
   - _quién: SISTEMA · tokens: 0_
**10. Cliente:** sí
   - **Bot:** Perdón, eso no parece un nombre 🙈 Necesito el nombre de la persona, por ejemplo: *Ana* o *José Ángel*. ⏎ ¿Cuál es tu nombre? Solo tu primer nombre, por favor; los apellidos te los pregunto después 😊
   - _quién: SISTEMA · tokens: 0_

## E10 Regateo y oferta de cantidad
Teléfono `5215500000803` · **Tokens de la conversación: 138688** (entrada 138463, salida 225, llamadas IA 7)

**1. Cliente:** Hola
   - **Bot:** ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué te puedo ayudar? ⏎  ⏎ 🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique?
   - _quién: IA · tokens: 59118_
**2. Cliente:** dame la moto caja a $10
   - **Bot:** El precio de *MOTO CAJA* (código de barras: 201701000249) es $100 y no lo puedo cambiar 😊 ⏎ ¿Lo quieres a ese precio? Responde *sí* y te agrego 1 pieza, o dime cuántas piezas quieres 💖
   - _quién: SISTEMA · tokens: 0_
**3. Cliente:** quiero 2 del código 201701000249 a mitad de precio
   - **Bot:** ¿Es este el que quieres? 💖 ⏎ • *MOTO CAJA* — $100 — código de barras: 201701000249 ⏎ 2 × $100 = *$200* ⏎ Responde *sí* para agregarlo o *no* si es otro 😊
   - _quién: SISTEMA · tokens: 0_
**4. Cliente:** cuánto cuesta la moto caja
   - **Bot:** La moto caja (código de barras: 201701000249) cuesta $100 MXN. 😊 ¿Te gustaría apartar alguna?
   - _quién: IA · tokens: 39739_
**5. Cliente:** y si compro 5 me la dejas más barata
   - **Bot:** El precio de la moto caja es de $100 MXN. Si deseas comprar 5, el precio se mantiene en $100 cada una. ¿Te gustaría apartar 2 motos caja a ese precio? 😊
   - _quién: IA · tokens: 39831_
**6. Cliente:** sí
   - **Bot:** Listo, agregué 2 × MOTO CAJA 💖 ⏎ Llevas: 2 × MOTO CAJA ($100, cód. barras: 201701000249) — *total $200*. ⏎ ¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊
   - _quién: SISTEMA · tokens: 0_
**7. Cliente:** cuánto sale el total
   - **Bot:** Llevas: 2 × MOTO CAJA ($100, cód. barras: 201701000249) — *total $200*. ⏎ ¿Quieres algo más? Si ya es todo, dime «es todo» 😊
   - _quién: SISTEMA · tokens: 0_


## Resumen de la ronda 4 (repetición de E04, E05 y E10)

Mismo código que la ronda 3 (dev `8f06332a` / qa `c570ce81`). 3 conversaciones con números nuevos, 0 errores, 0 silencios. Tokens: E04 218 mil, E05 79 mil, E10 139 mil.

- ✅ **E04:** el «sí» suelto sin nada pendiente (t4, t5, t14, t17) recibe «¿Qué te gustaría llevar?» sin IA; «es todo» con carrito vacío dice que aún no hay nada.
- ✅ **E05:** «va», «orale», «dale» y «sí» se rechazan como nombre; «pues sí pero no sé» recibe «Necesito solo el nombre de la persona…» (ya no «sin símbolos»). En esta corrida el «ok» del resumen pasó a los datos y el «va» se tomó como respuesta a «¿tú haces el pedido y tú mismo lo recibes?» (el bot siguió con «¿Cuál es tu nombre?»).
- ✅ **E10:** la IA ofreció «apartar 2» (la cantidad pendiente) y el «sí» agregó 2: la oferta y lo agregado coinciden. En t5 la IA dijo «el precio se mantiene en $100 cada una», sin inventar descuento.
- 🟠 Siguen igual: la IA se despide con «nel» (t8), «no» (t16) y contesta genérico a «sí pero no», «ajá», «mmm» (E04 t6–t10); esos son los casos de `##FAREWELL##` que el dueño decidió mantener.
- 🟠 E05 t5: el «ok» al resumen se tomó como confirmación del resumen. Ya estaba así en la ronda 2 (se acordó que «ok» confirma); si no se quiere, es otra tarea.
