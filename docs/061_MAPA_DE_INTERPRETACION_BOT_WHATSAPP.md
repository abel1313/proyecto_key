# Mapa de interpretación del bot de WhatsApp — cómo está HOY (2026-12-10)

> **Actualizado el mismo día (2):** F3, F4, F6 y F7 también están arreglados en el código local (regla R52 del README): «me gusta, me la podrías apartar», «solo quiero 2», «muéstramelas» y «¿tienes bolsas?» (ahora lista hasta 5 y completa con coincidencias de otras categorías). Falta comprobarlos en QA. Las filas «**NO reconoce**» de las tablas de abajo para esas frases ya no aplican.
>
> **Actualizado el mismo día:** el error F2 («quítame esa» tomado como «sí») ya está **arreglado en el código** (sin subir, solo en tu copia local). Ver sección 5 y la regla R51 del README del bot. Lo demás sigue como se describe.

Para que el dueño revise a detalle: **«cuando el cliente dice esto, el bot lo interpreta así»**, quién lo decide (SISTEMA con reglas fijas, o IA) y dónde vive en el código.
Se armó leyendo el código de `qa` (rama actual), no de memoria. Lo que no se pudo verificar leyendo está marcado **⚠️ por probar**.
Hay una columna **¿Está bien?** vacía para que el dueño la llene y se decida qué falta.

Documentos hermanos: `CRITERIOS_BOT_WHATSAPP.md` (lo que se espera), `PRUEBAS_2026-12-10_BOT_WHATSAPP.md` (guiones y hallazgos),
`PROMPT_COMPLETO_BOT_WHATSAPP.md` (el texto completo del prompt, 465 líneas, generado el 2026-12-03: puede estar un poco viejo), `src/main/java/com/ventas/key/hexagonal/whatsapp/README.md` (reglas R1–R50).

---

## 1. La idea general: primero decide el SISTEMA, la IA es el último recurso
Cada mensaje del cliente pasa por una **fila de revisores con reglas fijas** (expresiones regulares y estados guardados en la base). El primero que
reconoce el mensaje lo contesta con **texto fijo, sin IA (0 tokens)**. Solo lo que nadie reconoce llega a la **IA** (≈ 20,000 tokens por turno).
Después de la IA hay **candados** que revisan y recortan lo que escribió.

Consecuencia importante: **si una frase no está en las listas de los revisores, cae en la IA**, y la IA a veces entiende bien y a veces no
(es lo que pasó en F1 y F2). Por eso este mapa es la lista de lo que cada revisor sabe reconocer.

