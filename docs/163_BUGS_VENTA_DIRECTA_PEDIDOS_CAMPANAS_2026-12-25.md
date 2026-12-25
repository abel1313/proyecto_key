# Bugs de Venta directa, Pedidos y Campañas (2026-12-25)

Pedido del dueño: *"necesito que me documentes todo esto, que encontraste que pasa cual es el bug y como podemos corregirlo y nada mas"*.

- **Solo es documentación:** no se ha corregido nada.
- **Cómo se revisó:** leyendo el código de producción del 2026-12-25 (back y front). Ningún bug se ha reproducido todavía en la app.
- **Comprobado** = se leyó el código dos veces y coincide. **Por confirmar** = salió en la revisión, pero falta la segunda comprobación o depende de los datos o del momento.
- El historial disponible empieza el 2026-11-05; lo anterior se sacó de los documentos.

Rutas cortas: `service/` es `src/main/java/com/ventas/key/mis/productos/service/` y `hexagonal/` es `src/main/java/com/ventas/key/hexagonal/` (back, este repo). Los archivos `.ts` y `.html` son del front (`producto_venta_online/src/app/`).

---

## Resumen

| # | Bug | Menú | Gravedad | Estado |
|---|---|---|---|---|
| B1 | Ir pagando que pasa a contado: la caja junta todo en un día | Pedidos | Alta | Comprobado |
| B2 | Ese mismo pedido se puede cobrar otra vez | Pedidos | Alta | Comprobado |
| B3 | Contado se cobra completo aunque den menos dinero | Venta directa | Alta | Comprobado |
| B4 | La última pieza se puede vender dos veces | Venta directa y tienda | Alta | Comprobado |
| B5 | Abonos con centavos se rechazan o no quedan pagados | Pedidos | Alta | Comprobado |
| B6 | «Cobrar» falla con un cliente sin registro | Pedidos | Alta | Comprobado |
| B7 | El cliente solo ve 10 pedidos | Pedidos | Alta | Comprobado |
| B8 | Se pierde el saldo a favor al pasar de contado a Apartado o Ir pagando | Pedidos | Alta | Comprobado |
| B9 | El enganche puede ser mayor al total | Venta directa | Media | Comprobado |
| B10 | El billete del enganche no se guarda | Venta directa | Media | Comprobado |
| B11 | Dos cobros a la vez se pueden pisar | Pedidos | Media | Falta el candado: comprobado. Que ocurra: por confirmar |
| B12 | Un contado regresado a «Falta pagar» se cancela al día siguiente | Pedidos | Media | Comprobado |
| B13 | Contado entregado que pasa a Apartado sigue «Entregado» | Pedidos | Media | Comprobado |
| B14 | La tarjeta del pedido dice «Pagado» aunque el cobro falle | Pedidos | Media | Comprobado |
| B15 | La venta cobrada desde Mis pedidos no guarda al cliente sin registro | Pedidos | Media | Comprobado |
| B16 | Apartado con campaña: la pantalla muestra otro total | Venta directa y Campañas | Alta | Comprobado |
| B17 | Precio por cantidad con campaña: se cobra más de lo que se guarda | Venta directa y Campañas | Alta | Comprobado |
| B18 | Al pasar a Ir pagando sube el precio sin aviso | Venta directa y Campañas | Media | Comprobado |
| B19 | El código enviado desde un pedido no se liga al cliente registrado | Campañas | Media | Comprobado |
| B20 | Desaparece «🎁 Enviar código de campaña» | Campañas | Media | Comprobado |
| B21 | El límite de 15 códigos también cuenta al elegir clientes | Campañas | Media | Comprobado |
| B22 | Un perfil con solo Campañas no puede cargar los juguetes | Campañas | Media | Comprobado |
| B23 | Los buscadores de Venta directa fallan | Venta directa | Media | Comprobado |
| B24 | Tarjeta en Venta directa: ventas duplicadas o pagadas sin dinero | Venta directa | Alta si se usa | Comprobado en parte |

