# Ventas y Pedidos — cómo funcionan hoy y las reglas del dueño

**Fecha:** 2026-12-17. **Estado:** paso 1 de la revisión de los menús 💰 Ventas y 📋 Pedidos: **solo
lectura, sin cambios de código**. Se revisó el código de `qa` (back y front) y el dueño corrigió y
completó las reglas.

Leyenda: ✅ el código ya lo hace así · 🆕 hay que hacerlo · ❓ falta que el dueño lo defina · 🔍 hay que revisarlo

---

## 1. Cómo se relacionan Ventas y Pedidos

Toda venta deja un pedido, pero no todo pedido nace de una venta.

| Cómo se hace | Qué se crea | Cuándo nace la Venta |
|---|---|---|
| Venta directa de **Contado** (efectivo o transferencia) | Pedido ya pagado + Venta | En ese momento ✅ |
| Venta directa con **tarjeta en la terminal** | Pedido Pendiente, sin dinero | Cuando se aprueba el pago ✅ |
| Venta directa en **Apartado** o **Ir pagando** | Solo el pedido | Cuando los abonos lo terminan de pagar ✅ |
| Pedido del **cliente en la tienda en línea** | Solo el pedido (Pendiente) | Cuando el admin lo cobra en Mis pedidos ✅ |

Código: `VentaServiceImpl.saveVentaDetalle` (venta directa), `PedidoServiceImpl.savePedido` (tienda en
línea), `PedidoServiceImpl.updatePedido` (`PUT /v1/pedidos/confirmar/{id}`, cobrar contado),
`AbonoServiceImpl` (abonos; crea la venta al liquidar).

---

## 2. Formas de cobro — reglas del dueño

### 2.1 Contado (`NORMAL`)
- Se paga todo en el momento. Efectivo, transferencia o tarjeta.
- En la venta directa queda **entregado**, salvo que se diga que no se lo lleva. ✅

### 2.2 Apartado (`APARTADO`)
Palabras del dueño: *"me lo apartas y después me lo entregas"*.

- **No acepta adelantos ni abonos.** Se paga **completo** o no se paga. ✅ (`AbonoServiceImpl`:
  "Un Apartado es sin dinero: solo se acepta el pago completo").
- Si el cliente quiere dejar un adelanto o ir abonando, **se cambia a Ir pagando**. ✅ (el cambio de
  forma de cobro existe, acción `cambiar-tipo`).
- Caso frecuente: entre semana se hacen los **en vivo**, se aparta, y **el fin de semana se entrega y
  ahí se paga**.
- También se puede **liquidar el mismo día** (transferencia, o un familiar paga en el local) y
  **entregarlo después**. Pago y entrega van por separado. ✅ (dominio `entrega`: un Apartado se
  entrega solo cuando ya está pagado).
- **Campañas:** con una campaña activa, el Apartado **sí** entra al descuento. ✅ (lo cuenta
  `PersonasCampanaJpaAdapter`).
- No se cancela solo. ✅

### 2.3 Ir pagando (`FIADO`)
Pueden pasar dos cosas, y por eso existe la opción **"¿ya se lo llevó o aún no?"**:

1. *"Apártamelo y te lo voy dando"*: el cliente abona y, **cuando termina de pagar, se le entrega**.
2. El dueño **conoce a la persona**: se lo lleva desde el principio y va pagando.

- **Acepta abonos**, solo en efectivo o transferencia. ✅
- **Campañas:** en Ir pagando **no entra** la campaña ni el descuento de los juguetes. **Antes se le
  avisa al cliente y él decide.** ✅ (la venta directa no aplica la campaña con `FIADO` y muestra el
  aviso cuando hay juguetes de campaña).
- **Cancelar un Ir pagando:**
  - Si **todavía no se lo llevó**, el stock **regresa**. ✅
  - Si **ya se lo llevó**, el stock **no regresa** y el dinero que faltaba **queda como pérdida**. ✅ en
    el código, pero **🆕 tiene que quedar claro en pantalla**: al cancelar hay que decirle al admin que
    eso queda como pérdida (hoy no lo explica).
- No se cancela solo. ✅

---

## 3. Pantallas del menú 💰 Ventas

| Pantalla | Qué hace hoy |
|---|---|
| **Venta directa** (`tienda/venta-directa`) | Buscar artículos, armar el carrito y cobrar en el local. Cliente: registrado, sin registro (con correo para verificar) o «No registrar» (se cobra a nombre del admin y a precio normal aunque haya campaña). Pago: efectivo, transferencia o tarjeta con o sin meses. Forma de cobro: Contado, Apartado o Ir pagando, con datos de entrega opcionales. Al final, ticket con QR. |
| **Créditos / Abonos** (`/abonos`) | Apartados e Ir pagando en tres listas: estado de cuenta, pagados y cancelados. Registrar o anular un abono, cancelar el pedido (o devolución si ya estaba pagado) y pasar el dinero a otro pedido. |
| **Gastos** (`gastos/buscar`) | Alta, edición, borrado y reporte de gastos. Acciones `agregar-gasto`, `editar-gasto`, `eliminar-gasto`. |

El back vuelve a revisar cada precio contra el catálogo, las promociones, el precio por cantidad y la
campaña: el precio que manda la pantalla no se cree tal cual. ✅

---

## 4. Pantallas del menú 📋 Pedidos

