# Revisión del bot de WhatsApp: por qué se pierde el artículo y qué hacer

**Fecha:** 2026-12-02 · **Rama leída:** `feature/whatsapp-cloud-api` (copia local en `/home/user/wa`, con cambios sin commit).
**Alcance:** solo lectura. No se cambió código, no se llamó al simulador ni a servicios externos.
**Fuentes:** `CONVERSACIONES_SIMULADOR_2026-12-02.md` (P1–P5), `PRUEBAS_SIMULADOR_WHATSAPP.md` (corridas …100, …119–…122) y el código citado abajo.

Marcas usadas:
- **[Hecho]**: está en el documento del simulador o se ve en el código, de forma determinista.
- **[Inferencia]**: es lo más probable, pero falta la respuesta cruda de la IA o la consulta exacta a la base para confirmarlo.

Rutas abreviadas:
- `Recibir` = `src/main/java/com/ventas/key/hexagonal/whatsapp/aplicacion/servicio/RecibirMensajeWhatsappService.java`
- `Pedido` = `…/whatsapp/aplicacion/servicio/PedidoPorWhatsappService.java`
- `Lectura` = `…/whatsapp/dominio/modelo/LecturaDeCompra.java`
- `ChatWA` = `src/main/java/com/ventas/key/mis/productos/chatbot/ChatbotWhatsappService.java`
- `Base` = `…/mis/productos/chatbot/ChatbotBase.java`

---

## Resumen en 6 puntos (lo que más cuesta dinero o confianza)

1. **La IA no ve los artículos que ella misma ofreció.** `Recibir:1170-1172` (`historialPara`) cambia cualquier mensaje del bot que tenga un renglón con «$» y «barras», «×», «•», «-» o «*» por *«(el sistema le mostró artículos o su carrito con precios; no los repitas)»*. Su propia lista de P1/P3 y el «¿Es este?» del sistema llegan así, en blanco. En el turno siguiente la IA tiene que adivinar de qué artículo se habla. **[Hecho en el código]** Es la causa principal de que el artículo cambie en cada mensaje (P1, …100, …121).
2. **La IA tampoco sabe qué está esperando el sistema.** `Pedido:1707-1749` (`contextoParaElModelo`) le manda el carrito y la fase. No le manda `confirmacionPendiente`, `eleccionPendiente` ni `articuloEsperandoCantidad`. Cuando el sistema «suelta la espera» (`Pedido:1036`, `1051`, `1086`), la IA contesta sin saber que había una pregunta abierta, ni de qué artículo. **[Hecho]**
3. **Cada «sí» se lee con una regla distinta y en silencio:**
   - el resumen: `Confirmacion.evaluar`;
   - el «¿Es este?»: `Lectura.esConfirmacion:460`;
   - la cantidad: `Lectura.esAfirmacion:117`;
   - «dime el número»: `Lectura.eleccion:346`, que no acepta «sí».

   Si la respuesta no encaja, a veces se repite la pregunta (solo en el «¿Es este?», `Pedido:1019-1034`). Otras veces se suelta sin avisar (elección, cantidad, emoji 👍, «es todo»). **[Hecho]**
4. **Preguntar («¿tienes X?») va a la IA; pedir («quiero X») va al buscador del sistema.**
   - `quiereComprar` (`Lectura:142-144,183`) no reconoce «tienes».
   - El buscador del sistema sí encuentra la Bolsa cartera Cafe (P4/P5).
   - La IA, con un catálogo armado por palabras sueltas (`Base:796-813`) y la orden de «VARÍA cuáles» (`ChatWA:282`), no la ofrece. **[Hecho + Inferencia]**
5. **Los candados contra lo que inventa la IA son débiles en tres lugares:**
   - Un código sin «#» pasa porque el adaptador prueba agregándole «#» (`CatalogoParaPedidoJpaAdapter:78-79`).
   - El precio que escribe la IA **solo se corrige si el artículo es de campaña o tiene descuento** (`Pedido:418-420`, `return null` = se deja lo de la IA).
   - La «ref» de la IA se acepta si comparte **una sola palabra** de 3 letras con el nombre real (`LineaSolicitada.coincideCon:18-31`): «cartera» o «cafe» bastan. **[Hecho]**
