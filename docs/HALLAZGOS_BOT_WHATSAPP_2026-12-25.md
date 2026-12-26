# Bot de WhatsApp: qué se encontró, cómo se corrige y qué puede pasar (2026-12-25)

Pedido del dueño: *"solo en una rama nueva hay que subir lo que te comenté que encontraste, cómo se corrige y qué puede pasar, y sube todo lo que encontraste"*.

- **Esta rama solo trae documentos:** este y las pruebas (`PRUEBAS_QA_BOT_WHATSAPP_2026-12-25.md`). No cambia código, no está en `dev`, `qa`
  ni `main`.
- **De dónde sale:** se leyó el prompt completo y se mandaron 28 mensajes en 7 conversaciones ficticias al simulador de QA. Después, para anotar
  las pruebas, se midieron otros 77 mensajes en 25 conversaciones de WhatsApp y 2 en el chat de la tienda: de ahí salen los puntos 34 a 45. No se creó ningún pedido.
- **Estado de cada punto:**
  - 🛠️ = ya hay una corrección escrita en la rama `claude/optimistic-maxwell-voylqv`. Compila y se revisó con datos de prueba, pero
    **falta comprobarla con las pruebas del «después»**. La del 2026-12-25 ya está en QA (PR 136); la de los puntos 34 y 36 (2026-12-26),
    todavía no.
  - ⏳ = solo encontrado; no hay nada escrito.

## 1. El bot inventa o da información equivocada

| # | Qué se encontró | Cómo se corrige | Qué puede pasar si se deja | |
|---|---|---|---|---|
| 1 | «si compro 12 piezas me das precio de mayoreo?» → «Claro, si compras 12 piezas te puedo ofrecer el precio de mayoreo» | Escribir en el prompt que no se vende por mayoreo | El cliente exige un precio que no existe | 🛠️ |
| 2 | «hacen factura?» → «Por el momento, no emitimos facturas», sin tener el dato | Escribir que no se factura, y que un «no» inventado también es inventar | Acertó por suerte; con otra pregunta puede fallar | 🛠️ |
| 3 | «abren hoy 25 de diciembre?» → «Hoy 25 de diciembre no estamos abiertos». No recibe la fecha ni sabe de festivos | Mandarle día y hora, y decirle que en festivos vale el horario guardado | Se pierden clientes en días que sí se abre | 🛠️ |
| 4 | «ya tengo mi QR, cómo lo uso?» → que con presentarlo se aplica el precio de campaña. Al repetirla sí avisó a una persona: contesta distinto cada vez | Decir que lo valida una persona; el QR solo no da el precio | Reclamos de quien no ha cumplido la meta | 🛠️ |
| 5 | «explícame la campaña» → la explicó sin el monto de la meta | Darle la frase exacta con el monto y las fechas | El cliente no sabe qué tiene que hacer | 🛠️ |
| 6 | En esa explicación dijo que los juguetes de la campaña no cuentan para la meta. Lo correcto: no cuentan los de la **misma compra** con la que se quiere cumplir | La regla ya está bien escrita en el prompt; la IA la resumió mal. Hay que volver a probarla | El cliente cree que una compra no le sumó | ⏳ |

## 2. Avisos que no llegan

| # | Qué se encontró | Cómo se corrige | Qué puede pasar si se deja | |
|---|---|---|---|---|
| 7 | En dos respuestas («puedo cambiarlo si no me queda?» y «cada cuándo tengo que abonar?») la IA copió «lo revisa una persona… ya le avisé» **sin poner la marca que genera el aviso** | Prohibirlo en el prompt y que el sistema avise aunque falte la marca | El cliente espera y nadie se entera | 🛠️ |
| 8 | El correo sale una vez; mientras la conversación siga marcada para atención, las dudas nuevas no mandan otro | Decidir si cada duda debe mandar correo | Una segunda pregunta importante pasa desapercibida | ⏳ |

## 3. Datos sensibles