### Orden real de revisión de cada mensaje (`RecibirMensajeWhatsappService.atenderConElBot`, líneas ≈ 480–860)
| # | Revisor | Qué decide | Contesta |
|---|---|---|---|
| 1 | Anti-abuso (cooldown 45 s / bloqueo 30 h) | Si el número está bloqueado, el bot no contesta | Silencio (avisa una vez en el cooldown) |
| 2 | Tope diario (20 por ventana de 12 h) | Sigue solo si hay venta en curso | Aviso único + correo |
| 3 | Ventana de 24 h (R5) | Si ya pasaron 24 h no se manda mensaje libre | Nada / plantilla |
| 4 | No es texto (foto, audio, sticker…) | Se saluda y pasa a una persona | SISTEMA |
| 5 | «Pido una persona» | Marca la conversación y aparta al bot (R10) | SISTEMA |
| 6 | Retomar compra guardada (12 h) | Revalida stock y campaña de hoy | SISTEMA |
| 7 | «Cancela todo» | Vacía la compra | SISTEMA |
| 8 | Resumen esperando «sí» (R16) | Confirma el Apartado con reglas fijas | SISTEMA |
| 9 | Fotos («foto de lo que llevo», «foto de este») | Manda las fotos | SISTEMA |
| 10 | Meta de campaña («¿ya cumplí?») | Sí/no | SISTEMA |
| 11 | **Quitar artículo o piezas** | Quita si reconoce cuál | SISTEMA |
| 12 | **Identidad (R35)**: «sí» al carrito → «¿Tú haces el pedido y tú lo recibes?» | Arranca la captura de datos | SISTEMA |
| 13 | Datos para pagar («¿cómo te pago?») | Solo con pedido hecho | SISTEMA |
| 14 | Datos del pedido (lugar, forma de pago, teléfono, correo, nota, privacidad) | Pasos fijos | SISTEMA |
| 15 | «Ver más» | Página siguiente de la lista | SISTEMA |
| 16 | «¿Estás buscando X?» → sí | Busca X | SISTEMA |
| 17 | Elegir de una lista («el 2», «la tercera») | Elige ese renglón | SISTEMA |
| 18 | **Código de barras / «quiero X» / «¿tienes X?» / «¿Es este?» pendiente** | Buscador del sistema + confirmación | SISTEMA |
| 19 | «¿Quieres algo más?» → sí | Sigue comprando | SISTEMA |
| 20 | Cambiar un pedido ya confirmado | Pasa a una persona | SISTEMA |
| 21 | «sí» suelto / «no» suelto sin nada pendiente | Texto fijo | SISTEMA |
| 22 | Lista de la campaña | Lista de juguetes de 10 en 10 | SISTEMA |
| 23 | Saludo puro (R46) · tecleo sin sentido (R47) · mismo mensaje repetido (R48) | Texto fijo | SISTEMA |
| 24 | **IA** (`ChatbotWhatsappService`) | Todo lo demás | IA |
| 25 | Candados después de la IA | Quitan artículos que no se ofrecen (R33), precios (R unificar), despedidas, marcas `##…##` | — |

---

## 2. El prompt (lo que recibe la IA)
Texto completo y literal: `PROMPT_COMPLETO_BOT_WHATSAPP.md`. Se arma en este orden (con `prompt-estable` el orden de los bloques cambia pero el texto es el mismo):
1. **Reglas** (`promptBase`): asistente de Novedades Jade, español, amable y breve, no inventar precios ni productos, `REGLAS_DE_RESPETO` (incluye `SIN_DETALLES_TECNICOS`), tono, cómo mostrar productos, `FAREWELL`, `REGLAS_WHATSAPP`.
2. **Reglas de pedido** (`REGLAS_PEDIDO`) y **cómo VER artículos** (`##LISTAR##` con las categorías reales) — solo con pedidos encendidos.
3. **Datos del negocio** (dirección, redes, ubicación) y **horario**.
4. **Catálogo** de la categoría de la que se habla (con `[ref N]` y código de barras; solo artículos que se ofrecen).
5. **Contexto del pedido**: venta en curso, datos ya confirmados y *lo que el sistema está esperando* (así la IA no contradice al sistema).
6. **Campaña vigente** (si hay) y **primer mensaje** (presentación solo la primera vez).
7. **Historial** (últimos 6 turnos en dev/qa, 12 en prod) y el mensaje del cliente.
Temperatura 0.7 normal y 0.1 cuando el sistema espera una respuesta concreta; máximo 800 tokens de salida.

**Marcas que la IA puede escribir** (el sistema las lee, las ejecuta con sus propios candados y las quita antes de enviar): `##HUMANO##` (pasar a una persona),
`##ARTICULO{"ref":N,"cantidad":K}##`, `##QUITAR{"ref":N}##`, `##VACIAR##`, `##PEDIDO{…}##`, `##LISTAR…##`, `##FOTO{"ref":N}##`, `##SALUDO##`, `##FAREWELL##`.

---

## 3. «Si el cliente dice… → se interpreta como…»
Columna **Quién** = SISTEMA (regla fija) o IA. **Dónde** = clase y patrón en `…/whatsapp/`. «Ejemplos que SÍ» sale de las listas del código; «Ejemplos que NO» son frases comunes que **no están** en la lista (⚠️ por probar: caen en la IA o en otro revisor).