Los bugs menores (B25 a B36) están al final.

---

## 1. Dinero y caja

**Regla del dueño:** solo cuenta lo que de verdad entró. Si el pedido es de $1,600 y dieron $700, debe decir $700.

Con un pedido abierto **sí se cumple** en Reportes, Dashboard, gráficas por forma de pago y por mes, Corte de caja y la meta de Campañas. Falla en B1, B2 y B3.

### B1. Ir pagando (o Apartado) que pasa a contado: la caja junta todo en un día
- **Qué pasa:** al usar «🔁 Cambiar forma de cobro» → «Normal (contado)», los abonos dejan de contar en su día y se cuenta el total del pedido el día en que se liquidó.
- **Ejemplo:** pedido de $1,600. El lunes dan $700 y el viernes $900, y ese día se pasa a contado.
  - Hoy: lunes $0, viernes $1,600.
  - Debe decir: lunes $700, viernes $900.
- **Por qué:** `hexagonal/dineroporfecha/.../MovimientosDeDineroJdbcAdapter` solo cuenta abonos si el pedido **hoy** es `APARTADO` o `FIADO`. Al volverse `NORMAL`, usa el total de la venta.
- **Origen:** la corrección del 2026-12-18 (regla R-A1, cada abono cuenta el día que entra) no consideró este cambio.
- **Cómo corregirlo:** decidir por los abonos y no por el tipo de pedido. Si el pedido tiene abonos, cuentan sus abonos y no su venta.
- **Cuidado:** «Pasar a Falta pagar» y pasar otra vez a Ir pagando dejan lo pagado en $0 sin quitar los abonos anteriores. Hay que impedirlo o anular esos abonos en el mismo cambio; si no, un cobro nuevo no contaría.

### B2. Ese mismo pedido se puede cobrar otra vez
- **Qué pasa:** ya liquidado y pasado a contado, sale como «Falta pagar» con «Cobrar» activo.
- **Ejemplo:** el pedido de $1,600 de B1. Al darle «Cobrar» se crea otra venta de $1,600 que nadie pagó.
- **Por qué:** queda con tipo `NORMAL` y estado `PAGADO`. Las pantallas solo dan por pagado un contado con estado `Entregado` (`mis-pedidos.component.ts`, `detalle-pedido.component.ts`), y `PedidoServiceImpl.updatePedido` no rechaza `PAGADO`.
- **Cómo corregirlo:**
  1. En `PedidoServiceImpl.cambiarTipo`, dejar el estado `Entregado` cuando pasa a contado ya liquidado. Si el cliente se lo llevó o no se conserva aparte.
  2. En `updatePedido`, rechazar un pedido que ya esté pagado o que ya tenga venta.
  3. Buscar en la base los pedidos `NORMAL` + `PAGADO` y los que tengan dos ventas.

### B3. Contado se cobra completo aunque den menos dinero
- **Qué pasa:** en Venta directa, si «💵 Monto recibido» es menor al total, solo sale un aviso.
- **Ejemplo:** total $200, monto recibido $50 → «💰 Cobrar» → queda pagada y la caja cuenta $200.
- **Por qué:** `puedeCobrar` (`venta-directa.component.ts`) no revisa ese monto y `VentaServiceImpl` lo guarda sin validarlo. En los abonos el back sí lo rechaza.
- **Cómo corregirlo:** botón apagado con el aviso y la sugerencia de usar Ir pagando, y el mismo rechazo en el back. Si el campo se deja vacío, sigue igual que hoy, porque es opcional.

---

## 2. Pedidos

### B5. Abonos con centavos se rechazan o no quedan pagados
- **Ejemplos:**
  - Total $299.90, pagado $100, se abona $199.90 → «El monto $199.90 excede el saldo pendiente de $199.90».
  - Total $99.90, se abona $33.30 y luego $66.60 → queda «Falta pagar» con saldo $0.00 y sin venta.