| Pantalla | Qué hace hoy |
|---|---|
| **Mis pedidos** (`pedidos/mis-pedidos`) | El admin ve todos los pedidos con filtros (texto, forma de cobro, estado, dinero, total, fechas, zona). El cliente ve solo los suyos. |
| **Detalle del pedido** | Artículos, abonos y datos de entrega, con los botones de cada acción. |
| **Unir pedidos** | Junta pedidos para cobrarlos o abonarlos juntos. Se pueden separar repartiendo lo abonado. |
| **Historial de pagos (MP)** (`pedidos/historial-mp`) | Pagos con tarjeta por Mercado Pago, por pedido, estado o fechas. |

### 4.1 Pago y entrega van por separado ✅
- **Pago:** Pendiente (contado sin cobrar), Por cobrar (Apartado o Ir pagando abierto), Pagado,
  Cancelado.
- **Entrega:** Entregado o Falta entregar (`pedidos.entregado`, dominio `entrega`).

### 4.2 Stock ✅
- Baja **al hacer el pedido**.
- Regresa **al cancelarlo**, salvo en un Ir pagando que ya se llevó la mercancía (§2.3).

### 4.3 Cancelación automática ✅ (cambió el 2026-12-17, P-A1)
- Solo pedidos de **contado sin cobrar** (`Pendiente`) que **no se han entregado**, con o sin fecha de entrega.
- Se cancelan **un mes después** de la fecha de entrega o, si no tiene, de la fecha en que se hizo el pedido, a las
  **8 de la mañana hora de México** (`PedidoCancelacionScheduler`, plazos en `hexagonal/pedidoatrasado`). Ya no
  existe `pedidos.dias-limite-recogida`.
- Antes de eso solo salen en el **aviso de pedidos atrasados** (⏰ junto al sobre de WhatsApp) y el dueño los revisa.
- Regresa el stock y cuenta **en contra del cliente para la rifa** (motivo `TIMEOUT`).
- Apartados e Ir pagando **nunca** se cancelan solos.

### 4.4 Correos ✅
- Al hacer el pedido: comprobante al cliente; aviso a los admins solo si lo hizo el cliente.
- Al cancelar (respeta si el cliente quiere recibir correos).
- En **Entregas por zona** (día, hora y punto del viaje).

### 4.5 Devoluciones ✅
Cancelar un pedido ya pagado o entregado cuenta como **devolución** y solo lo hace un administrador.

### 4.6 Lo que puede hacer el admin en un pedido
Cada cosa tiene su acción en `pedidos/mis-pedidos`: `cobrar`, `abonar`, `anular-abono`, `entregar`,
`regresar-entrega`, `cambiar-tipo`, `agregar-articulo`, `cambiar-articulo`, `ajustar-cantidad`,
`quitar-promocion`, `editar-entrega`, `editar-ramo`, `unir-pedidos`, `imprimir-ticket`,
`enviar-correo`, `cancelar-pedido` y los filtros `filtro-*`.

---

## 5. Permisos — regla del dueño

Palabras del dueño: *"si le doy permiso debe tener las opciones de generar una venta con las opciones
que le dé"*. Ejemplo: a un trabajador se le da **solo Contado**, sin Apartado ni Ir pagando; a otro dos
formas, o las tres.

| # | Qué | Estado |
|---|---|---|
| PE1 | Una acción por forma de cobro en Venta directa (Contado, Apartado, Ir pagando). La pantalla muestra solo las que tiene el perfil y el back rechaza las demás. | 🆕 |
| PE2 | Hoy **todo `/v1/ventas/**` exige el rol ADMIN** en `SecurityConfig`: un perfil nuevo (por ejemplo un cajero) **no puede vender** aunque tenga la pantalla. Debe bastar con el permiso. | 🆕 |
| PE3 | Venta directa y Mis pedidos revisan `roles.includes('ROLE_ADMIN')` **además** del permiso: un perfil con la acción no ve varios botones (cobrar, entregar, regresar entrega, cambiar forma de cobro…). Debe bastar con la acción. | 🆕 |
| PE4 | Pago con tarjeta en línea: **solo el administrador** (decisión del 2026-11-04, se queda), pero **configurable por permiso** como lo demás. | 🆕 |

---

## 6. Texto del botón según la forma de cobro — regla del dueño

✅ Hecho en el front el 2026-12-23 (`VentaDirectaComponent.textoDelBotonCobrar`, PR 77 a qa del front).
Antes el botón de Venta directa decía siempre **"💰 Cobrar"**. El dueño quiere que diga lo que de verdad pasa
con el dinero:

| Forma de cobro | Qué pasa con el dinero | El botón dice |
|---|---|---|
| Contado | Paga completo | **Cobrar** |
| Apartado sin pago | No entra dinero | **Apartar** |
| Apartado pagado completo (mismo día) | Paga completo | **Cobrar** (o "Apartado pagado" ❓) |
| Ir pagando con adelanto | Entra una parte | **Abonar** |
| Ir pagando sin dinero | No entra dinero | **Registrar Ir pagando** |
| Ir pagando pagado completo | Paga completo | **Cobrar** |

Un Apartado siempre es sin dinero (si da algo pasa solo a Ir pagando), así que "Apartado pagado completo" no se da en Venta directa.

---

## 7. Tarjetas — pendiente

- 🔍 El cobro con tarjeta (módulo `pagotarjeta`: terminal, meses sin intereses, Mercado Pago en línea)
  **todavía no está completo**. Hay que revisarlo entero.
- 🆕 Ponerle la seguridad que le falta: quién puede cobrar con tarjeta, que no se cobre dos veces
  (hoy ya bloquea efectivo + tarjeta al mismo tiempo, `exigirSinCobroConTarjeta`), y los permisos de
  §5.