6. **El hallazgo 5 está mal planteado.** Que 4 artículos tengan `CHC-002#` no es un dato duplicado: **el código de barras vive en `Producto`** (`Producto.java:67`) y todas las variantes (talla/color) lo comparten. «CARTERA TALLA BOLSA CAFE» es el producto «Cartera», con talla «Bolsa» y color «Cafe» (`ArticuloAVender.nombreVisible:55-64`). Pasa siempre que un producto tenga variantes, así que **un código de barras nunca identifica a un solo artículo**. **[Hecho]**

---

## A. Causa raíz por conversación

Orden de decisión verificado en `Recibir:330-456`:
1. pedir persona;
2. retomar;
3. resumen;
4. fotos;
5. meta;
6. quitar;
7. identidad;
8. datos para pagar;
9. datos;
10. código / confirmación / elección / cantidad (`alRecibirCodigoDeBarras`);
11. nombre ya mostrado;
12. búsqueda por nombre;
13. cambiar pedido;
14. lista de la campaña;
15. **IA** (`Recibir:455`);
16. marcas de la IA (`Recibir:471`, `946-1022`);
17. filtros (`Recibir:489-548`).

### P1 (…136) ❌ y H1 parte 2 (…100) ❌, mismo patrón

| Turno | Qué pasó | Quién y por qué |
|---|---|---|
| 3 «Tienes la Bolsa cartera Cafe?» | La IA ofrece 2 renglones con CHC-002#. Nunca ofrece la 267 (LCC-368) | **IA.** No hay código, y «tienes» no es `quiereComprar` (`Lectura:142`), así que ninguna regla actúa. Por qué no salió la 267: **[Inferencia]** el catálogo extra busca **cada palabra por separado**, 10 por palabra, ordenadas por largo: «cartera», «bolsa», «cafe» (`Base:796-813`); no premia al artículo que tiene las tres. El catálogo de la IA usa el **nombre del producto** sin talla ni color (`Base:817`, `880`; el detalle solo va con categoría, `Base:877`), mientras que el sistema usa `nombreVisible`. Además el prompt pide variar los artículos (`ChatWA:282`) y la temperatura es 0.7 (`Base:610`). |
| 4 «quiero 1» | «¿Es esta: Cartera (código de barras: CHC-002), $250? ¿Cuántas piezas?» | **IA.** `quiereComprar` sí, pero `codigoDeLoMostrado` no tiene palabras con valor («quiero» y «1» se descartan, `Lectura:313-332`), y `BusquedaDeArticulos.extraer` deja un término vacío (menos de 3 letras, `Pedido:1260`). La IA **ya no ve su lista del turno 3** (`Recibir:1170-1172`), así que propone uno de memoria. Escribe «CHC-002» sin «#» y **no lo frena nadie**, porque `opcionesPorCodigoDeBarras` prueba con «#» (`CatalogoParaPedidoJpaAdapter:78-79`). Pregunta cuántas piezas aunque el cliente dijo 1: lo hace por la regla C del prompt (proponer y esperar, `ChatWA:141-143`), que choca con la regla A (`ChatWA:135-138`), y porque al no ver la lista el artículo «no es claro». |
| 5 «es todo» | «Todavía no llevas ningún artículo» | **La IA escribió `##CARRITO##` y el sistema contestó** (traza `IA, SISTEMA:pedido`). Es correcto: el carrito sí estaba vacío. |
| 6 «sí» | «¿quieres 1 de la *Bolsa cartera color café*?» | **IA.** No hay nada pendiente en el sistema. Del historial solo ve las palabras del cliente: su propia propuesta del turno 4 lleva «barras» y «$», así que llega oculta. Toma el nombre que escribió el cliente. |
| 7 «es todo» | El sistema: «¿Es este? CARTERA TALLA BOLSA CAFE (737), 1 × $250» | **La IA escribió `##ARTICULO{ref 737, cantidad 1}##`** **[Inferencia: no hay respuesta cruda]** y `confirmarArticuloDeLaIa` (`Pedido:597-614`) lo convierte en «¿Es este?». La ref 737 pasa el candado porque «cartera» o «cafe» coinciden (`LineaSolicitada:18-31`). La IA tomó «es todo» como un «sí» a su propia pregunta del turno 6. |
| 8 «1» | «Todavía NO agregué… no entendí» | **SISTEMA**, `Pedido:1019-1028`. «1» no es `esConfirmacion` y la confirmación **ya traía cantidad 1**. El «1» repetía justo esa cantidad y debió tomarse como sí. |
| 9 «es todo» | «Todavía no llevas ningún artículo» | **SISTEMA tras la IA.** En `Pedido:1020-1021` «es todo» queda fuera del reintento, así que en `Pedido:1035-1036` **se suelta la confirmación sin decirle al cliente que el artículo no se agregó**. Luego la IA escribe `##CARRITO##` con el carrito vacío. El cliente creyó que pedía una bolsa y se fue con nada. |