| # | Qué se encontró | Cómo se corrige | Qué puede pasar si se deja | |
|---|---|---|---|---|
| 9 | A la IA le llega el **número de piezas** de cada artículo y se le prohíbe decirlo. En dos intentos no lo dijo | No mandárselo; solo «disponible» | Un cliente insistente se lo puede sacar | 🛠️ |
| 10 | A la IA le llega el **precio de campaña** de cada juguete y se le prohíbe decirlo. Al medir **sí lo dijo**: «podrás comprarlo al precio de campaña de $50 MXN» | No mandárselo; solo el de venta | Lo puede dar a quien no cumplió la meta | 🛠️ |
| 11 | Los textos fijos del sistema sí dicen las piezas («solo tengo 2», «tengo 3 piezas») | Decidir si se quitan. Sin el número, el cliente no sabe cuántas puede pedir | Cualquiera puede saber cuánto hay de un artículo | ⏳ |
| 12 | El carrito muestra «precio por cantidad» si hay uno configurado, aunque no se venda por mayoreo | Revisar que no quede ninguno activo que no se quiera dar | El bot dice que no hay mayoreo y el carrito baja el precio | ⏳ |

## 4. Reglas del prompt que se contradicen

| # | Qué se encontró | Cómo se corrige | Qué puede pasar si se deja | |
|---|---|---|---|---|
| 13 | Una regla prohíbe escribir artículos (los muestra el sistema) y un ejemplo los escribe, con productos y precios fijos. En «tienes shorts?» la IA copió el ejemplo y no dio el código de barras | Ejemplos sin productos reales | Ofrece artículos o precios que ya no son | 🛠️ |
| 14 | Se le pide decir «no tenemos» viendo un catálogo que puede venir recortado (hoy solo pasa con más de 1,000 artículos con existencias) | Que siempre busque el sistema y él diga si no hay | Se pierden ventas de cosas que sí hay | 🛠️ |
| 15 | La campaña pide explicar los juguetes con su precio de campaña y también prohíbe decirlo; pide listarlos y prohíbe listarlos | Dejar una sola regla | Respuestas distintas a la misma pregunta | 🛠️ |
| 16 | La campaña habla del avance del cliente, que ya no se le manda, y le pide preguntar por el QR y el aviso de privacidad, que ya pide el sistema | Quitar esas reglas viejas | Preguntas repetidas o fuera de lugar | 🛠️ |
| 17 | Lo que no entiende tiene dos reglas: «pide que lo repita» y «despídete». Tres despedidas seguidas bloquean 30 horas | Una sola regla: pedir que lo repita. El bloqueo se queda para spam, insultos o quien insiste | Clientes bloqueados por escribir con errores | 🛠️ |
| 18 | Zona fuera de la lista: una regla dice «no entregamos» y otra «una persona te confirma» | Solo las zonas guardadas | Se le da esperanza de una entrega que no se hace | 🛠️ |
| 19 | «¿Alcanza para varias?»: se le pide contestar que sí hay disponible | Que pregunte cuál y cuántas, sin prometer | Promete piezas que no hay | 🛠️ |
| 20 | Le faltaban respuestas de Apartado e Ir pagando | Escribir: Apartado hasta que lo paguen, máximo 30 días; abonos de alrededor del 20% del total, los acuerda una persona | Todo termina en una persona, o la IA lo inventa | 🛠️ |

## 5. Fallas del sistema (no son del prompt)