---

## 8. Ticket — 🔍 revisar cómo se hace y si está bien

Pedido del dueño (2026-12-17): revisar cómo se hace el ticket y si está bien hecho, **junto con
Campañas y Grupos de precio por cantidad cuando les toque**, y que el ticket **mencione si hay campaña**.

**Cómo está hoy** (`front: shared/ticket.util.ts`, sin cambios todavía):
- Lo imprimen Venta directa, Créditos/Abonos y Mis pedidos (acción `imprimir-ticket`). En Mis pedidos
  sale de un contado entregado o de un Apartado/Ir pagando con algún pago.
- Lleva: datos del negocio, folio, fecha, cliente, artículos, total, método de pago (o lo que entregó y
  el cambio), abonos y saldo si es crédito, y QR de contactos.
- Un renglón con descuento sale con **"🎁 Precio de campaña"** o **"🎁 Precio por cantidad"** y el
  precio normal tachado. ✅
- 🐞 Si el ticket se vuelve a imprimir desde el detalle del pedido (`articuloDeDetalle`), solo marca el
  precio de campaña: el **precio por cantidad no sale marcado**.
- No dice **el nombre de la campaña** ni **cuánto ahorró en total**.
- 🔍 Los QR se dibujan con un servicio externo (`api.qrserver.com`): las ligas del negocio salen a ese
  servicio y, si se cae, el ticket sale sin QR.

**Recomendación** (❓ que la confirme el dueño):
- Si la campaña **sí se aplicó** en esa venta: una línea con el **nombre de la campaña** y
  **"Ahorraste $X"** (suma de lo tachado).
- Si hay campaña activa pero **no se aplicó** (Ir pagando, «No registrar»): una línea corta que lo diga,
  porque al cliente ya se le avisó antes de decidir.
- Si no hay campaña: nada.
- Lo mismo para precio por cantidad: que también salga marcado al reimprimir.

---

## 9. Devoluciones con artículos dañados — regla del dueño (2026-12-17) 🆕

Ejemplo del dueño: *"me regresan un pedido porque ya no lo quieren, pero de los 4 artículos 2 están
dañados. Esos no los puedo regresar al stock porque ya no sirven; los 2 buenos sí. Las cuentas tienen
que salir bien: se perdieron $200 porque se canceló un pedido y 2 venían dañados."*

**Cómo está hoy:** cancelar (o devolver) un pedido regresa **todo** al stock y la venta queda como
`Devuelta` (sale de los reportes de ventas). No hay forma de decir que algo vino dañado ni de registrar
la pérdida.

✅ **Programado (2026-12-18, back `hexagonal/devolucion` + front «↩ Devolver artículos»):** el dueño dijo «Sí, sigue» y eligió
que la pérdida cuente **a lo que costó** la pieza. Se hizo para un pedido **ya cobrado** (contado «Entregado» o crédito
«PAGADO»), sin cancelarlo; cancelar sigue regresando todo como antes. Las reglas D1 a D9 están en
`src/main/java/com/ventas/key/hexagonal/devolucion/README.md`. No entró al corte de caja: el corte junta los pedidos por cobrar
de cada zona y una pieza dañada no es dinero por cobrar; la pérdida sale en Reportes (diario y mensual). Prueba 🧪 31.

**Probado en QA (2026-12-19, prueba 🧪 31, artículo de $150 que costó $60):**
- ✅ Contado #263 ($450, 3 piezas): 1 buena + 1 dañada, dejarlo a favor. Mensaje: el pedido bajó de $450 a $150, 1 pieza
  regresó al stock, 1 dañada quedó como pérdida de $60 y quedan $300 a favor del cliente. El detalle queda en 1 pieza de $150.
- ✅ Ir pagando #264 ($300, 2 piezas, liquidado, sin datos del cliente): no salen las opciones, sale la nota de que el dinero
  se regresa. 1 buena: bajó de $300 a $150 y se regresaron $150 (salida de dinero de hoy). El abono de $300 sigue en la lista.
- ✅ Validaciones: sin piezas → «Escribe cuántas piezas regresan.»; 2 buenas + 2 dañadas de 3 → «De «QA Prueba 31
  Artículo» solo hay 3.»; nota con código → «La nota no puede llevar código. Escribe solo el texto.»
- ✅ Reportes del 19 dic: dinero regresado −$150 y pérdida por dañados −$60 (con su explicación). Ventas 0, ganancia $0.
- ✅ Reportes → Revisión (90 días): ninguna alerta nueva; los totales de pedidos, ventas y abonos cuadran.
- ⚠️ Por revisar: la ganancia del 18 dic (día de las ventas) bajó $182.25 y el código esperaba $270 (contado 270→90 e Ir
  pagando 180→90). Hay que ver en la base las líneas de las ventas de los pedidos 263 y 264 para saber de dónde sale la
  diferencia de $87.75.
- Detalle menor de antes: la tarjeta «Queda» escribe `$-150.00` y las otras `−$150.00`.

**Propuesta original** (ya confirmada y programada, ver arriba):
- **Pantalla:** al cancelar o recibir de vuelta un pedido, sale la lista de sus artículos. Por cada uno
  se dice cuántas piezas regresan **bien** y cuántas **dañadas**, con una nota.
- **Stock:** las buenas regresan al stock; las dañadas **no**.
- **Dinero:** lo que el cliente haya pagado se maneja con la regla R-D1 (se elige regresarlo o dejarlo a favor). Las piezas
  dañadas quedan registradas como **pérdida** del negocio.