- **Por qué:** `AbonoServiceImpl.registrarAbono` compara números con decimales sin tolerancia. Con pesos enteros no pasa.
- **Cómo corregirlo:** comparar en centavos, o con tolerancia de $0.005 como ya hacen el abono al grupo y el corte de caja. Después, buscar pedidos abiertos con saldo de $0.00.

### B6. «Cobrar» falla con un cliente sin registro
- **Qué pasa:** sale «No se encontró el usuario», o la venta queda a nombre de la cuenta de otra persona que tenga el mismo número.
- **Cuándo:** en un contado sin cobrar de un cliente sin registro; por ejemplo, después de «↩️ Pasar a Falta pagar».
- **Por qué:** la tarjeta manda el número del cliente **sin registro** (`TarjetasDePedidoLector`) y `updatePedido` lo busca entre los clientes **con cuenta**.
- **Origen:** el error salió en QA el 2026-12-20 (prueba 33), pero solo se arreglaron los datos de prueba, no el cobro.
- **Cómo corregirlo:** registrar la venta con el usuario que está cobrando, tomado de su sesión. Aplica también al cobro de pedidos unidos (`ConfirmarPedidoAdapter`).

### B7. El cliente solo ve sus 10 pedidos más recientes
- **Ejemplo:** un cliente con 15 pedidos ve 10. Los otros solo salen si busca su número. Al borrar la búsqueda, la lista no regresa.
- **Por qué:** en `mis-pedidos.component.ts`, `totalPaginas` solo se llena en la lista del administrador. Para el cliente vale 0 y nunca pide la página 2.
- **Origen:** la lista del administrador tuvo el mismo problema y se corrigió; la del cliente no.
- **Cómo corregirlo:** guardar `totalPaginas` de la respuesta del cliente, pedir la siguiente página mientras falten, y reiniciar la lista al borrar la búsqueda. Dar unos píxeles de margen al detectar el final de la lista.

### B8. Se pierde el saldo a favor al pasar de contado a Apartado o Ir pagando
- **Ejemplo:** paga $150 con su saldo a favor y el pedido se cambia a Ir pagando → debe $150 otra vez y su saldo no regresa.
- **Por qué:** `PedidoServiceImpl.reabrirContadoComoCredito` no revisa si ya se movió dinero del pedido.
- **Origen:** el 2026-12-22 se puso esa revisión en «Pasar a Falta pagar», pero no en «🔁 Cambiar forma de cobro».
- **Cómo corregirlo:** regresar el saldo al cliente en el mismo cambio, o no dejar cambiarlo y decir por qué, con la misma revisión (`dineroYaMovidoDelPedido`).

### B11. Dos cobros o abonos a la vez se pueden pisar
- **Ejemplo:** debe $500 y dos personas registran $200 y $100 al mismo tiempo. Quedan los dos abonos, pero «pagado» puede decir $200 o $100 en lugar de $300. En contado pueden quedar dos ventas.
- **Por qué:** `registrarAbono`, `updatePedido` y `cambiarTipo` leen el pedido sin bloquearlo.
- **Cómo corregirlo:** usar `findByIdWithLock` en los tres, apagar «Confirmar cobro» mientras responde y, después de revisar duplicados, permitir una sola venta por pedido en la base (necesita migración).

### B12. Un contado regresado a «Falta pagar» se cancela al día siguiente
- **Ejemplo:** contado del 10 de noviembre, regresado el 20 de diciembre para corregirlo. El 21 a las 8:00 se cancela solo, regresa el stock y le cuenta en contra al cliente en la rifa.
- **Por qué:** `regresarContadoAFaltaPagar` lo deja `Pendiente` con su fecha vieja, y `PedidoCancelacionScheduler` cancela los pendientes con más de un mes.
- **Origen:** chocan dos cambios, el del 2026-12-17 (cancelar al mes) y el del 2026-12-22 (regresar a «Falta pagar»).
- **Cómo corregirlo:** guardar la fecha en que se regresó y contar el mes desde ahí (necesita migración). **Lo decide el dueño:** contar el mes desde ese día o no cancelarlo nunca solo.

