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

### 4.3 Cancelación automática ✅
- Solo pedidos de **contado sin cobrar** (`Pendiente`) **con fecha de entrega**.
- Se cancelan **2 días después** de esa fecha, a las **8 de la mañana** (`PedidoCancelacionScheduler`,
  `pedidos.dias-limite-recogida`, por defecto 2).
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

El botón de Venta directa dice siempre **"💰 Cobrar"**. El dueño quiere que diga lo que de verdad pasa
con el dinero:

| Forma de cobro | Qué pasa con el dinero | El botón dice |
|---|---|---|
| Contado | Paga completo | **Cobrar** |
| Apartado sin pago | No entra dinero | **Apartar** |
| Apartado pagado completo (mismo día) | Paga completo | **Cobrar** (o "Apartado pagado" ❓) |
| Ir pagando con adelanto | Entra una parte | **Abonar** |

❓ Que el dueño confirme el texto exacto de cada caso. 🆕 Hay que hacerlo.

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

**Propuesta** (❓ que el dueño la confirme antes de programar, porque toca las cuentas):
- **Pantalla:** al cancelar o recibir de vuelta un pedido, sale la lista de sus artículos. Por cada uno
  se dice cuántas piezas regresan **bien** y cuántas **dañadas**, con una nota.
- **Stock:** las buenas regresan al stock; las dañadas **no**.
- **Dinero:** lo que el cliente haya pagado se maneja como hoy (devolución o saldo a favor). Las piezas
  dañadas quedan registradas como **pérdida** del negocio.
- **Reportes:** una sección de **pérdidas por dañados** (fecha, pedido, artículo, piezas y monto) en
  reportes y corte de caja, para que las cuentas cuadren.
- ❓ La pérdida se cuenta **a lo que costó** la pieza o **a su precio de venta**.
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