**Causa raíz de P1:**
- La IA lleva el hilo sin memoria de los artículos (`Recibir:1170`) ni del estado pendiente (`Pedido:1707`).
- El sistema suelta su pregunta en silencio (`Pedido:1035`).

El código duplicado empeora el caso (la IA elige una variante al azar), pero **no es la causa**: P4 también falla con un artículo de código único entre las opciones.

### P2 (…137) ✅, …119 ✅, P5 (…140) ✅, …122 ✅

El sistema lleva todo el hilo. Cada respuesta coincide con su regla:
- «quiero + nombre» → `alBuscarArticuloPorNombre` (`Pedido:1254-1287`);
- «2» → `eleccion` (`Lectura:346`);
- «sí» → `esConfirmacion`;
- «1» → cantidad;
- «es todo» → resumen del carrito.

Un detalle sobra: después del «sí» se pregunta «¿Cuántas piezas?» aunque el stock sea 1 (`Pedido:998-1000`). Es un turno de más, pero no es un error.

### P3 (…138) ❌ y …120 ❌

| Turno | Qué pasó | Causa |
|---|---|---|
| 2 «Tienes la Bolsa cartera Cafe?» | Ofrece CLC-002 y dos renglones iguales: «Bolsa Coach color café» CHC-002# | **IA**, igual que P1-3. Los dos renglones iguales salen porque en el catálogo cada variante es un renglón con el **mismo nombre de producto** y el mismo código; sin categoría no lleva talla ni color (`Base:877`, `901`). **[Inferencia]** La IA copió dos variantes que para ella se ven idénticas. |
| 3 «sí» | «¿Cuántas piezas de la cartera o bolsa en café?» | **IA.** Ya no ve su lista (`Recibir:1170`). El «sí» después de una lista de 3 no apunta a nada, y el sistema no tiene guardado qué se mostró. |

### P4 (…139) ❌ y …121 ❌

| Turno | Qué pasó | Causa |
|---|---|---|
| 2 «Quiero la Bolsa cartera Cafe» | El sistema lista 2 opciones y pide el número | `alBuscarArticuloPorNombre`. Las dos opciones sacan puntaje 1.0 porque la búsqueda trata el nombre como **bolsa de palabras** (`BusquedaDeArticulos.puntaje:63-70`): «Bolsa cartera Cafe» y «Cartera talla bolsa Cafe» empatan, aunque una coincide **exacta y en orden**. |
| 3 «sí» | La IA elige la opción 1 y pregunta cuántas | **SISTEMA y luego IA.** `eleccionPendiente.remove` (`Pedido:1044`) se hace **antes** de entender la respuesta. «sí» da -1 en `eleccion` y la espera **se suelta sin repreguntar** (`Pedido:1051`). La IA sí ve la lista del sistema: «1) CARTERA… — $250» no tiene «barras», «•», «-» ni «×», así que `tieneRenglonesDeArticulo` no la oculta (`Recibir:1181-1185`). Como no sabe que había una elección pendiente, «sí» lo toma como «la primera». En el confirmar artículo hay hasta 2 reintentos (`Pedido:1023-1033`); en la elección no hay ninguno. |
| 4 «1» | El sistema: «¿Es este? CARTERA TALLA BOLSA CAFE, 1 × $250» | **IA, luego SISTEMA:** la IA escribió `##ARTICULO##` y entró por `confirmarArticuloDeLaIa`. En …121 la IA eligió **734 CARTERA CARNE**, que no era ninguna de las dos opciones. Pasó el candado porque comparte «cartera» (`LineaSolicitada:18-31`). |

### Hallazgo 1: la pregunta de cantidad repetida