- **Reportes:** una sección de **pérdidas por dañados** (fecha, pedido, artículo, piezas y monto) en
  reportes y corte de caja, para que las cuentas cuadren.
- ✅ La pérdida se cuenta **a lo que costó** la pieza (decisión del dueño, 2026-12-18).
- Necesita una tabla nueva para las piezas dañadas (se anota en `docs/tablas.md` y su migración en
  `docs/migraciones.md` cuando se haga).

Queda también del plan de septiembre: **regresar solo algunos artículos** de un pedido sin cancelarlo
completo (misma pantalla, se descuenta del total del pedido).

❓ **"No se entregó" con motivo** (no estaba, no contestó, cambió de opinión): falta que el dueño diga si
lo quiere.

---

## 10. Lo que el dueño no mencionó y conviene revisar después

- **Gastos:** no se habló de sus reglas (quién puede ver y borrar gastos, si cuentan en el corte).
- **Pasar dinero a otro pedido** (Créditos/Abonos): crea un pedido nuevo como Ir pagando; revisar si
  así lo quiere.
- **«No registrar»** en venta directa: se cobra a nombre del admin y sin campaña.
- **Unir pedidos:** revisar las reglas de unir y separar con abonos.
- **Historial de pagos (MP):** revisar quién lo ve.
- **Saldo a favor:** el sistema lo muestra, pero no registra cuándo se le devuelve el dinero al cliente
  (H18 del plan de septiembre).

## 11. Revisión cruzada: todo lo que toca Ventas (2026-12-17) 🔍

Pedido del dueño: antes de cambiar nada en Ventas, revisar todo lo que se relaciona para que no diga una cosa en Ventas
y otra en Pedidos, Abonos, Gastos, Campañas o Fletes. **Solo se leyó el código; no se cambió nada.**

### 11.1 Qué toca a Ventas y cómo

| Área | Qué hace hoy | Cómo toca a Ventas |
|---|---|---|
| Pedidos | Toda venta nace como pedido. Contado → pedido Entregado + venta. Crédito → solo pedido. Tarjeta → pedido Pendiente. | La venta de un pedido de tienda en línea se crea al confirmar. |
| Abonos / Créditos | Cada abono baja el saldo; al liquidar se crea la venta (`AbonoServiceImpl`). | La venta tiene la **fecha de la liquidación**, no la de los abonos. |
| Gastos | Tabla `gastos_surtir`. | Las gráficas restan estos gastos a la ganancia («ganancia neta»). |
| Campañas | El back no pone el precio de campaña en Ir pagando (`VentaServiceImpl`, línea ~241). Al cambiar Apartado → Ir pagando regresa los juguetes a su precio normal y vuelve a cuadrar lo abonado. | Cambia el total del pedido y, por lo tanto, de la venta. |
| Grupos de precio | El precio por cantidad se recalcula cuando los juguetes regresan a precio normal. | Cambia el total. |
| Fletes y viajes | El flete por pieza (`transporte`) se guarda en el cálculo de precio, aparte del costo. Los gastos del viaje (gasolina, comida…) van en su propia tabla, no en `gastos_surtir`. | La ganancia de cada línea es precio − **costo sin flete**. |
| Ticket | Usa los precios de la línea. | Ver sección 8. |
| Corte de caja | Calcula la ganancia con el **costo de hoy** del producto (README de `cortecaja`, R5). | Puede dar distinto que las gráficas. |
| Gráficas / Dashboard | Usan la ganancia **guardada al vender**; quitan las ventas «Devuelta». Por cobrar = saldo de Apartados e Ir pagando. | |
| Revisión de ventas | Anota huecos conocidos: editar un pedido pagado no recalcula la venta. | |
| Rifa | Cuenta los pedidos cancelados por no recoger (TIMEOUT). | La cancelación automática baja la calificación. |
| Ramos de flores | Crean su propio pedido (`RamoPedidoDetalleServiceImpl`). | ❓ No se vio que bajen stock ni que creen venta igual que los demás. |
| Dividir pedido / artículos del pedido | Crean o cambian pedidos aparte (`pedidoarticulo`). | ❓ Revisar que recalculen campaña y grupo igual. |
| Saldo a favor | El dinero que sobra o se devuelve no queda registrado como salida. | Ver sección 10. |

### 11.2 Contradicciones y dudas encontradas