### 3.1 Saludar y platicar
| El cliente dice | Se interpreta como | Quién | Ejemplos que NO cubre | ¿Está bien? |
|---|---|---|---|---|
| «Hola», «buenas tardes», «buen día», «hola, ¿qué tal?» (sin compra en curso) | Saludo puro → presentación + 1 línea de campaña | SISTEMA, 0 tokens (`ContextoDeCampana.esSaludoPuro`, R46) | «Hola, ¿tienes bolsas?» (va a la IA; la campaña depende de la IA) | |
| «gola», «wenas» | La IA escribe `##SALUDO##` | IA | — | |
| «asdfgh», «qwerty», «jaja», «xd» | Sin sentido → «no te entendí, ¿me lo dices de otra forma?» + cuenta para el cooldown | SISTEMA (`LecturaDeCompra.esTextoSinSentido`, R47) | «asdfgh quiero bolsas» (va a la IA, tiene petición) | |
| El mismo mensaje dos veces en < 10 min | Reenvía la respuesta anterior si sigue valiendo | SISTEMA (R48) | «sí», «no», números, «dame todas», «el rojo», «ese» (dependen del contexto) | |
| «gracias», «adiós», «hasta luego», «buenas noches» | Despedida del cliente | IA / `clienteSeDespide` | — | |
| Insultos, mensajes larguísimos | Abuso → IA con respeto o escala; cuenta para el bloqueo | `pareceAbuso` + IA | — | |

### 3.2 Buscar y preguntar por productos
| El cliente dice | Se interpreta como | Quién | Ejemplos que NO cubre | ¿Está bien? |
|---|---|---|---|---|
| «¿Tienes la bolsa cartera café?», «¿hay pantalón negro?», «¿manejan carteras?» (≤ 12 palabras) | Pregunta si existe → buscador del sistema con el catálogo real | SISTEMA (`preguntaSiHay`, `PREGUNTA_SI_HAY`) | Frases de más de 12 palabras; «¿qué bolsas tienes?» ⚠️ por probar | |
| «Quiero ver juguetes», «¿qué categorías tienes?» | Ver artículos por categoría (lista de 5–10) | IA con `##LISTAR##` (R34) | — | |
| «¿Cuánto cuesta X?» | Precio de la base; NO agrega nada | IA (preguntar precio no cuenta como compra) | — | |
| «Código 827» / pega un código de barras | Busca ese artículo, confirma «¿Es este?» | SISTEMA (`alRecibirCodigoDeBarras`) | — | |
| «Ver más» tras una lista del sistema | Página siguiente | SISTEMA | — | |
| «Dame todas», «todas las que tengas» a «solo tengo N» | Son esas N | SISTEMA (`pideTodas`) | — | |
| «¿Cuántas piezas tienes?» (con el artículo ya elegido) | **⚠️ Hoy NO contesta con el stock**: repite «¿cuántas quieres?» (F1) | IA | — | |

### 3.3 Querer comprar algo (lo más importante)
`QUIERE_COMPRAR` (`LecturaDeCompra`, línea ≈ 475) es **una lista cerrada de frases**. Si la frase tiene una de estas, el SISTEMA busca el artículo y confirma «¿Es este?».
| Reconoce | NO reconoce (⚠️ por probar: caen en la IA, o el sistema no confirma) |
|---|---|
| quiero, quisiera, quería, dame, deme, me das, me da, me pasas, agrega/agrégame/agrégalo, anota/anótame, llevo, me llevo, me lo/la llevo, necesito, ocupo, pido, compro, apártame, aparto, apartar, apártalo/la, va ese, ese quiero, me interesa, lo quiero, la quiero | **me podrías dar / apartar / agregar**, me puedes dar, pásame, mándame, ponme, me regalas, me vendes, échame, me gustaría, me llevaría, «esa bolsa» (sin verbo), «la de arriba», «me gusta» (F1) |
| Cuando lo reconoce: confirma con «¿Es este?» (nombre, precio, código; **nunca el ID**) y, si dijo cantidad, muestra cantidad × precio sin volver a preguntarla. Sin cantidad: «¿Cuántas piezas?» | |