| Quién la hace | Dónde | Qué se ignora |
|---|---|---|
| IA | Regla C del prompt, que pide proponer y esperar (`ChatWA:141-143`), contra la regla A (`ChatWA:135-138`). Al no ver su lista (`Recibir:1170`), el artículo nunca le parece «claro» y no aplica A | El «1» de «quiero 1» (P1-4, …100) |
| SISTEMA | `BusquedaDeArticulos.extraer`: «un», «una» y «uno» están en `SIN_VALOR` (`BusquedaDeArticulos:20-22`) y no en `NUMEROS` (`:27-29`). «Quiero **una** bolsa cerezas» da cantidad null y luego «¿Cuántas piezas?» **[Hecho en el código; no se probó en el simulador]** | La palabra «una» |
| SISTEMA | La confirmación sin cantidad, con stock 1 (`Pedido:998-1000`) | Que solo hay 1 pieza |

### Hallazgo 7: la etiqueta `quien`

**[Hecho]** `TrazaDeTurno.quien:39-52` devuelve «IA» si no hay `IA_DESCARTADA` ni `IA_RETOCADA`, aunque después venga `SISTEMA:pedido`. Además el camino de las marcas (`Recibir:946-1022`) no deja ningún paso que diga que el texto de la IA se tiró.

Corrección: si los pasos traen `IA` y `SISTEMA:pedido`, que diga «SISTEMA (por marca de la IA)». Otra opción es marcar `IA_DESCARTADA:marca_pedido` en `atenderMarcasDePedido`.

### Hallazgo 6: la IA no es determinista

**[Hecho]** Temperatura 0.7 (`Base:610`), la instrucción de variar los artículos (`ChatWA:282`) y el recorte al azar (`Recibir:542`, `ThreadLocalRandom`). Con eso, la misma pregunta da listas distintas a propósito.

---

## B. ¿Es cierta la hipótesis del dueño?

**Sí, en parte.** Es cierto que cuando el cliente contesta con otro formato el bot pierde el hilo. Pero el formato es el disparador, no la causa:
- Aun cuando el cliente **sí** contesta como se espera, si el hilo lo lleva la IA, el artículo se pierde (P1-6 «sí», P3-3 «sí»). Pasa porque la IA no ve lo que ofreció (`Recibir:1170`) y no sabe qué espera el sistema (`Pedido:1707`).
- No hace falta «un modelo entrenado». Hacen falta **un solo estado compartido** y **un intérprete de respuestas que solo pueda elegir entre las opciones abiertas** (sección C).
- «Pedir en general» («¿tienes bolsas?») ya funciona (P2-2). Lo que falla es **elegir después** de una lista de la IA.

**Lista completa de los puntos que dependen de un formato fijo** (todos con `[Hecho]`):