| # | Qué choca | Dónde | Pregunta para el dueño |
|---|---|---|---|
| C1 | ✅ Resuelto: la ganancia usa el costo del día de la venta en todos lados. 🐞 El corte de caja hoy usa el costo actual y falta corregirlo. | `cortecaja` R5 vs `GraficasJdbcAdapter` | Ver 11.4, regla R-G1. |
| C2 | ✅ Resuelto: el flete y los gastos del viaje no se restan a la ganancia a propósito. | `ProductoConFlete`, `GastoDeViaje` | Ver 11.4, regla R-F1. |
| C3 | ✅ Resuelto: cada abono cuenta en los reportes el día que entra. 🐞 Hoy cuenta hasta que se liquida y falta corregirlo. | `AbonoServiceImpl`, gráficas | Ver 11.4, regla R-A1. |
| C4 | ✅ Resuelto: ningún pedido Pendiente se cancela solo a los 2 días; todos salen en el aviso de atrasados y la cancelación automática queda como respaldo a un mes. | `PedidoCancelacionScheduler` | Ver 11.4, P-A1. ❓ Si esa cancelación sigue contando en contra para la rifa. |
| C5 | Cancelar un pedido Entregado o PAGADO ya pone su venta en «Devuelta» (`PedidoServiceImpl`, ~línea 801), así que esa parte está bien. 🐞 Lo que sigue abierto: un pedido PAGADO a crédito (su venta ya se creó al liquidar) todavía se puede editar (`PedidoEditable`: solo Entregado y cancelado quedan cerrados) y la venta no cambia. | `pedidoarticulo`, `revisionventas` | ✅ Resuelta: la venta se actualiza (R-E1) |
| C6 | Saldo a favor y devoluciones de dinero no se registran como salida, así que la caja no cuadra. | Pedidos | ✅ Resuelta: se elige al cancelar (R-D1) |
| C7 | ✅ Resuelto: Ir pagando → Apartado se queda sin precio de campaña, y Apartado → Ir pagando pierde la campaña con aviso al cliente. | `PedidoServiceImpl.cambiarTipo` | Ver 11.4, reglas R-C1 y R-C2. |
| C8 | En un pedido abierto ya se recalcula: al quitar piezas (`PedidoServiceImpl.eliminarDetallePedido`, `EditarArticulosService`, `DividirPedidoService` → `RepreciarPorCantidadAdapter`), si el grupo ya no junta su mínimo las líneas regresan a su precio de antes. Lo que no existe todavía es regresar solo algunas piezas de un pedido entregado o pagado (sección 9). | Grupos, `pedidoarticulo` | ✅ Resuelta: se recalcula (R-G2) |
| C9 | ✅ Resuelto: la cancelación automática (ahora a un mes) sigue contando en contra del cliente en la rifa. | Rifa | Ver 11.4, P-A1. |
| C10 | Hoy (`VentaServiceImpl`, ~línea 236): una línea de **promoción** (combo) se cobra a su precio de combo y no entra ni al grupo ni a la campaña, y sus piezas no cuentan para el mínimo del grupo. Entre **grupo** y **campaña** gana el más bajo y no se suman. Ir pagando nunca lleva campaña. | Campañas, grupos, promociones | ✅ Resuelta: se queda así (R-P1) |
| C11 | El ramo se pega a un pedido hecho por el camino normal (`adjuntar`), y cancelarlo usa `deletePedidoById`, así que ese pedido sigue las reglas de todos. El único camino propio es el **pedido del cobro de la frase** del listón (`crearPedidoAnticipoFrase`, ~línea 425): se guarda directo como Apartado y solo copia el cliente con cuenta, no el cliente sin registro, el nombre de quien recibe ni el lugar de entrega, así que si el pedido original era de un cliente sin registro, el de la frase sale sin comprador. | `RamoPedidoDetalleServiceImpl` | ✅ Resuelta y corregida (2026-12-17): mismas reglas que cualquier pedido (R-R1) |

### 11.3 Áreas que el dueño no mencionó y sí tocan Ventas

Corte de caja, gráficas y dashboard, revisión de ventas, rifa, ramos de flores, dividir pedidos, saldo a favor,
pago con tarjeta y entregas (la entrega va aparte del pago: `pedidos.entregado`).

### 11.4 Respuestas del dueño (2026-12-17)

**R-F1. Flete y gastos del viaje.** No se restan a la ganancia a propósito: solo sirven para calcular el precio que
cubre el flete. Cuando llega más producto del mismo artículo en otro viaje, ese flete es nuevo y se calcula aparte,
aunque las piezas del flete anterior ya se hayan acabado.

**R-C1. Apartado → Ir pagando (en un pedido o en venta directa).** Antes de cambiar hay que avisarle al cliente que,
si hay una campaña activa, sus precios de descuento ya no valen y los artículos pasan a precio normal.
Hoy el back regresa los juguetes a su precio normal y vuelve a cuadrar lo abonado, y la pantalla de pedidos muestra
un aviso de campaña al cambiar (`mis-pedidos.component.ts`, ~línea 1100).
- ✅ **Aviso (programado 2026-12-20, front `feature/r-c1-aviso-ir-pagando`):** antes de cambiar, el aviso dice cuánto sube
  el total y de cuánto a cuánto pasa (`pedidos/aviso-ir-pagando-campana.ts`), en Detalle del pedido, en Liquidar Apartado
  (Mis pedidos) y en Venta directa (también junto a la forma de pago, donde el Apartado pasa solo a Ir pagando al escribir
  un enganche). Al confirmar, el aviso de éxito dice el total de antes y el nuevo. El precio por cantidad puede dejar el total
  un poco más bajo que el del aviso, y el aviso lo dice.
- ✅ **Ticket (revisado en el código 2026-12-20):** `PreciosDeCampanaEnPedidoJpaAdapter.restaurar` borra las marcas de campaña de
  las líneas, así que el detalle ya no trae `conPrecioDeCampana` ni `precioNormal` y el ticket reimpreso sale sin «Precio de
  campaña» y con el total nuevo.