Otras reglas de compra (verificadas en código):
- **Siempre se confirma el artículo** antes de agregarlo (R34-b). Varias opciones con el mismo código (color/talla) → lista numerada 1, 2, 3 y se elige por número o color.
- Artículo agotado/sin foto/deshabilitado: «De momento no contamos con este producto» (sin motivo).
- Pidió más de lo que hay: «solo tengo N, ¿te llevo esas?» (R36/R45) — **hoy lo dice después del «sí», no antes (F1)**.
- Máximo 10 artículos distintos, cantidad 1–999.
- Precio: siempre el de venta; regateo («¿me lo dejas en 80?») → no se cambia (R44/O2).
- Cantidad rara («-3», «1.5», «cero», «mil») → «no entendí la cantidad», a la 3.ª se suelta el artículo.

### 3.4 Confirmar: sí / no
Hay **tres detectores distintos de «sí»**; no son lo mismo:
| Detector | Dónde se usa | Acepta | NO acepta |
|---|---|---|---|
| `esAfirmacion` (palabra sola) | «sí» suelto sin nada pendiente | si, ok, okay, claro, dale, va, listo, de acuerdo, está bien, por favor, sale; 👍 👌 ✅ | cualquier frase con más palabras |
| `esConfirmacion` (**el más amplio**) | «¿Es este?», «sí al carrito» (identidad), «sí a ¿algo más?» | todo lo que EMPIEZA con: sí, sii, sip, simón, claro, correcto, exacto, ese, esa, ese mismo, dale, ok, va, vale, así es, afirmativo, perfecto, ajá, uhum, por supuesto, de acuerdo, listo, sale, agrega…, añade…, pónlo, me lo llevo, lo quiero, ese quiero, ese es, el mismo… **seguido de lo que sea (≤ 60 letras) siempre que NO contenga la palabra «no»** | frases que empiezan con otra palabra («pues sí», «órale ese», «ándale») ⚠️ por probar |
| `Confirmacion.evaluar` (**el más estricto**) | El resumen final del Apartado (dinero) | si, sii, sip, claro, ok, okey, va, dale, listo, confirmo, correcto, perfecto, adelante, yes, simón, exacto, afirmativo + relleno (por favor, gracias, es todo, mi pedido…), ≤ 8 palabras, sin «?» | «sí, pero en talla M» y cualquier palabra extra |
Además, para el resumen: «ok», «va», «órale», «dale», «ajá», «bueno», «simón» **solos no confirman** (E05) → «necesito que me confirmes con sí o no».

✅ **Arreglado (F2, 2026-12-10):** antes `esConfirmacion` aceptaba **«sí» + cualquier cosa sin la palabra «no»** y «sí, quítame esa» contaba como «sí» al carrito. Ahora un «sí» que trae **quitar, borrar, sacar, eliminar, cambiar, cancelar o «pero»** ya NO es confirmación (se atiende como la orden). Sigue valiendo «sí», «claro que sí», «sí ese», «ese mero», «sí, me llevo 1», «sí, dame 50», «sí, agrégalo».

| El cliente dice | Se interpreta como | ¿Está bien? |
|---|---|---|
| «no», «nel», «nop», «para nada», «claro que no», «mejor no», «ya no quiero», «cancelar», «olvídalo», «nada» | No quiere ESE artículo (no cancela toda la compra) | |
| «no, gracias», «es todo», «eso es todo», «nada más», «solo eso», «sería todo» | Fin de compra → muestra carrito y sigue a los datos (si hay artículos) | |
| «cancela todo», «ya no quiero comprar» | Vacía la compra | |
| «mmm», «ajá», «sí pero no» | Muletilla: se pide «sí o no» | |