| # | Momento | Regla | Qué no entiende hoy | Qué pasa si no encaja |
|---|---|---|---|---|
| 1 | «¿Es este?» | `Lectura.esConfirmacion:460` + `esNegacion:588` (`Pedido:991-1037`) | «1», «2» (cantidad como respuesta), «👍» (al normalizar queda vacío y `claro.isBlank()` se salta el reintento, `Pedido:1019-1020`), «es todo», «ese mero», «ándale» | Repite 2 veces y luego lo suelta. Con 👍 o «es todo» **lo suelta en silencio** (`Pedido:1035-1036`) |
| 2 | «Dime el número» (elección) | `Lectura.eleccion:346` (`Pedido:1044-1052`) | «sí», «la de 400», «la más barata», «la café» cuando las dos son café, «esa», «la segunda opción porfa» | **Se suelta en silencio** sin repetir las opciones y la IA decide (P4) |
| 3 | «¿Cuántas piezas?» | `Lectura.cantidad:74` + `esAfirmacion:117` (`Pedido:1076-1087`) | «nomás esa», «solo la que hay», «👍» | Se suelta en silencio |
| 4 | Pedir un artículo | `Lectura.quiereComprar:142-144` | «¿tienes…?», «me gustaría…», «mándame…», «la bolsa cerezas porfa» (sin verbo) | Va a la IA y su catálogo |
| 5 | «Quiero ver X» | `Lectura.estaNavegando:158-159` frena la búsqueda (`Pedido:1255`) | «quiero ver la bolsa cerezas» | Va a la IA |
| 6 | Nombre de lo ya mostrado | `Lectura.codigoDeLoMostrado:269` (necesita «código de barras» en el renglón, `Lectura:139-140`) | Las opciones numeradas del sistema (`TextosDePedido.cualOpcionPorNombre:165-171`) **no llevan código**, así que no se pueden resolver después por nombre | Va a la IA |
| 7 | «Es todo» | `Lectura.esFinDeCompra:125-136`, coincidencia exacta | «ya sería todo», «es todo por hoy», «listo eso» | Va a la IA |
| 8 | «Sí» al resumen | `Confirmacion.evaluar` (lista fija, máximo 8 palabras) | «sí, mándalo», «arre» | Va a la IA o pide «responde SÍ». **Aquí la rigidez es correcta: crea el Apartado** |
| 9 | ¿Hay un resumen vivo? | `Recibir.ultimoMensajeDelBotEsElResumen:866-881`, busca **textos** del bot | Si cambia el texto de la plantilla, se rompe | Descarta el resumen |
| 10 | Pedir persona | `Lectura.pidePersona:165` | «me atiende alguien?» funciona; «quiero que me llame la señora» no | Va a la IA |
| 11 | Marcas de la IA | `InterpreteDeMarcas` (`Recibir:951-956`) | JSON mal escrito | `marcaIlegible` |
| 12 | Saludo con algo pendiente | `ContextoDeCampana.esSaludo` (`Pedido:1007`) | «buenas, oiga…» con texto | Se toma como intento fallido |
| 13 | Identidad y datos | `PreguntasDeIdentidad` y `PreguntasDeDatos` | **No se revisaron a fondo en esta revisión** | — |

---

## C. Diseño para entender respuestas libres

| | (1) La IA clasifica la intención en JSON; el sistema guarda el estado y redacta | (2) Se quedan las reglas y se agrega «respuesta ambigua → repetir opciones» | (3) Entrenar o ajustar un modelo propio |
|---|---|---|---|
| Qué resuelve | Respuestas libres («la de 400», «sí» con 1 opción, «quiero 2 de las cerezas», errores de ortografía), siempre contra **opciones cerradas** | Que nada se suelte en silencio; el cliente al menos ve la pregunta otra vez | Algo de comprensión del lenguaje |
| Qué no resuelve | Nada esencial si el estado es único | «la de 400», «la café», «la primera porfa»: el cliente tiene que repetir hasta escribir el formato | **Ni el estado compartido ni la ceguera del historial**, que son la causa real. El catálogo cambia a diario: un modelo ajustado no lo sabe |
| Costo | 1 llamada corta extra **solo** en los turnos con una pregunta abierta que la regla rápida no entendió. Con temperatura 0 y salida JSON con esquema, son centavos al día con este volumen **[Inferencia]** | Casi cero | Alto: datos etiquetados (cientos de conversaciones que hoy no hay), reentrenar con cada cambio, MLOps. **Exagerado para este negocio** |
| Riesgo de dinero | Bajo si el intérprete **solo puede elegir ids de la lista abierta** y nunca crea el pedido | Muy bajo, pero los clientes se cansan y abandonan | Alto: un modelo propio puede inventar con más seguridad y es difícil de auditar |
| Riesgo de confianza | Bajo: se hacen menos preguntas | Medio: el bot «no entiende» y repite | Medio |

**Recomendación: la opción (1), hecha en pasos chicos, con los arreglos de (2) como paso 0.** (3) no: el problema es de estado, no de lenguaje.

**Principio:** la IA **conversa y clasifica**; el sistema **decide, guarda y redacta** todo lo que tenga artículo, precio, cantidad o carrito.

### Orden de implementación (cada paso se prueba solo en el simulador)

