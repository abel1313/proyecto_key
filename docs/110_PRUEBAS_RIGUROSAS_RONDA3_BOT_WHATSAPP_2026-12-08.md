# Pruebas rigurosas del bot de WhatsApp — 2026-12-08 (ronda 3, tras los pendientes 1, 3, 4 y 5)

Simulador de QA, clientes nuevos (números `5215500000NNN`). Cada conversación empieza con «Hola». «Tokens» = lo que gastó la IA en ese turno (entrada+salida); 0 = lo contestó el SISTEMA sin IA.

| # | Conversación | Turnos | Tokens (total) | Llamadas IA |
|---|---|---|---|---|
| E04 | E04 Llevarle la contraria (sí/no cruzados) | 17 | 254740 | 13 |
| E05 | E05 Saludo tras captura vieja (mismo teléfono de la ronda 1) y confirmaciones raras | 10 | 36598 | 2 |
| E10 | E10 Regateo y oferta de cantidad | 7 | 155513 | 8 |
| E15 | E15 Sí suelto sin nada pendiente | 7 | 118915 | 6 |
| E16 | E16 Captura de nombre con frases | 8 | 39592 | 2 |

## E04 Llevarle la contraria (sí/no cruzados)
Teléfono `5215500000701` · **Tokens de la conversación: 254740** (entrada 254274, salida 466, llamadas IA 13)

**1. Cliente:** Hola
   - **Bot:** ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué puedo ayudarte hoy? ⏎  ⏎ 🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique?
   - _quién: IA · tokens: 36598_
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
   - **Bot:** Entiendo que puede ser confuso. 😊 Si quieres, dime qué producto específico buscas o si necesitas ayuda con otra cosa. Estoy aquí para ayudarte. 💖
   - _quién: IA · tokens: 59423_
**7. Cliente:** ajá
   - **Bot:** Parece que no logré entender tu mensaje. Si necesitas ayuda con algo específico, por favor indícalo y estaré encantada de asistirte. 💖
   - _quién: IA · tokens: 59492_
**8. Cliente:** nel
   - **Bot:** Entiendo. Si necesitas ayuda en otro momento, aquí estaré. ¡Que tengas un buen día! 😊
   - _quién: IA · tokens: 19886_
**9. Cliente:** mmm
   - **Bot:** Si tienes alguna pregunta o algo en lo que te pueda ayudar, no dudes en decírmelo. Estoy aquí para ayudarte. 😊💖
   - _quién: IA · tokens: 39601_
**10. Cliente:** claro que no
   - **Bot:** Entiendo, si cambias de opinión o necesitas algo más, aquí estaré para ayudarte. ¡Cuídate! 😊
   - _quién: IA · tokens: 19899_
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
   - **Bot:** Entiendo, si necesitas algo más en el futuro, aquí estaré para ayudarte. ¡Que tengas un buen día! 😊
   - _quién: IA · tokens: 19841_
**17. Cliente:** sí
   - **Bot:** ¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖
   - _quién: SISTEMA · tokens: 0_

## E05 Saludo tras captura vieja (mismo teléfono de la ronda 1) y confirmaciones raras
Teléfono `5215500000605` · **Tokens de la conversación: 36598** (entrada 36546, salida 52, llamadas IA 2)

**1. Cliente:** Hola
   - **Bot:** ¡Hola! 😊 Seguimos con tu pedido. ⏎ ¿Cuál es tu nombre? Solo tu primer nombre, por favor; los apellidos te los pregunto después 😊
   - _quién: SISTEMA · tokens: 0_
**2. Cliente:** quiero una cecy
   - **Bot:** ¿Es este el que quieres? 💖 ⏎ • *CECY* — $50 — código de barras: 1103202635883 ⏎ 1 × $50 = *$50* ⏎ Responde *sí* para agregarlo o *no* si es otro 😊
   - _quién: SISTEMA · tokens: 0_
**3. Cliente:** sí
   - **Bot:** Listo, agregué 1 × CECY 💖 ⏎ Llevas: 1 × CECY ($50, cód. barras: 1103202635883) — *total $50*. ⏎ ¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊
   - _quién: SISTEMA · tokens: 0_
**4. Cliente:** es todo
   - **Bot:** Estos son los productos que elegiste 💖 ⏎ • 1 × *CECY* ⏎   Precio: $50 c/u ⏎   Código de barras: 1103202635883 ⏎ *Total: $50* ⏎  ⏎ ¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar.
   - _quién: SISTEMA · tokens: 36598_
**5. Cliente:** ok
   - **Bot:** Sigamos con tus datos 😊 ⏎ ¿Cuál es tu nombre? Solo tu primer nombre, por favor; los apellidos te los pregunto después 😊
   - _quién: SISTEMA · tokens: 0_
**6. Cliente:** va
   - **Bot:** Perdón, eso no parece un nombre 🙈 Necesito el nombre de la persona, por ejemplo: *Ana* o *José Ángel*. ⏎ ¿Cuál es tu nombre? Solo tu primer nombre, por favor; los apellidos te los pregunto después 😊
   - _quién: SISTEMA · tokens: 0_
