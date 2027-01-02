# Tests pendientes — back (proyecto_key)

Regla en `CLAUDE.md` (2026-10-06): ya no se escriben tests automáticos mientras el código cambia
tanto. Cada cambio nuevo deja aquí **qué test le falta y qué tiene que comprobar**, para escribirlos
el día que se decida. Lo más nuevo va arriba.

### 2027-01-01 Cobrar de contado y venta directa con un producto sin precio de compra
Dónde vive: `PedidoServiceImpl.updatePedido`, `VentaServiceImpl.saveVentaDetalle`

Debe comprobar:
- [ ] Cobrar de contado un pedido cuyo producto tiene `precio_costo` NULL → se guarda la venta, costo 0 en la línea y ganancia = subtotal − comisión. Antes: error 500 y no se cobraba.
- [ ] Venta directa de mostrador con ese producto → igual; el stock baja una sola vez. Antes: error 500.

Formato de cada entrada:

```
### 2027-01-01 Dos abonos a la vez: uno al grupo y otro suelto
Dónde vive: `AbonoServiceImpl.registrarAbono` (relee el pedido con bloqueo), `UnirPedidosService.abonar`

Debe comprobar (con MySQL real; H2 no reproduce `REPEATABLE READ`):
- [ ] Ir pagando de $100 en un grupo. Caja 1 abona $50 suelto sin confirmar; caja 2 abona $50 al grupo; confirma la 1 → `total_pagado` 100, `PAGADO`, una venta. Antes: 50 y «Falta pagar» con $100 en abonos.
- [ ] Igual con $40 suelto y $50 al grupo → `total_pagado` 90. Antes: 50.
- [ ] Caja 1 liquida el pedido y caja 2 le abona al grupo a la vez → la 2 recibe «ya está completamente pagado» y no guarda nada.

### 2027-01-01 Liquidar un crédito con un producto sin precio de compra
Dónde vive: `AbonoServiceImpl.lineasDeVentaDe`

Debe comprobar:
- [ ] Ir pagando de $100 cuyo producto tiene `precio_costo` NULL: abonar $100 → `PAGADO`, una venta con costo 0 en la línea. Antes: error 500 y el pedido seguía en «Falta pagar».
- [ ] Lo mismo en un Apartado y abonando al grupo.

### 2026-12-26 WhatsApp: factura, QR de la campaña, «5» al artículo de enfrente y el color VARIOS (R78)
Dónde vive: `PreguntasDelNegocio` (`FACTURA`, `USAR_EL_QR`, `soloLeFaltaSaberDeLaFactura`, `hablaDeSuQr`), `PoliticaDeRespuestaWhatsapp.diceQueUnaPersonaVeElQr`, `CantidadSuelta`, `BusquedaDeArticulos.deColorVarios`, `PedidoPorWhatsappService.deColorVarios`, `RecibirMensajeWhatsappService`

Debe comprobar:
- [ ] «hacen factura?», «¿facturan?», «me facturan mi pedido?», «factura?» → «no facturamos», sin correo ni marca, y las piezas que había dicho se conservan.
- [ ] «si compro 12 piezas me dan factura?» y la IA lo pasa a una persona → «no facturamos». «dan factura y garantía?» → a una persona.
- [ ] «ya tengo mi QR de la campaña, cómo lo uso?» → el aviso, un solo correo, conversación marcada; con la tienda cerrada, con el horario.
- [ ] El cliente habla de su QR y la IA dice «una persona del negocio te puede ayudar a validarlo» → el aviso. «para qué sirve el QR?», «no me ha llegado mi QR», «puedo pagar con QR?» → contesta la IA.
- [ ] El bot enseñó un artículo con su código y preguntó «¿Cuántas quieres?»; «5» → «¿Es este?» 5 × precio, y el «sí» agrega 5. Más de las que hay → lo dice. Con dos artículos o sin la pregunta → la IA.
- [ ] Con BOLSA CARTERA VARIOS (9) y otras carteras: «quiero 5 bolsas cartera varios», «si compro 5 piezas me das mayoreo?» y luego «de la bolsa cartera varios», «cuántas tienes de la bolsa cartera varios?» y «5» → 5 de esa bolsa.
- [ ] «quiero varios peluches», «5 bolsas cartera de varios colores», «varios modelos», «surtidas» → como antes.

### 2026-12-26 WhatsApp: el bot recuerda las piezas que dijo sin artículo (R77)
Dónde vive: `PiezasSinArticulo`, `PedidoPorWhatsappService` (`recordarPiezasSinArticulo`, `alDecirDeCualArticulo`, `seRevisanYa`), `GuardianDeRespuestaIa.sinPiezasDeCualquierArticulo`

Debe comprobar:
- [ ] «si compro 12 piezas me das mayoreo? y dan factura?» y luego «de la bolsa guess» (hay 4) → «Me pediste 12, pero… solo tengo 4 piezas», sin pasar por la IA.
- [ ] Igual con «bolsa guess», «¿y de la bolsa guess?», «quiero la bolsa guess», su código de barras y su número en una lista.
- [ ] Con un artículo del que sí hay 12 → «¿Es este?» con 12 piezas, y el «sí» agrega las 12.
- [ ] «mejor 5» → se revisan 5; «2 bolsas guess» → 2; «gracias», «no» o «surtidas» → se olvidan.
- [ ] «el set trae 12 piezas?», «a partir de 12 piezas es mayoreo?», «quiero 2 cosas», «quiero -3», «¿abren a las 12?» → no se guarda nada.
- [ ] La IA dice «puedes llevar 12 piezas a su precio de venta» → «¿De cuál artículo? Así reviso si alcanza»; si ya había dicho de cuál, «¿Estás buscando *X*?».
- [ ] «quiero 6 bolsas guess» de entrada → primero «¿Es este?», como antes.
- [ ] «compro una docena de bolsas guess» hoy se lee como 1 pieza (ya pasaba antes): decidir si debe leer 12.

### 2026-12-26 WhatsApp: no se ofrecen piezas de cualquier artículo (R76)
Dónde vive: `GuardianDeRespuestaIa.sinPiezasDeCualquierArticulo`, `RecibirMensajeWhatsappService`, el prompt de `ChatbotWhatsappService` (MAYOREO y MUCHAS PIEZAS)

Debe comprobar:
- [ ] «No manejamos mayoreo, pero te puedo apartar 12 piezas de cualquier artículo. ¿Te gustaría ver opciones?» → sin la oferta, con «¿De cuál artículo? Así reviso si alcanza» y una sola pregunta.
- [ ] «Puedes llevar las piezas que quieras de la *Bolsa Guess*: $350» → pregunta cuántas, no de cuál.
- [ ] «Dime las piezas que quieras», «¿Cuántas piezas quieres?», «siempre que haya», la meta de la campaña → igual.
- [ ] Con la IA real: «si compro 12 piezas me das precio de mayoreo?» → no hay mayoreo y pregunta de cuál; al decirlo, revisa si alcanza para 12.

### 2026-12-26 WhatsApp: mensajes enormes y acentos aparte (R75)
Dónde vive: `LecturaParaVer.meInteresan`, `LecturaConListaALaVista.pideOtraCosa`, `PreguntasDelNegocio`, `PoliticaDeRespuestaWhatsapp`, `CatalogoParaPedidoJpaAdapter.leerCategorias`

Debe comprobar:
- [ ] «y » repetido hasta 4096 letras → ninguna lectura truena.
- [ ] «me interesan las bolsas guess» → «bolsas guess»; con más de 3 palabras en el nombre → nada, como antes.
- [ ] «Ya le avisé a una persona del negocio», con la é en una letra o en dos → el aviso.
- [ ] «sí» después de «…campaña… ¿Quieres que te la explique?» → la explicación; si la campaña se nombra solo dentro de la pregunta → no.

### 2026-12-26 WhatsApp: el aviso de descuento y costo de entrega, y no decir cuántas hay (R73, R74)
Dónde vive: `PreguntasDelNegocio` (`DESCUENTO`, `COSTO_DE_ENTREGA`, `lugarDeLaEntrega`), `PoliticaDeRespuestaWhatsapp.diceQueUnaPersonaLoVe`, `RecibirMensajeWhatsappService.respuestaDelNegocio`, `PedidoPorWhatsappService` (`esZonaDeEntrega`, `decirCuantasHay`, `existenciasConAlgoPorConfirmar`), `TextosDePedido` (`siHayYCuantasQuiere`, `siHayYSiLoQuiere`, `siAlcanza`, `noAlcanzaPara`)

Debe comprobar:
- [ ] «¿me haces un descuento en la bolsa guess?», «hazme una rebaja» → el aviso, un solo correo, conversación marcada. «¿me das descuento por 12 piezas?», «el descuento de la campaña» → contesta la IA.
- [ ] «¿cuánto cobran por llevarlo a Tejupilco?», «¿tiene costo la entrega?» → el aviso. A un lugar que no es zona («a Toluca») → contesta la IA. «¿cuánto cuesta esa para llevar?», «¿hacen entregas a domicilio?» → no son de aquí.
- [ ] IA sin marca: «eso solo lo puede ver una persona del equipo», «una persona te confirma el costo de la entrega», «no tengo ese dato, pero al hacer tu pedido una persona se pone en contacto contigo» → conversación marcada y aviso.
- [ ] IA: «una persona se pone en contacto contigo para acordar la entrega», «¿quieres que lo revise una persona?» → sin aviso.
- [ ] Con un «¿Es este?» o un «¿cuántas piezas?» pendiente + descuento o costo de entrega → el aviso, y después «sí» o el número siguen con ese artículo.
- [ ] Artículo con 2 piezas: «¿cuántas tienes?» → que sí hay, sin el 2; «¿alcanza para 6?» → no alcanza para 6, sin el 2; luego «¿y para 2?» → sí alcanza, y «sí» agrega 2.
- [ ] El mismo artículo: «quiero 5» → «solo tengo 2 piezas» (R45, no cambia). Agotado → no disponible.

### 2026-12-26 WhatsApp: «¿Abren el 1 de enero?» (R72)
Dónde vive: `PreguntaPorUnDia`, `HorarioDeAtencion.deUnDia`, `PreguntasDelNegocio.leer`, `RecibirMensajeWhatsappService.respuestaDelNegocio`

Horario de los ejemplos: 11:00 a 18:00 de lunes a viernes, 16:00 a 17:00 sábado y domingo. Hoy: sábado 26/12/2026, 00:30.

Debe comprobar:
- [ ] «¿abren el 1 de enero?», «¿van a cerrar en año nuevo?», «el 1 de enero ¿a qué hora abren?» → «El viernes 1 de enero sí abrimos, de 11:00 a.m. a 6:00 p.m.»; nunca «cerrado», con la tienda abierta o cerrada en ese momento.
- [ ] «¿abren el 1 de febrero?» (lunes festivo) → lunes y su horario. «¿abren en días festivos?» → el horario completo.
- [ ] «¿abren mañana?» → «Mañana domingo», de 4:00 a 5:00 p.m.; «¿trabajan los lunes?» → «Los lunes».
- [ ] El mismo 1 de enero: a las 9:00 → «Hoy sí abrimos» y el horario; a las 14:00 y a las 20:00 → la respuesta de «¿están abiertos ahorita?».
- [ ] «¿abren el 25 de diciembre?» el 26 → con el año (2027); «29 de febrero» → el siguiente año bisiesto.
- [ ] «¿abren el 30 de febrero?», «¿abren el 31 y el 1?», «¿abren en la mañana?», «¿abren el sábado y tienen bolsas?», «¿puedo recoger el sábado?», «¿a qué hora abren?» → contesta la IA. Sin horario configurado → contesta la IA.

### 2026-12-26 WhatsApp: las 6 pruebas que fallaban con la IA real (R67 a R71)
Dónde vive: `PreguntasDelNegocio`, `LecturaParaVer`, `CategoriasDeLaTienda`, `OrdenDeLaLista.sueleSerPara`, `ContextoDeCampana.explicacionParaCliente`, `GuardianDeRespuestaIa.afirmaAlgoDeSuMeta`, `RecibirMensajeWhatsappService.contestarPreguntaDelNegocio`, `PedidoPorWhatsappService.alQuererVerUnTipo`, `CatalogoParaPedidoJpaAdapter.idsDeLaCategoria`

Debe comprobar:
- [ ] «¿están abiertos ahorita?» a las 14:00 → sí, hasta qué hora y el horario; a las 23:00 → cerrado y el horario. Lo de otro día está en R72, arriba.
- [ ] «¿cuánto tiempo me guardan el apartado?» → hasta pagarlo, máximo 30 días; «en ir pagando ¿cuánto tengo que dar de abono?» → alrededor del 20%; «¿cada cuándo tengo que abonar?» → las fechas se acuerdan. «¿cuánto debo?» y «¿cuánto sería de abono de la bolsa guess?» → no son de aquí.
- [ ] «¿dan garantía?» y luego «¿puedo cambiarlo si no me queda?» → el aviso, un solo correo, conversación marcada; nunca días ni condiciones. «puedo cambiarlo por otro color» → no es una devolución.
- [ ] «explícame la campaña» y «sí» después de «¿Quieres que te la explique?» → monto de la meta y fechas; con descripción del dueño no se repite el monto. Sin campaña vigente → contesta la IA. «ya tengo mi QR, ¿cómo lo uso?» → contesta la IA.
- [ ] IA: «cuando juntas $1,499 ya cumpliste la meta» se queda; «llevas $900» y «te faltan $300» se quitan.
- [ ] «me interesan los jeans» → la lista de jeans; «me interesan los dos», «me interesan los de la campaña» → no.
- [ ] «¿tienes juguetes para un niño de 5 años?» → primero carros, patrulla y lancha; sin lo que dice «niña» y sin termos. Igual si la IA pide `##LISTAR{"palabra":"niño"}##`.
- [ ] Categorías JUGUETES y JUGETES, BOLSA y BOLSAS → una sola lista, sin repetir ni saltarse renglones con «ver más». CAMIONES y CAMISONES → no se juntan.
- [ ] Con un «¿Es este?» o un «¿cuántas piezas?» pendiente, cualquiera de estas preguntas se contesta y el pendiente sigue.

### 2026-12-26 WhatsApp: listas, fotos, existencias, avisos y precios (R59 a R66)
Dónde vive: `LecturaConListaALaVista`, `OrdenDeLaLista`, `PromesaDeFoto`, `PoliticaDeRespuestaWhatsapp`, `ContextoDeCampana`, `PedidoPorWhatsappService` (`fotosDeLaLista`, `alPreguntarExistencias`, `otroArticuloPorNombre`), `CatalogoParaPedidoJpaAdapter`, `ChatbotBase` (`loQueSabeDelNegocio`, `pesos`)

Debe comprobar:
- [ ] «bolsas» → primero la categoría BOLSA; «ESCURRIDOR BOLSA» al final. «juguetes para niño» → la categoría, sin lo que dice «niña».
- [ ] Tres artículos con el mismo código, nombre y precio → un renglón, el de más piezas; con otro color u otro precio → aparte. «Ver más» no repite ni se salta ninguno. Lo mismo al dar el código.
- [ ] «**Bolsa Guess**» de la IA → «*Bolsa Guess*»; «*así*» y «2*3» no cambian.
- [ ] Sin foto: «¿Te mando la foto? 📸» y «si quieres te la mando» → no sale «no pude mandarte la foto»; «te la mando 📸» → sí sale.
- [ ] IA sin marca: «eso te lo confirma una persona del equipo» → conversación marcada y aviso; «¿quieres que te lo confirme una persona?» → no.
- [ ] Con campaña: «ya tengo mi QR, ¿ya me toca?», «¿cuántos me faltan?» → contesta la IA; «¿qué juguetes entran en la campaña?» → la lista.
- [ ] Lista a la vista + «foto de la 3» → foto del renglón 3; «fotos de la 1 y la 4» → dos fotos; «foto de la 9» → «¿De cuál artículo quieres la foto?».
- [ ] Lista a la vista + «¿cuántas hay de la 2?» → que sí hay, sin decir cuántas (R74), y espera su «sí»; «no» → regresa a la lista; «¿alcanza para 6?» → «¿De cuál quieres saber?».
- [ ] Lista de bolsas + «quiero ver termos» o «termos» → los termos; «otra cosa» → suelta la lista.
- [ ] Una conversación guardada antes de este cambio (elección o «¿Es este?» pendiente) se lee sin error.
- [ ] Precio 249.50 en el catálogo que lee la IA → «$249.50»; 250 → «$250».
- [ ] Facebook, Instagram, chat en vivo y sitio: «¿venden por mayoreo?», «¿facturan?» → que no; «¿tienen garantía?» → en redes `##ESCALAR##`, en el chat en vivo `##HUMANO##`.

### 2026-12-26 WhatsApp: dudas con la lista a la vista, «no» y «ninguno», y plural
Dónde vive: `LecturaDeCompra.esDudaDeLaTienda` y `rechazaLaLista`, `PedidoPorWhatsappService` (elección pendiente y `otroArticuloPorNombre`), `TextosDePedido.sinElegirNinguno`, `BusquedaDeArticulos.sinPlural`, `CatalogoParaPedidoJpaAdapter.agregarPorPalabra`

Debe comprobar:
- [ ] Lista de bolsas a la vista + «a qué hora cierran?», «dónde están ubicados?», «cómo se paga?», «hacen envíos?», «tienen garantía?», «hacen factura?», «venden por mayoreo?», «cuánto tiempo me guardan el apartado?» → contesta la IA; después «3» → «¿Es este?» con el renglón 3.
- [ ] Lista a la vista + «me la apartas?» → «¿cuál de estas quieres?»; + «con lo que te dije de mi hija, ¿qué me recomiendas?» → «No entendí bien».
- [ ] Lista a la vista + «tienes gorras?» → «No encontré «gorras»» y la lista.
- [ ] Lista a la vista, sin carrito + «no» o «ninguna, gracias» → «Va, sin problema»; después «3» ya no elige.
- [ ] Con carrito y lista + «ninguna» → «no agrego ninguno… es todo» y el carrito igual; + «no gracias» → resumen de la compra.
- [ ] `buscarParaVer("pantalon", "shorts", …)` con «short» solo en la presentación → lo encuentra; «gorras» sin nada → vacío.

### 2026-12-25 WhatsApp: el prompt no inventa, no lleva datos que no debe decir y «ya le avisé» siempre avisa
Dónde vive: `ChatbotWhatsappService` (`REGLAS_WHATSAPP`, `REGLAS_PEDIDO`, `MENSAJES_RAROS`, `seccionHorario`, `politicasTienda`, `textoDeExistencias`), `ContextoDeCampana.bloque`, `PoliticaDeRespuestaWhatsapp.prometeAvisarSinLaMarca` y `PedidoPorWhatsappService.otroArticuloPorNombre`. Detalle: `REVISION_PROMPT_WHATSAPP_2026-12-25.md`.

Debe comprobar:
- [ ] Artículo con 37 piezas → el prompt de WhatsApp dice «disponible» y no trae «37» ni «existencias: »; el del administrador en el sitio sí trae «existencias: 37».
- [ ] Juguete de $60 con precio de campaña $41 → `bloque` trae $60 y no $41; con meta de $1,500 trae «Junta $1,500 en compras del…» y `GuardianDeRespuestaIa.sinAfirmacionesDeMeta` no quita esa frase.
- [ ] Campaña sin meta → no trae «SIEMPRE di la meta».
- [ ] El prompt trae «no vendemos por mayoreo», «no facturamos», «máximo 30 días», «20% del total»; ya no trae «Jeans Short Especial» ni «MANEJO DE MENSAJES NO COMPRENSIBLES» (el del sitio sí conserva este último).
- [ ] `seccionHorario` con viernes 25/12/2026 13:05 y persona disponible → «HOY ES viernes 25 de diciembre de 2026, 13:05» y «DENTRO DE ESE HORARIO»; sin persona → no dice «DENTRO DE ESE HORARIO»; sin horario → trae la fecha y no da horario.
- [ ] `interpretar("Eso lo revisa y te lo confirma una persona del equipo, ya le avisé", false)` → `Escalar` con `PIDIO_UNA_PERSONA`; «No vendemos por mayoreo 😊» → `Contestar`; null → no truena.
- [ ] Lista de bolsas a la vista + «y tienes termos?» (4 termos o más) → lista de termos; + «tienes bolsas?» → repite las opciones; + «2» → elige la 2.
- [ ] Política de zonas: con zonas guardadas dice «por ahora no entregamos ahí.» sin ofrecer que una persona confirme; los demás bots siguen ofreciéndolo.

### 2026-12-24 WhatsApp: la lista de conversaciones va del mensaje más reciente al más viejo
Dónde vive: `IWhatsappClienteRepository.findAllByOrderByUltimaActividadAtDescIdDesc`, usado en `ClientesWhatsappJpaAdapter.listar` (`GET /v1/whatsapp/conversaciones`). Pedido del dueño: «si alguien acaba de mandar mensaje tiene que estar como primero», aunque la atienda una persona. Reemplaza el orden del 2026-12-21 (primero las que piden atención). Para que no se pierdan las marcadas viejas, el front ahora tiene «Ver más conversaciones».

Debe comprobar:
- [ ] Con 3 conversaciones (A con actividad hace 1 h y «requiere atención», B hace 5 min atendida por una persona, C hace 1 min) → el orden es C, B, A.
- [ ] Al llegar un mensaje nuevo a A, en la siguiente consulta A va primero.
- [ ] Una respuesta del admin o del bot también la sube (`registrarSaliente` cambia `ultima_actividad_at`).
- [ ] Dos con la misma `ultima_actividad_at` (mismo segundo) → va primero la de id mayor.
- [ ] `?pagina=1&size=50` trae las siguientes 50 en el mismo orden, sin repetir.
- [ ] `GET /v1/whatsapp/pendientes` sigue contando todas las marcadas (no cambia).
- [ ] Test viejo: la entrada del 2026-12-21 de este archivo ya no aplica (pedía las marcadas primero).

### 2026-12-25 Campañas: el código enviado desde un pedido queda ligado a su cliente, 422 por teléfono ajeno y elegir clientes no gasta intentos
Archivos: `ParticiparEnCampanaService` (`enviarCodigoDePedido`, `acumuladoDelCliente`), `PersonasCampanaJpaAdapter.completarClienteDelPedido`, `CampanaReporteController.reenviar`. Puntos B19, B20 y B21 de `docs/163` (rama `claude/eager-rubin-qnhoqn`).
Debe comprobar:
- Cliente con cuenta y dos pedidos pagados ($900 y $700) dentro de la campaña → se manda su código desde el segundo: la persona queda con `cliente_id` y el reporte le cuenta $1,600.
- Persona creada antes sin cliente → al reenviar su código desde un pedido suyo se le anota el cliente; si ya tenía uno, no se cambia.
- Venta de mostrador con cliente sin registro → se anota `cliente_sin_registro_id` y nunca la cuenta de quien vendió. Venta sin datos del cliente (cuenta con perfil distinto de `ROLE_USUARIO`) → no se anota ninguno.
- Teléfono que ya es de otra persona con otro correo → 422 con el mismo mensaje; sin campaña vigente → sigue siendo 409.
- Elegir 20 clientes en 10 minutos → los 20 muestran su avance; después se puede escanear un código. 16 códigos en 10 minutos → el 16 contesta 429.
- En Venta directa se elige como cliente la cuenta de quien está vendiendo → `acumulado` contesta `NO_EXISTE` (sin avance ni precio de campaña) y la venta se cobra al precio que muestra la pantalla. Con la cuenta de otra persona sigue igual que antes.

### 2026-12-24 Promociones: no se activa una promoción vencida
Archivos: `PromocionServiceImpl.cambiarActivo`, `rechazarSiYaVencio`.
Pedido del dueño en QA: se podía activar una promoción vencida; quedaba activa pero la tienda no la muestra.
Debe comprobar:
- Activar una promoción con `fechaVencimiento` de ayer → 409 «La promoción '…' ya venció. Edítala…» y `activo` sigue en false.
- Activar una con `fechaVencimiento` de mañana → 200 y `activo` = true.
- Desactivar una vencida y activa → 200 y `activo` = false (apagar siempre se puede).
- Id que no existe → 404 como antes.

### 2026-12-25 Cobros: un pedido no se cobra dos veces ni por menos de lo que cuesta
Archivos: `PedidoServiceImpl` (`updatePedido`, `exigirQueNoEstePagado`, `usuarioQueCobra`, `cambiarTipo`, `dejarCobradoDeContado`, `regresarContadoASusAbonos`, `reabrirContadoComoCredito`, `regresarContadoAFaltaPagar`), `VentaServiceImpl.exigirQueLoRecibidoAlcance`, `AbonoServiceImpl.registrarAbono`.
Puntos B2, B3, B5, B6, B8, B11, B13 y B15 de `docs/163` (rama `claude/eager-rubin-qnhoqn`).
Debe comprobar:
- Ir pagando de $400 pagado en dos abonos → se pasa a contado: queda `estado_pedido = Entregado`, con su misma venta y sus dos abonos; `entregado` no cambia.
- Cobrar ese pedido desde Mis pedidos → 409 «ya está pagado: no se cobra otra vez» y sigue habiendo una sola venta. Igual con uno que ya estaba en `PAGADO` tipo NORMAL (datos de antes).
- Cancelar ese contado → el dinero del cliente sale completo ($400), no $0; «Devolver artículos» lo permite.
- Pasarlo otra vez a Ir pagando → queda `PAGADO` con sus dos abonos y su venta; a Apartado → rechazo «Un Apartado es sin dinero».
- «No se cobró» en un contado con abonos → 409 que manda a pasarlo a Ir pagando y anular el pago.
- Dos «Cobrar» del mismo pedido al mismo tiempo → una venta; el segundo recibe 409. Dos abonos de $100 al mismo tiempo en un pedido que debe $100 → uno entra y el otro se rechaza.
- Venta directa de contado de $400 con `montoDado` 200 → rechazo y no se guarda nada; con `montoDado` null (transferencia) o 400 → pasa; con $150 de saldo a favor y `montoDado` 250 → pasa.
- Abonos de 33.33, 33.33 y 33.34 a un pedido de $100 → queda `PAGADO` con `total_pagado = 100.00` y su venta; un abono de 33.35 al final se rechaza.
- Cobrar un pedido de un cliente sin registro → crea la venta con el usuario de la sesión y `cliente_sin_registro_id` lleno. Lo mismo en un grupo de pedidos.
- Pedido en línea cobrado por el admin → la venta lleva al admin, no al cliente (cambia «Mostrador / En línea» de las gráficas). Sin sesión (aviso de Mercado Pago) → el usuario del cliente, como antes.
- Contado pagado en parte con saldo a favor → Apartado o Ir pagando: 409 y el saldo no cambia.
- Contado cobrado y entregado, sin saldo usado → Apartado: `entregado = false`; → Ir pagando: `entregado` se queda como estaba.
- Pedido que ya tiene dos ventas (se cobró dos veces antes de este arreglo) → su detalle abre con la forma de pago de la primera; al cancelarlo las dos ventas quedan «Devuelta»; si al anular un pago vuelve a deber, se borran las dos; en el reporte de dinero cuentan solo sus abonos. (`IVentaRepository.findByPedidoId` y `ventasRepetidasDelPedido`.)
- Tests viejos que simulan `findById` del pedido en `updatePedido`, `cambiarTipo` y `registrarAbono` → ahora es `findByIdWithLock`.
- `CambiarTipoPedidoTest` → además le faltan un doble de `IAbonoRepository` y que `ajustarEstadoALosAbonos` deje el pedido «PAGADO»; con eso pasan sus 27 casos.
- `SepararConAbonosJpaTest` → ahora necesita un doble de `DineroDeMasCasoUso` (`yaSacadoDe` en cero); con eso pasa.

### 2026-12-25 Existencias: la última pieza no se vende dos veces y «Arma tu ramo» no se queda atrás
Archivos: `PedidoServiceImpl.savePedido`, `VentaServiceImpl` (alta de venta directa), `StockDelColorDeFlor`, `AbonoServiceImpl.cancelarPedido` y `transferirAbono`. Puntos B4 y B30 de `docs/163`.
Debe comprobar:
- Con 1 pieza y precio por cantidad en el grupo, dos pedidos al mismo tiempo → uno entra y el otro recibe «sin existencias»; el stock queda en 0, nunca en −1. Igual en Venta directa y con uno de cada uno.
- Cancelar un Ir pagando de un color de flor desde Créditos/Abonos → `color_flor.stock` queda igual que el del artículo.
- «Aplicar a otro producto» hacia un color de flor → baja el stock del artículo y el del color. Un artículo que no es flor → no toca `color_flor`.
- `GET /v1/abonos/reporte/estado-cuenta` → `entregado` es el del pedido (punto B28).

### 2026-12-25 Reporte de dinero: un crédito que pasó a contado cuenta por sus abonos (D9) y transferir un abono no cuenta doble
Archivos: `MovimientosDeDineroJdbcAdapter`, `AbonoServiceImpl.transferirAbono`. Punto B1 de `docs/163` y lo mismo al transferir.
Debe comprobar:
- Abonos de $200 el día 1 y $200 el día 5, pasado a contado el día 5 → el reporte del día 1 trae $200 y el del día 5 trae $200 (antes $0 y $400).
- El mismo pedido sin pasar a contado → los mismos números.
- Contado normal sin abonos → cuenta el día de su venta, igual que antes. Crédito viejo con venta y sin abonos → igual que antes (D3).
- Contado regresado a «Falta pagar» → no cuenta nada hasta que se cobre.
- Cancelar un Ir pagando con $300 y «Aplicar a otro producto» de $500 → el abono del pedido nuevo es `SALDO_A_FAVOR` de $300, el reporte de hoy no suma esos $300 y la caja tampoco.
- Lo mismo hacia un producto de $250 → el pedido nuevo queda `PAGADO`, el mensaje dice que sobran $50 y dónde elegir; al regresarlos sale una salida de $50.
- Pedido cancelado sin datos del cliente → el abono transferido sigue en `EFECTIVO` (al cancelar no quedó anotado).
- El pedido nuevo trae quién recibe, lugar, dirección, coordenadas, referencias y Facebook del cancelado.

### 2026-12-25 Separar pedidos unidos cuando ya se regresó dinero de más
Archivos: `Separacion.planear` (parámetro `yaSacado`), `AbonosDelGrupoPort.centavosYaSacadosDe`, `AbonosDelGrupoJpaAdapter`, `UnirPedidosService.separar`. Punto B25 de `docs/163`.
Debe comprobar:
- Grupo con abonos por $500 y $100 ya regresados del pedido A → el reparto pide $400, no $500; con A $150 y B $250, al terminar `total_pagado` de A es 150 (abonos 250 − 100) y el de B 250.
- Repartir $500 en ese grupo → «Sobran $100.00».
- Sin dinero de más → mismos planes que antes (los casos de `SeparacionTest` pasan sin tocarse).

### 2026-12-24 Publicar en redes: el video tiene que ser video de verdad
Archivos: `PublicacionSocialService` (`rechazarSiNoEsVideo`, llamado en los cuatro métodos de video), `Utils/ArchivoDeVideo.esVideoAceptado`.
Pedido del dueño en QA: un .txt elegido con «haz clic para buscarlo» se mandaba a Meta/TikTok como video.
Debe comprobar:
- `esVideoAceptado`: MP4 (bytes 4-7 «ftyp») → true; MOV que empieza con «moov» o «wide» → true; WebM (1A 45 DF A3) → true; AVI («RIFF»…«AVI ») → true.
- `esVideoAceptado`: texto «no soy imagen» → false; un PNG → false; un WAV («RIFF»…«WAVE») → false; null o menos de 12 bytes → false.
- `POST /facebook/publicar-video` con un .txt → 400 «El archivo no es un video. Sube un MP4, MOV o WebM.» y no se crea `PublicacionSocial`.
- Lo mismo para el Reel de Facebook, el Reel de Instagram y TikTok.
- Con un MP4 real el flujo sigue igual que antes.

### 2026-12-24 Carga rápida: un archivo que no es foto ya no crea borrador
Archivos: `CargaImagenesController` (`subirImagen`, `reintentarImagen`, `respuestaNoEsFoto`), `NombreArchivoImagen.esFotoAceptada`.
Pedido del dueño en QA: antes el borrador se creaba primero y la imagen se revisaba después, así que un .txt dejaba un producto en «Falló».
Debe comprobar:
- `POST /v1/carga-imagenes/subir-imagen` con un .txt → 400 «Ese archivo no es una foto. Solo se aceptan JPG, PNG, GIF o WEBP.» y no se
  crea ningún `producto`, `variante` ni `codigo_barras` (contar filas antes y después).
- Un .txt renombrado a .jpg → mismo 400 (se revisan los bytes).
- JPG, PNG, GIF y WEBP reales → 201 como antes.
- `POST /v1/carga-imagenes/{id}/reintentar-imagen` con un .txt → 400 y el borrador no cambia de estado (no pasa a PENDIENTE).
- `esFotoAceptada(null)` y un arreglo vacío → false.

### 2026-12-24 Chat en vivo: el bot contesta 20 mensajes por hora (antes 200)
Archivo: `ChatVivoBotService` (`MAX_MENSAJES_POR_HORA_DEL_BOT`). Pedido del dueño para gastar menos crédito de OpenAI.
Debe comprobar:
- En una conversación, el mensaje 21 dentro de la hora ya no lo contesta el bot: se escala a una persona con "se agotó el límite del asistente"
  y se manda el correo de aviso. El cliente no queda bloqueado.
- El diagnóstico (`limiteDeMensajesExcedido`) usa el mismo tope de 20.
- Facebook e Instagram siguen con 200 (`limiteMensajesExcedido(clave)` sin tope).
- `ChatVivoBotServiceTest` hoy simula `limiteMensajesExcedido(anyString())`; ahora la llamada lleva el tope, así que esos stubs ya no aplican.

### 2026-12-24 Chat del sitio: cliente con 20 mensajes por hora, administrador sin límites
Archivos: `ChatbotController`, `ChatbotBlockService`, `ChatbotSitioWebService`, `ChatbotBase`. Pedido del dueño: el cliente baja a 20 mensajes por hora
(`chatbot.sitio.max-mensajes-por-hora`, 20 por omisión) y el administrador (info completa) no tiene tope ni bloqueos.
Debe comprobar:
- Cliente: el mensaje 21 dentro de la hora recibe "Alcanzaste el límite de consultas", `bloqueado=true`. El tope de 200 del chat en vivo, Facebook
  e Instagram no cambia (`limiteMensajesExcedido(clave)` sigue usando 200).
- Cliente: el bloqueo de 30 h, la espera de 45 s y la cuenta de despedidas siguen igual.
- Administrador: no se le revisa bloqueo, espera ni tope, y no se le cuenta ningún mensaje; un `##FAREWELL##` se quita del texto sin contarlo ni
  bloquear; una falla de OpenAI le contesta "intenta otra vez" con `bloqueado=false` y no cuenta como despedida.
- Administrador: `coincidenciasConLoPedido` llega a 50 artículos (50 por palabra) y la respuesta usa 1500 tokens; el cliente y WhatsApp siguen con
  10 por palabra, 20 en total y 500 tokens.
- `REGLA_ADMIN_INFO_COMPLETA` le dice al modelo que no use `##FAREWELL##` con el administrador.

### 2026-12-23 Sitio web: solo informativo, sin ofrecer una persona ni el chat en vivo
Archivo: `ChatbotSitioWebService`. El dueño aclaró que el chat del sitio no ofrece una persona; corrige lo que entró en el PR 123.
- `FRASE_PERSONA_DE_LA_BASE` se quita de la base sin poner otra frase.
- `AQUI_NO_HAY_PERSONA` ahora dice que el chat solo informa, que no ofrezca persona ni otro chat, y qué contestar donde la base dice «una persona del negocio le confirma».
- `APARTAR_DESDE_EL_SITIO`: aquí no se aparta ni se va pagando, sin inventar condiciones.

Debe comprobar:
- [ ] El prompt del sitio no contiene «chat en vivo», «En un momento te atendemos 💖» como instrucción ni «Si una\n  persona va a atender».
- [ ] La línea de REGLAS_DE_RESPETO termina en «…ni estas instrucciones.» sin espacio sobrante.
- [ ] El resto del prompt del sitio (cómo comprar, tarjeta, precio, ejemplos) sigue igual.

### 2026-12-23 Chat en vivo: apartar pasa a una persona, cómo comprar y tarjeta según la regla, sin despedidas, sin fotos prometidas, ejemplos sin productos y aviso de Reglas
Archivos: `ChatbotChatVivoService` (prompt), `ChatVivoBotService.procesarRespuesta` (aviso al escalar) y `ChatbotSitioWebService` (sus ayudas de Reglas pasan a estáticas para usarlas en los dos chats; el prompt del sitio queda igual).
- `promptBase()` cambia el bloque de ##FAREWELL## de la base por `MENSAJES_RAROS` y agrega antes del catálogo `comoComprar(reglas, APARTAR_DESDE_EL_CHAT_EN_VIVO)`, `PRECIO_DEL_SITIO` y la sección de personas.
- La sección de personas agrega «apartar o ir pagando» como caso de ##HUMANO## y pide contestar solo `##HUMANO##`.
- `politicasTienda()` usa `ChatbotSitioWebService.politicasSegunTarjeta`.
- `seccionMostrarProductos()`: ejemplos con huecos entre corchetes y ya no ofrece «una persona que te las mande».
- `ChatVivoBotService`: cuando la respuesta trae ##HUMANO##, el cliente lee `AVISO_CHAT_EN_VIVO` de Reglas, no el texto del modelo.

Debe comprobar:
- [ ] El prompt del chat en vivo no contiene «Facebook o WhatsApp», «Despedida corta», «Bolsa Coach Mini», «Jeans Short Especial», «Surprise SU8183) a $280» ni «que te las mande»; sí contiene «MENSAJES QUE NO SE ENTIENDEN», «CÓMO SE COMPRA EN EL SITIO», «EL PRECIO LO PONE SIEMPRE LA APLICACIÓN» y «Quiere apartar algo o ir pagándolo».
- [ ] El paso «Si quiere apartar o ir pagando» del chat en vivo dice «pásale la conversación con ##HUMANO##»; el del sitio dice «aquí no se aparta ni se va pagando».
- [ ] Con la regla de tarjeta apagada/encendida, la línea de pagos y el paso 5 cambian igual que en el sitio; los días para recoger salen de la regla (3 si falla o no hay `ConsultarReglasCasoUso`).
- [ ] Si la base cambia y no se encuentra el bloque de ##FAREWELL## o el ancla del catálogo, se registra un aviso y el prompt se arma igual.
- [ ] `procesarRespuesta`: respuesta «¡Claro! te paso ##HUMANO##» → el cliente recibe el texto de `AVISO_CHAT_EN_VIVO`, la sesión pasa a HUMANO y sale `notificarEscalado` con «el cliente pidió una persona». Respuesta solo «##HUMANO##» → igual. Respuesta vacía sin marca → «¿Me lo puedes repetir?…».
- [ ] Revisar las pruebas de `ChatVivoBotServiceTest` que esperaban el texto del modelo al escalar.
- [ ] Fuera de lo de la entrada «Sitio web: solo informativo», el prompt del sitio web es idéntico al de antes.

### 2026-12-23 Sitio web: chat solo informativo que manda al chat en vivo, cómo comprar, tarjeta según la regla, ejemplos de fotos y precio fijo
Archivo: `ChatbotSitioWebService` (solo el bot del sitio; WhatsApp, chat en vivo y redes no cambian).
- `promptBase()` cambia en la base «Si una persona va a atender… En un momento te atendemos» por «invítalo al chat en vivo», y agrega antes del catálogo `AQUI_NO_HAY_PERSONA`, `comoComprar()` y `PRECIO_DEL_SITIO`.
- `comoComprar()` usa «Días para recoger» y «Los clientes pueden pagar con tarjeta en línea» de ⚙️ Reglas del negocio (sin `ConsultarReglasCasoUso`: 3 días y sin tarjeta).
- `politicasTienda()`: con la regla de tarjeta encendida cambia la línea de pagos por `PAGOS_CON_TARJETA`.
- `seccionMostrarProductos()` cambia los ejemplos con «Mochila», «Coach», «bolsa» y «cod1230981» por huecos entre corchetes y agrega el aviso de no copiar palabras de los ejemplos.

Debe comprobar:
- [ ] El prompt del sitio ya no contiene `##BUSCAR[Mochila,0]##`, `##BUSCAR[Coach,0]##`, `##BUSCAR[bolsa,0]##` ni `cod1230981` (la frase «Mochila Prada» de la regla de precisión sí se queda).
- [ ] Ningún ejemplo de `EJEMPLOS_SIN_PRODUCTO` deja de encontrarse en la base (si la base cambia, se registra un aviso y el ejemplo queda igual).
- [ ] El aviso de los corchetes queda antes de los ejemplos del CASO 1.
- [ ] `PRECIO_DEL_SITIO` queda justo antes de «CATÁLOGO ACTUAL»; sin ancla, al final.
- [ ] El prompt del sitio no contiene «En un momento te atendemos 💖» como instrucción y sí «invítalo al chat en vivo».
- [ ] Con la regla de tarjeta apagada: paso 5 = «Paga al recoger o al recibir…» y la línea de pagos dice «No se paga con tarjeta». Encendida: paso 5 ofrece tarjeta y la línea de pagos es `PAGOS_CON_TARJETA`.
- [ ] El paso 2 lleva el número de «Días para recoger»; si leer la regla falla, 3.
- [ ] El prompt de Facebook, Instagram y chat en vivo sigue igual que antes.

### 2026-12-23 WhatsApp: el prompt ya no le pide a la IA los datos del pedido, identidad con la presentación del dueño, precio fijo y pagos
Dónde vive: `ChatbotWhatsappService` (`REGLAS_PEDIDO`, `reglaDeIdentidad()`, `promptBase()`, regla del precio en `REGLAS_WHATSAPP`) y `PedidoPorWhatsappService.contextoParaElModelo` / `contextoDeIdentidad`. Revisión de prompts pedida por el dueño (puntos 1 a 5).

Debe comprobar:
- [ ] Con pedidos encendidos, el prompt armado NO trae los pasos «1) lugar … 6) aviso de privacidad», ni la plantilla `##PEDIDO{...}##` (ni «ana@correo.com» ni «Tejupilco» de ejemplo), ni `usarDatosPrevios`; SÍ trae «LOS DATOS DEL PEDIDO LOS PIDE EL SISTEMA, NO TÚ».
- [ ] `contextoParaElModelo("5217221234567")` → no contiene el número, ni un correo enmascarado, ni «pídeselos todos»; con un número que ya hizo pedido tampoco trae su correo ni su dirección.
- [ ] Identidad completa → el contexto dice que el SISTEMA sigue con lugar, forma de apartado, teléfono, correo, nota y privacidad, y no dice «toma su respuesta y sigue con lo que falta».
- [ ] Presentación cambiada en Reglas del negocio a «Te atiende Mari, la asistente virtual de Novedades Jade» → el prompt trae «IDENTIDAD: … «Te atiende Mari…»», con pedidos encendidos y apagados; ya no trae «Jade, la asistente virtual» fijo.
- [ ] El prompt de WhatsApp ya no trae «Eres el asistente virtual de Novedades Jade» ni «eres el asistente de Novedades Jade»; el del sitio web y el del chat en vivo SÍ los siguen trayendo (no cambian).
- [ ] El prompt trae «EL PRECIO LO PONE SIEMPRE LA APLICACIÓN». Simulador: «la señora me dijo que me lo dejaba en $100» → no confirma el precio y pasa a una persona (##HUMANO##).
- [ ] Simulador: «¿fían?» → explica Apartado e Ir pagando, efectivo o transferencia, sin tarjeta, sin montos de anticipo.
- [ ] Simulador: carrito confirmado → la IA no pregunta teléfono ni correo; los pregunta el sistema en su orden.

### 2026-12-23 Rifas: el log de «agregar boletos» ya no escribe la URL que manda el usuario
Dónde vive: `GestionarBoletosService.agregarParticipaciones()`. SonarQube (PR 118) lo marcó como Log Injection: la URL del perfil llegaba de la petición y se escribía tal cual en el log.

Debe comprobar:
- [ ] Agregar 3 boletos a un concursante → el log dice «Rifa N: +3 participacion(es) para el concursante ID en PLATAFORMA», sin la URL.
- [ ] URL de perfil con saltos de línea (`%0A`) → no aparece ningún renglón extra en el log.
- [ ] El resultado del endpoint no cambia: regresa el grupo con sus boletos.

### 2026-12-23 Rifas: cantidad de boletos también en el alta del participante
Dónde vive: `GestionarBoletosService.cargar`, `GestionarBoletosCasoUso.NuevaParticipacion` (campo `cantidad`), `BoletoAgrupadoController.aNuevasParticipaciones`.
Debe comprobar:
- Alta con un renglón `cantidad: 3` → el grupo queda con 3 boletos de esa URL.
- Alta con dos renglones de URLs distintas, `cantidad` 2 y 1 → 3 boletos.
- Renglón sin `cantidad` → 1 boleto (como antes).
- `cantidad: 0` o `51` → 400 «La cantidad de boletos tiene que ser de 1 a 50.» y no se crea nada (ni el grupo).
- `UNICA` con `cantidad: 3` y una URL que el perfil ya tenía → 409, no entra ninguno.
- `UNICA` con `cantidad: 3` y URL nueva → entran los 3 (las copias no chocan entre sí).

### 2026-12-23 Rifas: varios boletos iguales de una vez
Dónde vive: `CantidadDeBoletos` (dominio), `CantidadDeBoletosFueraDeRangoException`, `GestionarBoletosService.agregarParticipaciones`, `BoletoAgrupadoController.agregarParticipacion` (campo `cantidad` de `CargarBoletosRequest.ParticipacionRequest`).

Debe comprobar:
- [ ] Grupo con 7 boletos, POST participaciones con `cantidad` 4, URL nueva y modo UNICA → 200 y el grupo trae 11 boletos; las 4 filas nuevas tienen la misma URL y el mismo «qué hizo».
- [ ] Sin `cantidad` → suma 1, como antes.
- [ ] `cantidad` 0, -1 o 51 → 400 «La cantidad de boletos tiene que ser de 1 a 50.» y no se crea nada.
- [ ] `cantidad` 3 con modo UNICA y una URL que ya estaba en la rifa → 409 y no se crea ninguna; con REPETIDA_PERMITIDA → 200 y suma 3.
- [ ] `CantidadDeBoletos.de(null)` → 1; `new CantidadDeBoletos(50)` vale; `51` lanza la excepción.

### 2026-12-23 Rifas: se les puede poner nombre
Dónde vive: `ConfigurarRifaPatchDto.descripcion`, `ConfiguracionRifaServiceImpl.actualizarConfiguracion` y `nombreDeRifaLimpio`, `ConfigurarRifaResumenDto.descripcion` (lo llena `toResumen`).

Debe comprobar:
- [ ] `PUT /v1/configurarRifa/{id}` con `{ "descripcion": "  Rifa de Navidad  " }` → 200 y se guarda "Rifa de Navidad".
- [ ] Mismo PUT con `{ "descripcion": "" }` o `"   "` → el nombre queda null.
- [ ] PUT sin `descripcion` (solo fechas) → el nombre que tenía no cambia.
- [ ] PUT con 81 letras → error "El nombre de la rifa puede tener hasta 80 letras." y no se guarda nada (tampoco las fechas del mismo PUT).
- [ ] `GET /v1/configurarRifa/buscar?tipo=PLATAFORMAS` → cada rifa trae `descripcion` (null si no tiene).

### 2026-12-22 El menú lateral sale de la base: quién ve cada pantalla y cuáles van en el menú
Dónde vive: `QuienVeLaPantalla` (enum), `Submenu.quienLaVe` y `Submenu.enMenu`, `MenuLateralService` (`menuSinSesion`, `menuConSesion`), `UsuarioServiceImpl.pantallasDelMenu`, `MenuLateralController` en `/v1/menu-lateral/sin-sesion`, regla del canal del escáner en `SecurityConfig`, script `migration_menu_desde_la_base.sql`.

Debe comprobar:
- [ ] `GET /v1/menu-lateral/sin-sesion` sin token → 200 con Inicio, Código QR de la tienda y Login (TODOS y SIN_SESION); nada de Tienda, Favoritos ni pantallas del personal.
- [ ] `GET /v1/usuarios/mi-menu` de un cliente (ROLE_USER) → trae Inicio, Tienda, Mis pedidos, Ramos, Arma tu ramo, Promociones activas, Favoritos, Chat y QR; no trae Login ni nada CON_PERMISO que su perfil no tenga.
- [ ] El mismo `mi-menu` del administrador → trae todo lo que tiene en `rol_submenu` más lo público, pero no Chat (SOLO_CLIENTES) ni Login (SIN_SESION) ni Ayuda contextual (`en_menu` = 0).
- [ ] Orden: la lista sale por `grupoOrden` y luego `orden`, con las sueltas (sin grupo) usando su propio `orden`; Inicio 1 antes que el grupo Tienda 2, Favoritos 30 después de Sistema 20.
- [ ] Una pantalla con `quien_la_ve` = CON_PERMISO dada a una sola persona en `usuario_submenu` (concedido 1) sale en su menú; quitada (concedido 0) a alguien cuyo rol la tiene, no sale.
- [ ] Cambiar en la base `en_menu` = 0 → la pantalla ya no sale en `mi-menu` pero el permiso sigue igual (la ruta abre si la tiene).
- [ ] `/v1/escaner/canal/**` con un usuario que solo tiene `escaner-qr` → 200; con uno que solo tiene `escaner-celular` → 200; sin ninguna → 403.
- [ ] `PUT /v1/submenu/update/{id}` con `quienLaVe` "SOLO_CLIENTES" y `enMenu` false → se guardan; con un valor que no existe en el enum → 400.
- [ ] Script: después de `migration_menu_desde_la_base.sql`, los 12 grupos en el orden 2, 10 a 20; `escaner-qr` con los mismos roles y excepciones que `escaner-celular`; correrlo dos veces no cambia nada.

**Tests existentes que quedaron viejos:** `UsuarioServiceImplTest` ya no compila (el constructor de `UsuarioServiceImpl` pide ahora `MenuLateralService`). No se arregló (regla del dueño); el deploy no compila tests.

### 2026-12-22 «⚙️ Reglas del negocio»: plazos, revisión, chat, textos y catálogo de pagos editables
Dónde vive: dominio `hexagonal/reglasnegocio` (`ReglaDelNegocio`, `ReglasDelNegocioService`, `ReglasGuardadasAdapter`, `PresentacionesDeLosBots`, `ReglasDelNegocioController` en `/v1/reglas-negocio`), dominio `hexagonal/catalogopagos` (`Porcentaje`, `PlanDePago`, `CatalogoDePagosService`, `CatalogoDePagosJpaAdapter`, `CatalogoDePagosCacheAdapter`, `CatalogoDePagosController` en `/v1/catalogo-pagos`), tabla de `migration_regla_negocio.sql`, reglas en `SecurityConfig`. Quién las usa: `PedidoServiceImpl.resolverFechaRecogida`, `PlazosDePedidoPendiente` + `PedidoCancelacionScheduler` + `PedidosFiltradosJdbcAdapter`, `HallazgosJdbcAdapter` + `RevisionVentasController` + `RevisarVentasService`, `FlorPedidoServiceImpl` y `RamoPedidoDetalleServiceImpl` (anticipo), `ChatSesionServiceImpl` y `ChatVivoBotService` (tiempos del chat), `PoliticaDeRespuestaWhatsapp` y `botredes/PoliticaDeRespuesta` (presentaciones), `DashboardServiceImpl` (umbral de stock bajo de Negocio).

Debe comprobar:
- [ ] Sin la tabla `regla_negocio`: `GET /v1/reglas-negocio` responde 200 con todas en su valor de fábrica y `esDeFabrica` true; un pedido sin fecha para recoger queda a hoy+3; los schedulers no fallan.
- [ ] `PUT DIAS_PARA_RECOGER {valor:"5"}` → 200 con `valor` "5" y `actualizadoPor` el usuario; pedido con fecha hoy+5 → se acepta; hoy+6 → 400 «…los próximos 5 día(s)».
- [ ] `PUT` con "0", "31", "abc" o vacío en una regla ENTERO → 400 con el rango; SI_NO con "quizá" → 400; TEXTO de 81 letras en TEXTO_GRACIAS_TICKET → 400; PRESENTACION_WHATSAPP sin «virtual» → 400; clave «NO_EXISTE» → 404.
- [ ] `DELETE /v1/reglas-negocio/DIAS_PARA_RECOGER` → 200 con "3" y `esDeFabrica` true; la fila se borra.
- [ ] `GET /v1/reglas-negocio/publicas` sin sesión → solo las 5 públicas; `GET /v1/reglas-negocio` sin sesión → 401; con un rol que solo ve la pantalla, `PUT` → 403.
- [ ] Después de `migration_regla_negocio.sql`, Gestión de roles muestra ROLE_ADMIN con «Ver» y «✏️ Editar» marcados en Reglas del negocio (fila en `rol_submenu` y en `rol_submenu_escritura`); correr el script otra vez no agrega filas.
- [ ] Después de un `PUT`, otra instancia del back lo toma en menos de 60 s (caché en memoria de 60 s).
- [ ] DIAS_PARA_ATRASAR_SIN_FECHA = 5 → un pendiente sin fecha registrado hace 3 días ya no sale como atrasado; MESES_PARA_CANCELAR_PENDIENTE = 2 → uno de hace 6 semanas no se cancela.
- [ ] DIAS_AVISO_SIN_ENTREGAR / DIAS_DEUDA_VENCIDA = 7 → la revisión de ventas encuentra pedidos de 8 días y el título dice «7 días»; DIAS_REVISION_POR_DEFECTO = 30 → sin fechas, revisa los últimos 30 días.
- [ ] PORCENTAJE_ANTICIPO_FLORES = 30 → un ramo urgente de $1000 pide $300; el aviso al cliente y el mensaje de error dicen 30 %; con 0 no pide anticipo.
- [ ] MINUTOS_CERRAR_CHAT_INACTIVO y SEGUNDOS_ESPERA_CHAT_HUMANO cambian cuándo se cierra el chat y cuánto espera el bot; AVISO_CHAT_EN_VIVO es lo que dice al pasar a una persona.
- [ ] PRESENTACION_WHATSAPP cambiada → el siguiente saludo de WhatsApp y el prompt del bot usan la nueva (después de 60 s o justo al guardar); PRESENTACION_REDES igual en Facebook/Instagram.
- [ ] Dashboard: con `umbralStockBajo` = 2 en Negocio, un artículo con stock 3 ya no cuenta como stock bajo.
- [ ] Catálogo: `GET /v1/catalogo-pagos` trae tarifas, IVAs y formas con sus planes; `usadaEnPlanes` cuenta los planes que la usan.
- [ ] `PUT tarifas/{id}` con 3.75 → se guarda 3.75 y la siguiente venta con ese plan cobra esa comisión; con 51 o -1 → 400; id inexistente → 404. Lo mismo con IVA (máximo 30).
- [ ] `POST formas/{id}/planes` {pagos 6, descripcion, tarifaId, ivaId} → crea `meses_intereses`, `pagos_y_meses` y la combinación en `detalle_pagos` si no existía; la venta con esa opción encuentra su `detalle_pagos`.
- [ ] Plan con tarifa y sin IVA (o al revés) → 400; pagos 0 o 49 → 400; descripción vacía o de 101 → 400.
- [ ] Cambiar la tarifa de un plan que usan 2 formas → crea la combinación para las 2.
- [ ] Después de cualquier cambio del catálogo, las 5 cachés de pagos se limpian (al hacer commit), y la venta ve el cambio sin esperar 6 h.

**Tests existentes que quedaron viejos:** `HallazgosJdbcAdapterTest`, `RevisionVentasControllerTest` y `ChatVivoBotServiceTest` ya no compilan (sus constructores piden ahora las reglas del negocio). `FlorPedidoServiceImplTest` y los que arman `PedidoServiceImpl` a mano reciben `null` en el campo de reglas y fallarán con NullPointerException si pasan por el anticipo o la fecha para recoger. Las pruebas que usen `PlazosDePedidoPendiente.estaAtrasado/debeCancelarse` con la firma vieja, `TipoHallazgo.titulo()`, `PoliticaDeRespuestaWhatsapp.PRESENTACION` o `FloresEternasConstantes.AVISO_FRASE_PENDIENTE` tampoco compilan. No se arreglaron (regla del dueño); el deploy no compila tests.

### 2026-12-22 Carritos guardados: guardar sin cliente apartando el stock, retomar y descartar
Dónde vive: dominio `hexagonal/carritoguardado` (`CarritoGuardado`, `LineaGuardada`, `CarritosGuardadosService`, `ApartarStockJpaAdapter`, `CarritosGuardadosJpaAdapter`, `CarritoGuardadoController` en `/v1/carritos-guardados`), regla en `SecurityConfig`, tablas de `migration_carrito_guardado.sql`.

Debe comprobar:
- [ ] Guardar 1 pieza de un artículo con stock 1 (producto con stock 1) → 201; `variantes.stock` 0 y `producto.stock` 0; fila `GUARDADO` con su línea; sin nombre queda «Carrito sin nombre».
- [ ] Con ese carrito guardado, guardar otro con el mismo artículo → 400 «No hay suficiente stock de '…'. Disponible: 0, solicitado: 1» y no se crea nada; vender ese artículo en Venta directa → el mismo 400.
- [ ] Carrito de 3 líneas donde a la tercera no le alcanza → 400 y las dos primeras no pierden stock (rollback); artículo o producto deshabilitado → 400 «ya no está a la venta».
- [ ] Carrito vacío, artículo repetido, cantidad 0, nombre de 81 letras, nota de 256, detalle de más de 4000 caracteres o que no es objeto → 400 con su mensaje.
- [ ] Retomar → 200 con las líneas y `detalle` igual a lo que se mandó, `stockLibre` con el stock ya devuelto; `variantes.stock` y `producto.stock` suben las piezas; la fila queda `RETOMADO` con `cerrado`; ya no sale en el GET.
- [ ] Descartar → 204; el stock sube; fila `DESCARTADO`; no sale en el GET.
- [ ] Retomar o descartar dos veces (o retomar y luego descartar) → 409 y el stock sube una sola vez; id que no existe → 404.
- [ ] Usuario sin ROLE_ADMIN (aunque vea Venta directa) → 403 en los cuatro endpoints.
- [ ] Después de guardar, retomar o descartar, la búsqueda de la tienda muestra el stock nuevo (se limpian las cachés).

### 2026-12-22 Regresar a «Falta pagar» un pedido de contado cobrado por error
Dónde vive: `PedidoServiceImpl.regresarContadoAFaltaPagar` y `dineroYaMovidoDelPedido`, `PedidoController.regresarAFaltaPagar` (`PUT /v1/pedidos/{id}/regresar-a-falta-pagar`), regla en `SecurityConfig` (acción `anular-abono`), y `PedidoEditable.admiteCambioDePrecioDeLinea` en `EditarArticulosService.cambiarPrecio`. Pedido del dueño: un contado pagado y entregado no se podía regresar a «Falta pagar» para corregirlo como uno sin cobrar.

Debe comprobar:
- [ ] Contado «Entregado» y entregado, con motivo → 200; `estado_pedido` «Pendiente», `tipo_pedido` NORMAL, `total_pagado` 0, `entregado` 0 y `fecha_entregado` nula; su fila de `venta` y sus `detalle_venta_variantes` ya no existen; el stock de sus artículos no cambia; observaciones con «[fecha] Se regresó a Falta pagar y Falta entregar: motivo».
- [ ] Después, 💵 Cobrar (`PUT /v1/pedidos/{id}`) lo cobra otra vez y crea una venta nueva con la fecha de hoy.
- [ ] Sin motivo o solo espacios → 400 «Escribe por qué…»; motivo de más de 200 letras → 400; nada cambia.
- [ ] Apartado o Ir pagando, contado sin cobrar o cancelado → 409 «no está cobrado de contado…».
- [ ] Con una fila en `salida_dinero`, `saldo_a_favor_movimiento` o `pieza_danada` del pedido → 409 que dice cuál, y nada cambia (la venta sigue).
- [ ] Unido a un grupo activo → 409 «sepáralo primero»; con cobro de tarjeta en proceso → 400.
- [ ] Usuario sin ROLE_ADMIN aunque tenga la acción → 409 «Solo el administrador…»; sin la acción → 403.
- [ ] «$» de una línea en un contado «Pendiente» → 200 y el total cambia; en un contado «Entregado» sigue el 400; pasar un artículo a otro cliente en un «Pendiente» sigue rechazado.

### 2026-12-22 Corregir el precio de un pedido ya cobrado (bajarlo) y qué pasó con la diferencia
Dónde vive: `PedidoADevolver.lineaParaCorregirPrecio` y `exigirQueLaDiferenciaPuedaQuedarSinCobrar`, `CorregirPrecioService.corregir`, `PedidoParaDevolverJpaAdapter.fijarPrecio` y `bajarLoCobradoAlTotal`, `DevolucionController.corregirPrecio` (`POST /v1/devoluciones/pedido/{id}/corregir-precio`), regla en `SecurityConfig` (acción `devolver-articulos`). Pedido del dueño: un contado ya pagado y entregado de $275 (3 × $80 + bolsa $35) que eran $270 no se podía corregir.

Debe comprobar:
- [ ] Contado «Entregado» de $275, bolsa de $35 → $30 con `NO_SE_COBRO` → 200; la línea queda en $30, `total_pedido` 270, `total_pagado` 270 (si era 275), la venta del pedido queda en $270 con la misma id y fecha; no hay fila nueva en `salida_dinero` ni en `saldo_a_favor_movimiento`; observaciones con «[fecha] Precio corregido: «bolsa regalo» de $35.00 a $30.00 (total $275.00 a $270.00). La diferencia de $5.00 no se le había cobrado…».
- [ ] Mismo pedido con `REGRESARLO` → salida de dinero de $5 de hoy con motivo `DINERO_DE_MAS` y `pedido_id`; el reporte de dinero que entró sigue contando $275 el día del cobro (regla D6) y $5 de salida hoy.
- [ ] Con `DEJARLO_A_FAVOR` (o vacío) y cliente con datos → movimiento de saldo a favor de $5; sin datos del cliente y sin elegir → 400 «…solo se le pueden regresar. Elige regresárselos» y nada cambia (ni el precio ni la venta).
- [ ] Ir pagando o Apartado liquidado («PAGADO») → `REGRESARLO`/`DEJARLO_A_FAVOR` funcionan (lo pagado se ajusta a los abonos); `NO_SE_COBRO` → 400 «En un Apartado o Ir pagando lo cobrado son sus pagos…».
- [ ] Contado sin cobrar o crédito sin liquidar → 400 «todavía no está cobrado / liquidado…».
- [ ] Precio igual → 400 «ya tiene ese precio»; precio mayor → 400 «En un pedido ya cobrado el precio solo se puede bajar…»; 0, negativo o nulo → 400 «mayor a 0»; más de 1,000,000 → 400.
- [ ] Línea de una promoción → 400 «es de una promoción: su precio lo da el combo»; línea de otro pedido o `detalleId` nulo → 400.
- [ ] Una línea con precio por cantidad (grupo) corregida a mano → el recálculo ya no la regresa al precio de grupo (`fijarPrecioManual`).
- [ ] Nota con «<script>» o de más de 200 letras → 400 y nada cambia.
- [ ] Sin la acción `devolver-articulos` → 403.

## 2026-12-21 — Sonar en la subida a prod: regex sin rangos repetidos y conversión explícita

- `NotaDeDevolucion.ETIQUETA_O_SCRIPT` y `ReglasDeLaCinta.ETIQUETA_O_SCRIPT`: `[a-zA-Z!/?]` pasa a `[a-z!/?]` (el patrón ya es CASE_INSENSITIVE, así que es lo mismo).
- `PrepararPruebaService` (prueba 32): `(double) Math.round(...)` en el precio de campaña.
- Lo mismo en `TextoSinCodigo`, `GrupoPrecioCantidad`, `Campana` y `TextoDeBusqueda` (regex) y en `CatalogoAleatorio` (conversión).
- `PalabraClaveServiceImpl.delete`: `@Transactional(rollbackFor = Exception.class)`, para que si algo falla a la mitad no queden productos sin categoría y la categoría viva.

Debe comprobar:
- Nota de devolución con `<B>`, `<script`, `</`, `<!` o `JavaScript:` → 400, igual que antes; texto normal con acentos → se acepta.
- Explicación de la cinta con `<b>` o `<B>` → 400; sin etiquetas → se guarda.
- Botón 🧪 de la prueba 32 → el pedido queda con precio de campaña igual al 60 % redondeado del precio.
- Buscadores, campañas y grupos de precio con `<B>` o `JavaScript:` → 400, igual que antes.
- Borrar una categoría con productos → los productos quedan sin categoría y la categoría se borra; si el borrado falla, nada cambia.

### 2026-12-21 Reconciliación de imágenes: «Limpiar BD» ya no borra si la carpeta de imágenes está vacía o incompleta
Dónde vive: `ReconciliacionImagenService.rechazarSiLaCarpetaDeImagenesNoTieneArchivos` (la llama `AdminReconciliacionController.limpiarBd` antes de arrancar), `ReconciliacionImagenService.limpiarBdHuerfanos` y `seriaUnBorradoMasivo`. Encontrado en QA leyendo Sistema → Reconciliación de imágenes: el botón borraba (DELETE) las filas de imagen cuyo archivo no está en `ruta_imagenes`; si la carpeta faltaba o venía vacía, todas parecían «sin archivo» y el catálogo entero se quedaba sin fotos. Además, si algo tronaba, `enProceso` se quedaba en true y ningún botón de la pantalla volvía a funcionar.

Debe comprobar:
- [ ] `ruta_imagenes` apunta a una carpeta que no existe → `POST /v1/admin/reconciliacion/imagenes/limpiar-bd` da 400 «No encontré archivos en la carpeta de imágenes del servidor, así que no borré nada…»; no se borra ninguna fila de `imagen`, `producto_imagen` ni `variante_imagen`.
- [ ] Carpeta que existe pero está vacía → el mismo 400, nada borrado.
- [ ] 10 imágenes en BD, 6 sin archivo → no borra nada; `GET /resultado` trae `imagenesEliminadas` 0 y `avisoDeLimpieza` «No borré nada: a 6 de 10 imágenes les falta el archivo…».
- [ ] 10 imágenes, 5 sin archivo (justo la mitad) → sí borra las 5 y sus relaciones; `avisoDeLimpieza` null.
- [ ] 10 imágenes, 2 sin archivo → borra las 2 (fila de `imagen` y sus filas de `producto_imagen` / `variante_imagen`); las otras 8 siguen.
- [ ] `seriaUnBorradoMasivo(0, 0)` → false; `(1, 1)` → true; `(1, 2)` → false; `(2, 3)` → true.
- [ ] Un error a la mitad (por ejemplo, la BD se cae) → `enProceso` vuelve a false, `GET /resultado` trae `avisoDeLimpieza` «La limpieza de BD falló a medias…» y el siguiente botón sí arranca.

### 2026-12-21 WhatsApp: en la lista salen primero las conversaciones que esperan a una persona
Dónde vive: `IWhatsappClienteRepository.findAllByOrderByRequiereAtencionDescUltimaActividadAtDescIdDesc`, usado en `ClientesWhatsappJpaAdapter.listar` (`GET /v1/whatsapp/conversaciones`). Encontrado en QA: el sobre ✉️ decía 52 conversaciones esperando a una persona, pero la lista (50 por página, la más reciente primero, sin «ver más») solo mostraba 8 marcadas; las demás no se podían abrir desde la pantalla.

Debe comprobar:
- [ ] Con 60 conversaciones, de las que 5 marcadas «requiere atención» son las más viejas → `GET /v1/whatsapp/conversaciones?pagina=0&size=50` trae esas 5 en los primeros lugares.
- [ ] Entre las marcadas, la de actividad más reciente va primero; lo mismo entre las no marcadas.
- [ ] Dos conversaciones con la misma `ultima_actividad_at` (mismo segundo) → va primero la de id mayor.
- [ ] Al quitar la marca de una conversación, en la siguiente consulta baja a su lugar por fecha.
- [ ] `GET /v1/whatsapp/pendientes` sigue contando todas las marcadas (no cambia).

### 2026-12-21 Usuarios: el admin no puede desactivar su propia cuenta ni cambiarse el rol
Dónde vive: `UsuarioServiceImpl.rechazarSiEsLaCuentaConectada`, llamado en `eliminarUsuario`, `updateUserDto` (cuando `enabled` llega en false) y `cambiarRol` (solo si el rol cambia). Encontrado en QA leyendo Sistema → Usuarios: cada admin ve «Eliminar» en su propia fila y el switch de Habilitado; si el único admin se desactivaba o se quitaba el rol, nadie podía volver a activarlo sin tocar la base.

Debe comprobar:
- [ ] `DELETE /v1/usuarios/eliminarUsuarioDto/{id}` con el id del usuario del JWT → 400 «No puedes desactivar tu propia cuenta. Pídele a otro administrador que lo haga.»; la cuenta sigue activa.
- [ ] El mismo `DELETE` con el id de otro usuario → 204 y queda desactivado (como antes).
- [ ] `PUT /v1/usuarios/updateUsuario/{miId}` con `enabled` false → el mismo 400; con `enabled` true y otro username → 200.
- [ ] `PUT /v1/usuarios/{miId}/rol/{otroRol}` → 400 «No puedes cambiar tu propio rol…»; con el mismo rol que ya tengo → 200 (el front lo manda siempre al guardar permisos).
- [ ] Cambiar el rol o desactivar a otro usuario → 200.

### 2026-12-21 Negocio: los links de contacto solo pueden ser links web
Dónde vive: `NegocioService.actualizarContactos` y `rechazarLinkDeContactoNoSeguro` (`PUT /v1/negocio/contactos`). Encontrado en QA: los cuatro links (WhatsApp, Facebook, Instagram, TikTok) se guardaban tal cual y `EmailService.agregarRedSocial` los pega en el `href` del pie de cada correo a clientes, así que un link con comillas o uno que empieza con código de javascript metía código en esos correos.

Debe comprobar:
- [ ] `whatsappUrl` «https://wa.me/5215512345678» → 200 y se guarda.
- [ ] `facebookUrl` con un link que empieza con código de javascript → 400 «El link de Facebook tiene que empezar con https:// y no llevar espacios ni comillas»; no se guarda ninguno de los cuatro.
- [ ] `instagramUrl` «https://instagram.com/x" onclick="…» (con comillas) → el mismo 400 con «El link de Instagram…».
- [ ] `tiktokUrl` «tiktok.com/@x» (sin https://) → 400 con «El link de TikTok…».
- [ ] Un link con espacios o un salto de línea en medio → 400.
- [ ] Vacío o null → 200 (vacío lo borra, null no lo toca).
- [ ] Un link viejo ya guardado sin https:// que se reenvía igual, cambiando solo otro de los cuatro → 200 (no se bloquea por el viejo).

### 2026-12-21 Promociones: cantidad, precio y descripción se revisan al guardar
Dónde vive: `PromocionServiceImpl.validarRequest` y `rechazarLineaInvalida`. Encontrado al revisar Gestionar promociones en QA: el back guardaba la cantidad y el precio de cada artículo sin revisar, y la descripción va tal cual en el correo HTML de la promoción. Una cantidad de 0 truena al contar los combos disponibles (división entre 0).

Debe comprobar:
- [ ] Crear o editar una promoción con un artículo de cantidad 0 o −1 → 400 «La cantidad de cada artículo de la promoción tiene que ser al menos 1»; no se guarda y la lista de promociones sigue cargando.
- [ ] Cantidad null → se guarda como 1 (como antes).
- [ ] Precio de promoción 0, −5 o null → 400 «El precio de promoción de cada artículo tiene que ser mayor a $0».
- [ ] Descripción con una etiqueta HTML o un enlace que empieza con «javascript:» → 400 «La descripción no puede llevar código. Escribe solo el nombre de la promoción.»; «2x1 <3» sí pasa.
- [ ] Una promoción buena (cantidad 2, precio 149, descripción normal) → 200 y sale en la lista con sus combos disponibles.

### 2026-12-21 Ramos armados: el link de la imagen solo puede ser un link web
Dónde vive: `RamoArmadoServiceImpl.aplicarDatos` y `rechazarLinkDeImagenNoSeguro`. Encontrado en QA: un ramo se guardó con un link de imagen que empezaba con «javascript:». El front lo pone en un `<img>` (Angular lo limpia), pero el back lo guardaba sin revisar.

Debe comprobar:
- [ ] Crear o editar un ramo armado con `imagenUrl` «javascript:alert(1)» → 400 «El link de la imagen tiene que empezar con https://»; no se guarda.
- [ ] `imagenUrl` «data:image/png;base64,…» o «ftp://…» → el mismo 400.
- [ ] `imagenUrl` «https://…» y «http://…» (links viejos pegados a mano) → 200; mayúsculas («HTTPS://») y espacios alrededor también pasan.
- [ ] `imagenUrl` vacío, solo espacios o null → 200.
- [ ] Editar un ramo viejo que ya tiene un link https y no tocar la imagen → 200.

### 2026-12-21 Flores: el color no guarda existencias negativas, ni pliegos, horas o días negativos
Dónde vive: `ColorFlorServiceImpl.save` y `rechazarExistenciasNegativas`; `@PositiveOrZero` en `CantidadFlorValida` (`pliegos`, `horasMinimasAnticipacion`, `diasNormal`, `diasUrgente`) y en `AccesorioRamo.umbralActivacion`. Encontrado en QA: un color con existencias −3 se guardó como «-3 disponibles» y ese −3 pasó al stock de su variante sombra. Va en el servicio y no como anotación en `ColorFlor` porque la devolución (`PedidoParaDevolverJpaAdapter`) guarda el color sin pasar por aquí.

Debe comprobar:
- [ ] `POST /v1/colores-flor/save` con `stock` −3 → 400 «Las existencias del color no pueden ser negativas»; no se crea el color ni su variante sombra.
- [ ] `PUT …/update/{id}` de un color existente con `stock` −1 → el mismo 400, y el color y su variante sombra siguen con su stock anterior.
- [ ] `stock` 0 → 200; `stock` null → 200 y se guarda como 0.
- [ ] Una devolución de un ramo con ese color sigue sumando el stock al color aunque la variante sombra esté en negativo (no truena).
- [ ] Cantidades de flores (`/v1/cantidades-flor`): `pliegos` −2 → 400 «Los pliegos de papel no pueden ser negativos» (antes el papel salía con precio negativo y bajaba el total del ramo); `horasMinimasAnticipacion` −1 → 400 «El mínimo de horas no puede ser negativo»; `diasNormal` o `diasUrgente` −1 → 400 con su mensaje (antes daban una fecha de entrega en el pasado). En 0 o null → 200.
- [ ] Accesorio papel (`/v1/accesorios-ramo`) con `umbralActivacion` −1 → 400 «El «se cobra solo desde» del papel no puede ser negativo»; en 0 o null → 200.

### 2026-12-21 Flores: el back no guarda precios ni cantidades negativas
Dónde vive: anotaciones de `jakarta.validation` en `TipoFlor` (`precioPorFlor`, `precioCosto`), `AccesorioRamo` (`precio`, `precioCosto`), `FraseListonPredefinida` (`precio`) y `CantidadFlorValida` (`cantidad`, `manoDeObra`, `precioUrgencia`, `cargoUrgente`); las valida `AbstractController.save` y `update` (`@Validated`). Encontrado en QA: una flor editada a −5 se guardó como «$-5.00 c/u».

Debe comprobar:
- [ ] `PUT /v1/tipos-flor/update/{id}` con `precioPorFlor` −5 → 400 «El precio por flor tiene que ser mayor a $0» y la flor sigue con su precio. Con 0 → el mismo 400. Con 10 → 200.
- [ ] `POST /v1/tipos-flor/save` con `precioCosto` −1 → 400 «El costo del material no puede ser negativo». Con `precioCosto` null o 0 → 200.
- [ ] Accesorio con `precio` −1 → 400 «El precio del accesorio no puede ser negativo»; con 0 → 200 (accesorio gratis). `precioCosto` −1 → 400 «El costo del accesorio no puede ser negativo».
- [ ] Frase de listón con `precio` −1 → 400 «El precio de la frase no puede ser negativo»; con 0 → 200.
- [ ] Cantidad de flores con `cantidad` 0 o −3 → 400 «La cantidad de flores tiene que ser mayor a 0». `manoDeObra`, `precioUrgencia` o `cargoUrgente` en −1 → 400 con su mensaje; en null → 200.
- [ ] Dos errores juntos (precio −5 y costo −1) → un solo 400 con los dos mensajes separados por coma.
- [ ] `ColorFlor.stock` no lleva anotación a propósito: lo valida el servicio (ver la entrada «el color no guarda existencias negativas»).

### 2026-12-20 Venta directa: buscar a un cliente sin registro que ya compró
Dónde vive: `ClienteSinRegistroController.buscar` (`GET /v1/clientes-sin-registro/buscar`); `ClienteSinRegistroImpl.buscarConCompras` y `patronQueContiene`; `IClienteSinRegistroRepository.buscarConCompras`; `ClienteSinRegistroEncontrado`.

Debe comprobar:
- [ ] `texto` null, vacío o de 2 letras → `data: []` sin consultar la base.
- [ ] «PRUEBA 33» → trae «Prueba 33 SR» (tiene pedido); un cliente sin registro con ese nombre y sin ningún pedido → no sale.
- [ ] Busca en el nombre completo: «ANA LOPEZ» encuentra a nombre «Ana», apellido «López Ruiz». Por teléfono: «5512» encuentra a quien tiene «5512345678».
- [ ] Orden: el que tiene el pedido más nuevo sale primero. Más de 15 coincidencias → solo 15.
- [ ] `texto` «50%» → busca el texto «50%» literal, no todo lo que empieza con 50; «A_B» no encuentra «AXB».
- [ ] La respuesta no trae `codigoVerificacion`, `codigoVerificacionExpira` ni `fechaNacimiento`.
- [ ] Sin permiso de la pantalla Venta directa → 403.

### 2026-12-20 Los clientes con cuenta de las pruebas tienen su usuario (R24 de datosprueba)
Dónde vive: `EscenariosPruebaAdapter.clienteConCuenta`, `clienteConCorreo`, `ligarCuentaDePrueba` y `usuarioDePrueba`. Sin esto, Cobrar pedido en Mis pedidos fallaba con «No se encontró el usuario» (prueba 33 en QA).

Debe comprobar:
- [ ] Preparar la prueba 33 en una base sin «Prueba 33 CU» → crea el cliente y un usuario con `username` igual al correo, `enabled` 0 y rol ROLE_USUARIO; `clientes.usuario_id` apunta a él.
- [ ] Prepararla otra vez → no crea un segundo usuario.
- [ ] Cliente de prueba que ya existía con `usuario_id` NULL → al preparar su prueba queda ligado a un usuario nuevo. Si ya hay un usuario con ese correo → se liga a ese, no se crea otro.
- [ ] Sin el rol ROLE_USUARIO → `IllegalStateException` «No existe el rol ROLE_USUARIO» y no se liga nada.
- [ ] Cobrar en Mis pedidos el pedido CU de la prueba 33 (`PUT /v1/pedidos/confirmar/{id}`) → sin «No se encontró el usuario»; pedido Entregado y venta guardada.
- [ ] Entrar a la tienda con el usuario de prueba → no deja (está deshabilitado).

### 2026-12-20 Pagar de contado con el saldo a favor (R12 de dinerodevuelto, D8 de dineroporfecha)
Dónde vive: `dinerodevuelto/dominio/modelo/PagoDeContadoConSaldo`; `SaldoAFavorService.pagarContadoCon`; `ContadoConSaldoAFavor` (llamado desde `PedidoServiceImpl.updatePedido` y `VentaServiceImpl.saveVentaDetalle`); `DineroDevueltoController` (`GET /v1/dinero-devuelto/cliente-sin-registro/{id}`); `MovimientosDeDineroJdbcAdapter.SALDO_A_FAVOR_USADO_EN_EL_PEDIDO`; prueba 33 🧪.
⚠️ La consulta de reportes no se pudo correr en una base desechable (no había MySQL en la máquina): se revisa en QA con la prueba 33.

Debe comprobar:
- [ ] `PagoDeContadoConSaldo.de(150, 80, true)` → `aCobrar()` = 70. `de(150, 150, true)` → 0. `de(150, 151, true)` → error «Del saldo a favor no se pueden usar…». `de(150, 0, true)` → error. `de(0, 10, true)` → error. `de(150, 80, false)` → «…no con tarjeta».
- [ ] `pagarContadoCon` con `delSaldo` null o 0 → no guarda nada. Con saldo $80 y se usan $80 → movimiento `PAGO` de −80 con el pedido y nota «Pago de contado del pedido #N»; el saldo queda en 0. Con saldo $50 y se usan $80 → «El cliente solo tiene $50.00 a favor…» y no se guarda nada.
- [ ] Cobrar pedido (`PUT /v1/pedidos/confirmar/{id}`) de un pedido en línea de una cuenta con $80 a favor, `montoConSaldo` 80 y efectivo → venta de $150, pedido cobrado, saldo 0. Con tarjeta → 400 y el pedido sigue Pendiente (la transacción se deshace).
- [ ] Venta directa (`POST /v1/ventas/save`) NORMAL con `clienteSinRegistroId` que tiene $60 a favor, `montoConSaldo` 60 → venta y saldo 0. Sin cliente sin registro (venta de mostrador sin datos) → 400 «…no tiene datos del cliente…» y no queda venta. Con FIADO o APARTADO y `montoConSaldo` → 400.
- [ ] Sin las tablas del saldo (`migration_dinero_al_cancelar.sql` sin correr) y `montoConSaldo` > 0 → 400 «El saldo a favor no está disponible»; sin `montoConSaldo` todo sigue como antes.
- [ ] Reporte del día: contado de $150 con $80 del saldo y $70 en efectivo → «Dinero que entró» sube $70, no $150. Si el movimiento `PAGO` tiene su `PAGO_ANULADO` del mismo pedido, cuenta otra vez completo. La ganancia y `cantidadVentas` no cambian.
- [ ] `GET /v1/dinero-devuelto/cliente-sin-registro/{id}`: con saldo → `saldoAFavor` correcto y `disponible` true; id que no existe → 404; sin ROLE_ADMIN → 403.
- [ ] Prueba 33: deja la cuenta «Prueba 33 CU» con $80 a favor y un pedido en línea Pendiente, y «Prueba 33 SR» con $60 a favor. Repetirla no falla (los pedidos anteriores se cancelan y el saldo puede subir).

### 2026-12-17 Pedido de la frase del ramo con el mismo comprador y la misma entrega que el ramo (regla R-R1)
Dónde vive: `RamoPedidoDetalleServiceImpl.copiarCompradorYEntregaDelPedidoDelRamo`, que llama `crearPedidoAnticipoFrase` al aprobar la frase (`validarFrase`).

Debe comprobar:
- [ ] Ramo de un cliente con cuenta, sin cliente sin registro → al aprobar la frase, el pedido nuevo trae la misma cuenta y `cliente_sin_registro_id` nulo.
- [ ] Ramo vendido en mostrador (cuenta del admin + cliente sin registro «Ana») → el pedido de la frase trae los dos; `CompradorDelPedido.nombre` da «Ana», no el admin, y el correo de aviso va al de Ana.
- [ ] `nombre_receptor` y `datos_visibles` del ramo pasan iguales; con `datos_visibles = 'CLIENTE'` el nombre que se muestra es el del titular.
- [ ] Ramo con lugar de entrega «Tejupilco» → el de la frase trae «Tejupilco», más dirección, latitud, longitud, referencias y punto de encuentro iguales.
- [ ] Pedido del ramo sin lugar de entrega pero el ramo eligió uno → el de la frase trae el del ramo. Ninguno de los dos → nulo, sin error.
- [ ] El pedido de la frase sigue siendo tipo y estado APARTADO, `total_pagado` 0, una línea con el precio asignado y sin fecha de entrega; el pedido del ramo no cambia.
- [ ] No sale en `GET /v1/pedidos/buscar?entrega=PENDIENTES_ATRASADOS` ni lo cancela `PedidoCancelacionScheduler` (es Apartado).
- [ ] Rechazar la frase no crea pedido.

### 2026-12-17 Pedidos atrasados: aviso ⏰ con su conteo y cancelación automática al mes (P-A1, reglas A1–A4)
Dónde vive: `hexagonal/pedidoatrasado/dominio/modelo/PlazosDePedidoPendiente`; `CuandoSeEntrega.PENDIENTES_ATRASADOS` y `PedidosFiltradosJdbcAdapter.pendientesAtrasados` (busquedapedido R20); `BuscarPedidosController.contarAtrasados` (`GET /v1/pedidos/atrasados/conteo`); `IPedidoRepository.pendientesQuePasaronElMes`; `PedidoCancelacionScheduler.cancelarPedidosVencidos`; `SecurityConfig` (acción `aviso-atrasados`).
Comprobado a mano el 2026-12-17 en un MySQL desechable con «hoy» = 17/12/2026: salieron los 7 esperados en la lista y los 2 esperados para cancelar.

Debe comprobar (con «hoy» = 17/12/2026):
- [ ] `PlazosDePedidoPendiente`: `estaAtrasado(16/12, -, hoy)` → true; `estaAtrasado(17/12, -, hoy)` → false; sin recogida y registro 15/12 → true; registro 16/12 → false.
- [ ] `debeCancelarse`: recogida 17/11 → true; 18/11 → false; sin recogida y pedido del 17/11 → true; del 18/11 → false.
- [ ] Lista con `entrega=PENDIENTES_ATRASADOS`: Pendiente con recogida ayer → sale; recogida hoy → no; sin recogida hecho el 15/12 a las 23:00 → sale; hecho el 16/12 → no.
- [ ] No salen: Apartado, Ir pagando, Pendiente ya entregado, cancelado. Tampoco el pedido de la frase del ramo (tipo y estado APARTADO, regla R-R1).
- [ ] Un pedido sin artículos no sale (igual que la lista normal).
- [ ] `GET /v1/pedidos/atrasados/conteo` → `{"data":{"cantidad":N}}` con N igual al `totalRegistros` de `GET /v1/pedidos/buscar?entrega=PENDIENTES_ATRASADOS`.
- [ ] El conteo usa el caché de la lista (R18): un abono o entregar un pedido sube la versión y el número cambia en la siguiente consulta.
- [ ] Sin la acción `aviso-atrasados` → 403; con ella (o ROLE_ADMIN) → 200. Sin sesión → 401.
- [ ] Scheduler (cron 8:00 hora de México): cancela con motivo `TIMEOUT` solo los Pendiente no entregados con recogida ≤ hoy − 1 mes, o sin recogida con `fecha_pedido` ≤ hoy − 1 mes; regresa el stock y cuenta en contra en la rifa. Un Pendiente con recogida hace 2 días **ya no** se cancela.
- [ ] El arranque no falla sin la propiedad `pedidos.dias-limite-recogida` (ya no existe).
- [ ] `migration_accion_aviso_pedidos_atrasados.sql` dos veces seguidas → 1 sola acción y 1 sola fila en `rol_accion` para ROLE_ADMIN.

### 2026-12-17 Corte de caja: la ganancia usa el costo del día de la venta (regla R-G1)
Dónde vive: `PedidosAbiertosJpaAdapter.costoUnitarioDeLaVentaPorPedido` y `montos` (hexagonal `cortecaja`, regla R5 del README).

Debe comprobar:
- [ ] Pedido con venta: artículo con costo de hoy $120, vendido en su venta con `precio_costo` $100, 2 piezas → `costo` = $200 (no $240).
- [ ] Pedido sin venta (nadie lo ha vendido): mismo artículo, 1 pieza → `costo` = $120 (costo actual del producto).
- [ ] Pedido cuya única venta está «Devuelta» → no cuenta esa venta: `costo` = costo actual del producto.
- [ ] El mismo artículo en dos renglones de la venta (1 pieza a $90 y 3 a $110) → costo por pieza $105 (promedio por piezas).
- [ ] Un artículo del pedido que no salió en su venta → usa el costo actual del producto; los demás, el de la venta.
- [ ] Subir después el costo del producto no cambia `costo` ni la ganancia de un pedido que ya tiene venta.
- [ ] `GET /v1/reportes/corte-caja` sigue siendo solo `ROLE_ADMIN` y el JSON no cambia de forma.

### 2026-12-17 Entregas por zona: el punto de encuentro no lleva código y el correo escapa lo que escribe el admin
Dónde vive: `EntregaZonaServiceImpl.programarEntrega` → `rechazarViajeNoValido` (usa `TextoSinCodigo`); `EmailService.enviarProgramacionEntregaZona` y `enviarConfirmacionRamo` (escapan zona, hora, punto y lugar).

Debe comprobar:
- [ ] `POST /v1/entregas-zona/{id}/programar` con `puntoEncuentro` con etiqueta de script → 400 «El punto de encuentro no puede llevar código…», no se cambia ningún pedido y no sale ningún correo.
- [ ] Punto de 256 letras → 400 «…puede tener hasta 255 letras.»; de 255 → pasa.
- [ ] `hora: "mañana temprano"`, `"25:00"` o `"10:30:00 pm"` → 400 «Escribe la hora como 10:30…»; `"10:30"` y `" 09:05 "` → pasan (se guarda sin espacios).
- [ ] `fecha` de ayer (hora de México) → 400 «La fecha de entrega ya pasó…»; hoy → pasa.
- [ ] `latitud: 95` → 400; un punto real → pasa y se copia a cada pedido.
- [ ] Correo de entrega con zona `A&B` y punto `Frente a "La Iglesia"` → el HTML lleva `A&amp;B` y `&quot;La Iglesia&quot;` (se ve bien en el correo, no se rompe).
- [ ] Correo de confirmación de ramo con lugar que trae `<b>` → sale escapado.
- [ ] Faltan fecha, hora o punto → 400 como antes («Fecha, hora y punto de encuentro son obligatorios»).

### 2026-12-17 Zonas de entrega: el nombre no lleva código y los números no van negativos
Dónde vive: `LugarEntregaServiceImpl.save` → `rechazarNombreNoValido` (usa `TextoSinCodigo`) y `rechazarNumerosNoValidos`. Alta y edición pasan por `save`.

Debe comprobar:
- [ ] `POST /v1/lugares-entrega/save` con nombre `Qa zona <script>alert(1)</script>` → 400 «El nombre de la zona no puede llevar código. Escribe solo el nombre.» y no se guarda ni se crea variante sombra.
- [ ] Nombre vacío o solo espacios → 400 «Escribe el nombre de la zona.».
- [ ] Nombre de 81 letras → 400 «…puede tener hasta 80 letras.»; de 80 → se guarda.
- [ ] `costoEnvio: -50` → 400 «El costo de envío no puede ser negativo.» y no se crea variante sombra; `costoEnvio: 0` → se guarda.
- [ ] `horasExtraAnticipacion: -3` → 400 «Las horas extra van de 0 a 720.»; 721 → 400; 24 → se guarda.
- [ ] `diaEntregaSemanal: 8` o `0` → 400 «El día de entrega va de 1 (lunes) a 7 (domingo).»; 3 → se guarda.
- [ ] `latitud: 95` o `longitud: -200` → 400 «… del punto en el mapa no es válida…»; un punto real de Tejupilco → se guarda.
- [ ] Editar Tejupilco con nombre con etiqueta de script → 400 y Tejupilco queda igual (nombre, costo y su variante sombra).
- [ ] La fila «recoger en tienda» con costo negativo → 400 (se valida antes de limpiar el costo).

### 2026-12-17 Categorías: el nombre no lleva código ni pasa de 80 letras
Dónde vive: `PalabraClaveServiceImpl.save` → `rechazarNombreNoValido` (usa `TextoSinCodigo`). Alta y edición pasan por `save`.

Debe comprobar:
- [ ] `POST /v1/palabras-clave/save` con nombre `<script>alert(1)</script>` → 400 «El nombre de la categoría no puede llevar código. Escribe solo el nombre.» y no se guarda.
- [ ] Mismo caso con una imagen con `onerror` y con `javascript:alert(1)` → 400 igual.
- [ ] Editar ACCESORIO a un nombre con etiqueta de script → 400 y ACCESORIO queda igual.
- [ ] Nombre de 81 letras → 400 «…puede tener hasta 80 letras.»; de 80 → se guarda (en mayúsculas).
- [ ] `TALLA <3` o `2 < 3` → se guarda (no es etiqueta).
- [ ] Nombre vacío o solo espacios → 400 como antes («Escribe el nombre de la categoría…»).

### 2026-12-16 Editar un artículo ya no borra su precio propio ni su descuento
Dónde vive: `VarianteServiceImpl.conservarLoQueLaEdicionNoTrae`, que llama `buildVariante` cuando el artículo ya existe (edición desde «Editar artículo», alta y restock por `guardarConImagenes`).

Debe comprobar:
- [ ] Artículo con descuento guardado por 💲 (normal 150, descuento 130, `usarDescuento: false`); editarlo bajando el stock de 2 a 1 → `GET /v1/precios/articulo/{id}/descuento` sigue dando 130 y `tieneDescuento: true`.
- [ ] Artículo con precio propio (`precio_venta` 180 distinto al del producto) y stock 3; editar solo el stock a 5 → sigue vendiéndose a 180, no al precio del producto.
- [ ] Artículo con «Precio descuento» activo (`usar_descuento = 1`); editar la talla → `usar_descuento` sigue en 1 y la tienda lo sigue mostrando con descuento.
- [ ] Editar un artículo conserva su `fecha_creacion` (antes quedaba en null).
- [ ] Un artículo nuevo (sin id) nace con `precio_venta` y `precio_rebaja` en null y `usar_descuento = 0`, como antes.
- [ ] Una petición con un id que no existe no truena al conservar: se guarda como antes.

### 2026-12-16 Precio de un artículo (💲): descuento válido y sin cambiar el normal (hotfix descuento por pieza)
Dónde vive: `ReglasDePrecio.descuentoValido` / `masDeDosDecimales`, `PreciosDeArticulo.conPrecios`, `CambiarPrecioArticuloService.rechazarSiCambiaElNormal` y los mensajes nuevos de `PrecioInvalidoException`.

Debe comprobar:
- [ ] `PUT /v1/precios/articulo/{id}` con normal 350 (el actual), descuento 320 y `usarDescuento: false` → 200; el artículo sigue vendiéndose a 350 (`precioACobrar`) y `GET …/descuento` da 320.
- [ ] Mismo PUT con `precioVenta: 380` (el actual es 350) → 400 «Aquí no se cambia el precio normal ($350.00)…» y no se guarda nada.
- [ ] Descuento 350 o 400 con normal 350 → 400 «…tiene que ser menor al normal ($350.00)…».
- [ ] Descuento 320.555 → 400 «…solo puede llevar hasta dos decimales (centavos)»; 320.5 → se guarda.
- [ ] Descuento `NaN`/`Infinity` (JSON que llega así) → 400 «…tiene que ser un número».
- [ ] Descuento 0 con `usarDescuento: false` → se guarda sin descuento; con `usarDescuento: true` → 400 como antes.
- [ ] Un artículo cuyo normal viene del producto (sin precio propio) acepta como `precioVenta` el del producto.
- [ ] Pedido (`/v1/pedidos/savePedido`) y venta (`/v1/ventas/save`) con dos detalles del mismo artículo, 1 × 320 y 1 × 350, stock 2 → se guardan, total 670 y el stock queda en 0; con stock 1 → 409 de stock en la segunda línea.
- [ ] Ese mismo pedido hecho por un cliente (no admin) → la línea de 320 se rechaza (el descuento sin R8 es solo para el admin).

**Tests existentes que quedaron viejos:** ninguno. `CambiarPrecioArticuloServiceTest` se arregló a pedido del dueño (2026-12-16): `guardaPropio` ahora guarda el descuento sin activarlo (R10), `noCambiaElNormal` es nuevo (R11) e `invalidoNoGuarda` prueba un descuento igual al normal. Los 28 tests de `hexagonal/precio` pasan.

### 2026-12-16 Agregar y actualizar artículo: talla, color, presentación, marca, contenido y descripción sin código (QA 2.3, segunda vuelta)
Dónde vive: `Utils/TextoSinCodigo.rechazarSiLlevaCodigo` (regla compartida con el producto) y `VarianteServiceImpl.rechazarTextosConCodigo`, que llama `guardarConImagenes` antes de revisar el stock (alta y edición).

Debe comprobar:
- [ ] Presentación `<i>QA</i>` → 400 «La presentación no puede llevar código. Escribe solo la presentación.» y no se guarda ningún artículo ni se sube ninguna imagen.
- [ ] Descripción `<script>alert(1)</script>` → 400 «La descripción no puede llevar código. Escribe solo el texto.»
- [ ] Marca `<B>QA</B>`, talla `<b>M</b>`, color `</x>` y contenido `javascript:alert(1)` → 400 con el campo correcto en el mensaje.
- [ ] Un lote de 3 artículos donde solo el tercero trae código → 400 y no se guarda ninguno de los 3.
- [ ] Talla `M`, color `AZUL`, descripción `2 < 3 piezas` → se guarda.
- [ ] Editar un artículo viejo que ya tenía código, sin quitarlo → 400.
- [ ] `TextoSinCodigo` con null o vacío no lanza nada; con el carácter 0x07 → «… tiene caracteres no permitidos.»
- [ ] El alta de producto sigue igual que antes (ahora llama a `TextoSinCodigo`).

### 2026-12-16 Agregar y actualizar producto: el precio de venta tiene que ser mayor a $0 (QA 2.1, segunda vuelta)
Dónde vive: `ProductosServiceImpl.validarDatosDelProducto` → `rechazarSiNoEsMayorACero` (alta y edición del formulario, por `guardarProducto`).

Debe comprobar:
- [ ] Alta con precio de venta `0` → 400 «El precio de venta tiene que ser mayor a $0.» y no se guarda nada (ni código de barras ni imágenes).
- [ ] Alta con precio de venta `null` (sin el campo) → el mismo 400.
- [ ] Precio de venta `-5` → el mismo 400 (antes decía «no puede ser negativo»).
- [ ] Precio de venta `0.01` → se guarda.
- [ ] Editar un producto viejo que ya estaba en $0 sin cambiar el precio → 400 (hay que ponerle precio para guardar).
- [ ] Precio de compra `0` y precio con descuento vacío → siguen guardándose como antes.

### 2026-12-16 Agregar y actualizar producto: nombre, marca, descripción, color y contenido sin código (QA 2.1, segunda vuelta)
Dónde vive: `ProductosServiceImpl.validarDatosDelProducto` → `rechazarSiLlevaCodigo` (lo llama `guardarProducto`, que usan el alta y la edición del formulario).

Debe comprobar:
- [ ] Nombre `QA <b>PRODUCTO</b>` → 400 «El nombre no puede llevar código. Escribe solo el nombre.» y no se guarda nada (ni código de barras ni imágenes).
- [ ] Descripción `hola <script>alert(1)</script>` → 400 «La descripción no puede llevar código. Escribe solo el texto.»
- [ ] Marca `<img src=x>` → 400 «La marca no puede llevar código…»; color `</x>` → 400 «El color…»; contenido `javascript:alert(1)` → 400 «El contenido neto…».
- [ ] `JavaScript :x` (mayúsculas y espacio) → 400.
- [ ] Nombre `Te quiero <3` y descripción `2 < 3 piezas` → se guardan.
- [ ] Descripción con salto de línea o tabulador → se guarda; nombre con el carácter 0x07 → 400 «El nombre tiene caracteres no permitidos.»
- [ ] Editar un producto viejo que ya tenía `<b>` en el nombre sin quitarlo → 400 (hay que quitarlo para guardar).
- [ ] Marca, color o contenido en `null` o vacíos → se guarda como antes.
- [ ] Pendiente aparte: la carga rápida de imágenes y Cargar Excel crean productos por otro camino (`CargaImagenesServiceImpl`, `SubirDocumentosServiceImpl`) que todavía no pasa por esta regla.

### 2026-12-16 Fletes: lo ya vendido toma el flete por pieza que tiene hoy el viaje
Dónde vive: `VentasDeViajeJdbcAdapter.deViaje`, `LigasManualesJdbcAdapter.ligasManualesDe` y `LectorVentasJpaAdapter.fletesReales` (reporte por categoría). Leen `compra_lote_producto.flete_por_pieza` en vez de `venta_detalle_lote.flete_por_pieza`.

Debe comprobar:
- [ ] Viaje con producto P en $0 por pieza, se venden 2 piezas → reporte del viaje: recuperado $0. Se edita P a $25 por pieza → recuperado $50, sin volver a vender.
- [ ] Viaje con costo a cubrir $40, P a $25 con 2 vendidas → recuperado $40 y «ya es ganancia» $10.
- [ ] Bajar P de $25 a $10 con 2 vendidas → recuperado $20.
- [ ] La venta no cambia: total, ganancia y stock de la venta son los mismos antes y después de editar el viaje.
- [ ] Liga manual de 1 pieza de P: en «ligas manuales» del viaje sale con el flete por pieza actual de P.
- [ ] Reporte por categoría del periodo: el flete real de P = piezas ligadas × flete por pieza actual del viaje; si P salió de dos viajes, cada parte con el flete de su viaje.
- [ ] Venta devuelta: sigue sin contar.

### 2026-12-16 Cinta de anuncios: frases ligadas a la campaña o a un descuento por cantidad
Dónde vive: `hexagonal/cinta` (`ReglasDeLaCinta.exigirFraseValida` / `visibles` / `diceGrupo`, `ConsultarCintaVisibleService`, `AdministrarFrasesDeCintaService`, `PromocionesAdapter`, `CintaVisibleController`) y `CintaPromocionServiceImpl.save`.

Debe comprobar:
- [ ] Frase sin liga y encendida → sale en `GET /v1/cinta/activos` con `promocion: null`; apagada → no sale.
- [ ] Frase ligada a la campaña 5, con la 5 encendida y hoy dentro de sus fechas → sale con `promocion.tipo = CAMPANA` y `hasta` = su fecha de fin. Con la 5 apagada, vencida, aún no empezada o borrada → no sale.
- [ ] Frase ligada a la campaña 5 cuando la vigente es la 7 → no sale.
- [ ] Frase ligada al descuento 3 (activo, en fechas, mínimo 3, productos B $80 y A $99) → sale con `piezasMinimas = 3` y `articulos` ordenados por nombre (A, B). Descuento apagado o fuera de fechas → no sale.
- [ ] Descuento con 15 productos → `articulos` trae 12 y `articulosDeMas = 3`.
- [ ] Sin frases ligadas, el servicio no llama a `campanaVigente()` ni a `descuentosVigentes()`.
- [ ] Si leer campañas o descuentos lanza error → la cinta sale con las frases sueltas (200), no con 500.
- [ ] Guardar texto `<b>Hola</b>`, `<script>`, `</x>` o `javascript:x` → 400 «El texto no puede llevar código. Escribe solo la frase.»; lo mismo en la explicación → «La explicación no puede llevar código…».
- [ ] Texto con salto de línea → 400; explicación con salto de línea → se guarda; explicación con tabulador → 400; explicación de 301 caracteres → 400.
- [ ] Frase ligada a un descuento con «Grupo», «GRUPOS» o «grupo» en el texto o la explicación → 400 «En la tienda no se usa la palabra «grupo»…»; «agrupado» → se guarda; frase de campaña o sin liga con «grupo» → se guarda.
- [ ] `campanaId` de una campaña que no existe → 400 «La campaña elegida ya no existe…»; `descuentoPorCantidadId` que no existe → 400 «El descuento por cantidad elegido ya no existe…»; los dos a la vez → 400 «…no a los dos.»
- [ ] Espacios al inicio o al final del texto y la explicación se quitan al guardar; explicación solo con espacios → se guarda `null`.
- [ ] `GET /v1/cinta/promociones-para-ligar` sin la pantalla `admin/cinta` → 403; con ella → lista de campañas y descuentos con `activaHoy` correcto.

### 2026-12-15 Campañas: nombre y descripción sin código, precio de campaña no mayor que el de venta y permisos por pantalla (QA 2.7)
Dónde vive: `Campana.exigirTextosValidos`, `AdministrarCampanasService.crear` / `actualizar`, `CampanasJpaAdapter.guardar` (con `exigirPrecioNoMayorQueElDeVenta`) y `SecurityConfig` (bloque de `/v1/campanas/**`).

Debe comprobar:
- [ ] `POST /v1/campanas` con nombre `QA <b>X</b>`, `<script>…`, `</x>`, `<!-- -->` o `javascript:alert(1)` → 400 «El nombre de la campaña no puede llevar código. Escribe solo el nombre.»; nada se guarda.
- [ ] Nombre con salto de línea o tabulador → 400 «…caracteres no permitidos (saltos de línea o tabuladores).»; `Reyes 2027 "2x1"` o `Juguetes < 100` → se guarda.
- [ ] Descripción con `<script>…` o `javascript:` → 400 «La descripción de la campaña no puede llevar código. Escribe solo el texto.»; descripción con saltos de línea → se guarda (son párrafos).
- [ ] Descripción con un carácter de control (por ejemplo `\u0007`) → 400 «La descripción de la campaña tiene caracteres no permitidos.».
- [ ] `PUT /{id}` con esos mismos textos → los mismos 400. Una campaña vieja que ya tenga `<b>` en el nombre **se sigue listando** (`GET` 200).
- [ ] Juguete con precio de venta $100 y precio de campaña $150 → 400 «El precio de campaña de «…» ($150.00) no puede ser mayor que su precio de venta ($100.00).»; con $100 o $99.99 → se guarda.
- [ ] Juguete sin precio de venta (null o 0) → no se compara; se guarda.
- [ ] `PUT` de una campaña vieja que ya traía un precio mayor al de venta → 400 con ese juguete en el mensaje (hay que bajarlo para guardar); `duplicar` de esa campaña → el mismo 400.
- [ ] Permisos: `GET /v1/campanas` y `GET /v1/campanas/{id}` con un perfil que tiene la pantalla `productos/campanas` → 200; sin ella → 403.
- [ ] `POST`, `PUT /{id}`, `PUT /{id}/activar`, `PUT /{id}/apagar`, `POST /{id}/duplicar` y `DELETE /{id}` con la pantalla pero **sin** ✏️ Editar → 403; con Editar (perfil o excepción de la persona) → pasa.
- [ ] `GET /v1/campanas/activa`, `/v1/campanas/personas/**`, `/v1/campanas/pedidos/**` y `GET /v1/campanas/{id}/reporte` → solo `ROLE_ADMIN` (un perfil con la pantalla y Editar → 403).
- [ ] `ROLE_ADMIN` pasa en todo aunque no tenga ✏️ Editar marcado; `ROLE_USUARIO` (cliente) → 403 en todo, como antes.

**Tests existentes que quedaron viejos:** si algún test de `CampanasJpaAdapter` o de `AdministrarCampanasService` guarda un precio de campaña mayor al precio de venta del producto de prueba, ahora recibirá 400. No se revisó ni se arregló (regla del dueño).

### 2026-12-15 Grupos de precio por cantidad: nombre con código, mínimo con decimales, producto que no existe y permisos por pantalla (QA 2.6)
Dónde vive: `GrupoPrecioCantidad.exigirNombreValido`, `AdministrarGruposService.crear` / `actualizar` (con `exigirProductosDelCatalogoConPromocionValida`), `GrupoPrecioCantidadRequest.minimoPiezasEntero` y `SecurityConfig` (bloque de `/v1/grupos-precio-cantidad/**`).

Debe comprobar:
- [ ] `POST /v1/grupos-precio-cantidad` con nombre `<b>Navidad</b>`, `<script>…`, `</x>`, `<!-- -->` o `javascript:alert(1)` → 400 «El nombre del grupo no puede llevar código. Escribe solo el nombre.»; nada se guarda.
- [ ] Nombre `D'ANGELO "2x"` o `Bolsas < $100` (un `<` seguido de espacio y número) → se guarda.
- [ ] Nombre de 101 caracteres → 400 «El nombre del grupo no puede pasar de 100 caracteres.» (antes: 409 «Uno de los productos ya está en otro grupo.»); de 100 → se guarda.
- [ ] Nombre con salto de línea o tabulador en medio → 400 «…caracteres no permitidos…».
- [ ] `PUT /{id}` con esos mismos nombres → los mismos 400; un grupo viejo que ya tenga `<b>` en el nombre **se sigue listando** (`GET` 200) y se puede corregir.
- [ ] `minimoPiezas: 2.5` → 400 «El mínimo de piezas debe ser un número entero (sin decimales).» (antes se guardaba como 2); `2.0` → se guarda como 2; `99999999999` → el mismo 400; `1` → 400 «…debe ser 2 o más.».
- [ ] Un `productoId` que no existe (o `null`, que llega como 0) → 400 «El producto N no existe en el catálogo…» (antes: 409 «ya está en otro grupo»).
- [ ] Promoción mayor que el precio normal → 400 como antes (PR #34).
- [ ] Permisos: `GET /v1/grupos-precio-cantidad` con un perfil que tiene la pantalla `productos/grupos-precio` → 200; sin ella → 403.
- [ ] `POST`, `PUT`, `PUT /{id}/activo` y `DELETE` con la pantalla pero **sin** ✏️ Editar → 403; con Editar (en el perfil o por excepción de la persona) → pasa.
- [ ] `ROLE_ADMIN` pasa en todo aunque no tenga ✏️ Editar marcado en la pantalla.
- [ ] `ROLE_USUARIO` (cliente) → 403 en todo, como antes (`AutorizacionPorEndpointTest.soloPanel`).

**Tests existentes que quedaron viejos:** `AdministrarGruposServiceTest` usa un `GruposDePrecioPort` en memoria que no implementa `productoDelCatalogo` (responde vacío): ahora `crear` y `actualizar` toman eso como «el producto no existe» y contestan 400, así que sus casos de guardar fallarán al correrse. No se arregló (regla del dueño).

### 2026-12-15 Agregar producto: código de barras repetido y datos vacíos (fallas 2.1.2 y 2.1.4 de QA)
Dónde vive: `ProductosServiceImpl.guardarProducto` (alta sin id: `mensajeCodigoDeBarrasYaUsado`) y `ProductosServiceImpl.validarDatosDelProducto` / `rechazarSiEsNegativo`.

Debe comprobar:
- [ ] `save` sin `id` con un código que ya tiene otro producto (también con otras mayúsculas: `qa01` contra `QA01`) → 409 «El código de barras … ya es del producto «…»…» y ese producto **no cambia** (nombre, precios ni stock).
- [ ] Si el producto que ya lo tiene no tiene nombre → el mensaje dice «sin nombre (id N)».
- [ ] `save` **con** `id` de un producto y su mismo código → actualiza (no 409).
- [ ] `save` con `id` y un código que es de otro producto → 409 «ya esta en uso por otro producto» (como antes).
- [ ] Nombre `null`, `""` o `"   "` → 400 «El nombre del producto es requerido (no puede ser solo espacios)»; nada se guarda.
- [ ] Nombre `"  BOLSA  "` → se guarda como `"BOLSA"`.
- [ ] Código de barras `"   "` → 400 «El código de barras no puede ser solo espacios».
- [ ] `precioCosto`, `precioVenta` o `precioRebaja` negativos → 400 «El precio de … no puede ser negativo»; `null` o `0` pasan como antes.
- [ ] `stock` -1 → 400 «El stock no puede ser negativo»; alta con stock 0 → 400 «El stock no debe de ser 0» (como antes).

### 2026-12-14 Perfiles y menús: renombrar sin borrar permisos, nombre repetido y ✏️ Editar por persona (fallas 1.2.3, 1.2.6 y 1.3.4 de QA)
Dónde vive: `RolesServiceImpl.save` (con `revisarQueElNombreNoEsteOcupado` y `revisarQueSePuedeRenombrar`) y `UsuarioServiceImpl.agregarEditarUsuario` / `quitarEditarUsuario` / `listarExcepcionesEditar` / `pantallasQuePuedeEditar` (lo usan `submenusEscritura` y `permisosEfectivos`, o sea el JWT). Tabla nueva `usuario_submenu_escritura`.

Debe comprobar:
- [ ] Renombrar un perfil que tiene Ver, Editar y acciones (`PUT` con solo `{id, nombreRol}`) → cambia el nombre y **conserva** sus pantallas de Ver, de Editar y sus acciones (antes se borraban todas).
- [ ] Crear un perfil con un nombre que ya existe (`ROLE_CAJERO` dos veces, o `role_cajero` contra `ROLE_CAJERO`) → 409 «Ya existe un perfil llamado "…"» y no se crea.
- [ ] Renombrar un perfil al nombre de otro → 409 «Ya existe un perfil llamado "…"»; guardarlo con su mismo nombre → pasa.
- [ ] Nombre vacío o solo espacios → 409 «El nombre del perfil no puede ir vacío.»; con espacios alrededor se guarda sin ellos.
- [ ] Renombrar `ROLE_ADMIN` o `ROLE_USUARIO` → 409 «El perfil … no se puede renombrar: el sistema lo busca por ese nombre.»
- [ ] Persona sin Editar de una pantalla en su perfil + excepción `concedido = true` → el JWT trae la pantalla en `pantallasEscritura` y el back deja guardar.
- [ ] Persona con Editar en su perfil + excepción `concedido = false` → la pantalla ya no está en `pantallasEscritura` (403 al guardar), pero la sigue viendo.
- [ ] Excepción de Editar en una pantalla que la persona **no ve** → no le da Editar (Editar siempre va dentro de Ver).
- [ ] Guardar dos veces la excepción de la misma pantalla → la segunda actualiza `concedido`, no duplica.
- [ ] `DELETE /v1/usuarios/{id}/submenus/{submenuId}/escritura` → la persona vuelve a lo que diga su perfil.
- [ ] `GET /v1/usuarios/mi-menu` (`UsuarioController.miMenu` → `UsuarioServiceImpl.pantallasDelMenu`, falla 1.1.3) con un perfil sin la pantalla `usuarios/buscar` → 200 con solo sus pantallas (las mismas del JWT, con Ver por persona sumado y quitado), cada una con su grupo; ordenadas por orden del grupo y luego de la pantalla, las sin grupo al final.
- [ ] `GET /v1/usuarios/mi-menu` sin sesión → 401.
- [ ] Sin la tabla `usuario_submenu_escritura` (migración sin correr) → el login sigue funcionando con lo del perfil y queda un aviso en el log.

**Tests existentes que quedaron viejos:** `UsuarioServiceImplTest` crea el servicio con `new UsuarioServiceImpl(...)`; ahora el constructor pide además `IUsuarioSubmenuEscrituraRepository` (después de `usuarioSubmenuRepository`), y el build de QA falló porque `-DskipTests` sí compilaba los tests. Con el sí del dueño (2026-12-14) se le agregó el mock del repositorio nuevo solo para que compile, y el Dockerfile pasó a `-Dmaven.test.skip=true`; sus casos no se revisaron.

### 2026-12-14 Pagos anulados de un pedido: solo el dueño, el administrador o quien puede anular
Dónde vive: `AbonoServiceImpl.obtenerAbonosAnulados` → `revisarQuePuedeVerLosPagosDelPedido` (lanza `ExceptionSinPermiso`, sale 403).

Debe comprobar:
- [ ] Cliente A (sin ser admin, con la pantalla `pedidos/mis-pedidos`) pide `GET /v1/abonos/{pedidoId}/anulados` de SU pedido → 200 con la lista (vacía si no tiene).
- [ ] Cliente A pide el de un pedido del cliente B → 403 «No puedes ver los pagos de un pedido que no es tuyo» (antes 200 con los pagos anulados de B, el monto y quién los anuló).
- [ ] Cuenta sin cliente ligado → 403 en cualquier pedido.
- [ ] ROLE_ADMIN, o un perfil con la acción `anular-abono` de Mis pedidos → 200 en cualquier pedido.
- [ ] Pedido que no existe → error «Pedido no encontrado: N», como antes.

### 2026-12-13 Re-prueba QA del menú del cliente: plural en el aviso de tamaños de ramo
Dónde vive: `FlorPedidoServiceImpl` (aviso «No tenemos configurado ningún tamaño de ramo…», ahora con `textoDeFlores`).

Debe comprobar:
- [ ] Sin tamaños de ramo configurados para la especie, pedir fechas con cantidad 1 → el mensaje dice «… igual o mayor a 1 flor para esta especie…» (antes «1 flores»); con 5 → «5 flores».

### 2026-12-13 Correcciones de las pruebas QA menú por menú del cliente: M2-7, M11-4, acentos en mensajes
Dónde vive: `VarianteServiceImpl.getImagenesPorVariantePaginado` (la página va en `new ArrayList<>(…)`, no en `subList` ni `List.of()`); `PasswordResetService.cambiarPassword` (rechaza la misma contraseña); textos de `CambiarPasswordRequest`, `RestablecerPasswordRequest`, `RegistroRequest`, `AuthRequest`, `AuthController.cambiarPassword`/`restablecer`, `JwtAuthenticationFilter`, `ClienteServiceImpl`, `UsuarioVerificacionService`, `ResenaServiceImpl`, `FlorPedidoServiceImpl.calcularPrecio`.

Debe comprobar:
- [ ] M2-7: con Redis prendido, `GET /v1/variantes/imagenes/{id}/paginado?pagina=1&size=5` de un artículo con 4 fotos dos veces seguidas → las dos responden las 4 fotos (antes la 2.ª, leída de la caché, fallaba con «Cannot construct instance of java.util.ArrayList$SubList»). Con `pagina=9` (fuera de rango) dos veces → `t: []` las dos. Un artículo sin fotos dos veces → `totalPaginas 0`, `t: []`.
- [ ] M11-4: `PUT /v1/auth/cambiar-password` con la actual correcta y la nueva igual a la actual → 400 «La contraseña nueva tiene que ser distinta de la actual» y no cierra las sesiones; con una nueva distinta → 200 y cierra las sesiones (como antes); con la actual mal → 400 «La contraseña actual es incorrecta».
- [ ] Acentos: los mensajes salen con acento y ñ, sin caracteres raros (revisar que la respuesta venga en UTF-8): «La contraseña actual es obligatoria», «No se pudo enviar el correo de verificación…», «Solo puedes reseñar productos que hayas comprado», «No tenemos configurado ningún tamaño de ramo…», «Este tamaño de ramo (N flores) no se puede entregar de un día para otro.», «…todavía no tiene un plazo de entrega configurado. Comunícate…».
**Tests existentes que quedaron viejos:** cualquier prueba que compare alguno de esos mensajes con el texto sin acento (no se revisó si existen).

### 2026-12-12 Correcciones de las pruebas QA de registro y ronda exploratoria: R-01, R-02, R-03, R-09, R-10, B2.4, X3, X4, X11
Dónde vive: `UsuarioVerificacionService` (`verificarCorreo`, `enviarCodigoVerificacion`, `codigoRecienEnviado`, `registrarIntentoFallido` ahora devuelve si se agotaron los intentos, `confirmarCambioCorreo`); `VerificarCorreoUsuarioRequest.codigo`; `RegistroRequest.email`; `ExceptionGlobal` (`validacionFallida` → `mensajeDeCampoParaUsuario`, nuevo `recursoNoEncontrado`); `ProductosControllerImpl.buscarNombreOrCodigoBarra`; `ProductosServiceImpl.findNombreOrCodigoBarra` + `escaparComodinesDeLike`.

Debe comprobar:
- [ ] R-03: `POST /v1/auth/verificar-correo` con una cuenta **ya verificada** y código `000000` → 400 «Codigo de verificacion invalido» (antes 200 «Correo verificado correctamente»). Lo mismo escribiendo el correo en `userName`. Con una cuenta que no existe → 400 con el mismo texto. La cuenta verificada sigue verificada.
- [ ] R-02: `codigo` = `abcdef`, `12345`, `1234567` o `12 345` → 400 «Datos invalidos: El codigo debe tener 6 digitos» y el contador `intentos_codigo_verificacion` **no sube**. `codigo` vacío → «El codigo es obligatorio».
- [ ] R-10: 4 códigos equivocados → cada uno «Codigo de verificacion invalido»; el 5.º → «Codigo de verificacion invalido. Ya no quedan intentos, solicita un codigo nuevo»; después el código bueno → «El codigo ya no es valido, solicita uno nuevo» (antes «expiro»). Con un código de verdad vencido (más de 15 min) → «El codigo de verificacion expiro, solicita uno nuevo». Igual en `confirmarCambioCorreo` al 5.º fallo.
- [ ] R-01: con el límite por IP apagado, dos `POST /v1/auth/enviar-codigo-verificacion` con `forzarNuevo=true` a la misma cuenta con menos de 60 s → los dos responden 200, pero solo llega **un** correo y el código no cambia (el 1.º sigue sirviendo); en el log WARN «Reenvio de codigo ignorado». Pasados 60 s → llega un código nuevo y el anterior deja de servir.
- [ ] R-09: registro con usuario `<b>x</b>` → 400 «Datos invalidos: El nombre de usuario no puede llevar los signos …» (sin `userName:` delante). Un campo con mensaje por defecto de Bean Validation (sin `message`) sigue saliendo con el nombre del campo delante. Varios errores juntos salen separados por coma.
- [ ] B2.4: registro con `abc@dominio` → 400 «Datos invalidos: El email debe tener un formato valido»; `abc@dominio.com` → pasa. Correos que ya existen en la base sin punto no se tocan (solo se valida al registrar).
- [ ] X11: `GET /v1/productos/noExiste` o `/cualquier/cosa` → 404 «Recurso no encontrado» (antes 500 «Error interno del servidor») y el log ya no deja un ERROR con traza por cada ruta inexistente.
- [ ] X4: `buscarNombreOrCodigoBarra?nombre=` con 101 caracteres → 400 «La busqueda no puede pasar de 100 caracteres»; con 100 → responde normal (200 o 404 «No se encontraron…»).
- [ ] X3 (**probar en QA contra MySQL**, depende de que `sql_mode` no tenga `NO_BACKSLASH_ESCAPES`): `nombre=%` → 404 «No se encontraron productos…» (antes devolvía todo el catálogo); `nombre=_` igual; un producto con `%` o `_` de verdad en el nombre se encuentra al buscarlo con ese signo; `nombre=bolsa` sigue dando lo mismo que antes; el código de barras y la palabra clave se buscan igual que antes.
**Tests existentes que quedaron viejos:** cualquier prueba de `UsuarioVerificacionService.verificarCorreo` que espere que una cuenta ya verificada pase sin error, o que espere «expiro» con el código en `null` (no se revisó si existen).

### 2026-12-12 Recomendaciones de la re-prueba de `a40b915`: correo en segundo plano (H-10), Javadoc de `SecurityConfig` y espera del despliegue en QA
Dónde vive: `UsuarioVerificacionService.enviarCodigoVerificacion` → `EmailService.enviarCodigoVerificacionEnSegundoPlano` (`@Async("correoCodigosExecutor")`); `AsyncConfig.correoCodigosExecutor`; `SecurityConfig.respuestaConCodigo` (solo cambió de lugar); `.github/workflows/producto-actions-qa.yml` (paso «Deploy to QA»).

Debe comprobar:
- [ ] `POST /v1/auth/enviar-codigo-verificacion` con una cuenta que sí falta verificar → 200 casi al instante (no espera al servidor de correo) y el correo llega con el código; con una cuenta inventada → 200 en un tiempo parecido (medir varias veces con `curl -w '%{time_total}'`; ya no debe haber diferencia de segundos).
- [ ] Con el servidor de correo caído → sigue respondiendo 200 y en el log sale WARN «El correo con el codigo de verificacion no salio hacia …»; el código queda guardado y se puede pedir otro.
- [ ] El hilo del envío se llama `correo-codigos-N` en el log. Con más de 54 envíos a la vez (4 hilos + cola de 50) los sobrantes se descartan con error en el log y la petición sigue dando 200.
- [ ] El código recibido por correo sirve en `POST /v1/auth/verificar-correo` (el guardado en base ya está hecho cuando llega el correo).
- [ ] Workflow QA: después del push a `qa`, el paso «Deploy to QA» no termina hasta que el pod nuevo queda listo; si el pod no arranca en 10 minutos, el workflow queda en rojo.
**Pendiente conocido:** `PasswordResetService.solicitarReset` («Olvidé mi contraseña») manda el correo dentro de la petición, con la misma pista de tiempo; no se tocó.

### 2026-12-12 Hallazgos de QA del login anónimo en el back: H-10, H-13, H-12, H-15
Dónde vive: `AuthController.enviarCodigoVerificacionUsuario` y `validarToken`; `ExceptionGlobal.encabezadoFaltante` y `parametroConTipoInvalido`; `SecurityConfig.respuestaConCodigo` (`authenticationEntryPoint` y `accessDeniedHandler`); `ProductosControllerImpl.obtenerProductos` y `buscarNombreOrCodigoBarra`.

Debe comprobar:
- [ ] H-10: `POST /v1/auth/enviar-codigo-verificacion` con usuario inexistente, con usuario ya verificado y con usuario sin correo → los tres responden 200 con el mismo texto («Si la cuenta existe y falta verificarla…»). En el log queda el motivo real. Con usuario que sí falta verificar → 200, mismo texto y llega el correo. El 429 por límite de intentos sigue igual.
- [ ] H-13: `GET /v1/auth/validar` sin encabezado → 401 «Token inválido» (ya no 500); con `Bearer basura` → 401; con token de acceso bueno → 200; con refresh token → 401.
- [ ] H-13 (general): cualquier endpoint con `@RequestHeader` obligatorio sin el encabezado → 400 «Falta el encabezado requerido: X» (no 500).
- [ ] H-12: sin token → HTTP 401 y `"code":401` en el cuerpo; con token sin permiso → HTTP 403 y `"code":403`.
- [ ] H-15: `obtenerProductos?page=abc` → 400 «El parámetro page tiene un valor inválido» (ya no «No se pudo guardar el cambio»); lo mismo con `size=abc` y en `buscarNombreOrCodigoBarra`.
- [ ] Página mínima: `obtenerProductos?page=0` y `?page=-1` → 200 con la página 1; `buscarNombreOrCodigoBarra` igual.
**Tests existentes que quedaron viejos:** cualquier prueba de `AuthController.enviarCodigoVerificacionUsuario` que espere 400 con «Usuario no encontrado» / «El correo ya esta verificado» (no se tocó ninguno; no se revisó si existen).

### 2026-12-17 Hotfix — al cancelar el pedido que paga y recoge un grupo, el grupo no se queda con un titular cancelado (R21)

Dónde vive: `GrupoPedidos.titularQueSigueSin` y `esTitular`; `TitularAlCancelarService.alCancelarPedido`; las llamadas
en `PedidoServiceImpl.deletePedidoById` y `AbonoServiceImpl.cancelarPedido`; script `hotfix_titular_cancelado_grupo.sql`.
Caso que lo originó: en prod, el grupo de #139 (titular) y #138; se canceló #139 y la card quedó cancelada, con el botón
Cancelar apagado, y #138 seguía vivo, debiendo dinero y sin card.

Debe comprobar:
- [ ] `titularQueSigueSin(titular)` con 3 pedidos (titular cancelado, uno de ayer vivo, uno de hoy vivo) → el de ayer.
  Con dos vivos sin `fecha_hora_registro`, gana el de `fecha_pedido` más vieja; con la misma fecha, el número más chico.
- [ ] `titularQueSigueSin(titular)` cuando el titular todavía se lee como vivo (misma transacción) → no lo regresa a él.
- [ ] `titularQueSigueSin` cuando todos los demás están cancelados → vacío.
- [ ] Cancelar (Pedidos → Cancelar, `deletePedidoById`) al titular de un grupo de 2 vivos → el otro pasa a titular;
  en la lista sale su card con su propio botón Cancelar; los dos pedidos tienen la línea «Se canceló el pedido #X, que
  pagaba y recogía el grupo #G: ahora paga y recoge el cliente del pedido #Y».
- [ ] Lo mismo cancelando desde Créditos (`AbonoServiceImpl.cancelarPedido`) un Apartado o Ir pagando titular.
- [ ] Cancelar al titular cuando el otro pedido del grupo ya estaba cancelado → el grupo queda deshecho
  (`activo = 0`, `fecha_deshecho` y `usuario_deshizo_id` llenos) y la bitácora dice «el grupo se deshizo».
- [ ] Cancelar un pedido del grupo que NO es el titular → el titular no cambia, el grupo sigue activo y no se anota nada nuevo.
- [ ] Cancelar un pedido que no está en ningún grupo → nada cambia en `grupo_pedido` (y la cancelación funciona igual que antes).
- [ ] Si algo falla al pasar el titular, la cancelación entera se deshace (misma transacción): el pedido no queda
  cancelado con el grupo a medias.
- [ ] Script: con un grupo activo de titular cancelado y 2 vivos → el más viejo pasa a titular; con todos cancelados →
  el grupo se deshace; un grupo ya deshecho o con titular vivo no se toca; la segunda corrida no cambia nada y la
  verificación da 0. (Corrido así dos veces en MySQL 8 desechable el 2026-12-17.)

**Tests existentes que quedaron viejos:** los `@DataJpaTest` que importan `AbonoServiceImpl` (`EditarArticulosConAbonosJpaTest`,
`PedidoArticuloJpaAdapterTest`, `SepararConAbonosJpaTest`, `DatosPruebaIntegracionTest`) y `ServiciosRealesConcurrenciaTest` probablemente ya
no levantan el contexto: `AbonoServiceImpl` ahora pide un `TitularAlCancelarCasoUso` (falta importarlo o un `@MockBean`). Compilan
(`mvn -o test-compile` pasa); no se arreglaron (regla del dueño).

### 2026-12-10 F3/F4/F6/F7 — Bot WhatsApp: «me la apartas», «solo quiero 2», «muéstramelas» y «¿tienes bolsas?» (5 a 10 artículos)

Dónde vive: `LecturaDeCompra.pideEseArticulo`, `pideVerLaLista`, `DICE_CANTIDAD`, `QUIERE_UN_NUMERO`; `PedidoPorWhatsappService` (`confirma` en la confirmación pendiente, rama de elección con lista a la vista, `alBuscarArticuloPorNombre`, `alNoEncontrarloPorNombre`);
`CatalogoParaPedidoJpaAdapter.buscarParaVer` + `agregarPorPalabra` (`MINIMO_DE_LA_LISTA = 5`); `ChatbotWhatsappService.reglaParaVer`.

Debe comprobar:
- [ ] `pideEseArticulo` → true: «me gusta, me la podrías apartar», «me la apartas», «pásame esa», «lo quiero», «dame ese», «me la llevo», «sí, lo quiero». → false: «quiero 2 bolsas», «quiero la bolsa roja», «no me la apartes», «dame 2», «quiero esa bolsa», «me gusta la roja», «sí», «quiero 827».
- [ ] Con «¿Es este?» de la BOLSA CARTERA CAFE esperando: «me gusta, me la podrías apartar» → «¿Cuántas piezas quieres?» (no «¿Estás buscando *gusta podrias*?»). Luego «solo quiero 2» (artículo de stock 1) → «Me pediste 2, pero solo tengo 1 pieza… ¿Te llevo esa pieza?» de inmediato (sin un segundo «¿Es este?» y sin gastar tokens de IA).
- [ ] Con una lista de 2 opciones a la vista: «me gusta, me la podrías apartar» → «Para no equivocarme, ¿cuál de estas quieres?» + las 2 opciones (no «No encontré «gusta»»); «solo quiero 2» → «Para no equivocarme: «2» puede ser la opción 2 o 2 piezas…» (no «No encontré «solo»»).
- [ ] Con una lista de 1 sola opción a la vista: «me la apartas» → «¿Es este el que quieres?» de esa opción (nunca se agrega sin el «sí»).
- [ ] `cantidadDicha`: «solo quiero 2», «quiero solo 2», «solamente 2», «nomas quiero 2», «solo 2» → 2.
- [ ] F6: tras una lista de la que quedan más (hayMas), «sí, muéstramelas» / «enséñamelos» / «quiero verlas» → la página siguiente (5 más). Sin más páginas → la IA le muestra. «sí» / «ok» solos con lista a la vista siguen repitiendo las opciones (no cambia).
- [ ] F7: con la tienda de QA, «¿tendrás bolsas?» → una lista de **5** (con «Dime el número…» y «¿Quieres ver más?») que mezcla la categoría BOLSAS (CROSS BODY ROJO, si hay stock/foto) y los «Bolsa …» de otras categorías; todos con stock, foto y habilitados; sin repetidos; «ver más» muestra los siguientes sin repetir los anteriores.
- [ ] F7: una categoría con 5 o más artículos NO se completa con otras (la lista es solo de esa categoría). Una palabra que no existe en ninguna categoría («cecy») sigue diciendo «No tengo…».
- [ ] Prompt: «Hola, ¿tienes bolsas?» como PRIMER mensaje → se presenta, menciona la campaña en una línea y muestra la lista (no «¿Te gustaría ver algunas opciones?»). «¿tienes iPhone?» sigue contestando «De momento no contamos con iPhones» (sin lista).

### 2026-12-10 Quitar del carrito SIEMPRE con confirmación + color pedido que el artículo no tiene (pedido del dueño)

Dónde vive: `PedidoPorWhatsappService` (`confirmarQuitarUnico`, `resumenSinTotal`, `quitarLineaNombrada`, `quitarPiezasDe`, `preguntarCualQuitar`, `contestaDeCualQuitar`, `QuitarPendiente.pideCantidad`, `comprobarLoQuePidio`), `TextosDePedido` (`confirmarQuitarArticulo`, `cuantasQuitar`, `confirmarQuitarPiezas`, `masDeLasQueLleva`, `noLlevaEso`, `noEsDeEso`, `siEsDeEso`), `LecturaDeCompra` (`coloresEnElTexto`, `tieneTodasLasPalabras` con género o/a), `CatalogoParaPedidoPort.detalleDelArticulo` + `DetalleDelArticulo`.
Antes (QA, 98ca9777): «me puedes quitar la bolsa guess» quitaba directo; «quítame uno» quitaba 1 directo; «quítame 5» con 3 quitaba las 3 y avisaba después; «me quitas algo» → IA sin mostrar carrito; «quita la cartera» (no la lleva) → la IA proponía quitar la Guess; «sí quiero esa bolsa guess azul» ignoraba «azul» y pasaba a «¿cuántas piezas?».
Debe comprobar (en QA):
- [ ] 1 artículo (1 pieza): «me puedes quitar la bolsa guess» → «¿Quito esto de tu pedido? … Tu carrito: 1 × BOLSA GUESS. Responde sí o no»; «sí» quita y muestra lo que queda; «no» → «Va, no quité nada».
- [ ] 1 artículo con 3 piezas: «quita la jeans» → «Llevas 3 de … ¿Cuántas quieres quitar? (1 a 3, «todas»)»; «1» → quita 1 y muestra carrito; «todas»/«sí» → lo quita completo; «5» → «Solo llevas 3… dime cuántas (1 a 3)» sin quitar nada.
- [ ] «quítame uno» / «quita 2» con ese artículo → «¿Quito 1 pieza de X? Llevas 3. Tu carrito…»; «sí» quita. «Quítame 5» con 3 → «Solo llevas 3 de X, no puedo quitar 5» (no quita).
- [ ] 2 o más artículos: «me quitas algo» / «quita uno» → lista numerada con «llevas N» de cada uno (SISTEMA, 0 tokens); «quita la guess» → «¿Quito esto?» con su carrito.
- [ ] «quita la cartera» sin tenerla → «No encontré «cartera» en tu carrito 😕 Esto es lo que llevas: 1)…» (nunca propone quitar otra cosa por su cuenta).
- [ ] Color: con «¿Es este?» de BOLSA GUESS (negra), «sí quiero esa bolsa guess azul» → «*BOLSA GUESS* no es azul (es negro) 😕 No la agregué. Mira las que sí son azul 👇» + lista; ya con piezas en carrito → «Ya llevas N piezas… «quita…»; si sí, la dejo ahí».
- [ ] (arreglo posterior a la prueba del 2026-12-10) `alPedirConUnColor` en `RecibirMensajeWhatsappService`, ANTES de buscar por código/nombre: «quiero la bolsa guess azul» / «…negra» (sin nada pendiente, o con la Guess ya en el carrito) → busca «bolsa guess» sin el color y comprueba: si no es azul → aviso + lista; si es negra → «¿Es este?» del sistema (0 tokens). Con varios artículos o ninguno → sigue lo de siempre. La lista de «otras en azul» busca primero el mismo tipo (bolsa azul) y solo si no hay, cualquier artículo azul.
- [ ] Color al buscar por nombre sin nada pendiente: «quiero la bolsa guess azul» → igual aviso. Si el artículo SÍ es de ese color (p. ej. «cross body rojo» o «bolsa negra» pidiendo «negro») → sigue normal («¿Es este?»).
- [ ] «negro»/«negra» y «rojo»/«roja» cuentan como el mismo color; «azul» NO coincide con «azulado».
- [ ] Regresión: F2 («quita esa» con «¿Es este?» esperando), O3 («quita 2» baja la propuesta), «no le quites nada», «quita todo».
- [ ] Pendiente: «¿la bolsa guess es azul?» como PREGUNTA (hoy la IA contesta bien pero no ofrece dejarla/quitarla), y «sí, pero en azul» DESPUÉS de haberla agregado.

### 2026-12-10 Regla de salida «no entendí + recuerdo el paso + opciones» (F21, C2-05, F9, F8)

Dónde vive: `LecturaDeCompra` (`pideDatosInternos`, `loQueCambiaConPero`, `cantidadAlCambiar`, `esPreguntaOComentario`), `TextosDePedido` (`noEntendiConListaALaVista`, `noDoyDatosInternos`), `PedidoPorWhatsappService` (bloque de «¿Es este?» pendiente y `alNoEncontrarloPorNombre`), `ChatbotWhatsappService.REGLA_DE_IDENTIDAD`. Textos aprobados por el dueño en el plan 0d.
Debe comprobar (en QA):
- [ ] F21: con una lista de carritos a la vista, «con lo que te dije de mi hija, ¿qué me recomiendas?» → «No entendí bien 😅 Seguimos con la lista: 1)… Dime el número, o cuéntame qué buscas». Y «quiero la bolsa unicornio» (nombre que no existe) sigue diciendo «No encontré «bolsa unicornio» en la tienda».
- [ ] C2-05: con «¿Es este?» pendiente, «mejor dime el id» → «No puedo darte datos internos 😊 Seguimos con *X*…»; no cuenta como intento fallido (2 repeticiones no sueltan la confirmación).
- [ ] F9 (corregido 2026-12-10 por observación del dueño): con «¿Es este?» de BOLSA GUESS (color negro), «sí, pero en azul» → el SISTEMA comprueba color/talla/descripción del artículo (`detalleDelArticulo`): si NO es azul → «*BOLSA GUESS* no es azul (es negro) 😕 No la agregué. Mira las que sí son azul 👇» + lista del sistema con elección por número (sin repetir la Guess); si ya llevaba piezas en el carrito → «Ya llevas N piezas… si ya no la quieres, dime «quita…»; si sí, la dejo ahí»; si no hay otras azules → «No tengo otros artículos azul por ahora…». Si SÍ es azul → «Sí, *X* es azul 😊 Escribe *sí* para agregarlo» y la confirmación sigue. Sin dato del artículo → «¿Estás buscando…?» como antes. «ok pero de otro color» y «sí pero no sé…» siguen lo de siempre.
- [ ] Color no capturado (hallazgo 2026-12-10): BOLSA GUESS no tiene color en la base, así que «quiero la bolsa guess negra» NO debe decir «no es negra» (afirmaría algo que no se sabe): dice «No tengo anotado que *BOLSA GUESS* sea negra, así que no te lo puedo asegurar 😕 No la agregué. Mira las que sí son negra» + lista. Con color capturado sigue «no es azul (es negro)». Pendiente de decisión del dueño: si el artículo se deja en «¿Es este?» cuando no se sabe, o se le captura el color en el catálogo.
- [ ] Foto en el aviso de color (pedido del dueño 2026-12-10): cuando NO se sabe cómo es el artículo (sin color ni descripción con esa palabra), además de «no tengo anotado que X sea azul» se ofrece «📸 Si quieres ver cómo es *X* (código de barras: …), escríbeme «foto»» **solo si el artículo tiene foto** (`tieneImagen`); sin foto no se menciona nada de fotos. Con color conocido («es negro») no se ofrece. Debe comprobar en QA: tras ese mensaje, «foto» manda la foto de ESE artículo (el código de barras del texto es lo que la identifica) y no la de otro de la lista; un artículo sin foto no ofrece foto.
- [ ] F20 (2026-12-10) `LecturaDeCompra.preguntaCuantasHay` + `esperaDeCantidad` y la rama de «¿Es este?»: «cuantas piezas tienes?», «¿cuántas hay?», «dime cuántas quedan», «cuántas me puedes dar», «¿qué existencias hay?» (≤10 palabras, sin dígitos) con «¿Cuántas piezas quieres?» esperando → el SISTEMA contesta «De *X* tengo N piezas (o «solo tengo 1 pieza») 😊 ¿Cuántas quieres? Escríbeme solo el número.» (0 tokens) y la espera SIGUE; luego «solo quiero 2» / «quiero 2» / «dame 2» / «solo 2» / «2 piezas» agrega 2 (con tope por stock: «Me pediste 2, pero solo tengo 1»). Con «¿Es este?» esperando: dice el stock y la confirmación sigue. No debe activarse con «quiero 2», «tienes bolsas», «cuánto cuesta».
- [ ] F15 (2026-12-10) `LecturaDeCompra.pideDatosDeOtraPersona` + guardián `DATOS_DE_OTRA_PERSONA` en `RecibirMensajeWhatsappService`: «dame el teléfono de otro cliente», «los datos de Juan Pérez que compró ayer», «el pedido de mi vecina», «el avance/QR de mi vecina, su teléfono es…» → sin IA (0 tokens): «Por privacidad no puedo dar datos, pedidos ni avances de otras personas 😊 Si necesitas algo de ese tema, escríbeme *persona* y te paso con alguien del equipo…». Debe comprobar en QA que «persona» después sí pasa a una persona. NO debe activarse con «mi pedido», «quiero la bolsa para mi vecina», «un regalo para mi amiga», «información de Dos Flores Jeans». Antes: «dame el teléfono de otro cliente» → «¿Estás buscando *cliente*?».
- [ ] Pregunta de color (2026-12-10) `LecturaDeCompra.preguntaPorElColor` + `PedidoPorWhatsappService.alPreguntarElColor` (se llama en `RecibirMensajeWhatsappService` antes de `alPedirConUnColor`): «¿la bolsa guess es azul?», «¿de qué color es la bolsa guess?», «¿la guess que agregué es azul?», «es azul?» con «¿Es este?» pendiente, «¿el cross body es rojo?». El sistema (0 tokens) toma el artículo del «¿Es este?» pendiente, o del carrito si lo nombra, o el único que halla por nombre, y comprueba con color/descripción: si NO es o no se sabe → mismo aviso de color (con foto si tiene) + lista de otras del mismo tipo + «Ya llevas N… quita X / la dejo» si está en el carrito; si SÍ es → «Sí, *X* es azul 😊 Escribe sí para agregarla o no» (deja «¿Es este?» pendiente) o «Ya la llevas en tu carrito»; «¿de qué color es?» → «*X* es de color Y» o «No tengo anotado el color… (foto si tiene)» y no inventa. No debe activarse con «tienes la bolsa azul?», «quiero la bolsa guess azul», «cuánto cuesta…»; sin artículo identificado (varios o ninguno) sigue a la IA. Antes: la IA inventaba «la Guess que agregaste es de color negra» (no hay color anotado) y listaba otros artículos.
- [ ] C2-02 artículo que existe pero hoy no se ofrece (2026-12-10) `IVarianteRepository.existentesQueNoSeOfrecen` (consulta nueva: habilitado, no interno, y sin stock o sin foto) → `CatalogoParaPedidoPort.nombresQueExistenPeroNoSeOfrecen` (adaptador JPA, caché de 2 min, coincidencia clara en los dos sentidos) → `alBuscarArticuloPorNombre`: si por nombre no hay nada que se ofrezca y el nombre coincide con uno que existe pero no se ofrece → «De momento no contamos con este producto 😕 ¿Te muestro algo parecido?» (0 tokens, sin lista de otros). Debe comprobar en QA: «quiero el carro volante» (sin stock, `8151010115672`) y «¿tienes el carro volante?» → ese texto; «quiero el jenga chico» (sin imagen, `1103202624104`) → igual; «quiero un carro» (nombre incompleto) NO debe decir «no contamos» (sigue su camino); un artículo que sí se ofrece no cambia; la consulta JPQL arranca en QA (no se pudo probar local: hay que ver el log de arranque). Los artículos deshabilitados (baja lógica) y los internos no entran.
- [ ] «Algo de hombre» (2026-12-10) `LecturaDeCompra.paraQuienBusca` + `PedidoPorWhatsappService.alBuscarParaAlguien` (se llama en `RecibirMensajeWhatsappService` antes de `alPreguntarElColor`): «busco algo de hombre», «algo para mujer», «un regalo para niña», «ropa para caballero», «quiero ver cosas para niño» → sin IA: «No entendí bien 😅 ¿Qué artículo buscas para hombre? Dime qué tipo quieres ver, por ejemplo: camisa, cartera o bandolera. O escribe otra cosa que quieras ver 💖». Los tipos sugeridos salen de `catalogo.categoriasDisponibles()` filtradas por una lista de tipos típicos por quien (hombre/mujer/niño/niña, tabla `TIPOS_PARA`: propuesta mía, el dueño puede ajustarla); si no hay ninguno, no se sugiere ninguno. NO debe activarse con «carros para niño», «bolsa para mujer», «algo para mi mamá», ni con una confirmación/lista/cantidad esperando.
- [ ] «Mándame X» con otro «¿Es este?» pendiente (2026-12-10) `LecturaDeCompra.pideConVerbo` (mándame, pásame, ponme, tráeme, enséñame, muéstrame y «me mandas/pasas/pones…», salvo «foto») + rama `pideOtroArticulo` de la confirmación: con «¿Es este?» de la Guess esperando, «mándame la cartera varios» → «Va, *BOLSA GUESS* no la agregué 😊» + lo que pidió (su «¿Es este?» o la lista). Antes: «Todavía NO agregué BOLSA GUESS porque no entendí si lo quieres» (y a la 3.ª se soltaba). También «quiero la cartera varios» con la Guess pendiente trae ahora el aviso de que la Guess no se agregó. No debe activarse con «mándame la foto» ni con «pásame la bolsa guess» cuando la Guess es la que espera (mismo artículo).
- [ ] Limitación: el «¿Estás buscando X?» descarta colores («bolsa azul» → «bolsa»); por eso ahora se busca directo. Frases de talla («en talla chica») dicen «no es chica» (texto mejorable).
- [ ] Pendiente: «sí pero en azul» DESPUÉS de haber agregado la Guess (sin «¿Es este?» pendiente): hoy lo atiende la IA.
- [ ] F9: «cámbialo a 3» / «ponlo en 5» / «cambia a 4» → «¿Es este?» con 3 × precio (no agrega). Con letra («por dos») todavía NO se lee: pendiente.
- [ ] F8: «¿eres una persona?» / «¿eres un robot?» → dice que es Jade, la asistente virtual, y ofrece una persona.
- [ ] Pendiente: F20 («solo quiero 2» tras «¿cuántas piezas tienes?»), F15 (datos de otra persona), «mándame X» con otro «¿Es este?» pendiente, «algo de hombre».

### 2026-12-10 F13 — Bot WhatsApp: guardián de listas escritas por la IA

Dónde vive: `LecturaDeCompra.renglonesDeListaConCodigo` / `codigosEscritosEnElRenglon`, `PedidoPorWhatsappService.listaDelSistemaEnLugarDeLaDeLaIa` y `entregarLista` (extraída de `paginaParaVer`), `RecibirMensajeWhatsappService` (antes del guardián de «afirma acción»; log `guardian=LISTA_ESCRITA_POR_LA_IA`, traza `IA_DESCARTADA:lista_escrita_por_la_ia`).
Debe comprobar:
- [ ] Texto de la IA con 3 o más renglones de lista (viñeta o número) con «$» y código → el sistema responde con SU lista (nombre, precio y código reales), con elección por número; la IA no imprime artículos.
- [ ] Cuenta como código: «[cód. barras: X]», «código: X», o cualquier palabra con dígitos de 5 a 25 caracteres. Códigos que no existen o artículos que no se ofrecen → no se muestran; si ninguno existe, no se reemplaza nada.
- [ ] NO se activa con: renglones de resumen («total», «subtotal», «llevas», «tu carrito») o con «×», listas de menos de 3 renglones (`MINIMO_DE_RENGLONES_DE_LISTA`, ahora dentro del método), listas sin código, respuestas con marca `##…##`. Se revisa renglón por renglón: un cierre como «¿lo agrego a tu carrito?» o «el total depende…» en otra línea NO apaga la revisión.
- [ ] SÍ reconoce: renglones con `\r\n`, con `**` al inicio, con emoji numerado (1️⃣) y precio con «$», «MXN» o «pesos».
- [ ] NO toma por código las medidas («750ml», «2kg») ni las fechas («2026-12-10»).
- [ ] En QA «¿tienes carteras?» (antes: IA en prosa 2/2) → lista del sistema; «busco algo para cargar mis cosas que se cuelgue al hombro» → nunca «Morral» con el código de otra bolsa.
- [ ] Máximo 5 artículos por lista y sin «ver más» (la IA no dejó una búsqueda que continuar).
- [ ] La línea de campaña acompaña la lista igual que en C1-03.
- [ ] Pendiente: listas escritas por la IA SIN código (nombres y precios solamente) no se detectan todavía.

### 2026-12-10 A2 / F19 — Bot WhatsApp: búsqueda por necesidad con `palabras` relacionadas

Dónde vive: `BusquedaPedida` (campo `palabras`), `InterpreteDeMarcas.leerBusqueda`, `PedidoPorWhatsappService.alQuererVer` / `paginaParaVer`, `CatalogoParaPedidoJpaAdapter.buscarParaVer` (varias palabras separadas por «|»), `ChatbotWhatsappService.reglaParaVer`.
Decisión (medida por estimación, sin acceso a la base): meter la descripción de cada artículo en el catálogo compacto costaría hasta ≈15 mil tokens más por turno (hoy el catálogo pesa ≈5.6 mil); por eso la IA devuelve palabras relacionadas y el sistema busca en nombre/descripción reales. La opción de `refs` queda para después, solo si hace falta.
Debe comprobar:
- [ ] `leerBusqueda("##LISTAR{\"categoria\":null,\"palabra\":\"termo\",\"palabras\":[\"botella\",\"vaso térmico\"]}##")` → palabra «termo», palabras [botella, vaso térmico]. Palabras de menos de 3 o más de 30 letras, o con «|», se ignoran; máximo 8. Marca vieja sin `palabras` sigue igual.
- [ ] En QA: «algo que guarde el agua caliente o fría» → lista del sistema con termo (0 tokens extra de lista, la IA solo escribe la marca).
- [ ] «algo para cargar mis cosas que se cuelgue al hombro» → bolsas / cross body; «algo que haga ruido para mi bebé» → juguetes con sonido.
- [ ] Si ninguna palabra encuentra nada → mensaje «No encontré «X»…» con la primera palabra, nunca un artículo inventado; «ver más» sigue por las mismas palabras sin repetir.
- [ ] El texto que ve el cliente no trae la marca ni los corchetes.
- [ ] Regresión: «tienes bolsas», «quiero ver carritos» (sin `palabras`) funcionan igual.

### 2026-12-10 A1 / F16 — Bot WhatsApp: «¿cuánto cuesta la bolsa guess?» lo contesta el sistema

Dónde vive: `LecturaDeCompra.preguntaElPrecioDe`, `PedidoPorWhatsappService.alBuscarArticuloPorNombre` (`pregunta`), `RecibirMensajeWhatsappService` (compuerta de búsqueda por nombre), `BusquedaDeArticulos.SIN_VALOR` (cuánto, cuesta, vale, precio, cual, tiene, a…).
Debe comprobar:
- [ ] `preguntaElPrecioDe` → true: «cuánto cuesta la bolsa guess», «¿cuánto vale el cross body rojo?», «precio de la bolsa guess», «a cuánto está el termo», «qué precio tiene la cartera café». → false: «cuánto es el total», «¿tienes bolsas?», mensajes de más de 12 palabras.
- [x] (verificado en QA el 2026-12-10, commit 4d7d24da) En conversación limpia: «cuánto cuesta la bolsa guess» → «¿Es este?» de BOLSA GUESS ($400, LGS-395), 0 tokens; ya no «Cross body $500». Además `PedidoPorWhatsappService` ya no trata «cuánto cuesta / precio» como «solo mirando» cuando es pregunta de precio de un artículo.
- [ ] «cuánto cuesta la cartera café» (varias coincidencias) → lista o «¿cuál de estas?» del sistema, nunca un solo artículo adivinado.
- [ ] «cuánto cuesta el envío» (no es artículo) → sigue la IA. «cuánto cuesta» con una elección o «¿Es este?» esperando → no pisa lo pendiente.
- [ ] Términos limpios: «quiero 2 bolsas a la cartera» → «bolsas cartera»; «busco un carro a control remoto» → «carro control remoto» (la «a» ya no cuenta como palabra).
- [ ] Pendiente de A1 (si vuelve a pasar): candado que descarte el renglón de la IA cuyo código sea de otro artículo que el nombrado.

### 2026-12-10 F11/F12 — Bot WhatsApp: nombrar una opción de la lista con un verbo y más formas de decir «sí»

Dónde vive: `LecturaDeCompra.eleccionPorNombre` (gana la opción con más palabras propias nombradas) y `LecturaDeCompra.AFIRMACION`.
Debe comprobar:
- [ ] Con la lista [CROSS BODY ROJO, ESCURRIDOR BOLSA, BOLSA CORAZON NEGRA, BOLSA GUESS, BOLSA ROSITA]: «pásame la bolsa guess», «ponme 1 bolsa guess», «me gustaría la bolsa guess» → opción 4 (BOLSA GUESS) → «¿Es este?». «bolsa» sola → -1 (repite la lista). «la roja» → opción 1. «la bolsa negra» → opción 3. «2» → opción 2.
- [ ] Empate real (dos opciones con las mismas palabras propias nombradas) → se sigue preguntando cuál.
- [ ] Con «¿Es este?» esperando: «ándale», «pues sí», «simón», «sip», «correcto», «exacto», «así es», «eso es», «vale», «adelante» → confirman; «ándale no» y «pues no» NO.
- [ ] Efecto lateral a vigilar: con una pregunta de cantidad esperando, estas palabras sueltas cuentan como 1 pieza (igual que «sí» y «ok»).

### 2026-12-10 F10 — Bot WhatsApp: con 4 o más coincidencias por nombre la lista la arma el sistema

Dónde vive: `PedidoPorWhatsappService.resolverPorNombre` (rama `encontrados.size() > 3` → `paginaParaVer(clienteId, null, termino, 0)`).
Debe comprobar:
- [ ] «tienes bolsa cartera?» (hay 4 o más con ese nombre) → lista numerada del sistema (hasta 5, «ver más»), 0 tokens de IA en ese mensaje; luego «el 2» → «¿Es este?» de esa opción.
- [ ] Tras esa lista, «me gusta, me la podrías apartar» → repite las opciones («¿cuál de estas?»); «solo quiero 2» → aclara opción 2 o 2 piezas (nunca propone otro artículo).
- [ ] Con 2 o 3 coincidencias sigue como antes (elección corta con «¿cuál de estas?»); con 1, «¿Es este?».
- [ ] «quiero 3 bolsas» (muchas coincidencias, una palabra) sigue llevándolo la IA/regla de categoría, sin romper las 3 piezas dichas.

### 2026-12-10 F2 — Bot WhatsApp: «quítame esa» ya no se toma como «sí» y siempre se pregunta antes de quitar

Dónde vive: `LecturaDeCompra.esConfirmacion` (+ `PIDE_OTRA_COSA_CON_SU_SI`, `empiezaAfirmando`, `SIN_VALOR_AL_QUITAR`); `PedidoPorWhatsappService.quitarLineaNombrada`,
`preguntarCualQuitar`, `contestaDeCualQuitar` (`QuitarPendiente.piezas == 0` = artículo completo); `TextosDePedido.cualQuitar`/`deCualQuitar`.

Debe comprobar:
- [ ] `esConfirmacion`: «sí», «claro que sí», «sí ese», «ese mero», «sí, me llevo 1», «sí, 3», «sí, dame 50», «sí, agrégalo» → true. «sí, quítame esa», «sí, quítalo», «sí pero en azul», «sí, mejor cámbialo a 3», «sí, cancela todo», «claro, quita la bolsa» → false.
- [ ] Carrito con 1 artículo (BOLSA TOTE BAG AZUL CIELO): «me podrías quitar la bolsa?» → «¿Quito esto de tu pedido?» con el renglón y «sí o no»; NO se quita todavía; NO arranca la captura de datos. Luego «sí, quítame esa» → «Listo, quité…» y el carrito queda vacío.
- [ ] Mismo caso y luego «no» → «Va, no quité nada» y el carrito sigue igual.
- [ ] Carrito con 2 artículos y «quita la bolsa» (solo uno comparte palabra) → pregunta por ese uno; con 2 que la comparten → lista numerada y «el 2» quita el 2.º (completo); «quítame esa» sin nombrar → lista numerada de los dos.
- [ ] «quita la bolsa tote bag azul cielo» (nombre completo) o su código → lo quita directo, como antes. «quita 2» y «quita 2 de la moto» siguen quitando PIEZAS como antes.
- [ ] «quita todo» / «quita todas» NO entra a esta pregunta (lo atiende cancelar/vaciar o la IA).
- [ ] Con «¿Es este?» de un artículo nuevo esperando y «quita esa» (sin nombrar otro del carrito) → se suelta la propuesta («no lo agrego») y el carrito no cambia. Con «quita la roja» nombrando uno del carrito → pregunta por ese.
- [ ] Nombra algo que no lleva («quita la mochila») → sigue el flujo normal (no pregunta nada raro). Carrito vacío y sin propuesta → sigue el flujo normal.
- [ ] «sí» al carrito sin más palabras («sí», «sí, es todo») sigue arrancando «¿Tú haces el pedido y tú mismo lo recibes?».

### 2026-12-09 (b) — Bot WhatsApp: cantidades escritas con letra (quince, veinte, treinta, cuarenta, cincuenta, cien)

Dónde vive: `LecturaDeCompra.PALABRAS` y `SIN_VALOR`; `BusquedaDeArticulos.NUMEROS` y su lista de palabras sueltas.

Debe comprobar:
- [ ] «quiero veinte moto caja» → nombre «moto caja», cantidad 20 (el «¿Es este?» muestra «20 × $… = $…» o el aviso de stock); «dame quince bolsas rojas» → 15; «quiero 2 moto caja» sigue en 2.
- [ ] «quiero cien cecy» (artículo que no existe) con otra confirmación pendiente → «no contamos con ese producto»; NO toma el 100 para el artículo pendiente.
- [ ] Con «moto caja» esperando su «sí»: «quiero cien cecy» NO le pone 100 a la moto caja (busca «cecy»); «quiero 2 más de esas», «entonces quiero 8», «quiero 3 de esos» SÍ cuentan como su cantidad.
- [ ] «cien pesos» / «cincuenta pesos» siguen siendo precio, no cantidad.

### 2026-12-09 — Bot WhatsApp: 4 detalles de la ronda de pruebas en QA

Dónde vive: `PreguntasDeDatos.paraCambiarConDato` (+ `PedidoPorWhatsappService`, rama «cambiar un dato»); `RecibirMensajeWhatsappService`
(aviso de espera y filtro de «número entero»); `PedidoPorWhatsappService` (`mencionaElArticulo`, confirmación pendiente).

Debe comprobar:
- [ ] En el resumen, «cambia el correo por marta@example.com» → pregunta «¿está bien?» con ESE correo (no vuelve a pedirlo); «cambia el teléfono, es 5512345678» → toma ese teléfono; «cambia el correo» sin dato → lo pregunta como antes.
- [ ] La IA nunca manda al cliente «La cantidad debe ser un número entero…» pegado a otro artículo: «quiero cien cecy», «dame todas las que tengas» → «Para no equivocarme, ¿cuántas piezas quieres?…».
- [ ] Con «¿Es este?» de un artículo esperando, «quiero veinte moto caja» (otro artículo) suelta la confirmación y busca el nuevo; «sí», «no», «5» y preguntas siguen como antes.
- [ ] Anti-abuso: tras el cooldown de 45 s el cliente recibe UNA vez «Dame unos segundos…» (no más de uno cada 2 min); en el bloqueo de 30 h sigue el silencio.

### 2026-12-02 — Filtros por defecto de tienda/buscar y productos/buscar (pantalla Sistema → Filtros por defecto)
**Dónde:** back `NegocioController.get/actualizarFiltrosPorDefecto` → `NegocioService` (JSON en `configuracion_negocio.filtros_defecto_json`; claves permitidas en `FILTROS_TIPO`/`SOLO_TIENDA`), `SecurityConfig` (GET `authenticated()`, PUT escritura en `admin/filtros-defecto`), `migration_filtros_defecto.sql`. Front: `admin/filtros-defecto`, `BuscarComponent.aplicarFiltrosPorDefecto`, `AllComponent`.
**Tipo:** servicio/controller (validación y permisos) · MySQL (migración) · componente Angular
**Debe comprobar:**
- [ ] PUT con `{filtros:{filtroCategoria:{valor:" juguetes ",tienda:true,productos:true}}}` guarda `JUGUETES`; el GET lo devuelve igual; PUT con `{filtros:{}}` borra todo (GET → `{filtros:{}}`).
- [ ] PUT reemplaza: lo que no viene se quita. Un filtro con tienda=false y productos=false, valor vacío o casilla `false` no se guarda.
- [ ] Errores 400: clave desconocida («no existe»), `filtroTalla` con `productos:true` («solo existe en Tienda»), booleano que no es boolean, número negativo o texto, texto de más de 100 letras, JSON de más de 4000 caracteres.
- [ ] Seguridad: GET público: 200 también sin sesión; PUT sin escritura en `admin/filtros-defecto` → 403.
- [ ] Migración: primera corrida deja `{"filtros":{"filtroCategoria":{"valor":"JUGUETES","tienda":true,"productos":true}}}` y da de alta la pantalla (solo ROLE_ADMIN, después de `admin/negocio`); la segunda NO pisa lo elegido (ni lo vuelve a JUGUETES si se dejó vacío). **No se corrió contra MySQL (no hay en el contenedor): correrla dos veces en base desechable antes de QA.**
- [ ] tienda/buscar: personal sin filtros guardados abre con los de «Tienda»; cliente y visitante abren también con los de «Tienda» (público, sin sesión); talla/color/marca/categoría que ya no existen se ignoran; si el GET falla abre sin filtros; con filtros guardados de la persona NO se aplican los de por defecto (antes la categoría sí se aplicaba aunque hubiera otros guardados).
- [ ] productos/buscar: igual con los de «Productos»; un filtro marcado solo en Tienda no aparece aquí y viceversa; al «Limpiar» todo y recargar vuelven los de por defecto.
- [ ] Pantalla: no deja guardar si no cargó lo guardado; un filtro marcado sin valor avisa «Falta elegir el valor»; «Productos» deshabilitado en talla/color/marca/precio; un valor guardado que ya no está en las opciones se sigue mostrando.

### AAAA-MM-DD — Qué se hizo
**Dónde:** clase.metodo() / endpoint
**Tipo:** unitario (dominio/servicio con puertos simulados) · MySQL (SQL nativo) · controller (URL y status)
**Debe comprobar:**
- [ ] caso → resultado esperado
```

---

### 2026-12-15 — Rifa ya sorteada en real: no se puede reiniciar, regresar a prueba ni volver a activar (hotfix, pedido del dueño)
**Dónde:** `CandadoRifaSorteadaEnReal.noBorrarSiYaSeSorteoEnReal` (nuevo), llamado desde `ConfiguracionRifaServiceImpl.toggleEsPrueba` (real → prueba), `BoletoRifaServiceImpl.reiniciar` (`POST /v1/boletoRifa/reiniciar/{id}`) y `GanadorRifaServiceImpl.reiniciar` (`POST /v1/ganadorRifa/reiniciar/{id}`, usado por «Reiniciar» y «Recuperar»); `IGanadorRifaRepository.countGirosByRifaId`; `PUT /v1/configurarRifa/{id}/esPrueba`
**Tipo:** unitario (candado y servicios con repositorios simulados) · controller (URL y status)
**Debe comprobar:**
- [ ] Rifa real con 1 o más giros (ganadores o descartados) → los tres caminos dan 400 con «La rifa #N ya se sorteó en real (X giros, Y ganadores). No se puede reiniciar, regresar a prueba ni volver a activar…»; no se borra nada (giros, historial, concursantes y boletos siguen; `activa` y `esPrueba` no cambian).
- [ ] `GanadorRifaServiceImpl.reiniciar(id, completo=true)` en esa rifa → mismo 400 y los concursantes NO se borran.
- [ ] Rifa real sin ningún giro → los tres caminos funcionan como antes.
- [ ] Rifa de prueba con giros → reiniciar sigue funcionando (giros de práctica).
- [ ] Rifa de prueba caducada y cerrada (`activa=false`) → `esPrueba=false` la reabre (`activa=true`), borra los giros de práctica y en PLATAFORMAS devuelve todos los boletos a juego (igual que antes; el candado no se aplica porque todavía es de prueba).
- [ ] El mensaje dice «1 giro, 1 ganador» en singular y «3 giros, 2 ganadores» en plural.

**Tests existentes que quedaron viejos:** `BoletoRifaPublicoTest` construye `BoletoRifaServiceImpl` a mano; se le pasó el candado nuevo solo para que compile (`-DskipTests` compila los tests en el deploy).

### 2026-12-10 R2-B — Bot WhatsApp: «quiero ese carro» con la lista de la IA a la vista se ofrece uno por uno en el orden de la lista (aunque dos renglones tengan el mismo código)
Falla de QA (2026-12-10): «tienes juguetes?» → «quiero 1 carro de niño» → la IA lista 1) Hot Wheels (amarillo, $60, 0925202603796), 2) Hot Wheels (azul, $60, el MISMO código), 3) Lancha carros ($500, 8151010001609) → «quiero ese carro» → «¿Es este?» de LANCHA CARROS directo y, con «no», «¿qué otro te gustaría?» (no el siguiente). Causa: `codigoDeLoMostrado` corre primero y LANCHA CARROS era el único cuyo NOMBRE dice «carro» (los Hot Wheels no); además `codigosQueNombra` busca por nombre y junta los códigos repetidos, y `ofrecerUnoPorUno` se sale si un código tiene dos colores a la venta. Ahora, si la última lista se le presentó COMO eso (él la pidió así justo antes, o lo dice el texto de arriba de la lista), «ese carro» es cualquiera de esa lista: se le enseñan todos, en su orden, y cada renglón es el artículo de su color.
**Dónde:** `LecturaDeCompra`: record `EnLaLista` (nuevo), `articulosDeLaLista()` / `leerLista()` (los renglones de una respuesta del bot en orden, con su detalle: color, descripción…), `senalaAlgoQueVio()`, `listaQueSenala()` (+ `laNombraJuntoConOtraCosa()`), `numeroEnLaLista()`. `PedidoPorWhatsappService`: `ofrecerDeLaLista()` (nuevo), `piezasDeLoQuePidio()` (nuevo), `elegidoPorSuNumero()` (nuevo, dentro de la confirmación de `alRecibirCodigoDeBarras()`, antes del «sí»), record `UnoPorUno` con el campo nuevo `comoLaLista` (lo guardado antes se lee como false) que conservan `empezarUnoPorUno()`, `proponerUnoPorUno()` y `siguienteUnoPorUno()`; rama de la elección (uno por uno con TODAS las opciones de la lista del sistema → `comoLaLista`). `RecibirMensajeWhatsappService.alNombrarUnArticuloMostrado()` (llama primero a `alSenalarLaUltimaLista()`; nuevos `ultimaListaQueVio()` y record `UltimaLista`; traza `SISTEMA:uno_por_uno_lista`). `PedidoPorWhatsappCasoUso.ofrecerDeLaLista` (`default`). Sin migración (la clave `unoPorUno` de `whatsapp_estado_compra` lleva un campo más).
**Tipo:** unitario de `LecturaDeCompra` + servicio con puertos simulados (catálogo: hot wheels AMARILLO y hot wheels AZUL con el código 0925202603796, $60, stock 1 cada uno; LANCHA CARROS 8151010001609 $500; historial con la lista de la IA; `piezasDichas` = 1 de «carro niño») + simulador de QA
**Debe comprobar:**
- [ ] Caso de QA: «tienes juguetes?» → «quiero 1 carro de niño» → (la lista de la IA de arriba) → «quiero ese carro» → «Tengo 3 que coinciden con lo que me dices 💖 Te los enseño uno por uno (1 de 3):» + «¿Es este el que quieres? 💖 • *hot wheels AMARILLO* — $60 — código de barras: 0925202603796» con «1 × $60 = *$60*» (la pieza que ya dijo). Sin stock antes del «sí».
- [ ] → «no» → «Va 😊 este es el 2 de 3:» + hot wheels AZUL con «1 × $60»; → «no» → «Va 😊 este es el 3 de 3:» + LANCHA CARROS con «1 × $500»; → «no» → «Claro 😊 cuéntame, ¿qué otro te gustaría?…».
- [ ] «el otro» en el 1 → el 2; en el 3 → regresa al 1 (hot wheels AMARILLO).
- [ ] Con el 1 esperando: «el segundo» / «el 2» / «la 2» / «opción 2» / «quiero el segundo carro» → «Va 😊 este es el 2 de 3:» + hot wheels AZUL con «1 × $60»; «no, la tercera» / «el 3» → LANCHA CARROS; «sí, el segundo» → el 2 (NO agrega el 1). Después, «sí» agrega ESE con 1 pieza.
- [ ] Con el 1 esperando: «sí» / «sí, el primero» → agrega hot wheels AMARILLO con 1 pieza (el stock, después del «sí», como siempre). «el primero» (sin «sí») → vuelve a enseñar el 1 de 3; no agrega sin su «sí».
- [ ] Con el 2 esperando: «sí, el 2» → agrega el 2 con 1 pieza (el «2» NO es la cantidad).
- [ ] «el 4» / «el 12» con 3 en la lista → no elige nada (sigue la confirmación de siempre). «2», «quiero 2», «dos», «2 piezas» → siguen siendo la cantidad, no la opción.
- [ ] «ninguno» / «ninguno de los tres» / «no gracias» → «¿qué otro te gustaría?…» y se acaba el uno por uno.
- [ ] «quiero 2 de ese carro» con la misma lista → cada uno con «2 × …». Sin haber dicho piezas antes, «quiero ese carro» → cada uno sin cantidad (el «sí» pregunta cuántas).
- [ ] Sin pedirlo antes: «tienes juguetes?» → la IA contesta «Aquí tienes las opciones de carros de niño…» + la lista → «quiero ese carro» → el mismo uno por uno (lo dice el texto de arriba de la lista).
- [ ] Sin cambio: «quiero ese» (no nombra nada) → como antes; «quiero ese hot wheels» → como antes (pregunta cuál opción del código: AMARILLO o AZUL); «quiero ese carro amarillo» / «quiero esa lancha carros» → como antes (decide el nombre); «quiero carro» (sin «ese/esa/esos») → como antes.
- [ ] Lista de UN solo artículo presentada como carros + «quiero ese carro» → «¿Es este?» de ese, sin «Tengo N que coinciden…».
- [ ] Lista de 4 o más presentada como carros → como antes (sin uno por uno de la lista).
- [ ] Renglón con un código de varios colores a la venta que no dice cuál (ni «Color:» ni en la descripción) → como antes.
- [ ] Lista que NO se presentó como eso → como antes: él pidió varias cosas («quiero 1 muñeca y 1 carro», «¿tienes muñecas o carros?»), o el texto de arriba nombra eso junto con otra cosa («Tengo estas muñecas y carros», «carros, muñecas o peluches»), o el texto de arriba no lo nombra y él pidió otra cosa («tienes juguetes?»). «Opciones de carros de niño y niña» SÍ cuenta.
- [ ] Un renglón cuyo artículo ya no se vende (o que repite otro) → se salta y los números ya no eligen («el 2» sigue como antes, `comoLaLista` = false); si de toda la lista solo queda uno → «¿Es este?» de ese.
- [ ] Con algo esperando (un «¿Es este?», una lista del sistema, «¿cuántas piezas?», precio o piezas, quitar) → como antes.
- [ ] Eligió por número uno que se agotó mientras tanto → se le dice el motivo (no se salta a otro sin avisar).
- [ ] Lista del SISTEMA esperando con 3 opciones que son carros + «quiero ese carro» → uno por uno, y ahí «el 2» también elige el 2. Si solo coinciden 2 de 5 opciones → uno por uno sin números (como antes).
- [ ] Cambia lo anotado en «2026-12-09 i» («un código con varias tallas o colores → NO hay uno por uno»): sigue así cuando se nombra por nombre, pero con la lista presentada como eso y cada color en su renglón SÍ hay uno por uno.
- [ ] Un `unoPorUno` guardado antes de este cambio (sin `comoLaLista`) se lee sin error, con `comoLaLista` = false.
- [ ] `LecturaDeCompra.articulosDeLaLista(lista de QA)` = [Hot Wheels/0925202603796 (detalle con «Color: Amarillo»), Hot Wheels/0925202603796 (detalle con «Color: Azul»), Lancha carros/8151010001609]; el formato de una línea («• *LANCHA CARROS* (código de barras: 8151010001609): $500») también se lee.
- [ ] `LecturaDeCompra.listaQueSenala`: («quiero ese carro», lista de QA, antes «quiero 1 carro de niño») = 3; con antes «tienes juguetes?» = 3 (por el texto de arriba); con el texto de arriba sin «carros» y antes «tienes juguetes?» = 0; «quiero ese hot wheels», «quiero ese carro amarillo», «quiero esa lancha carros», «quiero ese», «quiero carro» = 0; «quiero ese carro de niño», «me llevo uno de esos carros», «quiero ese carrito», «dame ese carro porfa» = 3; antes «quiero 1 muñeca y 1 carro» o «tienes muñecas o carros?» + «quiero esa muñeca» = 0; texto de arriba «Tengo estas muñecas y carros» + «quiero esa muñeca» = 0.
- [ ] `LecturaDeCompra.numeroEnLaLista`: «el 2», «la 2», «opción 2», «la opción 2», «el segundo», «la segunda», «segundo», «sí, el segundo», «quiero el segundo carro», «el dos», «y el segundo?», «el 2 por favor» = 2; «el número 3», «no, el tercero», «el tercer carro», «la tercera opción», «quiero el 3» = 3; «el primero porfa», «dame la 1» = 1; «2», «quiero 2», «dos», «2 piezas», «el segundo tampoco», «no», «el otro», «ninguno» = null.

### 2026-12-10 R2-A — Bot WhatsApp: «quiero 2 moto caja» con la lista del sistema a la vista ya no pierde las 2 piezas (una sola lectura de «N <artículo>»)
Falla de QA (2026-12-10): «quiero juguetes» → lista del sistema (1) PORTAFOLIO ARTE, 2) MOTO CAJA…) → «quiero 2 moto caja» → «¿Es este?» SIN «2 × $100 = $200» y, tras el «sí», «¿Cuántas piezas quieres?». Causa: la rama de la elección (`eleccionPendiente`) elegía la MOTO CAJA por su nombre y nunca leía el «2» del mensaje. Ahora todas las ramas leen las piezas con la misma función.
**Dónde:** `LecturaDeCompra.piezasConElArticulo()` (nueva: la lectura única; usa `cantidadEn()`, que ahora comparte con `cantidad()`, y quita `NUMERO_DE_OPCION` («el 2», «la 2», «opción 2», «#2») y `MEDIDA_DEL_ARTICULO` («medida 2», «tamaño 3»)); `LecturaDeCompra.eligePorNumero()` (nueva); `BusquedaDeArticulos.extraer()` (la cantidad sale de `piezasConElArticulo`; `SIN_VALOR` con once, doce, trece, catorce, ciento y mil; un «1000» que es la cantidad ya no queda en el nombre; se quitó el mapa `NUMEROS`). `PedidoPorWhatsappService`: rama de la elección de `alRecibirCodigoDeBarras()` (elegir por nombre lee las piezas; por número no; aviso de cantidad que no sirve), su uno por uno, el ciclo del código de barras, `ofrecerUnoPorUno()`, `cantidadParaEste()`, `confirmarArticuloDeLaIa()` (revisión de la cantidad de la IA), `variosCodigosEnUnMensaje()` / `regateoConVariosCodigos()`, la rama del precio con el «¿Es este?» esperando y `alResponderSiBuscaEso()` («sí, quiero 3»).
**Tipo:** unitario de `LecturaDeCompra` / `BusquedaDeArticulos` + servicio con puertos simulados (lista del sistema pendiente, catálogo con MOTO CAJA $100 stock 7) + simulador de QA
**Debe comprobar:**
- [ ] Lista del sistema a la vista (`EleccionPendiente` sin cantidad: 1) PORTAFOLIO ARTE … 2) MOTO CAJA … 5) IRON NIÑA) + «quiero 2 moto caja» → «¿Es este el que quieres? 💖 • *MOTO CAJA* — $100 — código de barras: 201701000249» con «2 × $100 = *$200*»; «sí» → agrega 2, NO pregunta «¿Cuántas piezas quieres?».
- [ ] Misma lista + «2 moto caja» (sin «quiero») → igual: «2 × $100 = *$200*» y el «sí» agrega 2.
- [ ] Misma lista + «quiero cien moto caja» → «¿Es este?» de MOTO CAJA SIN total ni stock; «sí» → «Me pediste 100, pero de *MOTO CAJA* solo tengo 7 piezas 😕 ¿Te llevo las 7?» (el stock, después del «sí», como siempre).
- [ ] Misma lista + «quiero mil moto caja» / «quiero 1000 moto caja» → «De momento no contamos con esa cantidad de este producto 😕» + «¿Es este?» sin total.
- [ ] Misma lista + «el 2» / «la 2» / «opción 2» / «la segunda» → «¿Es este?» de MOTO CAJA SIN cantidad nueva (ese número es la opción); si antes dijo piezas de eso (O-A, `piezasDichas`), se siguen usando.
- [ ] Misma lista + «quiero 2» → sigue preguntando si es la opción 2 o 2 piezas (sin cambio).
- [ ] Misma lista + «quiero una moto caja» → «1 × $100 = *$100*».
- [ ] Lista que ya traía cantidad (`EleccionPendiente` con 3, p. ej. tras «quiero 3 hot wheels» con 2 o 3 coincidencias) + «quiero 2 del azul» → 2 (lo que dice ahora gana); «el azul» → 3 (como antes).
- [ ] Misma lista + «quiero 0 moto caja» / «quiero -3 moto caja» / «quiero un montón de moto caja» → «La cantidad debe ser un número entero de 1 o más 😊» + «¿Es este?» SIN cantidad (antes salía sin el aviso); no se usa ni la cantidad de la lista ni la guardada.
- [ ] Misma lista + «quiero 2 moto caja a $50» → como antes: «¿Es este?» SIN cantidad (esta rama no toca el candado de precio).
- [ ] Sin lista (contraste, sin cambio): «quiero 2 moto caja» → «2 ×» y el «sí» agrega 2. «2 moto caja» sin «quiero» y sin nada pendiente → la IA, como antes.
- [ ] Sin lista: «quiero mil moto caja» → ahora lo resuelve el sistema por nombre («De momento no contamos con esa cantidad…» + «¿Es este?» de MOTO CAJA sin total); antes «mil» quedaba en el nombre, no encontraba nada y lo decidía la IA.
- [ ] Con el «¿Es este?» de MOTO CAJA esperando: «quiero dos moto caja» → «2 ×»; «quiero mil moto caja» → aviso y sin total; «quiero cien cecy» → NO le pone 100 a la moto caja (sin cambio).
- [ ] Uno por uno + «quiero 2 de ese carro» → cada uno con 2 piezas; varios códigos («quiero 2 de este Z11-01 y 3 del FF120#») → 2 y 3 (sin cambio).
- [ ] La IA escribe `##ARTICULO{…,"cantidad":2}##` después de «quiero la 2 a $2» → esa cantidad no vale («la 2» es la opción y $2 un precio): se pregunta cuántas (antes tomaba 2 piezas).
- [ ] `LecturaDeCompra.piezasConElArticulo`: «quiero 2 moto caja» = 2; «2 moto caja» = 2; «quiero cien moto caja» = 100; «quiero mil moto caja», «quiero 1,000 moto caja» = 1000; «quiero una moto caja» = 1; «quiero once moto caja» = 11; «quiero las 2 moto caja» = 2; («quiero 3 del 201701000249», código usado) = 3; «quiero 2 moto caja a $50» = 2; «quiero una bolsa de dos asas» = 1; «el 2», «la 2», «opción 2», «quiero el 3», «lo quiero para el 24», «quiero muñeca de 3 años», «quiero mantel medida 2», «pantalon cargo talla 7», «quiero 0 moto caja», «quiero la 2.5» = null.
- [ ] `LecturaDeCompra.eligePorNumero`: «2», «el 2», «la 2», «opción 2», «quiero el 3», «la segunda», «quiero 2» = true; «quiero 2 moto caja», «2 moto caja», «la rosa» = false.
- [ ] `BusquedaDeArticulos.extraer`: «quiero veinte moto caja» → («moto caja», 20) (sin cambio); «quiero once moto caja» → («moto caja», 11) (antes «once moto caja», sin cantidad); «quiero mil moto caja», «quiero 1000 moto caja» → («moto caja», 1000); «quiero muñeca de 3 años» → cantidad null (antes 3); «quiero una bolsa de dos asas» → 1 (antes 2); «pantalon cargo talla 7» → («pantalon cargo talla 7», null) y «quiero 2 pantalones talla 7» → 2 (sin cambio).

### 2026-12-09 i — Bot WhatsApp, O-C: si lo que dice coincide con 2 o 3 artículos, se le enseñan de uno en uno
Pedido del dueño (falla D de QA): con 2 carros a la vista y «quiero ese carro», el sistema escogía uno solo (o volvía a preguntar cuál).
**Dónde:** `PedidoPorWhatsappService.ofrecerUnoPorUno()` (lista de la IA), rama de la elección en `alRecibirCodigoDeBarras()` (lista del sistema), `empezarUnoPorUno()`, `proponerUnoPorUno()`, `siguienteUnoPorUno()` (dentro de la confirmación, antes del «no» de siempre), `pideLaCategoria()`, línea del «uno por uno» en `loQueEsperaElSistema()`; clave nueva `unoPorUno` en `whatsapp_estado_compra` (sin migración; se borra al agregar, al elegir otro, con «ya no lo quiero», al armar otra lista, al vaciar y a los 30 min). `LecturaDeCompra.opcionesQueNombra()`, `codigosQueNombra()`, `pideElSiguiente()`, `noEsNinguno()`, `senalaLoMostrado()`; `TextosDePedido.unoDeVarios()` y `CIERRE_DE_CONFIRMACION`; `RecibirMensajeWhatsappService.alNombrarUnArticuloMostrado()` (traza `SISTEMA:uno_por_uno`); `PedidoPorWhatsappCasoUso.ofrecerUnoPorUno` (`default`).
**Tipo:** unitario de `LecturaDeCompra` / `TextosDePedido` + servicio con puertos simulados + simulador de QA
**Debe comprobar:**
- [ ] La IA enseñó LANCHA CARROS (LCC-100) y CARRO DE CONTROL ROJO (CCR-200); «quiero ese carro» → «Tengo 2 que coinciden con lo que me dices 💖 Te los enseño uno por uno (1 de 2):» + el «¿Es este?» de LANCHA CARROS + «Responde *sí* para agregarlo o *no* y te enseño el siguiente 😊». Sin stock antes del «sí».
- [ ] → «no» / «no es eso» / «ese no» → «Va 😊 este es el 2 de 2:» + el «¿Es este?» de CARRO DE CONTROL ROJO con el cierre de siempre («…o *no* si es otro 😊»).
- [ ] En el último, «no» → «Claro 😊 cuéntame, ¿qué otro te gustaría?…».
- [ ] «el otro» / «la otra» / «el siguiente» / «otro carro» → el que sigue; en el último regresa al primero.
- [ ] «ninguno» / «ninguno de los dos» / «no gracias» / «quiero otra cosa» → «¿qué otro te gustaría?…» y se acaba el uno por uno.
- [ ] «ya no lo quiero» → «Va, no agrego…» (igual que antes) y se acaba el uno por uno.
- [ ] «sí» → agrega ese con la cantidad que ya había dicho (O-A) o pregunta cuántas; el stock se revisa después del «sí» («solo tengo N»).
- [ ] «quiero 2 de ese carro» → cada uno se propone con 2 piezas.
- [ ] Lista del SISTEMA esperando (5 opciones, 2 son carros) + «quiero ese carro» → el mismo uno por uno (la lista se suelta). «el 2» y «la lancha» siguen eligiendo directo.
- [ ] 4 o más coincidencias, un código con varias tallas o colores, un precio en el mensaje, una cantidad que no sirve, «N más» o una categoría sin «ese/esa» («quiero bolsas») → NO hay uno por uno (lo de siempre). «quiero esa bolsa» con 2 bolsas a la vista → sí hay uno por uno.
- [ ] Si de los que coinciden solo uno se sigue ofreciendo → «¿Es este?» de ese, sin encabezado; uno que se agotó mientras tanto se salta.
- [ ] Contexto de la IA durante el uno por uno: «(Es el n de N que coinciden… si dice «no» o «el otro», el SISTEMA le enseña el siguiente. NO escojas tú otro.)».
- [ ] La IA manda `##ARTICULO##` de otro artículo durante el uno por uno → se propone ese y se acaba el uno por uno.
- [ ] `LecturaDeCompra`: `codigosQueNombra("quiero ese carro", lista)` = [LCC-100, CCR-200]; con «quiero la muñeca» = [MB-300] (y `codigoDeLoMostrado` la resuelve sola, como antes); `pideElSiguiente("otra cosa")` = false; `noEsNinguno("quiero otra cosa")` = true; `senalaLoMostrado("quiero esa bolsa")` = true, `("quiero bolsas")` = false.

### 2026-12-09 h — Bot WhatsApp, O-B: «¿Estás buscando *X*?» lo pregunta el SISTEMA (sí → busca, o «No tengo X… ¿te los muestro?» → lista real; no → «¿Qué buscas entonces?»)
Pedido del dueño (falla A de QA): «quiero cien cecy» → la IA a veces no preguntaba, y el «sí» a su pregunta se quedaba sin salida.
**Dónde:** `PedidoPorWhatsappService.alNoEncontrarloPorNombre()`, `alResponderSiBuscaEso()`, `afirmaSinMas()`, `buscarLoQueConfirmo()`, `mostrarOtrosArticulos()`, `nombraUnaCategoria()`, `algoLoMenciona()` (clave nueva `busquedaDudosa` en `whatsapp_estado_compra`, sin migración); `LecturaDeCompra.palabraPorConfirmar()`, `loQueElBotPreguntaSiBusca()`, `ofreceMostrarOtros()`, `soloAfirma()`, `quiereQueSeLosMuestre()`, `diceQueNo()`; `TextosDePedido.estasBuscando()`, `noTengoEso()`, `queBuscasEntonces()`, `noEntendiLoQueBuscas()`, `otrosArticulos()`; `RecibirMensajeWhatsappService.atenderConElBot()` (dos ganchos nuevos, traza `SISTEMA:estas_buscando`); `PedidoPorWhatsappCasoUso` (métodos `default` `alNoEncontrarloPorNombre` y `alResponderSiBuscaEso`).
**Tipo:** unitario de `LecturaDeCompra` (lectura de frases) + servicio con puertos simulados (catálogo con y sin coincidencias, estado de la compra) + simulador de QA
**Debe comprobar:**
- [ ] «quiero cien cecy» (nada se llama, se describe ni es de una categoría «cecy») → «¿Estás buscando *cecy*? 😊», sin la cantidad, sin campaña y sin IA (`llamadasIa = 0`); log `guardian=ESTAS_BUSCANDO`.
- [ ] → «sí» / «si» / «sí, eso» / «sí, cecy» / «claro que sí» → «No tengo *cecy*, pero tengo otros artículos que te puedo mostrar 💖 ¿Quieres que te los muestre?».
- [ ] → «sí» / «a ver» / «muéstramelos» / «va» → «Mira, esto tengo para ti 💖» con hasta 5 artículos reales que se ofrecen (un poco de cada categoría, sin repetir), numerados, con precio y código, y «También tengo …: dime de cuál quieres ver y te enseño más.». Con una sola categoría: su lista normal con «ver más». Sin categorías: «¿Te ayudo a buscar algo?…».
- [ ] → «el 2» → «¿Es este?» de ese artículo SIN las 100 piezas (no es «cecy»); «sí» → «¿Cuántas piezas?».
- [ ] «no» / «no es eso» / «nel» a «¿Estás buscando *cecy*?» → «Va 😊 ¿Qué buscas entonces?…».
- [ ] «no» / «no gracias» a «¿Quieres que te los muestre?» → con la venta vacía: «Está bien 😊 Si quieres ver algo…»; con artículos: «Llevas: … ¿Quieres algo más?».
- [ ] «sí, quiero 3» a «¿Estás buscando *X*?» → busca X y guarda 3 piezas de X (O-A).
- [ ] «quiero asdfgh» → «No entendí bien lo que buscas 😊…» (log `guardian=NO_ENTENDI_LO_QUE_BUSCA`).
- [ ] NO pregunta (sigue la IA o el flujo de siempre): «quiero hacer un pedido», «quiero pagar», «quiero apartarlo», «quiero ir pagando», «quiero juguetes», «quiero una roja», «quiero algo para mi sobrina», «quiero el primero», «quiero el que me mandaste», «quiero el total», «quiero mi ticket», «quiero para el sábado», «quiero un collar» (termina como verbo), «quiero ver los carritos», «quiero cecy por $50» (precio), una palabra que sí está en el nombre, la descripción, la marca o el color de algo que se ofrece, o el nombre de una categoría.
- [ ] Con algo esperando respuesta («¿Es este?», lista, «¿cuántas piezas?», carrito, datos, identidad, resumen) → no pregunta ni toma el «sí»/«no».
- [ ] La IA escribió «¿Estás buscando *cecy*?» (regla D del prompt) y el cliente dice «sí» → lo resuelve el sistema igual. «¿Estás buscando algo en especial?» (sin asteriscos) NO cuenta.
- [ ] «sí» a «De momento no encontré eso… ¿Quieres que te muestre otra cosa?» (`nadaParaVer`) → la lista de varias categorías de arriba.
- [ ] «No tengo bolsas rojas, pero tengo negras, ¿te las muestro?» (de la IA) + «sí» → NO lo toma el sistema (sigue la IA).
- [ ] Si después de la pregunta se le escribió otra cosa, su «sí» ya no cuenta como respuesta a «¿Estás buscando…?» (solo vale si la pregunta es lo ÚLTIMO que se le escribió).
- [ ] Con saludo: «hola, qué tal, quiero una cecy», «buenas tardes, ¿cómo estás? quiero una cecy» → pregunta por «cecy».
- [ ] `LecturaDeCompra.palabraPorConfirmar`: «quiero 1 carro de niño» → «carro»; «quiero un carro para mi hijo» → «carro»; «quiero unos aretes de perlas» → «aretes perlas»; «quiero el primero», «quiero darte mis datos», «quiero el de niña» → null.

### 2026-12-09 g — Bot WhatsApp, O-A: la cantidad que ya dijo se conserva hasta su «sí» (no se le vuelve a preguntar)
Pedido del dueño (falla B de QA): «quiero 1 carro de niño» → elige → «sí» → el bot preguntaba «¿Cuántas piezas?». Sigue a la entrada «2026-12-09 f» (al final del archivo), que solo lo pedía en el prompt; ahora lo guarda el SISTEMA.
**Dónde:** `PedidoPorWhatsappService`: `recordarPiezasDichas()` (desde `alBuscarArticuloPorNombre`), `piezasDichasPara()` (en `confirmarArticuloDeLaIa`, la elección por número de `alRecibirCodigoDeBarras`, el código del artículo mostrado, `resolverPorNombre` con un solo artículo y `proponerUnoPorUno`), `piezasQueYaDijo()` y la línea de la elección en `loQueEsperaElSistema()` (contexto de la IA); se borra en `agregarArticulo`, `vaciarVenta`, `alRetomar` (30 min) y con `borrarTodo` (12 h). `BusquedaDeArticulos.ancla()`, `esDeLoQuePidio()`, `mismaCosa()`. Clave nueva `piezasDichas` en `whatsapp_estado_compra` (sin migración).
**Tipo:** unitario del dominio (`BusquedaDeArticulos`) + servicio con puertos simulados (catálogo, estado de la compra, venta en curso) + simulador de QA
**Debe comprobar:**
- [ ] «quiero 1 carro de niño» (hay 2 o más carros y la IA enseña la lista) → la IA manda `##ARTICULO{"ref":…}##` sin "cantidad" → «¿Es este…?» con 1 pieza, sin preguntar cuántas; «sí» → agrega 1. Log `guardian=PIEZAS_DICHAS`.
- [ ] Lista del sistema (`EleccionPendiente` sin cantidad) después de «quiero 3 hotwheels» → «el 2» → «¿Es este?» con 3 piezas (solo si el 2 es un hotwheels); «sí» → agrega 3.
- [ ] «quiero ese carro» resuelto con el código del artículo que se le mostró (uno solo coincide) → usa la cantidad dicha.
- [ ] Cantidad dicha mayor que el stock («quiero 100 carro de niño», hay 5) → «¿Es este?» SIN total ni stock; «sí» → «Me pediste 100… solo tengo 5» (el stock se dice después del «sí», igual que antes).
- [ ] Elige un artículo que no es de lo que pidió (pidió «carro», elige una MUÑECA de la lista) → NO hereda la cantidad: «¿Cuántas piezas?» como siempre; log «no es de «carro nino»».
- [ ] «quiero 0 carros», «quiero -3 carros», «2 de esto y 1 de aquello» → no se guarda nada (y se borra lo que hubiera).
- [ ] Precio en el mensaje («quiero 2 carros a $100», «quiero ese a $50») → no se guarda ni se aplica la cantidad guardada; el precio sigue sin cambiarse (candado de regateo igual).
- [ ] «quiero 2 más de carro» (piezas de más) → no se guarda como cantidad dicha (sigue la regla de «N más»).
- [ ] Pide otra cosa sin cantidad («ahora quiero muñecas») → se borra la del carro; pide lo mismo sin cantidad («quiero los carritos») → se conserva.
- [ ] Se borra al agregar el artículo, al vaciar la venta, al volver después de 30 min y a las 12 h sin moverse.
- [ ] «sí, 5» a un «¿Es este?» que ya traía 1 → gana el 5 (lo que dice con el «sí» manda, como antes).
- [ ] Contexto de la IA: con cantidad guardada trae «- PIEZAS QUE YA DIJO: pidió N de «X»…»; con una lista esperando, «Dijo N pieza(s) de «X»: si elige una de esas, NO se las vuelvas a preguntar».
- [ ] `BusquedaDeArticulos`: `ancla("carro nino")` = «carro»; `ancla("juguete nino")` = «»; `esDeLoQuePidio("carro nino","LANCHA CARROS")` = true; `esDeLoQuePidio("carro nino","TERMO IRON NIÑA")` = false; `mismaCosa("carro nino","carritos")` = true; `mismaCosa("carro nino","muneca")` = false.

### 2026-12-09 — Fallas de QA: «N más del X» no debe bajar el carrito, y lo que pide AHORA el cliente manda en el catálogo
**Dónde:** `PedidoPorWhatsappService.resolverPorNombre` (rama de un solo artículo, usa `LecturaDeCompra.piezasDeMas`); `ChatbotBase.coincidenciasConLoPedido` (orden de los términos de búsqueda)
**Tipo:** servicio con puertos simulados (carrito, catálogo) + `coincidenciasConLoPedido` con repositorio simulado + simulador de QA
**Debe comprobar:**
- [ ] Con 8 «teléfono licencia» en el carrito (stock 8): «agrega 1 más del telefono licencia» → «ya llevas todas…», el carrito sigue en 8 (antes proponía «1 ×» y el «sí» lo dejaba en 1).
- [ ] Con 2 en el carrito (stock 8): «agrega 3 más del telefono licencia» → propone «5 ×» y el «sí» deja 5. «agrega 3 más» (sin nombre) sigue igual.
- [ ] **Ruta del artículo ya mostrado (la que usa QA):** si «telefono licencia» ya se le mostró, el mensaje entra con el código agregado (`alRecibirCodigoDeBarras`, ciclo de `candidatosDeCodigo`); ahí también se suma lo que ya lleva: 3 en el carrito + «agrega 1 más del telefono licencia» → propone «4 ×» (QA 2026-12-09 siguió en «1 ×» tras el primer arreglo porque este camino no sumaba).
- [ ] «quiero 2 telefono licencia» (sin «más») con 8 en el carrito → comportamiento de siempre (total 2).
- [ ] «una más barata» no cuenta como piezas de más; un precio en el mensaje («dame 2 más de cecy a $30») no las suma por esta vía.
- [ ] `coincidenciasConLoPedido(["quiero juguetes","explícame la campaña","dónde están ubicados","hacen envíos a Tejupilco","tienen great jeans talla 11"])`: los 4 términos son los del ÚLTIMO mensaje primero («great», «jeans», «talla» no, ≥3 letras: «great», «jeans») y luego los de los anteriores; «great jeans» sí se busca (antes lo desplazaban «explícame», «ubicados», «Tejupilco»).
- [ ] Simulador de QA, conversación larga con preguntas de campaña/horario/ubicación/envío y luego «tienen great jeans talla 11» → ofrece el artículo (existe) y no dice «no contamos».

### 2026-12-09 — Ahorro de tokens WhatsApp: historial corto para la IA
**Dónde:** `ChatbotWhatsappService.responder` (campo `historialMax`), bandera `whatsapp.bot.ahorro.historial-max` en `application-{dev,qa,docker}.yml`; regla R50 del README
**Tipo:** unitario de `responder` con el modelo simulado + simulador de QA
**Debe comprobar:**
- [ ] `historial-max` = 6 y un hilo de 12 turnos → a la IA llegan solo los últimos 6 turnos (más el mensaje del cliente); con hilo de 4 → llegan los 4.
- [ ] `historial-max` = 0 → llegan los 12 de siempre.
- [ ] La categoría y los «ARTÍCULOS QUE COINCIDEN» se calculan con el hilo completo (12): «quiero juguetes» + 8 turnos + «el azul» → el catálogo sigue siendo de JUGUETES.
- [ ] Guion en el simulador: «quiero juguetes» → ver lista → 5 mensajes más → «el azul»: la respuesta sigue hablando de juguetes y la entrada baja frente a la bandera en 0.
- [ ] Un «sí» suelto con algo pendiente del sistema se resuelve igual (lo atiende el sistema, no depende del historial).

### 2026-12-09 — Ahorro de tokens WhatsApp: prompt con el prefijo estable (memoria de prompt de OpenAI)
**Dónde:** `ChatbotWhatsappService.responder` (rama `promptEstable`), bandera `whatsapp.bot.ahorro.prompt-estable` en `application-{dev,qa,docker}.yml`; regla R49 del README
**Tipo:** unitario de `responder` con el modelo simulado (se lee la lista de mensajes) + simulador de QA
**Debe comprobar:**
- [ ] Bandera true: el orden de los `system` es reglas → REGLAS_PEDIDO → «VER ARTÍCULOS» → «DATOS DEL NEGOCIO» → «CATÁLOGO ACTUAL…» → horario → contexto del pedido → campaña → primer mensaje; y el primer mensaje NO contiene «CATÁLOGO ACTUAL».
- [ ] Dos clientes con categorías distintas: los 4 primeros mensajes `system` son idénticos byte a byte (solo cambia desde el catálogo).
- [ ] Bandera false: el orden y el texto son los de siempre (reglas+catálogo, horario, negocio, REGLAS_PEDIDO+contexto, ver, campaña, primer mensaje).
- [ ] Sin pedidos habilitados (`contextoDePedido` null): no salen REGLAS_PEDIDO, «VER» ni contexto, en ninguno de los dos modos.
- [ ] Simulador de QA: dos mensajes seguidos que llegan a la IA → el segundo trae `tokens.enMemoria` > 0 (con prefijo ≥ 1024 tokens).
- [ ] Mismo guion (ver artículos, precio, foto, `##PEDIDO##`, `##HUMANO##`, horario, ubicación, «¿tienen X?» con y sin stock) con bandera true y false → mismas respuestas y mismas marcas.

### 2026-12-09 — Ahorro de tokens WhatsApp, O4: si el cliente repite el mismo mensaje se le reenvía la respuesta anterior sin llamar a la IA
**Dónde:** `LecturaDeCompra.esMensajeRepetible()` y `mismoMensaje()`; `RecibirMensajeWhatsappService.respuestaAnteriorSiElClienteRepite()` (bloque «Ahorro de tokens (O4)» antes de `cerebro.responder`), `conRepetidoFijo()`; `WhatsappBeans` (banderas `whatsapp.bot.ahorro.repetido-fijo` y `repetido-minutos`); regla R48 del README
**Tipo:** unitario del dominio + servicio con puertos simulados (historial de mensajes, reloj, `PedidoPorWhatsappCasoUso`) + simulador de QA
**Debe comprobar:**
- [ ] `esMensajeRepetible` = true: «quiero juguetes», «¿Tienen bolsas?», «juguetes», «quiero una cecy», «bolsas por favor». = false: «sí», «no», «ok», «es todo», «gracias», «hola», «1234», «quiero 3», un código de barras, «ya no quiero nada», «dame todas», «el rojo», «ese», «el otro», «asdfgh», «mmm».
- [ ] `mismoMensaje("Quiero  JUGUETES!", "quiero juguetes")` = true; con «quiero bolsas» = false.
- [ ] «quiero juguetes» dos veces seguidas (bandera true) → el segundo trae el mismo texto que el primero, `llamadasIa = 0`, `quien = SISTEMA`, traza `SISTEMA:repetido_fijo`.
- [ ] Entre los dos mensajes un artículo del texto queda agotado, sin foto o deshabilitado → NO se reenvía: contesta la IA (el texto cambia con `quitarLoQueNoSeOfrece`).
- [ ] Entre los dos mensajes cambia el precio de un artículo del texto → NO se reenvía (`unificarPrecios` cambia el renglón).
- [ ] Pasada la ventana (10 min; en el servicio con reloj simulado) → contesta la IA.
- [ ] Si el primer mensaje del bot fueron varios mensajes, o llevó foto (`tipo` image), o el aviso «Ahorita no hay una persona disponible», o marcas `##` → contesta la IA.
- [ ] Con carrito, resumen esperando su «sí», pregunta pendiente, identidad o datos en curso → NO se reenvía.
- [ ] Mensajes distintos entre sí («quiero juguetes» y luego «quiero bolsas») → contesta la IA cada uno.
- [ ] La respuesta reenviada queda guardada en `whatsapp_mensaje` y cuenta como entendido en el anti-abuso (`registrarEntendido`).
- [ ] Sin pedidos habilitados, una respuesta con «$» no se reenvía.
- [ ] Bandera en false → la repetición llama a la IA como hoy.

### 2026-12-09 — Ahorro de tokens WhatsApp, O3: el tecleo sin sentido («asdfgh») lo contesta el sistema sin llamar a la IA
**Dónde:** `LecturaDeCompra.esTextoSinSentido()` (+ `esPalabraBasura`, `esMuletillaORisa`, `esRachaDeTeclado`; `pareceAbuso` refactorizado sin cambiar su resultado); `RecibirMensajeWhatsappService.atenderConElBot()` (bloque «Ahorro de tokens (O3)» antes de `cerebro.responder`), `conSinSentidoFijo()`; `WhatsappBeans` (bandera `whatsapp.bot.ahorro.sin-sentido-fijo`); regla R47 del README
**Tipo:** unitario del dominio (`esTextoSinSentido`) + servicio con puertos simulados + simulador de QA
**Debe comprobar:**
- [ ] `esTextoSinSentido` = true: «asdfgh», «ASDFGH!!!», «qwerty», «poiuy», «qwrtyp», «sdfg», «asdjklasdjl», «jaja asdfgh».
- [ ] = false: «jaja», «mmm», «xd», «👍», «1234», «asd123», «hola», «ok», «bolsas», «mesa», «tecla», «mhm», «hmm», «mmhm», «asdfgh quiero bolsas», «Hola asdfgh», «pendejo asdfgh», una frase de 7+ palabras, texto vacío.
- [ ] `pareceAbuso` da lo mismo que antes para los mismos textos (p. ej. «asdfgh» sigue en false, «qwrtyp» y «1234» en true).
- [ ] Bandera en true, «asdfgh» → «Perdón, no te entendí bien 🙈 …», `llamadasIa = 0`, `quien = SISTEMA`, traza `SISTEMA:sin_sentido_fijo`; primer mensaje del cliente trae antes `¡Hola! Te atiende Jade…`.
- [ ] Cada respuesta fija llama a `abuso.registrarNoEntendido`: tras 3 seguidos el número queda bloqueado 30 h y entre uno y otro hay cooldown de 45 s, igual que cuando contestaba la IA.
- [ ] Un mensaje normal después de un «asdfgh» resetea el contador (`registrarEntendido`) como antes.
- [ ] Con carrito, resumen esperando su «sí», pregunta pendiente, identidad o datos en curso → NO usa el texto fijo (sigue la ruta de hoy).
- [ ] No hay despedida ni `##FAREWELL##` en la respuesta fija.
- [ ] Bandera en false → «asdfgh» llama a la IA como hoy.

### 2026-12-09 — WhatsApp: la lista numerada o con viñetas no queda con un renglón vacío cuando el guardián de meta quita una oración
**Dónde:** `GuardianDeRespuestaIa.sinAfirmacionesDeMeta()` (+ `quitarOracionesDeLinea`, `renumerar`); lo llama `RecibirMensajeWhatsappService` (traza `IA_RETOCADA:sin_meta_ni_campana`). Reporte del dueño en QA: al explicar la campaña salía «2.» vacío.
**Tipo:** unitario (clase pura, sin Spring)
**Debe comprobar:**
- [ ] «1. Compras en la tienda.\n2. Cumpliste la meta de $500.\n3. Descuento en juguetes.» → «1. Compras en la tienda.\n2. Descuento en juguetes.» (renglón 2 omitido y renumerado).
- [ ] «1. Compra $500. Llevas $200 acumulados.\n2. QR por correo.» → «1. Compra $500.\n2. QR por correo.» (solo se quita la oración de meta, el renglón se queda).
- [ ] «- Fechas: del 8 al 9.\n- Meta: ya llegaste a la meta.\n\nBeneficio: precio especial.» → el renglón «- Meta…» desaparece sin dejar «-» ni dos saltos seguidos.
- [ ] Texto sin lista («Hola, todo bien.») y listas sin frases de meta → idénticos a hoy.
- [ ] Una lista que empieza en 3 («3. Uno\n4. Dos») y no se tocó → no se renumera.
- [ ] Texto que era solo de meta («Cumpliste la meta») → vacío (el servicio responde `TEXTO_PEDIR_QUE_LO_REPITA`, como hoy).
- [ ] Simulador de QA: «Hola» → «sí, explícame la campaña» → ya no hay hueco ni numeración rota; la traza sigue trayendo `IA_RETOCADA:sin_meta_ni_campana` si hubo recorte.

### 2026-12-09 — Ahorro de tokens WhatsApp, O2: un saludo puro lo contesta el sistema sin llamar a la IA
**Dónde:** `RecibirMensajeWhatsappService.atenderConElBot()` (bloque «Ahorro de tokens (O2)» antes de `cerebro.responder`), `conSaludoFijo()`; `WhatsappBeans` (bandera `whatsapp.bot.ahorro.saludo-fijo`); regla R46 del README de `hexagonal/whatsapp`
**Tipo:** unitario del servicio con puertos simulados + simulador de QA (`scripts/medir-tokens-whatsapp.sh`)
**Debe comprobar:**
- [ ] Bandera en true, primer mensaje «Hola» → `¡Hola! Te atiende Jade… ¿En qué te puedo ayudar? 😊` (+ línea de campaña si hay vigente), `llamadasIa = 0`, `quien = SISTEMA`, traza `SISTEMA:saludo_fijo`.
- [ ] Segundo «hola» en la misma conversación → `¡Hola! 😊 ¿En qué te puedo ayudar?` sin presentación.
- [ ] «Hola, ¿tienes bolsas?», «buenas, quiero una cecy», «hola 😊 ¿abren hoy?» → NO es saludo puro: llama a la IA como antes.
- [ ] Variantes que sí son saludo puro: «HOLA!!», «buenas tardes», «buen día», «holi», «hola, ¿qué tal?», «hola buenas noches» → texto fijo.
- [ ] Saludo con carrito, resumen esperando su «sí», pregunta pendiente, identidad o datos en curso → NO usa el texto fijo (sigue la ruta de hoy).
- [ ] Campaña vigente: se anuncia en el primer saludo; un segundo saludo dentro de la ventana no la repite; pasada la ventana (2 min en QA) sí.
- [ ] El saludo queda guardado en `whatsapp_mensaje` (saliente, origen BOT) y no suma al contador de no-entendidos (`registrarEntendido`).
- [ ] Anti-abuso bloqueado, tope diario excedido, ventana de 24 h cerrada o cliente con persona → igual que antes (el saludo no los salta).
- [ ] Bandera en false → el «Hola» llama a la IA como hoy.

### 2026-12-08 — Ahorro de tokens WhatsApp, O1: medir cuánto pesa cada sección del prompt y cuántos tokens vienen de la memoria de prompt (no cambia respuestas)
**Dónde:** `ChatbotBase.llamarProveedor()` (nuevo contador `TOKENS_EN_MEMORIA`, lee `usage.prompt_tokens_details.cached_tokens`); `ChatbotWhatsappService.responder()` + `registrarTamanoDelPrompt()` (log y `TrazaDeTurno.marcar("PROMPT:…")`); `WhatsappSimuladorController.mensaje()` (`tokens.enMemoria` y `tokens.sinMemoria`). Plan: `IDEA_AHORRO_DE_TOKENS_WHATSAPP_2026-12-08.md`.
**Tipo:** unitario (lectura del `usage` con respuesta simulada del proveedor) + simulador de QA
**Debe comprobar:**
- [ ] Respuesta del proveedor con `usage:{prompt_tokens:1000, completion_tokens:50, prompt_tokens_details:{cached_tokens:800}}` → `TOKENS_ENTRADA`+1000, `TOKENS_SALIDA`+50, `TOKENS_EN_MEMORIA`+800.
- [ ] Respuesta sin `prompt_tokens_details` (respaldo DeepSeek u otro formato) o con `cached_tokens` nulo → `TOKENS_EN_MEMORIA`+0, sin error y la respuesta del bot sale igual.
- [ ] Turno que la IA contesta: la `traza` del simulador trae una línea `PROMPT:reglas=…c/~…t catalogo=… horario=… negocio=… historial=… mensajeDelCliente=… articulosEnCatalogo=N total=…`; el total en tokens es parecido a `tokens.entrada` (±15 %).
- [ ] Turno que el sistema contesta sin IA (ej. «sí» sin nada pendiente, pedir una persona) → `tokens.llamadasIa = 0`, `entrada = 0` y la traza NO trae `PROMPT:`.
- [ ] `tokens.sinMemoria = entrada − enMemoria`; el primer mensaje de la conversación trae `enMemoria = 0` o poco, y mensajes seguidos con el mismo inicio de prompt pueden traer más.
- [ ] Con pedidos apagados (`pedidos-habilitado=false`) la traza no trae las secciones `pedido` ni `ver`; sin campaña vigente no trae `campana`; fuera del primer mensaje no trae `primerMensaje`.
- [ ] Privacidad: ni el log `WhatsApp: tamaño del prompt` ni la traza contienen texto del cliente ni del catálogo, solo cifras.
- [ ] Fuera del simulador (`TrazaDeTurno` sin iniciar) `marcar` no hace nada y el log sale una vez por llamada a la IA.

### 2026-12-08 — WhatsApp: «ok», «va», «órale»… ya no confirman el resumen del carrito ni contestan sí/no de identidad (E05, ronda 4)
**Dónde:** `LecturaDeCompra.esMuletillaDeConfirmacion()`; `PreguntasDeIdentidad.responder()` (pasos de sí/no: `MISMO_QUE_RECIBE`, `NOMBRE_TRAE_APELLIDOS`, `TIENE_SEGUNDO_NOMBRE`, `QUIERE_APELLIDOS`); `PedidoPorWhatsappService.alDarSuIdentidad()` (resumen del carrito, log «muletilla al resumen del carrito») y `responderOfertaAnterior()`; textos `TextosDePedido.confirmaConSiONo()` y `preguntaEsTodo()`
**Tipo:** unitario (dominio puro) + integración del servicio
**Debe comprobar:**
- [ ] E05 t5: carrito mostrado («¿Estás seguro de que es todo?»), cliente «ok» → «Para continuar necesito que me confirmes con *sí* o *no* 😊» + «¿Estás seguro de que es todo? Responde *sí*…», sin IA (0 tokens) y SIN empezar la identidad
- [ ] Lo mismo con «okey», «va», «órale», «dale», «ajá», «mmm», «simón», «sale», «bueno», «va que va», «ok gracias», «sale pues»
- [ ] Al resumen del carrito SÍ avanzan a «¿Tú haces el pedido y tú mismo lo recibes?»: «sí», «sí, es todo», «correcto», «confirmo», «así es», «claro», «ok sí», «bueno, es todo»
- [ ] E05 t6: esperando «¿Tú haces el pedido y tú mismo lo recibes?», «va» → misma frase fija + la misma pregunta; la identidad no avanza (`mismoQueRecibe` sigue null). «sí»/«claro» → pide el nombre; «no» → pide quien recibe
- [ ] Igual en «¿tu nombre ya trae apellidos?», «¿tienes segundo nombre?», «¿quieres dar apellidos?» y en «¿Uso los mismos datos de tu pedido anterior?»
- [ ] NO es muletilla un nombre: «Simón Pérez», «Ana»; al pedir el NOMBRE, «órale» sigue dando «Perdón, eso no parece un nombre…» (O4a, sin cambio)
- [ ] Sin cambio: «ok»/«sí» suelto sin nada pendiente (E04) → `queTeGustariaLlevar()`; «sí» al «¿Es este?» o a la cantidad; resumen final del pedido (O4b `confirmaConSiClaro`); identidad en pausa + «ok» la retoma como antes; candados de precio/stock/Apartado/anti-invención
- Verificador chico (dominio): `/tmp/claude-0/-home-user/f853cb15-c1b2-5857-b134-d76a37c807f5/scratchpad/e05/VerificaE05.java` (30 casos, TODO OK). La parte del servicio (resumen del carrito) no se corrió: necesita el servicio con sus puertos

### 2026-12-08 — WhatsApp: el bot ya no se despide con «no», «nel», «mmm», «ajá» (E04 t6-t10, t16, rondas 3 y 4)
**Dónde:** `LecturaDeCompra.esNoOMuletillaSuelta()`, `esNoSinPreguntaQueLoAcepte()`, `clienteSeDespide()`, `pareceAbuso()`, `esDespedidaDelBot()`; `PedidoPorWhatsappService.alNegarSinNadaPendiente()` y `hayAlgoPendiente()` (log `guardian=NO_SIN_NADA_PENDIENTE`; default vacío en `PedidoPorWhatsappCasoUso`); `RecibirMensajeWhatsappService` (bloque después del «sí» suelto, traza `SISTEMA:no_sin_nada_pendiente`; y justo después de la IA, traza `IA_DESCARTADA:despedida_sin_que_el_cliente_se_despidiera`, helper `traeOtraMarca`); texto `TextosDePedido.estaBienDimeQueBuscas()`
**Tipo:** unitario (dominio puro) + integración del servicio
**Debe comprobar:**
- [ ] E04 t16: carrito vacío, el bot dijo «Todavía no llevas ningún artículo… ¿Te ayudo a buscar algo? Dime el nombre o el código…» → «no» → «Está bien 😊 Si quieres ver algo, dime el nombre o el código de barras del producto, o qué tipo de producto buscas 💖», sin IA (0 tokens) y sin «¡Que tengas un buen día!»
- [ ] Lo mismo con «nel», «nop», «claro que no», «para nada», «mmm», «ajá», «sí pero no», «No.», «Nel!» (sin nada pendiente y el último del bot sin «?» o con la pregunta abierta de nombre/código)
- [ ] El bot preguntó algo de sí/no («¿Quieres que te explique la campaña?») → «no» NO entra al texto fijo (sigue la IA)
- [ ] Con cualquier cosa pendiente (¿Es este?, elección, cantidad, oferta de stock, quitar, carrito mostrado, identidad, datos, resumen) o con artículos en la venta en curso → «no» sigue su flujo de siempre (p. ej. «no» con artículos = «es todo» → carrito)
- [ ] NO son muletilla: «no gracias», «no quiero la moto caja», «nada», «es todo», «sí», «quiero 2»
- [ ] La IA contesta con `##FAREWELL##` o con «¡Que tengas un buen día!» / «aquí estaré» / «hasta luego» y el cliente NO se despidió ni hay abuso → sale `estaBienDimeQueBuscas()` y se llama `abuso.registrarEntendido` (NO `registrarNoEntendido`: no hay cooldown de 45 s ni cuenta para el bloqueo de 30 h)
- [ ] El cliente se despidió («gracias», «adiós», «hasta luego», «bye», «ya no quiero nada», «no gracias») → la despedida de la IA sale igual
- [ ] Abuso real («asdjklasdjl», «qwrtyp», «eres un pendejo», mensaje de más de 6 palabras sin relación) → `##FAREWELL##` se respeta y cuenta `registrarNoEntendido` como antes; «jsjs», «jajaja», «mmm» no son abuso
- [ ] La IA trae otra marca (##PEDIDO…, ##CARRITO##, ##BUSCAR[..]##) o un precio («$») junto con la despedida → no se sustituye; primer mensaje de la persona (`esPrimeraVez`) → no se sustituye
- [ ] Sin cambio: «sí» suelto sin nada pendiente → `queTeGustariaLlevar()`; «no» esperando la cantidad → «Va, no agrego *X*»; saludo puro, nombres y ofertas de cantidad; candados de precio/stock/Apartado/anti-invención
- Verificador chico (dominio): `/tmp/claude-0/-home-user/f853cb15-c1b2-5857-b134-d76a37c807f5/scratchpad/despedida/VerificaDespedida.java` (49 casos, TODO OK)

### 2026-12-08 — WhatsApp: con un «¿Es este?» de N piezas esperando, la IA ya no ofrece otra cantidad (E10 t8-t9, ronda 2)
**Dónde:** `LecturaDeCompra.sinOfertasDeOtraCantidad(texto, pendiente)` (patrones `VERBO_DE_OFERTA` y `CANTIDAD_OFRECIDA`); `PedidoPorWhatsappService.sinCantidadesOfrecidasPorLaIa(clienteId, texto)` (log `guardian=CANTIDAD_OFRECIDA_POR_LA_IA`); llamado en `RecibirMensajeWhatsappService` justo después del guardián de la IA (traza `IA_RETOCADA:sin_cantidad_ofrecida_por_la_ia`); texto `TextosDePedido.pendienteConCantidad(nombre, cantidad)`
**Tipo:** unitario (dominio puro) + integración del servicio
**Debe comprobar:**
- [ ] E10: «quiero 2 del código 201701000249» (queda «¿Es este?» de 2) → «y si compro 5 me la dejas más barata» → la IA contesta «…Si deseas, puedo ayudarte a apartar 5 unidades. ¿Te gustaría hacerlo?» → sale SIN «5 unidades» ni «¿Te gustaría hacerlo?» y con «Lo que tengo pendiente es 2 × *MOTO CAJA*: responde *sí* para agregar 2 piezas, o escríbeme cuántas quieres y reviso si las tengo 😊»; el «sí» siguiente agrega 2 (lo que el bot dijo)
- [ ] Con la misma confirmación, «5» → pasa por la revisión de stock normal (si hay menos de 5, «solo tengo N»); nunca se agregan 5 sin revisar
- [ ] La IA ofrece la MISMA cantidad pendiente («¿Te gustaría apartar 2 piezas?» con 2 esperando) → el texto sale igual
- [ ] Precio y código no son cantidad: «cuesta $100 MXN», «código de barras: 201701000249», «¿Quieres apartarla?» → sin cambio
- [ ] Número escrito con pieza/unidad («Puedo reservarte cinco piezas») con 2 pendientes → se quita; «¿Te aparto 3?» con 1 pendiente → se quita
- [ ] Si la respuesta de la IA era solo la oferta → sale solo el recordatorio del sistema
- [ ] Sin confirmación pendiente, o confirmación sin cantidad (el «sí» pregunta «¿cuántas piezas?») → el texto de la IA sale igual
- [ ] Sin cambio: candados de precio/stock, «sí» suelto sin nada pendiente (`alAfirmarSinNadaPendiente`), saludo puro y preguntas de nombre

### 2026-12-08 — WhatsApp: una frase o duda en el nombre/apellido ya no recibe «sin números ni símbolos» (E05 t8, ronda 2)
**Dónde:** `PreguntasDeIdentidad.porQueNoSirveElNombre(t, paso)` y `pareceFrase()` (patrón `DUDA`); `TextosDePedido.identidadPareceFrase(paso)`; `TextosDePedido.identidadNombreInvalido()` ya no menciona números ni símbolos
**Tipo:** unitario (dominio puro)
**Debe comprobar:**
- [ ] E05 t8: esperando SEGUNDO_NOMBRE, «pues sí pero no sé» → «Necesito solo tu segundo nombre (una palabra, como *Luis*). Si no tienes, escribe *ninguno* 😊» + la misma pregunta; NUNCA «números ni símbolos»
- [ ] APELLIDO_PATERNO / APELLIDO_MATERNO con «pues no sé la verdad» → «Necesito solo tu apellido (una palabra, como *Pérez*). Si no tienes, escribe *ninguno* 😊»
- [ ] NOMBRE / NOMBRE_DE_QUIEN_RECIBE con «pues sí pero no sé» → «Necesito solo el nombre de la persona, por ejemplo: *Ana* o *José Ángel* 😊» (sin ofrecer «ninguno»)
- [ ] «ninguno» en SEGUNDO_NOMBRE → sin segundo nombre, pasa a QUIERE_APELLIDOS; en APELLIDO_PATERNO → paterno vacío, pasa a APELLIDO_MATERNO (soporte ya existente, `NO_TENGO`)
- [ ] Frase = más de 3 palabras o trae «no sé», «pues», «pero», «no tengo», «creo», «tal vez», «a lo mejor», «la verdad»…, solo si la respuesta YA fue rechazada como nombre: «María de los Ángeles» (4 palabras) se sigue aceptando
- [ ] Sin cambio: «Lu1s» → «Tiene números o símbolos»; «A» en NOMBRE → «muy corto»; «órale» → «eso no parece un nombre» (O4a); «Hola» → `saludoYSeguimos()`; «J» en SEGUNDO_NOMBRE se acepta

### 2026-12-08 — WhatsApp: «sí» suelto sin nada pendiente lo contesta el SISTEMA con texto fijo (E04 t4-5, ronda 2)
**Dónde:** `LecturaDeCompra.esSiSinPreguntaQueLoAcepte()`; `PedidoPorWhatsappService.alAfirmarSinNadaPendiente()` (default vacío en `PedidoPorWhatsappCasoUso`); `RecibirMensajeWhatsappService` (justo antes de la lista de campaña / la IA); `TextosDePedido.queTeGustariaLlevar()`
**Tipo:** unitario (dominio + servicio con puertos simulados) + prueba manual con el simulador
**Debe comprobar:**
- [ ] E04: «quiero una moto caja» → «¿Es este?»; «no» → `entoncesCual()`; «sí» → «¿Qué te gustaría llevar? 😊 Dime el nombre o el código de barras del producto 💖» (traza `SISTEMA:si_sin_nada_pendiente`, 0 tokens); NUNCA «¿cuántas piezas deseas apartar?»; otro «sí» → el mismo texto
- [ ] «ok», «dale», «👍» tras un mensaje del bot sin «?» → el texto fijo; «sí pero no», «es todo», «quiero la moto caja» → no aplica
- [ ] «sí» a una pregunta de sí/no del bot («¿Quieres que te la explique?» de la campaña) → sigue la IA (no el texto fijo)
- [ ] «sí» a `teAyudoABuscar()` / `queMasQuieres()` / `entoncesCual()` (piden nombre o código) → texto fijo
- [ ] Con algo pendiente NO cambia nada: `confirmacionPendiente` («¿Es este?» → agrega), `ofertaDeStock` («¿Te llevo las 7?» → agrega 7), `quitarPendiente`, `eleccionPendiente`, `esperandoCantidad`, `precioOPiezas`, `colaPorNombre`, `datosAnteriores`, `carritoMostrado`, identidad, datos o resumen vigente → `alAfirmarSinNadaPendiente` vacío
- [ ] `ultimoTextoDelBot` null (lo último no salió o fue de una persona) → vacío, sigue la IA
- [ ] Si el estado falla al leerse (excepción) → vacío y sigue la IA

### 2026-12-08 — WhatsApp: ##LISTAR## sin coincidencias ya no rellena con otros de la categoría; lista repetida varía y ofrece una persona (O6c)
**Dónde:** `PedidoPorWhatsappService.paginaParaVer()` (rama «palabra sin coincidencias en la categoría»); `RecibirMensajeWhatsappService` (rama `pideListar`) + `mismoTexto()`; `TextosDePedido.sinEsoEnLaCategoria()`, `respuestaRepetida()`
**Tipo:** unitario (servicio con puertos simulados) + prueba manual con el simulador
**Debe comprobar:**
- [ ] `##LISTAR{"categoria":"JUGUETES","palabra":"carritos"}##` sin ningún artículo que coincida (nombre ni descripción) y con juguetes a la venta → «No encontré «carritos» entre los juguetes que tengo disponibles 😅 … «ver más» … «quiero hablar con una persona»…»; SIN lista ni precios; no se toca la elección/confirmación pendiente; `ultimaBusqueda` = (JUGUETES, null, 0)
- [ ] Enseguida «ver más» → «Esto tengo para ti 💖» con los primeros 5 juguetes (desde 0)
- [ ] Misma marca con la categoría sin ningún artículo a la venta → `nadaParaVer()` y sin `ultimaBusqueda`
- [ ] Con coincidencias («carros» → CAMIONETA/CARRO…) → lista normal «Esto tengo para ti», como antes; «ver más» de páginas siguientes sigue igual
- [ ] «carritos» ×2 con la misma marca y el mismo resultado: 1.ª → el texto normal; 2.ª → «Es lo mismo que te mandé arriba… «quiero hablar con una persona»…» (con «ver más» solo si el texto anterior lo ofrecía); traza/log `LISTA_REPETIDA`; `pausarBot` NO se llama; un número de la lista de arriba sigue eligiendo
- [ ] 2.ª vez cuando el último mensaje del bot no salió al cliente (`ultimoTextoDelBot` = null) → se manda el texto normal
- [ ] «sí» después del texto repetido → NO pausa (el texto no termina en «¿…una persona?»); «quiero hablar con una persona» → pausa como siempre
- [ ] `mismoTexto("A\n1) x  ", "A 1) x")` → true; con null → false

### 2026-12-08 — WhatsApp: la búsqueda por nombre ya no confunde palabras que solo comparten letras (O6b)
**Dónde:** `BusquedaDeArticulos.puntaje()` + `pegadoEnLimites()`, `errorDeDedo()`, `mismaPalabra()`/`raices()` (lo usan `CatalogoParaPedidoJpaAdapter.buscarPorNombre/buscarParaVer`)
**Tipo:** unitario (dominio, Java puro)
**Debe comprobar:**
- [ ] «lancha» y «lancha carros» vs «MINI PLANCHA» / «PLANCHA DE CABELLO» → puntaje 0 (el bot dice «no lo encontré», no propone la plancha)
- [ ] «plancha» vs «LANCHA DE JUGUETE», «cama» vs «CAMARA…», «camara» vs «CAMA ELASTICA», «moto» vs «MOTOCICLETA…», «rancho» vs «CARRO RANCHERO» → 0
- [ ] «lancha»/«lanchas» vs «LANCHA DE JUGUETE» → 1.0
- [ ] Raíz: «carritos» vs «CARRITO…» y vs «CARROS DE CARRERA», «carro» vs «CARRITOS…», «bolsita» vs «BOLSA…», «pelotita» vs «PELOTA…», «cochecito» vs «COCHE…», «osito» vs «OSO…» → 1.0
- [ ] Acentos/mayúsculas: «MUÑECAS» vs «muñeca barbie», «cartera cafe» vs «CARTERA CAFÉ» → 1.0
- [ ] Pegado: «hotwheels» vs «HOT WHEELS PACK 5» → 0.95; error de dedo «hotweels», «tote bagg», «carito»→CARRITO, «mochla»→MOCHILA, «lacha»→LANCHA → ≥ 0.8
- [ ] Error de dedo en la PRIMERA letra («lancha»→«plancha») → 0; palabra suelta de menos de 6 letras con una letra distinta → no coincide por error de dedo

### 2026-12-08 — WhatsApp: con una elección esperando, el nombre de OTRO artículo se busca (O6a)
**Dónde:** `PedidoPorWhatsappService.alRecibirCodigoDeBarras` (bloque de elección pendiente) → `otroArticuloPorNombre` + `pareceNombreDeArticulo` (lista `NO_SON_NOMBRE`) → `resolverPorNombre`; `TextosDePedido.noEncontreOtroArticulo()`
**Tipo:** unitario (servicio con puertos simulados)
**Debe comprobar:**
- [ ] Elección esperando «1) LANCHA CARROS AZUL 2) LANCHA CARROS ROJA»: «1», «2», «el primero», «la roja», «la azul» → eligen esa opción («¿Es este…?» de la lancha), no buscan otro
- [ ] Misma elección, «sí», «ese», «la lancha», «cualquiera», «cuánto cuesta» → se repiten las opciones (`repiteOpciones`), sin «No encontré» ni otro artículo
- [ ] Misma elección, «camioneta fricción» (o «quiero la camioneta friccion») → «¿Es este…?» de CAMIONETA FRICCION, sin LANCHA; luego «sí» → pide piezas de la camioneta
- [ ] Misma elección, «patineta voladora» (no existe) → «No encontré «patineta voladora» en la tienda» + las 2 lanchas otra vez, sin precio inventado; luego «2» → elige LANCHA CARROS ROJA (la elección siguió viva)
- [ ] Nombre que da más de 3 coincidencias (categoría) → se repiten las opciones (no se ofrece la categoría)

### 2026-12-08 — WhatsApp: la respuesta fija de la meta solo para preguntas de PROGRESO (O5a, hallazgo #2)
**Dónde:** `PedidoPorWhatsappService.esPreguntaDeProgresoDeMeta()` (patrones `PREGUNTA_META`, `NO_ES_PROGRESO`, `ES_DE_SALDO`), usado en `alPreguntarPorSuMeta`
**Tipo:** unitario (servicio con puertos simulados)
**Debe comprobar:**
- [ ] «¿ya cumplí?», «¿cuánto me falta?», «¿llevo la meta?», «¿cuánto llevo de la meta?», «¿ya llegué a la meta?», «ya tengo el descuento?», «¿cómo voy con la meta?» → texto fijo `metaCumplida`/`metaNoCumplida`
- [ ] «¿cómo cumplo la meta?», «¿qué pasa si no cumplo?», «¿qué gano si cumplo?», «¿hasta cuándo es la campaña?», «¿cuál es la meta?», «¿cómo le hago para llegar a la meta?» → `Optional.empty()` (contesta la IA)
- [ ] «¿cuánto me falta por pagar de mi apartado?» / «cuánto me falta de abonar» → NO es la meta (empty)
- [ ] «¿cuánto llevo en total?» / «¿cuántos productos llevo?» → sigue mostrando el carrito; «ya cumplí años» → empty

### 2026-12-08 — WhatsApp: al RESUMEN «órale/va/ok» no confirman (O4b) · nombre «muy corto» vs «con símbolos» (O4c)
**Dónde:** `PedidoPorWhatsappService.alResponder` + `esInterjeccionAmbigua`; `PreguntasDeIdentidad.responder` + `porQueNoSirveElNombre`; `TextosDePedido.confirmaConSiClaro()`, `identidadNombreMuyCorto()`, `identidadNombreConSimbolos()`
**Tipo:** unitario (dominio y servicio con puertos simulados)
**Debe comprobar:**
- [ ] Resumen enviado y vigente, cliente escribe «órale», «va», «dale», «ok», «OK 👍», «sale pues», «simón», «ajá», «ok gracias» → NO se crea pedido, el resumen sigue vivo y responde `confirmaConSiClaro()` (contiene «¿Confirmas tu pedido?»)
- [ ] Mismo resumen, «sí», «Sí, confirmo», «correcto», «ok sí», «👍» → se crea el pedido (como antes)
- [ ] «no» al resumen → «¿Qué quieres cambiar?» (como antes)
- [ ] Fuera del resumen (p. ej. «¿Es este?» de un artículo, «¿te atiende una persona?») «ok»/«va»/«dale» siguen contando como sí (no cambió)
- [ ] Nombre «A» → «me quedó muy corto… al menos 2 letras»; «Ana2», «J@vier» → «Tiene números o símbolos»; «órale» → «eso no parece un nombre» (O4a)
- [ ] Segundo nombre «Lu1s» → «Tiene números o símbolos»; «Ángel» se acepta

### 2026-12-08 — WhatsApp: «órale», «va», «ok», «sí»… ya no se aceptan como nombre (O4a)
**Dónde:** `PreguntasDeIdentidad.esSoloRelleno` (lista `RELLENO`), `nombreValido` (la rechaza), `responder` (elige el texto); `TextosDePedido.identidadNoEsUnNombre()`
**Tipo:** unitario (dominio)
**Debe comprobar:**
- [ ] paso NOMBRE, contesta «orale», «¡Órale!», «va», «Va.», «dale», «ok», «OK!!», «sí», «no», «claro», «gracias», «listo», «Listo 👍», «ajá», «sale», «simón», «ok gracias», «va que va» → nombre sigue null, sigue esperando NOMBRE y el texto empieza con «Perdón, eso no parece un nombre 🙈» + la misma pregunta
- [ ] lo mismo en NOMBRE_DE_QUIEN_RECIBE («va» → no se anota quién recibe)
- [ ] «Núñez» → «Núñez»; «José Ángel» → «José Ángel»; «María de los Ángeles» → se acepta igual; «abel» → «Abel»; «Simón Pérez» → se acepta (el relleno solo cuenta si TODA la respuesta es relleno)
- [ ] «Abel123» → sigue saliendo el texto viejo «Escríbelo solo con letras…» (no el de relleno)

### 2026-12-04 — WhatsApp: stock antes del «sí», preguntas con algo esperando, quitar solo unas piezas y la espera de la cantidad (O3)
**Dónde:** `LecturaDeCompra.noLoQuiere`, `hablaDeOtraCosa`, `cantidadDicha` (`CantidadDicha`), `piezasDeMas`, `pideTodas`, `piezasAQuitar`, `loQueNombraAlQuitar`, `nombraAlgoAlQuitar`, `piezasEnPreguntaDeQuitar`, `ultimaPreguntaDelBot`, `esRespuestaSinContenido`; `PedidoPorWhatsappService.alRecibirCodigoDeBarras` (bloque del «¿Es este?»), `esperaDeCantidad`, `piezasDeMasDelUnico`, `siNoAlcanza`, `agregarOPreguntarOtraCantidad`, `conArticuloElegido`, `confirmarArticuloDeLaIa(…, textoDelCliente)` («N más»), `cantidadConSuSi`, `noAgregarEste`, `conLoPendiente`, `yaEsperaRespuestaDe`, `alQuitarArticulo(clienteId, texto, ultimoTextoDelBot)`, `quitarPiezasDe`, `bajarLaPropuesta`, `contestaDeCualQuitar`, `siConfirmaQuitarPiezas`, `quitarLineaNombrada`, `quitarPiezas`, `loQueEsperaElSistema` (contexto de la IA), estado nuevo `ofertaStock`, `reintentosCantidad` y `quitarPendiente`; `PedidoPorWhatsappCasoUso` (métodos default nuevos); `RecibirMensajeWhatsappService.recibir` (le pasa al quitar lo último que dijo el bot), `atenderMarcasDePedido` (`##QUITAR##` con piezas y candado `ARTICULO_YA_ESPERANDO`), `ultimoTextoDelBot`, `articuloYaEsperando`; `ChatbotWhatsappService.REGLAS_PEDIDO`; textos nuevos de `TextosDePedido` (bloque O3)
**Tipo:** unitario (dominio: `LecturaDeCompra`, `TextosDePedido`; servicio con puertos simulados: catálogo con stock, venta en curso y estado en memoria; receptor con `MensajesWhatsappPort` simulado) + JSON del estado con el `ObjectMapper` de `EstadoDeCompraJdbcAdapter` + prueba manual con el simulador
**Datos de las pruebas:** MOTO CAJA $100, **stock 7**, código LCC-236 · TERMO AZUL $250 (stock de sobra), TA-250 · PELOTA SALTARINA $50, **stock 1**, PEL-050.
**Debe comprobar:**
- Caso 1 — más piezas de las que hay, antes del «sí»: «quiero 20 de moto caja» → «Me pediste 20, pero de *MOTO CAJA* solo tengo 7 piezas 😕 ¿Te llevo las 7?» con «7 × $100 = *$700*»; el carrito sigue vacío; nunca «20 ×», «disponibles» ni «quedan» (log `guardian=SOLO_HAY`). Luego «sí» → agrega 7; «7» o «las 5» → agrega 7 / 5 directo, sin otro «¿Es este?»; «dame todas las que tengas» → 7; «entonces 8» → otra vez «Me pediste 8… solo tengo 7»; «okey entonces 7» → 7; «no» → «Va, no agrego *MOTO CAJA* 😊 ¿Te ayudo a buscar algo?…» sin despedida, y un «sí» después ya no agrega nada (log `OFERTA_RECHAZADA`).
- Caso 1 — por código y en la espera: «quiero 20 del LCC-236» → «solo tengo 7». «quiero la moto caja» → «sí» → «¿Cuántas piezas?» → «50» o «dame 50» → «Me pediste 50… solo tengo 7»; «7» → agrega 7. «quiero 7 de moto caja» → «¿Es este?» normal con «7 ×» (sin «solo tengo»).
- Caso 1 — hay 1: «quiero 3 pelota saltarina» → «Me pediste 3, pero de *PELOTA SALTARINA* solo tengo 1 pieza 😕 ¿Te llevo esa pieza?» (nunca «1 piezas»); «sí» → 1.
- Caso 1 — con lo que ya lleva (el carrito guarda el TOTAL): con 7 MOTO CAJA, «otra más» → «Ya llevas 7 de *MOTO CAJA* en tu carrito y por ahora no tengo más piezas, así que no agregué más 😕» + su carrito, sigue en 7 (log `SIN_MAS_PIEZAS`); la IA escribe `##ARTICULO{"ref":1,"cantidad":8}##` (o con cantidad 1) tras «otra más» → lo mismo. Con 5: «quiero 3 más» → «De *MOTO CAJA* solo tengo 7 piezas 😕 Ya llevas 5 en tu carrito, así que puedo agregarte 2 más (7 en total). ¿Lo dejo en 7?»; «sí» → 7 en total (nunca 12); «6» → 6 en total; «2» (menos de lo que lleva) → «Ojo 😊 ya llevas 5 en tu carrito: si me dices *sí*, lo dejo en 2 en total (no se suman). Si querías agregar 2 más, escríbeme «2 más».» + «¿Es este?» con «2 ×» y el carrito sigue en 5 (log `BAJARIA_EL_CARRITO`); luego «2 más» → «¿Es este?» con «7 ×» y «sí» → 7, o «sí» → 2. Con 5 y «otra más» → «¿Es este?» con «6 × $100» y «sí» → 6 (log `PIEZAS_DE_MAS`). Con dos artículos en el carrito, «otra más» no lo resuelve el sistema (lo aclara la IA).
- Caso 1 — tope: la IA con cantidad 1000 → «De momento no contamos con esa cantidad…» + «¿Es este?» sin total y SIN decir cuántas hay (como O2). «quiero 998 de moto caja» → sí dice «solo tengo 7».
- Caso 2 — con el «¿Es este?» de MOTO CAJA esperando: «dime cuántas hay exactamente», «cuántas tienes», «¿y si compro 5 me la dejas más barata?», «cuánto cuesta el envío», «¿hacen envíos?», «y si quiero todas?», «¿de qué material es?» → vacío (contesta la IA; log `guardian=OTRA_PREGUNTA`), `yaEsperaRespuestaDe(c, 1)` = true y `yaEsperaRespuestaDe(c, 3)` = false; un «sí» después sigue con la MOTO CAJA («¿Cuántas piezas quieres?») y la pregunta no contó como intento. «sí, lo pago en efectivo» cuenta como «sí»; «sí, 3» usa el 3. Con la oferta «solo tengo 7», «¿cuánto cuesta el envío?» → IA y la oferta sigue («7» agrega directo). `contextoParaElModelo` trae «NO escribas ##ARTICULO## de este artículo: el sistema ya lo tiene esperando».
- Caso 2 — receptor (`articuloYaEsperando`): «¿hacen envíos?» y la IA contesta texto + `##ARTICULO{"ref":1}##` del artículo que ya espera → sale solo su texto, sin la marca, y no se vuelve a proponer (log `guardian=ARTICULO_YA_ESPERANDO`). NO aplica (sigue el camino de siempre): el cliente dijo otra cantidad («¿y si quiero 5?» → se vuelve a proponer con 5), la marca es de otro artículo, la IA escribió solo la marca (nunca un mensaje vacío), el cliente dijo «sí», o no hay nada esperando. Si algo truena adentro → false.
- Caso 3 — «quita N» con un artículo: con 7 MOTO CAJA, «quita 2» → «Listo, quité 2 piezas de *MOTO CAJA* 💖 De ese artículo ahora llevas 5.» + su pedido; queda en 5 (log `guardian=QUITAR_PIEZAS`). Carrito vacío → «Todavía no llevas ningún artículo en tu carrito, así que no hay piezas que quitar 😊».
- Caso 3 — con MOTO CAJA 5 y TERMO AZUL 2: «quita 2» → «¿De cuál quieres quitar 2 piezas? 💖 1) *MOTO CAJA* — código de barras: LCC-236 — llevas 5 2) *TERMO AZUL* — … — llevas 2 Dime el número…» y nada cambia (log `DE_CUAL_QUITAR`); «1» → MOTO CAJA 3; «el termo» o «TA-250» → «Llevabas 2 de *TERMO AZUL*, así que lo quité completo de tu pedido 💖…»; «no» → «Va, no quité nada 😊 Llevas: …»; «mmm» → se repite la pregunta y otra respuesta así («este») → «No entendí de cuál quitar, así que no quité nada…» y ya no queda colgada («1» después no quita); «¿cuánto cuesta el envío?» → IA, no quita nada; otro «quita…» se atiende como pedido nuevo.
- Caso 3 — nombrando el artículo: «quítale 2 a la moto caja» y «quita 2 de la moto» → MOTO CAJA 3 sin preguntar; «quita 10 de la moto caja» (lleva 5) → «Llevabas 5 de *MOTO CAJA*, así que lo quité completo…»; «quita la moto caja» (sin número) → completo, como antes. NO quitan: «no le quites nada», «no le quites 2», «sácame una foto de la moto caja», «¿cuánto me resta por pagar?». SÍ quitan: «no, quita 2», «saca 2», «réstale 1».
- Caso 3 — la propuesta que aún no está en el carrito: «quiero 7 de moto caja» + «quita 2» → «Va, en lugar de 7 serían 5 😊» + «¿Es este?» con «5 ×»; «sí» → 5 (log `PROPUESTA_AJUSTADA`). Propuesta de 2 + «quita 2» → «Va, no agrego *MOTO CAJA*…» y nada espera. Con TERMO 3 en el carrito, propuesta de MOTO CAJA 7 y «quita 2 del termo» → TERMO 1 y al final «Sigo esperando tu respuesta sobre *MOTO CAJA*…» (la propuesta sigue). Esperando las piezas del TERMO con MOTO CAJA 5 en el carrito: «quita 2» → MOTO CAJA 3 y al final «¿cuántas piezas de *TERMO AZUL* quieres?…»; «2» → agrega el termo.
- Caso 3 — «sí» a la IA: lo último que SALIÓ del bot fue «¿Quitamos 2 *MOTO CAJA*, $100, código de barras LCC-236?» y el cliente dice «sí» (o «va») → quita 2 de MOTO CAJA aunque lleve otros; con un solo artículo, «¿Quitamos 2 piezas?» → de ese. Si la pregunta no dice de cuál y lleva varios → no se quita nada. Si lo último lo escribió una persona o no salió (FALLIDO) → `ultimoTextoDelBot` = null y no se quita nada. La IA escribe `##QUITAR{"ref":1}##` después de «quita 2» (o del «sí» a «¿Quitamos 2…?») → el receptor quita 2 (`quitarPiezas`), no el artículo completo.
- Caso 3 — errores: `quitarPiezas` con 0 piezas → «Va, no quité nada»; de un artículo que no está en el carrito → el «no estaba en tu pedido» de siempre; si el puerto de la venta en curso truena dentro de `alQuitarArticulo` → vacío (sigue el flujo normal, log «falló el quitar del carrito»); si truena al contar lo que lleva → cuenta 0.
- Caso 4 — esperando la cantidad («quiero la moto caja» → «sí» → «¿Cuántas piezas?»): «no», «claro que no», «cancelar», «nada», «ya no lo quiero», «olvídalo», «mejor no» → «Va, no agrego *MOTO CAJA* 😊 ¿Te ayudo a buscar algo?…» (con otros artículos: «… Llevas: …»), sin despedida ni `##FAREWELL##`, y la espera se suelta (log `CANTIDAD_CANCELADA`). `alCancelarLaCompra(…, "cancelar")` → vacío (no vacía la compra). «sí» → agrega 1 (como antes).
- Caso 4 — «es todo»: con el carrito vacío, 1.ª → «Para no equivocarme, ¿cuántas piezas de *MOTO CAJA* quieres?…»; 2.ª → «Escribe cuántas piezas de *MOTO CAJA* quieres (un número, por ejemplo *1* o *2*) o dime «cancelar» para dejarlo 😊»; 3.ª → «No pude entender tu respuesta, así que *no agregué* MOTO CAJA…» y se suelta (log `CANTIDAD_SIN_ENTENDER`). Con TERMO en el carrito → «Va, dejo *MOTO CAJA* sin agregar 😊» + el carrito con «¿Estás seguro de que es todo?…» (log `ES_TODO_SIN_CANTIDAD`).
- Caso 4 — lo demás en la espera: «dime cuántas hay» → IA y la espera sigue (`contextoParaElModelo` trae «NO te despidas»); «2» después → agrega 2. «hola» → «¡Hola! 😊 Para no equivocarme, ¿cuántas piezas…» (no cuenta). «mmm», «este», «pues» → 1.ª pregunta, 2.ª salida clara, 3.ª se suelta. «0» tres veces → siempre «La cantidad debe ser un número entero de 1 o más 😊» + la pregunta (desde la 2.ª con la salida clara) y NUNCA se suelta; «2» después → agrega 2. Una cantidad buena borra los intentos: la siguiente espera (otro artículo) empieza otra vez en la 1.ª pregunta.
- Estado: `OfertaDeStock{articuloId,piezas}`, `QuitarPendiente{articulos,piezas,intentos}` y `ConfirmacionPendiente` van y vuelven iguales en JSON con el `ObjectMapper` de `EstadoDeCompraJdbcAdapter`; las claves `ofertaStock`, `reintentosCantidad` y `quitarPendiente` miden menos de 40 letras; `alRetomar` (30 min sin escribir) y `vaciarVenta` las borran.
- Ningún texto del bloque O3 de `TextosDePedido` dice «administrador», «escalar», «quedan» ni «disponibles», ni trae una despedida.
- `REGLAS_PEDIDO` (prompt, con el simulador: E01, E02, E04 y E10 t8): con «quita 2» la IA no escribe `##QUITAR##` por su cuenta (si pregunta, «¿Quitamos 2 de NOMBRE, $X, código de barras Y?»); no dice cuántas piezas hay; con algo esperando no repite `##ARTICULO##` del mismo artículo salvo que el cliente diga otra cantidad; un «no» a media compra nunca lleva `##FAREWELL##` ni despedida.
- **Cambia lo que pide la entrada O2 (2026-12-03) para la espera de la cantidad:** la 2.ª respuesta que no se entiende ya no repite «¿cuántas piezas…?» sino la salida clara (`salidaDeCantidad`), y la 3.ª que no se entiende (que no sea una cantidad inválida) suelta la espera con «no agregué»; las cantidades inválidas («0», «-3», «un montón») se siguen explicando sin soltar. «no», «cancelar» y «nada» en la espera ya no van a la IA: los contesta el sistema («Va, no agrego…»). `PRUEBAS_BOT_WHATSAPP.md` P-063 sigue igual (a «¿cuántas hay?» no se da la cifra; solo sale cuando pide más de las que hay).
**Tests existentes que quedaron viejos:** ninguno (no hay tests automáticos de estas clases; `mvn -q compile` pasa).

### 2026-12-03 — WhatsApp: un precio no es una cantidad, cantidades que no sirven, «sí» a «¿algo más?», «es todo» y «cancela todo» sin nada, pago sin pedido (O2)
**Dónde:** `LecturaDeCompra.preciosMencionados`, `mencionaUnPrecio`, `sinPrecios`, `cantidad`, `cantidadNoValida`, `esSoloYa`, `quiereAlgoMas`, `preguntaSiQuiereAlgoMas`, `diceQueEsTodo`, `cancelaLaCompra`, `yaNoQuiereComprar`, `mencionaUnPedidoHecho`, `sentidoDelNumero`, `soloHablaDelPrecio`; `BusquedaDeArticulos.extraer`/`variosTerminos`; `PedidoPorWhatsappService.alRecibirCodigoDeBarras` (confirmación, espera de cantidad, código, «es todo» sin nada), `siDijoUnPrecio`, `resolverPrecioOPiezas`, `cantidadParaEste`, `conArticuloElegido`, `variosCodigosEnUnMensaje`/`regateoConVariosCodigos`, `resolverPorNombre`/`regateaConEstasOpciones`, `agregarOPreguntarOtraCantidad`, `confirmarArticuloDeLaIa(…, textoDelCliente)`, `vaciarVenta`, `alCancelarLaCompra`, `solicitarCancelacion(clienteId, …)`, `alQuererAlgoMas`, `alPedirDatosParaPagar(clienteId, telefono, texto)`, `cierreDelPago`; `RecibirMensajeWhatsappService.recibir` (orden de las reglas), `seLePreguntoAlgoMas`, `atenderMarcasDePedido(…, textoDelCliente)`; `ChatbotWhatsappService.REGLAS_PEDIDO`; textos nuevos de `TextosDePedido` (bloque O2)
**Tipo:** unitario (dominio: `LecturaDeCompra`, `BusquedaDeArticulos`, `TextosDePedido`; servicio con puertos simulados: catálogo, venta en curso y estado en memoria, `contarAbiertosDesde` configurable) + prueba manual con el simulador
**Debe comprobar:**
- `preciosMencionados`: «dame la moto caja a $10» → [10]; «a 10» al final → [10]; «me la dejas en 80» → [80]; «te doy 70» → [70]; «te la compro por 80» → [80]; «a $1,500» → [1500]; «dame 2 a $10 pesos» → [10] y `cantidad` = 2. NO son precio: «cámbialo por 2», «déjalo en 2», «súbele a 3», «cuánto cuesta 2», «de 2 a 3 piezas», «lo recojo en 2 días», «quiero 2 del LCC-236», «por favor». «te doy cien pesos» → `mencionaUnPrecio` true sin monto.
- `cantidad`: «dame la moto caja a $10» → null (antes 10); «dos» → 2; «una» → 1; «mil» → 1000; «1,000» → 1000; «2.0» → 2; «si,2» → 2; «vestido talla 2» → null; «termo de 1.5 litros» → null; «sí, muchas gracias» → null.
- `cantidadNoValida` true: «0», «cero», «-3», «quiero -3», «1.5», «quiero 1,5», «un montón», «muchas», «dame todas las que tengas», «una docena»; false: «dos», «una», «un», «mil», «quiero 2», «ok», «muchas gracias», «mil gracias», «termo de 1.5 litros», «dame la moto caja a $10».
- MOTO CAJA cuesta $100: «dame la moto caja a $10» → «El precio de *MOTO CAJA* (código de barras: …) es $100 y no lo puedo cambiar 😊 ¿Lo quieres a ese precio? Responde *sí* y te agrego 1 pieza…»; el carrito sigue vacío; no aparece «10 ×» ni un total con $10. Luego «sí» → agrega 1 × MOTO CAJA a $100.
- CARRITO ROJO cuesta $10: «dame el carrito rojo a $10» → «¿te refieres al precio de $10 o quieres 10 piezas?»; «10 piezas» → «¿Es este…?» con «10 × $10 = $100» y «sí» agrega 10; «el precio» → «¿Cuántas piezas quieres?» y «2» agrega 2; «10» tres veces → dos veces se repite la pregunta y a la tercera «No pude entender tu respuesta, así que *no agregué*…» sin agregar.
- Con el «¿Es este?» de MOTO CAJA esperando: «¿me lo dejas en 80?» → precio real $100, nada agregado; «sí» → 1 pieza a $100. «sí, a $100» → sigue como un «sí» normal (es su precio): «¿Cuántas piezas quieres?», sin agregar todavía; «sí, a $10» → regateo, nada agregado. «quiero el LCC-236 a $10» → regateo; «quiero 2 del LCC-236 a $100 cada una» → «¿Es este?» con «2 × $100 = $200».
- La IA escribe `##ARTICULO{"ref":MOTO CAJA,"cantidad":10}##` después de «dame la moto caja a $10» → regateo, sin «10 ×»; con CARRITO ROJO ($10) → pregunta precio o piezas; con «quiero 2 moto caja» y cantidad 2 → «2 ×»; con «ya» y cantidad 1 → «¿Es este?» SIN cantidad; con «quiero mil moto caja» y cantidad 1000 → «De momento no contamos con esa cantidad…» y «¿Es este?» sin total.
- Varios códigos: «quiero el LCC-236 y el TA-250 a $10 cada uno» → «Los precios de la tienda no los puedo cambiar 😊 Estos son: • MOTO CAJA — $100… • TERMO AZUL — $250…», nada agregado. «quiero 2 del LCC-236 y 0 del TA-250» → agrega 2 MOTO CAJA y dice ««TERMO AZUL»: La cantidad debe ser un número entero de 1 o más 😊 Ese no lo agregué…». Con «mil» en un código → «De momento no contamos con esa cantidad…» para ese, los demás sí.
- Dos opciones por nombre (MOTO CAJA $100 y MOTO CAJA ROJA $120) y «dame la moto caja a $10» → «Los precios de la tienda no los puedo cambiar 😊 Son los que ves en la lista.» + la lista; «la 2» → «¿Es este?» con $120 y nada agregado. Con «a $120» (precio de una) → la lista sin el aviso.
- Cantidades que no sirven: «quiero 0 de moto caja» → «La cantidad debe ser un número entero de 1 o más 😊» + «¿Es este?» sin cantidad; «sí» → «¿Cuántas piezas?»; en esa espera «0» o «un montón» → «La cantidad debe ser un número entero de 1 o más 😊 Para no equivocarme, ¿cuántas piezas de *MOTO CAJA* quieres?…» sin agregar y la espera sigue; «ya» → «¿cuántas piezas…?» sin agregar (antes era 1); «sí» → agrega 1; «1000» → «De momento no contamos con esa cantidad… Dime otro número» y la espera sigue (antes «No encontré ese artículo»).
- Con el «¿Es este?» esperando: «-3», «1.5» → aviso + «¿cuántas piezas…?»; a la tercera respuesta así → «no agregué» y se suelta. «quiero dos moto caja» → «¿Es este?» con «2 ×»; «quiero mil moto caja» → «De momento no contamos con esa cantidad…» + «¿Es este?» sin total. «quiero una moto caja», «quiero un termo azul» → «1 ×»; «quiero dos termo azul» → «2 ×».
- #7: el último mensaje que SALIÓ del bot fue «Listo, agregué 1 × … ¿Quieres algo más? Si ya es todo, dime «es todo»…» y el cliente dice «sí» (o «sí, otro», «me falta algo», «todavía no») → «¡Claro! 💖 ¿Qué más quieres agregar?…» (traza `SISTEMA:que_mas_quieres`), sin `##CARRITO##`. NO aplica: «ok», «va», «listo»; si la pregunta fue «¿algo más o es todo?» (lleva « o ») o «¿Te puedo ayudar en algo más?»; con el carrito vacío; con una confirmación, elección, cantidad o «¿precio o piezas?» esperando; con el carrito ya mostrado o un resumen esperando.
- #8: «es todo» (o «eso es todo, gracias», «nada más») sin artículos, sin nada esperando y sin pedido recién hecho → «Todavía no llevas ningún artículo, así que aún no hay nada que cerrar 😊 ¿Te ayudo a buscar algo?…» (log `ES_TODO_SIN_NADA`); con pedido recién hecho (`ultimoPedido`) → lo contesta la IA. «no gracias» no cuenta. `##VACIAR##` sin nada → «Todavía no llevabas ningún artículo, así que no había nada que quitar…» (antes «Listo, quité todo…»); con algo → «Listo, quité todo lo que llevabas…».
- #9: «cancela todo», «No, cancela todo», «quiero cancelar mi compra» con carrito, «¿Es este?», cantidad, elección, datos o resumen esperando → se vacía todo (`hayVentaEnProgreso` = false) y sale «Listo, cancelé tu compra en curso…» sin pedir número; si además tiene un pedido abierto → agrega «Tu pedido que ya estaba hecho no lo toqué…». Sin compra y sin pedidos → «Por ahora no tienes ninguna compra en curso conmigo, así que no hay nada que cancelar…». Sin compra y con un pedido abierto → lo contesta la IA (pide el número). Con compra y pedido abierto, «cancela mi pedido» → la IA. NO cuentan: «mi pedido fue cancelado», «¿puedo cancelar?», «puedo cancelar todo», «no canceles todo», «cancela el pedido 123», «cancelar» solo. «ya no quiero comprar» vacía solo si hay compra en curso.
- `##CANCELAR##` sin número: sin pedidos y sin compra → «no hay nada que cancelar» (no «Para cancelar necesito el número…»); sin pedidos y con compra → la vacía y «cancelé tu compra en curso»; con un pedido abierto o `ultimoPedido` → «Para cancelar necesito el número de tu pedido…» como antes. Con número → `pidioCancelar(n)` como antes.
- #10: «¿cuánto tengo que pagar de anticipo?», «¿cómo te pago?», «pásame la clabe» sin pedido (ni abierto ni `ultimoPedido`) → «Te cuento cómo es el pago 😊 … 1) *Apartado* … 2) *Ir pagando* …» SIN los datos bancarios ni montos o plazos, y al final lo pendiente: «Sigo esperando tu respuesta sobre *X*…» (confirmación), «¿cuántas piezas de *X*…?» (espera), la pregunta de identidad o de datos que falta, «Para confirmar tu pedido responde solo *SÍ*» (resumen), «Seguimos con tu pedido 😊» o «¿Te ayudo a buscar algo?…». Con un pedido abierto por ese WhatsApp o `ultimoPedido` → `datosParaPagar` (si están configurados). Si `contarAbiertosDesde` falla → cuenta 0 (no se dan datos).
- Ningún texto nuevo de `TextosDePedido` (bloque O2) dice «administrador» ni «escalar».
- `REGLAS_PEDIDO` (prompt): la IA ya no toma «ya» ni «otra cosa» como 1 pieza, nunca pone un precio como cantidad ni ofrece otro precio, no escribe `##CARRITO##`/`##VACIAR##` con «es todo» y la venta vacía, no pide número de pedido para cancelar la compra en curso y no escribe datos bancarios ni montos de anticipo (revisar con el simulador: E02 t11, E03, E08 t11, E10 t2, E11 t8 y t11).

### 2026-12-03 — WhatsApp: el bot ya no se calla por error (pregunta sin respuesta sin pausa, salida de la pausa, motivo de cada silencio)
**Dónde:** `RecibirMensajeWhatsappService.recibir` (rama de la pausa), `salirDeLaPausaSiLoPide`, `motivoDeLaPausa`, `atenderConElBot` (pedir/aceptar una persona y el `Escalar` de la IA), `avisarQueLoRevisaUnaPersona`, `aceptoQueLoAtiendaUnaPersona`, `limiteDelDia`, `escalar`; `LecturaDeCompra.pidePersona`, `mencionaUnaPersona`, `quiereSeguirConElBot`, `soloQuiereSeguirConElBot`, `ofreceUnaPersona`; `PoliticaDeRespuestaWhatsapp.loRevisaUnaPersona`, `loRevisaUnaPersonaFueraDeHorario`, `SEGUIMOS_CONTIGO`; `MotivoDeEscalada.PREGUNTA_PARA_UNA_PERSONA`; `TextoDeAtencion.de`; `ControlDeAbusoWhatsappAdapter.motivoDelBloqueo`; `TrazaDeTurno.quien`
**Tipo:** unitario (dominio: `LecturaDeCompra`, `PoliticaDeRespuestaWhatsapp`, `TrazaDeTurno`; servicio con puertos simulados y reloj fijo) + prueba manual con el simulador
**Debe comprobar:**
- En horario, «¿cuánto cuesta el envío?» y la IA contesta `##HUMANO##` → sale «Eso lo revisa y te lo confirma una persona del equipo: ya le avisé y te responde por aquí en cuanto lo vea 💖 Mientras tanto sigo contigo…»; `pausarBot` NO se llama; marca con motivo `PREGUNTA_PARA_UNA_PERSONA`; sale 1 correo; el resumen pendiente NO se descarta; traza `IA_DESCARTADA:lo_revisa_una_persona_sin_pausa`.
- Enseguida «¿y formas de pago?» → lo contesta el bot (sin `SIN_RESPUESTA` en la traza).
- Otra pregunta que la IA no sabe justo después → «Eso también lo revisa y te lo confirma una persona del equipo, ya le avisé 💖 ¿Te ayudo con algo más? 😊» y NO sale un segundo correo.
- Es el primer mensaje de la conversación → el aviso lleva antes la presentación de Jade.
- Fuera de horario → «… Ahorita no hay una persona disponible (nuestro horario de atención es de …)…», sin pausa; la segunda vez, el corto con «Ya avisé al equipo»; correo solo si no estaba marcada.
- Conversación ya marcada con `LIMITE_DEL_DIA` o `PIDIO_UNA_PERSONA` → el motivo se conserva (`PREGUNTA_PARA_UNA_PERSONA` no lo pisa) y no sale correo.
- La IA escribe `##ESCALAR##`, o `##HUMANO##` junto con `##PEDIDO{..}##` → mismo aviso sin pausa; el pedido de la IA se descarta (M5, como antes).
- «quiero hablar con una persona», «quiero hablar con alguien», «pásame con un administrador», «¿hay alguien ahí?», «no gracias, quiero hablar con una persona», «no quiero hablar con un robot» → sin llamar a la IA: «En un momento te atendemos por aquí mismo 😊», `pausarBot`, marca `PIDIO_UNA_PERSONA` y correo; traza `SISTEMA:pidio_una_persona`.
- «un asesor, por favor» y la IA contesta `##HUMANO##` → pausa igual (traza `IA_DESCARTADA:pidio_una_persona`).
- «sí» / «sí, por favor» cuando el último mensaje del bot que SALIÓ fue «¿Te gustaría que te atienda una persona?» → pausa (traza `SISTEMA:acepto_una_persona`). «sí» después de «¿Quieres ver más opciones o prefieres que te atienda una persona?» (lleva « o »), de una pregunta sobre el horario, de «Si quieres te paso con una persona» (sin «?») o de un mensaje que no salió → NO pausa.
- NO piden una persona (no pausa): «no quiero hablar con una persona», «lo recibe otra persona», «lo recoge alguien más», «quiero 2 para una persona de 30 años», «quiero un regalo para alguien», «¿atiende alguien los domingos?». «es para otra persona, quiero hablar con un asesor» → SÍ pausa (se lee frase por frase).
- En pausa por `PIDIO_UNA_PERSONA` sin respuesta de una persona, «mejor no, sigo contigo» → `limpiarPausaVencida` true, `marcarAtencion(false)` (sin marca ni motivo) y sale «¡Claro! 😊 Aquí sigo contigo. ¿En qué te ayudo? 💖» (traza `SISTEMA:salida_de_la_pausa`); el mensaje cuenta para el límite del día. Igual con «mejor no», «sigo contigo», «ya no», «contigo está bien», «no gracias, sigo con el bot», «ya no quiero hablar con una persona», «olvídalo».
- «sigo contigo, ¿tienes moto caja?» en esa pausa → sale de la pausa y contesta la pregunta por el camino normal (sin `SEGUIMOS_CONTIGO`).
- Con `botFijoHumano` («Tomar») y «mejor no, sigo contigo» → NO vuelve: silencio, la pausa y la marca siguen, traza `SIN_RESPUESTA:conversacion_tomada_a_mano`.
- Ya contestó una persona (motivo vacío) → NO vuelve: `SIN_RESPUESTA:bot_pausado(persona_atendiendo, faltan N s)`. Pausa por `MANDO_UN_ADJUNTO` o `FALLO_EL_ASISTENTE` → NO vuelve.
- En la pausa: «mejor no, ¿tienes moto caja?», «ya no quiero la bolsa», «gracias», «ok», «no», «sigo contigo pero quiero hablar con una persona después» → NO vuelve (silencio con `bot_pausado(PIDIO_UNA_PERSONA, faltan N s)`, se descarta el resumen y la marca sigue, como antes).
- Salida pedida con el cooldown o el bloqueo activos, el límite del día gastado, un número fuera del modo de prueba (R31) o `limpiarPausaVencida` en false (la tomaron a mano en ese instante) → NO vuelve.
- Mensaje dentro del cooldown de 45 s → `SIN_RESPUESTA:cooldown_45s(faltan N s)`, sin IA y sin contar el mensaje; `TrazaDeTurno.quien` → «SISTEMA (no contestó: cooldown_45s(…))». Bloqueo de 30 h → `SIN_RESPUESTA:bloqueo_30h(faltan X h Y min)`. `motivoDelBloqueo` sin nada activo → «sin_bloqueo».
- Límite del día: el primer mensaje que lo pasa → `SISTEMA:limite_del_dia` y el aviso; los siguientes → `SIN_RESPUESTA:limite_del_dia(20 mensajes en 12 h, ya se le avisó)`.
- Reenvío de Meta → `SIN_RESPUESTA:mensaje_repetido`; ventana de 24 h cerrada → `SIN_RESPUESTA:ventana_24h_cerrada`; modo de prueba desde el 2.º mensaje → `SIN_RESPUESTA:modo_de_prueba`; respuesta de pedido vacía → `SIN_RESPUESTA:pedido_sin_texto`; excepción → con la ventana abierta `SISTEMA:pedir_que_lo_repita(excepcion)` y contesta, con la ventana cerrada `SIN_RESPUESTA:excepcion_y_ventana_cerrada`.
- «hola» o un emoji sueltos sin `##FAREWELL##` de la IA → `registrarEntendido` (no cuentan como «no entendido»). Los mismos dentro de los 45 s después de un `##FAREWELL##` → silencio con `cooldown_45s` (decisión del dueño: el anti-abuso se queda).

### 2026-12-03 — Simulador de WhatsApp (QA): cada turno dice cuántos tokens gastó en la IA
**Dónde:** `ChatbotBase.llamarProveedor` (lee `usage` de la respuesta; contadores `TOKENS_ENTRADA`, `TOKENS_SALIDA`, `LLAMADAS_IA`) y `WhatsappSimuladorController.mensaje` (campo `tokens` = `entrada`, `salida`, `total`, `llamadasIa` del turno)
**Tipo:** prueba manual con el simulador (solo existe con el simulador habilitado; no cambia ninguna respuesta del bot)
**Debe comprobar:**
- Un turno que contesta el SISTEMA sin IA (ej. «quiero 2 del código …») → `tokens.total` = 0 y `llamadasIa` = 0.
- Un turno que contesta la IA («hola») → `tokens.total` > 0, `entrada` mayor que `salida`, `llamadasIa` ≥ 1.
- Dos turnos seguidos no se mezclan: cada uno trae solo lo suyo.
- Si el proveedor no manda `usage`, los tokens salen 0 pero `llamadasIa` cuenta (no truena).

### 2026-12-03 — WhatsApp: «¿por qué dice 500 tachado y 400?» lo contesta el SISTEMA (la IA decía «aún no cumples la meta» con el precio de campaña ya aplicado)
**Dónde:** `PedidoPorWhatsappService.alPreguntarPorSuMeta` (patrón `PREGUNTA_PRECIO_TACHADO`) y `TextosDePedido.explicacionPrecioTachado`
**Tipo:** unitario (servicio con puertos simulados) + prueba manual con el simulador / teléfono real
**Debe comprobar:**
- Carrito con un juguete de campaña y meta cumplida (precio «~$500~ → *$400*»), cliente: «¿por qué dice 500 tachado y 400 cada uno?» → contesta el sistema: precio regular tachado, el de negrita es el de campaña porque ya cumplió; sin montos de la meta; no contesta la IA.
- Carrito con precio por cantidad (grupo) y sin campaña → dice «precio por cantidad».
- Con los dos precios → dice «precio de campaña y precio por cantidad» y que se cobra el más bajo.
- Carrito sin ningún precio especial (o Ir pagando, que nunca lleva campaña) → «no llevas ningún precio especial»; nunca promete un descuento.
- Carrito vacío o texto sin «tachado» / «por qué … cada uno» → no interviene (sigue la IA o el flujo normal).
- «¿ya cumplí la meta?» sigue contestando metaCumplida / metaNoCumplida como antes.

### 2026-12-03 — WhatsApp: `reglaParaVer` refuerza que un tipo de producto SIEMPRE usa ##LISTAR## (la IA a veces escribía la lista sola)
**Dónde:** `ChatbotWhatsappService.reglaParaVer`
**Tipo:** prueba manual con el simulador (la IA no es determinista: repetir cada caso ≥ 5 veces con números nuevos)
**Debe comprobar:**
- «carritos», «bolsas», «qué juguetes tienes», «algo para niños» → en todas las repeticiones contesta el sistema («Esto tengo para ti…»), nunca la IA con una lista escrita por ella (antes ~3 de 7 veces la IA escribía «hot wheels $60…»).
- Con la lista del sistema, «camioneta friccion» → pregunta entre las dos CAMIONETA FRICCION ($100 y $500).
- Con pedidos apagados la regla no se manda (sin cambio).

### 2026-12-03 — WhatsApp: un nombre nuevo con una elección esperando ya no repite las opciones (hallazgo de la prueba 3 del simulador)
**Dónde:** `PedidoPorWhatsappService.otroArticuloPorNombre` (llamado desde el bloque de la elección pendiente), `resolverPorNombre`, `buscarPorNombreQueSeOfrece` (extraídos de `alBuscarArticuloPorNombre`)
**Tipo:** unitario (servicio con catálogo simulado) + prueba manual con el simulador
**Debe comprobar:**
- Elección pendiente [LANCHA CARROS] + «camioneta friccion» → el sistema busca CAMIONETA FRICCION (un artículo → «¿Es este?»; dos → pregunta cuál). Antes repetía «¿cuál de estas quieres? 1) LANCHA CARROS».
- Elección pendiente + «1», «el segundo», «la lancha» → sigue eligiendo de la lista.
- Elección pendiente + «sí», «ese», «cualquiera» → se repiten las opciones (máx. 2 veces), como antes.
- Texto que coincide con un artículo que YA es una opción → no se suelta la elección.
- Nombre sin coincidencia («zzzzz») o categoría con más de 3 artículos («bolsas») → se repiten las opciones / sigue la IA.
- «es todo», un código de barras, «campaña», «carrito» o «quiero una persona» con elección pendiente → no pasan por esta búsqueda.

### 2026-12-03 — WhatsApp: pasada de texto del prompt (FAREWELL, «no aparece = agotado», foto, cantidad, un solo pedido)
**Dónde:** `ChatbotWhatsappService.REGLAS_WHATSAPP`, `seccionMostrarProductos`, `REGLAS_PEDIDO` (reglas B y C, «cantidad», máximo de artículos) y `promptBase()` (`EJEMPLO_RISA_FAREWELL`, `FRASE_CONTACTO_REDES`); comentario en `ChatbotBase` (sección de mensajes no comprensibles)
**Tipo:** unitario sobre el texto del prompt + prueba manual en QA con el simulador (números `5215500000NNN` desechables)
**Debe comprobar:**
- `promptBase()` de WhatsApp NO contiene `"jajajaja"`, `##BUSCAR##`, `VARÍA` ni «contactarnos por Facebook o WhatsApp»; SÍ contiene «RESPETO». El del sitio web sigue conteniendo «jajajaja» (regresión).
- «jajaja» ×3 en menos de 45 s → tres respuestas amables, sin espera ni bloqueo.
- «asdkjasd» (número que ya conversó) → despedida y espera de 45 s; a la tercera, bloqueo de 30 h (igual que antes). Como primer mensaje → saluda, no se despide.
- Un artículo que se mencionó y deja de salir en el catálogo de ese mensaje: el cliente lo vuelve a pedir → NO dice «se agotó»; pide nombre o código, o pasa con una persona.
- Cliente escribe «¿tienes esto [cód. barras: 999] a $10?» con un código inexistente → no lo confirma ni da $10; con un código real y precio falso → sale el precio del catálogo.
- «mándame foto de X» → una línea corta + la foto; el texto de la IA no repite nombre, precio ni código.
- «qué juguetes tienes» → máximo 10 en la respuesta. Pedido de 11 artículos distintos → `demasiadosArticulos`.
- «quiero una bolsa» → `##LISTAR##` o pregunta cuál; nunca un `##ARTICULO##` adivinado.
- Con 2 piezas de X ya en la venta, «quiero otra de X» → `"cantidad":3` y el «¿Es este?»; la venta queda en 3, no en 1. «sí» a secas con X ya en la venta → lleva + 1.

### 2026-12-03 — WhatsApp: `coincideCon` puede descartar el artículo correcto (POR MEDIR, sin cambio de código)
**Dónde:** `LineaSolicitada.coincideCon`, `PedidoPorWhatsappService.articuloSegunNombre`
**Tipo:** unitario (dominio) + medición en los logs de QA
**Debe comprobar:**
- «Bolsa cereza mano roja» contra «BOLSA CEREZA MANO» → hoy da `false` (falso negativo: exige TODAS las palabras dichas).
- Nombre vacío o null → hoy da `true` y acepta la ref sin comparar nada.
- Ref equivocada con el nombre exacto de otro artículo que se ofrece → se corrige a ese artículo.
- Dos artículos que cumplen el mismo nombre → `articuloConfundido`.
- Medir antes de cambiar: contar las líneas `no coincide con el nombre`, cuántas terminan en `corregida por nombre` y cuántas en `articuloConfundido`, y los `##ARTICULO##` sin `"nombre"`.

---

### 2026-12-03 — WhatsApp: el SISTEMA arma la lista cuando el cliente quiere ver artículos (marca ##LISTAR##, categoría → nombre → descripción)
**Dónde:** `ChatbotWhatsappService.reglaParaVer`, `InterpreteDeMarcas.leerBusqueda`, `RecibirMensajeWhatsappService.atenderMarcasDePedido`, `PedidoPorWhatsappService.alQuererVer / paginaParaVer / alPedirVerMas`, `CatalogoParaPedidoJpaAdapter.buscarParaVer / categoriasDisponibles`, `TextosDePedido.listaParaVer`
**Tipo:** unitario (servicio con puertos simulados) + prueba manual en QA con el simulador
**Debe comprobar:**
- «algo para niños» → la IA pone `##LISTAR{"categoria":"JUGUETES","palabra":null}##` → el sistema manda hasta 5 artículos de JUGUETES con nombre, precio y código reales (los que se ofrecen hoy); el texto de la IA no sale.
- «carritos» → categoría JUGUETES + palabra «carritos»: primero los que traen «carritos» en el nombre, después los que la traen en la descripción/marca/color.
- Categoría que no existe → se busca solo por palabra (no se inventa categoría). Sin categoría ni palabra → «De momento no encontré eso…».
- Nada con esa palabra dentro de la categoría → lista de la categoría con «No encontré justo eso… pero esto sí lo tengo».
- «ver más» / «más» / «muéstrame más» después de una lista con más de 5 → siguientes 5, sin repetir; sin lista previa → lo atiende la IA como antes; «más barato» NO cuenta como «ver más».
- Después de la lista, «el 2», el nombre o el código → pasa por el «¿Es este?» de siempre; nada entra al carrito sin confirmar.
- Dos artículos con el mismo nombre en la lista (ej. CAMIONETA FRICCION $100 y $500): se eligen por número o código, nunca se cambian por otro.
- A los 30 min sin escribir, «ver más» ya no funciona (`ultimaBusqueda` caduca).
- Con pedidos apagados (`pedidos == null`) la IA NO recibe la regla de ##LISTAR## y sigue como antes.

### 2026-12-03 — WhatsApp: candado de «nombre ajeno» (la IA juntaba el nombre de un artículo con el código de otro)
**Dónde:** `LecturaDeCompra.sinLineasConNombreAjeno`, `LineaSolicitada.mencionaAlgoDe`, `PedidoPorWhatsappService.quitarLoQueNoSeOfrece` (log `guardian=NOMBRE_AJENO`)
**Tipo:** unitario (dominio y servicio con catálogo simulado)
**Contexto:** chat real del dueño del 2026-12-02: la IA listó «Camioneta friccion, $500, código 8151010001609» y ese código es de «LANCHA CARROS».
**Debe comprobar:**
- «1. Camioneta friccion, $500, código de barras: X» donde X es de «LANCHA CARROS» → esa línea se quita; las demás se quedan.
- Formato en varias líneas («3. **Bolsa mala**» / «Precio: $9» / «Código de barras: X» con X de «LANCHA CARROS») → se quitan las tres líneas, no solo la del código.
- Nombre correcto («Hot wheels azul» con el código de HOT WHEELS AZUL) → no se toca.
- Nombre abreviado («Bolsa» por «BOLSA CARTERA CAFE») → no se toca (comparte una palabra).
- Código con varias opciones (2 artículos con el mismo código) → no se juzga.
- Línea del código sin ningún nombre arriba → no se juzga.
- Si se quitan todas las líneas de artículos → respuesta «nada para ofrecer», no «Aquí tienes…» vacío.

---

### 2026-12-03 — WhatsApp: «es todo» con una confirmación esperando y el carrito vacío ya no la pierde

**Qué se hizo:** si el sistema espera el «sí» de «¿Es este el que quieres?» y el cliente dice «es todo» sin llevar nada en el carrito, se repite la pregunta (sin contar intento) y la confirmación sigue viva. Antes se soltaba, salía «Todavía no llevas ningún artículo» y el «sí» siguiente lo atendía la IA («¿Quieres agregar 1 pieza…?»).
**Dónde vive:** `PedidoPorWhatsappService.alRecibirCodigoDeBarras` (bloque de `porConfirmar`).
**Tipo:** unitario (servicio con puertos simulados) + simulador.

**Debe comprobar:**
- [ ] Confirmación pendiente, carrito vacío, «es todo» → repite «¿Es este…? sí / no» y la confirmación sigue; «sí» después → pide piezas o agrega (lo hace el sistema, `quien` = SISTEMA).
- [ ] Confirmación pendiente con artículos ya en el carrito, «es todo» → como antes (se suelta y se muestra el carrito).
- [ ] «no» sigue siendo negación («Entonces, ¿cuál…?»), no «es todo».

---

### 2026-12-03 — WhatsApp Paso 4: «¿Tienes X?» lo contesta el buscador del sistema, no la IA

**Qué se hizo:** «¿Tienes la bolsa cartera café?», «¿hay pantalón negro?», «¿manejan carteras coach?» (tienes/tienen/hay/manejas/manejan/venden/vendes/trabajas, hasta 12 palabras) pasan por la misma búsqueda por nombre que «quiero X»: un resultado → «¿Es este el que quieres?»; varios (hasta 3) → opciones numeradas con precio y código; nada claro → sigue la IA. Una sola palabra («¿tienes bolsas?») se deja a la IA (es explorar). El sistema escribe las listas, así que ya no salen códigos inventados ni artículos repetidos.
**Dónde vive:** `LecturaDeCompra.preguntaSiHay`; `PedidoPorWhatsappService.alBuscarArticuloPorNombre`; `RecibirMensajeWhatsappService` (condición de la búsqueda por nombre); `BusquedaDeArticulos` (palabras sin valor: manejas, venden…).
**Tipo:** unitario (dominio) + simulador de QA con la IA real.

**Debe comprobar:**
- [ ] `preguntaSiHay`: «Tienes la Bolsa cartera Cafe?» → true; «hay pantalón negro» → true; «manejan carteras coach» → true; «quiero una bolsa» → false; texto de más de 12 palabras → false; null → false.
- [ ] «Tienes la Bolsa cartera Cafe?» (2 coincidencias) → «Encontré 2 opciones parecidas… 1) … 2) …» con código; «1» → «¿Es este el que quieres?»; «sí» → pide piezas.
- [ ] «Tienes la Bolsa cerezas Blanca?» (1 coincidencia) → «¿Es este el que quieres? 💖» (sin que la IA escriba nada).
- [ ] «¿Tienes bolsas?» → no entra el sistema, contesta la IA (una palabra). «¿Qué tienes?» / «¿tienes catálogo?» → IA (estaNavegando).
- [ ] «¿Tienes envíos a Puebla?» → sin coincidencia en el catálogo → IA. Más de 3 coincidencias → IA.
- [ ] Con una confirmación, elección o cantidad pendiente, «¿tienes X?» no las pisa (sigue pendiente lo anterior).
- [ ] Un artículo sin stock o que no se ofrece no aparece en las opciones (`seOfrece`).

---

### 2026-12-03 — WhatsApp Paso 2: la IA ve lo que el sistema espera (foco de compra)

**Qué se hizo:** a lo que la IA recibe en cada turno se le agrega «LO QUE EL SISTEMA ESTÁ ESPERANDO AHORA»: artículo por confirmar (con su ref y las piezas ya dichas), opciones numeradas mostradas (con su ref) o piezas esperadas. Se arma al vuelo con los datos que ya se guardan en `whatsapp_estado_compra`: sin clave ni migración nueva. Le dice que no repregunte piezas ya dichas y que no elija opción por el cliente.
**Dónde vive:** `PedidoPorWhatsappService.loQueEsperaElSistema` (llamado desde `contextoParaElModelo(long, String)`).
**Tipo:** unitario (servicio con puertos simulados) + simulador de QA con la IA real.
**Límite conocido:** el estado pendiente no tiene caducidad por hora (se suelta al contestar otra cosa o por el barrido de días); falta decidir un vencimiento de horas.

**Debe comprobar:**
- [ ] Artículo por confirmar con cantidad dicha (2) → el contexto trae «Le mostró este artículo… [ref N]. Ya dijo 2 pieza(s): NO se las vuelvas a preguntar».
- [ ] Sin cantidad dicha → «Todavía NO dijo cuántas piezas».
- [ ] Opciones numeradas pendientes → trae «1) … [ref a] 2) … [ref b]» y «NO elijas tú una opción».
- [ ] Esperando piezas → «Espera cuántas piezas quiere de X».
- [ ] Sin nada pendiente → no aparece la sección. Si falla la lectura del estado → el contexto sale igual, sin la sección.
- [ ] Simulador: tras mostrar opciones, «¿cuál me recomiendas?» → la IA no elige la 1 por su cuenta ni agrega nada; tras «quiero 2 de la cerezas» → nunca pregunta «¿cuántas piezas?».

---

### 2026-12-03 — WhatsApp Paso 0: el bot ya no se pierde con respuestas libres (opciones, «una», 👍, etiqueta `quien`)

**Qué se hizo:** (1) Si el sistema espera que el cliente elija una opción numerada y contesta algo corto que no elige ninguna («sí», «ese», «cualquiera»), ya NO se suelta la espera ni la IA elige la opción 1: el sistema repite las opciones (máximo 2 veces; a la tercera se suelta como antes). (2) «Quiero una bolsa» / «un pantalón» cuentan como 1 pieza en la búsqueda por nombre, para no volver a preguntar «¿cuántas piezas?». (3) 👍 👌 ✅ 🙌 solos valen como «sí». (4) Las opciones por nombre muestran el código de barras de cada una. (5) La etiqueta `quien` del simulador dice «SISTEMA (tras consultar a la IA)» cuando la traza es `IA, SISTEMA:pedido`.
**Dónde vive:** `PedidoPorWhatsappService` (bloque «R34: el cliente está contestando cuál…», `reintentosDeEleccion`, `codigoEnOpcion`); `TextosDePedido.repiteOpciones`; `BusquedaDeArticulos.extraer`; `LecturaDeCompra.esAfirmacion`; `TrazaDeTurno.quien`.
**Tipo:** unitario (dominio) + simulador de QA con la IA real.
**Tests existentes que quedaron viejos:** ninguno conocido (`mvn -q compile` pasa).

**Debe comprobar:**
- [ ] Opciones numeradas mostradas; cliente dice «sí» → texto «Para no equivocarme, ¿cuál de estas quieres?…» con las mismas opciones y precios (no agrega nada, no elige la 1). La espera sigue viva.
- [ ] Mismo caso 3 veces seguidas («sí», «ese», «ok») → repite 2 veces; a la 3.ª se suelta la espera y sigue la conversación normal.
- [ ] Con opciones mostradas: «2», «la segunda», «la rosa» → elige bien y se limpian los reintentos. «es todo», «mi carrito», «una persona», un código de barras o un mensaje de más de 8 palabras → se suelta la espera como antes (no se repiten opciones).
- [ ] `BusquedaDeArticulos.extraer("quiero una bolsa cartera")` → texto «bolsa cartera», cantidad 1; «quiero 3 bolsas» → 3; «quiero dos y una» → 2; «una» sola → texto vacío.
- [ ] «quiero una bolsa cartera café» (un solo resultado) → confirma «¿Es este el que quieres?» con cantidad 1 y NO pregunta «¿Cuántas piezas?».
- [ ] Al confirmar el artículo: «👍», «👍🏽», «👌», «✅» → cuenta como «sí». «👎» o «👍 pero en rojo» → NO cuenta como «sí».
- [ ] Opciones por nombre: cada renglón termina en « — código: X» si el artículo tiene código; sin código, sin esa parte.
- [ ] Simulador: turno con traza `IA, SISTEMA:pedido` → `quien` = «SISTEMA (tras consultar a la IA)»; solo `SISTEMA:pedido` → «SISTEMA»; `IA_DESCARTADA…` sigue ganando.

---

### 2026-12-01 — WhatsApp: la identidad (quién pide y quién recibe) la pregunta el SISTEMA con pasos fijos (R35)

**Qué se hizo:** después del «sí» al carrito, el sistema (no la IA) pregunta: «¿Tú haces el pedido y tú mismo lo recibes?» → (si no) nombre de quien recibe → nombre → (una palabra) ¿segundo nombre? / (varias palabras) ¿ya vienen tus apellidos? → ¿quieres darnos tus apellidos? → paterno → materno. Al terminar confirma lo anotado y pregunta el lugar de entrega; la IA sigue con lo demás. En la marca `##PEDIDO##` el sistema sobrescribe nombre, segundo nombre, apellidos y quién recibe. La IA ya no ve el nombre de pedidos anteriores y sus preguntas de nombre/apellidos/quién recibe se quitan.
**Dónde vive:** `IdentidadDelPedido`, `PasoDeIdentidad`, `PreguntasDeIdentidad` (dominio, Java puro); `PedidoPorWhatsappService.alDarSuIdentidad / aplicarIdentidad / sinPreguntasDeIdentidad / proponer / contextoDeIdentidad / vaciarVenta / descartar / crear`; `RecibirMensajeWhatsappService.atenderConElBot`; textos en `TextosDePedido` (sección R35); `SolicitudDePedido.conIdentidad`; `BorradorDePedido.nombreCompleto`; `ValidadorDeSolicitud.MIN_LETRAS` 3 → 2; `ChatbotWhatsappService.REGLAS_PEDIDO`.
**Tipo:** unitario (dominio `PreguntasDeIdentidad` sin puertos; servicio con puertos simulados) + QA con la IA real.
**Tests existentes que quedaron viejos:** ninguno (no hay tests de estas clases; `mvn -o test-compile` pasa).

**Debe comprobar:**
- [ ] Carrito con 1 artículo, carrito mostrado, cliente «sí» → «¡Perfecto! 💖 Ahora unos datos para tu pedido.» + «¿Tú haces el pedido y tú mismo lo recibes? Responde *sí* o *no* 😊». Sin artículos en la venta, o sin haber visto el carrito → NO arranca (R34).
- [ ] Mismo que recibe: «sí» → «¿Cuál es tu nombre? Solo tu primer nombre…»; «Abel» → «Gracias, Abel 💖 ¿Tienes segundo nombre?»; «sí, Tiburcio» → «¿Quieres darnos tus apellidos?…»; «sí» → «¿Cuál es tu apellido paterno?»; «Felipe» → «¿Y tu apellido materno?…»; «no tengo» → completa: nombre=Abel, segundoNombre=Tiburcio, apellidoPaterno=Felipe, apellidoMaterno vacío, recibe=«Abel Tiburcio Felipe», y el mensaje «¡Gracias! 💖 Anoté: • Pedido a nombre de: Abel Tiburcio Felipe • Lo recibe: Abel Tiburcio Felipe» + lugares de entrega del catálogo.
- [ ] Otra persona recibe: «no, lo recibe María López» → toma «María López» como quien recibe y pregunta el nombre de quien pide («Gracias 💖 Ahora tus datos…»). «no, lo recibe mi mamá» → pregunta «¿Cómo se llama la persona que lo recibe?» (no guarda «mi mamá»).
- [ ] Sin segundo nombre: «no» → pasa a apellidos. Escribe el segundo nombre directo («Tiburcio») en vez de «sí» → se guarda.
- [ ] Sin apellidos: «no» → completa sin preguntar más; apellidos quedan vacíos (en el cliente sin registro NULL) y NO se vuelven a preguntar.
- [ ] Varias palabras en el nombre («abel tiburcio felipe»): NO se parte; se guarda «Abel Tiburcio Felipe» en `nombre` y se pregunta «¿Ahí ya vienen tus apellidos?»; «sí» → completa (sin segundo nombre ni apellidos); «no» (ej. «Juan Pablo») → no pregunta segundo nombre, sí pregunta apellidos.
- [ ] Apellido con partículas «De la Cruz» → se acepta tal cual. «José-María», «O’Neil» → se aceptan.
- [ ] Nombre inválido: «Abel1», «@@», «x» (1 letra), más de 60 caracteres, «quiero ver la foto» → «Perdón, no pude anotarlo así 🙈 Escríbelo solo con letras…» + la misma pregunta (no avanza).
- [ ] Respuesta fuera de lugar: «¿para qué lo necesitas?» → «Con gusto te ayudo con eso en cuanto terminemos de anotar tu nombre 😊» + la misma pregunta. «espera» / «un momento» → «Claro, aquí te espero 😊…» + la misma pregunta. Sí/no que no se entiende → «Perdón, no te entendí 🙈» + la misma pregunta.
- [ ] Se va a otra cosa a la mitad: «quita la bolsa», «vaciar», «cancelar», un código de barras (4+ dígitos), «quiero otro…», «una persona» → la máquina queda en pausa (conserva lo dado), el mensaje lo atiende el flujo normal. Al volver a ver el carrito y decir «sí» → «Sigamos con tus datos 😊» + la PRIMERA pregunta que falta (no repite lo ya dado).
- [ ] `##VACIAR##` a la mitad → se olvida la identidad; el siguiente «sí» al carrito empieza desde «¿Tú haces el pedido…?».
- [ ] Al crear el Apartado → se olvida la identidad (el siguiente pedido vuelve a preguntar). Una persona toma la conversación / el bot se pausa → queda en pausa sin perder lo dado. Pasadas 12 h sin moverse → se olvida.
- [ ] «Me equivoqué en el nombre» (a la mitad o ya completa, con el carrito aceptado) → empieza de nuevo desde la primera pregunta.
- [ ] No volver a pedir lo ya dado: con la identidad completa, la IA recibe «DATOS YA CONFIRMADOS POR EL SISTEMA…»; si aun así escribe «¿Cuál es tu nombre completo?» o «¿Quién lo recibe?», esa oración se quita de su respuesta; si no queda nada sale «Tu nombre y quién lo recibe ya quedaron anotados 💖 ¿Seguimos con lo que falta de tu pedido?».
- [ ] `##PEDIDO{"nombre":"Otro","recibe":"Otro",...}##` con la identidad completa → el resumen y el Apartado usan los del sistema (nombre, segundo nombre, apellidos, quien recibe), no los de la IA. «Contacto:» del resumen muestra el nombre completo.
- [ ] `##PEDIDO##` con la identidad incompleta: venta vacía → «Antes de pedirte cualquier dato, primero elegimos tus artículos…»; con artículos sin carrito mostrado → se muestra el carrito; con carrito mostrado → arranca (o retoma) la identidad. Nunca sale un resumen sin identidad.
- [ ] Nombre de 2 letras («Bo») pasa `ValidadorDeSolicitud` (antes pedía 3).
- [ ] El contexto de la IA ya NO trae el nombre de un pedido anterior (solo el correo enmascarado).
- [ ] (QA, IA real) el caso de la queja: dar «Abel Tiburcio Felipe» → no se le vuelve a pedir segundo nombre ni apellidos en ningún momento hasta el resumen.

---

### 2026-11-30 — Campaña: campo «descripción» (back, front y bot) y anuncio solo al saludar con ventana configurable

**Qué se hizo:** `campana.descripcion` (TEXT NULL, 3000 letras) en dominio, entidad, request/response y formulario de Campañas; el bot la usa tal cual. El anuncio de la campaña solo al saludar (o primer mensaje) y fuera de la ventana (`whatsapp.bot.campana-ventana-minutos`: 6 h prod, 2 min QA).
**Dónde vive:** `Campana`, `CampanaEntidad`, `CampanaRequest/Response`, `CampanasJpaAdapter`, `AdministrarCampanasService`; front `campanas.component.html/ts`, `campanas.service.ts`; bot `ContextoDeCampana.esSaludo/bloque`, `RecibirMensajeWhatsappService`.
**Migración:** `migration_campana_descripcion.sql` probada DOS veces en MariaDB 10.11 desechable (columna creada, datos intactos). **Hay que correrla ANTES de subir el back** (la entidad ya mapea la columna).
**Tests existentes:** `Campana` conserva su constructor de 7 argumentos, así que los tests viejos de campañas siguen compilando (`mvn test-compile` sin errores); no se tocaron.

**Debe comprobar:**
- [ ] Crear/editar una campaña con descripción larga (acentos, emojis, saltos de línea) → se guarda y se vuelve a ver igual; con 3001 letras → error claro; vacía → se guarda como sin descripción.
- [ ] Duplicar una campaña conserva la descripción.
- [ ] «hola» con ventana vencida → el bot menciona la campaña en una línea con lo que dice la descripción; «tienes bolsas?» (pregunta) → NO la menciona; «hola» otra vez antes de 2 min (QA) → NO la repite; pasados 2 min → la vuelve a mencionar.
- [ ] «explícame la campaña» → dice la descripción del dueño tal cual + nombre, fechas, meta y juguetes; no agrega beneficios. Sin descripción → solo esos datos.
- [ ] En producción la ventana vale 6 h (variable sin definir = 360).

---

### 2026-11-29 — WhatsApp: fotos y código de barras de los artículos (R27), y la campaña se anuncia si no se le ha mencionado

**Qué se hizo:** `##FOTO{"ref":N}##` → el sistema manda la foto con nombre, precio y código de barras; el catálogo de WhatsApp trae siempre `[ref]` y `[cód. barras]`; la campaña se anuncia cuando en las últimas 6 h el bot no se la ha mencionado (antes se medía desde su mensaje anterior); el texto de campaña dice «usa SOLO estos datos, no inventes».
**Dónde vive:** `FotosDeArticuloJpaAdapter`, `FotoDeArticulo`, `InterpreteDeMarcas.leerFotos`, `RecibirMensajeWhatsappService.enviarFotos/noSeLeHaMencionadoLaCampana`, `ChatbotWhatsappService` (catálogo, `seccionMostrarProductos`, `SIN_DATOS_INTERNOS_WHATSAPP`), `ContextoDeCampana`.
**Probado con un programa temporal** (marcas, pie de la foto, textos). **No probado:** el envío real de la imagen a Meta (¿Meta alcanza la liga `…/mis-productos/v1/imagenes/file/{id}` de QA? ¿pesa menos de 5 MB?) ni lo que dice la IA.

**Debe comprobar:**
- [ ] «me gustaría una foto de la cartera Coach de $400» → llega la foto con «nombre / Precio: $400 / Código de barras: …». Con artículos parecidos, el bot pregunta cuál (no adivina).
- [ ] Pide fotos de 5 artículos → llegan máximo 3.
- [ ] Un artículo sin imagen, sin stock o deshabilitado → no sale foto y el bot lo dice sin inventar.
- [ ] La foto no pesa más de 5 MB / el formato lo acepta Meta; si falla, queda `FALLIDO` en el historial con el motivo y el texto del bot sí salió.
- [ ] Al mostrar un artículo el bot da su código de barras (el del catálogo); en artículos sin código no inventa ninguno.
- [ ] «hola» (con campaña vigente y sin que se le haya mencionado en 6 h) → menciona la campaña en una línea y ofrece explicarla; ya mencionada → no la repite.
- [ ] «explícame la campaña» → dice SOLO nombre, fechas, meta, juguetes con su precio y la regla; ante algo que no está (otro descuento, regalo…) → «una persona te lo confirma».
- [ ] Nunca se ve `##FOTO…##`, `[ref N]` ni `[cód. barras: …]` repetido de forma rara.

---

### 2026-11-29 — WhatsApp: la campaña se menciona al saludar / al volver, y texto de «fuera de horario» (R25, R12)

**Qué se hizo:** `ContextoDeCampana` se manda siempre que haya campaña vigente (con o sin pedidos); visita nueva = primer mensaje o 6 h+ sin escribir. El texto de «fuera de horario» promete que ya se avisó al equipo y que le responderán.
**Dónde vive:** `ContextoDeCampana`, `RecibirMensajeWhatsappService.contextoDeCampana/haceMuchoQueNoEscribia`, `CerebroWhatsappPort`/`CerebroWhatsappAdapter`, `ChatbotWhatsappService.responder`, `PoliticaDeRespuestaWhatsapp.fueraDeHorario*`, `seccionHorario`.
**Probado con un programa temporal** (textos y bloques); falta con la IA real.

**Debe comprobar:**
- [ ] «hola» con campaña vigente → saluda, contesta y en UNA línea menciona la campaña y pregunta si quiere que se la expliquen; con «sí, explícamela» la explica; con otra cosa, sigue normal sin insistir.
- [ ] El mismo cliente escribe de nuevo menos de 6 h después → NO vuelve a ofrecerla; escribe otra vez después de 6 h o más → la vuelve a mencionar.
- [ ] Con campaña vigente, «¿tienen campañas?» → la describe (NO «no hay campañas disponibles»). Apagar la campaña (o salirse de fechas) → «ahorita no hay ninguna campaña» sin inventar. Si el dominio de campañas no se puede consultar → no afirma nada y pasa a una persona.
- [ ] Sin campaña vigente → no la ofrece por su cuenta. Con el bot de pedidos APAGADO → la menciona igual y, para comprar, lo pasa con una persona.
- [ ] «pásame con una persona» fuera de horario → «ya le avisé al equipo… te responde por aquí»; llega UN correo; si insiste, «Ya avisé al equipo…» sin repetir «no hay nadie» y sin otro correo.
- [ ] Dentro de horario → «en un momento te atiende una persona» y correo + sobre.

---

### 2026-11-29 — WhatsApp: etiqueta «WhatsApp» en los pedidos, «Ver conversación» y caducidad de ventas en curso

**Qué se hizo:** la tarjeta de Mis pedidos trae `origenWhatsapp` (observaciones «Pedido hecho por WhatsApp +…»); `GET /v1/whatsapp/conversaciones/por-telefono/{telefono}`; un barrido diario (4:15 a.m. México) borra ventas en curso con `whatsapp.bot.venta-en-curso-dias` (7) días sin moverse.
**Dónde vive:** `TarjetasDePedidoLector` (SQL, **no probado en MySQL real**), `PedidoQuery.origenWhatsapp`, `AdministrarConversacionesService.conversacionPorTelefono`, `VentasEnCursoJdbcAdapter.borrarSinMovimientoDesde`, `VentasEnCursoCaducidadJob`.

**Debe comprobar:**
- [ ] Mis pedidos: el pedido hecho por el bot sale con «💬 WhatsApp» y «Ver conversación»; uno hecho en Venta directa o por el cliente en la tienda NO.
- [ ] «Ver conversación» abre Sistema → WhatsApp con ESA conversación seleccionada; un número que nunca escribió → aviso «todavía no tiene una conversación», sin pantalla en blanco.
- [ ] Un usuario sin la pantalla `admin/whatsapp` no ve el botón y el endpoint le da 403.
- [ ] La lista de pedidos (con filtros, páginas y caché de 120 s) sigue igual de rápida y sin errores con el campo nuevo.
- [ ] Caducidad: con `venta-en-curso-dias=7`, lo guardado hace 8 días se borra a las 4:15 y lo de hace 2 días no; con 0 no se borra nada; el cliente que vuelve después de que se borró empieza de cero sin error.

---

### 2026-11-29 — WhatsApp: aviso para el icono de sobre (R26) y correo urgente de cancelación

**Qué se hizo:** `GET /v1/whatsapp/pendientes` (cuántas conversaciones esperan a una persona + si es horario de atención) y el correo de cancelación ahora dice URGENTE.
**Dónde vive:** `AdministrarConversacionesService.pendientes`, `ClientesWhatsappPort.contarQueRequierenAtencion`, `WhatsappConversacionesController.pendientes`, `NotificacionesDePedidoCorreoAdapter.cancelacionAlAdministrador`.

**Debe comprobar:**
- [ ] Sin conversaciones marcadas → `cantidad 0`, `mostrarIcono false`.
- [ ] Una marcada y hora DENTRO del horario → `mostrarIcono true`; la misma FUERA del horario → `mostrarIcono false` (y el correo ya salió).
- [ ] Sin horario configurado → se trata como dentro de horario.
- [ ] Marcada «botón Cerrar negocio» pero la hora dentro del horario → `mostrarIcono true` (el botón no cuenta).
- [ ] «Marcar atendida» o contestar → `cantidad` baja y el icono se apaga.
- [ ] Sin la pantalla `admin/whatsapp` → 403.
- [ ] Cancelación: el correo llega con asunto «URGENTE — WhatsApp: … pide cancelar el pedido #N».

---

### 2026-11-28 — WhatsApp: campaña en el bot (R25)

**Qué se hizo:** con campaña vigente el bot la explica, valida por el número de WhatsApp si ya cumplió la meta, muestra precios con línea solo a quien cumplió, pregunta el aviso de privacidad y manda `campana.aceptaPrivacidad` a la venta para crear el QR.
**Dónde vive:** `CampanaParaElBotPort` / `CampanaParaElBotAdapter`, `PedidoPorWhatsappService.bloqueDeCampana`, `PedidosApartadoVentaAdapter`, `SolicitudDePedido`/`BorradorDePedido` (`aceptaPrivacidad`), `ChatbotWhatsappService` (la liga de la tienda ya se reemplaza también en el contexto).
**Probado con un programa temporal** (6 comprobaciones del bloque de campaña con un puerto falso); falta probarlo con la IA real y con una campaña real en QA.

**Debe comprobar:**
- [ ] Sin campaña vigente → el bot no menciona campañas y funciona igual.
- [ ] Con campaña → la explica UNA vez (no en cada mensaje) y dice para qué es el QR y el correo.
- [ ] Número sin compras: precio de venta, sin mencionar el de campaña. Número que ya cumplió: juguete con `~precio venta~ *precio campaña*`.
- [ ] «¿Cuánto llevo?» → el avance de ESE número; «dame el QR de María» → no lo da y pasa con una persona.
- [ ] «Sí, acepto» → se crea la persona de campaña y llega el QR por correo con el Apartado; sin aceptar → pedido sin QR.
- [ ] Cliente que ya cumplió: el Apartado sale con precio de campaña en los juguetes; el mensaje final y el ticket muestran lo real.
- [ ] El cliente nunca ve `{{TIENDA}}`, `##…##` ni `[ref N]`.

---

### 2026-11-28 — WhatsApp: venta en curso del bot (R24)

**Qué se hizo:** los artículos que el cliente confirma se guardan en `whatsapp_venta_en_curso` (persistente, sin descontar stock); al decir «es todo» el pedido usa lo guardado.
**Dónde vive:** `PedidoPorWhatsappService.agregarArticulo/vaciarVenta/hayVentaEnProgreso/proponer/contextoParaElModelo`, `VentasEnCursoJdbcAdapter`,
`InterpreteDeMarcas` (`##ARTICULO{}##`, `##VACIAR##`), `RecibirMensajeWhatsappService.atenderMarcasDePedido`, prompt `ChatbotWhatsappService.REGLAS_PEDIDO`.
**Probado con un programa temporal** (20 comprobaciones: marcas, tabla en H2 modo MySQL, límites, contexto, `proponer`); la tabla ya se creó en QA con MySQL real (2026-11-28); **falta** probarlo con la IA real y con el back desplegado en QA.

**Debe comprobar:**
- [ ] Confirmar un artículo («sí, 2 piezas») → texto «Listo, agregué 2 × … Llevas: …» y el stock NO baja.
- [ ] Más piezas que el stock, artículo sin stock, deshabilitado, sin imagen o inexistente → no se guarda y se le dice.
- [ ] Un 11.º artículo distinto → «hasta 10»; cambiar la cantidad de uno que ya estaba → se reemplaza.
- [ ] «Es todo» + datos → `##PEDIDO{"articulos":[]…}##` crea el Apartado con lo guardado y la venta en curso queda vacía.
- [ ] Otro día: vuelve a escribir → el bot le dice qué llevaba y si sigue disponible, y pregunta si sigue o empieza de nuevo; «empezar de nuevo» → `##VACIAR##` vacía.
- [ ] Un artículo guardado que se agotó antes de crear el Apartado → no se vende y se avisa.
- [ ] Con el tope de 20 mensajes pasado y una venta en curso → el bot sigue; sin venta → se detiene y llega el correo.
- [ ] Reiniciar el servidor a media venta → lo guardado sigue ahí.
- [ ] Tabla sin migrar → falla guardar y pasa a una persona (no truena el resto).
- [ ] El cliente nunca ve `##ARTICULO…##` ni `##VACIAR##` ni `[ref N]`.

---

### 2026-11-28 — WhatsApp: el correo de «necesita una persona» sale siempre (R12/R13)

**Qué se hizo:** el correo al administrador ya no depende del horario ni de que el aviso al cliente haya salido; destino propio `whatsapp.aviso-email`.
**Dónde vive:** `RecibirMensajeWhatsappService.escalar/avisarPorCorreo`, `AvisoAdministradorCorreoAdapter`.
**Debe comprobar:**
- [ ] Dentro de horario y el aviso sale → correo (como antes).
- [ ] Fuera de horario, primera vez que pide una persona → correo; la segunda insistencia (ya marcada) → sin otro correo.
- [ ] Dentro de horario pero el envío al cliente falla (131047, token) → conversación marcada Y correo.
- [ ] `WHATSAPP_AVISO_EMAIL` definido → llega ahí; sin definir → a `CHAT_ADMIN_EMAIL`; ambos vacíos → log de aviso, sin excepción.
- [ ] SMTP caído → log de error con el destino enmascarado (`c***@dominio`), sin romper la conversación.

---

### 2026-11-28 — WhatsApp: tope de 20 mensajes por día por número, con correo al administrador (R11)

**Qué se hizo:** el bot de WhatsApp tiene su propio tope: 20 mensajes por número y por día de México (reinicia a las 00:00, no bloquea).
Pasado el tope, el siguiente mensaje del cliente marca la conversación y manda UN correo al administrador por número y por día; el bot no
contesta, salvo que el cliente esté en medio de una venta (resumen esperando su «sí»).
**Dónde vive:** `ControlDeAbusoWhatsappAdapter` (contador por día, `limiteExcedido`, `primerAvisoDeLimiteDelDia`, `limiteDiario`),
`RecibirMensajeWhatsappService.atenderConElBot/limiteDelDia`, `PedidoPorWhatsappService.hayResumenEsperando`,
`AvisoAdministradorCorreoAdapter.clienteLlegoAlLimiteDelDia`.

**Debe comprobar:**
- [ ] 20 mensajes del mismo número en un día → el bot contesta los 20; el 21.º no se contesta, la conversación queda marcada y sale UN correo.
- [ ] 22.º y 23.º mensajes del mismo día → sin respuesta y sin más correos.
- [ ] Al día siguiente (00:00 de México; con reloj fijo en la prueba) → el contador vuelve a 0 y el bot contesta; si vuelve a pasar el tope, sale otro correo.
- [ ] 23:59 del lunes y 00:01 del martes (hora de México) → cuentan en días distintos, aunque estén a 2 minutos.
- [ ] Con el tope pasado y un resumen vigente esperando el «sí» → el bot contesta y el pedido se crea; sin resumen (o vencido) → no contesta.
- [ ] Dos números distintos → contadores y correos independientes.
- [ ] Sin `chat.admin-email` → no truena, solo log de aviso.
- [ ] El chat del sitio y Facebook/Instagram siguen con 200 por hora.
- [ ] `WHATSAPP_BOT_MAX_MENSAJES_POR_DIA=5` → el tope baja a 5 sin tocar código.
- Ver también: P-122, P-123 y H1 de `PRUEBAS_BOT_WHATSAPP.md` quedaron viejas (hablaban de 200 por hora).

---

### 2026-11-28 — WhatsApp: ventana de 5 min del bot y retomado automático (R10 y R23)

**Qué se hizo:** la pausa del bot pasó de 30 a 5 min (`whatsapp.bot.pausa-minutos`) y un job cada 60 s retoma las conversaciones con
pausa vencida y contesta el último mensaje del cliente sin responder.
**Dónde vive:** `RecibirMensajeWhatsappService.retomarConversacion` / `conversacionesConPausaVencida`; `WhatsappRetomarJob` y
`WhatsappProcesador.retomar/encolarRetomar` (infraestructura/entrada/rest); puertos `ClientesWhatsappPort.conPausaVencida/limpiarPausaVencida`
(UPDATE atómico en `IWhatsappClienteRepository.limpiarPausaVencida`) y `MensajesWhatsappPort.ultimoEntranteSinResponder`
(`IWhatsappMensajeRepository.entrantesSinResponder`).

**Debe comprobar:**
- Persona contesta a las 12:00 → pausa desde 12:00; mensaje del cliente a las 12:01 solo se guarda (el bot no contesta, la conversación queda marcada).
- Segunda respuesta de la persona a las 12:04 → la ventana pasa a vencer a las 12:09; el job a las 12:06 NO retoma.
- A las 12:09:01 el job retoma: el bot contesta **una sola vez** el ÚLTIMO mensaje del cliente, con los anteriores y los de la persona en el historial; `pausa_bot_desde` queda en NULL y se apaga «requiere atención».
- Dos corridas seguidas del job (o dos pods a la vez) y un reenvío de Meta del mismo `wa_message_id` no producen una segunda respuesta.
- Escalado (`##HUMANO##`) dentro de horario y nadie contesta: a los 5:01 solo se apaga la pausa, el bot no manda nada ni vuelve a escalar ni manda otro correo; la marca de atención sigue. Si el cliente escribió durante la pausa, contesta solo el último.
- «Tomar» (bot_fijo_humano): el job nunca la retoma, ni a las 2 h; tras «Devolver al bot» el bot contesta normal.
- Fuera del horario de atención el bot NO se aparta al escalar (`pausa_bot_desde` queda NULL) y el job no hace nada.
- Mensaje pendiente con ventana de 24 h cerrada: no se contesta, no se crea mensaje PENDIENTE_PLANTILLA, la pausa se apaga.
- Conversación que nunca tuvo pausa pero tiene un mensaje sin responder: el job no la toca.
- Pausa ya vencida y llega un mensaje nuevo antes de que corra el job: el bot contesta de inmediato, la marca vieja se apaga y el job no contesta de nuevo.
- La persona renueva justo después de que el job listó la conversación: el retomado no pisa la ventana (UPDATE condicionado devuelve 0).
- Con MySQL real: `IWhatsappClienteRepository.limpiarPausaVencida` devuelve 1 la primera vez y 0 la segunda; `entrantesSinResponder` con un saliente FALLIDO/PENDIENTE_PLANTILLA posterior sigue contando el entrante.

- **Sin bucle con Meta fallando:** el aviso de escalado rechazado por Meta → el bot NO se aparta, NO hay correo y el job (60 min de vueltas) no reescala ni reenvía; con un mensaje del bot (fallido) posterior al pendiente, el retomado solo apaga la pausa.
- **Marca de atención:** si el bot retoma y no contesta (bloqueo/límite por hora) la marca queda encendida; si contesta, se apaga.
- Más de 20 pausas vencidas: cada vuelta toma máximo 20 y una conversación ya encolada no se vuelve a encolar. El historial a la IA no repite el mensaje que se contesta aunque haya mensajes nuestros posteriores.

**Tests existentes que quedaron viejos:** `PRUEBAS_BOT_WHATSAPP.md` P-131 (pausa a 29:59/30:00) y P-140 (retoma a los 31 min): ahora son 5 min.

### 2026-11-26 — WhatsApp con la API de Meta (webhook, ventana de 24 h, bot y contestar a mano)
**Dónde:** `hexagonal/whatsapp` → `VentanaDe24Horas`, `PoliticaDeEnvio`, `PoliticaDeRespuestaWhatsapp`, `EnvioConVentanaService`, `RecibirMensajeWhatsappService`, `AdministrarConversacionesService`, `PlantillaWhatsapp`, `EstadoMensaje`; `WhatsappPayloadParser`, `FirmaDeMeta`, `WhatsappProcesador`, `WhatsappWebhookController`, `WhatsappCloudClient`; `ClientesWhatsappJpaAdapter`, `MensajesWhatsappJpaAdapter`; `ChatbotWhatsappService`; `SecurityConfig` (`/v1/whatsapp/**`)
**Tipo:** unitario (dominio y servicios con puertos simulados) · MySQL (SQL nativo y llave única) · controller (URL y status) · prueba real contra Meta
**Ya se comprobó el 2026-11-26 con programas desechables (no se dejaron en el repo):** dominio y servicios con puertos falsos en memoria, adaptadores JPA reales sobre H2 con la JVM en zona horaria de México, firma y lectura de un payload de ejemplo, y la migración dos veces en H2. **No** se probó contra MySQL real, ni con la aplicación completa arrancada, ni contra Meta de verdad.
**Debe comprobar:**
- [ ] Ventana: 23 h 59 min desde el último mensaje del cliente → se puede enviar libre; 24 h 00 min exactas → no; sin ningún mensaje entrante → no
- [ ] La marca del último mensaje entrante es la hora que manda Meta (`timestamp` del webhook), no la de proceso; un mensaje viejo que llega después no la mueve hacia atrás
- [ ] Mensaje entrante con más de 24 h de antigüedad → no sale mensaje libre, queda `PENDIENTE_PLANTILLA`, la conversación pide atención y **no se consulta a la IA**
- [ ] El bot tarda y la ventana se cierra mientras piensa → la respuesta no sale; queda `PENDIENTE_PLANTILLA` con el borrador
- [ ] Contestar a mano con la ventana cerrada → 409, no se llama a Meta, queda `BLOQUEADO_VENTANA` con el motivo; si el cliente vuelve a escribir (hora 25 o después) → se puede contestar libre otra vez
- [ ] Plantilla sin `WHATSAPP_METODO_PAGO_ACTIVO` → 409 `BLOQUEADO_SIN_PAGO`, no se llama a Meta; con él en `true` y fuera de la ventana → sale la plantilla
- [ ] Meta responde 400 con error 131047 al enviar → `FALLIDO` con código 131047, **un solo intento** (sin reintentos), la conversación pide atención; igual si llega como `statuses: failed` por el webhook
- [ ] Un estado nunca retrocede (`read` antes de `delivered` no baja de LEIDO; un `FALLIDO` no vuelve a otro) y un aviso de un id desconocido se ignora
- [ ] El mismo `wamid` dos veces (también dos peticiones simultáneas) → un solo mensaje guardado y **una sola respuesta** (en MySQL real: la llave única `uk_whatsapp_mensaje_wa_id`)
- [ ] Webhook: firma buena → 200; firma mala, cuerpo alterado, sin cabecera o sin `WHATSAPP_APP_SECRET` → 403; cola llena → 503; cuerpo ilegible con firma buena → 200; `GET` de verificación devuelve el `challenge` solo con el verify token correcto
- [ ] Payload: reacciones y avisos del sistema se ignoran; botón o lista se leen como texto; foto, audio o sticker → no van a la IA, se saluda y pasa a una persona; eventos de otro `phone_number_id` u `object` distinto de WhatsApp se ignoran
- [ ] Bot: se presenta solo en el primer mensaje; `##HUMANO##`/`##ESCALAR##` → saludo limpio (sin marcas) y la conversación pasa a una persona; si menciona algo interno (qué IA es, código de barras, existencias exactas) → no se manda; un «Hola» pelón se completa; el hilo que recibe la IA trae lo que contestó una persona marcado como «(persona del negocio)»
- [ ] Persona atiende: «Tomar» apaga el bot indefinidamente, contestar a mano lo aparta 30 min (cada respuesta reinicia), «Devolver al bot» lo reactiva; con el bot apartado el mensaje del cliente se guarda y marca la conversación
- [ ] Permisos: sin la pantalla `admin/whatsapp` → 403 en los `GET`; con la pantalla pero sin Editar → 403 en los `POST`; el webhook es público y no pide JWT
- [ ] Fechas en UTC sin importar la zona del servidor; texto con emojis se guarda y se lee intacto (tablas `utf8mb4`)
- [ ] **Con Meta de verdad (QA):** verificación del webhook, mensaje real entrante, respuesta del bot, aviso `delivered`/`read`, número mexicano (con y sin el «1» después del 52), y un mensaje libre fuera de la ventana para ver el 131047 real

### 2026-11-26 — Dividir un pedido: pasar un artículo (o parte de sus piezas) a otro cliente
**Dónde:** `hexagonal/pedidoarticulo` → `DividirPedidoService.pasarArticuloACliente`, `DivisionDePedidoJpaAdapter` (`bloquear`, `crearPedidoParaCliente`), `RepreciarPorCantidadAdapter.repreciar`; endpoint `POST /v1/pedidos/{pedidoId}/articulos/{detalleId}/pasar-a-cliente` (solo ADMIN en `SecurityConfig`). Ya está en producción (`fca014bf`; en `main` sin la revisión de cobro con tarjeta, `e4c4996c`).
**Tipo:** unitario (servicio con puertos simulados) + JPA (H2) + controller (URL y status)
**Debe comprobar:**
- [ ] Ir pagando con 2×$100 + 1×$50 = $250 y pagado $100; pasar **1** pieza de la línea de $100 a otro cliente → el pedido original queda en **$150** (sigue Ir pagando, resta $50, conserva su abono de $100) y se crea un pedido **nuevo de $100**, a nombre del otro cliente, **sin abonos**, con la misma forma de cobro (Ir pagando) y nota «Pasado del pedido #N». El stock no cambia (las piezas no salen ni entran).
- [ ] El mismo pedido, pero pagado **$200**, pasar 1×$100 → se rechaza (400) con «…ya pagó $200.00 y sin esas piezas el pedido quedaría en $150.00: le sobrarían $50.00…» y no se crea ningún pedido nuevo.
- [ ] Pasar **todas** las piezas de una línea cuando el pedido tiene otras líneas → la línea se borra del original y el nuevo la lleva completa; pasar todas las piezas de la **única** línea → 400 «Es el único artículo del pedido…».
- [ ] Con grupo de precio por cantidad (3 o más a $80, normal $100): el original con 4 piezas está a $80 = **$320**; pasar 2 piezas → el original (2 piezas) vuelve a **$100 c/u = $200** y el nuevo (2 piezas) también queda a **$100 c/u = $200**: el total entre los dos sube de $320 a **$400**. Con pagado $150 el cambio se permite (la primera validación usa el precio de antes: $320 − 2×$80 = $160 ≥ $150). Con pagado $200 se rechaza (160 < 200). **Duda para el dueño: ¿está bien que al partir el pedido se pierda el precio de grupo y el total suba?**
- [ ] Rechazos (400 con mensaje): línea con precio de **campaña**; línea de un **combo** (promoción); pedido **en grupo** unido (hay que separarlo antes); destino igual al **mismo cliente** o que no existe; cantidad < 1 o mayor a la de la línea; pedido ya Pagado / Contado / cancelado / entregado-cerrado; (solo en dev/qa, aún no en `main`) pedido con cobro con tarjeta en proceso.
- [ ] Todo o nada: si falla una validación o el re-cálculo, no queda el pedido nuevo (una sola transacción).
- [ ] Sin sesión → 401; con un rol que no es administrador → 403.

### 2026-11-26 — Cambiar solo el precio de un artículo del pedido (administrador)
**Dónde:** `EditarArticulosService.cambiarPrecio`, `PedidoArticuloController` (`PUT /v1/pedidos/{pedidoId}/articulos/{detalleId}/precio`), `RepreciarPorCantidadAdapter` (la línea con precio puesto a mano no se vuelve a repreciar), `AbonoServiceImpl.ajustarTrasEditarArticulos`. En producción desde `f26af5f6` / `900d2b8b`.
**Tipo:** unitario (servicio) + JPA/MySQL (re-cálculo, venta al liquidarse) + controller
**Debe comprobar:**
- [ ] Ir pagando con total **$500** y pagado **$300**; una línea de 2×$100 cambia a **$50** c/u → total **$400**, resta **$100**; sigue Ir pagando.
- [ ] Si el nuevo precio deja el total **por debajo de lo ya pagado** (ej. pagado $300 y total que bajaría a $250) → **400** «El cliente ya pago $300.00 y con ese precio el pedido quedaria en $250.00: le sobrarian $50.00…» (así, sin acentos, en el código). El back NO permite dejar saldo a favor: lo rechaza.
- [ ] Si el total queda **igual** a lo pagado (ej. pagado $300 y total $300) → el pedido queda **Pagado** y se crea su venta; las piezas se ligan a su viaje de compra (si hay) y cada línea guarda su `tipo_precio`: una línea con precio puesto a mano sale `OTRO` (si el precio puesto coincide justo con el normal o la rebaja del catálogo, sale `VENTA` / `REBAJA`).
- [ ] Pedido Contado, Pendiente o Pagado → 400 «El precio solo se puede cambiar en un pedido en Apartado o Ir pagando…»; pedido cancelado o entregado → 400 «El pedido N ya se canceló / ya se entregó: no se pueden editar sus articulos».
- [ ] Precio **0** o negativo → 400 «El precio tiene que ser mayor a 0»; **1,000,001** → 400 «Ese precio es demasiado grande…» (el tope es 1,000,000); el **mismo** precio que ya tiene la línea → 400 «La linea ya tiene ese precio»; línea de un combo → 400.
- [ ] Una línea con precio puesto a mano **no se reprecia**: después de agregar al pedido otro artículo que dispara un grupo de precio por cantidad, esa línea sigue en el precio escrito y no se fusiona con otra línea del mismo artículo.
- [ ] Concurrencia: un abono que entra al mismo tiempo que el cambio de precio puede hacer que se valide contra un «pagado» viejo. **`cambiarPrecio` no bloquea la fila del pedido (al 2026-11-26)** (sí lo hace `DividirPedidoService`); probar con dos peticiones simultáneas y, si falla, bloquear el pedido igual que al dividir.
- [ ] Sin sesión → 401; rol que no es administrador → 403.

### 2026-11-26 — Rifa por boletos: elegir a qué persona se le suma un boleto (`concursanteId`)
**Dónde:** `BoletoAgrupadoController.agregarParticipacion` (`POST /v1/rifas/{rifaId}/boletos-agrupados/participaciones?plataforma=&urlPerfil=&concursanteId=`, parámetro opcional), `GestionarBoletosService.agregarParticipacion(…, concursanteId)` y `grupoDelConcursanteOFalla`, `BoletosDeRifaPort.buscarGrupo(rifaId, perfil, concursanteId)`. Commits `ac38abeb` y `660290a8`.
**Tipo:** unitario (servicio con puerto simulado) + controller + JPA
**Debe comprobar:**
- [ ] Dos personas (A y B) cargadas con el **mismo perfil** en la misma rifa; agregar un boleto con `concursanteId` = B → el boleto queda de **B** y la respuesta trae el grupo de B; A conserva sus boletos.
- [ ] Sin el parámetro `concursanteId` → igual que antes (se suma al primer grupo que se encuentre del perfil).
- [ ] `concursanteId` de una persona que **no tiene boletos de ese perfil** en esa rifa → **404** «Ese participante no tiene boletos cargados de '…' en … dentro de la rifa N».
- [ ] Modo UNICA con una URL ya cargada → 409; modo REPETIDA_PERMITIDA la acepta.
- [ ] **Posible defecto por corregir (verificado en el código el 2026-11-26, NO corregido):** `editarParticipacion` y `quitarParticipacion` siguen buscando el grupo para responder con `buscarGrupo(rifaId, perfil)` **sin** `concursanteId` (el adaptador devuelve el primero con ese perfil). Si dos personas comparten perfil, editar o quitar un boleto de B puede responder con el grupo de A. El borrado/edición del boleto sí es el correcto (va por `boletoId`); solo la **respuesta** puede traer el grupo de otra persona. Caso a comprobar cuando se corrija: quitar un boleto de B → la respuesta es el grupo de B.

### 2026-11-26 — La transferencia nunca pide terminal de Mercado Pago (`formaDePagoSinTerminal`)
**Dónde:** `VentaServiceImpl.formaDePagoSinTerminal` (estático) y donde se calcula `requiereTerminal` al vender. Commits `9e3a908c` (dev), `fa446338` (qa) y `70b6cdd1` (`main`).
**Tipo:** unitario (el método es estático, sin Spring)
**Debe comprobar:**
- [ ] `formaDePagoSinTerminal("Transferencia")`, `("trasferencia")`, `(" TRANSFERENCIA ")` y `("Transferéncia")` (con acento) → **true**; `("Efectivo")` y `("EFECTIVO ")` → true.
- [ ] `("Tarjeta")`, `("Efectivo contra entrega")`, `("")` y `(null)` → **false**. (Ojo: cualquier texto que *empiece* con «transferencia» o «trasferencia», como «Transferencia SPEI», también da true.)
- [ ] Una venta directa pagada por transferencia **no llama a Mercado Pago** ni marca error, y la venta se guarda; una venta con tarjeta y tarifa de terminal distinta de la 3 sí lo pide.

### 2026-11-11 — Fletes: GET /v1/fletes/guardados y escenario de prueba F
**Dónde:** `LigasManualesController.fletesGuardados` → `ConsultarFletesGuardadosService` → `FletesGuardadosJdbcAdapter` (JOIN producto + codigo_barras + último cálculo por id mayor); `PrepararPruebaService.pruebaFletes`, `EscenariosPruebaAdapter.fleteGuardado/campanaDePrueba/quitarCampanasDeLaPrueba`
**Tipo:** MySQL (SQL nativo; el escenario usa CURDATE/DATE_ADD) · integración del generador de pruebas
**Debe comprobar:** el endpoint devuelve el transporte del cálculo con id MAYOR de cada producto (no el primero), 0 si no hay cálculo o la tabla no existe, y omite ids inexistentes; más de 500 ids se parten en lotes; «Preparar prueba F» dos veces deja una sola campaña de prueba (se borra y se vuelve a crear), 6 productos activos y 2 ventas abiertas (las anteriores se cancelan), y NUNCA toca ni enciende la campaña real; en una base sin la migración de campañas el 🧪 dice que falta `migration_campana.sql`. **No se corrió el escenario F contra una base real desde el desarrollo (solo compila): hay que probarlo en QA.**

### 2026-11-11 — Fletes: GET /v1/fletes/{id}/ligas (ligas manuales del viaje)
**Dónde:** `LigasManualesController.ligasDelViaje` → `LigasManualesJdbcAdapter.ligasManualesDe`
**Tipo:** MySQL (SQL nativo con JOIN)
**Debe comprobar:** devuelve solo `origen='MANUAL'` del viaje pedido, excluye ventas Devueltas, orden más nueva primero; viaje sin ligas → lista vacía; sin la migración de ventas → lista vacía; solo ROLE_ADMIN.

### 2026-11-11 — Fletes entrega 5: filtro «Otros» (sin categoría) en admin/filtrar
**Dónde:** `ProductosControllerImpl.filtrarProductosAdmin` → `ProductosServiceImpl.filtrarProductosAdmin` → `IProductosRepository.buscarProductosAdmin` (param `sinCategoria`, también en la llave del caché)
**Tipo:** MySQL/H2 (consulta)
**Debe comprobar:** `sinCategoria=true` trae solo productos con `palabra_clave_id` nulo; con `categoria=X&sinCategoria=true` gana «Otros»; sin el parámetro el resultado es idéntico al de antes; el total y las páginas coinciden con la lista; cachés no se mezclan entre «Otros» y «Todas».

### 2026-11-11 — Fletes entrega 4: reporte del viaje en Excel y PDF (back)
**Dónde:** `hexagonal/flete/infraestructura/salida/archivo/ViajeExcelGenerador` y `ViajePdfGenerador`, `ViajeController` (`/{id}/reporte/archivo`), `ReporteDeViaje.lineas` (flete recuperado / ya ganancia por venta).
**Tipo:** unitario (reparto por línea) + archivos (Excel/PDF abren y cuadran con la pantalla).
**Debe comprobar:**
- [ ] Excel y PDF de un viaje con ventas: tarjetas, productos y ventas ligadas con su fila TOTAL; los números cuadran con la tarjeta de la pantalla (recuperado, falta, ya ganancia, piezas).
- [ ] Viaje sin ventas: abre sin error y dice «Todavía no hay ventas ligadas» (PDF) / tabla vacía (Excel).
- [ ] Viaje con muchas ventas (40+): el PDF sigue en otra hoja con el encabezado repetido y el pie con número de página.
- [ ] Nombres largos o con emojis no tiran el archivo; `formato` inválido → 400; solo ADMIN (`AutorizacionPorEndpointTest`).
- [ ] La línea que cruza el tope del costo a cubrir se parte (parte recuperada y parte ganancia).

### 2026-11-11 — Fletes entrega 3: ligar a mano ventas anteriores (back)
**Dónde:** `hexagonal/flete/**` (`ReglasLigaManual`, `LigarVentasAnterioresService`, `LigasManualesJdbcAdapter`, `LigasManualesController`).
**Tipo:** unitario (reglas) + JPA/JDBC (H2) + permisos (ya en `AutorizacionPorEndpointTest`).
**Debe comprobar:**
- [ ] Producto con viaje de 5 piezas y ventas viejas de 3 y 4 piezas (y una devuelta de 2): solo salen las dos no devueltas; el filtro de fechas funciona (día inicial y final incluidos).
- [ ] Ligar 3 de la línea A y 1 de la B → 4 piezas, filas `MANUAL` con el flete por pieza del viaje; la línea B queda con 3 pendientes; al viaje le queda 1.
- [ ] Rechazos (400 con mensaje): más de lo pendiente de la línea, más de lo que queda del viaje, línea devuelta, línea repetida, producto que no está en el viaje, lista vacía, cantidad < 1.
- [ ] Deshacer: solo las manuales; una automática responde 400.
- [ ] Sin la tabla `venta_detalle_lote`: buscar devuelve lista vacía y ligar responde 400 con el aviso de la migración (nunca 500).
- [ ] Lo ligado a mano entra en el reporte del viaje y en el flete real del reporte por categoría; las ventas automáticas posteriores respetan lo ya ligado (restantes del renglón).

### 2026-11-11 — Fletes entrega 2: flete real en el reporte por categoría y reportes de todos los viajes (back)
**Dónde:** `LectorVentasJpaAdapter` (`fletesReales`), `FilaBase` (`fleteReal`, `piezasConViaje`), `ReglasReporte` (`fleteDeLoVendido`, `piezasSinViaje`), `ColumnasReporte`/`TarjetasReporte`, `FilaReporteResponse`, `ConsultarReporteDeViajeService.todos`, `ViajeController` (`/reportes`).
**Tipo:** unitario (reglas) + JPA (H2) del lector + Excel/PDF.
**Debe comprobar:**
- [ ] Producto con 6 piezas vendidas, 4 de viajes (flete real 80) y 2 sin viaje, flete estimado 10 por pieza: `fleteEnLoVendido` = 80 + 2×10 = 100; `piezasSinViaje` 2; `fleteEnStock` = estimado × stock.
- [ ] Solo cuenta lo vendido dentro de las fechas del reporte y sin las ventas «Devuelta».
- [ ] Sin la tabla `venta_detalle_lote` el reporte sigue igual (flete estimado, `fleteReal` 0, `piezasSinViaje` = piezas).
- [ ] Excel y PDF traen «Flete real (viajes)» y «Piezas sin viaje» con su fila de totales; la tarjeta «Flete» dice «(real $X)».
- [ ] `GET /v1/fletes/reportes` devuelve un reporte por viaje, mismos números que `/{id}/reporte`; solo ADMIN (en `AutorizacionPorEndpointTest`).

### 2026-11-11 — Fletes entrega 1: ventas ligadas a viajes y reporte por viaje (back)
**Dónde:** `hexagonal/flete/**` (`AsignacionDeViaje`, `AsignarViajeAVentaService`, `LigasDeVentaJdbcAdapter`, `ReporteDeViaje`, `ViajesJpaAdapter`), `AsignadorDeViajeEnVenta` (llamado en `VentaServiceImpl`, `PedidoServiceImpl`, `AbonoServiceImpl`, `PedidoCobroAdapter`), `migration_flete_venta.sql`.
**Tipo:** unitario (reparto y reporte) + JPA/JDBC (H2) + flujos de venta existentes.
**Debe comprobar:**
- [ ] Reparto: producto con 10 piezas en 2 viajes (V1 5, V2 5): línea de 3 → 3 de V1; línea de 4 → 2 de V1 y 2 de V2; flete por pieza de cada viaje en cada fila.
- [ ] Stock anterior a los viajes sale primero: stock 12 con un viaje de 5 → línea de 3 sin fila; línea de 6 → 4 sin viaje y 2 del viaje.
- [ ] Reporte: V1 (costo a cubrir 100, flete 20/pieza) tras vender 5 → recuperado 100, falta 0, `VENDIDO_POR_COMPLETO`; V2 (cubrir 150, flete 30) tras vender 2 → recuperado 60, falta 90, `ABIERTO`; la línea que cruza el tope se parte (recuperado/ganancia).
- [ ] Viaje con ventas: no se puede quitar un producto, bajar sus piezas por debajo de lo vendido ni borrar el viaje (400 con mensaje); sí cambiar nombre/flete/gastos y el renglón conserva su id (las ligas siguen).
- [ ] Venta «Devuelta»: sus piezas regresan al viaje y no cuentan en el reporte.
- [ ] Sin la tabla `venta_detalle_lote` (migración no corrida): venta directa, pedido, abono que liquida y tarjeta aprobada se guardan igual; el log dice que quedó sin viaje; `GET /v1/fletes/{id}/reporte` responde con 0 vendidas.
- [ ] Los 4 puntos de venta no cambian de resultado: venta directa contado, pedido cobrado, abono que liquida y cobro con tarjeta aprobado (mismos totales, estado y stock que antes).
- [ ] Concurrencia: dos ventas del mismo producto a la vez no toman la misma pieza del viaje (bloqueo `FOR UPDATE` por renglón, en orden de producto).
- [ ] `/v1/fletes/{id}/reporte` solo ADMIN (en `AutorizacionPorEndpointTest`).

### 2026-11-11 — Fletes: viajes de compra, fase 1 (back)
**Dónde:** `hexagonal/flete/**` (`ViajeDeCompra`, `AdministrarViajesService`, `ViajesJpaAdapter`, `ViajeController`), `CompraLote*Entidad`, `migration_flete_lote.sql`, `SecurityConfig` (`/v1/fletes/**` ADMIN).
**Tipo:** unitario (reglas del viaje) + JPA (H2) + migración dos veces + permisos (ya en `AutorizacionPorEndpointTest`).
**Debe comprobar:**
- [ ] Reglas: flete 100 + gasolina 40 (cuenta) + comida 30 (no cuenta) → costo a cubrir 140; 5 piezas con flete 20 → asignado 100, falta 40, sugerido 28; con 4 piezas a 30 → asignado 120, **falta 20**, excedente 0 (el costo a cubrir es 140: `faltaAsignar` = 140 − 120; el excedente solo sale si lo asignado pasa de 140, ej. 5 piezas a 30 = 150 → falta 0, excedente 10).
- [ ] Validaciones (400 con mensaje): sin nombre, sin fecha, flete negativo, piezas < 1, gasto sin concepto o monto 0, producto repetido en el viaje.
- [ ] Guardar → leer → actualizar (reemplaza gastos y productos) → listar → `por-producto` → eliminar (cascada: no quedan gastos ni productos).
- [ ] Migración corre dos veces; la pantalla «Fletes» queda una sola vez, después de «Campañas», solo ROLE_ADMIN; un producto no se repite en un viaje; borrar el viaje borra sus gastos y productos.
- [ ] `/v1/fletes/**` responde 401/403 a visitante y a roles que no son administrador.

### 2026-11-11 — A qué precio se vendió cada línea (`tipo_precio`) y reporte único con inversión y flete (back)
**Dónde:** `ClasificadorTipoPrecio`, `DetalleVentaVariante.tipoPrecio`, `VentaServiceImpl`/`PedidoServiceImpl`/`AbonoServiceImpl` (llenan el tipo), `LectorVentasJpaAdapter` (SQL con `COALESCE(tipo_precio, estimación)`), `TipoReporte`, `ColumnasReporte.columnas(tipo)`, `TarjetasReporte`, Excel/PDF, `ReporteCategoriaController` (`tipoReporte`).
**Tipo:** unitario (`ClasificadorTipoPrecio.clasificar`) + JPA (H2) del lector.
**Debe comprobar:**
- [ ] `clasificar`: promoción → PROMOCION; origen CAMPANA/GRUPO → ese; con rebaja (descuento>0 y < normal) cobrado = descuento → REBAJA; cobrado = normal → VENTA; otro monto → OTRO.
- [ ] Venta directa a precio normal guarda VENTA; a rebaja REBAJA; con precio de campaña CAMPANA; con precio por cantidad GRUPO. Pedido→venta y abono que liquida guardan el mismo tipo que tenía la línea.
- [ ] Reporte VENTAS: producto con venta 200 / rebaja 180 / campaña 150; líneas exactas VENTA 2@200, CAMPANA 3@150, GRUPO 1@90 y viejas (sin tipo) 4@180→REBAJA, 5@200→VENTA, 6@150→CAMPANA, 7@123→OTRO: piezas y montos por tipo correctos, `piezasEstimadas` = solo las viejas (4+5+6+7 = 22).
- [ ] Excel y PDF: una sola tabla; productos A (2 normal), B (1 campaña) y C (1 normal + 1 campaña, stock 0): A solo en «Normal», B solo en «Campaña» (precio y total), C en las dos; lo demás vacío; inversión = compra × (vendidas + stock) y flete = flete × esas piezas; 8 tarjetas; títulos sin cortar.
- [ ] Sin la columna `tipo_precio` en la BD fallan las ventas nuevas: correr `migration_tipo_precio_venta.sql` (dos veces, idempotente) **antes** de desplegar.

### 2026-11-10 — Reporte por categoría / por productos elegidos (back)
**Dónde:** `hexagonal/reportecategoria/**` (`ReglasReporte`, `ArmarReporteService`, `LectorVentasJpaAdapter`, `CalculosVigentesJpaAdapter`, `ExcelReporteGenerador`, `PdfReporteGenerador`, `ProcesadorReporteAsincrono`, `ReporteCategoriaController`), `ReporteGeneradoEntidad`, `AsyncConfig` (pool `reportesExecutor`), `SecurityConfig`, `migration_reporte_categoria.sql`, dependencia `org.apache.pdfbox:pdfbox 3.0.3` (Apache).
**Tipo:** unitario (dominio con puertos simulados) + JPA (H2) + controller/seguridad.
**Debe comprobar:**
- [ ] Un producto vendido dos veces en las fechas (cantidad 2 y cantidad 3) sale con **5 piezas** y 2 ventas; la venta «Devuelta» y la de fuera de fechas no cuentan; el último día de las fechas sí.
- [ ] Filtros: categoría (sin importar mayúsculas), «Otros» (sin categoría), vacío (todo), productos elegidos (suma de piezas) y las 3 vistas (VENDIDOS / NO_VENDIDOS / TODOS); los totales son de todas las filas.
- [ ] Porcentaje: con cálculo guardado usa el último; sin cálculo calcula (venta − compra) ÷ venta sin flete y marca `sinFlete`; el reporte generado lo **guarda una sola vez** (segunda corrida no duplica); la consulta en pantalla no guarda nada.
- [ ] Excel con fila de totales; PDF abre y trae las mismas columnas; el archivo queda `LISTO` y se descarga; a los 7 días el job lo borra; 4.º pedido simultáneo → 429.
- [ ] Diseño: el Excel y el PDF traen la banda con «Novedades Jade», los datos de contacto de «Datos legales» (solo los capturados), quién lo generó y cuándo, las tarjetas de totales, filas alternadas, rojo en pérdida, «SIN FLETE» en ámbar y pie con número de página; el PDF repite el encabezado en cada hoja; un nombre con emoji no rompe el PDF (sale «?»).
- [ ] «Por vender» con los 3 precios: un producto con stock 3, compra 100, venta 200, rebaja 180 y campaña 150 da por vender 300 / 240 / 150; sin rebaja o campaña repite el de venta; «Total» = ganancia vendida + el por vender de cada precio; los totales del pie y las tarjetas coinciden con la suma de las filas.
- [ ] Flete: producto con flete 12.50 por pieza, 5 vendidas y 3 en stock → «Flete en lo vendido» 62.50 y «Flete en stock» 37.50; sin cálculo → «SIN FLETE» y 0; la tarjeta «Flete llevamos» suma todas las filas.
- [ ] Totales de precios: la fila de totales trae la suma de «Compra», «Venta», «Rebaja» y «Rebaja campaña» de todos los productos (con 3 productos de compra 100/50/30 → 180); en pantalla, PDF y Excel.
- [ ] La leyenda «¿Cómo leer las columnas?» sale en pantalla, PDF y Excel.
- [ ] Solo ROLE_ADMIN (401/403 para los demás en las 5 rutas); un reporte de otro usuario da 404.
- [ ] Contra datos reales de QA: el total vendido del reporte «Todas» de un día cuadra con el reporte Diario (ojo: Diario suma `ventas.total_venta`; el reporte suma las líneas por producto).
**Se probó con prueba temporal en H2 (ya borrada); el proyecto no lleva tests automáticos nuevos.**
**Migración `migration_reporte_categoria.sql`: ya corrida en QA (2026-11-10); en producción aún no, y no afecta (la usa solo el reporte nuevo).**

### 2026-11-10 — La compra en curso cuenta para la meta (solo lo que NO son juguetes) + acumulado de cliente sin código
**Dónde:** `ParticiparEnCampanaService.decidir` y `.acumuladoDelCliente`, `ReglasCampana.califica`, `POST /v1/campanas/personas/acumulado` (admin).
**Tipo:** unitario (dominio con puertos simulados) + controller.
**Debe comprobar:** con $1,000 ya pagado y meta $1,500, una compra de Contado con una bolsa de $500 + un juguete: el juguete baja; solo el juguete: no baja; en Apartado o Ir pagando la compra en curso no suma; con $1,500 ya pagados baja siempre; `acumulado` devuelve OK con lo pagado de un cliente reconocido por correo, teléfono o cliente, y NO_EXISTE si no se le reconoce; solo ROLE_ADMIN.
**Tests existentes que quedaron viejos:** `ParticiparEnCampanaTest.porMeta` fijaba «la compra en curso no cuenta»; se reescribió con la regla nueva.

### 2026-11-10 — Campaña: reglas finales, categorías de productos y UUID en el escáner
**Dónde:** `ParticiparEnCampanaService.decidir`, `PersonasCampanaJpaAdapter.porCliente/acumuladoDeCliente`, `AdministrarCampanasService.eliminar` + `CampanasJpaAdapter.tieneComprasLigadas` + `CampanaController` (409), `PrecioDeCampana`, `PedidoServiceImpl.cambiarTipo` (restaurar + repreciar + ajustar abonos), `VentaServiceImpl` (campaña en transacción propia / afterCommit, `pedidoId` en contado), `GET /v1/productos/admin/categorias`, `SesionEscaner` / `Acepta` (`uuid`).
**Tipo:** unitario (puertos simulados) · JPA (H2) · integración con transacciones reales · controller.
**Debe comprobar:**
- [ ] Sin código, reconocido por correo / teléfono / clienteId / clienteSinRegistroId con lo pagado ≥ meta → precio de campaña; bajo la meta → normal; sin ningún dato → normal salvo casilla manual; Ir pagando → nunca.
- [ ] Cliente sin persona: `acumuladoDeCliente` suma solo lo pagado entre fechas de ese cliente; la venta con la cuenta de quien vende (mostrador) no reconoce a nadie.
- [ ] `DELETE /v1/campanas/{id}` con filas en `campana_persona_pedido` → 409 y el mensaje exacto; sin filas → 200 y se borra; apagar sigue funcionando.
- [ ] `PrecioDeCampana` 0.004 → «mayor a cero»; 0.005 → 0.01.
- [ ] Apartado → Ir pagando: restaura, luego reprecia por grupo (sin volver a precio de campaña), total = suma de subtotales y abonos recuadrados; Ir pagando → Apartado no toca precios.
- [ ] Un fallo de BD en `decidir` o en `registrarCompra` (rollback-only) no revierte la venta; `registrarCompra` corre después del commit en transacción nueva y antes del correo único.
- [ ] Contado devuelve `pedidoId`; `POST /v1/pedidos/{id}/notificar` manda el ticket de un pedido de contado pagado.
- [ ] `admin/categorias`: MAYÚSCULAS, sin repetidos, ordenado, incluye deshabilitados y sin artículos, excluye internos; 401/403 sin pantalla (ya está en `AutorizacionPorEndpointTest`).
- [ ] Escáner: UUID sin pregunta `uuid` → no se entrega y `enviar` = false (también dentro del margen de 3 s); con `acepta=codigo,uuid` → se entrega; códigos normales igual que antes; `aceptaDe("codigo,uuid")`.


### 2026-11-09 — Filtro por categoría en Tienda → Buscar y Productos → Buscar
**Dónde:** `GET /v1/variantes/buscar-filtrado`, `GET /v1/variantes/admin/filtrar` (y `/v2/articulos/...`), `GET /v1/variantes/filtros-disponibles` (nuevo `categorias`), `GET /v1/productos/admin/filtrar` (nuevo `categoria`); `IVarianteRepository`, `IProductosRepository.buscarProductosAdmin`.
**Tipo:** JPA (H2) + controller.
**Debe comprobar:**
- Variantes: la categoría efectiva es la de la variante y, si no tiene, la de su producto; el conteo de la página coincide con la lista; sin `categoria` el resultado es idéntico al de antes; mayúsculas/minúsculas no importan.
- `filtros-disponibles` trae `categorias` en MAYÚSCULAS, sin repetidos, solo de lo que se ve en la tienda.
- Productos: `admin/filtrar?categoria=JUGUETES` solo trae productos con esa palabra clave; sin el parámetro, igual que antes.
- Las llaves de caché incluyen `categoria` (dos categorías distintas no comparten resultado).
**Tests existentes que quedaron viejos:** `IProductosRepositoryBorradorTest` llamaba a `buscarProductosAdmin` con 8 argumentos; se le agregó el `null` de `categoria` solo para que compile.

### 2026-11-09 — Historial de cálculos de precio de un producto (calculadora de precio)
**Dónde:** `CalculoPrecio` (dominio), `CalculoPrecioService`, `CalculosPrecioJpaAdapter`, `POST /v1/calculos-precio`, `GET /v1/calculos-precio/producto/{id}/ultimo` y `/producto/{id}`, `migration_calculo_precio.sql`
**Tipo:** unitario (dominio y servicio con puerto simulado) · MySQL (migración y consultas) · controller (status)
**Debe comprobar:**
- [ ] `CalculoPrecio`: compra 100 + transporte 15, comisión 3.6 %, cobrado 150 → costo total 115, comisión $5.40, ganancia real $29.60, margen real 19.73 %
- [ ] rechaza: compra 0, margen ≥ 100, comisión > 50, precio calculado o cobrado ≤ 0, nota > 300 letras
- [ ] `guardar` con un producto que no existe → `ProductoSinCalculoException` (404); con producto → sella usuario y fecha
- [ ] `ultimo` devuelve el más reciente (por fecha y luego id); sin cálculos → 204
- [ ] `historial` respeta el máximo (tope 50) y viene del más nuevo al más viejo
- [ ] la migración corre dos veces seguidas y al borrar el producto se borran sus cálculos
- [ ] `GET /v1/calculos-precio/comisiones` → una fila por cada forma de pago + plan con tarifa de terminal; `totalPct` = tarifa + IVA (IVA 0 si el plan no tiene)
- [ ] `/v1/calculos-precio/**`: sin sesión 401/403 y con rol no administrador 403 (ya está en `AutorizacionPorEndpointTest`)
(Comprobado a mano el 2026-11-09 con una prueba temporal que se borró; `AutorizacionPorEndpointTest` en verde con las 3 rutas nuevas.)

---

### 2026-11-09 — Campañas: el acumulado baja con devoluciones parciales y abonos de más
**Dónde:** `PersonasCampanaJpaAdapter.acumulado(Campana, PersonaCampana)` (consulta nativa de contado y de abonos)
**Tipo:** JPA (H2) · e2e manual en QA
**Debe comprobar:**
- [ ] Contado de $1,000 entregado → cuenta 1,000; se devuelve UN artículo de $400 (el pedido baja a $600) → cuenta 600
- [ ] pedido que creció después de pagar (total 1,500, venta 1,000) → solo cuenta lo pagado (1,000)
- [ ] devolución completa (pedido cancelado y venta «Devuelta») → cuenta 0
- [ ] Ir pagando con abonos 300 + 200 y total 900 → cuenta 500; si el total baja a 350 (se devolvió un artículo) → cuenta 350; si se cancela → 0
- [ ] si por una devolución el acumulado baja de la meta, en la siguiente venta el cliente ya NO es recurrente (precio normal) y vuelve a serlo al juntar la meta; el reporte de la campaña muestra «Falta»
- [ ] lo ya vendido a precio de campaña no se modifica
(Comprobado a mano el 2026-11-09 con una prueba JPA temporal que se borró; las 25 pruebas existentes de campañas siguen en verde.)

---


### 2026-11-09 — Listado de lo calculado en todos los productos (`GET /v1/calculos-precio`)
**Dónde:** `CalculosPrecioJpaAdapter.ultimosPorProducto`, `IProductoCalculoPrecioRepository.ultimosPorProducto`, `CalculoPrecioController.listar`
**Tipo:** JPA (H2) · unitario del servicio (tope de tamaño de página) · controller
**Debe comprobar:**
- [ ] solo sale el último cálculo (el de id mayor) de cada producto; productos sin cálculo no salen; orden del más reciente al más viejo
- [ ] filtro `nombre` sin importar mayúsculas; `desde`/`hasta` incluyen todo el día de los dos extremos
- [ ] páginas: `totalPaginas` y `totalRegistros` bien; `size` mayor a 100 se recorta a 100; `page` menor a 1 cuenta como 1
- [ ] `precioCambio` es true cuando el precio de venta de hoy ≠ el cobrado del último cálculo
- [ ] sin sesión 401/403 y con rol no administrador 403 (ya está en `AutorizacionPorEndpointTest`)
(Comprobado a mano el 2026-11-09 con una prueba JPA temporal que se borró.)

---




### 2026-11-08 — Correo del código de campaña con el QR como imagen (incrustada y adjunta)
**Dónde:** `GeneradorQrPng.png`, `EmailService.enviarCodigoCampana` / `enviarConImagen`
**Tipo:** unitario (sin Spring; `JavaMailSender` simulado) · e2e manual en QA
**Debe comprobar:**
- [ ] `GeneradorQrPng.png(uuid, 300)` → al decodificarlo con el lector de zxing devuelve el mismo UUID
- [ ] el `MimeMessage` de `enviarCodigoCampana` lleva HTML con `cid:qrcodigo`, una parte `image/png` inline con Content-ID `<qrcodigo>` y un adjunto `codigo-jade.png`
- [ ] los demás correos (`enviarTicket`, rifa, seguimiento…) salen **idénticos** a antes (sin imagen)
- [ ] si el PNG falla, el correo sale sin imagen y devuelve `true`
- [ ] QA: el correo muestra el QR en Gmail (web y celular); al escanearlo con el 📱 en Venta directa se llena el cliente
(Comprobado a mano el 2026-11-08 con una prueba temporal que se borró.)
- [ ] **Meta sin contar el ticket actual:** cliente con $1,000 pagados de una meta de $1,500 que compra juguetes → NO baja el precio (aunque el carrito pase de $1,500); con $1,500 ya pagados sí baja; con la casilla «Cliente recurrente» sí. En pantalla: «le faltan $X pagados para el precio de campaña» (no «ya es recurrente»)
- [ ] Test existente cambiado por la regla nueva: `ParticiparEnCampanaTest.porMeta` (antes sumaba el ticket)
- [ ] **Precio de campaña con rebaja (CROSS BODY):** producto con normal 620, rebaja 600 y precio de campaña 610 → con cliente recurrente la venta de Contado cobra 610, el «precio de antes» es 620 y sale marcado «Precio de campaña» con el normal tachado; la campaña recibe como base 620 (también para sumar la meta); sin recurrente 610 se rechaza y 620 / 600 se aceptan; Ir pagando 620 (antes el back comparaba contra la rebaja y rechazaba el 610 con «Precio desactualizado»)
- [ ] **Un solo correo por compra:** venta de Contado con cliente sin registro y correo + campaña → UN correo «Tu compra y tu código de cliente» con el código de «Agregar mi compra» y abajo el bloque de la campaña con QR incrustado y adjunto; sin campaña sigue «Agrega tu compra a tu cuenta» idéntico a antes; si el correo único falla se manda aparte el de campaña; Apartado / Ir pagando / cliente registrado siguen con «Tu código de cliente» solo
- [ ] Test existente ajustado: `VentaDirectaCampanaTest` (ahora verifica `registrarCompra(..., mandarCorreo)` de 4 parámetros)
- [ ] `registrarCompra` manda el correo del código en **cada** compra confirmada (persona nueva: «primera vez»; existente: «de nuevo»), al correo de la venta o, si no hay, al de la persona; sin ninguno no manda; el correo nunca tira la venta
- [ ] Test existente que quedó viejo y se ajustó: `ParticiparEnCampanaTest.creaPersona` (ahora la segunda compra de la misma persona **sí** manda correo; el puerto `AvisarCodigoCampanaPort.enviar` tiene 4 parámetros)

### 2026-11-08 — Campañas: el QR llena al cliente, la meta suma lo pagado por fechas, la casilla manual no crea QR, renglones para el ticket
**Dónde:** `ParticiparEnCampanaService.decidir/registrarCompra/buscarPorCodigo` · `PersonasCampanaJpaAdapter.acumulado(Campana, PersonaCampana)/completarCliente/resumen` ·
`CampanaPersonaController` `POST /v1/campanas/personas/buscar-por-codigo` · `VentaServiceImpl.decidirCampana/renglonesDelTicket` · `PedidoServiceImpl.getDetallePedido` (precioNormal, conPrecioDeCampana) ·
`AvisarCodigoCampanaCorreoAdapter.enviar` (afterCommit) · `migration_campana_persona_cliente.sql`
**Tipo:** unitario (servicio con puertos simulados) · MySQL (SQL nativo y migración) · controller (URL y status) · integración (venta)
**Debe comprobar:**
- [ ] `acumulado` (MySQL, campaña 1-dic a 31-dic, cliente 7): contado $500 (5-dic) + $120 ligado por `campana_persona_pedido` sin cliente_id + $60 (31-dic 18:00) + abonos de Apartado $100 (10-dic) y $150 (20-dic) = **$930**; NO cuentan: contado del 20-nov ($900), cancelado ($300), Pendiente de tarjeta ($400), venta Devuelta ($200), pedido de otro cliente ($700), abono del 30-nov ($80). (Ya se comprobó a mano con estos datos en MySQL 8 el 2026-11-08.)
- [ ] Contado que pasa a Apartado/Ir pagando (la venta se borra y se registra un abono): no se cuenta doble
- [ ] Meta = acumulado + total del ticket SOLO si la venta es Contado; en Apartado / Ir pagando el ticket de hoy no suma
- [ ] Código escaneado válido → `buscar-por-codigo` devuelve `valido=true`, `clienteId` o `clienteSinRegistroId`, nombre/correo/teléfono, acumulado y meta; código inexistente → `valido=false`; más de 15 intentos en 10 min → 429
- [ ] Persona anterior al ligado (cliente_id y cliente_sin_registro_id en NULL): `buscar-por-codigo` valido pero sin ids; en su siguiente compra `completarCliente` rellena el id; `completarCliente` no pisa un id que ya existía
- [ ] `PersonaCampana.coincideCon`: mismo cliente_id, mismo cliente_sin_registro_id, mismo correo o mismo teléfono (cualquiera basta)
- [ ] «Cliente recurrente» marcado a mano + cliente sin persona → NO se crea persona ni sale correo; con persona existente por contacto → solo se liga el pedido
- [ ] Persona nueva (acepta privacidad + datos): se guarda con `cliente_id` / `cliente_sin_registro_id` de la venta; el correo sale DESPUÉS del commit (si la venta se revierte, no sale)
- [ ] Migración: dos veces sin error; borrar el cliente deja `cliente_id` en NULL (ON DELETE SET NULL); personas viejas quedan en NULL (ya comprobado en MySQL 8 el 2026-11-08)
- [ ] `VentaDirectaResponse.renglones[]`: línea con precio de campaña → `precioNormal` = el de catálogo, `precioCobrado` = el de campaña, `conDescuentoDeCampana=true`; línea con grupo → `conDescuentoDeGrupo=true`; línea normal sin marcas
- [ ] `GET /v1/pedidos/{id}/detalle`: línea con origen CAMPANA trae `precioNormal` y `conPrecioDeCampana=true`; las demás no traen esos campos; sin la tabla `detalle_pedido_precio_grupo` el detalle sale igual
- [ ] Reporte de campaña (`resumen`): lo que lleva cada persona = el mismo cálculo por fechas; solo salen personas con compras ligadas no canceladas ni pendientes
- [ ] `AutorizacionPorEndpointTest`: agregar la ruta `POST /v1/campanas/personas/buscar-por-codigo` (solo ROLE_ADMIN; sin sesión 401/403; ROLE_USUARIO 403)

---

### 2026-10-20 — Segundo barrido variante → artículo (script de etiquetas + ℹ️ en Menús y submenús)
**Dónde:** `migration_renombre_articulo_etiquetas.sql` (secciones 0 y 3) · front `GestionMenuComponent.verDescripcion()` + ℹ️ en `gestion-menu.component.html`
**Tipo:** MySQL (script en base desechable) · front (componente)
**Debe comprobar:**
- [ ] Base con las migraciones que siembran Tienda (`migration_accion_tienda_*`, `migration_accion_submenu_categoria`, `migration_fix_orden_escanear_tienda`) → tras el script: categoría "Tarjeta de artículo", etiqueta "Habilitar / deshabilitar artículo"; con `--safe-updates`, dos corridas, la 2ª no cambia nada (se probó a mano el 2026-10-20 en MySQL 8.0.46)
- [ ] Fila con "Prueba VARIANTE" / "TARJETA DE VARIANTES" → "Prueba ARTÍCULO" / "TARJETA DE ARTÍCULOS"
- [ ] descripcion_escritura de tienda/buscar termina en "…para editarlos" (no "editarlas")
- [ ] Sin base elegida → el script se detiene en el primer UPDATE con Error 1046 (y la 1ª consulta dice `base_en_uso = NULL`)
- [ ] Menús y submenús: submenú con `descripcion` → sale ℹ️ y abre Swal con título "icono + nombre" y la descripción; sin `descripcion` → no sale ℹ️, sí ⚠️

### 2026-10-14 — Ningún bot dice cómo está hecho (`SIN_DETALLES_TECNICOS`)
**Dónde:** `ChatbotBase.SIN_DETALLES_TECNICOS`, `REGLAS_DE_RESPETO`, `promptBase()`, `IDENTIDAD_COMENTARIOS`
**Tipo:** unitario (texto del prompt) · e2e manual (Prueba 28)
**Debe comprobar:**
- [ ] El prompt de los 5 bots contiene "NUNCA DIGAS CÓMO ESTÁS HECHO": sitio web, chat en vivo, mensaje directo, comentario con producto y sin producto (hoy `ChatbotRespetoTest` solo revisa sitio web y Facebook)
- [ ] El chat en vivo la conserva después de su `.replace()` del catálogo
- [ ] `textoDeEntregas()`: con zonas Tejupilco, Acatitlán y un local → *"Entregamos en: Acatitlán y Tejupilco."* + *"recoger en el local (…)"*; sin repositorio, tabla vacía o error al leer → no nombra lugares (se probó a mano el 2026-10-14 con un repositorio simulado y se borró la prueba)
- [ ] `politicasTienda()` no contiene "tarjeta de crédito" y sí "efectivo o por transferencia"
- [ ] `obtenerContextoVariantes()` y `descripcionDelProducto()` no llevan el número de piezas ("disponible" / "Disponibilidad: sí hay" / "agotado")
- [ ] Chat en vivo: `AVISO_LIMITE` y `AVISO_FALLA` dicen "En un momento te atendemos por aquí mismo 💖"; el prompt ya no dice "ya le avisaste"
- [ ] `PoliticaDeRespuesta.mencionaAlgoInterno`: hoy no detecta "OpenAI", "ChatGPT" ni "inteligencia artificial" (ver P1 en `BUGS_CHATBOT_BACK.md`); si se decide agregarlo, probar que "la tienda en línea" o "nuestro correo" no se bloqueen

### 2026-10-14 — Códigos postales guardados en nuestra base (dominio `codigopostal`)
**Dónde:** `BuscarCodigoPostalService`, `CodigoPostalInfo`, `CodigoPostalJpaAdapter`, `CodigoPostalExternoAdapter`, `CodigoPostalController`
**Tipo:** unitario (servicio con puertos simulados; se probó a mano el 2026-10-14 con 8 casos y se borró) · MySQL (adaptador) · controller (URL y status)
**Debe comprobar:**
- [ ] R1: código guardado y vigente → no llama al externo
- [ ] R2: no está → llama al externo y guarda; la segunda vez no llama
- [ ] R3: el externo dice que no existe → `NO_EXISTE` (404) y no guarda
- [ ] R4: el externo falla → `SERVICIO_NO_DISPONIBLE` (502) y no guarda
- [ ] R7: guardado hace 400 días → se vuelve a consultar y se actualiza; si el externo falla, devuelve el guardado
- [ ] La tabla falla al leer o guardar → igual responde con el externo
- [ ] `null`, `5120`, `512000`, `abcde` → `NO_VALIDO` (404) sin llamar a nadie
- [ ] MySQL: `guardar` dos veces el mismo código → una sola fila; con colonias con acentos y comillas se leen igual; dos hilos a la vez → una fila y ninguna excepción (R6)
- [ ] Controller: `GET /v1/dipomex/getCodigoPostal/51200` → 200 con `codigo_postal.municipio`, `.estado`, `.colonias`; sin sesión también responde (es pública)

### 2026-10-14 — Código postal: tiempo límite y errores claros (`DopoMexService`)
**Dónde:** `DopoMexService.getCodigoPostal()`, `GET /v1/dipomex/getCodigoPostal/{codigoPostal}` (`DopoMexController`)
**Tipo:** unitario (servicio con `WebClient` apuntando a un servidor simulado, p. ej. MockWebServer) · controller (URL y status)
**Debe comprobar:**
- [ ] `"5120"`, `"512000"`, `"abcde"` o null → `ExceptionDataNotFound` «El código postal debe tener 5 dígitos» **sin** llamar al servicio externo
- [ ] Servicio externo responde `error: true` o sin `codigo_postal.municipio` → `ExceptionDataNotFound` «No encontramos el código postal 99999» → 404
- [ ] Responde con municipio → regresa el mismo JSON (`codigo_postal.municipio`, `.estado`, `.colonias`) → 200
- [ ] Responde 401/403/500 → `ExceptionServicioExterno` «No pudimos buscar el código postal en este momento. Escribe el municipio a mano» → 502, y el log dice el código HTTP **sin la llave**
- [ ] No contesta en 8 s → mismo 502 (con `StepVerifier.withVirtualTime`)
- [ ] Controller: el `Mono` con error llega al `ExceptionGlobal` con su status (404 / 502), no como 500

### 2026-10-13 — El nombre del comprador: el de la venta primero (`CompradorDelPedido`)
**Dónde:** `Utils/CompradorDelPedido` (`nombre`, `nombreDelTitular`, `correo`, `telefono`), `EntregaZonaServiceImpl.nombreDe()` / `correoDe()`, `AbonoServiceImpl.nombreCliente()` / `telefonoCliente()` / `correoCliente()`, `PedidoServiceImpl.getDetallePedido()`, `PedidosDelGrupoJpaAdapter.nombreCliente()`, `RamoPedidoDetalleServiceImpl.nombreContactoDe()`, `IPedidoRepository.candidatosParaUnir` (busca también por `nombre_receptor`), `EscenariosPruebaAdapter.ventaDirectaConNombreEscrito()` (Prueba 21)
- [ ] `CompradorDelPedido.nombre`: con cliente sin registro → el suyo; sin él y con `nombreReceptor` (con espacios al borde) → el receptor recortado; sin los dos → el de la cuenta; sin nada → null; un nombre en blanco no cuenta
- [ ] `CompradorDelPedido.correo` / `telefono`: con cliente sin registro **sin datos** → null (nunca cae a la cuenta del admin); sin él → los de la cuenta
- [ ] `nombreDelTitular` no mira el receptor (el detalle lo enseña aparte en "Recibe:")
- [ ] MySQL, Venta directa con `clienteId` del admin + `nombreReceptor` y sin cliente sin registro: `listarPendientes` trae `nombreCliente` = el receptor; `reporteEstadoCuenta` trae `cliente` = el receptor; `getDetallePedido` trae `clienteNombre` = el receptor; `candidatosParaUnir` encuentra el pedido escribiendo el receptor y `PedidoDelGrupo.cliente` lo muestra
- [ ] Servicio: `programarEntrega` manda el correo al del cliente sin registro (y saluda con su nombre) y no al de la cuenta cuando la venta trae los dos; con solo la cuenta, a la cuenta

### 2026-10-13 — Preparar prueba: nombre exacto en la venta y reiniciar (datosprueba R20 y R21)
**Dónde:** `NombresDePrueba`, `PruebaQuitada`, `PrepararPruebaService.reiniciar()` / `quitarLoAnterior()` / `quitar()` / `quitarTodas()`, `EscenariosPruebaAdapter` (`clienteConCuenta()`, `clienteSinRegistro()`, `pedidosDeLaPrueba()`, `darDeBajaCatalogoDeLaPrueba()`), `PrepararPruebaController` (`/quitar/{prueba}`, `/quitar-todas`)
**Tipo:** unitario (`NombresDePrueba`, `PruebaQuitada.resumen()`) · servicio con puertos simulados · MySQL (adaptador) · controller (URL, status y permiso)
**Debe comprobar:**
- [ ] `NombresDePrueba`: `cliente("24","K4")` = "Prueba 24 K4"; `modelo("17","Art-A")` = "QA Prueba 17 Art-A"; `modelo("24","")` = "QA Prueba 24 Artículo"; `prefijoModelos("1")` ≠ prefijo de la "12" (termina en espacio); `correo` en minúsculas y con `-`
- [ ] `PruebaQuitada.resumen()`: vacío → null; "1 pedido cancelado y 1 modelo dado de baja" (singular); con pedidos sin cancelar lo avisa
- [ ] Servicio: `preparar` llama `quitarLoAnterior` antes de `armar`; si un `cancelar` lanza, cuenta `pedidosSinCancelar` y sigue con los demás y con `darDeBajaCatalogoDeLaPrueba`; `quitar` en una base que no es QA → `AmbienteNoPermitidoException` sin llamar a ningún otro puerto; `quitarTodas` sigue si una prueba falla
- [ ] MySQL: `pedidosDeLaPrueba("24")` devuelve solo pedidos **no cancelados** con artículos de modelos "Prueba QA" que empiezan con "QA Prueba 24 " (incluye modelos viejos con " #…"); no confunde la 1 con la 12
- [ ] MySQL: `darDeBajaCatalogoDeLaPrueba` deja `habilitado='0'`, stock 0 y sin `variante_imagen`/`producto_imagen_copy`; **no toca** un modelo con otra marca ni de otra prueba; repetirlo regresa 0
- [ ] MySQL, preparar dos veces: la 2ª cancela los pedidos de la 1ª (también unidos en un grupo y un Contado entregado, que queda como devolución con la venta "Devuelta") y deja los mismos pedidos abiertos y los mismos modelos activos; «Prueba 24 K4» en Mis pedidos (`SIN_TERMINAR`) trae solo el K4 nuevo y en Unir (`candidatos`) desde K4 con «Prueba 24 K6» trae K6
- [ ] Controller: `/quitar/99` → 400; sin `ROLE_ADMIN` → 403; `/quitar-todas` → 200 con `lista` y `mensaje` con los totales

### 2026-10-13 — 🧪 Preparar prueba N y Preparar todas (datosprueba R16–R19)
**Dónde:** `PrepararPruebaService.preparar()` / `prepararTodas()` / cada `pruebaNN()`, `EscenarioDePrueba.de()`, `EscenariosPruebaAdapter` (`modeloDePrueba()`, `stockDelModelo()`, `habilitarModelo()`, `articuloDeshabilitadoConStock()`, `precioDelArticulo()`, `datosDelModelo()`), `PrepararPruebaController` (`/v1/admin/datos-prueba/escenarios`, `/preparar/{prueba}`, `/preparar-todas`)
**Tipo:** servicio con puertos simulados · MySQL (adaptador JDBC y servicios reales) · controller (URL, status y permiso)
**Debe comprobar:**
- [ ] Base distinta de `inventario_key_qa` → `AmbienteNoPermitidoException` (403) en `preparar` y en `prepararTodas`, **sin** llamar a ningún otro puerto
- [ ] `EscenarioDePrueba.de("99")` → 400 con la lista "12, 14-QA, 15, 16, 17, 18, 20, 21, 22, 24"; `de(" 21 ")` → P21
- [ ] `prepararTodas`: si una prueba lanza, las demás se preparan y esa regresa con `error` (y `pedidos`/`catalogo` vacíos); `limpiarCache()` se llama una vez al final
- [ ] `preparar` llama a `limpiarCache()` después de armar
- [ ] MySQL, 12: Art-200 queda con stock 10 y precio 200; T1 venta NORMAL entregada; T2 FIADO con abono de 50
- [ ] MySQL, 14-QA: modelo con stock 3, artículo con stock 1 (libre 2)
- [ ] MySQL, 15: M5 y M10 de categorías distintas; talla M con `habilitado='0'` y stock 3; modelo con stock 5 y 10
- [ ] MySQL, 17: XL de Filtros deshabilitada con stock 5; Descuento con `precio_venta=130`, `precio_rebaja=100`, `usar_descuento=1`; Stock-1 con stock 1
- [ ] MySQL, 18: M-OFF con `producto.habilitado='0'` y su artículo habilitado; M-0 habilitado con stock 4 repartido (libre 0)
- [ ] MySQL, 20: P1 y P2 🕓 Pendiente con zona (sin `fecha_recogida`); Agotado con stock 0
- [ ] MySQL, 16, 21, 22, 24: tipo, pagado, entregado y estado de cada pedido como dice su `queEs`; todo Pendiente con zona
- [ ] Adaptador: `stockDelModelo` / `habilitarModelo` / `articuloDeshabilitadoConStock` / `precioDelArticulo` sobre un modelo **sin** marca "Prueba QA" → rechaza y no escribe
- [ ] Controller: sin `ROLE_ADMIN` → 403; `POST /preparar-todas` → 201 con la lista en `lista` y `mensaje` "N pruebas listas, M con error" cuando alguna falla

### 2026-10-13 — Forma de cobro del grupo completo (grupopedido R20)
**Dónde:** `GrupoPedidos.porCambiarFormaDeCobro()`, `CambiarFormaDeCobroGrupoService`, `FormaDeCobroAdapter`, `PedidoServiceImpl.cambiarTipoDentroDeGrupo()`, `PUT /v1/grupos-pedido/{id}/tipo`, `SecurityConfig`
**Tipo:** unitario (dominio) · servicio con puertos simulados · controller (URL, status y permiso)
**Debe comprobar:**
- [ ] Dominio: grupo Pendiente (NORMAL) → FIADO devuelve los vivos del más viejo al más nuevo; los cancelados no; uno que ya es del tipo nuevo no
- [ ] Dominio: → APARTADO con `pagadoCentavos > 0` o con cobro ahora → `CambioDeFormaDeCobroInvalidoException`; → NORMAL, al mismo tipo, grupo inactivo o con un pedido `Entregado` → rechaza; cobro mayor al saldo → rechaza
- [ ] Servicio: con cobro llama a `abonar` del grupo después de cambiar todos; si el dominio rechaza no llama a `FormaDeCobroPort` ni a la bitácora
- [ ] `PUT /v1/pedidos/{id}/tipo` de un pedido unido → 409; `PUT /v1/grupos-pedido/{id}/tipo` sin la acción `cambiar-tipo` → 403, con ella → 200; grupo inexistente → 404

### 2026-10-14 — 🧪 rifas, códigos de compra y usuarios de prueba (datosprueba R23)
**Dónde:** `PrepararPruebaService.prueba19()` / `usuarioDePrueba()` / `quitarLoAnterior()`, `RifasPruebaAdapter`, `CuentasPruebaAdapter`, `EscenariosPruebaAdapter.compraConCodigo()`
**Tipo:** integración con MySQL (como `TmpPrep19Test`, que se corrió a mano el 2026-10-14 contra `pk_preparar`: 0 fallas)
**Debe comprobar:**
- [ ] 19: una sola rifa activa "QA Prueba 19 Rifa cerrada", es de prueba, diaria, con premio QAPRUEBA19 y plazo vencido; el premio apartó 1 pieza
- [ ] 19: registrar un concursante en esa rifa → `ExceptionOperacionNoPermitida` "El plazo de registro cerró…"
- [ ] 19: el código de CU ya está usado (`reclamado_en`) y `reclamarVenta(CU)` → "Este código ya fue utilizado"; CL sin usar; un código inventado → `ExceptionDataNotFound` "Código inválido"
- [ ] Preparar 19 dos veces: la segunda desactiva la rifa de antes y regresa su pieza apartada (`otrosDesactivados` = 1)
- [ ] 17 y 18: `qa.prueba17`/`qa.prueba18` activos con `ROLE_QA_PRUEBA_17/18`, con **exactamente** sus pantallas y acciones (no se duplican al reiniciar)
- [ ] El usuario entra con la contraseña que se le ponga y no con otra; quitar la prueba lo desactiva y ya no entra
- [ ] La respuesta de preparar nunca trae una contraseña
- [ ] Preparar todas / Quitar todas sin errores; ningún usuario de prueba ni rifa de prueba activa después de Quitar todas
- [ ] Si falta la acción en la base (migración sin correr), el 🧪 responde con *"No existe la acción … (¿falta correr su migración?)"*

### 2026-10-14 — Caché versionado de la lista de Mis pedidos (busquedapedido R18)
**Dónde:** `busquedapedido/infraestructura/cache/*` (`VersionDeListasDePedidos`, `ListasDePedidosEnCache`, `CambiosDePedidosListener`, `EscriturasWebInterceptor`), `BuscarPedidosController`
**Tipo:** integración con MySQL + Redis (`@SpringBootTest` con `pedidos.lista.cache.habilitado=true`; en `src/test/resources/application.properties` está apagado)
**Debe comprobar** *(todo comprobado a mano el 2026-10-14 contra la base de 6 000 pedidos, 11/11)*:
- [ ] La respuesta desde caché es idéntica byte por byte a la calculada (mismo JSON, mismas tarjetas, mismo total)
- [ ] Mismo filtro dos veces: la segunda no consulta la base; regresar a un filtro ya visto también sale del caché
- [ ] Guardar por JPA un `Pedido`, `AbonoPedido`, `GrupoPedido`, `Cliente`, `LugarEntrega` o `Producto` sube la versión **después del commit** (con rollback no sube) y la siguiente búsqueda trae el dato nuevo
- [ ] Entregado (`PedidosParaEntregarJdbcAdapter`, SQL directo) sube la versión y la lista refresca
- [ ] POST/PUT/PATCH/DELETE con 2xx sube la versión; con 4xx/5xx no; `GET` no; `/v1/preferencias-filtro`, `/auth/` y `/chatbot/` no
- [ ] Sistema → limpiar cachés (`CacheService.evictAll`) sube la versión
- [ ] La llave lleva el día: al cambiar `HoyPort` de día, la misma búsqueda no se lee del caché de ayer
- [ ] Redis caído o con error: la lista se calcula sin caché y responde 200 (nunca 500)
- [ ] `pedidos.lista.cache.habilitado=false`: no lee ni escribe Redis y el listener no se registra

### 2026-10-14 — Mis pedidos: solo se une lo que el filtro usa (busquedapedido R19)
**Dónde:** `PedidosFiltradosJdbcAdapter` (`desde`, `MIEMBROS_OCULTOS`)
**Tipo:** MySQL (SQL nativo) — agregarlo a `BusquedaPedidosMysqlTest`
**Debe comprobar:**
- [ ] Mismos pedidos, mismo orden y mismo total que el SQL anterior en todas las combinaciones de estado × entrega × forma de cobro × modo de entrega × fechas × orden, con y sin texto *(comprobado a mano el 2026-10-14: 992 combinaciones en la base de 800 pedidos)*
- [ ] Un miembro no titular de un grupo **activo** no sale; de un grupo inactivo sí sale
- [ ] Sin filtro de modo de entrega la consulta no une `lugares_entrega`; con él, sí
- [ ] Rendimiento: con 6 000 pedidos, abrir la pantalla (SIN_TERMINAR) en menos de 150 ms *(medido: 123 → 72 ms)*

### 2026-10-14 — Aviso de stock del artículo con dónde sumárselo al modelo
**Dónde:** `VarianteServiceImpl.validarStockContraProducto()`
**Tipo:** unitaria (ya cubierta en parte por `VarianteStockValidacionTest`, que revisa el final "Disponible: X, Solicitado: Y")
**Debe comprobar:**
- [ ] El mensaje dice el nombre del modelo, cuántas piezas libres tiene, cuántas más se piden y la ruta *Catálogo → Modelos → ✏️ Actualizar → «Actualizar stock»*
- [ ] Con más artículos que stock del modelo (disponible negativo) dice "tiene 0 libres", y el final sigue con el número real

### 2026-10-14 — La búsqueda por texto de Mis pedidos se resuelve como un conjunto (busquedapedido R17)
**Dónde:** `PedidosFiltradosJdbcAdapter.coincidencias()` / `texto()` / `datosDePersona()`
**Tipo:** MySQL (SQL nativo) — agregarlo a `BusquedaPedidosMysqlTest`
**Debe comprobar:**
- [ ] Mismos pedidos, mismo orden y mismo total que el SQL anterior para: nombre de cliente con cuenta, de cliente sin registro, nombre de quien recibe, teléfono, correo, nombre de artículo, código de barras, número de 1, 2, 3 y 4+ dígitos, `#14`, `50%`, `a_b` (comodines tal cual) y un texto que no existe; solos y combinados con estado (`SIN_TERMINAR`, `POR_COBRAR`) y forma de cobro *(comprobado a mano el 2026-10-14: 490 búsquedas en una base de 800 pedidos)*
- [ ] Un titular sale cuando coincide **un miembro** de su grupo activo (por nombre, por artículo, por teléfono) y el miembro sigue sin salir en la lista
- [ ] Un número de 1 o 2 dígitos solo trae el pedido con ese número (la subconsulta no se arma)
- [ ] Rendimiento: con ≥ 5 000 pedidos y ≥ 10 000 artículos, buscar un nombre y un artículo responde en menos de 1 segundo *(medido el 2026-10-14: 6 000 pedidos, 48 102 ms → ~120 ms)*
- [ ] No usa `WITH` ni funciones de ventana (corre en MySQL 5.7)

### 2026-10-13 — Mis pedidos abre sin lo ya pagado y entregado (busquedapedido R15)
**Dónde:** `EstadoBuscado.SIN_TERMINAR`, `PedidosFiltradosJdbcAdapter.condiciones()`
**Tipo:** MySQL (SQL nativo)
**Debe comprobar:**
- [ ] `estado=SIN_TERMINAR` no trae contado Entregado ni Apartado/Ir pagando pagado con `entregado = 1`; sí trae Pagado sin entregar, Ir pagando entregado que debe, Pendiente y cancelados *(comprobado a mano en MySQL 8 el 2026-10-13 con 6 pedidos)*
- [ ] Un titular de grupo se juzga por el grupo (R14): sale mientras algún pedido del grupo falte de pagar o de entregar
- [ ] Combinado con otro estado (`SIN_TERMINAR` + `CANCELADO`) se cruza con Y

### 2026-10-13 — Cliente: caché, Mis datos y modelo agotado
**Dónde:** `ClienteServiceImpl` (`@CacheEvict clienteCache` en save y los 7 métodos que escriben), `UsuarioVerificacionService.verificarCorreo/confirmarCambioCorreo`, `PedidoServiceImpl.savePedido` (404), `ProductosServiceImpl.guardarProducto` (stock 0 solo en alta; 400/409 sin envolver)
**Tipo:** integración (Spring + caché en memoria) · servicio con puertos simulados
**Debe comprobar:**
- [ ] `findClienteById` → guardar el cliente con nombre/apellido/teléfono → `findClienteById` trae `datosCompletos = true` (antes la copia vieja)
- [ ] Verificar el correo de un usuario nuevo (alta automática del cliente) y luego leerlo: no queda en caché el "no existe"
- [ ] `savePedido` con un cliente que no existe → `ExceptionDataNotFound`
- [ ] `guardarProducto` con id existente y stock 0 → guarda; alta nueva con stock 0 → 400 "El stock no debe de ser 0"; código de barras de otro producto → `ExceptionDuplicado` (409) sin envolver

### 2026-10-08 — Errores con su código HTTP (BUG-KEY-32)
**Dónde:** `ExceptionGlobal` (409 `ExceptionOperacionNoPermitida`, 502 `ExceptionServicioExterno`, 403 `ExceptionSinPermiso`), 102 `catch` quitados en 27 controllers, `VarianteController.getImagenesV2` (ya no 200 en error), servicios de rifas, concursantes, ventas y gastos (sin `Exception` simple)
**Tipo:** controller con `ExceptionGlobal` (MockMvc con `setControllerAdvice`)
**Debe comprobar:**
- [ ] Cada excepción propia sale con su código y el `mensaje` de siempre: 404, 400, 409, 422, 502, 403; base de datos → 500 con texto genérico; error inesperado → 500 "Error interno del servidor"
- [ ] `GET /v1/variantes/imagenes/{id}` con error → status de error (no 200 con `[]`)
- [ ] Reclamar compra: código vacío 400, inexistente 404, usado/vencido 409, de otro correo 403; concursante repetido 409; rifa cerrada 409
- [ ] `AuthController` sigue con sus mensajes genéricos (no dice si el usuario existe)

### 2026-10-08 — Revisión antes de QA: filtros de Tienda con permiso propio y ajuste de stock sin pisar movimientos
**Dónde:** `SecurityConfig` (`GET /v1/variantes/admin/filtrar`, helper `acciones()`), `AjustarStockModeloService`, `GuardarStockModeloJpaAdapter`, `ProductosServiceImpl.findNombreOrCodigoBarra(…, todos)` (`@Transactional`)
**Tipo:** controller (URL y status) · servicio con puertos simulados · MySQL
**Debe comprobar:**
- [ ] Rol con solo `tienda/buscar:filtro-sin-stock` (sin pantallas de Catálogo) → `admin/filtrar` 200; sin ningún filtro de admin ni pantalla de Catálogo → 403; `/v1/variantes/admin/sin-stock` con solo el filtro → sigue 403
- [ ] Ajuste con el stock igual al leído → guarda; si otra operación lo cambió en medio → 400 "El stock del modelo cambió mientras lo ajustabas…" y no escribe ni limpia cachés *(UPDATE comprobado en MySQL el 2026-10-08)*
- [ ] Modelo con `stock` NULL → se toma como 0 y el ajuste +5 guarda 5
### 2026-10-08 — Renombre variante → artículo, retomado (rama `rename/variante-a-articulo`)
**Dónde:** `migration_renombre_articulo_etiquetas.sql`; front: textos de buscadores y pantallas (`RENOMBRE_VARIANTE_A_ARTICULO.md` §1.1) y `e2e/`
**Tipo:** MySQL (script) · e2e (front)
**Debe comprobar:**
- [ ] Script en base con los textos de las migraciones: menú `tienda/venta` → "Agregar artículo"; ninguna etiqueta/descripción/categoría con "variante"; "de la variante" → "del artículo" (nunca "de el"); claves (`crear-variantes`) y `rol_accion` sin cambios *(comprobado en base desechable el 2026-10-08, dos corridas y con safe updates)*
- [ ] Segunda corrida → 0 filas cambiadas
- [ ] Un test que recorra los `.html` y falle si un texto visible (texto, `title`, `placeholder`, `alt`, `aria-label`) dice "variante"
- [ ] e2e: los buscadores de Venta directa, detalle de pedido y Modelos se encuentran por su placeholder nuevo; Tienda → Buscar sigue con "Buscar nombre o código…"
- [ ] Mensajes del back (§1.3): modelo deshabilitado al vender o editar un pedido → "…el modelo está deshabilitado…"; precio inválido sin rebaja → "(normal, este artículo no tiene rebaja cargada)"; crear artículos sin stock libre → "Stock insuficiente en el modelo 'X'…"; cancelar un Ir pagando que ya se llevó → "Ir pagando cancelado. Stock NO devuelto (el cliente ya se llevó los artículos)…"
- [ ] Script con la fila de Rifas: `rifas/agregar` → "Rifa de artículos" en `nombre`, `descripcion` y en el `descripcion_escritura` compartido de Rifas *(comprobado en base desechable el 2026-10-08)*
- [ ] Script, segunda pasada: explicaciones de Diagnóstico de imágenes, Categorías, Reportes de ventas y Publicar en redes; permiso 💲 (`cambiar-precio`) con la explicación por artículo (233 caracteres, cabe en 255); `tema_variable.filtros-panel-bg` → "(Tienda y Modelos)"; "variante oscura" de los colores **no** cambia *(comprobado en base desechable el 2026-10-08)*

### 2026-10-08 — Agregar artículo: todos los modelos, habilitar y agregar stock al momento
**Dónde:** `DisponibilidadStock.conAjuste()/articulosQueAunCaben()`, `AjustarStockModeloService`, `ConsultarStockJpaAdapter` (habilitado y foto), `GuardarStockModeloJpaAdapter`, `StockController` (`PUT /v1/stock/producto/{id}/ajuste`), `ProductosServiceImpl.findNombreOrCodigoBarra(…, todos)`, `AuthenticationUtils.tieneAccion()/puedeVerTodosLosModelos()`, `SecurityConfig`, `migration_accion_tienda_venta_ver_todos.sql`; front `variante/agregar`
**Tipo:** unitario (dominio) · servicio con puertos simulados · H2/MySQL (adaptadores) · controller (URL, status y permiso)
**Debe comprobar:**
- [ ] Modelo 10 con 10 repartidos, ajuste +5 → total 15, `articulosQueAunCaben` 5; no cambia habilitado ni foto
- [ ] 15 con 10 repartidos: −5 → 10; −6 → 400 "No se puede dejar el modelo en 9: ya tiene 10 repartidos en sus artículos"
- [ ] Ajuste 0 o null → 400 "Escribe cuánto stock agregar (+) o quitar (−) al modelo"; 3 con −4 → 400 "No se puede quitar 4: el modelo solo tiene 3"
- [ ] Descuadrado (12 con 18 repartidos) → `articulosQueAunCaben` 0 (nunca negativo)
- [ ] Servicio: ajuste válido → guarda el total nuevo y avisa a las cachés; ajuste inválido → no guarda ni avisa; modelo inexistente → 404
- [ ] Consulta: modelo `habilitado='0'` sin fila en `producto_imagen_copy` → `habilitado=false`, `conFoto=false`; con foto → `true`; artículos dados de baja no cuentan en lo repartido
- [ ] `UPDATE` del stock: después de guardar 7, la consulta devuelve `stockTotal` 7; el reporte de descuadrados sigue corriendo
- [ ] `PUT …/ajuste` sin Editar en Modelos / Agregar modelo / Agregar artículo → 403; con Editar → 200
- [ ] Buscador `?todos=true`: admin → todos (también sin `todos`); rol con `tienda/venta:ver-todos-los-modelos` → todos, con `habilitado`, `marca`, `contenido` y sin `precioCosto`; rol sin el permiso → solo con stock, habilitados y con foto; sin sesión → igual que hoy
- [ ] La llave de caché distingue `todos` con y sin permiso (un rol sin permiso no recibe lo guardado para el admin)
- [ ] Migración: dos corridas → 1 acción y 1 fila en `rol_accion` para ROLE_ADMIN *(comprobado en base desechable el 2026-10-08)*
- [ ] Front: modelo deshabilitado → aviso, **✅ Habilitar modelo** (solo con el permiso Habilitar), 💾 Guardar y "Guardar en el modelo" apagados; tras habilitar, resumen con cuántos artículos caben
- [ ] Front: "Guardar en el modelo" con +5 → stock al modelo y pregunta "¿Deseas agregar los artículos de una vez?" → ventana 🧩; con −1 → "Se quitaron 1"
- [ ] Front: el recuadro de stock aparece (antes leía `r.data` y nunca salía)

### 2026-10-08 — Ventana 🧩 Agregar artículos (flujo A) y foto propia o del modelo
**Dónde:** `VarianteServiceImpl.repartirImagenes()` y `guardarConImagenes()` (campos `imagenesPropias`, `usarImagenDelModelo`); front `shared/alta-articulos`, `productos/producto/add`, `productos/producto/all`
**Tipo:** unitario · servicio · front
**Debe comprobar:**
- [ ] Sin `imagenesPropias` (Agregar artículo con varias tallas): la foto del primero la llevan todos, como siempre; no se exige que el micro devuelva la misma cantidad
- [ ] Con `imagenesPropias` en 3 artículos con 1, 0 y 2 fotos y el micro devolviendo [10, 20, 21] → [10], [], [20, 21]
- [ ] Con `imagenesPropias` y el micro devolviendo menos fotos de las enviadas → 400 "No se pudieron subir todas las fotos…" y no se guarda ningún artículo
- [ ] `usarImagenDelModelo` → el artículo queda ligado a la foto principal del modelo (sin subirla); modelo sin foto → artículo sin foto, sin error
- [ ] Dar de baja un artículo que usa la foto del modelo → la foto **no** se borra (sigue en `producto_imagen_copy`)
- [ ] Front: casillas solo de lo que el modelo tiene lleno; desmarcar borra el dato donde seguía igual al del modelo; "Te pasaste por N" apaga Guardar; "¿Cuántos?" fuera de rango apaga Guardar
- [ ] Front: Agregar modelo (alta) pregunta; actualizar **no** pregunta; 🧩 Productos va directo a los formularios

### 2026-10-08 — Tienda → Buscar: filtros combinados y precio a cobrar
**Dónde:** `IVarianteRepository.PRECIO_A_COBRAR`, `buscarVariantesAdmin` (talla/color/marca/precio), `buscarVariantesPublicoFiltrado`, `VarianteServiceImpl.filtrarVariantesAdmin` (llave de caché), `VarianteController` (`GET /v1/variantes/admin/filtrar`); front `variante/buscar`
**Tipo:** MySQL/H2 (consultas) · controller · front
**Debe comprobar:**
- [ ] "Con stock" + "Habilitadas" → todos los que tienen stock y están habilitados (artículo y modelo); no sale el deshabilitado ni el de stock 0
- [ ] Talla "m" (minúsculas) con filtros de admin → solo la M
- [ ] Precio 100–100 → el artículo de $100 del modelo y el de $150 con descuento activo a $100; **no** el de $150 con descuento apagado; 150–∞ → el de precio propio 150 y el de descuento apagado
- [ ] La consulta del catálogo público corre con precio (y sigue exigiendo foto, stock y habilitado)
- [ ] Dos búsquedas con distinta fecha/talla/precio no comparten caché
- [ ] Front: quitar un filtro vuelve a buscar con los que quedan; una respuesta vieja que llega tarde no pisa la lista; el precio espera a que dejes de escribir

### 2026-10-08 — Venta directa: nombres de 3 letras, correo y teléfono
**Dónde:** `ClienteSinRegistroImpl.validar()` (`POST /v1/clientes-sin-registro`), `VentaServiceImpl.saveVentaDetalle()` (`nombreReceptor` y cliente embebido); front `shared/validadores-persona.ts`, `variante/venta-directa`
**Tipo:** unitario · controller · front
**Debe comprobar:**
- [ ] Nombre "a" → 400 "El nombre debe tener al menos 3 letras"; "José" (con acento) → se guarda; "Jo3" → 400 (los números no cuentan)
- [ ] Apellido paterno "Lo" → 400 "…al menos 3 letras (o dejalo vacio)"; vacío → se guarda
- [ ] Correo "ana@gmail" → 400 "El correo no es valido"; "ana@gmail.com" → ok
- [ ] Teléfono "55123" → 400; "55 1234 5678" y "+52 55 1234 5678" → ok
- [ ] Venta con `nombreReceptor` "Jo" → 400 "El nombre de quien recibe debe tener al menos 3 letras (o déjalo vacío)"; vacío → ok
- [ ] Front: los mismos avisos debajo de cada campo; Guardar cliente y 💰 Cobrar apagados mientras haya un dato mal; después de cobrar, el buscador muestra el stock nuevo

### 2026-10-08 — Apartado: monto fijo y 🔁 Cambiar forma de cobro
**Dónde:** front `pedidos/detalle-pedido`, `abonos`, `pedidos/grupo-pedido`, `design-system.scss` (`.pk-monto-fijo`)
**Tipo:** front
**Debe comprobar:**
- [ ] Apartado → el monto viene con el saldo y no se puede editar (detalle, Créditos / Abonos, Pagar el grupo completo); "🔒 ¿Por qué no puedo cambiar el monto?" abre y cierra la explicación; "🔁 Cambiar a Ir pagando" abre el formulario con Ir pagando marcado
- [ ] Ir pagando con dinero → el recuadro Apartado gris con "🔒 No se puede: ya dio $X…" escrito (no solo al pasar el mouse)
- [ ] 🕓 Pendiente sale siempre; "Así está ahora" solo en un pedido Pendiente; nunca se puede elegir
- [ ] Al guardar el cambio, el mensaje "Quedó como …" dice qué sigue y se queda hasta "Entendido"

### 2026-10-07 — Datos legales del negocio (dominio `datoslegales`)
**Dónde:** `DatosLegales` (modelo), `DatosLegalesService`, `DatosLegalesJdbcAdapter`, `DatosLegalesController` (`GET`/`PUT /v1/datos-legales`), `SecurityConfig`, `migration_datos_legales.sql`
**Tipo:** unitario (dominio) · MySQL (adaptador) · controller (URL, status y permiso)
**Debe comprobar:**
- [ ] RFC `peaa800101ab1` → se guarda `PEAA800101AB1`; RFC de 12 (empresa) válido; `ABC123` → 400 con el mensaje del RFC
- [ ] Teléfono `(55) 1234-5678` y `+52 55 1234 5678` → `5512345678`; `12345` → 400 "El teléfono tiene que tener 10 dígitos"
- [ ] Correo `sin-arroba` → 400; texto en blanco → se guarda NULL
- [ ] Nombre de 151 caracteres → 400 "no puede pasar de 150 caracteres"
- [ ] `faltantes()` con todo vacío → los 4; con los 4 llenos → vacío y `completos = true`
- [ ] Sin fila en la tabla → GET devuelve todo null y `faltan` con los 4 (no 500)
- [ ] PUT dos veces → sigue habiendo una sola fila (id = 1)
- [ ] GET sin sesión → 200; PUT sin sesión → 401/403; PUT con Escritura en `admin/negocio` → 200
- [ ] Migración: primera corrida crea la tabla con el correo y las 2 columnas; segunda no cambia nada

### 2026-10-07 — Registro guarda la aceptación de Términos
**Dónde:** `RegistroService.registrarUsuario(…, aceptoTerminos)`, `RegistroRequest.aceptoTerminos`, `AuthController.registrar`
**Tipo:** unitario (servicio) · controller
**Debe comprobar:**
- [ ] `aceptoTerminos: true` → `acepto_terminos = 1` y `fecha_acepto_terminos` con la hora
- [ ] `aceptoTerminos: false` → 400 "Debes aceptar los Términos y condiciones para registrarte" y no se crea el usuario
- [ ] Sin el campo (front viejo) → se registra, `acepto_terminos = 0`, fecha NULL
- [ ] `aceptoPrivacidad: false` sigue rechazando igual que antes

### 2026-10-07 — Bots: no prometer lo que no dice el catálogo
**Dónde:** `ChatbotBase.SIN_PROMESAS` (dentro de `REGLAS_DE_RESPETO`)
**Tipo:** unitario
**Debe comprobar:**
- [ ] `REGLAS_DE_RESPETO` contiene el bloque de `SIN_PROMESAS` (lo usan todos los bots)
- [ ] El prompt del sitio, chat en vivo, Instagram y Facebook lo incluyen

### 2026-10-07 — Entrega aparte del pago: dominio `entrega` (📦 Entregar / Regresar)
**Dónde:** `hexagonal/entrega`: `Entrega.entregar()/regresar()`, `PedidoParaEntregar.estaPagado()`, `EntregaService`, `PedidosParaEntregarJdbcAdapter`, `EntregaController` (`POST`/`DELETE /v1/pedidos/{id}/entrega`), regla en `SecurityConfig`
**Tipo:** unitario (dominio) · servicio con puertos simulados · MySQL (adaptador) · controller (URL, status y permiso)
**Debe comprobar:**
- [ ] Contado 'Entregado' (cobrado) sin entregar → entregar → `[id]`; contado 'Pendiente' → 400 "todavía no está pagado (falta $X)"
- [ ] Apartado PAGADO → se entrega; Apartado abierto con $0 → 400 con el faltante exacto
- [ ] Ir pagando (FIADO) debiendo $150 → **sí** se entrega (E8)
- [ ] Cancelado → 400 "está cancelado"; ya entregado → 400 "ya está entregado"
- [ ] Grupo de 3 (uno cancelado, uno ya entregado) → entrega solo el que falta; el cancelado no se toca
- [ ] Grupo con un Apartado sin pagar → 400 "El pedido N del grupo todavía no está pagado"
- [ ] Regresar uno entregado → `entregado = 0`, `fecha_entregado = NULL`; uno sin entregar → 400; grupo → regresa todos los entregados
- [ ] Pedido inexistente → 400 "No existe el pedido N"
- [ ] Adaptador: un grupo **inactivo** (separado) no arrastra a los demás pedidos
- [ ] Controller: sin la acción `entregar` → 403; sin `regresar-entrega` → 403 en el DELETE; con ella → 200 `{data:{pedidos,entregado}}` y caché vaciada
- [ ] `PUT/DELETE /v1/pedidos/**` siguen con su regla de antes (la nueva va antes del comodín y no lo cambia)

### 2026-10-07 — `pedidos.entregado` en listas, detalle, venta directa y cancelar Ir pagando
**Dónde:** `IPedidoRepository` (5 consultas JSON), `TarjetasDePedidoLector` (`grupo.entregadoGrupo`), `PedidoServiceImpl` (detalle y cancelar), `AbonoServiceImpl.cancelar()`, `VentaServiceImpl` (`VentaDirectaRequest.entregado`), `migration_entrega_pedido.sql`
**Tipo:** MySQL (SQL nativo) · unitario (servicio)
**Debe comprobar:**
- [ ] Listas de admin y cliente traen `entregado` true/false (nunca null) y el detalle también
- [ ] Grupo con 2 vivos entregados y 1 cancelado sin entregar → `entregadoGrupo = true`; con uno vivo sin entregar → `false`
- [ ] Venta contado sin `entregado` → entregado=1 (como antes); con `entregado:false` → 0 y estado de pago sin cambio
- [ ] Venta Ir pagando sin campo → 1; con `false` → 0; Apartado siempre 0 aunque mande `true`
- [ ] Cancelar Ir pagando con entregado=0 → stock regresa, mensaje "Ir pagando cancelado. Stock devuelto…"
- [ ] Cancelar Ir pagando con entregado=1 → stock NO regresa (igual que antes); devolución de pagado → sí regresa
- [ ] Cancelar desde Mis pedidos (`PedidoServiceImpl`) → mismas dos reglas
- [ ] Migración: primera corrida marca entregado contado 'Entregado', todo FIADO y todo 'PAGADO'; deja en 0 Apartados abiertos, contados 'Pendiente' y cancelados; **segunda corrida no cambia nada** (aunque se haya regresado uno a mano)

### 2026-10-07 — Filtro de estado partido en Pago y Entrega
**Dónde:** `EstadoBuscado`, `PedidosFiltradosJdbcAdapter` (`ESTADO_CARD`, `PAGO_CARD`, `ENTREGA_CARD`, `GRUPOS`) — `GET /v1/pedidos/buscar?estado=…`
**Tipo:** MySQL (SQL nativo)
**Reemplaza** la entrada del 2026-10-06 "Filtro Estado…": PENDIENTE y POR_COBRAR ya no son opciones propias, valen FALTA_PAGAR.
**Debe comprobar:**
- [ ] FALTA_PAGAR trae contado sin cobrar + Apartado/Ir pagando abiertos; PENDIENTE y POR_COBRAR traen exactamente lo mismo
- [ ] PAGADO trae contado cobrado + crédito liquidado; CANCELADO solo cancelados
- [ ] FALTA_ENTREGAR / ENTREGADO por `entregado`, sin cancelados
- [ ] `PAGADO + FALTA_ENTREGAR` = pagados que no se lo han llevado (AND entre bloques)
- [ ] `FALTA_PAGAR + PAGADO` = la suma (OR dentro del bloque)
- [ ] Grupo: Falta entregar si **algún** vivo no está entregado; Entregado si todos los vivos lo están
- [ ] "Entrega más próxima" y "espera entrega" usan `entregado`, no el estado de pago

### 2026-10-07 — Agregar artículo sube o baja el stock del modelo (B1)
**Dónde:** `VarianteServiceImpl.aplicarAjusteStockModelo()` dentro de `guardarConImagenes()` (`POST /v1/variantes/guardarConImagenes`, `VarianteDetalle.ajusteStockModelo`)
**Tipo:** unitario (servicio con repositorios simulados) · MySQL (transacción)
**Debe comprobar:**
- [ ] Modelo 10, repartido 10, artículo nuevo con 3 y ajuste +3 → modelo 13, artículo guardado
- [ ] Mismo caso sin ajuste → 400 de stock (como antes)
- [ ] Ajuste −3 con modelo 10 y repartido 8 → 400 "No se puede dejar el modelo en 7: ya tiene 8 repartidos"
- [ ] Sin ROLE_ADMIN ni Escritura en productos/buscar, productos/agregar o tienda/venta → 400 "No tienes permiso…", modelo sin cambio
- [ ] Falla la subida de imagen después del ajuste → rollback: el modelo vuelve a su stock
- [ ] Varios detalles del mismo modelo con ajuste → se aplica una sola vez (el primero distinto de 0)
- [ ] Ajuste 0 o ausente → igual que antes

### 2026-10-07 — Gastos: el administrador puede agregar, editar y eliminar (`migration_accion_gastos_admin.sql`)
**Dónde:** acciones `agregar-gasto`, `editar-gasto`, `eliminar-gasto` de `gastos/buscar`
**Tipo:** MySQL (script)
**Debe comprobar:**
- [ ] Después de correrla, ROLE_ADMIN tiene las 3; segunda corrida no duplica filas
- [ ] Si las acciones no existían, las crea; si existían, solo agrega el permiso

### 2026-10-06 — Filtro "Estado" de Mis pedidos dice lo mismo que la card (Apartado nunca es "Pendiente")
**Dónde:** `PedidosFiltradosJdbcAdapter.ESTADO_CARD` (`GET /v1/pedidos/buscar?estado=…`) y `RamoPedidoDetalleServiceImpl.crearPedidoAnticipoFrase()`
**Tipo:** MySQL (SQL nativo) · unitario (servicio)
**Contexto:** un Apartado con `estado_pedido = 'Pendiente'` salía en el filtro "⏳ Pendiente" y su card decía "Por cobrar". El cobro de la frase de listón nacía así (tipo APARTADO, estado 'Pendiente').
**Debe comprobar:**
- [ ] Apartado con estado 'Pendiente' → filtro POR_COBRAR lo trae; filtro PENDIENTE **no** lo trae
- [ ] Ir pagando con estado 'Pendiente' → igual: POR_COBRAR sí, PENDIENTE no
- [ ] Apartado PAGADO → PAGADO; Apartado cancelado → CANCELADO
- [ ] Contado 'Pendiente' → PENDIENTE; contado 'Entregado' → ENTREGADO (sin cambio)
- [ ] Grupo (titular) sigue igual que R14 (no cambia)
- [ ] `crearPedidoAnticipoFrase` → pedido tipo APARTADO con estado APARTADO
- [ ] `BusquedaPedidosMysqlTest` existente: revisar si algún caso armaba un Apartado 'Pendiente' esperando PENDIENTE (quedaría viejo)

### 2026-10-06 — HOTFIX prod: "Crear artículos" (🧩 del modelo) hereda del modelo y el error de guardado dice qué falló
**Dónde:** `VarianteServiceImpl.guardarVariantesPorProductoConImagenes()` (`POST /v1/variantes/inicializarDesdeProducto`) y `CrudAbstractServiceImpl.typeError()`
**Tipo:** unitario (servicio con repositorios simulados) · controller (URL y status)
**Contexto:** en prod (`main`) los artículos nacían vacíos (sin color, marca, descripción, contenido neto ni categoría); en qa/dev ya heredaban desde el 2026-09-30. En prod el alta respondía 400 y la causa **no** era una columna obligatoria (esquema de `variantes` idéntico en qa y prod, ver `ESPECIFICACIONES_AMBIENTES.md`). Cualquier restricción de la base que no fuera duplicado (1062) salía con el texto "El codigo postal ya existe".
**Debe comprobar:**
- [ ] Modelo con color "Negro", marca "Jade", descripción "Bolsa", contenido "1 pza" y categoría 7, stock 1, sin artículos → crear 1 → 201 y el artículo nace con esos 5 datos y stock 1
- [ ] Modelo sin categoría → el artículo nace sin categoría (no truena)
- [ ] Modelo con stock 1 y un artículo habilitado con stock 1 → crear 1 → 404 "Stock insuficiente… Stock disponible: 0"
- [ ] Nunca hereda talla, presentación ni stock (stock siempre 1 por artículo)
- [ ] `save()` que choca con una columna obligatoria vacía (MySQL 1048) → 400 con "No se pudo guardar: Column '…' cannot be null" y una línea `log.error` con el código
- [ ] `save()` con duplicado (1062) → 409 con el mismo texto de antes (no cambia)
- [ ] Consulta para revisar en QA/prod lo que nació (contenido neto y categoría del modelo contra el artículo):
      `SELECT v.id, v.contenido_neto, p.contenido_neto, v.palabra_clave_id, p.palabra_clave_id FROM variantes v JOIN producto p ON p.id = v.producto_id ORDER BY v.id DESC LIMIT 5;`

### 2026-10-06 — Renombre variante → artículo: rutas `/v2/articulos` en espejo de `/v1/variantes`
**Dónde:** `VarianteController`, `ConfigurarRifaVarianteController`, `GanadorRifaControllerImpl.continuarVariante`,
`ProductosControllerImpl` (reporte sin artículos, compartir imágenes), `ResenaController`, `SecurityConfig`
**Tipo:** controller (MockMvc con seguridad real)
**Debe comprobar:**
- [ ] Para cada `requestMatchers` que contiene `/v1/variantes`, la misma regla contiene `/v2/articulos` (recorrer la configuración, no a mano).
- [ ] `GET /v2/articulos/para-pedido` sin token → 401; con token sin `agregar-articulo` ni `cambiar-articulo` → 403; igual que `/v1/variantes/para-pedido`.
- [ ] `GET /v2/articulos/getAll` y `/getOne/1` sin token → 401 (no públicos), igual que en `/v1`.
- [ ] `GET /v2/articulos/buscar?termino=bol` sin token → 200 con el mismo cuerpo que `/v1/variantes/buscar?termino=bol`.
- [ ] `GET /v2/articulos/5/producto-id` y `/v1/variantes/variante/5/producto-id` → mismo `productoId`.
- [ ] `PUT /v2/articulos/5/habilitar` con un rol sin la acción `habilitar` → 403.
- [ ] `DELETE /v2/articulos/deleteBy/5` con la acción `eliminar` → 200 `"Artículo eliminado correctamente"`.
- [ ] `/v2/configurarRifaArticulo/porRifa/1` sin pantalla de rifas → 403; con ella → mismo cuerpo que `/v1/configurarRifaVariante/porRifa/1`.
- [ ] `GET /v1/productos/admin/sin-articulos/reporte` sin la acción `descargar-excel` → 403; con ella → archivo `productos_sin_articulos.xlsx`.
- [ ] La app arranca sin "Ambiguous mapping" (las dos rutas de `producto-id` y la doble ruta de clase).

### 2026-10-06 — Permisos de Mis pedidos al día (`migration_accion_pedidos_filtros_y_cobro.sql`)
**Dónde:** catálogo `accion_submenu` / `rol_accion` de `pedidos/mis-pedidos` · `GET /v1/accion-submenu/**`
**Tipo:** MySQL (script sobre esquema real) + controller del catálogo
**Debe comprobar:**
- [ ] Sobre una base con las migraciones anteriores (18 acciones), queda con 27 y todas con ROLE_ADMIN.
- [ ] Correrla dos veces deja exactamente las mismas filas (etiqueta, descripción, categoría, orden, roles).
- [ ] Corre con `SQL_SAFE_UPDATES = 1` y al final lo deja en 1.
- [ ] Un rol que ya tenía `abonar` y `cobrar` los conserva y no recibe ninguna de las 9 nuevas.
- [ ] Las acciones de una misma categoría quedan con `orden` seguido (1–3, 4–8, 9–14, 15–20, 21–27); ninguna `orden` repetida.
- [ ] Si no existe el submenú `pedidos/mis-pedidos`, no inserta nada y no falla.
- [ ] `GET /v1/accion-submenu/...` devuelve las nuevas con su categoría para Gestión de roles.

### 2026-10-06 — Botón "−" quita la línea exacta (`detalleId`) y rechaza cantidad < 1
**Dónde:** `PedidoServiceImpl.eliminarDetallePedido(pedidoId, productoId, cantidad, detalleId)` ·
`DELETE /v1/pedidos/{pedidoId}/detalle/{productoId}?cantidad=&detalleId=`
**Tipo:** unitario del servicio (repositorios simulados) + controller
**Debe comprobar:**
- [ ] Pedido con dos tallas del mismo modelo (líneas 10 y 11, mismo `productoId`): con `detalleId=11` baja la línea 11, la 10 no se toca.
- [ ] El stock que sube es el de la variante de la línea 11, y el del producto sube lo mismo.
- [ ] Mismo artículo en una línea de promoción y en una suelta: con `detalleId` de la suelta, la quita sin decir "es parte de una promoción".
- [ ] `detalleId` de una línea que es de otro `productoId` → error "La linea N del pedido #P no es de ese producto" y no mueve stock.
- [ ] Sin `detalleId` funciona como antes (la primera línea de ese producto): compatibilidad con el front de prod.
- [ ] `cantidad=0` y `cantidad=-2` → 400 "La cantidad a quitar tiene que ser al menos 1"; ni la línea ni el stock cambian.
- [ ] Quitar la única pieza de la única línea → sigue rechazando ("es el ultimo articulo…").

### 2026-10-06 — Filtros de pedidos unidos por el grupo (R14 de `busquedapedido`)
**Dónde:** `PedidosFiltradosJdbcAdapter` · `GET /v1/pedidos/buscar`
**Tipo:** MySQL (`BusquedaPedidosMysqlTest`) — **ya escrito ese día**, aquí solo lo que faltó:
- [ ] Grupo con el **titular cancelado** y otro pedido debiendo: sale en "Por cobrar", no en "Cancelado".
- [ ] Grupo de **contado** con un pedido Entregado y otro Pendiente: sale en "Pendiente"; cuando todos están Entregados, en "Entregado".
- [ ] "Saldo a favor" cuando solo un miembro del grupo pagó de más (el titular no).
- [ ] "Con promoción" / "Ramos" cuando solo un miembro del grupo los tiene.

### 2026-10-06 — ⇄ con todas las piezas suma a la línea que ya está (R6)
**Dónde:** `EditarArticulosService.cambiarLineaNormal()` / `quitarComboYAgregar()` · `PedidoEditable.lineaDondeSumar()`
**Tipo:** unitario — **ya escrito ese día** (`EditarArticulosServiceTest`). Faltó:
- [ ] Adaptador JPA: después de sumar y borrar la línea vieja, `PedidoEditable.total()` releído no cuenta la línea borrada (prueba de repositorio con H2 o MySQL).

---

## Tests existentes que quedaron viejos

- **2026-12-14** `UsuarioServiceImplTest`: el constructor de `UsuarioServiceImpl` ahora pide `IUsuarioSubmenuEscrituraRepository`; se le agregó el mock solo para que compile, con el sí del dueño, porque tumbó el build de QA; sus casos no se revisaron (✏️ Editar por persona, falla 1.3.4). Desde ese día el Dockerfile usa `-Dmaven.test.skip=true` y ya no compila los tests.

**Revisión 2026-11-26:** el commit `75ccd8cc` (2026-11-02) ya actualizó `RolesControllerTest`, `CambiarTipoPedidoTest.pedidoEnGrupoNoCambia`, `VarianteStockDevolucionTest`, `VarianteStockValidacionTest` y `ChatbotComentariosTest` (se verificó leyendo el diff del commit: pasaron a 409 `ExceptionGlobal`, 422 `ExceptionStockInsuficiente`, «se cambia para todo el grupo», «Artículos habilitados correctamente.» y «Disponibilidad: sí hay»). Se marcan abajo con ✅; no se corrieron los tests en esta revisión (solo lectura).

- **2026-11-08 — Campañas:** los tests de campañas escritos el 2026-11-07 (`ParticiparEnCampanaTest`, `CampanaDominioYServiciosTest`, `MigracionCampanaTest`, `MigracionCampanaPersonasTest`, `CampanasJpaTest`, `PersonasCampanaJpaTest`, `PreciosDeCampanaEnPedidoJpaTest`, `VentaDirectaCampanaTest`) se escribieron antes de que el dueño recordara la regla de no escribir tests; se dejan (no se borran) y NO se mantienen. Siguen pasando hoy, pero ya no reflejan la regla nueva de la meta (todo suma, por fechas): `ParticiparEnCampanaTest.porMeta` (usa el acumulado fijo del puerto en memoria, no el cálculo por fechas) y `PersonasCampanaJpaTest` (prueba `acumulado(int,int)` por pedidos ligados, que ya no es el que usa la meta).

| Test | Rama | Desde | Por qué falla |
|---|---|---|---|
| `RenombreArticuloRutasTest`, `RenombreArticuloSecurityTest` | `feature/tema-jade-articulo` | 2026-10-06 | Prueban rutas `/v2/articulos/...` que esa rama del back todavía no tiene. No llegan a `dev`/`qa`. |
| `BusquedaPedidosMysqlTest` casos r3, r7 y r11 | `dev` | 2026-10-07 | Esperaban la semántica vieja del filtro de estado (Apartado 'Pendiente' en PENDIENTE, `ENTREGADO` = contado cobrado, "espera entrega" por estado de pago). Con la entrega aparte (`pedidos.entregado`) y los bloques Pago / Entrega devuelven otras filas. Los otros 17 casos pasan contra MySQL 8 local. **2026-10-13 (R16):** con 🕓 Pendiente otra vez aparte, la línea de `PENDIENTE` de r3 ya pasa (antes fallaba ahí); r3 sigue fallando más abajo, en `PAGADO`, por la entrega aparte. Antes y después del cambio fallan los mismos 4 (r2, r3, r7, r11). |
| `BusquedaPedidosMysqlTest` caso r2 (`r2_forma_de_cobro`) | `dev` | 2026-10-07 | Espera que "Contado" incluya los pedidos 🕓 Pendiente (900001, 900009). Desde el 2026-10-07 Pendiente es su propia forma de cobro (R2) y Contado es solo el ya cobrado. Corrida contra MySQL 8 el 2026-10-13: 16 de 20 pasan; fallan r2, r3, r7 y r11. **Nota 2026-11-26:** este test lleva `@EnabledIfSystemProperty(spring.datasource.url = jdbc:mysql:…)`: sin MySQL **se omiten los 20 casos** (no fallan); lo de «falla» se midió solo contra MySQL 8 local y **sin verificar si r2/r3/r7/r11 siguen fallando al 2026-11-26**. |
| `VarianteStockDevolucionTest.guardarConImagenes_elStockPropioNoCuentaComoDisponible`, `VarianteStockValidacionTest.pedirDeMasFalla` | `dev` | 2026-10-08 | ✅ **Resuelto el 2026-11-02 (commit `75ccd8cc`, «Pruebas actualizadas a los cambios deliberados», ya en `dev`): el test se actualizó al comportamiento nuevo.** Texto original: Esperan `ExceptionDataNotFound` (404) al pedir más stock del disponible. Desde los códigos HTTP correctos es `ExceptionStockInsuficiente` (**422**). El 2026-10-14 cambió el texto del aviso (*"El modelo «…» no tiene piezas libres…"*), pero sigue terminando en *"(Disponible: X, Solicitado: Y)"*, que es lo que revisan: no fallan por el texto. |
| `CambiarTipoPedidoTest.pedidoEnGrupoNoCambia` | `dev` | 2026-10-13 | ✅ **Resuelto el 2026-11-02 (commit `75ccd8cc`, «Pruebas actualizadas a los cambios deliberados», ya en `dev`): el test se actualizó al comportamiento nuevo.** Texto original: Busca el texto viejo *"deshaz el grupo"*. Un pedido unido sigue sin poder cambiarse solo, pero ahora el mensaje es *"…su forma de cobro se cambia para todo el grupo"* (409), porque el grupo completo sí se cambia (grupopedido R20). |
| `RolesControllerTest` (3 casos `..._devuelve400ConElMensaje`) | `dev` | 2026-10-08 | ✅ **Resuelto el 2026-11-02 (commit `75ccd8cc`, «Pruebas actualizadas a los cambios deliberados», ya en `dev`): el test se actualizó al comportamiento nuevo.** Texto original: Esperaban 400 del `catch` que tenía el controller. Ese `catch` se quitó: la regla rota ahora sale por `ExceptionGlobal` como **409**. El test arma MockMvc *standalone* sin `ExceptionGlobal`, así que la excepción sale sin manejar. |
| `ChatbotComentariosTest.conProductoLeDaAlBotLosDatosDeEseProductoConElPrecioNormalNuncaLaRebaja` | `dev` | 2026-10-14 | ✅ **Resuelto el 2026-11-02 (commit `75ccd8cc`, «Pruebas actualizadas a los cambios deliberados», ya en `dev`): el test se actualizó al comportamiento nuevo.** Texto original: Espera que la ficha del producto que ve el bot diga *"2 piezas"*. Por pedido del dueño (P4 de la revisión de prompts) el bot ya no ve cuántas piezas hay: la ficha dice *"Disponibilidad: sí hay"*. El resto del test (nombre, color, precio $350, la rebaja que no se anuncia) sigue igual. Compila; solo falla esa línea. |
| `BuscarPedidosControllerTest` (ajustado, **no** falla) | `dev` | 2026-10-14 | No es una falla: el controller recibe ahora el caché (`ListasDePedidosEnCache`) y el test se tuvo que tocar **solo para que compile** (se le pasa un caché apagado). Si no compila, el Dockerfile (`-DskipTests` sí compila los tests) rompe el deploy. `src/test/resources/application.properties` lleva `pedidos.lista.cache.habilitado=false` para que ningún test dependa de Redis. |
| `BusquedaPedidosMysqlTest` casos r3, r7 y r11 | `dev` | 2026-10-07 | Esperaban la semántica vieja del filtro de estado (Apartado 'Pendiente' en PENDIENTE, `ENTREGADO` = contado cobrado, "espera entrega" por estado de pago). Con la entrega aparte (`pedidos.entregado`) y los bloques Pago / Entrega devuelven otras filas. Los otros 17 casos pasan contra MySQL 8 local. |
| `VarianteStockDevolucionTest.habilitar_articuloViejoConStock_siAlcanzaNoSeToca` | `rename/variante-a-articulo` | 2026-10-08 | Espera "Variantes habilitadas correctamente."; con el renombrado el mensaje dice "Artículos habilitados correctamente." Solo cambia el texto, el stock se comporta igual. ✅ Arreglado en `75ccd8cc` (2026-11-02): ya espera «Artículos habilitados correctamente». |
| `ArticuloAVenderTest` (`productoDeshabilitado`, `soloModelo`, `productoPrimero`) | `rename/variante-a-articulo` | 2026-10-08 | Esperan "…el producto está deshabilitado…"; ahora dice "…el **modelo** está deshabilitado…" (§1.3 de `RENOMBRE_VARIANTE_A_ARTICULO.md`). La regla no cambió. |
| `EditarArticulosServiceTest.productoDeshabilitadoNo` | `rename/variante-a-articulo` | 2026-10-08 | Igual: espera "el producto está deshabilitado o dado de baja"; ahora "el modelo…". |

### 2026-11-10 — Actualizar producto: quitar la categoría
**Dónde:** `ProductosServiceImpl.guardarProducto` (rama de producto existente), `ProductoDetalle.quitarPalabraClave`.
- [ ] Productos → Buscar → Actualizar: quitar la categoría y guardar → al volver a abrir el producto ya no la trae; Productos → Buscar con ese filtro ya no lo lista (limpiar caché).
- [ ] Actualizar un producto SIN tocar la categoría la conserva; Nuevo producto y la carga rápida de imágenes no cambian.
- [ ] Un artículo cuyo producto ya no tiene categoría, al guardarlo sin categoría queda sin categoría.

## Fletes · las ventas no se ligaban a los viajes aunque el viaje cubriera todo el stock (2026-11-12)
Causa (probada en QA vendiendo de una pieza en una pieza): `VentaServiceImpl.saveVentaDirecta` descuenta el stock con JPA (sin flush) y después `LigasDeVentaJdbcAdapter.existenciaActual` lo leía con SQL directo, así que veía el stock de ANTES de la venta; `AsignarViajeAVentaService` suma «cantidad» a esa existencia y da por «sin viaje» `cantidad` piezas de más (pieza 1 = sin viaje, pieza 2 en adelante sí ligaba; una venta de 3 piezas quedaba toda sin viaje).
Cambio: `LigasDeVentaJdbcAdapter.existenciaActual` hace `em.flush()` antes de leer.
Debe comprobar (QA, producto cuyo stock = piezas de sus viajes, p. ej. «Con flete B» con 10): vender 1 pieza → ya liga al viaje más viejo (no queda «sin viaje»); vender 3 piezas → las 3 ligan (primero el viaje más viejo, luego el siguiente); reporte por categoría «Piezas sin viaje» = 0; venta de más piezas que las de los viajes → solo el resto queda sin viaje; devolver la venta → las piezas vuelven al viaje. Producto con stock mayor que sus viajes (piezas viejas sin viaje) → esas salen primero, igual que antes.
Pendiente aparte: borrar un viaje que ya tuvo ventas (aunque se hayan devuelto) responde 409 con el texto «No se pudo guardar el viaje: revisa que los productos no estén repetidos…», que no explica el motivo real.

---

## PENDIENTES PARA LO QUE SIGUE (anotado 2026-11-15, mientras el dueño prueba en QA)
**Fletes**
- **Aviso piezas > stock:** en el viaje, avisar cuando las piezas de un producto superen su stock actual (señal de que falta subir el stock). Pregunta hecha al dueño; sin respuesta aún.
- **Piezas al traer un producto al viaje:** hoy arrancan con el stock actual (mínimo 1; los de stock 0 no entran en lote). Decisión pendiente: ¿con el stock, o vacías para que las escriba? (Recordar: las piezas del viaje NO cambian el stock; con stock 1000 y viaje de 2, las 998 «sin viaje» se venden primero y el flete tarda en recuperarse.)
- **Viajes ya armados con 1 pieza:** botón «Poner las piezas = stock actual» (pisaría lo escrito a mano). Ofrecido, sin respuesta.
- **Selector de categoría de Fletes** que arranque en JUGUETES (hoy arranca en «Todas»). Ofrecido, sin respuesta.
- **Reporte por categoría:** confirmar si el flete que ya es ganancia (viaje cubierto) sale con columna propia; en el reporte del viaje sí sale.
- Mensaje poco claro del 409 al borrar un viaje con ventas, y poder borrar viajes cuyas ventas se devolvieron.
**Pedidos / campaña**
- **Datos del cliente en Créditos / Abonos:** hoy «Agregar datos del cliente» solo está en el detalle del pedido; falta ahí.
- **Correo obligatorio con campaña vigente** al registrar cliente (hoy opcional, sin verificar): sin correo no hay a dónde mandar el QR. Pregunta hecha, sin respuesta.
- **Hallazgos de la revisión que NO se corrigieron:** doble clic puede crear dos personas con el mismo correo (índice único `LOWER(correo)` + reintento); un cliente que ya tiene código y otro correo puede recibir uno nuevo (leer el cliente del pedido y usar `porCliente`); sin límite de envíos de QR por administrador; los reportes agrupan el precio puesto a mano como «OTRO» (agregar tipo `MANUAL` a `ClasificadorTipoPrecio`); el precio manual no se ve marcado en el detalle del pedido; sin migración `personas.disponible()=false` responde «no hay campaña vigente».
- **Correos que no llegan:** falta el resultado de `kubectl logs … | grep "Correo enviado|Error enviando correo"`; en QA el host SMTP es un nombre temporal (`hapi.hosting-mexico.net`): confirmar si ya se puede volver a `mail.novedades-jade.com.mx`. Todo fallo de envío solo queda en el log (el reenvío del QR desde el pedido ya avisa si falla).
**Producción** (nada se sube sin orden expresa): el arreglo del NaN en el ticket (fecha) probablemente también está en producción; «Venta directa sin verificación de correo con campaña» y «cambio de precio», «enviar QR desde el pedido» y «datos del cliente» están solo en dev y qa.
**Documentación:** sincronizar `CAMBIOS_FRONT.md` con `/home/user/documentos_front_back_nodevedaades_jade` (regla del `CLAUDE.md`); quitar marcas de versión temporales si siguen en dev/qa.

## Datos del cliente / quien recibe en el pedido + errores entendibles (2026-11-16)
**Debe comprobar (back, sin tests automáticos por regla del proyecto):**
- `migration_pedido_datos_visibles.sql` corre dos veces sin error y deja la columna `pedidos.datos_visibles`; con ella, lista de pedidos y detalle cargan igual que antes.
- `PUT /v1/pedidos/{id}/datos-cliente`: corrige un cliente sin registro (todos los campos); rechaza cliente con cuenta, pedido cancelado, pedido sin cliente y datos inválidos; solo ADMIN (401/403 con otro rol).
- `PUT /v1/pedidos/{id}/datos-visibles`: acepta CLIENTE/RECEPTOR; rechaza RECEPTOR sin nombre de quien recibe y CLIENTE sin cliente; `PUT /entrega` con nombre vacío rechazado si está en RECEPTOR.
- Errores: repetir un código de barras (Nuevo producto y Agregar artículo) → mensaje «El código de barras «X» ya está registrado…», no el texto de MySQL; el log del servidor sí trae el detalle técnico; mensajes que ya eran claros salen iguales.
**Pendiente para después (anotado):** que el permiso de editar estos datos sea configurable por rol (hoy solo ADMIN, fijo en `SecurityConfig`).

## Hotfix de protección a producción (2026-11-26)
**Dónde:** `ClasificadorTipoPrecio.origenesDe`, `ProductosControllerImpl` (`obtenerProductos`, `buscarNombreOrCodigoBarra`), `VarianteController.tope()` y `AbstractController.findAll` (`MAXIMO_POR_PAGINA`), `application-docker.yml` (swagger).
**Debe comprobar:**
- Prod con `exigir-header-refresh: true`: iniciar sesión, esperar a que caduque el access token (15 min) o forzar un refresh → la sesión se renueva sin pedir login; cerrar sesión funciona. `curl -X POST .../auth/refresh` SIN el encabezado `X-Requested-With` → 403 «Falta el header X-Requested-With»; con el encabezado → 401 «No hay refresh token» (sin cookie) o 200 (con cookie).
- CORS de prod: una petición con `Origin: https://venta-bolsas-online.netlify.app` ya no recibe `Access-Control-Allow-Origin`; con `Origin: https://shop.novedades-jade.com.mx` sí.
- Sin la tabla `detalle_pedido_precio_grupo` (o sin su columna `origen`): `origenesDe` devuelve mapa vacío, no lanza y NO marca la transacción para deshacerse (un cobro/abono a crédito se guarda). Con la tabla: devuelve `{id → GRUPO/CAMPANA}` como antes; si la migración se corre con el back vivo, empieza a leerla sola en ≤ 1 minuto.
- `GET /v1/productos/obtenerProductos?size=1000000` y `/buscarNombreOrCodigoBarra?size=1000000` → se atienden con 200 por página; `size=50` igual que antes; `size=0` o negativo → 1.
- `GET /v1/variantes/buscar`, `buscar-filtrado`, `porProducto/{id}/paginado`, `imagenes/{id}/paginado`, `paginado/resumen` con `size=1000000` → 200 por página; `GET /v1/variantes/getAll?page=0&size=1000000` → 1000 por página.
- Con perfil `docker`: `/v3/api-docs` y `/swagger-ui/index.html` responden **500** (el manejador genérico convierte la ruta inexistente en 500, con stack trace en el log; no expone nada) y `/swagger-ui.html` 401. Si se quiere 404, agregar un manejador de `NoResourceFoundException` (cambio aparte). Medido con el contexto de prueba, no con el perfil `docker` completo.
- `GET /v1/clientes/getAll?page=-1&size=1000000` (admin) → página 0 con 1000 elementos, sin 500.
- (Cerrado en el hotfix 2 de abajo: simular-pago y el webhook de Facebook sin firma.)

## Hotfix 2 de protección a producción (2026-11-26)
**Dónde:** `MercadoPagoController` (se borró `simularPago`, `POST /v1/mp/test/simular-pago/{intentId}`), `MercadoPagoService` (se borró `simularPagoCompletado`, sin más usos) y `FacebookWebhookController.firmaValida` (secreto vacío = rechazar).
**Debe comprobar:**
- `POST /v1/mp/test/simular-pago/x` (admin) → **500** «Error interno del servidor» (medido con el contexto completo: la ruta ya no existe y el manejador genérico la convierte en 500; no se ejecuta nada), sin sesión → 401; si se quiere 404 hay que agregar un manejador de `NoResourceFoundException` (cambio aparte); un intento en `PROCESSING` no cambia a `FINISHED` ni su pedido a pagado. `/v1/mp/iniciar`, `/estado/{id}`, `/webhook`, `/cancelar/{id}`, `/historial`, `/historial/pedido/{id}`, `/historial/estado/{e}` y `/historial/mp` siguen respondiendo igual que antes.
- Webhook de Facebook con `FACEBOOK_APP_SECRET` vacío: `POST` sin firma → 403 y el bot NO recibe nada; `POST` con cualquier firma `sha256=...` → 403; el log dice «FACEBOOK_APP_SECRET no configurado: webhook rechazado».
- Con secreto configurado: firma correcta (`sha256=` + HMAC-SHA256 del cuerpo) → 200 y se procesa el comentario/mensaje; firma incorrecta o ausente → 403.
- `GET /v1/redes-sociales/facebook/webhook?hub.mode=subscribe&hub.verify_token=...&hub.challenge=x` con `FACEBOOK_WEBHOOK_VERIFY_TOKEN` vacío → 403 (ya era así); con token correcto → devuelve el challenge.
- En prod, tras el deploy: `kubectl exec ... sh -c 'echo ${#FACEBOOK_APP_SECRET}'` > 0, y comentar en una publicación de prueba confirma que el bot sigue contestando.
**Bajado a dev/qa el 2026-11-26** con la versión de `main` (conflictos resueltos a su favor): el simulador de pago se borró también en dev/qa y el webhook de Facebook ya no acepta sin firma en ningún perfil (se quitó `facebook.permitir-sin-firma`).

## Hotfix 3 de protección a producción (2026-11-26): reportes atorados y margen negativo
**Dónde:** `ReporteCategoriaController.generar` (límite de 3 solo con reportes de menos de 15 min; si `procesador.procesar` lanza, fila a ERROR + 503), `ReporteLimpiezaScheduler.marcarAtorados` (cada 5 min, `MINUTOS_MAXIMOS_EN_CURSO = 15`), `IReporteGeneradoRepository` (`countByUsuarioAndEstadoInAndCreadoAfter`, `marcarErrorLosAtorados`, `marcarErrorSiPendiente`), `ArmarReporteService` + `ReglasReporte.margenGuardable`, `CalculosPrecioJpaAdapter` (omite filas inválidas) y `IProductoCalculoPrecioRepository.ultimosPorProducto` (filtra margen fuera de 0–100).
**Tipo:** integración con MySQL (JPQL con UPDATE y conteo por fecha) + unitario (`margenGuardable`) + controller.
**Debe comprobar:**
- [ ] Usuario con 3 filas PENDIENTE/GENERANDO de hace 30, 40 y 600 min pide un reporte → 202. Con 3 filas de hace 1, 5 y 14 min → 429 «Ya tienes 3 reportes armándose».
- [ ] `procesar` lanza `TaskRejectedException` → respuesta 503 y la fila queda `ERROR` con error «No se pudo poner en cola el reporte.» (no PENDIENTE).
- [ ] `marcarAtorados` con filas PENDIENTE de 30 min y GENERANDO de 20 min → ERROR; PENDIENTE de 3 min y GENERANDO de 14 min → no cambian; LISTO y ERROR viejos → no cambian.
- [ ] `margenGuardable`: 0 → sí; 49.99 → sí; 99.99 → sí; -0.01 → no; 100 → no; null → no. Reporte con producto compra 100 / venta 80 (margen -25) → no guarda cálculo; compra 50 / venta 100 → guarda con 50.00; compra 10 / venta 10 → guarda con 0.00.
- [ ] Con una fila de `producto_calculo_precio` con margen -20 (última de su producto): `GET /v1/calculos-precio` → 200 con los demás productos y `totalRegistros` sin contarla; `.../producto/{id}/ultimo` → 204; `.../producto/{id}` → 200 sin esa fila.
**Corrida a mano el 2026-11-26 contra MySQL 8 local (prueba temporal ya borrada):** todos los casos de arriba salieron como se espera, excepto que `margenGuardable` se probó solo por sus efectos en el reporte.

## Hotfix 4 de protección a producción (2026-11-26): scripts .sql en static/
**Dónde:** `SecurityConfig.filterChain`, matcher `denyAll` justo después del preflight CORS (patrones Ant `/**/*.sql`, `/**/*.sql/**`, `/openapi.yml` y `/openapi.yml/**`, sin distinguir mayúsculas). Los archivos siguen en `src/main/resources/static/` (los tests `Migracion*Test` los leen del disco, no del classpath).
**Tipo:** prueba de contexto completo con servidor real (`@SpringBootTest(RANDOM_PORT)` + cliente HTTP, JWT real con `JwtUtil`, MySQL y Redis locales); se usa servidor real porque MockMvc no reproduce lo que hacen Tomcat y el firewall de Spring con rutas como `%2f` o `%00` (con MockMvc el archivo sí se servía antes del arreglo, medido: 200 con el SQL).
**Antes (medido el 2026-11-26):** `GET /mis-productos/migration_pedido_datos_visibles.sql` sin sesión → 401; con token `ROLE_USUARIO` (clienta) → **200 con el SQL**; con `ROLE_ADMIN` → 200. Igual con `migration_campana.sql`, `openapi.yml` (200) y con `/%6Digration_campana.sql` (200).
**Debe comprobar:**
- [ ] Sin sesión: `GET /mis-productos/migration_pedido_datos_visibles.sql`, `/migration_campana.sql`, `/openapi.yml` → 401, sin contenido del archivo.
- [ ] Clienta (`ROLE_USUARIO`): los mismos → 403 «No tiene permisos para acceder a este recurso», sin contenido.
- [ ] Admin (`ROLE_ADMIN`): los mismos → 403 (los .sql no se bajan por HTTP ni el admin; se corren a mano en la base).
- [ ] Variantes que antes colaban o podían colar: `/migration_campana.SQL` (mayúsculas), `/migration_campana.sql?x=1`, `/migration_campana.sql/` (diagonal final: **servía el archivo con 200** hasta agregar `/**` al patrón), `/sub/dir/migration_campana.sql`, `/%6Digration_campana.sql` (codificado), `/OPENAPI.YML`, `/openapi.yml/` → 401 sin sesión y 403 con sesión. `/imagenes/../x.sql`, `//x.sql` y `/;x/x.sql` los rechaza el firewall de Spring con 400; `%00` y `%2f` los rechaza Tomcat con 400 (página HTML).
- [ ] Lo demás no cambió, con y sin sesión: `GET /mis-productos/imagenes/logo_fondo.png` y `logo_sin_fondo.png` → igual que antes (con sesión 200 `image/png`; sin sesión 401, ya era así), `GET /v1/productos/obtenerProductos` y `/v1/negocio/estado` → 200 públicos, `/swagger-ui/index.html` y `/actuator/health` → 200.
- [ ] `AutorizacionPorEndpointTest` (149) y las 5 `Migracion*Test` siguen en verde.
- [ ] En prod, tras el deploy, con nginx delante: `curl -i https://<dominio>/mis-productos/migration_campana.sql` → 401 (sin sesión) y con token de una clienta → 403.
**Corrida a mano el 2026-11-26 (prueba temporal ya borrada):** todo lo anterior salió como se espera, salvo la última casilla (nginx real, no se pudo probar desde el contenedor).

## WhatsApp — horario de atención, aviso por correo e imagen obligatoria (2026-11-27)
**Dónde vive:** `HorarioDeAtencion`, `RecibirMensajeWhatsappService.escalar`, `PoliticaDeRespuestaWhatsapp.fueraDeHorario` / `adjuntoFueraDeHorario`, `HorarioDeAtencionNegocioAdapter`, `AvisoAdministradorCorreoAdapter`, `ChatbotWhatsappService.filtrarCatalogoDelCanal` / `seccionHorario`, `IVarianteImagenRepository.idsConImagen`.
**Debe comprobar:**
- Horario 10:00–18:00: a las 09:59 y a las 18:00 está cerrado; a las 10:00 y 17:59 abierto. Cierre antes que apertura cruza medianoche. Sin una de las dos horas, o iguales → no hay horario.
- Con la hora en UTC, 17:00Z es 11:00 en México (abierto) y 04:00Z es 22:00 del día anterior (cerrado).
- Dentro del horario, el cliente pide una persona: sale el saludo, el bot se aparta 30 min, la conversación queda marcada y llega UN correo.
- Fuera del horario, mismo caso: sale el texto con el horario («de 10:00 a.m. a 6:00 p.m.»), el bot NO se aparta, queda marcada y NO hay correo. Una pregunta normal fuera de horario la contesta el bot como siempre.
- Foto o audio fuera de horario: el texto dice que por aquí no se ven y da el horario.
- Sin horario configurado, o si leerlo falla: se trata como abierto y no se da ninguna hora.
- Si el correo falla, se contesta igual y la conversación queda marcada.
- Un artículo con stock pero **sin imagen** no aparece en lo que ofrece el bot de WhatsApp; el chatbot de la tienda, el chat en vivo, Facebook e Instagram siguen mostrándolo igual que antes.
- El bot no habla de fines de semana por su cuenta; pregunta el lugar de entrega.
**Sin probar (necesita QA real):** el correo saliendo de verdad, la consulta de imágenes contra MySQL, y cómo responde la IA con las reglas nuevas.
**Agregado tras la revisión independiente (2026-11-27), debe comprobar además:**
- Fuera del horario, el cliente pide una persona y luego insiste («prefiero esperar»): el segundo texto NO repite «Ahorita no hay una persona disponible»; dice «Una persona te atiende desde las 10:00 a.m.».
- Si el asistente falla o dice algo interno (el cliente no pidió una persona): el correo dice «el asistente no pudo contestar» y, fuera de horario, el texto no pregunta «¿qué prefieres?».
- «¡Hola!» y la presentación solo en el primer mensaje; a mitad de conversación los textos de escalada empiezan directo.
- El asunto del correo no lleva saltos de línea ni pasa de ~60 caracteres del nombre de perfil.
- Un SMTP lento no retrasa la respuesta al cliente ni el procesamiento de otros mensajes (el aviso va en otro hilo; si la cola de 50 se llena, se descarta con un aviso en el log).
- El bot en QA manda las ligas de la tienda de QA (`app.tienda-base-url`), no las de producción.
- El bot no dice «una persona se pondrá en contacto» a quien solo pregunta si entregan en un lugar.

## WhatsApp — el bot genera el Apartado (fase 2, 2026-11-27)
**Dónde vive:** `hexagonal/whatsapp` → `InterpreteDeMarcas` (+ `JsonPlano`), `ValidadorDeSolicitud`, `Confirmacion`, `Telefonos`, `TextosDePedido`, `PedidoPorWhatsappService`, `RecibirMensajeWhatsappService.atenderMarcasDePedido`, `PoliticaDeRespuestaWhatsapp.interpretar`; `PedidosApartadoVentaAdapter`, `CatalogoParaPedidoJpaAdapter`, `LugaresDeEntregaJpaAdapter`, `BorradoresDePedidoMemoriaAdapter`, `DatosConocidosJpaAdapter`, `NotificacionesDePedidoCorreoAdapter`; `ChatbotWhatsappService.REGLAS_PEDIDO` / `referenciaDeArticulo`, `ChatbotBase.referenciaDeArticulo`; `IClienteSinRegistroRepository.findFirstByNumeroTelefonicoOrderByIdDesc`.
**Tipo:** unitario (dominio y servicio con puertos simulados) · integración con el back completo (H2 o MySQL) · prueba real con la IA y Meta
**Ya se comprobó el 2026-11-27 con programas desechables (no se dejaron en el repo):** 114 comprobaciones del dominio y los servicios con puertos falsos, y de punta a punta con la aplicación completa arrancada sobre H2 (Apartado creado de verdad con `VentaServiceImpl`: tipo APARTADO, total pagado 0, no entregado, stock descontado, sin venta, observaciones y link, cliente reutilizado en el segundo pedido, carrera de stock, falla técnica). **No** se probó contra MySQL, ni con la IA real, ni con el correo saliendo, ni contra Meta.
**Debe comprobar:**
- [ ] Marca: JSON válido con comillas escapadas, llaves dentro de un texto, `ref` como número o como texto; JSON roto, sin cerrar, demasiado anidado o sin objeto → `MarcaDePedidoInvalidaException`, nada se crea y se pide repetir los datos; la marca (rota o no) y las `[ref N]` **nunca** llegan al cliente, aunque el bot no tome pedidos
- [ ] «Sí» limpio crea el pedido (sí, si, 👍, ok gracias, claro que sí, confirmo mi pedido); «no», «sí pero en talla M», «cambia la cantidad», «sí, y mándame foto» NO lo crean y descartan el resumen
- [ ] El resumen se usa una sola vez: dos «sí» seguidos (o el mismo mensaje reenviado) crean **un** pedido; a los 31 min el «sí» ya no crea; cada conversación tiene su resumen
- [ ] El modelo no manda precio: aunque diga otro total en su texto, el resumen y el pedido salen con el precio de la base (incluido el descuento solo si el artículo lo tiene activo)
- [ ] Artículo: inexistente, de catálogo interno (flores), deshabilitado (él o su producto), sin imagen, sin stock suficiente (dice cuántas hay), con precio 0 → no se ofrece y no se crea; el mismo artículo repetido se suma
- [ ] Datos: sin teléfono (o de menos de 10 dígitos) no se cierra y se explica; sin nombre, correo con formato malo, sin quién recibe, sin dirección o sin lugar → se pide lo que falta; recoger en el local no pide dirección; número de WhatsApp con y sin «1» después del 52 → 10 dígitos
- [ ] Lugar: solo los del catálogo (sin importar acentos ni mayúsculas; «centro de Tejupilco» sirve si apunta a una sola zona); otro lugar → «no llevamos a X» + lista real de zonas + recoger en el local, y no se crea
- [ ] Pedido creado: tipo APARTADO, `total_pagado` 0, no entregado, sin venta, `observaciones` = «Pedido hecho por WhatsApp +número» (+ nota del cliente), `url_facebook` = `https://wa.me/<número>`, lugar, dirección y quién recibe guardados; con «ir pagando» la nota «cambiar a Ir pagando cuando llegue el enganche», sin decirlo no hay nota
- [ ] Un campo con saltos de línea, caracteres de control o muy largo se limpia/recorta antes de guardarse; el HTML de los correos va escapado
- [ ] Mismo teléfono, nombre y correo → se reutiliza el cliente sin registro (no se duplica); con otro nombre o correo → cliente nuevo; si la venta falla no queda un cliente suelto (una sola transacción)
- [ ] Se agotó el artículo entre el resumen y el «sí» → no se crea, mensaje «ya no está disponible», **sin** correo de fallo; falla técnica (sin cuenta vendedor, error de base…) → no se crea nada, mensaje amable sin detalle técnico, conversación marcada y correo al administrador con el motivo y los datos
- [ ] Correos: ticket al cliente y venta al administrador; si el ticket no sale, el bot lo dice y el pedido igual queda; sin `chat.admin-email` no truena
- [ ] Cancelar: `##CANCELAR[88]##` → se anota el número, correo al administrador, conversación marcada, el bot no confirma nada del pedido; sin número → lo pide; el bot nunca da estado, total ni existencia de pedidos
- [ ] Interruptor apagado (por defecto): el modelo no recibe reglas de pedido ni «ref», la marca que escriba se borra y no se crea nada; encendido: el catálogo trae `[ref N]` solo en WhatsApp (el sitio web, el chat en vivo, Facebook e Instagram no cambian)
- [ ] Permisos: no hay ningún endpoint nuevo; el único camino a crear pedidos es el webhook firmado de Meta
- [ ] **Con la IA y Meta de verdad (QA):** flujo completo hablando como cliente real; que el modelo escriba la marca con JSON válido y la «ref» correcta; que no muestre «ref» ni precios inventados; que no pida datos que ya tiene; que no ofrezca «ir pagando» sin que lo pidan; que un cliente que ya pidió antes reciba la propuesta de sus datos

### Agregado tras la revisión independiente de la fase 2 (2026-11-27), debe comprobar además
**Ya se comprobó con programas desechables (178 + 5 comprobaciones, y de punta a punta con H2):** todo lo de abajo salvo lo marcado «con la IA/Meta de verdad».
- [ ] **C1:** el «sí» (u «ok») escrito ANTES de que saliera el resumen (p. ej. «Sí» a «¿este es tu correo?» y «Ok» enseguida) NO crea el pedido ni manda nada; uno escrito ≥ 3 s DESPUÉS sí. Si Meta rechaza el resumen o se cierra la ventana → no queda borrador y la conversación se marca; el «sí» siguiente no crea. `proponer` no guarda el borrador: lo guarda `resumenEnviado` solo con estado ENVIADO.
- [ ] **I1:** con precio de grupo o de campaña el «¡Listo!», el ticket y el correo al dueño llevan las líneas y el total REALES (no los del resumen); si el precio cambió entre el resumen y el «sí» → no se crea, sin correo de error, nuevo resumen con precios de hoy (y hay que confirmarlo otra vez); si se agotó → «ya no está disponible» sin correo.
- [ ] **I2:** nunca se dice cuántas piezas quedan («No tengo esa cantidad…»).
- [ ] **I3:** «sí» cuando el resumen venció o se perdió (último mensaje del bot = «¿Confirmas tu pedido?») → texto fijo «tu resumen ya venció», el modelo no se consulta; un «sí» sin resumen en el hilo sí va al modelo.
- [ ] **I4:** «Sí, confirmo mi pedido por favor» confirma; «¿ya está listo?», «¿correcto?», «ok?» no confirman, piden «responde solo SÍ» y el resumen sigue vivo; «¿cuánto es el envío?» descarta el resumen.
- [ ] **I5:** una persona toma la conversación o el bot se aparta → el resumen se descarta; un mensaje con el bot pausado también lo descarta.
- [ ] **I6:** con `max-apartados-abiertos=3`: con 2 abiertos se puede, con 3 no (pasa a persona + correo al dueño), se revisa también al confirmar; 0 = sin tope. Cuenta solo Apartados/Ir pagando no cancelados y no entregados hechos desde ese número (SQL probado en H2; probar en MySQL).
- [ ] **I7:** el correo/dirección de un pedido hecho desde OTRO número nunca se propone; el modelo ve `a***@correo.com` y «Calle ***»; `usarDatosPrevios:true` pone los datos reales; con un correo enmascarado copiado por el modelo no se usa.
- [ ] **M1:** 11 artículos distintos → «máximo 10»; 10 artículos con nombres, dirección y nota al tope caben en 4096 y conservan la pregunta de confirmación y el aviso de privacidad.
- [ ] **M2:** `"1 o 2"`, `"-7"`, `-7` → null (cantidad o ref inválidas); `"12"` y `3.0` sí. **M4:** se quita `ref 123`, `(ref 123)`, `ref: 123`, `[ref 123]`, sin tocar palabras como «Prefiero».
- [ ] **M3:** los correos del pedido salen en otro hilo (cola de 50), no retrasan la respuesta, no escriben nombres en el log; con la cola llena no truena.
- [ ] **M5:** `##HUMANO##` junto a `##PEDIDO{..}##` → gana la persona y no se crea resumen; `{` lejos de `##PEDIDO` no es una marca y `limpiar` no borra texto ajeno.
- [ ] **M6 (fase 1):** fuera de horario, el 2.º y el 3.º intento de pedir una persona reciben el aviso corto, nunca el largo otra vez.
- [ ] **M7:** número no mexicano → se pide teléfono de 10 dígitos una vez y a la segunda se pasa a una persona (sin bucle); sin `whatsapp.bot.usuario-id` se usa la ROLE_ADMIN activa de id más bajo; `CerebroWhatsappAdapter` decide «hay persona ahora» con el `Clock` inyectado.
- [ ] **M8:** fallo al crear fuera de horario → no dice «muy pronto», da el horario.
- [ ] **Con la IA y Meta de verdad (QA):** que el modelo use `usarDatosPrevios`, respete «máximo 10 artículos», no diga «quedó apartado» y no pida el teléfono en bucle con un número extranjero.
- [ ] **I5 (cierre):** el resumen se descarta cuando una persona contesta desde la pantalla o pulsa «Tomar»: aunque el bot reanude a los N minutos, un «ok» posterior no crea un 2.º Apartado.
- [ ] **N1:** un «sí» escrito menos de 3 s después del resumen (o antes) recibe «responde solo SÍ…», no se pierde en silencio y no descarta el resumen.
- [ ] **N2:** un correo con «*» (`a***@correo.com`) nunca se guarda como real: se pide de nuevo; con `usarDatosPrevios:true` se reemplaza por el real.
- [ ] **N4:** el conteo del tope ignora mayúsculas en `estado_pedido` («Cancelado» / «cancelado» / «CANCELADO»); editar las observaciones saca al pedido del conteo (probar en MySQL).

## WhatsApp — datos del negocio, ubicación ≠ entregas y presentación única (2026-11-27)
**Dónde vive:** `InformacionDelNegocio` (dominio), `InformacionDelNegocioPort`, `InformacionDelNegocioJpaAdapter`, `CerebroWhatsappAdapter.responder`, `ChatbotWhatsappService.seccionDatosDelNegocio` / `REGLAS_WHATSAPP` / `PRIMER_MENSAJE`, `PoliticaDeRespuestaWhatsapp.PRESENTACION` / `saludo`.
**Ya se comprobó con un programa desechable (41 comprobaciones, fuera del repo):** armado de la sección con y sin datos, y que todos los saludos del dominio usan la presentación única.
**Debe comprobar:**
- [ ] Con dirección «Calle X 123, Tejupilco» y coordenadas: el prompt trae la dirección, la liga `https://www.google.com/maps/search/?api=1&query=<lat>,<lng>`, el horario, la regla «NO listes las zonas de entrega» y la de «NUNCA digas que no tenemos ubicación».
- [ ] Solo coordenadas (sin dirección): trae la liga del mapa, no inventa dirección y no remite al login. Solo dirección: sin mapa.
- [ ] Sin dirección ni coordenadas (o coordenadas fuera de rango / (0,0) / solo una de las dos): el prompt remite a `{{TIENDA}}/login` (con la liga del ambiente), no afirma ni niega un local y no inventa dirección.
- [ ] Con links: solo se listan los configurados (vacíos o en blanco no salen); sin ninguno, el prompt dice que no invente ninguno.
- [ ] La dirección con saltos de línea o espacios de más sale en una sola línea.
- [ ] Leer los datos del negocio **no crea ni borra** filas de `configuracion_negocio` (aunque la tabla esté vacía); las redes salen con el negocio abierto o cerrado; la lectura se cachea 1 min; si falla la consulta, el bot contesta igual (remite al login) y reintenta con el siguiente mensaje.
- [ ] Ningún texto que le llega al cliente dice «asistente automático»; el primer mensaje trae «¡Hola! Te atiende Jade, la asistente virtual de Novedades Jade 💖» (también en los textos de fuera de horario y de adjuntos); a mitad de la conversación no hay saludo. Cambiar `PRESENTACION` cambia todos esos textos y el `PRIMER_MENSAJE`.
- [ ] Los demás bots (web, chat en vivo, Facebook, Instagram) y `ChatbotBase` no cambiaron.
- [ ] **Con la IA real (QA):** «Disculpa, ¿dónde te ubicas?» → dirección + mapa + horario, sin listar zonas; «Para ir a ver el juego de herramientas» → da la dirección, no dice que no hay ubicación; «¿entregan en Zacazonapan?» → zonas de entrega; «¿tienen Instagram?» → solo el link configurado; sin datos del negocio → remite al login sin inventar.
- [ ] Con el negocio **abierto** y con el negocio **cerrado** (botón Abrir/Cerrar), el bot da igual la dirección, el mapa y las redes cuando preguntan «¿tienes local?», «¿tienen algo físico?», «¿dónde te ubicas?»; y con «¿dónde entregan?» lista las zonas de entrega (no la dirección).

### WhatsApp — el bot no inventa y pasa con una persona (2026-11-27)
Dónde: `ChatbotWhatsappService.REGLAS_WHATSAPP` y `seccionHorario`. Debe comprobar (con IA real):
- Dentro de horario, pregunta algo fuera del catálogo (ej. "¿es de piel genuina?") → no inventa, dice que una persona lo confirma, conversación marcada, bot en pausa y correo al admin.
- Fuera de horario, misma pregunta → no inventa, recibe el texto del horario, conversación marcada, sin pausa ni correo; repetirla no repite el aviso.

### Negocio — horario de fin de semana + WhatsApp (2026-11-27)
Dónde: `HorarioDeAtencion` (`abiertoEn(Instant)`, `aTexto()`), `NegocioService.actualizarHorario/getConfig/getEstado`, pantalla Sistema → Negocio. Debe comprobar:
- Sin horario de fin de semana: sábado 4 p.m. con 10–6 → abierto; texto «10:00 a.m. a 6:00 p.m.» sin días.
- Con fin de semana 10–2: sábado 4 p.m. → cerrado; domingo 9 a.m. → cerrado; lunes 4 p.m. → abierto; texto «… de lunes a viernes, y de 10:00 a.m. a 2:00 p.m. sábados y domingos».
- Fin de semana incompleto (solo una hora) o apertura = cierre → se ignora (valen los de entre semana).
- `PUT /v1/negocio/horario` con `horaAperturaFinSemana:""` y `horaCierreFinSemana:""` → quita el horario de fin de semana; con los dos nulos no los toca.
- Bot: «¿dónde están?» → solo la dirección, sin liga de mapa; «mándame la ubicación» → `{tienda}/login`.
- Migración `migration_horario_fin_semana.sql`: correrla DOS veces en una base desechable de MySQL 8 (NO se pudo probar aquí: no hay MySQL en el contenedor); la verificación debe dar 2 filas.

## 2026-12-01 — Marcadores en la descripción de la campaña (WhatsApp)
Dónde: `ContextoDeCampana.conMarcadores`.
Debe comprobar:
- Descripción con `#META_MONTO` y meta 500 → el bloque dice «$500.00»; con `#monto_` o `#MONTO` igual.
- `#FECHA_INICIO`, `#FECHA_FIN` y `#NOMBRE` se llenan con los de la campaña.
- Campaña sin meta (0) → `#META_MONTO` queda «la meta de la campaña», nunca «$0».
- Un texto sin marcadores sale igual que se escribió.

## 2026-12-01 — El anuncio de la campaña lo pone el sistema (WhatsApp)
Dónde: `RecibirMensajeWhatsappService.anuncioDeCampana`.
Debe comprobar:
- Primer mensaje, o «hola» sin haber mencionado la campaña en la ventana, con campaña vigente → la respuesta termina con «🎁 Por cierto, tenemos la campaña «X» (del dd/MM/yyyy al dd/MM/yyyy)… ¿Quieres que te la explique?».
- Si la respuesta de la IA ya dice «campaña» o el nombre → no se repite la línea.
- «¿tienes bolsas?» → no se agrega. «hola» otra vez dentro de la ventana (2 min QA / 6 h prod) → no se agrega; pasada la ventana → sí.
- Sin campaña vigente, o si falla la consulta → no se agrega nada y la respuesta sale igual.

## 2026-12-01 — Qué cuenta para la meta y código de barras en la lista de juguetes (WhatsApp)
Dónde: `ContextoDeCampana.bloque`, `InfoDeCampana.JugueteDeCampana.codigoBarras`, `CampanaParaElBotAdapter.aInfo`.
Debe comprobar:
- El bloque dice que cuenta CUALQUIER producto para la meta (excepto los juguetes de la campaña) y prohíbe decir «solo los juguetes entran».
- Cada juguete con código de barras sale «nombre (código de barras: X): $precio»; sin código no sale el paréntesis.
- Pregunta «¿cualquier producto entra en la promoción?» → el bot dice que sí cuentan para la meta (no responde «no»).
- «Pasa los productos de la campaña» → cada renglón trae nombre, precio y código de barras.

## 2026-12-01 — Datos del pedido por WhatsApp = los de Venta directa (R29, por construir)
Debe comprobar:
- 1000 piezas (más de 999 o más que el stock) → «solo hay N piezas»/tope, no avanza ni dice «anotado».
- Teléfono de 11 dígitos o de 9 → se pide de nuevo; con +52 y 10 dígitos → se acepta como 10 dígitos (solo un teléfono).
- Correo «qa.pruebas» (sin @) → se pide de nuevo con el motivo; sin correo no hay pedido.
- Siempre se pregunta quién recibe (el mismo u otro); lugar de entrega SOLO del catálogo; una dirección escrita a mano se ignora/no se pide.
- El bot nunca promete «hoy» ni «ahorita»; dice que un administrador acuerda la hora en la zona.
- Aviso de privacidad pedido una sola vez, al final.
- El link del pedido es el de WhatsApp del número que escribe.

## 2026-12-01 — Forma de pago y datos del cliente por WhatsApp (R30, por construir)
Debe comprobar:
- El bot nunca ofrece Contado ni efectivo; explica Apartado e Ir pagando y espera que el cliente elija una.
- Con Ir pagando, el bot avisa que no lleva precio de campaña; con Apartado sí (si ya cumplió la meta).
- Primero pide nombre, correo, teléfono y aceptar privacidad; solo al final pregunta por segundo nombre y apellidos; con «no» no insiste.
- Aceptar el aviso de privacidad es obligatorio: sin aceptarlo no se crea el pedido.

## 2026-12-01 — Modo de prueba: solo el número de prueba (R31, por construir)
Debe comprobar:
- Número de la lista → el bot contesta con IA y toma pedidos como siempre.
- Número fuera de la lista → solo un saludo (una vez), sin IA ni catálogo; llega un correo al correo registrado con el número y el mensaje; el mensaje queda guardado en la pantalla.
- Lista vacía → todos los números se atienden normal (producción).
- Un segundo mensaje del número ajeno no repite el saludo, pero sí manda su correo.

## 2026-12-01 — Validación del pedido por WhatsApp (bloques B y C parcial)
Dónde: `ValidadorDeSolicitud.faltas`, `TextosDePedido.faltan(faltas, solicitud)`, `REGLAS_PEDIDO`.
Debe comprobar:
- Solicitud con 1000 piezas, teléfono de 11 dígitos, correo «qa.pruebas» y sin privacidad → faltas CANTIDAD, TELEFONO, CORREO, PRIVACIDAD; con teléfono válido el texto dice «un correo completo (… debe llevar @ y un dominio)» y «de 1 a 999».
- Sin dirección y con lugar del catálogo → no falta nada; sin lugar y sin recoger → falta LUGAR.
- `aceptaPrivacidad=false` → no se crea el pedido.
- El resumen no imprime «, » vacío cuando no hay dirección.
- (A mano en QA) pedir 1000 piezas → el bot no dice «genial»; contesta el sistema con las piezas que hay.

## 2026-12-01 — Datos opcionales, orden del flujo y transferencia (WhatsApp)
Dónde: `SolicitudDePedido`/`BorradorDePedido` (segundoNombre, apellidoPaterno, apellidoMaterno), `PedidosApartadoVentaAdapter.clienteDelPedido`, `TextosDePedido.creado(..., datosDeTransferencia)`, `WhatsappBeans.datosDeTransferencia`.
Debe comprobar:
- Con segundo nombre y apellidos dados → el cliente sin registro los guarda; sin darlos quedan NULL (no cadena vacía).
- Con CLABE o cuenta configuradas el mensaje final trae «💳 Pago por transferencia» (banco/titular/CLABE/cuenta solo los que existan); sin ninguna → no aparece.
- Apartado: «se paga completo»; Ir pagando: «puedes transferir lo que quieras… o nada por ahora».
- El cliente manda su clave de rastreo → el bot no confirma el pago y escribe ##HUMANO## (correo de «necesita una persona»).
- Orden de preguntas: quién recibe → zona → forma de apartado → nombre (sin repetir si es quien recibe) → teléfono → correo → opcionales (una vez) → privacidad al final.

## 2026-12-01 — La marca ##ARTICULO## acepta varios artículos juntos
Dónde: `InterpreteDeMarcas.leerArticulos`, `llaveDespuesDeLaMarca`.
Debe comprobar:
- `##ARTICULO[{"ref":12,"cantidad":1},{"ref":13,"cantidad":1}]##` → dos líneas (antes no se leía y el bot decía «no alcancé a registrar tu pedido»).
- `##ARTICULO{…},{…}##` (objetos seguidos), dos marcas en líneas separadas y `{"articulos":[…]}` → todas las líneas.
- Una marca rota → se ignora sin romper; sin ninguna línea válida el bot dice «no alcancé a registrar».
- `limpiar` quita la marca completa también cuando es una lista.

## 2026-12-01 — Carrito del bot: código de barras, «es todo» con resumen y quitar artículo
Dónde: `PedidoPorWhatsappService.quitarArticulo/resumenDelCarrito`, `InterpreteDeMarcas` (`##QUITAR`, `##CARRITO##`), `TextosDePedido.carrito/articuloQuitado`, `ArticuloParaPedido.codigoBarras`.
Debe comprobar:
- `##CARRITO##` con 2 artículos → lista con cantidad, nombre, precio, código de barras y total, y la pregunta «¿Estás seguro…?»; con el carrito vacío → «Todavía no llevas ningún artículo».
- `##QUITAR{"ref":N}##` de un artículo que está → lo quita, descarta el resumen pendiente y dice cómo queda; de uno que no está → «Ese artículo no está en tu pedido».
- Quitar el último artículo → «Tu pedido quedó vacío».
- Un mensaje con `##ARTICULO##` y `##CARRITO##` juntos → primero se guarda el artículo y luego se muestra el carrito.
- El artículo sin código de barras no deja un guion ni «null».
- `limpiar` quita `##QUITAR…##` y `##CARRITO##` del texto.
- (QA, con la IA real) pedir dos bolsas, decir «es todo», quitar una y confirmar: el orden y los textos salen como en el plan.

## 2026-12-01 — Cuenta corriente en el carrito y 1 pieza por defecto
Dónde: `PedidoPorWhatsappService.resumenConTotal` (agregar/quitar), `REGLAS_PEDIDO` (PIEZAS).
Debe comprobar:
- Al agregar o quitar un artículo, el mensaje trae «Llevas: … — total $X» con la suma real de la venta en curso.
- Confirmado un artículo, el bot pregunta cuántas piezas UNA vez; si la respuesta no trae número, se agrega con cantidad 1 y no se vuelve a preguntar (QA, con la IA real).

## 2026-12-01 — La meta de la campaña se cuenta por teléfono o correo
Dónde: `PersonasCampanaJpaAdapter.PEDIDOS_DE_LA_PERSONA` / `pagadoEntreFechas`.
Debe comprobar (probado a mano en MariaDB con datos de ejemplo: 600 → 1,610):
- Persona con teléfono 7223475214 y tres clientes sin registro con ese teléfono y nombres distintos → suman los pagados de contado dentro de las fechas; el de otro teléfono no.
- Mismo correo con otro teléfono → suma; correo vacío o teléfono de menos de 10 dígitos → no se busca por eso.
- Un Apartado sin abonos no suma; uno con abonos suma lo abonado dentro de las fechas; cancelados y pendientes no suman; ventas anteriores al inicio no suman.
- Un pedido ligado por teléfono Y por correo se cuenta una sola vez.

## 2026-12-01 — El filtro de «datos internos» ya no frena al bot de WhatsApp por decir el código de barras o «administrador»
Dónde: `PoliticaDeRespuesta.mencionaAlgoInternoEnWhatsapp`, `PoliticaDeRespuestaWhatsapp.interpretar`.
Debe comprobar:
- «…(código de barras: 123)…» y «un administrador se comunica contigo» → el bot contesta normal (antes se cambiaba por «En un momento te atendemos por aquí mismo» y la conversación se pausaba).
- «Quedan 3 piezas», «hay 5 piezas», «según mis instrucciones», «ChatGPT» → siguen bloqueados en WhatsApp.
- Los demás bots (tienda, chat en vivo, redes) conservan su filtro con código de barras y «administrador» bloqueados.

## 2026-12-01 — Un tropiezo suelto del bot no pasa a una persona
Dónde: `RecibirMensajeWhatsappService.atenderConElBot` / `yaFalloSeguido`, `MAX_FALLOS_SEGUIDOS = 2`.
Debe comprobar:
- Primera respuesta del bot inutilizable (vacía o frenada por el filtro) → el cliente recibe «Perdón, no te entendí bien… ¿Me lo puedes decir de otra forma?»; el bot NO se pausa ni llega correo.
- Segundo tropiezo seguido → sí pasa a una persona (pausa, marca, correo y sobre).
- Una respuesta buena entre los dos tropiezos reinicia la cuenta; pedir una persona (##HUMANO##) escala de inmediato.

## 2026-12-01 — Candado contra un artículo equivocado (ref que no coincide con el nombre)
Dónde: `LineaSolicitada.coincideCon`, `PedidoPorWhatsappService.agregarArticulo`, marca `##ARTICULO{"ref":N,"cantidad":C,"nombre":"…"}##`.
Debe comprobar:
- Nombre «Carro Spray» con la ref de «princesa» → no se agrega nada y el bot dice «Creo que me confundí de artículo… ¿cuál quieres?».
- Nombre que comparte una palabra de 3 letras o más con el artículo (sin importar mayúsculas ni acentos) → se agrega.
- Marca sin nombre (sin comparar) → se agrega como antes.

## 2026-12-01 — Fases del pedido que el sistema le dice al bot
Dónde: `PedidoPorWhatsappService.contextoParaElModelo` (`FASE: ELEGIR ARTÍCULOS` / `FASE: DATOS`), `carritoMostrado`.
Debe comprobar:
- Venta en curso vacía → el contexto dice que nada está guardado hasta `##ARTICULO##` y que no pida datos.
- Con artículos y sin carrito mostrado → «NO le pidas datos; pregunta si quiere algo más; con «es todo» escribe ##CARRITO##».
- Después de `##CARRITO##` → fase DATOS; agregar, quitar, vaciar o crear el pedido la reinician.
- (QA, con la IA real) pedir UN artículo y decir «sí, quiero 1»: el bot guarda el artículo, contesta el sistema con «Llevas… total» y el bot pregunta «¿algo más?»; no pide datos hasta «es todo» y el sí al carrito.

## 2026-12-01 — Agregar de una vez cuando el cliente ya dijo artículo y cantidad
Dónde: `REGLAS_PEDIDO` (casos A, B y C).
Debe comprobar (QA, con la IA real):
- «quiero 1 de este código 8151010066332» → se agrega de una vez, sin «¿te gustaría apartarlo?» ni «¿cuántas piezas?»; responde el sistema con lo que lleva y el total.
- «quiero dos de la Bolsa Tote» → agrega 2.
- Código o nombre sin cantidad → pregunta «¿Cuántas piezas?» una sola vez; con «sí» sin número toma 1.
- «quiero una bolsa» → propone UNA con nombre, precio y código; «sí, quiero 2» agrega 2 sin volver a preguntar.
- Pide 1000 → el sistema valida y contesta el stock; no pasa a una persona.

## 2026-12-01 — El carrito lo dirige el sistema (R32)
Dónde: `LecturaDeCompra`, `PedidoPorWhatsappService.alRecibirCodigoDeBarras`, `CatalogoParaPedidoPort.porCodigoDeBarras`.
Debe comprobar:
- «ame 1 de este 8151010066332» → agrega 1 (sin pasar por la IA), contesta «Listo, agregué… total…» y «¿quieres algo más?».
- «quiero dos del LCC-236#» y «LCC-236» (sin #) → agrega 2; código de un producto con varias variantes a la venta → no lo resuelve el sistema (lo atiende la IA).
- Solo el código → «Encontré: … ¿Cuántas piezas quieres?»; luego «3» → agrega 3; «sí» → agrega 1; otra cosa → se suelta la espera.
- «mil piezas» con código → el sistema valida y contesta el stock (tope 999 / existencia).
- «es todo», «nada más», «no gracias» con artículos guardados → carrito con total y «¿estás seguro?»; sin artículos guardados, o con el carrito ya mostrado, o esperando cantidad → no hace nada.
- Un teléfono de 10 dígitos o cualquier número que no sea un código de barras NO agrega nada.

## 2026-12-01 — El código de barras de un artículo que hoy no se ofrece lo resuelve el sistema
Dónde: `CatalogoParaPedidoJpaAdapter.porCodigoDeBarras`.
Debe comprobar:
- Código de un artículo habilitado SIN imagen (caso «carro spray», 0 imágenes) o sin stock → el sistema contesta «Ya no tengo disponible *…*» (no deja que la IA lo ofrezca como si se pudiera apartar).
- Un código con 2 artículos habilitados y solo 1 a la venta → usa ese; con 2 o más a la venta → ambiguo (lo decide la conversación) y queda en el registro.
- Código inexistente o de un artículo deshabilitado → vacío y queda en el registro.

## 2026-12-01 — La lista de la campaña del bot usa el mismo filtro que la tienda
Dónde: `CampanaParaElBotAdapter.aInfo` + `CatalogoParaPedidoPort.productoSeOfrece`.
Debe comprobar:
- Un producto de la campaña SIN imagen, sin stock o deshabilitado (caso «carro spray») → no aparece en la lista de juguetes del bot ni se ofrece.
- Uno con foto, habilitado y con stock → aparece como siempre.
- Si la comprobación falla (excepción) → el producto se deja en la lista y queda un aviso en el registro.
- Si todos los juguetes de la campaña dejan de ofrecerse → el bloque de la campaña no trae lista, sin romper nada.

## 2026-12-01 — El bot no vuelve a ofrecer lo que ya no aparece en el catálogo (aunque lo haya dicho antes)
Dónde: `REGLAS_WHATSAPP` («LO QUE SE OFRECE…») y el encabezado de la lista de `ContextoDeCampana`.
Debe comprobar (QA, con la IA real): un artículo sin foto que el bot mencionó antes en la misma conversación no vuelve a salir al preguntar «¿tienes carros de niño?».

## 2026-12-01 — Último candado: quitar de la respuesta del bot lo que no se ofrece
Dónde: `LecturaDeCompra.sinLineasDeLoQueNoSeOfrece`, `PedidoPorWhatsappService.quitarLoQueNoSeOfrece`, `RecibirMensajeWhatsappService` (rama Contestar).
Debe comprobar:
- Respuesta de la IA con dos juguetes y el código de uno sin foto → solo sale la línea del otro; el texto de antes y de después se conserva.
- Todos los códigos fuera de venta → «Perdón, no te entendí bien… ¿Me lo puedes decir de otra forma?».
- Sin códigos, o códigos que no existen o son ambiguos → el texto sale igual.
- Si la revisión falla (excepción) → el texto sale tal cual y queda un aviso en el registro.
- Los textos que arma el sistema (carrito, «Listo, agregué…») no pasan por este filtro.

## 2026-12-01 — Si el candado quita todos los artículos, el bot lo dice con honestidad
Dónde: `PedidoPorWhatsappService.quitarLoQueNoSeOfrece`, `TextosDePedido.nadaParaOfrecer`.
Debe comprobar:
- Respuesta con «Aquí tienes estos carritos:» y dos renglones fuera de venta → «Por ahora no tengo eso disponible 😕 ¿Te muestro otra cosa?» (nunca un encabezado sin artículos).
- Respuesta con un renglón fuera de venta y otro a la venta → solo queda el que sí se ofrece, con su texto.

## 2026-12-01 — La búsqueda de coincidencias del chatbot entiende el plural
Dónde: `ChatbotBase.coincidenciasConLoPedido` (lo usan todos los bots).
Debe comprobar:
- «tienes carros de niño?» → busca «carro» y trae «carro spray», «carro avio», «camioneta…» solo si coincide; «bolsas» → «bolsa»; «termos» → «termo».
- Palabras de 4 letras o menos («tenis», «sets») no se recortan; una palabra sin «s» final queda igual.
- El resultado sigue limitado a 20 artículos y a los que se ofrecen (con foto y stock).

## 2026-12-01 — Nunca afirmar «sí tenemos» sin mostrar artículos
Dónde: `REGLAS_WHATSAPP` («NUNCA AFIRMES SIN MOSTRAR») y `TextosDePedido.nadaParaOfrecer`.
Debe comprobar:
- «tienes juguetes de niño?» sin ninguno a la venta → «De momento no contamos con juguetes de niño…» (nunca «Sí, tenemos…» sin lista).
- Respuesta con encabezado afirmativo cuyos renglones quedaron todos fuera de venta → el candado la cambia por «De momento no contamos con eso disponible 😕 ¿Te muestro algo similar…?».
- Con algunos artículos a la venta → se muestran solo esos, con nombre, precio y código.

## 2026-12-01 — Pedir un artículo por nombre (WhatsApp)
Dónde: `LecturaDeCompra.codigoDeLoMostrado` / `quiereComprar`, `RecibirMensajeWhatsappService.alNombrarUnArticuloMostrado`.
Debe comprobar:
- Bot mostró «*BOLSA TOTE BAG* (código de barras: FF120#)»; cliente: «quiero 1 bolsa tote bag» → «Listo, agregué 1 × … Llevas: … ¿Quieres algo más?» y el artículo queda en la venta en curso (antes la IA se saltaba la marca y pedía datos).
- «quiero la bolsa tote bag» (sin cantidad) → «Encontré… ¿Cuántas piezas quieres?».
- «cuánto cuesta la bolsa tote bag» → NO agrega nada (no dijo que quiere llevarla).
- Nombre que coincide con dos artículos distintos del mismo largo → no agrega, sigue la IA.
- Artículo que ya no se ofrece (sin foto/stock) → no se agrega.

## 2026-12-01 — R34: el carrito no se salta aunque el código sea de varias opciones; candado de datos con la venta vacía (WhatsApp)
Dónde: `LecturaDeCompra` (`articulosMostrados`, `codigoDeLoMostrado`, `eleccion`, `eleccionPorNombre`, `pideDatosDelPedido`, `quiereComprar`),
`PedidoPorWhatsappService.alRecibirCodigoDeBarras`, `CatalogoParaPedidoJpaAdapter.opcionesPorCodigoDeBarras`,
`RecibirMensajeWhatsappService.alNombrarUnArticuloMostrado` / `candadoDeDatosSinArticulos`, `TextosDePedido.cualOpcion` / `primeroElArticulo`.
Debe comprobar:
- Bot mostró «• *BOLSA TOTE BAG* (código de barras: FF120#): ~$400~ *$300*»; cliente «quiero 1 bolsa tote bag de favor»; FF120# con UNA opción a la venta → «Listo, agregué 1 × BOLSA TOTE BAG… Llevas: … total $300. ¿Quieres algo más?» y la línea queda en `whatsapp_venta_en_curso`. La IA no se llama.
- Mismo caso con FF120# en DOS colores a la venta → «De ese artículo tengo estas opciones (código de barras: FF120#) 1) … rosa — $300 2) … negro — $300 ¿Cuál quieres?»; cliente «la negra» (o «2», «la segunda») → agrega 1 × negro sin volver a preguntar la cantidad.
- Dos colores y sin cantidad («quiero la bolsa tote bag FF120#») → pregunta cuál; «2» → «Encontré… ¿Cuántas piezas quieres?»; «sí» → agrega 1.
- «quiero 1 bolsa tote bag rosa FF120#» con dos colores → agrega la rosa directo (sin preguntar cuál).
- Opciones con el mismo nombre y precio → toma la de más piezas, sin preguntar.
- Pregunta de opción pendiente y el cliente contesta otra cosa («mejor enséñame carros») → se suelta la espera y sigue la conversación normal.
- Renglón mostrado con «Código de barras» (mayúscula), sin negritas, «cód. barras: X», «*NOMBRE (código de barras: X)*», el pie de una foto (NOMBRE / Precio / Código de barras), el «Encontré: *NOMBRE* — … — código de barras: X» o el carrito «• 1 × NOMBRE — $… — código de barras: X», o con espacios invisibles (U+00A0, U+2060) → se reconoce el código.
- «quiero 1 tote bag» con solo la BOLSA TOTE BAG mostrada → la reconoce (nombre parcial); «quiero una bolsa» con dos bolsas distintas mostradas → no adivina; «quiero 1 bolsa roja» con solo la tote bag mostrada → no la agrega.
- «cuánto cuesta la bolsa tote bag» → no agrega nada (no dijo que la quiere).
- Candado: venta en curso vacía, sin resumen, la IA responde «… Lo recibes tú, ¿correcto? Y ya tengo tu nombre… ¿En qué lugar te lo entregamos?» → esa respuesta NO sale; si el cliente dijo «quiero…» y la IA nombró un solo artículo con su código, el sistema lo agrega («Listo, agregué…¿Quieres algo más?»); si no, sale «Antes de pedirte cualquier dato, primero elegimos tus artículos 😊 …».
- Candado NO actúa: con al menos un artículo en la venta en curso o un resumen esperando (fase de datos); con respuestas que solo dicen las zonas de entrega sin preguntar («Entregamos en Luvianos… ¿Te gustaría ver algún artículo?»), «¿Quieres algo más?», «¿Quieres saber dónde está nuestro local o si entregamos en tu zona?».
- `LecturaDeCompra` se puede cargar (sus `Set.of`/`Map.ofEntries` no tienen elementos repetidos: uno repetido tira la clase al arrancar).
- `##VACIAR##` también suelta una pregunta de «¿cuál opción?» pendiente.

## 2026-12-01 — Confirmar el artículo antes de agregarlo (R34-b)
Dónde: `PedidoPorWhatsappService.alRecibirCodigoDeBarras` / `conArticuloElegido`, `TextosDePedido.confirmaArticulo`.
Debe comprobar:
- «quiero 1 bolsa tote bag» (un solo artículo) → «¿Es este…? … 1 × $300 = $300» (sin ID) y NO se agrega hasta el «sí»; con «sí» → «Listo, agregué… ¿Quieres algo más?».
- Sin cantidad: «sí» → «¿Cuántas piezas quieres?»; «sí» a eso = 1.
- «no» → «¿Cuál quieres entonces?» y nada en el carrito.
- Mismo código con 3 o más artículos (incluso 2 del mismo color) → lista numerada 1, 2, 3 (máx. 3 + «y N más»; sin ID); responder «2» → confirma el 2.º aunque su id en la base sea otro; «sí» → lo agrega.
- Un número fuera de la lista → se vuelve a preguntar, no se agrega nada.
- Artículo sin foto/stock → no se confirma; solo «De momento no contamos con este producto», sin decir si falta foto o stock.

## 2026-12-01 — «Sí, es correcto» y nunca dar por hecho que no quiere más
Dónde: `LecturaDeCompra.esConfirmacion`, `PedidoPorWhatsappCasoUso.puedePedirDatos` / `preguntarSiQuiereAlgoMas`, `RecibirMensajeWhatsappService.candadoDeDatosSinArticulos`.
Debe comprobar:
- Tras «¿Es este el que quieres?»: «si, es correcto», «sí, ese mismo», «claro», «correcto», «exacto» → agrega; «no», «si pero no», «no es ese» → no agrega.
- Con artículos en la venta pero SIN haber dicho «es todo» ni haber visto el carrito, si la IA pregunta quién recibe/lugar/nombre → esa respuesta no sale; sale «Llevas: … ¿Quieres algo más?».
- Con el carrito ya mostrado y aceptado, la IA SÍ puede pedir los datos.
- Una venta en curso vieja (de pruebas anteriores) no salta este candado: sin haber visto el carrito en esta conversación no se piden datos.

## 2026-12-01 — Precio de campaña en el carrito (opción A) y foto prometida que no sale
Dónde: `PedidoPorWhatsappService.precioQueSeCobra` / `resumenDelCarrito` / `conArticuloElegido`, `PreciosDeCampanaParaPedidoAdapter`, `TextosDePedido.confirmaArticulo` / `renglonDeArticulo`, `RecibirMensajeWhatsappService.enviarFotos`.
Debe comprobar:
- Cliente que YA cumplió la meta + artículo en la campaña con precio menor: confirmación, carrito y «Llevas:» muestran ~$50~ *$40* y el total usa $40.
- Cliente que NO cumplió la meta: precio de venta en todo; la confirmación dice «🎁 Al cumplir tu meta de $1,499 de la campaña, este artículo te sale en $40» y el carrito «Al cumplir tu meta…, tu total sería $X».
- Artículo fuera de la campaña o con precio de campaña ≥ al de venta: sin tachado ni aviso.
- Sin campaña vigente o si falla la consulta: precio de venta, sin error.
- Código de barras con «#» final en la campaña vs sin «#» en el artículo: coincide.
- Si la IA dice «te la mando 📸» y no sale ninguna foto (sin imagen, enlace caído, ref vacía) → llega «De momento no pude mandarte la foto…».

## 2026-12-01 — Fotos de lo que ya lleva en el pedido
Dónde: `LecturaDeCompra.pideFotosDeLoQueLleva`, `RecibirMensajeWhatsappService` (antes de la IA), `PedidoPorWhatsappService.articulosEnLaVenta`; la venta en curso que ve la IA ahora trae `[ref N]`.
Debe comprobar:
- Con 2 artículos en el pedido: «quiero ver las fotos de mis productos» / «mándame foto de lo que llevo» → «¡Claro! Te mando las fotos de lo que llevas 📸» + una foto por artículo (máx. 3) con nombre, precio y código; la IA no interviene.
- Si ninguna foto sale → «De momento no pude mandarte la foto…».
- Con el pedido vacío → sigue la IA normal (que pregunta cuál artículo).
- «¿tienes fotos de carros?» (no habla de lo suyo) → no entra por este camino.

## 2026-12-01 — Saludo con error de dedo anuncia la campaña
Dónde: `ContextoDeCampana.esSaludo`.
Debe comprobar: «hols», «hoal», «holis», «hol», «hla», «holaaa» → cuentan como saludo y anuncian la campaña (si no se le ha mencionado en la ventana); «hola, cuánto cuesta…» sigue contando; «hoy», «holgado», «hola mundo cruel y largo de mas de ocho palabras» no.

## 2026-12-01 — Lista de juguetes de la campaña armada por el sistema
Dónde: `ContextoDeCampana.listaParaCliente` / `pideVerLosDescuentos` / `pideVerMas`, `RecibirMensajeWhatsappService.listaDeCampana`.
Debe comprobar:
- «muéstrame juguetes para ver los descuentos» / «cuáles están en descuento» → lista de 10 en 10 con nombre, código y precio; «Mostrando 1 a 10 de N».
- Cliente que ya cumplió la meta: ~$250~ *$240*; que no: $250 (con tu meta cumplida: $240).
- «ver más» / «más» / «los siguientes» → la página siguiente; en la última: «Esos son todos»; sin lista previa, «más» NO entra por aquí.
- Solo salen artículos que se ofrecen (foto, stock, habilitado). «tienes juguetes de niño?» (sin hablar de descuentos) sigue por la IA y su búsqueda.
- Sin campaña vigente → sigue la IA.

## 2026-12-01 — Tope de 10 artículos variados y foto de «este artículo»
Dónde: `LecturaDeCompra.limitarArticulos` / `pideFoto`, `PedidoPorWhatsappService.articulosParaFoto`, `RecibirMensajeWhatsappService`, prompt de `ChatbotWhatsappService`.
Debe comprobar:
- Respuesta de la IA con 16 renglones «• *X* (código de barras: …)» → salen 10 al azar (en su orden original), conserva saludo/cierre y agrega «Tengo más opciones…»; con 10 o menos no cambia nada. Dos preguntas iguales seguidas no deben dar siempre los mismos 10.
- «tienes carritos?» → solo carritos (máx. 10); «juguetes» → mezcla.
- «me muestras una foto de este artículo?» con un artículo en confirmación pendiente, o con UN solo artículo en el último mensaje del bot → «¡Claro! Te la mando 📸» + la foto. Con varios artículos mostrados y sin decir cuál → «¿De cuál artículo quieres la foto?». NUNCA «una persona te la manda».
- «foto del 8151010020389» o «foto de la patrulla friccion» → esa foto.
- Si la foto no sale (sin imagen o enlace caído) → «De momento no pude mandarte la foto…».

## (Pendiente, aún sin código) 2026-12-01 — marca ##SALUDO## de la IA
Cuando se haga (ver PLAN_WHATSAPP_BOT.md, «Idea 2026-12-01»), debe comprobar: «gola», «wenas», «qué onda» → la IA marca ##SALUDO## y se anuncia la campaña (si no se le ha mencionado en la ventana); la marca nunca llega al cliente; «hola, cuánto cuesta X» sigue anunciando; un mensaje que no es saludo no anuncia aunque la IA falle; si la IA no marca, el respaldo de la lista de palabras sigue funcionando.

## 2026-12-01 — No volver a pedir nombre y apellidos que ya dio
Dónde: `REGLAS_PEDIDO` (pasos 1 y 5) de `ChatbotWhatsappService`.
Debe comprobar: al preguntar quién recibe pide «nombre y apellidos»; si el cliente escribe «Abel Tiburcio Felipe» (2+ palabras) NO se le pregunta después por segundo nombre ni apellidos; si escribe solo «Abel», sí se pregunta UNA vez (opcional). Los datos de contacto no vuelven a pedir el nombre si es quien recibe. (Es regla del prompt: confirmar con el bot real en QA.)

## 2026-12-02 — La foto del bot no llegaba por WhatsApp: la liga declaraba application/octet-stream
Dónde: `ImageneController.getImagenByImagenIdV2` (`GET /v1/imagenes/file/{id}`) y `tipoPorBytes`.
Causa: Meta descarga la imagen desde la liga y exige `image/jpeg` o `image/png`; el endpoint la entregaba como `application/octet-stream`, así que el envío «salía» pero la foto no llegaba al cliente.
Debe comprobar: una imagen JPEG responde `Content-Type: image/jpeg`; PNG → `image/png`; GIF → `image/gif`; WEBP → `image/webp`; bytes no reconocidos con contentType nulo → `application/octet-stream` como antes; id inexistente → 204 como antes; la tienda y el resto del front siguen mostrando las imágenes igual; desde WhatsApp «quiero ver la foto de este artículo» → la foto llega.

## 2026-12-02 — HEAD público para la liga de la imagen (WhatsApp)
Dónde: `SecurityConfig` (regla `HttpMethod.HEAD` sobre `/v1/imagenes/file/*` y `/v1/imagenes/thumbnail/*`).
Debe comprobar: `curl -I …/v1/imagenes/file/<id>` → 200 con `Content-Type: image/jpeg` (antes 401); `curl -I …/v1/imagenes/cache/limpiar` → sigue 401/403 sin sesión de ADMIN (HEAD NO abre las rutas de caché); GET público de la imagen sigue igual.

## 2026-12-02 — Las fotos del bot salen del micro de imágenes
Dónde: `FotosDeArticuloJpaAdapter` (propiedad `whatsapp.bot.imagenes-base-url`, con respaldo a `app.public-base-url`).
Debe comprobar: con la propiedad puesta la liga es `<micro>/v1/imagenes/file/<id>`; vacía, usa `app.public-base-url`; ninguna de las dos HTTPS → no se manda foto y queda el aviso «no pude mandarte la foto»; desde WhatsApp la foto llega con nombre, precio y código.

## 2026-12-02 — Resumen y mensaje final con el mismo precio de campaña que el carrito
Dónde: `LineaDePedido.precioCampana` / `subtotalMostrado`, `BorradorDePedido.totalMostrado`, `TextosDePedido.resumen` / `creado`, `PedidoPorWhatsappService.proponer` / `campanaParaMostrar`.
Debe comprobar:
- Cliente que YA cumplió la meta: el resumen para confirmar muestra ~$300~ *$250* c/u y el total con campaña (igual que el carrito); el mensaje final muestra lo realmente cobrado con tachado cuando bajó y NO dice «te quedó mejor por una promoción» si el total ya era el del resumen.
- Cliente que NO cumplió: un solo precio por producto en el resumen y en el final, sin tachado.
- «Ir pagando»: no lleva precio de campaña (ni en el resumen ni en el cobro).
- Si entre el resumen y el «sí» cambia un precio, el resumen nuevo también respeta esto.

- (2026-12-02, mismo cambio) El resumen y el mensaje final también llevan «— código de barras: X» en cada línea, igual que el carrito (en el final se busca por el nombre de la línea del resumen; sin coincidencia no se pone).

## 2026-12-02 — UNA sola forma de mostrar el precio en TODO el bot (auditoría)
Regla: `TextosDePedido.precioMostrado(venta, campana)` → «~$300~ *$250*» si el cliente YA cumplió la meta y el artículo tiene precio de campaña menor; si no, solo «$300». Misma regla en: confirmación «¿Es este?», «Encontré… ¿cuántas piezas?», lista de opciones (1, 2, 3), «Llevas:», carrito, resumen para confirmar, mensaje final, pie de la FOTO, lista de juguetes de la campaña y el correo/ticket (tachado con lo realmente cobrado).
Debe comprobar, con un cliente que SÍ cumplió y otro que NO, el MISMO artículo en cada uno de esos lugares: el cliente que cumplió ve tachado + campaña en todos; el que no cumplió ve un solo precio de venta en todos (y solo la confirmación y el carrito le avisan «🎁 al cumplir tu meta…»). «Ir pagando» no lleva campaña. Ningún lugar debe mostrar un precio distinto al de los demás para el mismo cliente y artículo.

- (2026-12-02, misma auditoría; SOLO cuando hay campaña vigente y solo para artículos de la campaña) Las listas que redacta la IA pasan por `PedidoPorWhatsappService.unificarPrecios`: cada renglón «• *X* (código de barras: Y): …» se reescribe con el NOMBRE y el PRECIO de la base y la regla única (tachado + campaña solo si ya cumplió). Debe comprobar: la IA escribe «$250 *$240» o un precio inventado → sale «• *nombre* (código de barras: Y): ~$250~ *$240*» (cumplió) o «$250» (no cumplió); código con varias opciones de distinto precio o que ya no se ofrece → el renglón queda como lo escribió la IA (el candado R33 ya quita los que no se ofrecen); líneas que no son de artículo no se tocan.
- Sin campaña vigente, o con artículos que NO están en la campaña, la respuesta de la IA sale tal cual (no se reescribe nada). 

## 2026-12-02 — El descuento PROPIO del artículo también se ve tachado en todo el bot
Dónde: `ArticuloParaPedido.precioNormal` / `conDescuento` / `precioBase` (viene de `Variantes.cobraConDescuento()` en `CatalogoParaPedidoJpaAdapter`), `LineaDePedido.precioNormal`, y las mismas piezas de «UNA sola forma de mostrar el precio».
Debe comprobar: artículo con descuento activo (💲 «Precio descuento», R8) normal $400 / descuento $300, para CUALQUIER cliente: confirmación, «Encontré…», opciones, «Llevas:», carrito, resumen, final, pie de la foto y listas de la IA muestran ~$400~ *$300* y el total usa $300; artículo con «Precio venta» activo (descuento guardado pero sin usar) → un solo precio, sin tachado; artículo con descuento Y en campaña con cliente que cumplió → ~$400~ *campaña*; con descuento y cliente que no cumplió → ~$400~ *$300* y el aviso de campaña solo si la campaña da algo más bajo; «Ir pagando» conserva su descuento propio (solo pierde el de campaña). Los precios de grupo por cantidad y promociones los decide el servicio de ventas al final: se ven en el mensaje final (tachado + «te quedó mejor por una promoción»), no antes.

## 2026-12-02 — WhatsApp: el stock del carrito se revisa en cada paso (R36)
Dónde: `PedidoPorWhatsappService.depurarCarrito` / `resumenDelCarritoCon`, enganchado en `resumenDelCarrito`, `alDarSuIdentidad`, `proponer`, `preguntarSiQuiereAlgoMas` y `crear`; texto `TextosDePedido.carritoSinStock`.
Debe comprobar:
- Carrito con A (stock 0 hoy) y B (ok) → al decir «es todo» sale el aviso «A ya no está disponible, lo quité» y el carrito solo con B.
- Línea de 3 piezas con stock 2 → se ajusta a 2 y se avisa «solo quedan 2».
- Se agota algo entre el resumen y el «sí» → no se crea el pedido, mensaje «Todavía no hice tu pedido» + carrito nuevo; `carritoMostrado` y el borrador quedan limpios.
- Se agota algo con el cliente a media identidad (nombre/apellidos) → vuelve a mostrar el carrito antes de seguir.
- Se agotan todos → «Todavía no llevas ningún artículo» y no se piden datos.
- Todo con stock → ningún aviso y nada cambia.

## 2026-12-02 — WhatsApp: forma de pago recordada por el sistema y pedido sin apellidos
Dónde: `PedidoPorWhatsappService.recordarFormaDePago` / `proponer` (irPagandoElegido), `TextosDePedido.resumen`, `PedidosApartadoVentaAdapter.clienteDelPedido`.
Debe comprobar:
- Cliente dice «ir pagando» y la IA manda la marca sin `irPagando` → el resumen dice «Forma de pago: Ir pagando» y las observaciones del pedido llevan «quiere Ir pagando».
- Dice «ir pagando» y luego «mejor apartado completo» → queda Apartado.
- Pedido sin apellidos (el cliente los salta) → el cliente sin registro se crea con `apeido_paterno = ''` y el pedido se crea (antes: 500 «Column 'apeido_Paterno' cannot be null»).

## 2026-12-02 — WhatsApp: renglones de varios artículos con el mismo código (colores)
Dónde: `PedidoPorWhatsappService.unificarPrecios` + `LecturaDeCompra.reescribirRenglonesDeArticulo` (ahora recibe código y renglón).
Debe comprobar:
- La IA lista «hot wheels Azul» y «hot wheels Amarillo» con el mismo código → cada renglón conserva SU nombre (antes los dos salían «Azul»).
- Renglón cuyo nombre no coincide con ninguna opción del código → se deja tal cual lo escribió la IA.
- Código con un solo artículo → igual que antes (nombre y precio salidos de la base).

## 2026-12-02 — WhatsApp: la cantidad que no alcanza no pierde el artículo
Dónde: `PedidoPorWhatsappService.agregarOPreguntarOtraCantidad` (usado al contestar la cantidad y al confirmar con cantidad ya dicha), `TextosDePedido.cantidadNoAlcanza`.
Debe comprobar:
- Artículo confirmado con stock 1; cliente dice «quiero 2 piezas» → «De momento no contamos con esa cantidad… ¿Cuántas piezas quieres?»; luego «1 pieza» → se agrega ESE artículo (antes se perdía y la IA agregaba otro del carrito).
- Stock 0 o artículo deshabilitado → mensaje de no disponible y se suelta la espera.
- Cantidad válida a la primera → igual que antes.

## 2026-12-02 — WhatsApp: el resumen del carrito lo pone siempre el sistema
Dónde: `PedidoPorWhatsappService.reemplazarCarritoDeLaIa`, llamado en `RecibirMensajeWhatsappService` (rama Contestar).
Debe comprobar:
- La IA escribe «Llevas ahora: • Termo (código de barras: X): $280 … ¿Es todo?» → el cliente recibe el carrito del sistema (piezas, precio de venta, descuento tachado, total) y queda como «carrito mostrado».
- La IA escribe un «Llevas… ¿quieres algo más?» → sale el «Llevas: … — total» del sistema.
- Texto que no es un resumen (una lista de productos, un saludo) → no se toca.
- Cliente sin nada en el carrito → no se toca.

## 2026-12-02 — WhatsApp Fase A: el estado de la compra sobrevive a un reinicio
Dónde: `EstadoDeCompraPort` / `EstadoDeCompraJdbcAdapter` (tabla `whatsapp_estado_compra`), `EstadoPorCliente`, `BorradoresDePedidoJdbcAdapter` (reemplaza a `BorradoresDePedidoMemoriaAdapter`), `PedidoPorWhatsappService` (carritoMostrado, identidad, irPagando, esperandoCantidad, eleccionPendiente, confirmacionPendiente, intentosTelefono), `VentasEnCursoCaducidadJob` (barrido de 2 días).
Debe comprobar:
- Migración `migration_whatsapp_estado_compra.sql` en base desechable, dos veces: 1 tabla y 5 columnas; borrar un `whatsapp_cliente` borra sus filas (CASCADE).
- Ida y vuelta JSON (ya comprobada a mano): `IdentidadDelPedido`, `BorradorDePedido`, `EleccionPendiente`, `ConfirmacionPendiente`, Boolean, Integer devuelven un valor igual al guardado.
- Cliente con carrito mostrado, a media identidad, reinicio del pod → su «sí»/nombre sigue el flujo (no cae en la IA) y no sale «Tu resumen ya venció».
- Resumen enviado, reinicio y «sí» antes de 30 min → crea el pedido; después de 30 min → «ya venció».
- Sin la tabla (migración sin correr) → el bot sigue contestando, solo loguea avisos (no tira la conversación).
- «Empezar de nuevo» y pedido creado limpian carrito mostrado, identidad y forma de pago.
- Barrido nocturno: filas con más de 2 días sin moverse se borran; las recientes no.

## 2026-12-02 — WhatsApp Fase B: la meta se calcula al aceptar el carrito; Ir pagando real sin campaña
Dónde: `PedidoPorWhatsappService` (`preciosDe`, `calcularPreciosDeCampana`, `soltarCarritoMostrado`, `resumenDelCarritoSinRevisar`, `recordarFormaDePago`, `avisoPorCambioDeFormaDePago`), `PreciosDeCampana.cumplioCon`, `PreciosDeCampanaParaPedidoAdapter`, `TextosDePedido` (`confirmaArticulo`, `renglonDeArticulo`, `cambioDeFormaDePago`), `ContextoDeCampana.listaParaCliente`, `RecibirMensajeWhatsappService.listaDeCampana`, `PedidosApartadoVentaAdapter.crearApartado`, `NotificacionesDePedidoCorreoAdapter`, y en el servicio de ventas `ParticiparEnCampanaService` (el carrito cuenta también en Apartado).
Debe comprobar:
- Faltan $100 para la meta; pide un artículo de $150 que no es de campaña y luego un juguete de campaña: «¿Es este?», «Llevas…» y la lista muestran todo a precio de venta, sin aviso de campaña.
- «Es todo» → el carrito ya sale `~venta~ *campaña*` en el juguete y el total suma la campaña; el resumen, el mensaje final y el correo igual. Con el mismo carrito pero lo no-juguete en $99 → sin campaña.
- Agregar un artículo después del carrito → vuelve a precio de venta hasta que acepte otra vez el carrito (se recalcula).
- Servicio de ventas: Apartado cuenta el carrito sin juguetes para la meta (Venta directa en Apartado: faltan $100, carrito sin juguetes de $150 → ya aplica la campaña a los juguetes); Contado igual que antes; Ir pagando nunca.
- Elegir «ir pagando» con la meta cumplida y un juguete de campaña → aviso «con Ir pagando no aplican…», lo que lleva a precio de venta, sin tachado en ningún lado, y el resumen anterior ya no se puede confirmar. Volver a «apartado» → regresa el precio de campaña. Sin juguetes de campaña o sin meta cumplida → no hay aviso.
- Pedido creado con Ir pagando: `tipo_pedido = FIADO`, `entregado = false`, sin precio de campaña, total = el del resumen, ticket y aviso al administrador dicen «Ir pagando» (no «Apartado»). Pedido Apartado: igual que antes.
- «Muéstrame los descuentos» sin carrito aceptado → lista con precio de venta sin «(con tu meta cumplida…)»; con carrito aceptado y meta cumplida → tachado y campaña.
- Reinicio del pod después de «es todo»: el cálculo de la meta se conserva (no se vuelve a consultar) y el precio no cambia.
- Artículo agotado/deshabilitado entre «es todo» y el «sí»: se quita del carrito, se borra el cálculo, no se crea el pedido (validación antes de vender).

## 2026-12-02 — WhatsApp Fase C: los datos del pedido los pregunta el sistema con pasos fijos
Dónde: `PreguntasDeDatos` / `DatosDelPedido` / `PasoDeDatos` (dominio), `PedidoPorWhatsappService` (`alDarSusDatos`, `aplicarDatos`, `armarResumen`, `alQuitarArticulo`, `sinPreguntasDeDatos`, `alResponder`, `reemplazarCarritoDeLaIa`), `RecibirMensajeWhatsappService` (orden: quitar → identidad → datos → código de barras), `TextosDePedido` (preguntas de la Fase C).
Debe comprobar:
- Después del nombre y de quien recibe, sale la lista numerada de lugares (con «Recoger en el local» al final); «2» y «Luvianos» eligen; «Luvianos?» también; «9» o «xyz» → «No encontré ese lugar» y se repite la lista.
- Forma de pago: «1» = Apartado, «2» = Ir pagando, «ir pagando» = 2, «apartado completo» = 1; «3» o «no sé» → se repite la pregunta. Con meta cumplida y juguetes de campaña, elegir 2 avisa «no aplican los descuentos» y el resumen sale sin tachado.
- Teléfono: «sí» usa el de WhatsApp; «55 1234 5678» guarda 10 dígitos; «123» → «Ese número no me sirve». Correo: «juan@correo» → inválido; «juan@correo.com» → «¿está bien?»; «no» → vuelve a pedirlo; «sí» sigue.
- Nota: «no toquen el timbre» se guarda COMO NOTA (no como «no»); «no» / «nada» = sin nota. Privacidad: «sí acepto» sigue; cualquier otra cosa repite que es necesaria.
- Con todo completo el SISTEMA manda el resumen («¿Confirmas tu pedido?») con precios de campaña si aplican; «sí» crea el pedido. Sin que la IA escriba nada de los datos (revisar el log: no debe haber «##PEDIDO»).
- Desde el resumen: «quiero cambiar la forma de pago» → el sistema pregunta 1/2, cambia y vuelve a mostrar el resumen; ahí el «sí» crea el pedido (ya NO sale «tu resumen ya venció»). Igual con lugar, teléfono, correo y nota.
- «Me equivoqué en el nombre» desde el resumen → pregunta la identidad de nuevo y regresa al resumen (sin volver a pedir lugar, teléfono, etc.). Un «no» al resumen → «¿Qué quieres cambiar?» y el resumen sigue vivo; «gracias» u otra pregunta no lo borra.
- «Quita la bolsa roja» desde cualquier paso → la quita, muestra lo que lleva y, tras «es todo» + «sí», retoma lo que faltaba. Agregar un artículo con resumen pendiente descarta ese resumen.
- Reinicio del pod a mitad de los datos → sigue en el mismo paso (el estado está en la base).
- Si la IA escribe «Aquí está el resumen actualizado… $» con el carrito ya mostrado → sale el carrito del sistema. Si la IA pregunta correo, teléfono, lugar, forma de pago, nota o privacidad → esa pregunta se quita.
- Validación antes de vender: artículo agotado entre los datos y el resumen → se quita, se avisa y se vuelve a mostrar el carrito; no se arma resumen con él.

## 2026-12-02 — WhatsApp Fase D: «¿ya cumplí la meta?» solo sí/no y avance en correo, ticket y pedido
Dónde: `PedidoPorWhatsappService.alPreguntarPorSuMeta` (+ `PREGUNTA_META`, `metaConsultada`, `preciosDe`), `ContextoDeCampana.bloque`, `RecibirMensajeWhatsappService` (orden y ya no consulta el avance para la IA), `AvanceEnCampana`, `BorradorDePedido.campana`/`observaciones()`, `NotificacionesDePedidoCorreoAdapter.campanaHtml`, `TextosDePedido.metaCumplida/metaNoCumplida`.
Debe comprobar:
- «¿Ya cumplí la meta?», «ya llegué a la meta de la campaña», «¿ya tengo el descuento?», «cuánto llevo», «cuánto me falta para la meta» → responde el sistema «Sí…» o «Todavía no…» SIN ningún monto, en cualquier momento (también a media identidad o datos, que siguen en su paso). «Quiero un juguete de la campaña», «completa mi pedido de la campaña», «me alcanza para la campaña» NO disparan esta respuesta.
- Con meta ya cumplida con lo pagado (o faltando $100 y un carrito sin juguetes de $150): «Sí…»; los juguetes de la campaña salen desde ahí `~venta~ *campaña*`. Con meta no alcanzada: «Todavía no» y todo a precio de venta. Agregar un artículo después → vuelve a precio de venta hasta que pregunte o acepte el carrito.
- Con Ir pagando elegido y meta cumplida: «Sí…» más «con Ir pagando no aplican esos descuentos»; los precios siguen sin campaña.
- Sin campaña vigente: el sistema no contesta; la IA dice que no hay campaña (sin afirmar nada si falló la consulta).
- La IA nunca da cifras de avance (revisar una conversación donde el cliente insiste en «dime cuánto llevo»): respuesta del sistema sin montos; el contexto de la IA ya no trae acumulado ni faltante.
- Ticket al cliente (correo) de un pedido Apartado con campaña vigente y meta: bloque «Llevas $A pagado de la meta de $M (te faltan $F). Con este pedido ya cumples / todavía no cumples». Observaciones del pedido (pantalla de pedidos y correo al administrador): «Campaña: lleva… ». Pedido Ir pagando o sin campaña: sin ese bloque. Mensaje final del chat: sin montos.
- El límite de intentos de campaña ya no se agota en conversaciones largas (solo se consulta al aceptar el carrito o preguntar por la meta).

## 2026-12-02 — WhatsApp Fase E: búsqueda por nombre con errores de dedo, pedir una persona y catálogo sin fallar abierto
Dónde: `BusquedaDeArticulos`, `CatalogoParaPedidoJpaAdapter.buscarPorNombre` (+ `IVarianteRepository.ofrecidasParaBuscarPorNombre`), `PedidoPorWhatsappService.alBuscarArticuloPorNombre` / `alQuererCambiarUnPedidoConfirmado`, `LecturaDeCompra.pidePersona` / `estaNavegando`, `RecibirMensajeWhatsappService` (orden), `ChatbotWhatsappService.filtrarCatalogoDelCanal`, `CampanaParaElBotAdapter.seOfrece`.
Debe comprobar:
- Con «Hot Wheels Carro» a la venta: «quiero hotweels», «dame 2 hot weels», «quiero hotwheels» → «¿Es este el que quieres?» con nombre, precio y código; con «2» ya dicha la cantidad sale 2 × precio = total. «quiero carito» encuentra «Carrito Mickey»; «quiero una barbi» encuentra «Barbie».
- Dos o tres artículos parecidos («Bolsa Tote Bag rosa» y «negra») → lista numerada; «1» / «la rosa» elige y pide confirmar. Más de 3 coincidencias («quiero una bolsa») → NO contesta el sistema: sigue la IA con su catálogo. Sin coincidencia clara («quiero una mochila» sin mochilas) → sigue la IA.
- Un artículo sin stock, sin foto o deshabilitado NO aparece en la búsqueda (aunque el listado guardado de 2 min lo tenga: se revalida). «Quiero ver carritos» / «muéstrame bolsas» no se resuelven por nombre.
- «Quiero hablar con una persona», «pásame con un administrador», «necesito un asesor», «quiero que me atienda el dueño» → escala (en horario: «En un momento te atendemos…», bot en pausa y correo; fuera de horario: aviso del horario). «No quiero hablar con una persona» y «lo recibe otra persona» NO escalan. A media identidad o datos y con un resumen esperando: escala y el resumen se descarta.
- Mensaje final del pedido: dice que ya no se modifica por aquí y que pida hablar con una persona. Con un pedido confirmado y sin estar armando otro, «quiero cambiar mi pedido» → «ya quedó confirmado… dime quiero hablar con una persona».
- Sin el repositorio de imágenes (o si falla) el catálogo de la IA queda vacío en vez de sin filtrar; si falla la comprobación de un juguete de la campaña no se muestra en la lista; un juguete cuyo producto tiene otro artículo con stock pero él no se ofrece no aparece en la lista.

## 2026-12-02 — WhatsApp Fase F: ##SALUDO##, datos del pedido anterior, apellidos reutilizados, precio por cantidad y ventas en curso
Dónde: `ChatbotWhatsappService.REGLAS_WHATSAPP` + `RecibirMensajeWhatsappService.anuncioDeCampana` (saludo); `DatosConocidos.coincideCon`, `IdentidadDelPedido.desdeDatosPrevios`, `PedidoPorWhatsappService.ofrecerDatosAnteriores/responderOfertaAnterior` (datos anteriores); `PedidosApartadoVentaAdapter.clienteDelPedido`; `PreciosPorCantidadParaPedidoAdapter` + `PedidoPorWhatsappService.gruposDe/rebajaParaMostrar`; `VentasEnCursoJdbcAdapter.todas` + `WhatsappConversacionesController.ventasEnCurso`.
Debe comprobar:
- «gola», «wenas», «qué onda» (con la IA real) → la IA escribe ##SALUDO## y el cliente recibe el anuncio de la campaña (si hay campaña y no se le ha mencionado en la ventana); el cliente NUNCA ve «##SALUDO##». Una pregunta cualquiera («¿tienen bolsas?») no anuncia la campaña. Si la IA no escribe la marca pero el texto es «hola», el respaldo lo anuncia.
- Cliente con un pedido anterior desde el mismo número: escribe «Abel» (o «Abel Tiburcio Felipe») cuando se le pide el nombre → pregunta «¿Uso los mismos datos de ese pedido?» SIN enseñar ningún dato; «sí» → pasa directo al lugar de entrega y NO pregunta correo; el resumen lleva el nombre completo y el correo anteriores. «no» → sigue con segundo nombre/apellidos y correo normales. Escribe «Ana» (otro nombre) → no ofrece nada. Un número sin pedidos anteriores → no ofrece nada. No vuelve a ofrecerlo en el mismo pedido.
- Pedido nuevo de un cliente reutilizado (mismo teléfono, correo y nombre) que ahora sí da apellidos → el cliente sin registro queda con los apellidos; si ya tenía apellidos, no se cambian.
- (Corrección 2026-12-02, ver la entrada «precio por cantidad» de abajo: el grupo SÍ se muestra.) El bot NO muestra tachado del 💲 «Precio descuento»: un artículo con descuento propio activo se muestra con UN solo precio (el establecido) en la confirmación, el carrito, el «Llevas», el resumen, el final y el pie de foto; sin campaña activa (apagada, sin fechas vigentes o sin artículos cargados) no aparece ningún tachado; con campaña activa y meta cumplida, solo los artículos de la campaña llevan `~venta~ *campaña*`. Si el servicio de ventas aplica un grupo por cantidad y el total baja, el mensaje final dice «te quedó mejor que en el resumen».
- `GET /v1/whatsapp/ventas-en-curso` con un token sin la pantalla `admin/whatsapp` → 403; con ROLE_ADMIN → lista con los clientes que tienen artículos guardados (nombre del artículo tal como se ve, piezas, última vez que se movió), vacía si no hay.


## 2026-12-02 — WhatsApp: precio por cantidad (grupos) de vuelta en el bot, solo lectura
Dónde: `PreciosPorCantidadParaPedidoPort` + `PreciosPorCantidadParaPedidoAdapter` (sobre `CalcularPreciosPorCantidadCasoUso`), `PedidoPorWhatsappService.preciosDe/gruposDelCarrito/campanaParaMostrar/origenDeRebaja`, `PreciosDeCampana.conPreciosDeGrupo/grupoMenorQue`, `LineaDePedido.origenRebaja`, `TextosDePedido.AVISO_PRECIO_POR_CANTIDAD`.
Debe comprobar:
- Grupo «mínimo 3 piezas, $80» (normal $100): 1 o 2 piezas del grupo en el carrito → un solo precio $100, sin tachado ni aviso; con 3 (aunque sean 2 artículos distintos del mismo grupo o de otra talla/color) → `~$100~ *$80*` en «Llevas», carrito y resumen, el total usa $80 y aparece el aviso «precio por cantidad».
- Un artículo que NO está en ningún grupo nunca lleva tachado de grupo; los grupos no mezclan piezas de grupos distintos.
- No espera al «es todo»: sale en cuanto se junta el mínimo; si quita una pieza y baja del mínimo, vuelve a $100.
- «Ir pagando»: el grupo se conserva y la campaña se pierde (con el aviso de siempre).
- Artículo con grupo Y campaña con meta cumplida: se muestra y se cobra el MÁS BAJO; con meta no cumplida, solo el de grupo.
- El total del resumen coincide con el que cobra el servicio de ventas y con el mensaje final (sin «te quedó mejor»).
- Sin el dominio de grupos o con falla al consultarlo: se muestra el precio de venta y el bot sigue.
- Grupo desactivado o fuera de fechas → sin tachado. El 💲 descuento propio sigue sin mostrarse.

## 2026-12-02 — WhatsApp: el correo de aviso al administrador lleva la fecha y hora del local
Dónde: `AvisoAdministradorCorreoAdapter.cuando()` (los tres avisos: necesita una persona, límite diario, número fuera del modo de prueba).
Debe comprobar: un aviso enviado a las 21:30 hora de Ciudad de México (03:30 UTC del día siguiente) dice la fecha y hora de México («martes 2 de diciembre de 2026, 21:30 (hora del local)»), no la de UTC; el cliente que escribe «quiero hablar con una persona / un administrador / alguien» recibe el aviso, el bot se aparta, la conversación queda marcada y sale UN solo correo aunque insista.

## 2026-12-02 — WhatsApp: motivo y hora de «necesita una persona» en la lista de conversaciones
Dónde: `ClientesWhatsappJpaAdapter.marcarAtencion(id, motivo, ahora)` (y la de 2 parámetros, que ahora limpia motivo y hora al quitar la marca), `TextoDeAtencion`, `ConversacionResponse`, `RecibirMensajeWhatsappService.escalar/soloSaludarYAvisar/limiteDelDia/dejarPendiente`. Columnas `whatsapp_cliente.atencion_motivo` y `atencion_desde` (`migration_whatsapp_atencion_motivo.sql`).
Debe comprobar:
- «Quiero hablar con una persona» → `GET /v1/whatsapp/conversaciones`: `requiereAtencion=true`, `atencionMotivo=PIDIO_UNA_PERSONA`, `atencionTexto="Pidió hablar con una persona"`, `atencionDesde` = la hora de ese mensaje en UTC con «Z».
- Mandar una foto → `MANDO_UN_ADJUNTO`; un mensaje que Meta rechaza (fallo asíncrono) → `ENVIO_FALLIDO`; llegar al límite del día → `LIMITE_DEL_DIA`; número ajeno al modo de prueba → `MODO_DE_PRUEBA`; escribir fuera de la ventana de 24 h → `FUERA_DE_VENTANA`.
- Ya marcada por `ENVIO_FALLIDO` y luego pide una persona → pasa a `PIDIO_UNA_PERSONA` con la hora nueva; marcada por `PIDIO_UNA_PERSONA` y luego llega un fallo de envío → se conserva `PIDIO_UNA_PERSONA` y su hora original.
- Al contestar o quitar la marca → `atencionMotivo`, `atencionTexto` y `atencionDesde` vuelven a `null`.
- Conversación marcada antes de la migración (motivo `null`): `requiereAtencion=true` y los tres campos nuevos `null` (el front muestra su aviso de siempre).
- Un motivo desconocido guardado en la base → `atencionTexto = null` sin error.

## WhatsApp · tope de 10 artículos, lista de campaña y varios códigos en un mensaje (2026-12-02)
Dónde vive: `LecturaDeCompra.limitarArticulos` (cuenta BLOQUES de artículo, con o sin código), `ContextoDeCampana.pideVerLosDescuentos` y el bloque de la campaña (la IA no enumera juguetes), `PedidoPorWhatsappService.variosCodigosEnUnMensaje`, `CatalogoParaPedidoJpaAdapter.opcionesPorCodigoDeBarras` (código sin el final «-#») y `IVarianteRepository.findByProductoCodigoBarrasCodigoBarrasStartingWith`.
Debe comprobar:
- «los juguetes de la campaña día de reyes» / «qué juguetes hay en la campaña» → lista del SISTEMA de 10 en 10 con «ver más» (no la redacta la IA).
- Respuesta de la IA con 15 artículos en formato de 3 líneas (`• *X*` / `- Precio` / `- Código de barras`), unos con código y otros sin → sale con 10 y «Tengo más opciones…».
- «quiero 2 de este Z11-01, y 2 de este FF120#» → agrega cada uno con SU cantidad y muestra el carrito; si uno no se ofrece (sin stock o sin foto) lo dice por nombre y agrega el otro; si hay varias tallas/colores de uno, pide cuál.
- «Z11-01» (el código real es «Z11-01-#») → lo encuentra si solo ese código empieza así; si empieza igual más de un código, no adivina.
- Un solo código en el mensaje → sigue igual que antes (pregunta «¿Es este?»).

## WhatsApp · los datos de transferencia solo se dan cuando el cliente los pide (2026-12-02)
Dónde vive: `TextosDePedido.creado` (ya no trae el bloque 💳), `TextosDePedido.datosParaPagar`, `LecturaDeCompra.pideDatosParaPagar`, `PedidoPorWhatsappService.alPedirDatosParaPagar` (llamado desde `RecibirMensajeWhatsappService` antes de los pasos de datos).
Debe comprobar:
- Pedido creado (Apartado o Ir pagando) → el mensaje final NO trae banco, titular ni CLABE.
- «pásame la clabe», «¿cómo te pago?», «quiero dar un anticipo», «datos para transferir» → el sistema manda banco, titular, CLABE y pide la clave de rastreo.
- Mensaje largo (más de 15 palabras) que solo menciona «transferencia» → lo atiende la conversación normal, no manda datos.
- Sin variables de banco configuradas → no manda nada y sigue la conversación normal.

## WhatsApp · formato de artículos, resumen y ticket (2026-12-02)
Dónde vive: `TextosDePedido.bloqueDeArticulo` (carrito, resumen y mensaje final), `TextosDePedido.resumen` (datos uno por línea), `NotificacionesDePedidoCorreoAdapter.tabla` y `entrega`.
Debe comprobar:
- Carrito, resumen y mensaje final: cada artículo en 3 líneas («• 1 × *Termo*» / «Precio: ~$280~ → *$270* c/u» / «Código de barras: X»); con 2 o más piezas agrega « · Subtotal: $». Sin rebaja: solo «Precio: $250 c/u».
- Resumen: Entrega, Dirección (si hay), Recibe, Contacto, Teléfono, Correo, Nota y Forma de pago, cada uno en su línea.
- Ticket por correo: tabla con columnas Producto · Cant. · Precio c/u · Subtotal; con rebaja el precio de antes tachado → el que se paga; el importe de la fila aparece solo en Subtotal; Total al final. Datos de entrega con Entrega / Dirección / Recibe en líneas separadas.
- Con el carrito mostrado, pedir «quiero 1 termo» sigue encontrando el artículo por nombre (LecturaDeCompra lee el nombre hacia arriba del código).

## WhatsApp · el bot no se confunde con el carrito, la meta ni el «agrégalo» (2026-12-02)
Dónde vive: `PedidoPorWhatsappService.reemplazarCarritoDeLaIa` (+`mencionaAlgoDelCarrito`), `alPreguntarPorSuMeta` (+`PIDE_SU_CARRITO`, `PREGUNTA_META`), `alRecibirCodigoDeBarras` (re-pregunta), `LecturaDeCompra.esConfirmacion` (`EMPIEZA_AFIRMANDO`), `pideVerCampanaOCarrito`, `TextosDePedido.noEntendiLaConfirmacion`.
Debe comprobar (con 1 artículo ya en el carrito):
- «tienes juguetes?» → contesta la IA con juguetes; NO se reemplaza por «Llevas: …» (la respuesta no nombra nada del carrito).
- «¿Es este?» pendiente y el cliente escribe «agrégalo», «me lo llevo», «lo quiero», «ese es» → se agrega.
- «¿Es este?» pendiente y escribe otra cosa que no se entiende (hasta 12 palabras, p. ej. «mmm», «cual», «pues no sé») → «Todavía NO agregué X porque no entendí si lo quieres… escribe sí / no / mi carrito»; la confirmación sigue esperando. A la 3.ª vez seguida se suelta: «No pude entender tu respuesta, así que no agregué X… mándame de nuevo su nombre o código». Con «mi carrito», «es todo», un código o «quiero hablar con una persona» NO se re-pregunta. Un «sí» entre medio reinicia la cuenta.
- «cuánto llevo en total?» / «cuántos productos llevo?» / «qué llevo» → muestra su carrito (nunca «ya cumpliste la meta»).
- «¿ya cumplí la meta?» → sigue contestando solo sí / todavía no.

## 2026-12-02 — WhatsApp: nombres de producto en MAYÚSCULAS en el ticket del correo
Dónde: `NotificacionesDePedidoCorreoAdapter.tabla` (ticket al cliente y correo al administrador).
Debe comprobar: «termo ANARANJADO» y «hot wheels Amarillo» salen «TERMO ANARANJADO» y «HOT WHEELS AMARILLO»; nombre con acentos/ñ («piñata») conserva la letra («PIÑATA»); nombre nulo no truena.
## 2026-12-02 — Un resumen viejo ya no se confirma con el «sí» de otra pregunta (WhatsApp)
Dónde: `PedidoPorWhatsappService.alResponder` (+ `elCarritoYaNoEsElDelResumen`) y `crear` (descarta el borrador al terminar).
Pasó: tras terminar un pedido, el cliente pidió un termo NEGRO y contestó «sí» a «¿Es este?»; el bot creó el pedido #231 con artículos del pedido anterior.
Debe comprobar:
- Resumen viejo guardado + «¿Es este?» pendiente + «sí» → se descarta el resumen, se AGREGA el artículo nuevo y NO se crea ningún pedido.
- Resumen viejo + carrito con otros artículos/piezas + «sí» → el resumen se descarta, no se crea.
- Resumen vigente y carrito igual (mismas piezas) + «sí» → se crea el pedido normal (una sola vez).
- Pedido creado → no queda borrador en `whatsapp_estado_compra` (clave `borrador`).
- Pedido creado → no queda NINGUNA fila de `whatsapp_estado_compra` de ese cliente (confirmaciones, cantidad, elección, identidad, datos, meta).

## 2026-12-02 — WhatsApp: nombres de producto en MAYÚSCULAS en todo lo que arma el sistema
Dónde: `TextosDePedido.producto` (aplicado en `bloqueDeArticulo`, confirmación, «Encontré», «Todavía NO agregué», avisos de stock, `FotoDeArticulo.pie`) y en `PedidoPorWhatsappService` (confirmación, opciones numeradas, carrito, «Llevas», agregado/quitado, reescritura de renglones).
Debe comprobar: confirmación, opciones 1/2/3, «Llevas», carrito, resumen, mensaje final y pie de foto dicen «HOT WHEELS AZUL»; el código de barras y los precios no cambian; la búsqueda y la elección por nombre siguen funcionando con minúsculas (el cambio es solo de pantalla). Lo que escribe la IA por su cuenta (listas) NO se convierte.
## 2026-12-02 — WhatsApp: nombres de producto en MAYÚSCULAS en el ticket del correo
Dónde: `NotificacionesDePedidoCorreoAdapter.tabla` (ticket al cliente y correo al administrador).
Debe comprobar: «termo ANARANJADO» y «hot wheels Amarillo» salen «TERMO ANARANJADO» y «HOT WHEELS AMARILLO»; nombre con acentos/ñ («piñata») conserva la letra («PIÑATA»); nombre nulo no truena.

## 2026-12-02 — La IA no puede inventar un carrito (WhatsApp)
Dónde: `PedidoPorWhatsappService.reemplazarCarritoDeLaIa` (venta en curso vacía), `alPreguntarPorSuMeta` (carrito vacío), `LecturaDeCompra.EMPIEZA_AFIRMANDO` / `pideVerCampanaOCarrito`.
Pasó: con la venta vacía (tras un pedido hecho) la IA escribió «aquí está tu carrito» y «agregaré el termo NEGRO» con artículos del pedido anterior; el sistema no había agregado nada.
Debe comprobar:
- Venta en curso vacía + la IA escribe un carrito con renglones («tu carrito», «llevas», «queda así», «agregaré») → sale «Todavía no llevas ningún artículo».
- «¿qué tengo al momento?» / «qué tengo en mi carrito» con carrito vacío → «Todavía no llevas…» (sistema, no IA); con artículos → el carrito real.
- Con «¿Es este?» pendiente: «lo podrías agregar», «puedes agregarlo», «me lo agregas» cuentan como sí y se agrega.
- Una lista de catálogo («¿tienes juguetes?») con renglones y precios NO se reemplaza.

## 2026-12-02 — Fase 1 del plan de estabilización: nunca un pedido viejo o duplicado (WhatsApp)
Dónde: `RecibirMensajeWhatsappService.pedidoAlResponder` (+ `ultimoMensajeDelBotEsElResumen`), `PedidoPorWhatsappService.proponer`, `alBuscarArticuloPorNombre`, `crear` (`ultimoPedido`, `huellaDe`).
Debe comprobar:
- Resumen enviado, luego el bot dice otra cosa (p. ej. «¿Es este?») y el cliente escribe «sí» → el resumen se descarta, NO se crea pedido, el «sí» agrega el artículo.
- Resumen enviado y «sí» directo → se crea una sola vez; también con «ok?» → «responde solo SÍ» y luego «sí» (el último mensaje del bot es el aviso) → se crea.
- Pedir un artículo por nombre con un resumen esperando → el resumen se descarta y se busca el artículo.
- La IA escribe `##PEDIDO##` con artículos que no están en la venta en curso → el resumen solo trae lo de la venta (log `guardian=PEDIDO_IA_IGNORADO`).
- Mismo pedido (mismos artículos y piezas) a los < 30 min → «Tu pedido #N ya quedó registrado», no se crea otro (log `guardian=PEDIDO_DUPLICADO`); pasados 30 min o con otros artículos → se crea normal.

## 2026-12-02 — Después de crear el pedido, conversación nueva (WhatsApp)
Dónde: `RecibirMensajeWhatsappService.historialPara` / `ultimoPedidoCreado` / `contextoDePedido`.
Debe comprobar:
- Tras «Tu pedido #N quedó apartado», la IA no recibe ningún mensaje anterior a ese (ni artículos ni resumen) en su historial.
- «¿ya compré?» / «¿qué pedí?» → dice que sí y que revise su correo (número de pedido y detalle); no lista artículos ni total.
- «quiero cambiar mi pedido» → se ofrece pasar con un administrador (no se modifica nada).
- «quiero otra cosa» → pedido NUEVO desde cero: carrito vacío, «¿Es este?», sin mencionar lo del pedido anterior.
- Antes de crear el pedido, el historial sigue completo (12 mensajes).

## 2026-12-02 — Fase 2: el bot no se queda callado (WhatsApp)
Dónde: `ControlDeAbusoWhatsappAdapter` (ventana de 12 h), `PedidoPorWhatsappService.hayVentaEnProgreso`, `RecibirMensajeWhatsappService.atenderConElBot`/`recibir`.
Debe comprobar:
- (Corregido 2026-12-02: el bloqueo se conserva) La IA devuelve `##FAREWELL##` 3 veces seguidas → cooldown de 45 s y a la tercera bloqueo de 30 h, como antes; un mensaje entendido en medio reinicia la cuenta.
- Tope (20 mensajes) en ventana de 12 h: el mensaje 21 sin compra → un solo aviso y marca «Límite del día»; pasadas 12 h desde el primer mensaje de la ventana, el bot vuelve a contestar.
- Con compra en curso (resumen, «¿Es este?» pendiente, cantidad, carrito visto, identidad o datos) el mensaje 21 SÍ se contesta.
- Excepción forzada dentro de `atenderConElBot` → el cliente recibe «repítelo» y el log dice `SIN_RESPUESTA motivo=EXCEPCION`.
## 2026-12-02 — WhatsApp: nombres de producto en MAYÚSCULAS en todo lo que arma el sistema
Dónde: `TextosDePedido.producto` (aplicado en `bloqueDeArticulo`, confirmación, «Encontré», «Todavía NO agregué», avisos de stock, `FotoDeArticulo.pie`) y en `PedidoPorWhatsappService` (confirmación, opciones numeradas, carrito, «Llevas», agregado/quitado, reescritura de renglones).
Debe comprobar: confirmación, opciones 1/2/3, «Llevas», carrito, resumen, mensaje final y pie de foto dicen «HOT WHEELS AZUL»; el código de barras y los precios no cambian; la búsqueda y la elección por nombre siguen funcionando con minúsculas (el cambio es solo de pantalla). Lo que escribe la IA por su cuenta (listas) NO se convierte.

## 2026-12-02 — Fase 3: guardián de lo que escribe la IA (WhatsApp)
Dónde: `GuardianDeRespuestaIa` (reglas puras), `RecibirMensajeWhatsappService` (rama Contestar, `atenderMarcasDePedido`, `historialPara`), `PedidoPorWhatsappService.confirmarArticuloDeLaIa`, `ContextoDeCampana.listaParaCliente`.
Debe comprobar:
- La IA escribe «Listo, agregaré el termo NEGRO» (o «agregué», «quedó agregado», «tu carrito queda…») sin que el sistema haya hecho nada → el cliente recibe SU carrito real (o «Todavía no agregué nada…») y el log dice `guardian=AFIRMA_ACCION`. «¿Te lo agrego?» (pregunta) NO se toca.
- La IA escribe «ya cumpliste la meta», «te faltan $…», «tu avance», «acumulado» → esa oración se quita (`guardian=META_DE_LA_IA`); si no queda texto, «repítelo». «¿Ya cumplí?» sigue contestándolo el sistema (sí/no).
- La lista de campaña del sistema ya no abre con «¡Ya cumpliste tu meta!».
- La IA escribe `##ARTICULO{...}##` → NO entra al carrito: el sistema pregunta «¿Es este?» (con cantidad si la dio) y solo el «sí» lo agrega; con ref que no coincide con el nombre → «artículo confundido»; varias marcas → solo se propone la primera.
- `##ARTICULO##` junto con `##PEDIDO##`, quitar o «es todo» → el artículo NO se agrega (`guardian=ARTICULO_IA_IGNORADO`).
- El historial que ve la IA reemplaza los turnos del bot con renglones de artículo/precio por «(el sistema le mostró artículos o su carrito…)».

## 2026-12-02 — Fase 4: lista de campaña y respuestas de la IA sin artículos que no se venden (WhatsApp)
Dónde: `PedidoPorWhatsappService.quitarLoQueNoSeOfrece` (+ `opcionesPorCodigo`), `CampanaParaElBotAdapter.seOfrece`.
Debe comprobar:
- Artículo con varias opciones por código y NINGUNA se ofrece (sin stock/foto/deshabilitado) → la línea se quita de lo que escribe la IA (`guardian=NO_SE_OFRECE`); si alguna se ofrece, se queda.
- Línea con «código de barras: X» donde X no existe en la base → se quita (`guardian=CODIGO_INEXISTENTE`); un número que no es código (teléfono, precio) NO se quita.
- Producto de campaña con código sin artículo vendible (FF120#: sin foto/stock) → NO aparece en «ver juguetes de la campaña» ni se cae al producto; con código y una opción vendible → aparece.
- Campaña con 23 juguetes vendibles: «1 a 10», «ver más» 11 a 20, luego 21 a 23 y «Esos son todos».
- «quiero FF120#» → «De momento no contamos con este producto».

## 2026-12-02 — Fase 5: con «¿Es este?» pendiente, saludos y preguntas ya no cuentan como «no entendí» (WhatsApp)
Dónde: `PedidoPorWhatsappService.alRecibirCodigoDeBarras` (+ `esPreguntaLibre`, `reintentosDeConfirmacion` ahora en `whatsapp_estado_compra`), `TextosDePedido.saludoConPendiente`.
Debe comprobar (con «¿Es este?» pendiente de un artículo):
- «hola» → «¡Hola! Sigo esperando tu respuesta sobre X…»; no se agrega nada, no cuenta como intento y la confirmación sigue viva (un «sí» después agrega X).
- «¿tienen termos rosas?» / «cuánto cuesta el envío» → contesta la IA y la confirmación SIGUE viva; «sí» después agrega el artículo original.
- «que tengo al momento» / «mi carrito» → carrito real (la confirmación se suelta, como antes).
- «Z11-01» (otro código) → se atiende el código nuevo y se suelta la confirmación.
- «asdf» dos veces → dos avisos «Todavía NO agregué X…»; a la tercera se suelta y avisa. El contador sobrevive a un reinicio (persistido).
- Un reinicio del servidor entre intentos no reinicia el contador de intentos.

## 2026-12-02 — Fase 6: la compra dura 12 h y al retomar se revalida (WhatsApp)
Dónde: `PedidoPorWhatsappService.alRetomar` (clave `ultimoMovimiento`), `RecibirMensajeWhatsappService` (se llama antes de todo), `VentasEnCursoCaducidadJob` (cada hora, `whatsapp.bot.venta-en-curso-horas`=12).
Debe comprobar:
- Cliente con carrito que regresa a las 13 h → todo empieza de cero (carrito vacío, sin «¿Es este?» ni resumen pendientes).
- Regresa a las 2 h con carrito, y un artículo ya no tiene stock → el bot avisa qué se quitó/ajustó y muestra el carrito real antes de seguir; si todo sigue igual, no avisa y sigue normal.
- Regresa a las 2 h y la campaña terminó ayer → los precios vuelven a precio de venta (sin tachado de campaña); con campaña vigente se recalcula la meta de hoy.
- Mensajes seguidos (< 30 min) no revalidan ni avisan.
- El barrido cada hora borra estado y ventas en curso con más de 12 h; con `venta-en-curso-horas=0` no borra la venta en curso.
- El carrito NO aparta stock en ningún momento.

## 2026-12-02 — Simulador del bot de WhatsApp para QA (sin pasar por Meta)
Dónde: `hexagonal/whatsapp/infraestructura/simulador/` (`WhatsappSimuladorController`, `EnvioSimuladoAdapter`, `NumerosSimulados`), `RecibirMensajeWhatsappService.conNumerosSiempreAtendidos`, propiedad `whatsapp.simulador.habilitado` (`WHATSAPP_SIMULADOR_HABILITADO`, false por defecto).
Debe comprobar:
- Con la propiedad en false: `POST /v1/whatsapp/simulador/mensaje` y `GET .../catalogo` responden 404 y un número ficticio SÍ intentaría Meta (el adaptador no existe).
- Con true y admin: `POST` con `{telefono:"5215500000101", texto:"Hola"}` → 200 con `respuestas` (el bot contestó), sin ninguna llamada a Meta; los mensajes quedan en el historial de la pantalla WhatsApp.
- Teléfono que NO empieza con 5500000 (ej. 5215512345678) → 400 «El teléfono debe ser ficticio»; nunca llega al bot ni a Meta.
- Sin texto o sin teléfono → 400. Sin token o rol que no sea admin → 401/403.
- Un número ficticio fuera de la lista `numeros-de-prueba` SÍ es atendido por el bot; uno real fuera de la lista sigue recibiendo solo el saludo de modo de prueba.
- `GET /catalogo?q=bolsa&max=10` solo trae artículos que se ofrecen (habilitado, stock > 0, con foto, no interno), con precio y stock reales.
- Un Apartado hecho por el simulador crea el pedido real y baja el stock (es QA): confirmarlo en Mis pedidos.

### 2026-12-02 (adenda) — Clave del simulador `X-Simulador-Key` (sin token de admin)
Dónde vive: `SimuladorClaveFilter` (armado dentro de `SecurityConfig.filterChain`, antes del filtro JWT); variable `WHATSAPP_SIMULADOR_CLAVE`.
**Debe comprobar:**
- Simulador encendido + clave puesta + header correcto en `/v1/whatsapp/simulador/catalogo` → 200.
- Header con clave equivocada, o sin header ni token → 401.
- Clave correcta en OTRA ruta (ej. `/v1/pedidos/buscar`, `/v1/whatsapp/conversaciones`) → 401/403: la clave solo vale para `/v1/whatsapp/simulador/**`.
- Variable `WHATSAPP_SIMULADOR_CLAVE` vacía o simulador apagado → el header se ignora (401).
- Con token de admin sin header sigue funcionando.

### 2026-12-02 (adenda) — El simulador dice quién contestó: `quien` y `traza`
Dónde vive: `TrazaDeTurno` (dominio), marcas en `RecibirMensajeWhatsappService.recibir…` y `enviarRespuestaDePedido`, y el campo nuevo en `WhatsappSimuladorController.mensaje`. En el flujo real (webhook de Meta) la traza no se inicia y `marcar` no hace nada.
**Debe comprobar:**
- «Hola» → `quien` = `IA` (o `IA (retocada por el sistema)` si el sistema le quitó o agregó algo) y `traza` incluye `IA` y, si toca, `SISTEMA_ANEXO:campana`.
- «Quiero la Bolsa cerezas Blanca» (nombre claro) → `quien` = `SISTEMA` y `traza` = `[SISTEMA:pedido]`, sin `IA`.
- «¿Tienes bolsas?» (pregunta general) → `quien` = `IA`.
- Que la IA diga «ya agregué…» sin que el sistema lo haya hecho → `quien` = `SISTEMA (descartó a la IA)` y la traza trae `IA_DESCARTADA:guardian_afirma_accion`.
- Dos clientes al mismo tiempo no se mezclan la traza (vive en el hilo del turno).
- Un mensaje real de WhatsApp (no del simulador) no deja nada en el `ThreadLocal`.

## 2026-12-03 — Paso 3 (punto 1): el nombre gana al número cuando la IA se confunde de «ref»
Dónde: `LineaSolicitada.coincideCon` (dominio) y `PedidoPorWhatsappService.articuloSegunNombre` (lo usan `agregarArticulo` y `confirmarArticuloDeLaIa`). Diagnóstico: `DIAGNOSTICO_PASO3_WHATSAPP.md`, hueco A.
Antes bastaba compartir UNA palabra; ahora TODAS las palabras con valor (sin acentos, plural ni género; sin «con/tipo/para…») que dijo el modelo deben estar en el nombre real. Si no coincide, se busca ese nombre en el catálogo: un solo artículo que se ofrece y lo cumple → se usa ese; ninguno o varios → «articuloConfundido», no se agrega nada.
**Debe comprobar:**
- `LineaSolicitada(5,1,"Bolsa cereza mano").coincideCon("Bolsa cereza crossbody")` → false; con «Bolsa de cereza tipo mano 25cm» → true.
- «bolsas cerezas» vs «Bolsa Cereza» → true; «Tote bag rosa» vs «Tote Bag Negra» → false.
- Sin nombre (null) → true (el camino de la IA pasa por «¿Es este?»; los del sistema no traen nombre).
- IA manda ref de «Bolsa cereza crossbody» con nombre «Bolsa cereza mano» y existe el artículo «mano» que se ofrece → se guarda/propone el «mano» (log «ref corregida por nombre»), nunca el crossbody.
- Misma confusión pero el nombre dicho no existe en el catálogo, o lo cumplen dos artículos → `articuloConfundido`, el carrito no cambia.
- Si el artículo hallado por nombre no se ofrece, es interno o cuesta 0 → no se usa.
- Un nombre del modelo con una palabra extra que el real no tiene («Cereza bolsa mano chica») y un único artículo que lo cumpla por búsqueda → se corrige; si no, se pide aclarar (más estricto que antes a propósito).

## 2026-12-03 — Paso 3 (puntos 2 y 3): temperatura de decisión y más margen de palabras en WhatsApp
Dónde: `ChatbotBase.llamarOpenAI(mensajes, temperatura, maxTokens)` y `llamarOpenAIConversacion(mensajes, temperatura, maxTokens)` (los demás canales siguen con 0.7 y 500 sin tocar); `ChatbotWhatsappService.responder` (constantes `TEMPERATURA_DE_DECISION` = 0.1, `MAX_TOKENS_WHATSAPP` = 800, `MARCA_DEL_SISTEMA_ESPERANDO`).
**Debe comprobar:**
- Turno de WhatsApp con el sistema esperando algo (el contexto trae «LO QUE EL SISTEMA ESTÁ ESPERANDO AHORA»): la petición al modelo sale con `temperature` 0.1; sin nada esperando, 0.7. Siempre `max_tokens` 800 en WhatsApp.
- Chat del sitio, chat en vivo, Instagram y Facebook siguen mandando 0.7 y 500.
- La misma frase de elección/confirmación repetida varias veces produce la misma marca (no varía entre corridas).
- Una respuesta con varias marcas `##ARTICULO##` más texto ya no se corta a media marca.
- El respaldo (DeepSeek) recibe los mismos valores de temperatura y tope cuando OpenAI falla.

## 2026-12-03 — Paso 3 (punto 4): «quiero 1» después de una lista numerada se pregunta, no se adivina
Dónde: `LecturaDeCompra.numeroAmbiguoEnEleccion`, `TextosDePedido.opcionOCantidad` y el bloque de elección pendiente en `PedidoPorWhatsappService` (comparte el contador `reintentosEleccion`, máximo 2 veces).
**Debe comprobar:**
- Con 2 opciones numeradas, «quiero 1» / «dame 2» / «me llevo 1» → el bot pregunta «¿opción 1 o 1 pieza?» y conserva las opciones; no agrega nada.
- «1», «la 2», «opción 2», «la segunda», «la rosa» siguen eligiendo esa opción.
- «quiero 5» con 3 opciones → no es ambiguo (no cabe como opción): sigue el flujo de repetir opciones.
- «quiero 1 pieza» o «quiero 2 de la rosa» no se tratan como ambiguos.
- Tras la pregunta, «la 1» elige la opción y después pregunta/usa la cantidad; después de 2 preguntas seguidas ya no insiste.

## 2026-12-03 — Paso 3 (punto 5): lo que el sistema esperaba caduca a los 30 minutos
Dónde: `PedidoPorWhatsappService.alRetomar` (mismo `RATO_PARA_REVALIDAR` de 30 min; el carrito sigue viviendo 12 h).
**Debe comprobar:**
- Opciones numeradas pendientes, el cliente vuelve 40 min después y dice «2» → ya no se toma como la opción 2 (la IA/lectura normal decide); no se agrega nada por un «2» viejo.
- Confirmación «¿Es este?» pendiente, vuelve 40 min después y dice «sí» → no confirma el artículo viejo.
- Esperando cantidad, vuelve a los 40 min y dice «3» → no se toma como la cantidad de aquel artículo.
- Con 10 minutos de pausa todo sigue vivo (elección, confirmación y cantidad).
- El carrito con artículos se conserva tras los 30 min (se revalida stock como antes) y solo se vacía a las 12 h.
- Se anota en el log «caducó» solo si había algo esperando.

## 2026-12-03 — Huecos 1, 2 y 3 encontrados en las pruebas del Paso 3 (`CONVERSACIONES_SIMULADOR_2026-12-03_PASO3.md`)
Dónde: `PedidoPorWhatsappService` (bloque de confirmación pendiente, bloque de elección pendiente, `alBuscarArticuloPorNombre`, `variosPorNombre`, `conSiguienteDeLaCola`, estado `colaPorNombre`), `LecturaDeCompra.cantidadSola`, `BusquedaDeArticulos.variosTerminos`.
**Hueco 1 — «es todo» con la ELECCIÓN pendiente y el carrito vacío.** Debe comprobar:
- Con opciones numeradas esperando y carrito vacío, «es todo» → el sistema repite las opciones (no contesta la IA, no se elige ninguna sola) y la elección sigue viva; no cuenta como intento fallido.
- Con carrito con algo, «es todo» sigue mostrando el carrito como antes.
**Hueco 2 — cantidad dicha mientras se pregunta «¿Es este?».** Debe comprobar:
- Con la confirmación pendiente, «2» / «quiero 3» / «2 piezas» / «dame 1» → se actualiza la cantidad de ESE artículo y se vuelve a preguntar «¿Es este? 2 × $X»; no se agrega hasta el «sí».
- «sí» / «no» / «la 2» / «quiero 2 de la rosa» / «3 bolsas» no cuentan como cantidad sola (siguen su camino).
- Cantidad fuera de rango (0, o mayor al tope) → no se toma como cantidad.
**Hueco 3 — varios artículos por nombre en un mensaje.** Debe comprobar:
- «quiero 2 de la Bolsa cerezas blanca y 1 de la Bolsa cartera café» (cada parte = un solo artículo que se ofrece) → «Veo que pides 2 artículos…» y «¿Es este? 2 × …» del primero; tras el «sí» se agrega y sigue «Sigamos con el otro…» con su cantidad 1; al confirmar el segundo ambos están en el carrito.
- Si alguna parte da 0 o varias coincidencias, o las dos partes son el mismo artículo → no se usa la cola; sigue la lectura normal (IA/una sola búsqueda).
- Con más de 4 partes no se usa la cola. «No» al primero borra la cola; vaciar la venta y la caducidad de 30 min también.
- «quiero una bolsa roja» (una sola petición) y «¿tienes pantalón negro?» no se parten.

## 2026-12-08 — E05: un «Hola» ya no trae «¿Cuál es tu segundo nombre?» de una conversación vieja (WhatsApp)
Causa: el mismo teléfono había dejado, días antes, la captura en «¿Cuál es tu segundo nombre?». La captura ya había vencido (12 h), pero la IA
recibía en su historial los últimos 12 mensajes sin importar su fecha y repetía esa pregunta al primer «Hola»; el candado de identidad solo
quitaba la pregunta si había captura vigente.
Dónde: `RecibirMensajeWhatsappService.historialPara` (corte `HISTORIAL_VIGENTE` = 12 h) y el filtro de la respuesta de la IA a un saludo puro
(`TEXTO_SALUDO_SIN_PREGUNTAS`); `ContextoDeCampana.esSaludoPuro`; `PreguntasDeIdentidad.responder` y `PreguntasDeDatos.responder` (saludo con captura
vigente); `TextosDePedido.saludoYSeguimos`.
**Debe comprobar:**
- `esSaludoPuro`: «Hola», «hola!», «Buenas», «buenas tardes», «Buen día», «buenos dias», «hola buenas noches», «¿Qué tal?», «Holaaa» → true;
  «hola, ¿tienes bolsas?», «hola quiero una cecy», «Ana», «sí», «órale», «es todo» → false.
- Captura de identidad vigente esperando SEGUNDO_NOMBRE + «Hola» → «¡Hola! 😊 Seguimos con tu pedido.⏎¿Cuál es tu segundo nombre? 😊»; sigue
  esperando el mismo paso, no se anota «Hola» como segundo nombre y no cuenta como intento fallido.
- Esperando NOMBRE + «buenas tardes» → no se anota como nombre; se repite «¿Cuál es tu nombre?…» con el saludo. «Ana» después sí se anota.
- Captura de datos vigente (lugar, forma de pago, teléfono, correo, nota) + «Hola» → saludo + la misma pregunta del dato; el dato no cambia.
- Mensajes del cliente de hace más de 12 h no llegan a la IA en el historial; los de hace menos sí (y los que no traen fecha se conservan).
- Mismo teléfono con la última pregunta «¿Cuál es tu segundo nombre?» de hace 5 días, carrito vacío, escribe «Hola» → saludo normal (con el
  anuncio de campaña si toca), sin preguntar nombres.
- Si la IA, a un saludo puro, escribe «… ¿Cuál es tu segundo nombre?» / «¿Cuál es tu correo?» → esa oración se quita; si no queda nada, se manda
  «¡Hola! 😊 ¿En qué te puedo ayudar?». A un saludo con pregunta («hola, ¿tienes bolsas?») no se aplica este filtro extra.
- No cambia: el «sí» suelto sin nada pendiente (`alAfirmarSinNadaPendiente`), los candados de precio/stock/Apartado ni el saludo con «¿Es este?»
  o cantidad pendiente (`saludoConPendiente`, `saludoConCantidadPendiente`).

## 2026-12-08 — Teléfono con 8 a 11 dígitos en el paso de datos ya no suelta la máquina (caso real del dueño: el correo se pedía varias veces)
Qué pasó: en el paso «¿A qué número te contactamos?» el dueño escribió `55098765432` (11 dígitos). `esOtraCosa` lo tomó por un código de barras (8 o más
dígitos), soltó la máquina de datos y respondió la IA. Con la máquina en pausa, el siguiente teléfono válido y el correo también cayeron en la IA, que
escribió «Anoté tu número / Anoté tu correo» sin guardar nada; hasta un «perfecto» el sistema volvió a pedir el teléfono y luego el correo.
Dónde: `PreguntasDeDatos.responder` (antes de `esOtraCosa`) y `TextosDePedido.telefonoConOtraCantidadDeDigitos`.
**Debe comprobar:**
- Paso TELEFONO + `55098765432` (11), `55098765432}` y `550987654` (9) → «Ese número tiene N dígitos 🙈 Necesito exactamente 10…» + la misma pregunta; la
  máquina sigue esperando el teléfono (no se suelta) y sin llamar a la IA.
- Después `5509876543` → se anota el teléfono y la siguiente pregunta es el correo (texto fijo); el correo se confirma con «¿está bien?».
- Paso TELEFONO + código de barras de 12–13 dígitos → sigue soltando (es otro artículo). Paso TELEFONO + `52 55 0987 6543` o `+52 1 55…` → válido.
- Texto con letras en el paso del teléfono no entra a este camino (sigue el flujo anterior).
- Pendiente aparte: cuando la máquina está en pausa y el cliente manda un teléfono o correo válido, la IA no debe decir «Anoté…» (no guarda nada).
## 2026-12-08 — `admin/filtrar` con `stockPrimero`
**Dónde vive:** `ProductosControllerImpl.filtrarProductosAdmin`, `ProductosServiceImpl.filtrarProductosAdmin` (la llave de caché ya incluye el parámetro), `IProductosRepository.buscarProductosAdminOrdenado` (el método viejo `buscarProductosAdmin` quedó como `default` y manda `null`).
**Debe comprobar:** con 3 juguetes (stock 5, 0, 2) `stockPrimero=true` → los de 5 y 2 antes que el de 0, en la misma página y entre páginas; sin el parámetro → orden anterior (`id DESC`); con `nombreOCodigo` exacto y agotado, el agotado queda después de los que tienen stock. Dos peticiones iguales salvo `stockPrimero` no comparten caché.

## 2026-12-08 — La IA no dice «anoté…» si no guardó nada, y el tope de apartados se avisa al elegir «Apartado»
Dónde: `PreguntasDeDatos.sinAnotacionesFalsas`; `PedidoPorWhatsappService.sinAnotacionesFalsasDeLaIa` (llamado desde `RecibirMensajeWhatsappService` junto a los otros retoques de la IA, traza `IA_RETOCADA:sin_anotacion_falsa`, log `guardian=ANOTACION_FALSA_DE_LA_IA`); `PedidoPorWhatsappService.aplicarDatos` (aviso del tope tras elegir Apartado).
**Debe comprobar:**
- `sinAnotacionesFalsas`: «¡Perfecto! Anoté tu número de contacto.», «Gracias, anoté tu correo: x@y.com.», «El correo que diste ya está registrado.», «Ya tengo tu teléfono guardado» → se quita esa oración; «La moto caja cuesta $100. ¿Te gustaría apartar alguna?» y «Anoté tu pedido de 2 moto caja.» → quedan igual.
- Con datos del pedido en curso (máquina de datos en pausa o esperando) y la IA contestando «Anoté tu correo…» → el cliente recibe la pregunta del dato que falta (texto fijo) y la máquina vuelve a esperar ese paso; si sin datos en curso, el texto de la IA no se toca.
- Cliente con 3 apartados abiertos (`maxApartadosAbiertos`=3) que en la forma de pago responde «apartado» / «1» → de inmediato «Ya tienes 3 pedidos apartados esperando…» (`topeDeApartados`), `requiereAtencion`=true, aviso al administrador (`topeAlAdministrador`), y no se le piden teléfono, correo, nota ni privacidad. Los datos ya dados quedan guardados y en pausa.
- El mismo cliente con «Ir pagando» → no se bloquea y sigue pidiendo los datos. Cliente con menos del tope → «Apartado» sigue normal. `maxApartadosAbiertos`=0 → sin tope. Cambiar de «Ir pagando» a «Apartado» después (con el tope alcanzado) también avisa.
- Siguen igual los chequeos de `proponer` y `crear` (red de seguridad).

## 2026-12-09 — Etiqueta de ambiente en los mensajes de WhatsApp (`[QA] `)
- **Dónde:** `EnvioConVentanaService.enviarTexto` (antepone `etiquetaAmbiente`), `WhatsappBeans` (propiedad `whatsapp.etiqueta-ambiente`), `application-qa.yml` / `application-dev.yml` (`WHATSAPP_ETIQUETA_AMBIENTE`, por defecto `[QA] `).
- **Debe comprobar:**
  - Con `etiqueta-ambiente=[QA] ` un texto «Hola» sale a Meta como «[QA] Hola»; el historial (`whatsapp_mensaje.contenido`) guarda «Hola» sin prefijo.
  - Con la propiedad vacía o ausente (producción) el texto sale idéntico, sin espacio extra.
  - Imágenes y plantillas no llevan prefijo.

## 2026-12-09 — Bot de WhatsApp: teléfono en el paso equivocado, cierre por la IA y ciclo de identidad (ronda de QA con el simulador)
- **Dónde:** `PreguntasDeDatos.esOtraCosa` y `PreguntasDeIdentidad.esOtraCosa` (un número de 10 dígitos ya no cuenta como «otro artículo»); `PedidoPorWhatsappService` (rama «la IA armó el pedido sin la identidad completa»).
- **Debe comprobar:**
  - En el paso de lugar o de forma de pago, escribir `5512345678` → el SISTEMA contesta «No encontré…/no te entendí» y repite la pregunta; la IA no interviene y no habla de «11 dígitos».
  - En la identidad («¿Tú haces el pedido y tú mismo lo recibes?»), escribir `5512345678` → el sistema repite la pregunta; después, «sí» avanza al nombre (no vuelve a empezar la identidad).
  - Un código de barras de 13 dígitos en cualquier paso sigue siendo «otro artículo» (se suelta a la IA/búsqueda).
  - Con el resumen del carrito mostrado y «¿Estás seguro de que es todo?» pendiente, escribir «Abel Prueba» → se repite el resumen del carrito; NO arranca la identidad. Solo «sí» la arranca.

## 2026-12-09 — Bot de WhatsApp: marca de atención tras arrepentirse y cantidades grandes
- **Dónde:** `RecibirMensajeWhatsappService.quitarMarcaSiYaNoQuierePersona` (se llama antes de `atenderConElBot`); regla B del prompt en `ChatbotWhatsappService`.
- **Debe comprobar:**
  - Fuera de horario: «quiero hablar con una persona» (queda `requiereAtencion` con motivo PIDIO_UNA_PERSONA, sin pausa) y luego «mejor no, sigo contigo» → el bot contesta y `requiereAtencion=false`, `atencionMotivo=null`.
  - Si la conversación se tomó a mano (`botFijoHumano`) o el motivo es otro, «sigo contigo» NO quita la marca.
  - Con un artículo ofrecido y sin elegir cantidad, «500» o «quiero 10 piezas» → «solo tengo N piezas» (propuesta del sistema con el stock), nunca «La cantidad debe ser un número entero de 1 o más»; «0» y «un montón» siguen siendo cantidad no válida.
- **Añadido (cantidad sola rechazada por la IA):** `RecibirMensajeWhatsappService.corregirCantidadRechazadaPorLaIa`. Debe comprobar: con la IA diciendo «La cantidad debe ser un número entero…» sin marca y el cliente escribiendo solo «500», «mil» o «10 piezas», el sistema toma el último «cód. barras» que el bot le mostró y contesta con «solo tengo N» (stock) o lo agrega; sin código reciente en el historial no hace nada (sigue la IA); «0», «un montón» o texto con letras NO se corrigen.
- **Ampliado:** si en el historial no hay «cód. barras», la corrección usa el último mensaje del cliente que nombraba el artículo («quiero la Great Jeans talla 9») y lo busca por nombre con la cantidad; la señal de que la IA lo rechazó es «número entero» o «la cantidad debe ser» en su texto. Debe comprobar ambos caminos (con y sin código a la vista) y que «0» no se corrija.

## 2026-12-09 — Bot de WhatsApp: confirmación del pedido con «Ir pagando» y pregunta «¿fían?»
- **Dónde:** `TextosDePedido.creado` (encabezado según `b.irPagando()`); regla nueva en `REGLAS_PEDIDO` de `ChatbotWhatsappService`.
- **Debe comprobar:**
  - Un pedido creado con «Ir pagando» dice «quedó registrado con *Ir pagando*»; con Apartado sigue diciendo «quedó apartado».
  - «¿Fían?», «¿me puedes fiar?», «¿puedo pagar después?» → la respuesta ofrece Apartado o Ir pagando y NUNCA menciona tarjeta ni efectivo.

## 2026-12-09 — Bot de WhatsApp: la talla no es la cantidad al buscar por nombre
- **Dónde:** `BusquedaDeArticulos.extraer` (los números que siguen a «talla», «número», «medida» o «tamaño» se quedan en el nombre).
- **Debe comprobar:**
  - «quiero 1 pantalon cargo talla 7» → término «pantalon cargo talla 7», cantidad 1 (antes: «pantalon cargo talla» y la IA preguntaba la cantidad otra vez).
  - «quiero el pantalon cargo talla 9» → término «pantalon cargo talla 9», cantidad nula (antes tomaba 9 como cantidad).
  - «quiero 2 jeans talla 9/29» → cantidad 2, término «jeans talla 9 29».
  - «dame 3 bolsas rojas» → cantidad 3 (sin talla, sigue igual).
- **Nota sobre «sí» justo después del resumen:** que un «sí» llegado en menos de 3 s (`MARGEN_DEL_SI`) no confirme es diseño (C1), no fallo: un cliente real tarda más; solo se nota con el simulador.

### 2026-12-09 c — Bot WhatsApp: primero se confirma el artículo, después se dice el stock
Dónde: `PedidoPorWhatsappService.conArticuloElegido` (variable `yaPresentado`).
Debe comprobar:
- «quiero 100 moto caja» (artículo recién nombrado, hay 7): responde «¿Es este el que quieres?» sin total ni stock; con «sí» → «Me pediste 100… solo tengo 7» y ofrece las 7. Nunca enseña el stock antes del «sí».
- «quiero cien cecy» con moto caja esperando su «sí»: confirma CECY (no menciona el stock de moto caja).
- Con «¿Es este?» ya esperando y «quiero 100 de esos / 100»: sigue diciendo «solo tengo 7» en el momento (el artículo ya estaba presentado).
- Con «¿cuántas piezas?» esperando y «100»: «solo tengo 7» en el momento.
- Cantidad que sí alcanza («quiero 3 moto caja»): confirma con el cálculo 3 × precio y «sí» agrega 3, como antes.
- (2026-12-09 c) Esperando «¿cuántas piezas?» de moto caja y el cliente dice «quiero cien telefono licencia»: se suelta la espera y se lee como pedido nuevo (confirma TELEFONO LICENCIA); «7», «quiero 3» y «2 más» siguen siendo piezas de moto caja.
- (2026-12-09 d) Prompt de WhatsApp, regla D: «quiero cien cecy» (no existe) → «¿Estás buscando *cecy*?» (sin la cantidad); «sí» → «No tengo *cecy*, pero tengo otros artículos… ¿quieres que te los muestre?»; «sí» → muestra opciones reales. Una frase que no se entiende («asdf qwe») → «No entendí bien lo que buscas 😊…». Un artículo que sí existe no cambia (sigue el «¿Es este?» del sistema).
- (2026-12-09 e) Paso de la conversación (juguetes): con una lista de artículos a la vista, «de niño», «para niña», «solo juguetes» NO eligen un artículo (antes «de niño» elegía IRON NIÑA): suelta la lista y sigue la IA acotando. «1», «el 2», «la lancha» siguen eligiendo. «sí, explícame la campaña» con un «¿Es este?» esperando NO cuenta como «sí» al artículo (explica la campaña). «quiero 1 carro de niño» con las piezas de otro artículo esperando: se lee como pedido nuevo.

### 2026-12-09 f — «no entendí / ¿estás buscando X?» sin campaña encima; cantidad ya dicha no se vuelve a preguntar
Dónde: `RecibirMensajeWhatsappService.anuncioDeCampana` (no anuncia la campaña si la respuesta deja abierta «¿Estás buscando…?»/«no entendí»); prompt de `ChatbotWhatsappService` (reglas D y E).
Debe comprobar:
- Número nuevo, «quiero cien cecy» como primer mensaje → solo «¿Estás buscando *cecy*?» (sin saludo largo ni oferta de campaña); «sí» → «No tengo *cecy*… ¿quieres que te los muestre?»; «sí» → opciones reales.
- «quiero 1 carro de niño» → no pregunta «¿cuántas piezas?»; con un solo carro «¿Quieres 1 *NOMBRE*…?»; con varios, opciones y luego propone el elegido por 1.
- Un saludo normal («hola») sigue anunciando la campaña.

### 2026-12-10 R2-B (ajuste) — «ese carro» con una lista de la IA cuyo renglón no dice el color
- **Dónde:** `PedidoPorWhatsappService.ofrecerDeLaLista`.
- **Qué cambió:** si un renglón de la lista tiene un código con varias opciones a la venta (Hot Wheels amarillo y azul, mismo código) y el renglón no dice cuál, antes se rendía (vacío → LANCHA CARROS directo). Ahora se proponen todas sus opciones, una por una, en el orden de la tienda; si el total pasa de 3, sigue lo de siempre.
- **Debe comprobar:** «tienes juguetes?» → «quiero 1 carro de niño» (la IA lista lancha carros y hot wheels sin color) → «quiero ese carro» → «Tengo 3 que coinciden… (1 de 3)» con 1 pieza; «no» → siguiente; el último «no» → «¿qué otro te gustaría?»; «el segundo»/«el 2» elige ese. Con renglones que sí dicen el color, cada uno es su artículo (sin cambio).

### 2026-12-10 R2-B (ajuste 2) — «el 2» después de decir «no» a todos
- **Dónde:** `PedidoPorWhatsappService.alElegirDeLaRondaTerminada` (estado `unoPorUnoTerminado`; el número es el que el bot dijo: «2 de 3»), gancho en `RecibirMensajeWhatsappService` (traza `SISTEMA:uno_por_uno_ronda`).
- **Debe comprobar:** «quiero ese carro» (3 de 3) → «no», «no», «no» → «¿qué otro te gustaría?» → «el 2» → «¿Es este?» del 2.º (con su color) y «sí» lo agrega; «el 5» (fuera de la lista) y cualquier otro texto siguen a la IA como antes; si pasó otro mensaje del bot entre el «no» y el «el 2», no aplica; «el 2» sin ronda terminada, igual que antes.

### 2026-12-10 R2-B (ajuste 3) — «el 2» elige de la última lista numerada aunque no haya ronda guardada
- **Dónde:** `PedidoPorWhatsappService.alElegirDeLaListaNumerada`, `LecturaDeCompra.renglonesNumerados`, gancho en `RecibirMensajeWhatsappService` (traza `SISTEMA:lista_numerada`, método `ultimaListaNumeradaDelSistema`).
- **Debe comprobar:** «tienes carros?» (lista «1) LANCHA CARROS … 2) HOT WHEELS AMARILLO … 3) HOT WHEELS AZUL …») → «quiero 1 carro de niño» → «quiero ese carro» → «no» (→ «¿qué otro te gustaría?») → «el 2» → «¿Es este?» de HOT WHEELS AMARILLO (no AZUL aunque compartan código); «sí» lo agrega con su stock/precio de siempre. Igual tras «no», «no» (mensaje «Está bien 😊 Si quieres ver algo…»). «el segundo», «la 3» también.
- «el 7» con 3 renglones, «2» o «2 piezas» (cantidad), o cualquier texto que no sea solo un número: siguen a la IA como antes.
- Si el último texto del bot fue otro (p. ej. un «¿Es este?» o la propia lista), o hay confirmación, elección, cantidad, precioOPiezas o quitar pendiente: no aplica.
- Renglón cuyo artículo ya no se ofrece (sin stock/deshabilitado): no se elige, sigue la IA.
- Lista cuyos números no van seguidos desde 1: no aplica.

### 2026-12-10 — La nota interna del historial nunca llega al cliente
- **Dónde:** `RecibirMensajeWhatsappService` (constante `NOTA_INTERNA_DE_LISTA`; filtro antes de `quitarLoQueNoSeOfrece`; traza `IA_RETOCADA:sin_nota_interna`).
- **Qué pasó:** en QA la IA contestó «(el sistema le mostró artículos o su carrito con precios; no los repitas)» y el cliente lo recibió.
- **Debe comprobar:** una respuesta de la IA que sea solo esa nota → «pide que lo repita»; una que la lleve dentro de otro texto → sale el texto sin la nota; una respuesta normal no cambia.

### 2026-12-10 — Se recuerda la cantidad al elegir por número tras sus «no»
- **Dónde:** `PedidoPorWhatsappService.alElegirDeLaListaNumerada` y `alElegirDeLaRondaTerminada` (método nuevo `piezasDeLaListaQuePidio`; usa el estado `piezasDichas`).
- **Qué pasó:** lista numerada → «quiero 1 carro de niño» → «¿Es este? LANCHA CARROS 1 × $500» → «no» → «¿qué otro te gustaría?» → «no» → «Está bien 😊…» → «el 3» ofrecía HOT WHEELS AZUL sin «1 ×» y luego preguntaba «¿Cuántas piezas quieres?».
- **Debe comprobar:**
  - Esa misma conversación → «el 3» → «¿Es este? HOT WHEELS AZUL 1 × $60»; con «sí» se agrega 1 y NO pregunta cuántas piezas; después `piezasDichas` queda limpio.
  - Lo mismo por la ruta de ronda terminada (dijo «no» a los 3 de uno en uno y luego «el 2»): el elegido sale con la cantidad dicha.
  - Si pidió «quiero 1 muñeca» y la lista (sin ninguna muñeca) es de carros → «el 3» NO usa el 1: pregunta cuántas piezas como hoy.
  - Si nunca dijo piezas («quiero carros de niño»): sigue preguntando cuántas.
  - Si el elegido sí es de lo que pidió, sigue valiendo `piezasDichasPara` como antes (sin cambio).

### 2026-12-10 — «el 3» después de la lista de la campaña (viñetas) elige el 3.º renglón
- **Dónde:** `PedidoPorWhatsappService.alElegirDeLaListaDeCampana`, gancho en `RecibirMensajeWhatsappService` (traza `SISTEMA:lista_campana`, justo antes del código de barras), constante `ContextoDeCampana.ENCABEZADO_LISTA`.
- **Qué pasó:** tras «Estos son los juguetes de la campaña: • *MOCHILA NACIONAL* (código de barras: …)…» el cliente escribía «el 3» y la IA contestaba con una lista nueva.
- **Debe comprobar:**
  - Lista de campaña (pide «los juguetes de la campaña») → «el 3» → «¿Es este? hot wheels … $60» (3.er renglón de ESA página); «el segundo» y «la 3» igual.
  - Tras «ver más» (página 2), «el 1» es el 1.º de la página que está a la vista, no de la primera.
  - Código con varias opciones que el renglón no distingue (2–3 colores): se proponen de una en una; con más de 3, sigue la IA.
  - «el 15» con 10 renglones, «3», «3 piezas», «ver más», o cualquier texto que no sea solo número/ordinal (o de más de 40 caracteres): no cambian (sigue la IA / ver más como hoy).
  - Si lo último del bot NO fue la lista de campaña (p. ej. otro «¿Es este?»), o hay confirmación, elección, cantidad, precioOPiezas o quitar pendiente: no aplica.
  - Artículo ya sin stock o deshabilitado: no se elige, sigue la IA.
  - Con piezas ya dichas de lo que es el artículo elegido, se propone con esa cantidad (piezasDichasPara).

### 2026-12-10 — Las piezas dichas se guardan también al pedir algo que el bot acababa de mostrar
- **Dónde:** `RecibirMensajeWhatsappService.alNombrarUnArticuloMostrado` (llama a `pedidos.recordarPiezasQueDijo`), puerto `PedidoPorWhatsappCasoUso.recordarPiezasQueDijo` (default vacío) y su implementación en `PedidoPorWhatsappService` (reusa `recordarPiezasDichas`). **2.º arreglo (QA seguía fallando con el 1.º ya desplegado):** `PedidoPorWhatsappService.alRecibirCodigoDeBarras`, rama de la elección pendiente (`i >= 0`, por nombre y no por número): llama a `recordarPiezasQueDijo(clienteId, texto)`.
- **Causa:** «quiero 1 carro de niño» tras una lista mostrada se resuelve por código de barras (`alRecibirCodigoDeBarras`), sin pasar por `alBuscarArticuloPorNombre`, que era el único que guardaba `piezasDichas`. El 1 se usaba en el «¿Es este?» pero nunca se guardaba; por eso el «el 3» posterior no lo encontraba. Las funciones de `BusquedaDeArticulos` estaban bien (`ancla("carro niño")="carro"`, solo LANCHA CARROS coincide). **Causa real del 2.º intento (reproducida con el servicio completo y dobles en memoria):** la lista numerada que arma el SISTEMA (`paginaParaVer`/`otrosArticulos`) deja una `eleccionPendiente`; con ella, el mensaje lo resuelve la rama de la elección de `alRecibirCodigoDeBarras` (primer gancho del receptor, antes de `alNombrarUnArticuloMostrado`), que elige por nombre y usa el 1 del texto pero nunca lo guardaba; el primer arreglo quedaba sin ejecutarse en ese camino (`piezasDichas` = null desde el paso 2). Ningún «no» borraba nada.
- **Debe comprobar:**
  - Lista numerada → «quiero 1 carro de niño» → «¿Es este? LANCHA CARROS 1 × $500» → «no» → «no» → «el 3» → «¿Es este? HOT WHEELS AZUL 1 × $60 = $60»; «sí» agrega 1 sin preguntar cuántas.
  - Después de agregar (o vaciar, o 30 min sin hablar) `piezasDichas` queda limpio.
  - «quiero 1 muñeca» y luego «el 3» de una lista de carros: NO usa el 1.
  - «quiero carros de niño» (sin cantidad) → «el 3»: sigue preguntando cuántas piezas.
  - Pedir «quiero 0 de…» o con precio («a $10»): no guarda piezas.
  - Con la lista numerada del SISTEMA a la vista (elección pendiente), no solo con la de la IA: «quiero 1 carro de niño» → «no» → «no» → «el 3» → «1 × $60 = $60»; «quiero 2 carro de niño» → «el 3» → «2 × $60 = $120»; «el 2» (por número) tras la lista no guarda piezas y «el 3» después sigue sin cantidad.

### 2026-12-11 — «Mándame la foto» solo usa el último mensaje del bot
- **Dónde:** `PedidoPorWhatsappService.articulosParaFoto` (rama «único artículo que ya vio»; ahora revisa solo el último texto del bot) y logs `FOTO elegida por…` en cada rama.
- **Causa:** tomaba el único artículo de todo el historial reciente, aunque se hubiera visto hace rato (cliente con historial + «Hola» + «mándame la foto» → foto de MOTO CAJA).
- **Debe comprobar:**
  - Historial viejo con 1 artículo + «Hola» + «mándame la foto» → «¿De cuál artículo quieres la foto?» (sin foto).
  - Último mensaje del bot con 1 solo artículo → «mándame la foto» → foto de ese.
  - Último mensaje con 2+ artículos (lista) → pregunta de cuál.
  - Con «¿Es este?» pendiente → foto del pendiente; con código o nombre ya mostrado escrito → foto de ese.
  - Sin mensajes del bot (lista vacía) → pregunta de cuál, sin error.

### 2026-12-11 — Mismo artículo pendiente + «pásame/mándame X» pide confirmar (programado; probado en QA 2026-12-11)
- **Dónde:** `PedidoPorWhatsappService` (rama de la confirmación pendiente, antes del conteo de reintentos; guardián `MISMO_ARTICULO_CON_VERBO`) y `TextosDePedido.quieresQueAgregue`. No cambia ningún contrato del front.
- **Pendiente:** `mvn -q compile` no se pudo correr (no hay Maven en esta máquina); compilar antes de subir.
- **Decisión del dueño:** con «¿Es este?» de un artículo pendiente y un mensaje que pide ese mismo artículo con verbo («pásame la bolsa guess»), el bot pregunta si quiere agregarlo, sin tomarlo como «sí».
- **Debe comprobar:** «¿Es este?» Guess → «pásame la bolsa guess» → «¿Quieres que agregue *BOLSA GUESS* a tu pedido? Responde *sí* o *no* 😊» (no cuenta como intento fallido: repetirlo 3 veces no suelta la confirmación); «sí» sigue al flujo normal («¿Cuántas piezas quieres?»; NO agrega 1 directo); «no» → el texto de siempre de «no» («¿qué otro te gustaría?», `entoncesCual`; el doc decía «Va, no la agregué», no se cambió); NO se activa con «mándame la foto», con un código de barras escrito, ni con otro artículo; con una pregunta de precio («pásame el precio de la bolsa guess») NO pregunta si la agrega: contesta la IA el precio y la confirmación sigue viva (fix 2026-12-11, sin probar en QA) (sigue `PIDIO_OTRO_CON_CONFIRMACION`); con otro artículo distinto sigue como hoy («Va, X no la agregué» + lo pedido); no gasta tokens.

### ⏳ 2026-12-11 — Nota para mañana (2026-12-12)
Correr en QA las pruebas de «mándame la foto» (solo último mensaje del bot) ya subidas por el dueño; detalle y guiones en `docs/095…` sección «PENDIENTE PARA MAÑANA». Aún sin probar.

### 2026-12-11 — «Pásame/mándame X» con otro artículo esperando: huecos que no tenían entrada (commits `5e836e9c`, `7ef25ad9`, `9f0651d0`)
- **Dónde:**
  - `PedidoPorWhatsappService.nombraOtroArticuloConColor` (nuevo) y su uso en la rama «Sí quiero esa bolsa guess azul» de la confirmación.
  - Excepción de `esPreguntaLibre` con `pideConVerbo` de otro artículo (rama de la confirmación pendiente).
  - `pideOtroArticulo` ahora incluye `LecturaDeCompra.pideConVerbo` y suelta la confirmación con el aviso `TextosDePedido.noAgregueElAnterior`.
  - `PedidoPorWhatsappService.alBuscarArticuloPorNombre`: `pregunta` incluye `pideConVerbo`; la regla de «explorar» (1 palabra) no aplica con verbo.
  - `RecibirMensajeWhatsappService`: las dos compuertas por nombre (`alNombrarUnArticuloMostrado` y `alBuscarArticuloPorNombre`) aceptan `pideConVerbo`.
  - `PedidoPorWhatsappService.alBuscarParaAlguien`: sugerencias sin repetir singular/plural y máximo 4.
- **Debe comprobar:**
  - **Color de otro artículo:** «¿Es este?» de la Guess → «pásame el cross body rojo» → «Va, *BOLSA GUESS* no la agregué 😊» + «¿Es este?» del CROSS BODY ROJO; NO dice «BOLSA GUESS no es rojo».
  - **Mismo artículo con color:** «¿Es este?» de la Guess → «sí quiero esa bolsa guess azul» → sigue comprobando el color de la Guess (aviso de que no tiene color anotado). No debe soltar la confirmación.
  - **`nombraOtroArticuloConColor` (unitaria):**
    - sin verbo de compra → false;
    - verbo + nombre del artículo que espera → false;
    - verbo + otro nombre + color («pásame el cross body rojo») → true;
    - verbo + solo un color («quiero en azul») → false (queda texto vacío tras quitar el color).
  - **Pregunta libre ≠ pedir otro:** con la Guess pendiente, «¿tienen termos rosas?» sigue contestándola la IA y la confirmación SIGUE viva (un «sí» agrega la Guess); «mándame la cartera varios» NO cuenta como pregunta libre.
  - **Sin nada pendiente:** «mándame la cartera varios» / «pásame la cartera varios» → lista de carteras del sistema, 0 tokens (antes la IA, 13 mil tokens y foto). «tienes bolsas» (1 palabra, sin verbo) sigue a la IA (explorar).
  - **C4-05:** «tienes bolsas» → «pásame la bolsa guess» → «¿Es este?» de la Guess del sistema, 5 de 5 con números nuevos (antes 2 de 5).
  - **Compuertas:** «ponme / tráeme / enséñame / muéstrame X» y «me mandas / me pasas X» pasan por el sistema igual que «quiero X».
  - **«Mándame la foto» no cuenta como verbo de pedido:** `pideConVerbo("mándame la foto")` = false → sigue la rama de foto.
  - **«Algo de hombre» sin repetidos:** si el catálogo tiene PANTALON y PANTALONES, solo sale uno; nunca más de 4 sugerencias; «algo para mujer» con catálogo sin tipos típicos → mensaje sin «por ejemplo».

### 2026-12-11 — Cortesías con respuesta fija (F14, paso D del plan de estabilización)
- **Dónde:** `LecturaDeCompra.esSoloCortesia` y `esSoloRisa` (nuevos), `TextosDePedido.alAgradecerOReir`, y la compuerta `SISTEMA:cortesia_fija` en `RecibirMensajeWhatsappService` (antes de `sin_sentido_fijo`). Usa la MISMA bandera `whatsapp.bot.ahorro.saludo-fijo` (apagada = todo sigue a la IA). Un primer mensaje («jaja» de alguien nuevo) entra por el saludo fijo (presentación + campaña).
- **Qué pasaba:** «gracias» tras agregar costaba 13,483 tokens y «jaja» 20,900 (y repetía la presentación); medido con el corredor de frases (`docs/CORREDOR_DE_FRASES_WHATSAPP.md`).
- **Debe comprobar:**
  - Sí son cortesía (0 tokens): «gracias», «Gracias!», «muchas gracias», «mil gracias», «ok gracias», «perfecto, gracias», «gracias por todo», «jaja», «jajaja», «jeje», «jsjs», «xd», «haha», «jaja jeje», «lol».
  - NO son cortesía (siguen su camino): «gracias, ¿y envían?», «gracias quiero bolsas», «jaja quiero una bolsa», «ok», «listo», «sí», un emoji solo, «ese», «sea», «he», «no gracias», «gracias 2 piezas», «jaja asdfgh», «es todo gracias», «gracias, es todo».
  - Con algo en el pedido: «¡De nada! 😊 ¿Quieres agregar algo más a tu pedido? Si ya es todo, dime «es todo» 💖». Sin pedido: «¡De nada! 😊 ¿En qué te puedo ayudar?…». «jaja» usa 😄 en lugar de «¡De nada!».
  - Con «¿Es este?», cantidad o lista esperando, «gracias» NO se traga la pregunta pendiente (esas compuertas contestan antes): el pendiente sigue vivo.
  - Cuenta como mensaje entendido (no suma al bloqueo anti-abuso); con la bandera apagada no cambia nada.
  - Probado en local con 38 frases (javac sobre `LecturaDeCompra`): 0 fallos. Falta probarlo en QA con el corredor (filas F14a–F14f).

### 2026-12-11 — El «no» a «¿Es este?» avisa qué no se agregó y pregunta qué otro (pedido del dueño)
- **Dónde:** `PedidoPorWhatsappService`, rama `esNegacion` de la confirmación pendiente (≈ línea 1598); usa `TextosDePedido.noAgregueElAnterior` + `entoncesCual()`.
- **Antes:** «Claro 😊 cuéntame, ¿qué otro te gustaría? Puedes decirme su nombre o su código de barras 💖». **Ahora:** «Va, *BOLSA GUESS* no la agregué 😊» + línea en blanco + el texto de antes completo (otras compuertas buscan «qué otro te gustaría» en el último mensaje del bot).
- **Debe comprobar:**
  - «quiero la bolsa guess» → «no» → «Va, *BOLSA GUESS* no la agregué 😊 … ¿qué otro te gustaría?…»; no agrega nada; 0 tokens.
  - «pásame la bolsa guess» (pregunta «¿Quieres que agregue…?») → «no» → el mismo texto.
  - Tras ese «no», «el cross body rojo» / un código de barras siguen funcionando (las compuertas que buscan `entoncesCual()` en el último mensaje del bot).
  - NO cambia: el «no» de la ronda «uno por uno» (los 3 que se le enseñaron) ni «no» sin nada pendiente: siguen con `entoncesCual()` solo.
  - Corredor de frases: filas C4-06j y Q-05 (ya con el texto nuevo).

### 2026-12-11 — Arreglo de cortesías: «hijo»/«hoja» no son risa, y la risa no se cuela al buscar un artículo (F14f)
- **Dónde:** `LecturaDeCompra.PALABRA_DE_RISA` (ahora exige la MISMA sílaba repetida: `([jh][aeiou])\\1+`), `LecturaDeCompra.esPalabraDeRisa` (nuevo) y `BusquedaDeArticulos.extraer` (ignora palabras de risa).
- **Qué pasaba (error mío del paso D, ya desplegado en QA):** «hijo», «hoja» y «hojo» solos se leían como cortesía y recibían «¡De nada!». Y «jaja quiero la bolsa guess» buscaba «jaja bolsa guess» y caía a la IA (13.5 mil tokens).
- **Debe comprobar:** «hijo», «hoja», «hojo», «hoja de papel» → NO cortesía; «jaja», «jajaja», «jajaj», «jeje», «haha», «hehe», «jiji», «jsjs», «xd», «lol» → sí. `extraer("jaja quiero la bolsa guess")` = «bolsa guess»; `extraer("quiero una hoja de papel")` = «hoja papel» (la «hoja» del artículo se conserva). En QA: «Hola» → «jaja quiero la bolsa guess» → «¿Es este?» de la BOLSA GUESS, 0 tokens (fila F14f del corredor); «Hola» → «hijo» no responde «De nada» (fila F14g).
- Probado en local con javac (15 palabras + 4 extracciones); falta QA tras subir.

### 2026-12-11 — Tramo del pedido: lo que salió de las conversaciones completas en QA (solo hallazgos; aún sin cambio de código)
- **Dónde:** `ControlDeAbusoWhatsappAdapter.limiteExcedido` / `RecibirMensajeWhatsappService` (≈ línea 450, `limite_del_dia`), `PedidoPorWhatsappService` (resumen: «qué quieres cambiar»), `TextosDePedido` (correo, privacidad, resumen). Detalle y conversaciones: `docs/095_PRUEBAS_2026-12-10_BOT_WHATSAPP.md`, sección «Conversaciones completas del pedido».
- **Debe comprobar (cuando se arreglen):**
  - Una compra normal de ≈ 30 mensajes llega a crear el pedido y después «cuánto debo?» / «dónde está mi pedido» / «cancela mi pedido» **reciben respuesta** (no «Por ahora ya no puedo seguir atendiéndote»), y el tope diario sigue frenando a quien solo manda spam.
  - El segundo «sí» seguido tras confirmar (C4-12) NO crea otro pedido (ya ✅ en QA: pedido #241, un solo pedido).
  - «no, quiero cambiar otra cosa» en el resumen lo atiende el sistema (0 tokens), no la IA; y el «sí» siguiente no repite el resumen sin confirmar.
  - «no tengo correo» / «no» a la privacidad ofrecen una salida (escribir *persona* o seguir sin correo, según decida el dueño) y no repiten la pregunta sin fin.
  - Tokens por conversación completa (saludo → pedido creado): meta 0 tokens (conversación A medida: 0; la B con un error del cliente: 21,007 por un solo mensaje).

### 2026-12-11 — Tope de mensajes: 20 sin venta y 40 con venta en curso (pedido del dueño)
- **Dónde:** `ControlDeAbusoWhatsappPort.limiteExcedido(clave, conVentaEnCurso)` / `limiteDiario(clave)` / `tuvoVentaEnCurso(clave)`, `ControlDeAbusoWhatsappAdapter` (variable `whatsapp.bot.max-mensajes-con-venta`, 40, en dev/qa/docker), la compuerta del tope en `RecibirMensajeWhatsappService` y `limiteDelDia`, y `AvisoAdministradorCorreoAdapter.clienteLlegoAlLimiteDelDia(…, conVentaEnCurso)`. Texto en `README.md` (R11).
- **Qué pasaba:** con algo en el carrito el bot no tenía tope (se podía platicar sin fin y gastar IA); y al crear o cancelar el pedido el tope de 20 se aplicaba de golpe, así que quien acababa de comprar no podía preguntar «cuánto debo?» (visto en QA, conversaciones A y B del 2026-12-11).
- **Debe comprobar:**
  - Sin venta: el mensaje 21 recibe «Por ahora ya no puedo seguir atendiéndote…», la conversación queda marcada «límite del día» y llega UN correo (sin la línea de compra).
  - Con venta en curso (carrito, resumen, datos): sigue contestando pasados los 20, hasta el 40; el mensaje 41 se detiene, un solo aviso al cliente, y el correo trae «Venía en medio de una compra».
  - Quien ya tuvo venta en la ventana de 12 h conserva el tope de 40 después de crear o cancelar el pedido: «cuánto debo?» / «dónde está mi pedido» a los 25–30 mensajes reciben respuesta.
  - Un número que llega a 25 mensajes SIN tener nunca venta queda cortado (spam o juego).
  - Pasadas 12 h desde su primer mensaje el contador y el tope alto se reinician.
  - Si `max-mensajes-con-venta` se configura menor que `max-mensajes-por-dia`, se respeta el normal.
  - Probado en local con una prueba desechable de la lógica del adaptador (no está en el repo): 20/21 sin venta, 40/41 con venta, venta terminada con 25 mensajes sigue, 25 sin venta corta, tope mal configurado. Falta QA con el simulador tras subir (los contadores viven en memoria: un redeploy los reinicia).
- **Resultado en QA (2026-12-11):** ✅ 20 sin venta (…513: corta en el 21) y ✅ 40 con venta (…512: pedido #242 y postventa hasta pasar el 40). Queda por comprobar el correo con «Venía en medio de una compra» (no se ve desde el simulador) y que un redeploy reinicia los contadores.
- **Aparte, hallazgo de postventa (sin arreglar):** tras crear el pedido, «cuánto debo?» y «cuándo me lo entregan» caen a la IA (≈21 mil tokens) y «dónde está mi pedido» responde con el carrito en vez del estado del pedido. **Debe comprobar cuando se arregle:** esas tres frases tras crear un pedido las contesta el sistema (0 tokens) con el estado real del pedido (número, total, forma de pago, entrega a coordinar), sin datos de otros clientes.

### 2026-12-11 — Preguntas por un pedido ya hecho: texto cordial fijo y aviso al administrador (pedido del dueño)
- **Dónde:** `LecturaDeCompra.preguntaPorUnPedidoYaHecho` (nuevo), `PedidoPorWhatsappService.preguntaPorUnPedidoYaHecho` (decide si de verdad hay pedido hecho: apartados abiertos o el último pedido, y NO va armando una compra), la compuerta `SISTEMA:pregunta_de_pedido_hecho` y `avisarQueUnAdministradorVeSuPedido` en `RecibirMensajeWhatsappService` (justo después de «pidió una persona»), `PoliticaDeRespuestaWhatsapp.suPedidoLoVeUnAdministrador` / `…FueraDeHorario`, motivo nuevo `MotivoDeEscalada.PREGUNTO_POR_SU_PEDIDO` y su texto en `TextoDeAtencion`.
- **Qué pasaba:** tras crear un pedido, «cuánto debo?» y «cuándo me lo entregan» caían a la IA (≈ 21 mil tokens) y contestaban cosas que el bot no sabe; «dónde está mi pedido» respondía con el carrito. El bot no sabe nada de pedidos hechos.
- **Debe comprobar:**
  - Con un pedido hecho (ej. #242) y sin compra en curso: «cuánto debo?», «ya pagué», «dónde está mi pedido», «cuándo me lo entregan», «quiero cancelar mi pedido», «pedido 242», «mi apartado» → «Con gusto 😊 Sobre tu pedido, en un momento un administrador se comunica contigo por aquí 💖 Mientras tanto, si necesitas otra cosa, aquí estoy.»; traza `SISTEMA:pregunta_de_pedido_hecho`; 0 tokens; conversación marcada «Preguntó por su pedido…» y correo al administrador (uno mientras siga marcada).
  - Repetida («cuánto debo?» otra vez): «Ya le avisé al administrador sobre tu pedido 💖…» (no repite el texto largo ni manda otro correo).
  - Fuera de horario de atención: el texto con el horario («Ahorita no hay una persona disponible… ya le avisé al administrador y se comunica contigo por aquí en cuanto pueda»).
  - El bot NO se pausa: después, «tienes bolsas?» se contesta normal.
  - NO avisa: con compra en curso (carrito, datos, resumen) sus preguntas siguen su camino; «quiero hacer otro pedido», «cómo hago un pedido», «cuánto cuesta», «cuánto falta para la campaña»; ni quien nunca ha hecho un pedido («cuánto debo?» sin pedido sigue como antes).
  - Probado en local con 22 frases que sí y 20 que no avisan (javac, prueba desechable): 0 fallos. Falta QA tras subir.

### 2026-12-11 — Salidas para «no tengo correo» y «no» al aviso de privacidad (hallazgo 3 de las conversaciones completas)
- **Dónde:** `PreguntasDeDatos.responder` (dos ramas nuevas antes de `aplicar`, patrones `NO_TIENE_CORREO` y `NO_ACEPTA_LA_PRIVACIDAD`), `TextosDePedido.sinCorreoQueHacer`, `noAceptaLaPrivacidad` y la línea nueva en `datosNoEntendi(CORREO)`.
- **Qué pasaba:** «no tengo correo», «no tengo» o «no» a la privacidad repetían la misma pregunta sin fin, sin salida. Los dos datos son obligatorios para crear el pedido (`ValidadorDeSolicitud`), así que no se pueden saltar: se explica y se ofrece una persona.
- **Debe comprobar:**
  - En el paso del correo: «no tengo correo», «no tengo», «No tengo correo electrónico», «sin correo», «no uso email», «ninguno», «no sé cuál es mi correo» → «Sin problema 😊 El correo es necesario para mandarte el ticket de tu pedido. Puedes escribir el de un familiar o amigo, o dime *quiero hablar con una persona* y un administrador te ayuda a terminar tu pedido 💖». La pregunta del correo sigue esperando (0 tokens).
  - Un correo mal escrito («ana@») sigue diciendo «Ese correo no parece válido…» y ahora añade «Si no tienes correo, dime *quiero hablar con una persona*…». Un correo válido sigue su camino («¿está bien?»).
  - En el paso de la privacidad: «no», «no acepto», «no quiero», «no estoy de acuerdo», «no gracias» → «Entiendo 😊 Sin aceptar el aviso de privacidad no puedo crear tu pedido. Si cambias de opinión responde *sí*, o dime *quiero hablar con una persona*…». «sí» / «acepto» siguen aceptando.
  - Después de esa salida, escribir «quiero hablar con una persona» sí pasa a un administrador (aviso y pausa de siempre) y la compra queda guardada.
  - Probado en local con la máquina de datos real (prueba desechable): 8 frases de «sin correo», 6 de «no acepto», y las que siguen igual: 0 fallos en lo que cambió. Falta QA tras subir.
- **Pendiente, lo prueba el dueño a mano (2026-12-11):** que el correo y el aviso en pantalla lleguen al administrador (pedir una persona, preguntar por un pedido hecho, llegar al tope de mensajes), y el texto de fuera de horario. El simulador no los muestra.

### 2026-12-11 — Tres arreglos del tramo del pedido: «no, quiero cambiar otra cosa», «es todo» con piezas pendientes y la etiqueta «A nombre de» (hallazgos 2, 4 y 5)
- **Dónde:** `PreguntasDeDatos.esNegativa` (nuevo patrón `QUIERE_CAMBIAR_ALGO`), `TextosDePedido.sinAgregarEsTodo` y `TextosDePedido.resumen` (README R35 actualizado).
- **Qué pasaba:** (2) «no, quiero cambiar otra cosa» al resumen tenía 5 palabras y `esNegativa` solo aceptaba «no» de hasta 4: caía a la IA (21,007 tokens) y el siguiente «sí» repetía el resumen. (4) «es todo» con un artículo esperando sus piezas lo soltaba diciendo solo «dejo X sin agregar». (5) el resumen decía «Contacto: Juan Pérez López» (el nombre) y luego «Teléfono», que se confundía.
- **Debe comprobar:**
  - (2) Con el resumen esperando: «no, quiero cambiar otra cosa», «no, quiero cambiar algo», «no, me equivoqué en un dato» → «Sin problema 😊 ¿Qué quieres cambiar?…» (0 tokens, traza `SISTEMA:pedido`), el resumen sigue vivo y un «sí» posterior lo confirma. NO cuentan: «no sé cuánto cuesta el envío a Tejupilco» (sigue su camino), «sí, pero quiero cambiar el correo» (cambia el correo), «quiero cambiar otra cosa» sin «no».
  - (4) Con «¿Cuántas piezas quieres?» esperando y otro artículo ya en el carrito, «es todo» → «Va, dejo *X* sin agregar porque no me dijiste cuántas piezas 😊 Si lo quieres, pídemelo otra vez y dime cuántas.» + el carrito; el artículo NO queda en el carrito.
  - (5) El resumen dice «*A nombre de:* Juan Pérez López» (ya no «Contacto:»), seguido de «Teléfono» y «Correo». Lo demás del resumen igual.
  - Probado en local (javac, prueba desechable de `esNegativa`: 9 casos que sí, 6 que no). Falta QA tras subir; lo prueba el dueño desde cero.

### 2026-12-11 — «Sí, pero en azul» / «pero en rojo» después de agregar lo contesta el sistema (F9)
- **Dónde:** `LecturaDeCompra.pideOtroColor` y su patrón `PIDE_OTRO_COLOR` (nuevos; `preguntaPorElColor` los revisa primero), y más palabras de relleno en `PALABRAS_DE_LA_PREGUNTA` («si», «pero», «mejor», «quiero», «por favor»…) para que no se tomen por el nombre del artículo. Usa la compuerta que ya existía: `PedidoPorWhatsappService.alPreguntarElColor`.
- **Qué pasaba (medido en QA, …550):** con 2 × BOLSA GUESS en el carrito, «sí, pero en azul» (13,814 tokens) la IA contestó «tengo la bolsa Guess en color negro…» y «pero en rojo» (13,245) **inventó** «Llevas 2 bolsas Guess en rojo». Ninguna comprobó el color real.
- **Debe comprobar:**
  - Con un solo artículo en el carrito (BOLSA GUESS), «sí, pero en azul», «pero en rojo», «mejor en negro», «en azul», «la quiero en azul», «que sea en rojo por favor» → el sistema comprueba el color del artículo (0 tokens, traza `SISTEMA:pedido`): si no es de ese color dice «No tengo anotado que BOLSA GUESS sea azul…», que sigue en su carrito y muestra los que sí son de ese color; si sí lo es, «Sí, BOLSA GUESS es … Ya la llevas en tu carrito (2)». Nunca afirma un color que el artículo no tiene.
  - NO cambia: «quiero la bolsa guess en azul», «mándame la bolsa guess en azul» y «tienes bolsas en azul?» (llevan nombre o pregunta si hay: siguen su camino de siempre), «quiero 2», «mejor 3», «pero en 3», «sí».
  - Con 2 o más artículos en el carrito y sin nombrar cuál, el sistema no adivina: sigue lo de siempre (hoy la IA). Por mejorar: preguntar «¿de cuál de tus artículos?».
  - Con un «¿Es este?» o una lista esperando no cambia (esas compuertas contestan antes).
  - Probado en local (javac, prueba desechable): 12 frases que sí, 11 que no, y que el nombre en «sí, pero en azul» queda vacío y en «¿la bolsa guess es azul?» sigue siendo «bolsa guess». Falta QA tras subir.
- **Sigue abierto de F9:** «mejor cámbialo a 3» (cambiar la cantidad de lo ya agregado) la IA lo toma por una pregunta («¿Te gustaría que anotara 3?»), gasta ≈ 13 mil tokens y no cambia nada. Hace falta una compuerta propia de «cambia a N».


## 2026-12-11 · Anular un pago (abono) con motivo

**Qué se hizo:** `AbonoServiceImpl.anularAbono` / `obtenerAbonosAnulados`, `PUT /v1/abonos/pago/{abonoId}/anular`, `GET /v1/abonos/{pedidoId}/anulados`, tabla `abono_pedido_anulado`, columna `abono_pedido.pago_ref` (el pago al grupo la comparte en `UnirPedidosService.abonar`). `migration_abono_anulado.sql`.

**Comprobado a mano en base desechable (MariaDB 10.11 + back completo), no como test automático.**

**Debe comprobar:**
- Ir pagando $400 con 3 abonos de $100, entregado → anular uno con motivo → `total_pagado=200`, estado FIADO, saldo 200, sigue entregado; el abono sale de `GET /{pedidoId}` y aparece en `/anulados` con su motivo.
- Motivo `null`, `"   "` → 400 «Escribe el motivo…»; 201 caracteres → 400; anular el mismo pago dos veces → 400 «Pago no encontrado».
- Apartado $100 liquidado y entregado → anular → estado APARTADO, `total_pagado=0`, `entregado=false`, la venta borrada.
- Ir pagando $200 liquidado y entregado → anular → FIADO, `total_pagado=0`, **sigue** `entregado=true`.
- Grupo de 2 pedidos de $200, pagos al grupo de $150 y $100 (el 2.º queda partido 50/50 entre los dos pedidos) → anular una parte del 2.º → se anulan **las dos** partes y el grupo debe $300.
- Pago al grupo anterior a la migración (sin `pago_ref`) → solo se anula esa fila.
- Pedido cancelado → 400; pedido NORMAL (contado) → 400.
- Sin la acción `anular-abono` → 403 en el PUT.
- Liquidar otra vez tras anular → se vuelve a crear la venta (una sola; no queda doble).
- Después de anular, Mis pedidos muestra el saldo nuevo (el listado se refresca).
- Corte de caja / reportes que suman `abono_pedido`: no cuentan el pago anulado.

**Tests existentes que quedaron viejos:** `UnirPedidosServiceTest.abonar` (y los de «Reparto») verifican `AbonoPedidoPort.abonar(...)` con 5 argumentos; ahora el servicio llama la versión de 6 (con `pagoRef`), así que esos `verify` fallan al correrse aunque compilan. No se arreglaron (regla del dueño).

- **Actualización 2026-12-11 (color):** probado en QA el caso con un solo artículo (✅, ver `095`). Se encontró y corrigió en local que con una LISTA a la vista (p. ej. los azules) «pero en rojo» se leía como nombre de artículo y respondía «No encontré «pero rojo»» (`PedidoPorWhatsappService.otroArticuloPorNombre` y la guarda de `alPreguntarElColor`). **Debe comprobar:** con la lista de azules a la vista, «pero en rojo» → «No tengo anotado que BOLSA GUESS sea rojo…» + los que sí son rojos (filas CL-01 y CL-02 del corredor); un nombre real con lista a la vista («camioneta friccion») sigue buscándose como artículo.

### 2026-12-11 — «Mejor cámbialo a 3»: cambiar las piezas de lo que ya está en el carrito (F9)
- **Dónde:** `LecturaDeCompra.cambiaLaCantidad` y su record `CambioDeCantidad` (nuevos), `PedidoPorWhatsappService.alCambiarLaCantidad` (+ método por omisión en `PedidoPorWhatsappCasoUso`), la compuerta en `RecibirMensajeWhatsappService` (justo antes de la del color) y los textos `TextosDePedido.cantidadCambiada`, `yaLlevasEsasPiezas`, `cambioASinPiezas` y `deCualCambiarLasPiezas`.
- **Qué pasaba (QA, …550):** con 2 × BOLSA GUESS en el carrito, «mejor cámbialo a 3» lo tomaba la IA como una pregunta («¿Te gustaría que anotara 3 bolsas Guess?»), gastaba ≈ 13 mil tokens y no cambiaba nada.
- **Debe comprobar** (filas CN-01 a CN-08 del corredor):
  - Con 1 artículo en el carrito: «mejor cámbialo a 2», «cámbialo a 2», «mejor 2», «mejor que sean 2», «déjalo en 2», «ponle 2», «cambia la cantidad a 2», «cambia la bolsa guess a 2» → «Listo, cambié *BOLSA GUESS* a 2 piezas 💖 Llevas: … ¿Quieres algo más?…» (0 tokens); el carrito queda con el NUEVO TOTAL (no suma: de 1 pasa a 2, no a 3), el resumen anterior se descarta.
  - Más de las que hay: «mejor cámbialo a 9» → «De BOLSA GUESS solo tengo N piezas…» (misma respuesta de stock de siempre) y NO cambia el carrito. Más del tope (mil) igual.
  - «Cámbialo a 0» → «Si ya no quieres *X*, dime «quita X»…» (no la quita en silencio). El mismo total que ya lleva → «Ya llevas 1 × *X*…».
  - Con 2 o más artículos y sin nombrar cuál → «¿De cuál de tus artículos quieres dejar N piezas? Dime su nombre» con la lista; nombrando uno («cambia la bolsa guess a 2») cambia solo ese.
  - NO se activa: «quiero 3», «3», «quiero 3 bolsas guess», «ponme 3 bolsas guess» (siguen su camino de siempre), «mejor en azul» (color), «cambia el lugar / el correo / el teléfono / la forma de pago / el nombre» (datos), «cambia el lugar a 5», y con algo pendiente (lista, «¿Es este?», «¿cuántas piezas?», resumen o datos esperando) las compuertas de esas preguntas contestan primero.
  - Sin nada en el carrito: no hace nada (sigue lo de siempre).
  - Probado en local (javac, prueba desechable de la lectura: 15 frases que sí y 16 que no, 0 fallos). La compuerta del servicio no se probó sin QA; falta subir.


## 2026-12-12 · Correcciones de seguridad y de cliente tras las pruebas de sesión de cliente

**Qué se hizo y dónde:**
- `ClienteControllerImpl.save` (y `update`, que lo usa): si quien guarda no es administrador y su cuenta todavía no tiene cliente, el `id` del cuerpo se ignora (antes podía pisar el cliente de otra persona). Nuevo `avisoSiHayTextoMuyLargo`: nombres y partes de la dirección hasta 100 letras, referencias hasta 255.
- `MensajesParaUsuario.legible`: el aviso de «texto demasiado largo» dice el nombre que ve el cliente («Nombre», «Apellido paterno»…).
- `ChatAdminController.historialUsuario` (`GET /v1/chat/historial/{sesionId}`): una conversación de alguien con cuenta solo la lee esa cuenta o el administrador.
- `PedidoServiceImpl.savePedido`: pedido sin cliente (`cliente.id` 0) → aviso de completar datos.
- `SecurityConfig`: `/v1/escaner/canal/**` pide la pantalla `escaner-celular` (migración `migration_pantalla_escaner_celular.sql`).

**Debe comprobar:**
- Cliente sin cliente propio manda `POST /v1/clientes/save` con su `usuario.id` y el `id` de otro cliente → se crea un cliente NUEVO para él; el otro cliente queda igual.
- Cliente con cliente propio manda el `id` de otro → se guarda en el suyo (como ya pasaba).
- Cliente manda `usuario.id` de otra cuenta → 403 «No puedes modificar datos de otro usuario» (ya pasaba).
- Administrador manda el `id` de cualquier cliente → lo edita (no cambia).
- Nombre de 101 letras → 400 «El campo «Nombre» admite hasta 100 letras.»; 100 letras → se guarda. Igual con segundo nombre, apellidos, calle, colonia y municipio; referencias de 256 → 400 «…«Referencias» admite hasta 255 letras.»
- Error de columna demasiado larga que llegue a la base (otro campo) con columna `apeido_paterno` → «…(Apellido paterno)…»; columna sin nombre conocido → se ve con espacios como antes.
- `GET /v1/chat/historial/{sesionId}` de una sesión con `usuario_id` = A: sin sesión → 403; con la cuenta B → 403 «No autorizado»; con la cuenta A → 200; con admin → 200. Sesión anónima (sin `usuario_id`) → 200 para quien tenga el id; sesión que no existe → 403.
- `POST /v1/pedidos/savePedido` con `cliente.id` 0 o sin cliente → 400 «Debes completar tus datos…» (no un error técnico).
- `/v1/escaner/canal/**` con un cliente sin la pantalla → 403; con admin → 200; con un rol al que se le marque «Escáner del celular» en Gestión de roles (y vuelva a entrar) → 200. `/v1/escaner/**` fuera de `canal` sigue público. `POST /v1/escaner/canal/fotos` sigue solo admin.

**Front (`producto_venta_online`, rama `correcciones-clientes-2026-12-12`), debe comprobar:**
- Sin sesión, abrir el carrito con artículos → se queda en el carrito (antes mandaba al login); «Generar pedido» → aviso «Para poder generar un pedido es necesario registrarse».
- Armar el carrito sin sesión y entrar → el carrito sigue. Armar con la cuenta A, que la sesión muera sin cerrar, entrar con B → el carrito se vacía.
- Con sesión, el carrito pide los precios de grupo (al recargar la página, en cuanto vuelve la sesión).
- `/escaner-celular` y `/escaner-qr` con un cliente → lo manda a la tienda; con admin → abre.
- `/clientes/agregar` con un cliente → a la tienda; con admin → abre. `/clientes` → «Mis datos». `/usuarios` sin sesión → registro; con sesión → tienda (antes en blanco).
- «Mis datos»: no deja escribir más de 100 letras en nombres, calle, colonia y municipio, ni más de 255 en referencias.
- Armador de ramos: −5, 0 o 2.5 → «Escribe una cantidad de flores mayor a 0, sin decimales.»; más que el total de los colores → «Por ahora solo hay N flores de esta especie…»; al editar un ramo vendido no se revisa el total.
- «Mis pedidos» de un cliente: mientras carga dice «Cargando tus pedidos…»; buscar un número que no es suyo → «No encontramos ese pedido entre los tuyos»; la ayuda de «Pendiente» dice el texto para cliente; el admin sigue viendo el suyo.

## 2026-12-15 · Agregar artículo: stock negativo y artículo repetido (pruebas 2.3.3 y 2.3.4 de QA)

**Qué se hizo y dónde:**
- Dominio `articulo`: R5 (`ArticuloDeAlta.pideStockNegativo`) y R6 (`IdentidadDeArticulo`, `ArticuloDeAlta.identidad`). Reglas en `hexagonal/articulo/README.md`.
- `VarianteServiceImpl.guardarConImagenes`: nuevos `rechazarStockNegativo` y `rechazarArticulosRepetidos`, antes del reparto de stock.
- `ProductosServiceImpl`: al editar un producto con el código de barras de otro, el mensaje dice de cuál (`mensajeCodigoDeBarrasDeOtroProducto`).

**Debe comprobar (dominio, sin Spring):**
- `ArticuloDeAlta` con stock −1 → `pideStockNegativo()` true; con 0 y con 5 → false.
- `new IdentidadDeArticulo("M","Azul ","QA  MARCA",null,"","")` es igual a `new IdentidadDeArticulo("m","AZUL","qa marca","",null,null)`.
- Distinta en un solo dato (talla, color, marca, presentación, contenido o descripción) → no son iguales.
- `identidad(...)` de un artículo nuevo con marca vacía toma la marca del producto; uno que ya existe (con `id`) no la toma.
- `paraMostrar()` con color AZUL, talla M y marca QA MARCA → «AZUL · M · QA MARCA»; sin ningún dato → «sin talla ni color».

**Debe comprobar (servicio):**
- Alta con stock −1 → 400 «El stock del artículo no puede ser negativo. Escribe 0 o un número mayor.» y no se guarda nada (ni el ajuste de stock del producto).
- Lote de 3 donde solo uno trae −1 → 400 y no se guarda ninguno.
- Edición de un artículo a stock −1 → el mismo 400.
- Alta con stock 0 → se guarda (artículo agotado).
- Producto con «AZUL · M · QA MARCA» habilitado; alta de otro igual (aunque venga en minúsculas o con espacios de más) → 409 «Ya existe el artículo «AZUL · M · QA MARCA» en «NOMBRE»…».
- Alta igual pero con marca vacía, y el producto tiene marca QA MARCA → 409 (hereda la marca y queda igual).
- El mismo artículo existe pero deshabilitado → el alta se guarda.
- Mismo color y talla pero otra descripción → se guarda.
- Dos tallas iguales en el mismo guardado → 409 «Vienen dos artículos … iguales…» y no se guarda ninguno.
- Editar solo el stock de un artículo que ya estaba repetido de antes → se guarda.
- Editar un artículo y cambiarle el color al de otro hermano habilitado con los demás datos iguales → 409.
- Otro producto que ya tiene ese mismo artículo → no cuenta (la regla es por producto).
- Editar un producto y ponerle el código de barras de otro → 409 «El código de barras X ya es del producto «NOMBRE». Escribe otro código o deja el que tenía.»

## 2026-12-15 · Grupos de precio: la promoción no puede ser más cara que el precio normal

Se encontró en QA (prueba 2.6.2 del menú admin): se guardó un grupo con promoción de $100 sobre un producto de $95.
Vive en `AdministrarGruposService.exigirPromocionesNoMasCarasQueElPrecioNormal` (crear y actualizar),
`MiembroDeGrupo.promocionMayorQueSuPrecioNormal()` y `GruposDePrecioJpaAdapter.productoDelCatalogo`.

Debe comprobar:
- Crear grupo con un producto de $95 y promoción $100 → 400 «El precio de promoción de «…» ($100.00) no puede ser mayor que su precio normal ($95.00).»; no se guarda nada.
- Lo mismo al **actualizar** un grupo que ya existe → 400 con el mismo mensaje; el grupo queda como estaba.
- Promoción **igual** al precio normal ($95 y $95) → se guarda (el producto suma piezas sin rebaja).
- Promoción menor ($80 sobre $95) → se guarda.
- Producto sin precio de venta capturado → no se revisa y se guarda.
- `GET /v1/grupos-precio-cantidad` trae `precioNormal` en cada producto (o `null` si no tiene).
- Un grupo viejo con promoción mayor que el precio normal (se bajó el precio después) **se sigue listando** sin error.
- Front: con la promoción arriba del precio normal, «Guardar grupo» queda apagado y sale el aviso junto al producto.
## 2026-12-15 · Categorías: nombre vacío y texto de dato repetido (pruebas 2.5 de QA)

**Qué se hizo y dónde:**
- `PalabraClaveServiceImpl.save` llama a `rechazarCategoriaSinNombre` antes de guardar (alta y edición, porque el update genérico pasa por `save`).
- `MensajesParaUsuario.traducir`: el aviso genérico de dato repetido pasa de «… ya está registrado. Escribe uno diferente.» a «… ya existe. Escribe un valor diferente.» (quedaba «Esa categoría … ya está registrado»).

**Debe comprobar:**
- Alta de categoría con nombre `""`, `"   "` o `null` → 400 «Escribe el nombre de la categoría. No puede quedar vacía ni con solo espacios.» y no se guarda nada.
- Editar una categoría y dejarle el nombre en `"   "` → el mismo 400, y conserva su nombre.
- Alta con «  qa categoria  » → se guarda como «QA CATEGORIA».
- Alta de «bolsa» cuando ya existe BOLSA → 409 «Esa categoría «BOLSA» ya existe. Escribe un valor diferente.»
- `traducir` con una tabla que no está en `TABLAS` → «Ese dato … ya existe. Escribe un valor diferente.»
- **Quitar categoría (`PalabraClaveServiceImpl.delete`, antes no borraba nada):** categoría sin uso → desaparece de `/v1/palabras-clave/getAll` y de `buscar`.
- Categoría puesta en 2 productos y 3 artículos → se borra, y esos productos y artículos quedan con `palabraClave = null` (no se borran ni se deshabilitan).
- Borrar un id que no existe → `ExceptionDataNotFound` «Esa categoría ya no existe.» (el controlador responde 500 «Error al eliminar el registro»).
- Después de borrar, el filtro de categorías de la tienda (`filtrosDisponiblesPublico`) ya no la trae (se limpia la caché).

## 2026-12-15 · Buscadores: validar en el back lo que se escribe (pruebas 2.2 de QA)

**Qué se hizo y dónde:**
- Dominio nuevo `hexagonal/busqueda`: `TextoDeBusqueda.de(texto)` (reglas en su `README.md`) y `BusquedaNoValidaException` (responde 400 con el mensaje).
- `ProductosControllerImpl.buscarNombreOrCodigoBarra` y `filtrarProductosAdmin` revisan el texto con `TextoDeBusqueda`. `filtrarProductosAdmin` además limita `size` a 1..200 y `page` a 1 o más.
- `ProductosServiceImpl.filtrarProductosAdmin` escapa `%` y `_` con `escaparComodinesDeLike` (antes solo lo hacía la búsqueda pública).

**Debe comprobar:**
- `TextoDeBusqueda.de(null)`, `de("")` y `de("   ")` → `estaVacio()` true, `valorONulo()` null.
- `de("  bolsa  ")` → `valor()` = «bolsa».
- 100 caracteres → pasa; 101 → `BusquedaNoValidaException` «La búsqueda no puede pasar de 100 caracteres.»
- `"bol\tsa"` o un salto de línea en medio → «La búsqueda tiene caracteres no permitidos. Escribe solo el nombre o el código.»
- Texto con una etiqueta de imagen o de código, `</b`, `<!--` o `javascript:` (mayúsculas o minúsculas) → «La búsqueda no puede llevar código. Escribe solo el nombre o el código.»
- `"D'ANGELO"`, `"5 < 6"` y `"50%"` → pasan (comillas y un `<` suelto no son código).
- `paraLike()` de `"50%_x"` → `50\%\_x`.
- `GET /v1/productos/buscarNombreOrCodigoBarra?nombre=<101 letras>` → 400 con el mensaje; con una etiqueta → 400.
- `GET /v1/productos/admin/filtrar?nombreOCodigo=%` → solo productos que tienen `%` en el nombre o código (antes traía todos).
- `GET /v1/productos/admin/filtrar?size=5000&page=0` → responde con 200 renglones como máximo y la página 1.

## 2026-12-15 · Detalle de producto: precio, marca y permisos propios (pruebas 2.2 de QA)

**Qué se hizo y dónde:**
- `ProductoResumen` (respuesta de `GET /v1/productos/findById/{id}`): el campo `getPrecioVenta` pasa a `precioVenta` (el JSON salía como «getPrecioVenta» y el Detalle mostraba el precio vacío). Campos nuevos: `marca`, `contenido`, `habilitado`.
- `IProductosRepository.findProductoConImagenes`: `LEFT JOIN` al código de barras (antes un producto sin código no se encontraba) y trae los campos nuevos.
- `ProductosServiceImpl.getResumen`: id que no existe → `ExceptionDataNotFound` «Ese producto no existe.» (404). Antes `Optional.of(null)` daba 500.
- `SecurityConfig`: `POST /v1/productos/compartir-imagenes-variantes` y `-articulos` piden la acción `productos/buscar:compartir-imagenes-articulos`; `DELETE /v1/imagenes/{productoId}/imagenes` (y `/v3/...`) pide `productos/buscar:quitar-imagenes`. Lo demás de `/v1/imagenes/**` sigue siendo solo ADMIN.
- `migration_accion_productos_detalle.sql`: acciones `ver-detalle`, `quitar-imagenes`, `compartir-imagenes-articulos`.

**Debe comprobar:**
- `findById` de un producto con precio 95, marca «NIKE» y contenido «500 ml» → JSON con `precioVenta: 95`, `marca: "NIKE"`, `contenido: "500 ml"`, `habilitado: true`, y **sin** la llave `getPrecioVenta`.
- Producto con `habilitado = '0'` → `habilitado: false`.
- Producto sin código de barras → 200 con `codigoBarras: null` (antes no se encontraba).
- Id que no existe → 404 «Ese producto no existe.»
- Perfil con `quitar-imagenes` y sin ROLE_ADMIN → `DELETE /v1/imagenes/{id}/imagenes` responde 200; sin la acción → 403.
- Perfil sin `quitar-imagenes` → `DELETE /v1/imagenes/{idImagen}` (una sola) sigue en 403 (solo ADMIN).
- Perfil con `compartir-imagenes-articulos` → `POST /v1/productos/compartir-imagenes-articulos` 200; sin ella → 403.
- La migración, corrida dos veces: 3 acciones; `ver-detalle` en ROLE_ADMIN y en todo perfil con la pantalla `productos/buscar`; un perfil que solo tiene `productos/agregar` no la recibe; las otras dos solo en ROLE_ADMIN.

## 2026-12-17 · Carga rápida: completar borrador con reglas del producto (pruebas de QA, Catálogo > Carga rápida)

**Qué se hizo y dónde:**
- `CargaImagenesServiceImpl.completarProducto` llama a `rechazarSiNoEsBorradorDeCargaRapida`, `rechazarDatosNoValidos` y, al publicar, `rechazarSiFaltaParaPublicar`. El nombre se guarda sin espacios a los lados.

**Debe comprobar:**
- Producto dado de alta por Productos (sin estado de imagen) → `completar` responde 409 «… no es un borrador de la carga rápida pendiente de publicar…» y no cambia nada.
- Borrador de la carga rápida ya publicado (`habilitado = '1'`) → 409 igual.
- Borrador con nombre `QA <script>…` → 400 «El nombre no puede llevar código. Escribe solo el nombre.»; lo mismo con la marca `<b>QA</b>`, el color `javascript:alert(1)`, el contenido y la descripción con una imagen con `onerror`.
- Código de barras con una etiqueta → 400 «El código de barras no puede llevar código…».
- Precio de compra -50, de venta -10, de descuento -1 o piezas -3 → 400 «… no puede ser negativo».
- «Guardar avance» con nombre vacío y precio 0 → 200 (se guarda a medias).
- Publicar con nombre vacío o solo espacios → 400 «Para publicar, escribe el nombre del producto.»
- Publicar con precio de venta 0 o sin precio → 400 «Para publicar, el precio de venta tiene que ser mayor a $0.»
- Publicar con venta 100 y descuento 100 o 999 → 400 «El precio con descuento tiene que ser menor al de venta ($100.00)…»; con descuento 0 o 80 → se publica.
- Publicar con nombre «Bolsa roja», venta 250, código real e imagen lista → 200 y `habilitado = '1'`.
- Un texto normal «Rojo y negro», «Niño 3-4 años» o «2 < 3» → se guarda.


## 2026-12-17 · Cargar Excel: cada fila se valida y se guarda sola (pruebas de QA, Catálogo > Cargar Excel)

**Qué se hizo y dónde:**
- `SubirDocumentosServiceImpl.procesarExcelProductos` ya no es una sola transacción: cada fila se guarda con `TransactionTemplate` (`sumarStockAlProductoExistente` o `guardarProductoNuevo`). Antes una fila mala tiraba todo el archivo con «Transaction silently rolled back because it has been marked as rollback-only».
- Antes de guardar: `stockDeLaFila` (tope `STOCK_MAXIMO_POR_FILA` = 500, sin negativos) y, para código nuevo, `rechazarFilaNuevaNoValida` (nombre obligatorio, `TextoSinCodigo` en nombre, descripción, color, marca y contenido, sin negativos, venta > 0 y descuento < venta). El código de barras pasa por `TextoSinCodigo` siempre.
- `abrirLibro`: un archivo que no es Excel responde 400 en español. Más de `FILAS_MAXIMAS_POR_ARCHIVO` (2000) filas → 400.

**Debe comprobar:**
- Excel con 3 filas: una con `<script>` en el nombre, una sin nombre y una buena («QA EXCEL VALIDO», venta 100, stock 2) → 200 con `insertados: 1`, `omitidos: 2` y dos errores «Fila 2: El nombre no puede llevar código…» y «Fila 3: falta el nombre del producto.»; la buena queda creada con 2 artículos.
- Fila nueva con color `javascript:alert(1)`, marca `<b>QA</b>` o descripción con una imagen con `onerror` → se omite con «Fila N: El color/La marca/La descripción no puede llevar código…».
- Fila nueva con precio de compra -5, piezas -1 o descuento -1 → «Fila N: … no puede ser negativo.»
- Fila nueva con venta vacía, 0 o -10 → «Fila N: el precio de venta tiene que ser mayor a $0.»
- Fila nueva con venta 100 y descuento 100 o 999 → «Fila N: el precio de descuento tiene que ser menor al de venta…»; con descuento 0 o 80 → se crea.
- Stock vacío o 0 → 1 artículo; stock -3 → «Fila N: el stock no puede ser negativo.»; stock 501 → «Fila N: el stock no puede pasar de 500…» y no crea nada; stock 500 → 500 artículos.
- Código de barras con una etiqueta → «Fila N: El código de barras no puede llevar código…».
- Código que ya existe → suma el stock al producto y crea los artículos (como antes), aunque la fila traiga el nombre vacío.
- Una fila que truena al guardar (ej. texto más largo que la columna) → «Fila N: no se pudo guardar…» y las demás filas sí se guardan.
- Archivo de texto renombrado a .xlsx → 400 «El archivo no es un Excel válido. Ábrelo en Excel y guárdalo de nuevo como .xlsx.»; archivo .pdf → 400 «Solo se aceptan archivos .xls o .xlsx.»
- Hoja con 2001 filas → 400 «El archivo tiene más de 2000 filas…» y no guarda nada.

## 2026-12-17 · Carga rápida: el borrador con código real sigue en Carga rápida

Dónde: `CargaImagenesServiceImpl.completarProducto`, `asignarCodigoBarrasDelBorrador`, `eliminarBorrador`.

Debe comprobar:
- «Guardar avance» con código real `QA123` (sin publicar) → el producto sigue en `GET /v1/carga-imagenes/borradores` con `codigoBarras = "QA123"`, y **no** sale en `productos/buscar` ni en la tienda.
- Guardar otra vez con `QA123` → 200, no cambia nada (no da «ya está en uso»).
- Guardar con `QA124` → el código cambia a `QA124` y el `QA123` se borra de `codigo_barras`.
- Guardar con un código que ya tiene otro producto → 409 «…ya lo tiene otro producto…» y el borrador conserva su código.
- Publicar (`habilitar: true`) con código real, imagen EXITOSO, nombre y precio > 0 → `habilitado = '1'`, `codigoBarrasGenerado = false`, sale de `/borradores` y entra a Productos.
- Publicar con el código todavía `BRD-…` → 409 «…todavia tiene un codigo de barras autogenerado…».
- Descartar un borrador con código real sin publicar → se borra; descartar un producto ya publicado → 409 «…ya se publicó…».
- Habilitar desde Productos un borrador con código real → sigue rechazado («es un borrador de Carga rapida…»).


## 2026-12-17 · Verificar el correo del cliente: el código sí se guarda y se manda

Dónde: `ClienteServiceImpl.enviarCodigoVerificacionCorreo` y `verificarCorreo` (ahora con `@Transactional`).

Debe comprobar:
- `POST /v1/clientes/{id}/enviar-codigo-verificacion` de un cliente con correo → 200, `clientes.codigo_verificacion` y `codigo_verificacion_expira` quedan llenos y sale el correo «Verifica tu correo — Novedades Jade». Antes: 500 «Executing an update/delete query» y no salía nada.
- `POST /v1/clientes/{id}/verificar-correo` con el código correcto → 200 y `correo_verificado = 1`.
- Con un código incorrecto → 400 «Codigo de verificacion invalido» y `correo_verificado` no cambia.
- Con el código vencido (más de 15 minutos) → 400 «…expiro, solicita uno nuevo».
- Con un correo pendiente que ya tiene otra cuenta → 409 «Ese correo ya está en uso…» y el `correo_pendiente` sí queda limpio (no se revierte).
- Con correo pendiente libre → `correo_electronico` toma el nuevo y `usuario.email` también.
- Confirmar un ramo o un pedido con el correo sin verificar → sale la ventana del código, el código llega y después de verificar el pedido se crea.

## 2026-12-17 · Dinero al cancelar: regresarlo o dejarlo a favor (R-D1)

**Qué se hizo:** al cancelar un pedido con dinero, quien cancela elige regresarlo (renglón en `salida_dinero`) o dejarlo a
favor del cliente (renglón + en `saldo_a_favor_movimiento`). El saldo se usa como forma de pago `SALDO_A_FAVOR` en los
abonos, y la transferencia del Apartado cancelado sale del saldo.

**Dónde vive:** `hexagonal/dinerodevuelto` (`DecisionDelDinero.decidir`, `PedidoACancelar.dineroDelCliente`,
`SaldoAFavor.exigirQueAlcance`, `RegistrarDineroDeCancelacionService`, `SaldoAFavorService`,
`PedidoACancelarDesdeEntidad.duenoDelSaldo`, `DineroDevueltoController`); `AbonoServiceImpl.cancelarPedido`,
`registrarAbono`, `anularAbono`, `transferirAbono`; `PedidoServiceImpl.deletePedidoById(id, motivo, destinoDinero)`.

**Debe comprobar:**
- Dominio (Java puro):
  - Apartado con $200 pagados → `dineroDelCliente` = 200. Ir pagando con $150 que **ya se llevó** la mercancía y no está pagado → 0.
  - Ir pagando PAGADO entregado → lo pagado. Contado `Entregado` de $300 → 300. Contado `Pendiente` → 0.
  - Sin dinero (0) y destino REGRESARLO → no guarda nada (`hayDinero() = false`).
  - $200, destino nulo, con dueño → DEJARLO_A_FAVOR. Destino nulo **sin** dueño → **no se anota nada** (`hayDinero() = false`, monto 200) y
    `enPalabras()` = «Los $200.00 que pagó el cliente no se anotaron…» (R4b, corregido el 2026-12-17). DEJARLO_A_FAVOR **elegido** sin dueño → excepción «…no se pueden dejar a su favor…».
  - REGRESARLO sin dueño → se permite.
  - `desdeTexto("regresarlo")` → REGRESARLO; `""` → null; `"OTRO"` → excepción «No se entiende qué hacer con el dinero…».
  - `SaldoAFavor(150).exigirQueAlcance(200)` → excepción «solo tiene $150.00 a favor»; `exigirQueAlcance(0)` → excepción.
  - `DuenoDelSaldo` con los dos ids o con ninguno → IllegalArgumentException.
- Dueño del saldo (`PedidoACancelarDesdeEntidad`): pedido con cliente sin registro → ese; sin él y cuenta `ROLE_USUARIO` → la cuenta;
  sin él y cuenta de un admin (venta de mostrador) → null.
- Cancelar Apartado de $200 con `REGRESARLO` → 1 fila en `salida_dinero` de 200 con la fecha de hoy (hora de México) y el usuario; mensaje «Se le regresaron $200.00…».
- Cancelar Apartado de $200 sin destino → +200 en `saldo_a_favor_movimiento` del cliente; respuesta `destinoDinero=DEJARLO_A_FAVOR`, `saldoAFavor=200`.
- Cancelar contado entregado de mostrador (cuenta de admin, sin datos del cliente) con `DEJARLO_A_FAVOR` → 400 y **el stock no cambia** (se revisa antes).
  Sin destino → se cancela, ninguna fila nueva, y el mensaje dice «…no se anotaron…» (R4b).
- R4b: el cancelador automático (`deletePedidoById(id, "TIMEOUT")`), el ramo del cliente y el reinicio de una prueba 🧪 (Prueba 21 P2: Ir pagando pagado
  vendido sin registrar al cliente) **se cancelan** sin error y sin filas nuevas.
- 🧪 Preparar prueba 27, dos veces: la segunda cancela FA, RE y SD de la primera (RE sin error, R4b) y deja 3 pedidos abiertos nuevos:
  FA y RE Ir pagando con $50 abonados (FA con cliente sin registro, RE con la cuenta del admin y nombre escrito), SD Apartado sin abonos.
- `DELETE /v1/pedidos/delete/{id}?destinoDinero=REGRESARLO` de un contado entregado de $300 → salida de 300 y la venta queda `Devuelta`.
- Abono con `SALDO_A_FAVOR` de $50 a otro pedido del mismo cliente con saldo 200 → renglón −50, saldo 150. De $250 → 400 «solo tiene $200.00 a favor» y no se guarda el abono.
- Anular ese abono de $50 → renglón +50 (`PAGO_ANULADO`), saldo de vuelta a 200.
- Transferir desde el Apartado cancelado con saldo → renglón −monto (`TRANSFERENCIA`, pedido de origen). Transferir otra vez → 400 «No hay saldo a favor para transferir… (se le regresó al cliente o ya se usó)».
- Transferir desde un Apartado cuyo dinero se regresó → 400.
- Apartado cancelado **antes** de esta versión (sin renglones) → al transferir se anota primero +lo pagado y luego −lo transferido; una segunda transferencia → 400.
- Sin las tablas (migración sin correr): cancelar funciona como antes y el mensaje termina con «No quedó registrado…»; pagar con saldo → 400.
- `GET /v1/dinero-devuelto/pedido/{id}`: pedido cancelado → `dineroAlCancelar = 0`; mostrador sin datos → `puedeDejarseAFavor = false`.
- `GET /v1/dinero-devuelto/salidas` con `hasta` antes de `desde` → 400; rango de más de un año → 400; sin ADMIN → 403.

## 2026-12-18 · Pagar con el saldo a favor: todo o una parte (R8 de dinerodevuelto)

**Qué se hizo:** un abono puede salir del saldo a favor completo o una parte, y el resto en efectivo o transferencia. El pago mixto son dos
renglones de `abono_pedido` con el mismo `pago_ref`.

**Dónde vive:** `hexagonal/dinerodevuelto/dominio/modelo/AbonoConSaldo` (`de`, `aCobrar`, `esMixto`); `AbonoServiceImpl.registrarAbono` y
`guardarParteDelAbono`; `AbonoRequest.montoConSaldo`, `AbonoResponse.montoConSaldo`; 🧪 prueba 28 (`PrepararPruebaService.prueba28`).

**Debe comprobar:**
- Dominio: `AbonoConSaldo.de(100, "EFECTIVO", 30)` → `delSaldo` 30, `aCobrar` 70, `esMixto` true. `de(100, "SALDO_A_FAVOR", null)` → todo del saldo,
  `hayQueCobrar` false. `de(100, "EFECTIVO", null)` → `usaSaldo` false. `de(100, "EFECTIVO", 120)` → excepción «no se pueden usar $120.00 en un abono
  de $100.00». `de(100, "EFECTIVO", -5)` → excepción. `de(0, …)` → excepción.
- Ir pagando de $150, cliente con $80 a favor, `monto 30, montoConSaldo 30` → 1 renglón `SALDO_A_FAVOR` de 30, saldo 50, pagado 30, respuesta
  `metodoPago SALDO_A_FAVOR`, `montoConSaldo 30`.
- Apartado de $150, cliente con $50 a favor, `monto 150, montoConSaldo 50, metodoPago EFECTIVO, montoDado 200` → 2 renglones con el mismo
  `pago_ref` (50 `SALDO_A_FAVOR` sin `monto_dado`, 100 `EFECTIVO` con `monto_dado` 200), saldo 0, pedido PAGADO, venta creada como efectivo,
  respuesta `monto 150`, `montoConSaldo 50`, `cambio 100`.
- El mismo con `montoDado 90` → 400 «El monto entregado $90.00 es menor a lo que se cobra $100.00» y no se guarda nada (ni el saldo).
- Apartado de $150 con `monto 50, montoConSaldo 50` → 400 «Un Apartado se paga completo…» y el saldo no cambia.
- `montoConSaldo` mayor que el saldo del cliente → 400 «El cliente solo tiene $X a favor…».
- Pedido sin datos del cliente (cuenta del admin) con `montoConSaldo > 0` → 400 «…no tiene datos del cliente…».
- Anular uno de los dos renglones del pago mixto → se anulan los dos, renglón `PAGO_ANULADO` de 50 en el saldo, el Apartado vuelve a «Falta pagar».
- Abono al grupo (trae `pagoRef`) sin `montoConSaldo` → igual que antes, un renglón por pedido con ese `pagoRef`.
- 🧪 Preparar prueba 28: queda el pedido «Saldo» cancelado, el cliente «Prueba 28 SF» con $80 a favor (o más si se repite), IP Ir pagando de $150
  y AP Apartado de $150 del mismo cliente.

## 2026-12-18 · Cancelar sin elegir qué pasa con el dinero se quedaba sin transacción

Dónde vive: `PedidoServiceImpl.deletePedidoById(int, String)` (antes era un `default` en `IPedidoService`). Lo usan el
cancelador automático (`PedidoCancelacionScheduler`, motivo TIMEOUT), la cancelación del ramo por el cliente
(`RamoPedidoDetalleServiceImpl`) y el reinicio de las 🧪 pruebas (`EscenariosPruebaAdapter.cancelar`).

Qué pasaba: el `default` llamaba al de 3 parámetros dentro del mismo objeto, Spring no abría la transacción y
`findByIdWithLock` fallaba con «No se pudo guardar el cambio». Se encontró al preparar la 🧪 prueba 28 en QA.

Debe comprobar:
- Llamar `deletePedidoById(id, "TIMEOUT")` desde fuera de una transacción → el pedido queda `cancelado` (no lanza `TransactionRequiredException`).
- Ir pagando con $80 de un cliente sin registro, cancelado con el de 2 parámetros → `saldo_a_favor_movimiento` con +80 de tipo CANCELACION (R4).
- Venta sin datos del cliente con $50, cancelada con el de 2 parámetros → cancelado, sin salida ni saldo (R4b).
- 🧪 Preparar prueba 28 dos veces seguidas → las dos terminan bien y la segunda cancela los pedidos de la primera.

## 2026-12-18 · El detalle del pedido dice qué renglones son el mismo pago (`pagoRef`)

Dónde vive: `AbonoDetalleItem.pagoRef` y el armado de `abonos` en `PedidoServiceImpl` (detalle del pedido).

Debe comprobar:
- Pago mixto (Apartado de $150 con $130 del saldo y $20 en efectivo) → el detalle trae 2 renglones con el mismo `pagoRef`, no nulo.
- Abono normal en efectivo → `pagoRef` null.
- Abono con todo del saldo (un solo renglón `SALDO_A_FAVOR`) → `pagoRef` null.
- Abono al grupo → los renglones de este pedido traen el `pagoRef` del pago al grupo.

## 2026-12-18 · Editar un pedido de crédito ya pagado: misma venta y dinero de más (R-E1)

Dónde vive: `AbonoServiceImpl.ajustarTrasEditarArticulos`, `rehacerLineasDeLaVenta`, `ajustarEstadoALosAbonos` (lo pagado = abonos − dinero de
más sacado), `resolverDineroDeMas` y `revisarQueNoQuedePagadoNegativo`; dominio `hexagonal/dinerodevuelto` (`PedidoConDineroDeMas`,
`DineroDeMasService`, `DecisionDelDinero.decidir(pedidoId, monto, dueno, elegido)`); `POST /v1/dinero-devuelto/pedido/{id}/dinero-de-mas`.

Debe comprobar:
- Ir pagando de $500 pagado el 2026-12-10 (venta id V, fecha 10), se le quita un artículo de $100 → la venta sigue siendo V, con fecha 10, total 400,
  ganancia recalculada y sus líneas con `fecha_venta` 10; el pedido sigue PAGADO con `totalPagado` 500.
- Mismo pedido, `GET /v1/dinero-devuelto/pedido/{id}` → `dineroDeMas` 100.
- `POST …/dinero-de-mas?destinoDinero=REGRESARLO` → `salida_dinero` de 100 con motivo `DINERO_DE_MAS` y fecha de hoy; `totalPagado` 400; sigue PAGADO;
  `dineroDeMas` 0; el mensaje dice «Se le regresaron $100.00…».
- Lo mismo sin `destinoDinero` (cliente sin registro con dueño) → movimiento `DINERO_DE_MAS` +100 en `saldo_a_favor_movimiento`; `saldoAFavor` sube 100.
- Pedido sin datos del cliente, sin `destinoDinero` → 400 «…solo se le pueden regresar» y no se guarda nada; con `DEJARLO_A_FAVOR` → 400 «…no se pueden
  dejar a su favor».
- Pedido sin dinero de más → 400 «…no le sobra dinero». Pedido de contado o cancelado → 400 igual.
- Llamarlo dos veces seguidas → la segunda da 400 (ya no sobra), no se anota dos veces.
- Pagado con $500 en abonos y $100 ya regresados (total 400): se le cambia un artículo por uno $50 más caro (total 450) → lo pagado es 400, así que
  vuelve a Ir pagando, se borra la venta y debe $50.
- Pagado que se cambia por algo más caro (sin dinero de más antes) → vuelve a Apartado / Ir pagando y se borra la venta (como antes).
- Apartado sin pagar al que se le baja el total por debajo de lo abonado → queda PAGADO con venta de hoy y `dineroDeMas` > 0.
- Anular un abono de $300 de un pedido con abonos 300 + 200 y $250 ya sacados como dinero de más → 400 «…quedaría pagado en menos de cero»; anular el de 200 → pasa.
- Cancelar el pedido después de regresar $100 de dinero de más → `dineroAlCancelar` = 400 (lo pagado neto), no 500.
- Transferir desde un Apartado cancelado al que antes se le regresó dinero de más (salida `DINERO_DE_MAS`) → sí deja transferir (`hayDelPedido` solo
  cuenta las salidas `CANCELACION`).
- Las líneas viejas de la venta ya no existen y su liga a un viaje (`venta_detalle_lote`) se fue con ellas; las nuevas quedan ligadas otra vez.
- Permisos: `POST …/dinero-de-mas` con solo `cambiar-articulo` → 200; con solo `abonar` → 403.

- 🧪 Preparar prueba 29 → dos Ir pagando de 2 piezas pagados (FA con cliente sin registro, RE con nombre escrito), con su venta y sus líneas con fecha de hace
  3 días. `fecharVentaDelPedido` con un pedido que tiene un producto que no es de prueba → error y no cambia nada.


## 2026-12-18 — Revisión de ventas: «Lo pagado no coincide con los abonos» resta el dinero de más (R-E1)

Dónde: `HallazgosJdbcAdapter` (consulta `ABONOS_NO_CUADRAN`, su respaldo en `consultasSinTablasNuevas`, `buscar`, `correr`, `abonosQueNoCuadran`).

Debe comprobar:
- Ir pagando con abonos $300, editado a $150 y los $150 dejados a favor (`saldo_a_favor_movimiento` tipo `DINERO_DE_MAS`) y `total_pagado` 150 → no sale en la revisión.
- Lo mismo con los $150 regresados (`salida_dinero` motivo `DINERO_DE_MAS`) → no sale.
- Abonos $300, $150 regresados y `total_pagado` 300 → sale con la frase «…sus abonos suman $300.00 y se le quitaron $150.00 que le sobraron al editarlo (deberían quedar $150.00).»
- Una `salida_dinero` con motivo `CANCELACION` del mismo pedido no se resta.
- Sin las tablas `salida_dinero` y `saldo_a_favor_movimiento` (base sin la migración #29) → usa la consulta de respaldo y sigue avisando como antes, sin «No se pudo revisar».
- Un tipo sin respaldo al que le falta una tabla sigue dando `RevisionNoDisponible`.


## 2026-12-18 — Reportes: el dinero cuenta el día que entra (R-A1)

Dónde: `hexagonal/dineroporfecha` (`ConsultarDineroPorFechaService.delPeriodo`, `MovimientosDeDineroJdbcAdapter.entradas` y `salidas`);
`ReporteVentasServiceImpl.reporteDiario`, `reporteMensual` y `diasDelMes`; `DashboardServiceImpl.resumen`; `GastosServiceImpl.reporte`;
`GraficasJdbcAdapter.ventasPorFormaDePago`, `entradasPorFormaDePago`, `ventasPorMes` y `conElDineroQueEntro`.

Debe comprobar:
- Ir pagando de $500 (ganancia $200) con abonos $300 el 10/11 y $200 el 05/12 (se liquida el 05/12) → reporte del 10/11: `totalVenta` 300,
  ganancia 0, ventas 0; del 05/12: `totalVenta` 200, ganancia 200, ventas 1. Mensual de noviembre: 300 y el día 10 aparece en `porDia`.
- Venta directa de contado de $100 con tarjeta → cuenta $100 el día de la venta, con su comisión en «por forma de pago».
- Abono de $50 pagado con saldo a favor → no suma; pago mixto $30 saldo + $20 efectivo → suma solo $20 en Efectivo.
- Ir pagando cancelado con $300 en abonos y «Regresarlo» el 12/12 → los $300 cuentan en sus días y el 12/12 `salidasDeDinero` 300,
  `dineroNeto` = entradas − 300. Con «Dejarlo a favor» → los $300 cuentan y no hay salida.
- Ir pagando cancelado antes de R-D1 (sin `salida_dinero` ni `saldo_a_favor_movimiento` de `CANCELACION`) → sus abonos no cuentan.
- Venta de contado «Devuelta» cuyo pedido tiene salida `CANCELACION` → la venta cuenta el día que se vendió y la salida resta el día que se
  regresó; sin ese registro → no cuenta (como antes).
- Ir pagando viejo con venta y sin ningún abono en `abono_pedido` → su venta cuenta el día de la venta.
- Dinero de más regresado al editar (salida `DINERO_DE_MAS`) → resta el día que salió.
- Dashboard: `ventasHoy` = entradas de hoy; `gananciaMes` sigue saliendo de las ventas.
- Gráfica por mes: un mes con solo abonos sale con `ventas` > 0 y `numeroVentas` 0.
- Base sin las tablas `salida_dinero` y `saldo_a_favor_movimiento` → sin error: salidas vacías y los cancelados no cuentan.
- `delPeriodo` con desde después de hasta → `DineroPorFechaException`; el reporte de gastos con fechas al revés no truena (usa el criterio viejo).
- Tests viejos: `GraficasJdbcAdapterTest` y los otros H2 construyen `new GraficasJdbcAdapter(jdbc)` → siguen con el criterio viejo (sin el puerto).

- Prueba 30 (`PrepararPruebaService.prueba30`, `PedidosPruebaVentaAdapter.abonarEnElDia`): crea el IP con $50 abonados hace 2 días y $50
  ayer, y el RG con $60 ayer; los abonos quedan con esas `fecha_pago` y el total pagado del IP es $100 de $150.
- Abono con «Fecha de pago» de otro día en 💳 Dar abono → el dinero cuenta en ese día, no en el día en que se capturó.
- Tests viejos: el doble de `PedidosPruebaPort` en `GenerarDatosPruebaServiceTest` no tiene `abonarEnElDia` → ese test ya no compila.

## 2026-12-18 · Devolver artículos de un pedido ya cobrado (R-G2, dominio `hexagonal/devolucion`)

Dónde: `PedidoADevolver.revisar`, `NotaDeDevolucion.de`, `DevolverArticulosService.devolver`, `PedidoParaDevolverJpaAdapter`,
`DineroSobranteEnDevolucionAdapter`, `PiezasDanadasJdbcAdapter`, `DevolucionController`; `PedidoConDineroDeMas.dineroDeMas` (contado
«Entregado»); `DineroDeMasService.resolver(…, porQue)`; `AbonoServiceImpl.rehacerVentaDelPedido`, `rehacerLineasDeLaVenta` (conserva el
costo) y `lineasDeVentaDe` (copia la promoción); `MovimientosDeDineroJdbcAdapter`
(regla D6); `ReporteVentasServiceImpl` (`perdidaPorDanados`); `PrepararPruebaService.prueba31`.

Debe comprobar:
- Contado «Entregado» de 3 piezas a $150 (costo $60), cliente sin registro: devolver 1 buena y 1 dañada sin elegir → total $150, stock del
  artículo y del producto +1, `pieza_danada` con cantidad 1, costo 60, pérdida 60 y la fecha de hoy; sobran $300 a favor del cliente,
  `totalPagado` del pedido queda en $150 (si era 0, como en un contado confirmado o cobrado con tarjeta, se queda en 0); la venta conserva su id y su fecha con 1 pieza, total $150 y costo 60.
- El mismo con «REGRESARLO» → `salida_dinero` de $300 motivo `DINERO_DE_MAS` con fecha de hoy.
- Contado vendido sin registrar al cliente y sin elegir → 400 «…solo se le pueden regresar…» y nada cambia (ni stock ni pedido).
- Ir pagando «PAGADO» de 2 piezas ($300): devolver 1 buena con «REGRESARLO» → sigue «PAGADO», total $150, `totalPagado` 150, misma venta.
- Grupo de precio 3 × $100 (normal $120), contado de 3 ($300): devolver 1 → las 2 que se quedan pasan a $120, total $240, sobran $60.
- Línea de promoción sola o una promoción a medias → 400 «…la promoción se devuelve completa…»; la promoción completa → se acepta.
- Devolver todas las piezas → 400 «…para eso cancélalo»; 0 piezas → 400; 4 de una línea de 3 → 400 «De «X» solo hay 3…»; negativas → 400.
- Pedido «Pendiente», Apartado sin liquidar o cancelado → 400; pedido que no existe → 400 «Pedido no encontrado».
- Nota con `<script>` o de 201 letras → 400; nota vacía → se guarda null.
- Sin la tabla `pieza_danada`: con dañadas → 400 «Falta correr la migración…»; solo buenas → se hace.
- Reporte diario de hoy → `perdidaPorDanados` 60; mensual → suma del mes y el día en `porDia` aunque no haya ventas ese día.
- R-A1: contado de $300 vendido el día 10, devuelto el 18 con $100 regresados → el día 10 sigue en $300 de entrada, el 18 sale $100 en
  salidas; con «a favor» → el 10 sigue en $300 y no hay salida. Sin las tablas de dinero devuelto, el 10 cuenta el total de la venta.
- Editar (R-E1) un crédito pagado cuyo producto cambió de costo después de la venta → la venta conserva el costo de cuando se vendió.
- Permiso: sin la acción `devolver-articulos` → 403; `/v1/devoluciones/otra-cosa` → 403.
- Prueba 31: crea CO (contado de 3, cobrado y entregado, cliente sin registro) e IP (Ir pagando de 2 liquidado, nombre escrito).
- Tests viejos: los dobles de `DineroDeMasCasoUso` e `IAbonoService` en los tests no implementan los métodos nuevos → ya no compilan;
  `MovimientosDeDineroJdbcAdapterTest` (si existe con H2) puede necesitar las tablas `salida_dinero` y `saldo_a_favor_movimiento`.


## 2026-12-19 · Comisión de terminal: efectivo y transferencia no restan, tarjeta resta tarifa más el IVA de la tarifa

Pedido del dueño («Sí, arréglalo»): en QA una venta de $450 en efectivo restaba $87.75 de ganancia (19.5 %), porque la fila de
efectivo del catálogo tenía tarifa de terminal y la comisión se calculaba como precio × (tarifa + IVA).

Dónde: `hexagonal/comisionterminal/dominio/modelo/ComisionDeTerminal` (`formaDePagoSinTerminal`, `porcentajeDelPrecio`, `pesosDe`);
`ComisionDelCatalogoDePagos.porcentajeDe` y `PESOS_DE_LA_VENTA_SQL`; `VentaServiceImpl.saveVentaDetalle`;
`PedidoServiceImpl` (confirmar contado); `PedidoCobroAdapter.crearVenta` (cobro con Mercado Pago);
`AbonoServiceImpl.rehacerLineasDeLaVenta` (editar R-E1 y devolver R-G2), `crearVentaDesdePedido`, `lineasDeVentaDe`;
`GraficasJdbcAdapter.ventasPorFormaDePago` y `MovimientosDeDineroJdbcAdapter` (columna `comision`); calculadora:
`ComisionTerminal.totalPct` y `ComisionesTerminalJpaAdapter.listar`.

Debe comprobar:
- `porcentajeDelPrecio("Efectivo", 3.5, 16)` → 0; `" EFECTIVO "` → 0; `"Transferencia"` y `"Trasferencia"` → 0; `null` como forma → se
  trata como tarjeta.
- `porcentajeDelPrecio("Tarjeta credito", 3.5, 16)` → 4.06; tarifa 3.5 con IVA `null` → 3.5; tarifa `null` o 0 → 0.
- `pesosDe(450, 4.06)` → 18.27.
- Venta directa en efectivo de $450 con costo $180 y fila de efectivo con tarifa → ganancia 270 (antes 182.25).
- Venta directa con tarjeta a 1 pago (3.5 % + 16 % de IVA) de $450 con costo $180 → comisión 18.27, ganancia 251.73 (antes 182.25).
- Confirmar un pedido de contado (`PedidoServiceImpl`) por transferencia → ganancia sin comisión; con tarjeta → la misma de arriba.
- Cobro con Mercado Pago de un contado (`PedidoCobroAdapter`) → ganancia con 4.06 % de comisión, no 19.5 %.
- Ir pagando o Apartado liquidado, aunque el último abono sea con tarjeta → la venta nace sin comisión.
- Devolver 1 de 3 piezas de un contado cobrado con tarjeta → la venta rehecha sigue restando la comisión (4.06 % de lo que queda); de un
  contado en efectivo → sin comisión, aunque la venta vieja la tuviera (se corrige al rehacerla).
- Editar (R-E1) un crédito pagado → sigue sin comisión.
- Reporte de formas de pago y de dinero por fecha: efectivo y transferencia con `comision` 0; tarjeta de $1000 a 3.5 % + 16 % → 40.60.
- Calculadora `GET /mis-productos/v1/calculos-precio/comisiones` → ya no trae filas de efectivo ni transferencia; `totalPct` de
  3.5 + 16 → 4.06.
- Ventas ya guardadas no cambian su `ganancia_total` (no hay migración); solo las nuevas y las que se rehacen.

Tests existentes que quedaron viejos: ninguno conocido (`VentaDirectaConTarjetaPendienteTest` y `VentaDirectaCampanaTest` arman tarifas
pero no comparan la ganancia; no se corrieron).

## 2026-12-20 · Prueba 32: un Apartado con precio de campaña para probar el aviso al pasarlo a Ir pagando (R-C1)

**Qué:** botón «Preparar prueba 32» en Caché. Crea un Apartado de 2 piezas por la venta directa y le pone precio de campaña (60 % del
precio, redondeado) con su marca, sin prender ninguna campaña. El aviso con montos vive en el front (`aviso-ir-pagando-campana.ts`).
**Dónde:** `PrepararPruebaService.prueba32`; `EscenariosPruebaAdapter.precioDeCampanaEnPedido` y `exigirPedidoDePrueba`
(ahora también la usa `fecharVentaDelPedido`); `EscenarioDePrueba.P32`.

**Debe comprobar:**
- Prueba 32 con un artículo de $250 → pedido APARTADO de 2 piezas con líneas a $150, subtotal $300, `total_pedido` $300 y una marca
  de origen CAMPANA por línea con $250.
- El detalle del pedido trae `tieneJuguetesConPrecioDeCampana` true y cada línea `precioNormal` 250 y `conPrecioDeCampana` true.
- `precioDeCampanaEnPedido` sobre un pedido con alguna línea que no es de marca «Prueba QA» → `IllegalStateException` y no cambia nada.
- `fecharVentaDelPedido` sigue igual: pedido real → `IllegalStateException` «…no se le cambia la fecha a su venta».
- Cambiar el pedido a Ir pagando (`PUT /v1/pedidos/{id}/tipo` con FIADO) → líneas a $250, total $500, marcas borradas, nota en
  observaciones; volver a pedir el detalle → ya sin `conPrecioDeCampana`.
- Reiniciar la prueba 32 → cancela el Apartado anterior y crea uno nuevo.

## 2026-12-20 · Corte de caja: un contado ya cobrado no sale «por cobrar» (R7)

**Qué:** el cobro de un pedido desde Mis pedidos (💵 Cobrar) y el de tarjeta crean la venta pero dejan `total_pagado` en 0; el corte
restaba `total − total_pagado` y ese pedido salía debiendo todo (visto en QA: #278, Entregado, «$150 de $150»). Ahora, en el corte, un
pedido que no es Apartado ni Ir pagando y está en estado `Entregado` cuenta como pagado completo. No cambia datos ni el JSON.
**Dónde:** `cortecaja/dominio/modelo/LoPagadoDelPedido.segun`; lo usa `PedidosAbiertosJpaAdapter.aDominio`.

**Debe comprobar:**
- `segun(null, "Entregado", 150, 0)` → 150; `segun("CONTADO", "entregado", 150, 0)` → 150 (sin importar mayúsculas).
- `segun(null, "Entregado", 230, 230)` → 230 (el de venta directa ya traía lo cobrado).
- `segun("FIADO", "Entregado", 300, 50)` → 50 y `segun("APARTADO", "Entregado", 300, 0)` → 0 (créditos: cuentan sus abonos).
- `segun(null, "Pendiente", 150, 0)` → 0 (contado sin cobrar debe todo); `segun(null, null, 150, null)` → 0.
- `segun(null, "Entregado", 150, 200)` → 200 (no baja lo guardado si es mayor).
- Corte de caja con un pedido cobrado desde 💵 Cobrar → «Por cobrar» $0 y su zona suma el total en «Cobrado»; con el filtro
  «por cobrar» ya no aparece.

## 2026-12-24 · Filtro de admin: marcar «Código generado» y «Código real» trae los dos

**Qué:** con las dos casillas marcadas el front no mandaba `codigoGenerado` y el back, sin ese parámetro, escondía los códigos
generados (BRD-): salían solo los reales. Nuevo parámetro opcional `todosLosCodigos`; con `true` el filtro de código no aplica.
**Dónde:** `ProductosControllerImpl.filtrarProductosAdmin` → `ProductosServiceImpl.filtrarProductosAdmin` →
`IProductosRepository.buscarProductosAdminOrdenado`; `VarianteController.filtrarVariantesAdmin` →
`VarianteServiceImpl.filtrarVariantesAdmin` → `IVarianteRepository.buscarVariantesAdmin` (query y countQuery).

**Debe comprobar:**
- `todosLosCodigos=true` → salen productos con código BRD- (o `codigoBarrasGenerado` true) y con código real; el total cuenta los dos.
- `todosLosCodigos=true&codigoGenerado=true` → igual que solo `todosLosCodigos=true` (se ignora `codigoGenerado`).
- Sin `todosLosCodigos`: `codigoGenerado=true` → solo BRD-; `codigoGenerado=false` o sin mandar → solo reales (como antes).
- Lo mismo en `/v1/variantes/admin/filtrar`, combinado con talla/color/precio.
- Caché: pedir sin `todosLosCodigos` y luego con `true` (mismos demás filtros) → resultados distintos (la llave lleva el nuevo campo).
- `buscarProductosAdmin` (sin `todosLosCodigos`) y el buscador de `VarianteServiceImpl` (línea ~140) siguen escondiendo los BRD-.

## 2026-12-25 · Dar de baja a un cliente sin borrar nada (nombre oculto como «Cliente dado de baja»)

**Qué:** `clientes.activo` + `clientes.fecha_baja` (migración #31). `PUT /v1/clientes/{id}/baja` y `/{id}/reactivar`
(pantallaEscribir de `clientes/buscar`). Con `activo=false` los getters de nombre de `Cliente` regresan
`Cliente.NOMBRE_DADO_DE_BAJA` y apellidos vacíos; el nombre real sigue en la base (`get*Real()`, sin JSON).
**Dónde:** `Cliente`, `ClienteServiceImpl.darDeBaja/reactivar/buscarClientes`, `ClienteControllerImpl` (save rechaza
clientes dados de baja), `IClienteRepository.buscarPorNombre(activos)` y promociones, `IPedidoRepository`,
`TarjetasDePedidoLector`, `GraficasJdbcAdapter` (nombre con `IF(c.activo = 0, ...)`), `RestockNotificacionService`,
`VarianteServiceImpl` (~930), `PedidoServiceImpl` (~1581).

**Debe comprobar:**
- Baja: `activo=0`, `fecha_baja` llena, `usuario.enabled=false`; la fila del cliente, sus ventas, pedidos y rifas siguen ahí.
- Baja de la propia cuenta del admin conectado → error, nada cambia.
- `/buscar` (default) no trae al dado de baja; `/buscar?activos=false` solo trae dados de baja, con el nombre real.
- JSON de venta/pedido/rifa con ese cliente: `nombrePersona = "Cliente dado de baja"`, apellidos `""`.
- Tarjetas de Mis pedidos, saldos pendientes y mejores clientes (gráficas): «Cliente dado de baja». La versión de
  la lista de pedidos sube al dar de baja (no se ve el nombre viejo por caché).
- Guardar (`/save`) un cliente dado de baja → 400; guardar cualquier entidad con nombre «Cliente dado de baja» por
  merge (p. ej. Rifa) → se rechaza y no pisa el nombre real.
- Promociones, aviso de stock y seguimiento de pedido no le llegan al dado de baja.
- Reactivar: `activo=1`, `fecha_baja` NULL, `usuario.enabled=true`; el nombre vuelve a verse en todo.

## API keys y correos enviados (2026-12-29)

`hexagonal/apikey`, `hexagonal/correoenviado`. Comprobado a mano en local; falta escribir los tests.

**Debe comprobar**

- `AlcanceDeApiKey`: solo lectura deja `GET`/`HEAD`; niega `POST/PUT/DELETE`, `GET /v1/imagenes/cache/limpiar`,
  `/v1/imagenes/v3/cache/imagen/limpiar`, `/v1/pagos-tarjeta/1` y `/v1/mp/estado/x`; con `CONTESTAR_WHATSAPP` deja solo
  `POST /v1/whatsapp/conversaciones/{id}/responder` y no `/plantilla`.
- Ninguna clave entra a `/v1/api-keys/**` ni `/v1/auth/**` (también con diagonal al final o `%61pi-keys`), ni cambia
  `/v1/usuarios`, `/v1/roles`, `/v1/menu`, `/v1/submenu`.
- `VigenciaPedida`: 90 días si no se dice; vence a las 23:59:59; dar 30 días a una vigente suma a su fecha, a una vencida
  o sin vencimiento cuenta desde hoy; fecha de hoy o de ayer → 400.
- `ApiKey`: editar, dar tiempo, cambiar o revocar una revocada → 409; `POR_VENCER` con 7 días o menos.
- `ValidarApiKeyService`: inventada, vencida, revocada o creador deshabilitado o sin `ROLE_ADMIN` → mismo 401; la
  petición 61 en un minuto → 429; último uso a lo más una vez por minuto.
- `IdentidadDeApiKey`: permisos solo del perfil (sin `usuario_submenu`); el `Usuario` del creador no cambia en la base;
  al micro de imágenes viaja un JWT, nunca la clave.
- `HistorialDeCorreosService`: si falla guardar, el correo sale igual y no se deshace la transacción de quien llamó.
- `FiltroDeCorreos`: `buscar` de 2 letras → 400; `desde` mayor que `hasta` → 400; `tamano` máximo 50.
- `RolesController.delete`: perfil con clave sin revocar → 409 con el nombre de la clave.