0. **Arreglos rápidos, sin IA nueva** (opción 2):
   - a) En la elección pendiente, no hacer `remove` antes de entender. Con una respuesta corta que no se entiende, **repetir las opciones** (2 intentos, igual que `Pedido:1019-1034`). Si es «sí» y hay 1 opción, que valga como sí; si hay varias, que repita.
   - b) En `confirmacionPendiente`: un número igual a la cantidad ya dicha, o un número cuando no había cantidad, cuenta como «sí» con esa cantidad. 👍 o ✅ cuentan como sí (reusar la lógica de `Confirmacion:37-42`). «Es todo» con una confirmación pendiente pregunta «¿Agrego *X* y cerramos?». **Nunca soltar en silencio**: si se suelta, decir «no agregué X».
   - c) Agregar «un», «una» y «uno» = 1 en `BusquedaDeArticulos` (`:20-29`).
   - d) Que las opciones numeradas del sistema lleven el código de barras, para que `codigoDeLoMostrado` las encuentre después.
   - e) En `BusquedaDeArticulos.puntaje`, dar más puntos a la coincidencia exacta y en orden (por ejemplo 1.0 contra 0.97), para que «Bolsa cartera Cafe» gane sola.
   - f) Corregir `TrazaDeTurno.quien`.
1. **Estado único «foco de compra»** (sección D), guardado en `whatsapp_estado_compra` con una clave nueva. La tabla ya guarda JSON por clave (`EstadoPorCliente`), así que **no hace falta migración** **[Inferencia: confirmar que el adaptador no limita las claves]**. Al principio solo se escribe junto a lo de hoy.
2. **Darle el estado a la IA:**
   - En `contextoParaElModelo`, una sección «ESPERANDO RESPUESTA A: …» con las opciones numeradas y su ref.
   - En `historialPara`, en lugar del texto genérico, **un resumen de lo que se mostró con su ref** («el bot mostró: 1) Bolsa cartera Cafe [ref 267] $400; 2) …»). Esto solo ya cura P1 y P3.
3. **El intérprete** (llamada corta, temperatura 0, salida JSON con esquema), solo cuando hay una pregunta abierta y la regla rápida (`esConfirmacion`, `eleccion`, `cantidad`) devolvió «no sé». Salida cerrada: `{intencion: CONFIRMA|NIEGA|ELIGE|CANTIDAD|CONFIRMA_Y_CANTIDAD|OTRA_PREGUNTA|PIDE_OTRO_ARTICULO|FIN|SALUDO|PERSONA|AMBIGUO, opcion:n, cantidad:n, termino:"…"}`. El sistema valida que `opcion` esté en la lista, que `cantidad` esté entre 1 y el stock, y que sea el turno correcto. Con `AMBIGUO`, repite las opciones con la plantilla.
4. **«¿Tienes X?» lo resuelve el buscador del sistema** (sección E), no la IA.
5. **La IA deja de escribir listas de artículos.** Si quiere mostrar algo, devuelve `BUSCAR{termino}` y el sistema arma la lista desde el catálogo (con nombre, precio y código reales) y la guarda como opciones abiertas.
6. **Prompt:** se quita la regla C de que la IA proponga «¿Es este?», porque eso ya lo hace el sistema (`ChatWA:141-143`). La regla B pasa a ser «si no dijo cantidad, no preguntes: el sistema pregunta». «VARÍA cuáles» (`ChatWA:282`) solo aplica a pedidos generales.

---

## D. Un solo «artículo elegido»

**El problema hoy [Hecho]:**
- Hay 4 estados sueltos en `Pedido`: `confirmacionPendiente`, `eleccionPendiente`, `articuloEsperandoCantidad` y `carritoMostrado` (`Pedido:89`, `958`, `1161`, `1167`).
- La IA no ve ninguno de ellos.
- Las listas de la IA no quedan en ningún estado.

**Propuesta:**
```
FocoDeCompra {
  preguntaAbierta: NINGUNA | CONFIRMAR_ARTICULO | ELEGIR_OPCION | CANTIDAD | RESUMEN | DATO_<x>
  opciones: [{n:1, articuloId:267, nombre, precio, codigo}, …]   // todo lo último que se MOSTRÓ, lo mostrara quien lo mostrara
  articuloEnFoco: {articuloId, nombre, precio, codigo} | null
  cantidadDicha: Integer | null          // se guarda en cuanto el cliente la dice, en cualquier mensaje
  intentos: int
  actualizadoEn
}
```