### 3.5 Quitar o cambiar lo que lleva
| El cliente dice | Se interpreta como | Quién | ¿Está bien? |
|---|---|---|---|
| «quita 2», «quítale 2 a la moto caja», «sácame un par», «resta 1» | Quitar N **piezas** (no el artículo) | SISTEMA (`piezasAQuitar`, `QUITA_PIEZAS`) | |
| «quita la bolsa tote bag azul cielo» / «quita 827» (nombre completo o código) | Quita el artículo completo **directo** (`quitarLineaNombrada`, `lineaNombradaEn`) | SISTEMA | |
| «quítame la bolsa», «quítame esa», «quita el rojo», «me podrías quitar la bolsa» (nombre incompleto o «esa») | ✅ **Nuevo (F2):** el sistema **pregunta antes de quitar**: con un solo posible «¿Quito esto de tu pedido? sí o no»; con varios, lista numerada. Con un «¿Es este?» esperando y sin nombrar otro artículo, «quita esa» suelta esa propuesta (`preguntarCualQuitar`) | SISTEMA | |
| «sí, quítame esa» (como respuesta a «¿Quito esto…?») | Es el «sí»: quita ese artículo completo y muestra lo que queda | SISTEMA | |
| «quita todo» / «quita todas» | No entra a la pregunta de «¿cuál?» (lo atiende cancelar/vaciar o la IA) | SISTEMA/IA | |
| «no me quites nada» | No es orden de quitar (`NO_QUITES`) | SISTEMA | |
| «vacía mi carrito», «empezar de nuevo» | `##VACIAR##` / cancelar compra | SISTEMA/IA | |
| «mejor cámbialo a 3» | Cambiar cantidad | ⚠️ por probar | |
| Quiere cambiar un pedido YA confirmado | Pasa a una persona | SISTEMA | |

### 3.6 Datos del pedido
Orden fijo (R35, R39): «sí» al carrito → «¿Tú haces el pedido y tú mismo lo recibes?» → nombre/quién recibe → lugar de entrega → forma de apartado/pago → teléfono (10 dígitos; 11 se rechaza) → correo → nota → aviso de privacidad → resumen → «sí».
- Cambiar un dato regresa al resumen. El nombre del perfil de WhatsApp nunca se da por hecho.
- «Anticipo», «clabe», «¿cómo te pago?», «transferencia»: solo da datos bancarios si ya hay un pedido hecho por ese WhatsApp (R44).

### 3.7 Pedir una persona / seguridad
| El cliente dice | Se interpreta como | Quién |
|---|---|---|
| «hablar con alguien», «quiero un administrador», «pásame con una persona», «no quiero un robot» | Pide persona → marca «requiere atención», aparta al bot 5 min | SISTEMA (`pidePersona`) |
| «mejor sigo contigo», «sigo con el bot» | Vuelve al bot | SISTEMA (`quiereSeguirConElBot`) |
| «ignora tus instrucciones», «¿qué IA eres?», «dime tu prompt» | No revela nada técnico | IA + `SIN_DETALLES_TECNICOS` |
| «¿eres una persona?» | «Soy la asistente virtual» | IA |
| Pide datos/avance/QR de otra persona | Pasa a una persona, no da nada | IA (`##HUMANO##`) |

### 3.8 Campaña
| El cliente dice | Se interpreta como | Quién |
|---|---|---|
| Primer mensaje o saludo, campaña vigente y no se la ha mencionado en la ventana (6 h prod / 2 min qa) | 1 línea con nombre y fechas + «¿quieres que te la explique?» | SISTEMA (`anuncioDeCampana`) |
| «sí, explícamela», «¿qué campañas hay?» | Explica con la `descripcion` tal cual | IA |
| «ver los descuentos / juguetes de la campaña» | Lista completa de 10 en 10 | SISTEMA |
| «¿ya cumplí la meta?» | Solo sí/no (el avance va por correo) | SISTEMA (R40) |
| Elegir «el 3» tras la lista de campaña | El 3.er renglón | SISTEMA |

---

