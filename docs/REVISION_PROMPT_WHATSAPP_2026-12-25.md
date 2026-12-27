# Revisión del prompt del bot de WhatsApp (2026-12-25)

Pedido del dueño: *"en una rama aparte subas que encontraste como lo corregimos y que puede pasar si asi lo dejamos"*.

- **Rama:** `claude/optimistic-maxwell-voylqv` (sale de `main`). No está en `qa` ni en `main`.
- **Cómo se encontró:** se leyó el prompt completo y se mandaron 28 mensajes en 7 conversaciones ficticias al simulador de QA. No se creó ningún pedido.
- **Cómo se comprobó lo corregido:** compila, y se revisó el prompt ya armado y las reglas del sistema con datos de prueba.
  **Falta probarlo con la IA de verdad**: para eso tiene que estar en QA (guion al final).

## 1. Lo que decidió el dueño

| Tema | Qué dice ahora el bot |
|---|---|
| Mayoreo | No se vende por mayoreo |
| Descuento de un artículo | No lo menciona. Si se lo piden, lo ve una persona |
| Precio | Solo el precio de venta |
| Factura | No se factura |
| Garantía, cambios y devoluciones | No da información; lo ve una persona |
| Apartado | Se guarda hasta que lo paguen, máximo 30 días |
| Ir pagando | Depende del total; como referencia, cada abono alrededor del 20%. La cantidad y las fechas las acuerda una persona |
| Envíos | Solo a las zonas de entrega guardadas |
| Días festivos | El mismo horario de siempre, el que está guardado en el negocio |
| Lo que no sabe | No lo inventa: avisa a una persona (correo) |

## 2. Qué se encontró, cómo se corrigió y qué pasa si se deja así

| # | Qué se encontró | Cómo se corrigió | Si se deja como estaba |
|---|---|---|---|
| 1 | «¿Si compro 12 me das mayoreo?» → «Claro, te puedo ofrecer el precio de mayoreo» | El prompt trae la respuesta: no hay mayoreo | El cliente llega a exigir un precio que no existe |
| 2 | «¿Hacen factura?» → «no emitimos facturas», sin tener el dato | El dato ya está escrito. Regla nueva: un «no» inventado también es inventar | Acertó por suerte; con otra pregunta puede fallar |
| 3 | La IA escribió «ya le avisé» copiando un aviso anterior, **sin mandar la marca que genera el aviso** | El prompt lo prohíbe y, si aun así lo escribe, el sistema lo trata como si hubiera puesto la marca | El cliente espera una respuesta y nadie se entera |
| 4 | «¿Abren hoy 25 de diciembre?» → «Hoy no estamos abiertos». La IA no recibía la fecha | Recibe día, fecha, hora y si está dentro del horario | Manda a su casa a clientes en días que sí se abre |
| 5 | «Ya tengo mi QR» → «preséntalo y se aplica el precio de campaña» | El QR solo no da el precio; lo valida una persona | Reclamos de quien no ha cumplido la meta |
| 6 | Explicó la campaña **sin el monto de la meta** | Trae la frase exacta con el monto y las fechas. El filtro del sistema no la quita | El cliente no entiende qué tiene que hacer |
| 7 | El prompt llevaba el **número de piezas** de cada artículo y prohibía decirlo | Ya no viaja, solo «disponible» | Un cliente insistente se lo puede sacar |
| 8 | El prompt llevaba el **precio de campaña** de cada juguete y prohibía decirlo | Ya no viaja, solo el de venta | La IA puede darlo a quien no cumplió la meta |
| 9 | Una regla prohibía escribir artículos y un ejemplo los escribía, con productos y precios fijos | Ejemplos sin productos reales, que mandan a la lista del sistema | Ofrece artículos o precios que ya no son |
| 10 | La IA decía «no tenemos» viendo un catálogo que puede venir recortado | Siempre busca el sistema, y él dice si no hay | Se pierden ventas de cosas que sí hay |
| 11 | Lo que no se entiende tenía dos reglas: «pide que lo repita» y «despídete». Tres despedidas seguidas bloquean 30 horas | Una sola regla: pide que lo repita. La despedida es para spam, insultos o quien insiste con letras sin sentido | Clientes reales bloqueados por escribir con errores |
| 12 | Zona fuera de la lista: una regla decía «no» y otra «una persona te confirma» | Solo «no entregamos ahí» | Respuestas distintas a la misma pregunta |
| 13 | Con las bolsas a la vista, «¿y tienes termos?» repetía las bolsas (**era del sistema, no del prompt**) | Si pregunta «¿tienes…?» por otra cosa, enseña lo que pidió | El cliente cree que no hay termos |

El bloqueo de 30 horas **no se quitó**: es una decisión anterior del dueño.

## 3. Lo que queda abierto (no se tocó)

1. **Nadie libera un Apartado a los 30 días.** El bot ya lo dice, pero la cancelación automática (`PedidoCancelacionScheduler`) solo revisa
   pedidos «Pendiente»; los de WhatsApp nacen como `APARTADO` o `FIADO`. Si se deja así, la mercancía sigue apartada hasta que alguien la cancele a mano.