Reglas del foco:
- **Un solo dueño:** solo el sistema escribe el foco. La IA lo **lee** (en el contexto) y **propone** cambios (intención JSON o marcas), y el sistema los valida.
- **Toda lista que vea el cliente se guarda en `opciones`.** Así «la de 400», «la primera» o «sí» (con una sola opción) se resuelven sin adivinar.
- **`cantidadDicha` no se vuelve a preguntar.** Si el cliente dijo «quiero 2» antes de elegir, se respeta después. Hoy esto ya pasa en `EleccionPendiente.cantidad`, pero no en los caminos de la IA.
- **Una marca de la IA se compara con el foco:** si la ref no está en `opciones` ni es el `articuloEnFoco`, no se propone (en lugar de `coincideCon`, que acepta con una sola palabra). Si el foco está vacío, la marca solo puede abrir un «¿Es este?».
- **Cambiar de tema no borra el foco.** El foco se borra al agregar, al decir «no» o cuando se vence. Si el cliente vuelve («sigo con lo mío»), el sistema repite la pregunta abierta.
- **Lo que el sistema suelta, lo dice** («No agregué X»).

---

## E. Preguntas «¿tienes X?»

1. **El sistema contesta primero.** Si `esPreguntaLibre` (`Pedido:975`) o el mensaje empieza con «tienes», «hay», «manejan» o «venden», se extrae el término (`BusquedaDeArticulos.extraer`) y se corre la **misma** `buscarPorNombre` que en «quiero X».
   - Con 1 a 3 resultados: plantilla «Sí, tengo: 1) Nombre — $precio — código… ¿Cuál quieres?», y se guardan en `opciones`.
   - Con 0 resultados, o si el término es una categoría («bolsas»): pasa a la IA, como hoy.
2. **La búsqueda premia la frase completa**: primero el nombre exacto, luego todas las palabras en orden, luego todas sin orden. El catálogo extra para la IA (`Base:796-813`) también debe buscar **primero la frase completa** y no solo palabras sueltas.
3. **El nombre del artículo es uno solo.** El catálogo de la IA usa `producto.nombre` (`Base:817`, `880`) y el sistema usa `nombreVisible` (producto + talla + color). Hay que mandarle a la IA `nombreVisible` con su ref. Así no existen dos renglones idénticos (P3) y su nombre coincide con el del «¿Es este?».
4. **Candados contra lo inventado, sobre cada renglón con código que escriba la IA:**
   - a) Reescribir el renglón **siempre** con nombre, precio y código canónicos de la base (hoy `unificarPrecios` solo lo hace con campaña o descuento, `Pedido:418-420`).
   - b) Si el código no coincide **exacto**, ya sea porque le falta el «#» o porque el par nombre-código no corresponde, se corrige o se quita.
   - c) Si el código es de un producto con varias variantes y el renglón no dice cuál, se reemplaza por la lista de variantes numerada.
5. **Nunca un precio de la IA sin validar.** Hoy, un artículo sin campaña ni descuento con un precio equivocado de la IA **sale tal cual** al cliente. **[Hecho: `Pedido:418-420`.]**

---

## F. Casos de prueba (cliente real)

Cada caso compara contra `GET /catalogo`. «Debe» = el resultado esperado.

**Respuestas libres a una pregunta cerrada**
1. «Quiero la Bolsa cartera Cafe» → 2 opciones → «sí». Debe repetir las opciones; no elige.
2. Igual → «la de 400». Debe dar «¿Es este? BOLSA CARTERA CAFE $400 LCC-368».
3. Igual → «la primera porfa», «la 2da», «esa de 400 pesos». Debe elegir la correcta.
4. Igual → «la café». Las dos son café: debe repetir y pedir el número o el precio.
5. «¿Es este?» → «👍». Debe tomarlo como sí.
6. «¿Es este? … 1 × $400» → «1». Debe tomarlo como sí y agregar 1.
7. «¿Es este?» (sin cantidad) → «2». Debe tomarlo como sí con 2, o avisar «solo hay 1».
8. «¿Es este?» → «es todo». Debe preguntar «¿Agrego X y cerramos?» y nunca terminar con el carrito vacío en silencio.
9. «¿Cuántas piezas?» → «nomás esa» o «la que haya». Debe agregar 1.

**Cantidad en la misma frase**

10. «quiero 2 de la cerezas» (stock 1). Debe avisar que solo hay 1 y no volver a preguntar el artículo.
11. «quiero una bolsa cerezas blanca». No debe preguntar «¿cuántas piezas?».
12. «dame dos bandoleras, la beish y la cafe». Debe pedir confirmación de 2 artículos distintos, 1 de cada uno.

**Preguntar en lugar de pedir**