- ✅ **Probado en QA 2026-12-20 (prueba 32, pedido #269):** el aviso dijo «El total sube $120.00: pasa de $180.00 a $300.00»;
  al guardar con un cobro de $50 el pedido quedó en Ir pagando, total $300.00, debe $250.00, y el aviso de éxito dijo «pasó
  de $180.00 a $300.00». El ticket (comprobante de abono) salió a $300.00 sin «Precio de campaña». Un Apartado sin dinero no
  imprime ticket, así que el ticket «con campaña» de antes del cambio no se pudo ver; la prueba 32 ya lo dice.
  Detalle menor visto: el comprobante dice «MÉTODO: N/A» aunque el cobro fue en efectivo.
- ✅ **Políticas:** Términos y condiciones ya lo decía en «Campaña de temporada»; desde el 2026-12-20 también en «Formas de
  pago → Ir pagando».

**R-C2. Ir pagando → Apartado.** Se queda como está: no se vuelve a poner el precio de campaña.

**R-G1. Ganancia.** En todas las pantallas se calcula con el costo del día de la venta (el que se guarda en cada
línea al vender), no con el costo de hoy. Ejemplo: se vendió en $150 con costo de $100 → ganancia $50, aunque después
el costo suba a $120.
- ✅ **Corregido (2026-12-17):** el corte de caja (`cortecaja`, regla R5 de su README) ya usa el costo guardado en la
  línea de la venta del pedido. Si el pedido todavía no tiene venta, usa el costo actual del producto (el que tendría
  si se vendiera hoy). Las ventas devueltas no cuentan.

**R-A1. Abonos en los reportes.** Cada abono cuenta el día que entra el dinero, no el día que se liquida el pedido.
Ejemplo: $300 en abonos en noviembre y la liquidación en diciembre → los $300 cuentan en noviembre.
- 🐞 **Lo que pasaba (revisado 2026-12-18):** la venta a crédito se crea al liquidar (`AbonoServiceImpl`) y los reportes de
  ventas, el dashboard, el reporte de gastos y las gráficas contaban todo el dinero en esa fecha. El corte de caja no va por
  fechas (es lo abierto hoy), así que no le toca.
- ✅ **Decisión del dueño (2026-12-18):** la **ganancia** (y el número de ventas) de un Ir pagando cuenta **completa el día que
  se liquida**; no se reparte entre los abonos. Ejemplo: $300 en noviembre y $200 en diciembre con $200 de ganancia → el dinero
  sale $300 en noviembre y $200 en diciembre; la ganancia, $200 en diciembre.
- ✅ **Programado (2026-12-18, dominio `hexagonal/dineroporfecha`, reglas D1–D7 en su README):** el dinero de cada abono cuenta
  el día que entra; los pagos con saldo a favor no cuentan otra vez; el dinero regresado (salidas) se resta el día que sale.
- ⚠️ **Queda por decidir:** el día del abono es la «Fecha de pago» que se elige en 💳 Dar abono (viene ya con hoy). Si alguien
  pone otro día, el dinero se suma a ese día en los reportes, aunque haya entrado hoy. Se puede dejar así (para capturar abonos
  atrasados) o no dejar elegir un día que no sea hoy. Prueba 30 (botón 🧪) para revisarlo en QA.

**P-A1. Aviso de pedidos atrasados — propuesta del dueño (2026-12-17) 🆕**
En vez de solo cancelar, el admin ve un aviso cuando hay pedidos con días de retraso.
- **Dónde:** junto al sobre ✉️ parpadeante de WhatsApp (`shared/aviso-whatsapp`, se pinta en `app.component.html`
  en todas las páginas; consulta cada 15 s, solo dentro del horario y para quien tiene la pantalla; sonido configurable
  por persona). El nuevo aviso puede seguir ese mismo patrón y abrirse a otros roles desde Gestión de roles.
- **Al tocarlo:** lleva a Pedidos con un filtro «Solo atrasados» ya puesto.
- **Filtro temporal:** ese filtro **no se guarda**. Al salir de la pantalla se quita y la próxima vez Pedidos abre con
  los filtros que la persona tenía guardados. Los filtros que la persona pone a mano se siguen guardando como hoy.
- **Cómo funciona hoy (para diseñarlo):** los filtros de Pedidos se guardan por persona en `preferenciafiltro`
  (pantalla `pedidos-mis-pedidos`) cada vez que cambian (`mis-pedidos.component.ts`, `guardarFiltros`). El filtro
  «Solo atrasados» tiene que aplicarse sin pasar por `guardarFiltros` ni borrar lo guardado; por ejemplo, llegar con
  un parámetro en la URL (`?atrasados=1`) como ya se hace con `pedidoId`.
- **Ya existe un conteo:** el dashboard cuenta «pedidos atrasados» (`GraficasJdbcAdapter.pedidosAtrasados`), pero solo
  los que tienen fecha de recogida vencida, no están entregados y no están cancelados. No existe todavía un filtro de
  atrasados en Pedidos.
- ✅ **Decisión del dueño (2026-12-17):** para los pedidos **sin fecha de recogida** es solo el aviso; no se cancelan
  en automático, el dueño los revisa antes. Se consideran atrasados 2 días después de hechos (fecha de registro).
- ✅ **Decisión del dueño (2026-12-17), pedidos con fecha:** también pasan a solo aviso. **Todos** los pedidos
  Pendiente atrasados salen en el aviso y el dueño los revisa.
- ✅ **Respaldo:** sí queda una cancelación automática, pero **un mes** después (no 2 días). El mes se cuenta desde la
  fecha de recogida si la tiene y, si no, desde la fecha en que se hizo el pedido. Al cancelarse, el stock regresa
  como hoy.
- ✅ **Programado (2026-12-17):** `PedidoCancelacionScheduler` ya cancela al mes, con o sin fecha de recogida; el aviso
  ⏰ cuenta con `GET /v1/pedidos/atrasados/conteo` y abre Pedidos con «Solo atrasados» (no se guarda). Reglas A1–A4 en
  `hexagonal/pedidoatrasado/README.md`.
- ✅ **Rifa (decisión del dueño, 2026-12-17):** la cancelación automática de un mes sigue contando en contra del cliente.

**R-E1. Editar un pedido a crédito ya pagado (decisión del dueño, 2026-12-17).** Se sigue pudiendo editar y **la venta
cambia con él**. Ejemplo: un Ir pagando de $500 se termina de pagar y se crea su venta por $500; si después se le
quita un artículo de $100, el pedido queda en $400 y la venta también tiene que bajar a $400 (sus líneas, total y
ganancia), para que los reportes no muestren $100 que no existen.
- 🐞 **Lo que pasaba (revisado 2026-12-18):** la venta sí cambiaba, pero `AbonoServiceImpl.ajustarTrasEditarArticulos`
  la borraba y creaba otra con la **fecha de la edición**, así que el dinero se movía de día en los reportes. Y si el total
  bajaba, lo pagado de más se quedaba en el pedido (`totalPagado` > total) sin llegar al saldo a favor.
- ✅ **Programado (2026-12-18, decisión del dueño):** si sigue pagado, es la **misma venta con su fecha de pago**; solo
  cambian sus líneas, total y ganancia. Si ya no cubre, la venta se borra y vuelve a deber (como antes). Si sobra dinero,
  quien edita elige, igual que al cancelar (R-D1): **regresarlo** (salida de dinero de hoy, motivo `DINERO_DE_MAS`) o
  **dejarlo a favor** del cliente; si no elige, queda a favor. Lo pagado del pedido es la suma de abonos menos lo que ya
  salió como dinero de más. Endpoint `POST /v1/dinero-devuelto/pedido/{id}/dinero-de-mas`; el detalle del pedido pregunta
  al terminar de editar.

**R-D1. Dinero de un pedido cancelado (decisión del dueño, 2026-12-17).** Al cancelar un pedido que tiene dinero
(abonos de un Apartado o Ir pagando, o un pedido ya pagado), quien cancela **elige** qué pasa con ese dinero:
- **Regresarlo:** se anota como **salida de dinero** ese día (fecha, monto, pedido y quién lo regresó), para que los
  reportes y el corte de caja lo resten.
- **Dejarlo a favor del cliente:** se guarda en el cliente y lo puede usar en su siguiente compra, de cualquier tipo.
Ejemplo: un cliente aparta con $200 y cancela. Si se le regresan, sale una salida de $200 ese día; si no, el cliente
queda con $200 a favor.
- ✅ **Programado (2026-12-17, dominio `hexagonal/dinerodevuelto`, tablas `salida_dinero` y `saldo_a_favor_movimiento`):**
  `AbonoServiceImpl.cancelarPedido` y `PedidoServiceImpl.deletePedidoById` reciben `destinoDinero` y guardan la salida
  o el saldo. Sin elegir, queda a favor (nunca se anota una salida que nadie confirmó). En una venta de mostrador sin
  datos del cliente la cuenta es la de quien vendió, así que ahí solo se puede regresar. El saldo se usa como forma de
  pago `SALDO_A_FAVOR` en los abonos, y la transferencia del Apartado cancelado ahora sale del saldo (ya no se puede
  transferir dos veces ni transferir lo que se regresó).
- ✅ **Pagar con el saldo (2026-12-18):** en 💳 Dar abono, 💵 Liquidar (Mis pedidos), Créditos / Abonos y el detalle del pedido,
  si el cliente del pedido tiene saldo a favor sale «Usar el saldo a favor». Se usa lo que alcance: si no cubre el pago, el resto se
  cobra en efectivo o transferencia (dos renglones del mismo pago, se anulan juntos; R8 de `hexagonal/dinerodevuelto`).
- ✅ **Reportes (2026-12-18, con R-A1):** restan las salidas y no cuentan un abono con saldo como dinero que entra ese día.
- ✅ **Dinero de más al devolver (R-G2, 2026-12-18):** mismo caso de uso que al editar; en un contado cobrado lo pagado baja al total nuevo.
- ✅ **Saldo en una venta de contado (2026-12-20, R12 de `hexagonal/dinerodevuelto`):** en «Cobrar pedido» (Mis pedidos) y en
  Venta directa de contado con un cliente sin registro sale «Usar el saldo a favor». Sale del saldo lo que alcance, sin pasar del
  total, y el resto se cobra en efectivo o transferencia (con tarjeta no deja). Los reportes cuentan la venta sin la parte del
  saldo (D8 de `hexagonal/dineroporfecha`). Prueba 33 🧪.
  ✅ **Probado en QA (2026-12-20, prueba 33):** en Mis pedidos el pedido #274 de $150 de un cliente con cuenta que tenía
  $160 a favor se cobró todo del saldo (le quedaron $10) y quedó Pagado al recargar. En Venta directa de contado se buscó
  a «Prueba 33 SR» en «Sin registro, ya compraron» (`GET /v1/clientes-sin-registro/buscar`), se usaron sus $120 a favor y
  se cobraron $30 en efectivo (venta #175). El reporte del día pasó de $280 a $310 (solo los $30 en efectivo) y de 0 a 2
  ventas. Detalles que quedaron vistos, sin arreglar: cuando todo sale del saldo, «Cobrar pedido» igual pide elegir forma
  de pago para dejar confirmar; y en Venta directa el código de barras con Enter dio «Sin resultados» y por nombre sí salió.

**R-G2. Precio por grupo en una devolución parcial (decisión del dueño, 2026-12-17).** Si el cliente regresa parte de
algo ya entregado o pagado y lo que se queda ya no junta el mínimo del grupo, **se recalcula**: lo que se queda pasa
a su precio normal y se le regresa la diferencia. Es la misma regla que al quitar piezas de un pedido abierto.
Ejemplo: el grupo da 3 piezas a $100 (normal $120). Pagó $300 por 3 y regresa 1: las 2 que se queda pasan a $120
($240), así que se le regresan $60. El dinero que se regresa sigue la regla R-D1 (regresarlo o dejarlo a favor).
- ✅ **Programado (2026-12-18):** «↩ Devolver artículos» reusa `RepreciarPorCantidadAdapter` y deja la misma venta con sus
  líneas nuevas, como R-E1 (dominio `hexagonal/devolucion`). En los reportes, el contado devuelto sigue contando lo que se
  cobró el día de la venta y lo regresado sale el día de la devolución (regla D6 de `MovimientosDeDineroJdbcAdapter`).

**R-P1. Qué precio gana (confirmado por el dueño, 2026-12-17).** Se queda como funciona hoy (`VentaServiceImpl`, ~línea 236):
- **Promoción (combo):** se cobra a su precio de combo; no entra al precio por grupo ni a la campaña, y sus piezas no
  cuentan para el mínimo del grupo.
- **Grupo y campaña:** se cobra el más bajo de los dos y **nunca se suman**. Ejemplo: grupo $100 y campaña $90 → $90.
- **Ir pagando:** nunca lleva precio de campaña (R-C1 y R-C2).

**R-R1. Pedido del cobro de la frase del ramo (decisión del dueño, 2026-12-17).** Sigue **las mismas reglas que
cualquier pedido**: copia del pedido del ramo el comprador (cliente con cuenta o cliente sin registro, como dice
`Utils/CompradorDelPedido`), el nombre de quien recibe y el lugar de entrega. Lo demás (stock, venta al liquidar,
dinero al cancelar) va como en cualquier Apartado. Como es Apartado, **no** sale en el aviso de pedidos atrasados ni se
cancela solo (P-A1 es solo para Pendiente); no lleva fecha de entrega propia, la lleva el ramo.
- ✅ **Corregido (2026-12-17):** `RamoPedidoDetalleServiceImpl.copiarCompradorYEntregaDelPedidoDelRamo` copia del pedido
  del ramo la cuenta, el cliente sin registro, qué datos se muestran, quién recibe, el lugar de entrega (si el pedido
  no lo trae, el que se eligió en el ramo), la dirección con sus coordenadas y referencias, y el punto de encuentro.
  Antes solo copiaba la cuenta y, si el ramo era de un cliente sin registro, el de la frase salía sin comprador.

### 11.5 Resumen: lo que quedó decidido y lo que falta programar (2026-12-17)

Todas las dudas de la tabla 11.2 quedaron resueltas. Lo que ya funciona como decidió el dueño no necesita cambios:
R-F1, R-C2 y R-P1. Lo que falta programar, en el orden sugerido:

| # | Qué | Regla | Dónde |
|---|---|---|---|
| 1 | ✅ Corte de caja con el costo guardado en la línea de la venta (hecho 2026-12-17) | R-G1 | `cortecaja` (R5) |
| 2 | ✅ Aviso de pedidos atrasados y cancelación automática a un mes (hecho 2026-12-17) | P-A1 | `PedidoCancelacionScheduler`, `shared/aviso-whatsapp`, Pedidos |
| 3 | ✅ Pedido de la frase del ramo con comprador y lugar de entrega (hecho 2026-12-17) | R-R1 | `RamoPedidoDetalleServiceImpl.crearPedidoAnticipoFrase` |
| 4 | ✅ Salida de dinero y saldo a favor al cancelar (hecho 2026-12-17); usarlo de contado y restarlo en reportes (probado en QA 2026-12-20) | R-D1 | `hexagonal/dinerodevuelto`, `AbonoServiceImpl`, `PedidoServiceImpl` |
| 5 | ✅ La venta cambia al editar un pedido a crédito ya pagado, con su fecha, y el dinero de más se regresa o queda a favor (hecho 2026-12-18) | R-E1 | `AbonoServiceImpl`, `hexagonal/dinerodevuelto` |
| 6 | ✅ Abonos contados el día que entran en reportes; la ganancia de un Ir pagando, al liquidar (hecho 2026-12-18) | R-A1 | `hexagonal/dineroporfecha`, reportes, dashboard, gráficas |
| 7 | ✅ Devoluciones parciales de un pedido ya cobrado: buenas al stock, dañadas como pérdida a lo que costaron, precio por grupo recalculado y el dinero que sobra se regresa o queda a favor (programado 2026-12-18, probado en QA 2026-12-19) | R-G2 y sección 9 | `hexagonal/devolucion`, `RepreciarPorCantidadAdapter` |
| 8 | ✅ Aviso al pasar de Apartado a Ir pagando con cuánto sube el total; ticket sin «Precio de campaña» y políticas (programado 2026-12-20) | R-C1 | `aviso-ir-pagando-campana.ts`, Detalle del pedido, Liquidar Apartado, Venta directa, Términos |

Los puntos 4, 5 y 7 dependen uno del otro (el dinero de más que queda al editar o devolver usa R-D1), así que
conviene hacerlos juntos. La duda de la sección 9 ya se resolvió: la pérdida por un artículo dañado se cuenta a lo
que costó la pieza (decisión del dueño, 2026-12-18).