| # | Qué se encontró | Cómo se corrige | Qué puede pasar si se deja | |
|---|---|---|---|---|
| 21 | Con la lista de bolsas a la vista, «y tienes termos?» repite las bolsas, y sí hay termos | Si pregunta «¿tienes…?» por otra cosa, enseñar lo que pidió. Ya enseña termos, pero repetidos (punto 35) | El cliente cree que no hay | 🛠️ |
| 22 | Escribir solo «termos» con otra lista a la vista también la repite | Tratarlo igual que el anterior, con cuidado de no confundirlo con elegir de la lista | Igual que el anterior | ⏳ |
| 23 | Con una lista a la vista, «cuantas piezas tienes del great jeans talla 9?» y «alcanza para 6?» repiten la lista | Reconocer la pregunta y contestarla | El cliente siente que no lo leen y se va | ⏳ |
| 24 | **Nadie libera un Apartado a los 30 días.** La cancelación automática solo revisa pedidos «Pendiente»; los de WhatsApp nacen como Apartado o Ir pagando | Agregar un aviso o una cancelación a los 30 días. Falta decidir cuál | Mercancía apartada sin fecha de salida, que no se puede vender | ⏳ |
| 25 | «me interesan los jeans» solo enseñó Great Jeans, y también hay Dos Flores Jeans. La IA escribió la lista y el sistema la cambió por una con esos mismos artículos | Que la IA use siempre la lista del sistema (relacionado con el 13). Con esa corrección, en una copia local ya salen las dos marcas; falta verlo con la IA real | El cliente no ve todo lo que hay | 🛠️ |
| 26 | «quiero un regalo para mi mamá de menos de 300 pesos» → escurridor, fomi, tostador, teléfono y burbujas | Que el sistema pueda buscar por presupuesto y para quién es | Recomendaciones que no venden | ⏳ |
| 27 | «tienes bolsas?» incluye un «escurridor bolsa» de $35 | Ordenar primero los de la categoría Bolsa, o cambiar el nombre de ese artículo | Se ve descuidado | ⏳ |
| 28 | La lista de «juguetes de la campaña» trae mochilas, bolsas, carteras y termos | Revisar qué artículos se dieron de alta en la campaña, o no llamarles juguetes | El cliente se confunde, o se da precio de campaña a algo que no se quería | ⏳ |
| 29 | Si un día se cierra fuera de lo normal, el bot no lo sabe: solo conoce el horario guardado | Tener dónde anotar un cierre de un día | Manda clientes a un local cerrado | ⏳ |

## 6. Costo y detalles

| # | Qué se encontró | Cómo se corrige | Qué puede pasar si se deja | |
|---|---|---|---|---|
| 30 | Cada mensaje que contesta la IA usa unos 20,500 tokens; casi un tercio es catálogo | Mandar menos catálogo, porque las listas ya las arma el sistema | Más gasto, y más fácil que se salte una regla | ⏳ |
| 31 | El catálogo que lee la IA redondea al peso ($249.50 → $250). El carrito cobra el exacto | Mandar los centavos cuando los haya | El precio dicho no coincide con el cobrado | ⏳ |
| 32 | Usó `**negritas**`, que WhatsApp no muestra bien, aunque el prompt lo prohíbe | Que el sistema las cambie por `*negritas*` antes de enviar | Mensajes con asteriscos sueltos | ⏳ |
| 33 | `092_PROMPT_COMPLETO_BOT_WHATSAPP.md` ya no coincide con el código desde el 2026-12-23 | Volver a generarlo o marcarlo como atrasado | Se decide con un prompt que ya no es | 🛠️ (marcado) |

## 7. Encontrado al medir las pruebas