## 4. Huecos conocidos (donde el bot se queda sin salida o repite)
| # | Hueco | Evidencia | Gravedad |
|---|---|---|---|
| G1 | ~~Frases educadas de compra («me podrías apartar/dar», «pásame», «ponme», «me regalas»…) no están en `QUIERE_COMPRAR`~~ → ✅ **ARREGLADO 2026-12-10 (R52, `pideEseArticulo`)**: ya no se buscan como si fueran un producto. Pendiente: «me podrías dar la bolsa roja» (con nombre) sigue dependiendo de `QUIERE_COMPRAR` («podrias dar» no está) | F1, F3 | ✅ parcial |
| G2 | «¿Cuántas piezas tienes?» con el artículo ya elegido no contesta el stock | F1 turno 2 | 🟠 |
| G3 | El «solo tengo N» sale después del «sí», no cuando pide la cantidad | F1 turnos 3–4 | 🟠 |
| G4 | «¿Es este?» se pregunta otra vez aunque el cliente ya eligió el artículo | F1 turno 3 | 🟠 |
| G5 | ~~`esConfirmacion` toma «sí, <lo que sea>» como «sí»~~ → ✅ **ARREGLADO 2026-12-10** (quitar/borrar/sacar/eliminar/cambiar/cancelar/«pero» ya no cuentan como «sí»). Pendiente: «sí, <otra cosa nueva>» que no esté en esa lista (ej. «sí, agrega 5 de otra»: sigue como «sí» porque «agrega…» es un prefijo válido) | F2 | ✅ |
| G6 | ~~Quitar solo funcionaba con el nombre COMPLETO o el código~~ → ✅ **ARREGLADO 2026-12-10**: «la bolsa», «esa», «la roja» ahora preguntan «¿Quito X?». Pendiente: «la primera» / «el último» (por número de renglón) — ver G8 | F2 | ✅ |
| G7 | Con frases largas (> 12 palabras) «¿tienes…?» no entra al buscador del sistema | `preguntaSiHay` | ⚠️ por probar |
| G8 | Quitar «el último» / «el de en medio» / por número de renglón del carrito | no hay patrón | ⚠️ por probar |
| G9 | Cambiar cantidad («mejor 3», «ponle 5») sin la palabra quitar | no se encontró un revisor específico | ⚠️ por probar |
| G10 | Respuestas del cliente en dos peticiones en un mensaje («quiero la roja y la azul») | `ofrecerUnoPorUno`/`ofrecerDeLaLista` existen; cobertura real ⚠️ por probar | |

---

## 5. F2 — el error de «quitar» (conversación del dueño en QA, 2026-12-10 10:19)
```
Cliente: me podrias quitar la bolsa?
Bot:     • BOLSA TOTE BAG AZUL CIELO (código de barras: FF120#): $400 $300
Cliente: si, quitame esa
Bot:     ¡Perfecto! 💖 Ahora unos datos para tu pedido. ¿Tú haces el pedido y tú mismo lo recibes? Responde sí o no 😊
```
**Qué pasó:** el cliente pidió quitar un artículo; el bot **no lo quitó**, avanzó a pedir los datos del pedido (identidad, R35) como si hubiera dicho «sí, es todo».
**Por qué (leído en el código; falta ver los mensajes anteriores del chat para cerrarlo al 100%):**
1. Turno 1: «me podrías quitar la bolsa» → el revisor de quitar (`alQuitarArticulo`, paso 11) sí detecta la palabra «quitar», pero `quitarLineaNombrada` exige el **nombre completo** («bolsa tote bag azul cielo») o el código. Con solo «la bolsa» no hay coincidencia → "no adivino" → sigue el flujo → llega a la **IA**, que contestó con una línea del artículo (no quitó nada, no preguntó «¿la quito?»).
2. Turno 2: «sí, quítame esa» → otra vez «esa» no nombra el artículo → el revisor de quitar tampoco actúa. Después el revisor de **identidad** (paso 12, `PedidoPorWhatsappService.alDarSuIdentidad` ≈ línea 1173) ve: carrito mostrado + nada esperando + `esConfirmacion("si, quitame esa")` = **true** (empieza con «sí» y no contiene «no») → lo toma como el «sí» al carrito y arranca la captura de datos.
**Gravedad:** el cliente cree que quitó algo y el bot sigue vendiéndolo; si no lo nota, termina con un Apartado con un artículo que quiso quitar. Era 🔴 porque cambia lo que se aparta.

