# Bot de WhatsApp: qué se encontró, cómo se corrige y qué puede pasar (2026-12-25)

Pedido del dueño: *"solo en una rama nueva hay que subir lo que te comenté que encontraste, cómo se corrige y qué puede pasar, y sube todo lo que encontraste"*.

- **Esta rama solo trae este documento.** No cambia código, no está en `dev`, `qa` ni `main`.
- **De dónde sale:** se leyó el prompt completo y se mandaron 28 mensajes en 7 conversaciones ficticias al simulador de QA. No se creó ningún pedido.
- **Estado de cada punto:**
  - 🛠️ = ya hay una corrección escrita en la rama `claude/optimistic-maxwell-voylqv`. Compila y se revisó con datos de prueba, pero
    **no se ha probado con la IA real** ni está en QA.
  - ⏳ = solo encontrado; no hay nada escrito.

## 1. El bot inventa o da información equivocada

| # | Qué se encontró | Cómo se corrige | Qué puede pasar si se deja | |
|---|---|---|---|---|
| 1 | «si compro 12 piezas me das precio de mayoreo?» → «Claro, si compras 12 piezas te puedo ofrecer el precio de mayoreo» | Escribir en el prompt que no se vende por mayoreo | El cliente exige un precio que no existe | 🛠️ |
| 2 | «hacen factura?» → «Por el momento, no emitimos facturas», sin tener el dato | Escribir que no se factura, y que un «no» inventado también es inventar | Acertó por suerte; con otra pregunta puede fallar | 🛠️ |
| 3 | «abren hoy 25 de diciembre?» → «Hoy 25 de diciembre no estamos abiertos». No recibe la fecha ni sabe de festivos | Mandarle día y hora, y decirle que en festivos vale el horario guardado | Se pierden clientes en días que sí se abre | 🛠️ |
| 4 | «ya tengo mi QR, cómo lo uso?» → que con presentarlo se aplica el precio de campaña | Decir que lo valida una persona; el QR solo no da el precio | Reclamos de quien no ha cumplido la meta | 🛠️ |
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
| 9 | A la IA le llega el **número de piezas** de cada artículo y se le prohíbe decirlo | No mandárselo; solo «disponible» | Un cliente insistente se lo puede sacar | 🛠️ |
| 10 | A la IA le llega el **precio de campaña** de cada juguete y se le prohíbe decirlo | No mandárselo; solo el de venta | Lo puede dar a quien no cumplió la meta | 🛠️ |
| 11 | Los textos fijos del sistema sí dicen las piezas («solo tengo 2», «tengo 3 piezas») | Decidir si se quitan. Sin el número, el cliente no sabe cuántas puede pedir | Cualquiera puede saber cuánto hay de un artículo | ⏳ |
| 12 | El carrito muestra «precio por cantidad» si hay uno configurado, aunque no se venda por mayoreo | Revisar que no quede ninguno activo que no se quiera dar | El bot dice que no hay mayoreo y el carrito baja el precio | ⏳ |

## 4. Reglas del prompt que se contradicen

| # | Qué se encontró | Cómo se corrige | Qué puede pasar si se deja | |
|---|---|---|---|---|
| 13 | Una regla prohíbe escribir artículos (los muestra el sistema) y un ejemplo los escribe, con productos y precios fijos. En «tienes shorts?» la IA copió el ejemplo y no dio el código de barras | Ejemplos sin productos reales | Ofrece artículos o precios que ya no son | 🛠️ |
| 14 | Se le pide decir «no tenemos» viendo un catálogo que puede venir recortado | Que siempre busque el sistema y él diga si no hay | Se pierden ventas de cosas que sí hay | 🛠️ |
| 15 | La campaña pide explicar los juguetes con su precio de campaña y también prohíbe decirlo; pide listarlos y prohíbe listarlos | Dejar una sola regla | Respuestas distintas a la misma pregunta | 🛠️ |
| 16 | La campaña habla del avance del cliente, que ya no se le manda, y le pide preguntar por el QR y el aviso de privacidad, que ya pide el sistema | Quitar esas reglas viejas | Preguntas repetidas o fuera de lugar | 🛠️ |
| 17 | Lo que no entiende tiene dos reglas: «pide que lo repita» y «despídete». Tres despedidas seguidas bloquean 30 horas | Una sola regla: pedir que lo repita. El bloqueo se queda para spam, insultos o quien insiste | Clientes bloqueados por escribir con errores | 🛠️ |
| 18 | Zona fuera de la lista: una regla dice «no entregamos» y otra «una persona te confirma» | Solo las zonas guardadas | Se le da esperanza de una entrega que no se hace | 🛠️ |
| 19 | «¿Alcanza para varias?»: se le pide contestar que sí hay disponible | Que pregunte cuál y cuántas, sin prometer | Promete piezas que no hay | 🛠️ |
| 20 | Le faltaban respuestas de Apartado e Ir pagando | Escribir: Apartado hasta que lo paguen, máximo 30 días; abonos de alrededor del 20% del total, los acuerda una persona | Todo termina en una persona, o la IA lo inventa | 🛠️ |

## 5. Fallas del sistema (no son del prompt)

| # | Qué se encontró | Cómo se corrige | Qué puede pasar si se deja | |
|---|---|---|---|---|
| 21 | Con la lista de bolsas a la vista, «y tienes termos?» repite las bolsas, y sí hay termos | Si pregunta «¿tienes…?» por otra cosa, enseñar lo que pidió | El cliente cree que no hay | 🛠️ |
| 22 | Escribir solo «termos» con otra lista a la vista también la repite | Tratarlo igual que el anterior, con cuidado de no confundirlo con elegir de la lista | Igual que el anterior | ⏳ |
| 23 | Con una lista a la vista, «cuantas piezas tienes del great jeans talla 9?» y «alcanza para 6?» repiten la lista | Reconocer la pregunta y contestarla | El cliente siente que no lo leen y se va | ⏳ |
| 24 | **Nadie libera un Apartado a los 30 días.** La cancelación automática solo revisa pedidos «Pendiente»; los de WhatsApp nacen como Apartado o Ir pagando | Agregar un aviso o una cancelación a los 30 días. Falta decidir cuál | Mercancía apartada sin fecha de salida, que no se puede vender | ⏳ |
| 25 | «me interesan los jeans» solo enseñó Great Jeans, y también hay Dos Flores Jeans. La IA escribió la lista y el sistema la cambió por una con esos mismos artículos | Que la IA use siempre la lista del sistema (relacionado con el 13) | El cliente no ve todo lo que hay | ⏳ |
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

## 7. Qué atender primero

1. **7** (avisos que no llegan), **1** (promesa de mayoreo) y **24** (Apartados que nadie libera): son dinero o clientes esperando.
2. **9** y **10**: datos sensibles.
3. **3, 14, 21** y **23**: ventas que se pierden.
4. Lo demás.

## 8. Lo que falta decidir

1. A los 30 días, ¿el Apartado se cancela solo o solo se avisa?
2. El 20% de Ir pagando, ¿es una referencia para cada abono o un anticipo obligatorio? Hoy otro mensaje del sistema dice que puede ser sin anticipo.
3. ¿El bot puede decir cuántas piezas hay cuando piden más de las que hay?
4. ¿Cada duda nueva debe mandar correo, o basta con el primero?
5. ¿Mochilas, bolsas, carteras y termos sí van en la campaña?