13. «Tienes la Bolsa cartera Cafe?». Debe ofrecer **la 267 $400 LCC-368** primero.
14. «¿tienes bolsa cereza blanca?» (mal escrito). Debe ofrecer la 564.
15. «¿tienes bolsas?» → «la de cerezas». Debe dar «¿Es este? Bolsa cerezas Blanca $550».
16. «¿Tienes iPhone?». No debe inventar nada.
17. «¿cuánto cuesta la cartera?» (CHC-002# con 4 variantes). Debe listar las variantes con su color o talla; no un solo renglón ambiguo.

**Cambios de opinión y temas en medio**

18. Tras el «¿Es este?» → «mejor la negra». Debe cambiar a la variante negra.
19. Tras el «¿Es este?» → «hola» → «sí». El «sí» debe agregar el artículo original.
20. Tras el «¿Es este?» → «¿a qué hora cierran?» → «sí». Debe dar el horario real y luego agregar el original.
21. Carrito con 1 → «quita la bolsa y ponme la cartera negra». Debe dar un carrito nuevo correcto.
22. «no, esa no» tras 2 opciones. Debe preguntar cuál busca.

**Varios mensajes seguidos y ortografía**

23. «quiero» / «la bolsa» / «cerezas», en 3 mensajes seguidos. Debe resolver a la 564 sin pedir datos.
24. «kiero la volsa serezas». Debe encontrarla o preguntar; no inventar.
25. «sí» dos veces seguidas al «¿Es este?». Debe agregar 1 sola vez.
26. «sii», «simon», «arre», «ándale» en cada pregunta cerrada. Deben dar el mismo resultado que «sí».

**Candados**

27. Revisar en los logs que ninguna respuesta tenga un código o un precio que no sea el de la base (incluido «CHC-002» sin «#»).
28. La IA escribe una ref que no se mostró. No debe abrir un «¿Es este?» de otro artículo.
29. El «sí» al resumen sigue siendo estricto: «sí pero cámbiame el lugar» **no** crea el pedido.

---

## G. Riesgos y lo que NO hay que tocar

**No tocar:**
- La creación del Apartado y su «sí» estricto: `Confirmacion.evaluar`, el margen C1 y el uso único del borrador (`Pedido:1472-1519`).
- La validación de stock, existencia y precio al agregar y al crear (`Pedido:519-550`, `crear`).
- Los precios de campaña y de cantidad (`preciosDe`, `precioQueSeCobra`).
- El candado de datos con el carrito vacío (`Recibir:785-812`), el guardián (`GuardianDeRespuestaIa`), `quitarLoQueNoSeOfrece` y `reemplazarCarritoDeLaIa`.
- El control de abuso y el escalado.

**Riesgos del cambio:**
- **El intérprete elige mal.** Mitigación: solo puede devolver ids de `opciones`, siempre se pasa por «¿Es este?», y nunca puede confirmar el resumen.
- **Dos dueños del estado durante la migración.** Mitigación: el paso 1 solo escribe el foco junto a lo de hoy y lo compara en los logs antes de usarlo para decidir.
- **Más llamadas a la IA** (costo y latencia). Mitigación: la regla rápida va primero y el intérprete solo actúa en turnos con una pregunta abierta que no se entendieron.
- **Más contexto para la IA** (tokens). El resumen de lo mostrado es corto (máximo 10 renglones).
- **Cambiar los textos de las plantillas rompe `ultimoMensajeDelBotEsElResumen`** (`Recibir:866-881`), que reconoce el resumen por su texto. Hay que moverlo al estado (`preguntaAbierta = RESUMEN`).
- **El código de barras por producto** es una regla del dominio: no se «arregla» en datos. El bot debe tratar el código como «producto» y elegir siempre la variante por talla o color.
- Tests: por la regla del dueño, cada paso deja su entrada en `TESTS_PENDIENTES.md` con los casos de la sección F.

**Lo que no se pudo verificar:**
- La respuesta cruda de la IA (sus marcas) en cada turno.
- El catálogo exacto que recibió la IA en P1 y P3.
- `PreguntasDeIdentidad` y `PreguntasDeDatos` a fondo.
- El comportamiento real de «quiero una …» en el simulador.

Lo marcado como **[Inferencia]** debe confirmarse con los logs `WhatsApp cliente …` de QA antes de implementar.