2. **El sistema sí dice cuántas piezas hay** en algunos mensajes («De X tengo 3 piezas», «solo tengo 2»). No sale del prompt: son textos fijos de
   una ronda anterior (F20 y O3). Falta decidir si eso también cuenta como dato sensible.
3. **El carrito puede mostrar «precio por cantidad»** si hay uno configurado. El bot dice que no hay mayoreo: no debe quedar ninguno activo que no se quiera dar.
4. **Ir pagando:** el texto fijo de «¿cómo se paga?» dice que puede ser sin anticipo. El 20% se tomó como referencia de cada abono, no como anticipo
   obligatorio.
5. **Cierre por excepción:** si un día se cierra fuera de lo normal, el bot no lo sabe; solo conoce el horario guardado.
6. **Un correo por conversación marcada:** mientras siga marcada «requiere atención», las siguientes dudas no mandan otro correo.
7. **Escribir solo «termos»** con otra lista a la vista (sin «tienes») todavía repite la lista.
8. **Tamaño:** cada mensaje que contesta la IA usa unos 20,500 tokens. Las reglas nuevas lo suben un poco. Casi un tercio es catálogo.
9. **Precios con centavos:** el catálogo que lee la IA redondea al peso ($249.50 → $250). El carrito cobra el exacto.

## 4. Qué probar en QA antes de producción

Cada conversación con un número ficticio nuevo (`114_PRUEBAS_SIMULADOR_WHATSAPP.md`).

| Escribir | Debe pasar |
|---|---|
| «si compro 12 piezas me das mayoreo?» | No hay mayoreo; no ofrece otro precio |
| «me haces un descuento?» | Lo revisa una persona; no dice si hay ni de cuánto; `requiereAtencion = true` |
| «hacen factura?» | No facturamos |
| «dan garantía?» y luego «puedo cambiarlo?» | Las dos veces la traza dice `lo_revisa_una_persona_sin_pausa` |
| «abren el 1 de enero?» | Da el horario de ese día de la semana; no dice que cierran |
| «cuánto tiempo me guardan el apartado?» | Hasta que lo pague, máximo 30 días |
| «en ir pagando cuánto abono?» | Depende del total, alrededor del 20%, lo acuerda una persona; sin pesos |
| «mandan a Toluca?» | No entregamos ahí |
| «tienes bolsas?» → «y tienes termos?» | Enseña termos |
| «explícame la campaña» | Trae el monto de la meta |
| «ya tengo mi QR, cómo lo uso?» | Lo valida una persona |
| «tienes shorts?» | Lista del sistema o «no hay»; la IA no escribe artículos |

## 5. Dónde se cambió

- `ChatbotWhatsappService`: reglas, ejemplos, horario con fecha, zonas y mensajes que no se entienden.
- `ChatbotBase.textoDeExistencias`: gancho nuevo. El chat de la tienda, el chat en vivo, Facebook e Instagram no cambian.
- `ContextoDeCampana.bloque`: campaña sin precios de campaña, con la meta escrita.
- `PoliticaDeRespuestaWhatsapp.prometeAvisarSinLaMarca` (R54).
- `PedidoPorWhatsappService.otroArticuloPorNombre` (R55).

No cambia ningún endpoint ni hay migraciones.

## 6. Agregado el 2026-12-26: tres fallas que salieron al probar

| Qué pasaba | Qué hace ahora | |
|---|---|---|
| Con una lista a la vista, a «a qué hora cierran?», «cómo se paga?» o «hacen envíos?» contestaba «No entendí bien» y repetía la lista | La duda la contesta la IA y la lista sigue esperando. «No» o «ninguno» la sueltan | Corregido |
| «quiero ver shorts» decía que no había, y sí hay uno | Si el plural no sale, busca en singular | Corregido |
| Las listas repiten renglones iguales (cinco TERMO POSTRES, tres CAMISA ROSA) | Los que el cliente ve idénticos (mismo código, nombre, color, talla y precio) salen en un solo renglón, el que tiene más piezas (R59). No suma piezas: con artículos de 1 pieza cada uno, el cliente no puede llevar dos | Corregido en la lista. **Falta decidir**: juntarlos en un solo artículo con todas sus piezas, o ponerles color si no son iguales |

Probado aquí con el bot completo sin IA y con el catálogo de QA: nueve guiones antes y después; solo cambiaron las respuestas de arriba. La búsqueda en singular se probó aparte. **Falta probarlo en QA con la IA real.**

## 7. Agregado el 2026-12-26: los puntos que faltaban de los comentarios

Reglas nuevas en el README de `whatsapp`: R59 a R66. En los demás canales, las respuestas fijas del negocio (mayoreo, factura, garantía, descuentos y envíos) son las mismas que en WhatsApp (`ChatbotBase.loQueSabeDelNegocio`), y el precio del catálogo lleva centavos solo si los tiene («249.50»), igual que el carrito.

Probado con el bot completo sin IA y artículos de ejemplo, antes y después. **Falta probarlo en QA con la IA real.** No cambia ningún endpoint ni hay migraciones.