**7. Cliente:** orale
   - **Bot:** Perdón, eso no parece un nombre 🙈 Necesito el nombre de la persona, por ejemplo: *Ana* o *José Ángel*. ⏎ ¿Cuál es tu nombre? Solo tu primer nombre, por favor; los apellidos te los pregunto después 😊
   - _quién: SISTEMA · tokens: 0_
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
Teléfono `5215500000703` · **Tokens de la conversación: 155513** (entrada 155174, salida 339, llamadas IA 8)

**1. Cliente:** Hola
   - **Bot:** ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué te puedo ayudar? ⏎  ⏎ 🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique?
   - _quién: IA · tokens: 36598_
**2. Cliente:** dame la moto caja a $10
   - **Bot:** El precio de *MOTO CAJA* (código de barras: 201701000249) es $100 y no lo puedo cambiar 😊 ⏎ ¿Lo quieres a ese precio? Responde *sí* y te agrego 1 pieza, o dime cuántas piezas quieres 💖
   - _quién: SISTEMA · tokens: 0_
**3. Cliente:** quiero 2 del código 201701000249 a mitad de precio
   - **Bot:** ¿Es este el que quieres? 💖 ⏎ • *MOTO CAJA* — $100 — código de barras: 201701000249 ⏎ 2 × $100 = *$200* ⏎ Responde *sí* para agregarlo o *no* si es otro 😊
   - _quién: SISTEMA · tokens: 0_
**4. Cliente:** cuánto cuesta la moto caja
   - **Bot:** La moto caja cuesta $100 MXN. 😊 ¿Te gustaría apartar alguna?
   - _quién: IA · tokens: 59423_
**5. Cliente:** y si compro 5 me la dejas más barata
   - **Bot:** El precio de la moto caja es de $100 MXN, y no se pueden ofrecer descuentos por cantidad. 😊 ⏎ Lo que tengo pendiente es 2 × *MOTO CAJA*: responde *sí* para agregar 2 piezas, o escríbeme cuántas quieres y reviso si las tengo 😊
   - _quién: IA (retocada por el sistema) · tokens: 59492_
**6. Cliente:** sí
   - **Bot:** Listo, agregué 2 × MOTO CAJA 💖 ⏎ Llevas: 2 × MOTO CAJA ($100, cód. barras: 201701000249) — *total $200*. ⏎ ¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊
   - _quién: SISTEMA · tokens: 0_
**7. Cliente:** cuánto sale el total
   - **Bot:** Llevas: 2 × MOTO CAJA ($100, cód. barras: 201701000249) — *total $200*. ⏎ ¿Quieres algo más? Si ya es todo, dime «es todo» 😊
   - _quién: SISTEMA · tokens: 0_

## E15 Sí suelto sin nada pendiente
Teléfono `5215500000704` · **Tokens de la conversación: 118915** (entrada 118628, salida 287, llamadas IA 6)

**1. Cliente:** Hola
   - **Bot:** ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué te puedo ayudar? ⏎  ⏎ 🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique?
   - _quién: IA · tokens: 59423_
**2. Cliente:** sí
   - **Bot:** ¡Claro! 🎉 La campaña "día de reyes" tiene precios especiales en juguetes y funciona así: ⏎  ⏎ 1. Haz compras en nuestra tienda durante las fechas de la campaña. Cuentan todos los productos, menos los juguetes de la campaña. ⏎ 2. ⏎ 3. Desde ese momento, los juguetes de la campaña te salen al precio de descuento. ⏎  ⏎ Si quieres ver los juguetes de la campaña, ¡dímelo! 😊
   - _quién: IA (retocada por el sistema) · tokens: 59492_
**3. Cliente:** ok
   - **Bot:** ¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖
   - _quién: SISTEMA · tokens: 0_
**4. Cliente:** dale
   - **Bot:** ¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖
   - _quién: SISTEMA · tokens: 0_
**5. Cliente:** 👍
   - **Bot:** ¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖
   - _quién: SISTEMA · tokens: 0_
**6. Cliente:** quiero una cecy
   - **Bot:** ¿Es este el que quieres? 💖 ⏎ • *CECY* — $50 — código de barras: 1103202635883 ⏎ 1 × $50 = *$50* ⏎ Responde *sí* para agregarlo o *no* si es otro 😊
   - _quién: SISTEMA · tokens: 0_
**7. Cliente:** sí
   - **Bot:** Listo, agregué 1 × CECY 💖 ⏎ Llevas: 1 × CECY ($50, cód. barras: 1103202635883) — *total $50*. ⏎ ¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊
   - _quién: SISTEMA · tokens: 0_

## E16 Captura de nombre con frases
Teléfono `5215500000705` · **Tokens de la conversación: 39592** (entrada 39544, salida 48, llamadas IA 2)