### B13. Un contado entregado que pasa a Apartado sigue «Entregado»
- **Qué pasa:** queda «Apartado · Falta pagar · Entregado», contra la regla de que un Apartado solo se entrega pagado.
- **Por qué:** `reabrirContadoComoCredito` no cambia la entrega.
- **Cómo corregirlo:** al pasar a Apartado, dejarlo en «Falta entregar» y avisarlo. Si el cliente ya se lo llevó, lo correcto es Ir pagando.

### B14. La tarjeta del pedido dice «Pagado» aunque el cobro falle
- **Por qué:** `confirmarCobro` (`mis-pedidos.component.ts`) cambia la tarjeta a pagado antes de recibir respuesta y no la regresa si hay error.
- **Cómo corregirlo:** cambiarla solo cuando el servidor confirma el cobro.

### B15. La venta cobrada desde Mis pedidos no guarda al cliente sin registro
- **Por qué:** `updatePedido` arma la venta sin el cliente sin registro. La venta que se crea al liquidar con abonos sí lo pone.
- **Cómo corregirlo:** usar la misma forma de armar la venta en los dos casos.

---

## 3. Venta directa

### B4. La última pieza se puede vender dos veces
- **Ejemplo:** queda 1 pieza de la talla M y el producto tiene más piezas en otras tallas. Dos personas cobran la M a la vez y pasan las dos ventas.
- **Por qué:** `VentaServiceImpl` lee el artículo antes de bloquearlo (para el precio por cantidad) y después usa ese stock viejo. Pasa igual en `PedidoServiceImpl` con los pedidos de la tienda.
- **Origen:** se corrigió el 2026-11-05 con `BloqueoStock`. El precio por cantidad, agregado después, volvió a abrir el hueco.
- **Cómo corregirlo:** volver a leer el artículo ya bloqueado con `bloqueoStock.bloquear(variante)` en los dos lugares, como ya se hace con el producto.

### B9. El enganche puede ser mayor al total
- **Ejemplo:** total $200, enganche $500 → se crea el pedido, el enganche se rechaza y queda debiendo $200.
- **Cómo corregirlo:** avisar debajo del campo y apagar el botón (`venta-directa.component`). Es la regla que ya se usa en los abonos.

### B10. El billete del enganche no se guarda
- **Ejemplo:** enganche de $100 con billete de $500 → no quedan registrados los $500 ni los $400 de cambio.
- **Por qué:** la pantalla tiene el campo desde el 2026-07-01 (`montoDadoEnganche`), pero no lo manda. El back sí lo acepta (`montoDado`).
- **Cómo corregirlo:** mandarlo al registrar el enganche.
- **Relacionado:** el pedido y el enganche se guardan en dos pasos. Si falla el segundo, queda el pedido sin el dinero que sí se recibió. Lo ideal es guardar los dos juntos.

### B23. Los buscadores de Venta directa fallan
- **Clientes:** se busca «ANA», se quita con ✕ y se vuelve a escribir «ANA» → no sale nadie. Al borrar el texto con el teclado se queda la lista vieja.
- **Artículos:** si se sigue escribiendo, puede quedar la respuesta de una búsqueda anterior.
- **Cómo corregirlo:** quitar `distinctUntilChanged` en clientes y limpiar la lista al vaciar el campo; en artículos, cancelar la búsqueda anterior con `switchMap`.