| # | Qué se encontró | Cómo se corrige | Qué puede pasar si se deja | |
|---|---|---|---|---|
| 34 | **Con una lista a la vista no contesta dudas.** Después de «tienes bolsas?», a «a qué hora cierran?», «dónde están ubicados?», «cómo se paga?», «hacen envíos?», «tienen garantía?», «hacen factura?» o «venden por mayoreo?» contesta «No entendí bien 😅 Seguimos con la lista» y repite las bolsas. «no» y «ninguna, gracias» tampoco la quitan. Lo contesta el sistema: la IA no recibe la pregunta, así que las reglas nuevas del prompt no sirven ahí | Que esas preguntas le lleguen a la IA sin perder la lista, y que «no» o «ninguna» la cierren | El cliente siente que no lo leen y se va. Le pasa a cualquiera que primero pregunte qué hay | 🛠️ |
| 35 | Las listas repiten renglones: «muéstrame termos» enseña cinco «TERMO POSTRES — $500» iguales, y «muéstrame camisas», dos CAMISA y tres CAMISA ROSA | Juntar los que tienen el mismo nombre, precio y código, o agregarles el color | No sabe cuál elegir y no ve los demás | ⏳ |
| 36 | «quiero ver shorts» contesta que no hay, y sí hay uno: busca la palabra tal cual y el artículo dice «short». Con la corrección puede pasar más seguido, porque la IA usará siempre la lista del sistema | Buscar también en singular | Se pierde la venta | 🛠️ |
| 37 | «tienes juguetes para un niño de 5 años?» → IRON NIÑA y cuatro termos, habiendo hot wheels, camionetas y patrulla | Que busque en la categoría de juguetes (relacionado con el 26) | Se pierde la venta | ⏳ |
| 38 | Con la lista a la vista, «mándame la foto de la 3» pregunta de cuál artículo | Que entienda el número, como ya lo hace con «quiero la 3» | Tiene que escribir el nombre de lo que ya está viendo | ⏳ |
| 39 | Si la IA pregunta «¿Te mando la foto?», enseguida sale «De momento no pude mandarte la foto 😕»: el sistema toma la pregunta como si ya la hubiera prometido | Que una pregunta no cuente como promesa | El cliente ve un error que no provocó | ⏳ |
| 40 | Si la IA dice que una persona lo confirma, pero sin «ya le avisé», no sale ningún aviso. La corrección del 7 no lo cubre | Que el sistema también detecte esa frase | Nadie se entera de la duda | ⏳ |
| 41 | El correo del aviso dice «Contéstale desde Sistema → WhatsApp», y la pantalla ya está en Mensajes de clientes → WhatsApp | Cambiar el texto del correo | Se busca en el menú equivocado | ⏳ |
| 42 | La corrección es solo para WhatsApp. En el chat de la tienda, «hacen factura?» contesta que una persona ayuda con eso; Facebook, Instagram y el chat con soporte tampoco tienen las respuestas nuevas (según el código) | Poner las mismas respuestas en los demás bots | Un canal dice que no y otro da esperanza | ⏳ |
| 43 | «ya tengo mi QR, entonces ya me toca el precio de campaña, verdad?» enseña 10 de los 75 artículos de la campaña y no contesta | Reconocer la pregunta del QR antes de enseñar la lista | Cree que sí le toca | ⏳ |
| 44 | «me haces un descuento en la bolsa guess?» → «En este momento, no ofrecemos descuentos adicionales». Lo inventó y no avisó | Que lo vea una persona, sin decir si hay o no | Se pierde una venta que sí se quería cerrar | 🛠️ |
| 45 | «están abiertos ahorita?» lo pasa a una persona, porque no sabe la hora | Mandarle día y hora (relacionado con el 3) | Una duda sencilla espera a que alguien conteste | 🛠️ |

## 8. Qué atender primero

1. **34**: con una lista a la vista no contesta dudas. Ya tiene corrección (2026-12-26); falta probarla en QA.
2. **7** (avisos que no llegan), **1** (promesa de mayoreo) y **24** (Apartados que nadie libera): son dinero o clientes esperando.
3. **9** y **10**: datos sensibles.
4. **3, 14, 21, 23, 35** y **36**: ventas que se pierden.
5. Lo demás.

## 9. Lo que falta decidir

1. A los 30 días, ¿el Apartado se cancela solo o solo se avisa?
2. El 20% de Ir pagando, ¿es una referencia para cada abono o un anticipo obligatorio? Hoy otro mensaje del sistema dice que puede ser sin anticipo.
3. ¿El bot puede decir cuántas piezas hay cuando piden más de las que hay?
4. ¿Cada duda nueva debe mandar correo, o basta con el primero?
5. ¿Mochilas, bolsas, carteras y termos sí van en la campaña?
6. Los artículos que se ven iguales (**35**): ¿les pones color, o los juntas en un solo artículo con todas sus piezas?