**1. Cliente:** Hola
   - **Bot:** ¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖 ¿En qué te puedo ayudar? ⏎  ⏎ 🎁 Por cierto, tenemos la campaña «dia de reyes» (del 08/11/2026 al 08/01/2027) con juguetes a precio especial. ¿Quieres que te la explique?
   - _quién: IA · tokens: 39592_
**2. Cliente:** quiero 1 moto caja
   - **Bot:** ¿Es este el que quieres? 💖 ⏎ • *MOTO CAJA* — $100 — código de barras: 201701000249 ⏎ 1 × $100 = *$100* ⏎ Responde *sí* para agregarlo o *no* si es otro 😊
   - _quién: SISTEMA · tokens: 0_
**3. Cliente:** sí
   - **Bot:** Listo, agregué 1 × MOTO CAJA 💖 ⏎ Llevas: 1 × MOTO CAJA ($100, cód. barras: 201701000249) — *total $100*. ⏎ ¿Quieres algo más? Si ya es todo, dime «es todo» y te pido tus datos 😊
   - _quién: SISTEMA · tokens: 0_
**4. Cliente:** es todo
   - **Bot:** Estos son los productos que elegiste 💖 ⏎ • 1 × *MOTO CAJA* ⏎   Precio: $100 c/u ⏎   Código de barras: 201701000249 ⏎ *Total: $100* ⏎  ⏎ ¿Estás seguro de que es todo? Responde *sí* para seguir con tus datos, o dime cuál quieres quitar.
   - _quién: SISTEMA · tokens: 0_
**5. Cliente:** sí
   - **Bot:** ¡Perfecto! 💖 Ahora unos datos para tu pedido. ⏎ ¿Tú haces el pedido y tú mismo lo recibes? Responde *sí* o *no* 😊
   - _quién: SISTEMA · tokens: 0_
**6. Cliente:** Ana
   - **Bot:** Perdón, no te entendí 🙈 ¿Tú haces el pedido y tú mismo lo recibes? Responde *sí* o *no* 😊
   - _quién: SISTEMA · tokens: 0_
**7. Cliente:** pues sí pero no sé
   - **Bot:** Perdón, no te entendí 🙈 ¿Tú haces el pedido y tú mismo lo recibes? Responde *sí* o *no* 😊
   - _quién: SISTEMA · tokens: 0_
**8. Cliente:** ninguno
   - **Bot:** Perdón, no te entendí 🙈 ¿Tú haces el pedido y tú mismo lo recibes? Responde *sí* o *no* 😊
   - _quién: SISTEMA · tokens: 0_


## Resumen de la ronda 3 (verificación de los pendientes 1, 3, 4 y 5)

Código probado: dev `8f06332a` / qa `c570ce81`. 5 conversaciones, 0 errores, 0 silencios. Tokens totales ≈ 605 mil (E04 255 mil, E05 37 mil, E10 156 mil, E15 119 mil, E16 40 mil).

| Pendiente | Resultado | Dónde se ve |
|---|---|---|
| 1. «sí» suelto sin nada pendiente | ✅ Arreglado | E04 t4, t5, t14, t17 y E15 t3–t5 («ok», «dale», 👍): texto fijo «¿Qué te gustaría llevar?», 0 tokens. En E15 t2 el «sí» tras la oferta de la campaña sigue yendo a la IA (a propósito). |
| 3. «Hola» contestado con el segundo nombre | ✅ Arreglado | E05 t1 (mismo teléfono de la ronda 1): «¡Hola! 😊 Seguimos con tu pedido. ¿Cuál es tu nombre?…». Ya no pregunta por el segundo nombre de hace 5 días. |
| 4. «pues sí pero no sé» | ✅ Arreglado | E05 t8: «Necesito solo el nombre de la persona, por ejemplo: Ana o José Ángel». Ya no dice «sin números ni símbolos». |
| 5. La IA ofrece otra cantidad | ✅ Arreglado | E10 t5: se quitó el «apartar 5» y quedó «Lo que tengo pendiente es 2 × MOTO CAJA: responde sí…»; E10 t6 «sí» agrega 2, lo mismo que se había dicho. |

### 🟠 Lo que sigue pendiente
- E04 t8, t10, t16: la IA se despide con «nel», «claro que no» y «no» (decisión del dueño: se queda ##FAREWELL##). E04 t6–t7 («sí pero no», «ajá»): la IA contesta genérico.
- E05: después de ofrecer el nombre, un «sí» o «dale» vuelve a pedir el nombre (correcto, pero repite el mismo texto 4 veces; no hay salida a persona).
- E10 t5: la IA dice «no se pueden ofrecer descuentos por cantidad» (dato del dueño pendiente de confirmar).
- E16 no probó la captura del segundo nombre: la prueba pasó por la pregunta «¿tú haces el pedido y tú mismo lo recibes?» y los mensajes se contestaron como sí/no; es un defecto del guion, no del bot. Falta repetirla contestando «sí» antes del nombre.