### B24. Tarjeta en Venta directa
El pago con tarjeta está **pausado por decisión del dueño**. Esto solo pasa si la tarjeta sale entre las formas de pago y alguien la elige.
- **Qué pasa:**
  - La venta se guarda antes de cobrar en la terminal. Si la terminal falla, sale error y, al cobrar otra vez, se duplica la venta y baja el stock dos veces.
  - Con «Cerrar» después de un rechazo, la venta queda pagada sin dinero y se puede volver a cobrar.
  - Por confirmar: el cobro puede mandarse dos veces a la terminal.
- **Por qué:** se usa el camino viejo (`VentaControllerImpl`, `/v1/mp`).
- **Cómo corregirlo:** mientras siga pausada, quitar la tarjeta de esta pantalla. Cuando se active, usar el módulo nuevo (`pagotarjeta`), que deja el pedido Pendiente hasta que se apruebe el pago.

---

## 4. Campañas

### B16. Apartado con campaña: la pantalla muestra otro total
- **Ejemplo:** meta $1,500, cliente sin compras. Lleva bolsas por $1,500 y un juguete de $250 que en campaña cuesta $200. La pantalla dice $1,750 y el pedido se guarda en $1,700.
- **Por qué:** `ticketQueSuma` (`venta-directa.component.ts`) no cuenta esa compra en Apartado; `ParticiparEnCampanaService` sí.
- **Origen:** el 2026-12-02 se decidió que en Apartado sí cuenta. Se cambió el back, pero no la pantalla ni los Términos, que todavía dicen «si la pagas de contado».
- **Cómo corregirlo:** que la pantalla la cuente también en Apartado y corregir el texto de los Términos.

### B17. Precio por cantidad con campaña: se cobra más de lo que se guarda
- **Ejemplo:** meta $1,500, contado. Lleva 3 bolsas de $500 a $450 y un juguete de $250 ($200 en campaña). Se cobra $1,600 y la venta se guarda en $1,550.
- **Por qué:** para la meta, el back suma el precio normal ($1,500) y la pantalla suma el precio por cantidad ($1,350).
- **Decisión vigente (2026-11-08):** la meta usa el **precio normal**.
- **Cómo corregirlo:** que la pantalla sume también el precio normal. El back no se toca.

### B18. Al pasar a Ir pagando sube el precio sin aviso
- **Cuándo:** si el cliente llega a la meta gracias a la compra que está haciendo.
- **Por qué:** con Ir pagando la compra deja de sumar, el cliente ya no aparece como recurrente y el aviso depende de eso.
- **Cómo corregirlo:** calcular el aviso como si la venta fuera de contado, para decir cuánto sube.

### B19. El código enviado desde un pedido no se liga al cliente registrado
- **Ejemplo:** Ana tiene cuenta y dos pedidos **ya pagados**, de $900 y $700. Desde el segundo se le manda su código. El Reporte solo le cuenta $700; debe contar $1,600, porque los dos ya se cobraron.
- **Por qué:** `ParticiparEnCampanaService.enviarCodigoDePedido` crea a la persona sin guardar qué cliente es.
- **Cómo corregirlo:** guardar el cliente del pedido al crear o ligar a la persona. No usar la cuenta de quien vende.

### B20. Desaparece «🎁 Enviar código de campaña»
- **Cuándo:** al escribir un teléfono que ya es de otra persona. Hay que cerrar y volver a abrir el pedido.
- **Por qué:** el back responde 409 tanto para eso como para «no hay campaña», y `detalle-pedido.component.ts` esconde el botón con cualquier 409.
- **Cómo corregirlo:** responder otro código (422) cuando el teléfono es de otra persona.

### B21. El límite de 15 códigos también cuenta al elegir clientes
- **Ejemplo:** con el cliente 16 en 10 minutos ya no se ve su avance, y la pantalla no avisa. Tampoco deja escanear un código bueno.
- **Por qué:** `acumuladoDelCliente` usa el mismo contador que los códigos.
- **Cómo corregirlo:** no contar al elegir un cliente. El límite para los códigos **se queda**: evita que alguien los adivine.