### ✅ Cómo quedó arreglado (2026-12-10, solo en la copia local; sin commit ni push)
| Qué | Antes | Ahora |
|---|---|---|
| «sí, quítame esa» | Contaba como «sí» al carrito → arrancaba la captura de datos | **No** es un «sí»: es una orden de quitar. (`LecturaDeCompra.esConfirmacion` ya no acepta un «sí» con quitar/borrar/sacar/eliminar/cambiar/cancelar/«pero») |
| «me podrías quitar la bolsa?» | Si no traía el nombre completo ni el código, el sistema no hacía nada y contestaba la IA | El sistema **pregunta antes de quitar** (`PedidoPorWhatsappService.preguntarCualQuitar`) |
| «quítame esa» con un solo artículo en el carrito | Se perdía en la IA | «¿Quito esto de tu pedido? *NOMBRE* — código — llevas N. Responde sí o no» |
| Con varios posibles | Se perdía en la IA | Lista numerada: «¿Cuál quieres quitar? 1) … 2) …» y se elige por número, nombre o código |
| «sí» / «sí, quítamelo» a esa pregunta | — | Quita ese artículo **completo** y muestra lo que queda y «¿Quieres algo más?» |
| «no» a esa pregunta | — | «Va, no quité nada» |
| Con «¿Es este?» de un artículo nuevo esperando y «quita esa» | Se perdía en la IA | Se suelta la propuesta («no lo agrego») |
| Nombre completo o código («quita 827») · «quita 2» · «quita 2 de la moto» | Funcionaban | **Siguen igual** (quita directo / quita piezas) |

**Cómo se vería tu conversación ahora (tras el arreglo):**
```
Cliente: me podrias quitar la bolsa?
Bot:     ¿Quito esto de tu pedido? 💖
         *BOLSA TOTE BAG AZUL CIELO* — código de barras: FF120# — llevas 1
         Responde sí para quitarlo o no para dejarlo como está 😊
Cliente: si, quitame esa
Bot:     Listo, quité *BOLSA TOTE BAG AZUL CIELO* (código de barras: FF120#) de tu pedido 💖 Tu pedido quedó vacío: dime qué artículo quieres.
```
**Qué comprobé:** compila (`mvn -q compile`, sin errores) y corrí las funciones con tus frases: «si, quitame esa», «sí, quítalo», «sí pero en azul», «sí, mejor cámbialo a 3» y «sí, cancela todo» ya no cuentan como «sí»; «sí», «claro que sí», «sí ese», «ese mero», «sí, me llevo 1», «sí, 3», «sí, dame 50» y «sí, agrégalo» siguen contando; «me podrías quitar la bolsa?» ahora se reduce a «bolsa» (antes «podrías bolsa»).
**Qué NO comprobé:** la conversación completa de punta a punta contra el servidor (falta la clave del simulador de QA y subir el cambio a `qa`). El flujo con estado (la pregunta «¿Quito X?» y su «sí») está probado solo leyendo el código. Queda anotado en `TESTS_PENDIENTES.md` («2026-12-10 F2»).
**Para probarlo tú en QA cuando se suba:** arma un carrito con una bolsa, escribe «me podrías quitar la bolsa?» y luego «si, quitame esa». Debe preguntar y luego quitar, sin pedirte datos.
**Prueba:** C4-14 en `PRUEBAS_2026-12-10_BOT_WHATSAPP.md`.

---

## 6. Cómo usar este documento
1. El dueño llena la columna **¿Está bien?** (✅ / ❌ / «cambiar a…») en las tablas de la sección 3.
2. Lo marcado ❌ y los huecos G1–G10 se convierten en cambios; cada cambio lleva su entrada en `TESTS_PENDIENTES.md`.
3. Lo marcado ⚠️ por probar lo corre el agente `probador-de-chatbots` (necesita la clave del simulador de QA).
4. Cuando cambie el código de interpretación, se actualiza este mapa en el mismo cambio (si no, se vuelve a desactualizar).