### B22. Un perfil con solo Campañas no puede cargar los juguetes
- **Qué pasa:** con la pantalla Campañas y ✏️ Editar, al crear una campaña el catálogo responde sin permiso (403).
- **Por qué:** en `SecurityConfig`, `GET /v1/productos/admin/**` no incluye `productos/campanas`.
- **Cómo corregirlo:** permitir solo `GET /v1/productos/admin/filtrar` a esa pantalla. Antes, revisar si la respuesta trae el costo.

---

## 5. Menores (por confirmar)

| # | Menú | Qué pasa | Cómo corregirlo |
|---|---|---|---|
| B25 | Pedidos | No deja separar pedidos unidos si a uno ya se le regresó dinero de más | Restar en `Separacion` lo que ya se regresó |
| B26 | Pedidos | «Dirección» puede borrar las notas internas del pedido, y el cliente las ve | Guardar aparte la nota del cliente y las notas internas |
| B27 | Pedidos | «↪ Aplicar a otro producto» no copia quién recibe ni dónde, ni avisa si sobra dinero | Copiar esos datos y mostrar el sobrante |
| B28 | Pedidos | Cancelar un Ir pagando desde Mis pedidos no avisa que queda como pérdida; en Créditos / Abonos lo dice siempre | El mismo aviso en las dos pantallas, según si ya se lo llevó |
| B29 | Pedidos | Al cancelar un Apartado o Ir pagando pagado se ofrece «No se presentó», y el back lo rechaza | Quitar esa opción si ya está pagado |
| B30 | Pedidos | Cancelar desde Créditos / Abonos no actualiza el stock por color de las flores | Usar el mismo proceso que Mis pedidos |
| B31 | Pedidos | Los reportes de Créditos / Abonos se harán lentos con muchos pedidos | Paginar y consultar todo junto |
| B32 | Venta directa | Con solo combos no salen el total del encabezado, «💵 Monto recibido» ni «🗑️ Limpiar» | Mostrarlos también cuando hay combos |
| B33 | Venta directa | La siguiente venta empieza con la forma de pago anterior | Limpiarla al terminar |
| B34 | Venta directa | Si se pierde la respuesta del servidor y se cobra otra vez, la venta se duplica | Mandar un identificador único por venta |
| B35 | Campañas | Al cambiar de cliente puede quedar el avance del anterior; si se elige a quien vende, la venta se rechaza con un mensaje confuso | Limpiar el avance y no contar las compras de quien vende |
| B36 | Campañas | Pagando con tarjeta no se manda el código por correo. Comprobado; hoy solo afecta donde esté encendido el módulo nuevo | Mandarlo al aprobarse el pago (`PedidoCobroAdapter`) |

---

## 6. No son bugs: se quedan así

| Qué | Por qué |
|---|---|
| La meta de campaña usa el precio normal | Decisión del 2026-11-08 |
| El pago con tarjeta está pausado | Decisión del dueño |
| Límite de 15 códigos cada 10 minutos | Evita que se adivinen; solo se corrige B21 |
| La ganancia de un Ir pagando cuenta completa el día que se liquida | Decisión del 2026-12-18 |
| Gastos y Ventas muestra el total de cada venta | Es la lista de ventas, no la caja. Para cuadrar la caja se usa Reportes |

---

## 7. Orden sugerido para corregir

1. **La caja:** B1, B2 y B3. B1 y B2 van juntos.
2. **Cobros y stock:** B4, B5, B6, B8 y B11.
3. **Lo que ve el cliente y el enganche:** B7, B9 y B10.
4. **Totales de campaña:** B16, B17 y B18.
5. **El resto:** B12 a B15, B19 a B23 y los menores.
6. **Tarjeta (B24):** quitarla de Venta directa en cuanto el dueño lo apruebe.
