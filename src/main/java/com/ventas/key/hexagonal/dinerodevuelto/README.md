# Dinero devuelto (R-D1 de `docs/162_VENTAS_Y_PEDIDOS_COMO_FUNCIONA.md`)

Qué pasa con el dinero que ya pagó el cliente cuando se cancela su pedido. Decisión del dueño (2026-12-17): quien cancela
elige **regresarlo** (queda una salida de dinero ese día) o **dejarlo a favor** del cliente para su siguiente compra.

## Reglas

| # | Regla | Dónde |
|---|---|---|
| R1 | Dinero en juego: Apartado / Ir pagando = lo pagado; Ir pagando que ya se llevó la mercancía y no está pagado = 0 (es pérdida); contado entregado = el total; contado pendiente = 0 | `PedidoACancelar.dineroDelCliente` |
| R2 | Sin dinero en juego no se guarda nada | `DecisionDelDinero.decidir` |
| R3 | Quien cancela elige: REGRESARLO o DEJARLO_A_FAVOR | `DestinoDelDinero` |
| R4 | Si no elige, queda a favor: nunca se anota una salida que nadie confirmó | `DecisionDelDinero.decidir` |
| R5 | Solo se deja a favor si hay dueño: el cliente sin registro, o la cuenta si es de un cliente (`ROLE_USUARIO`). En una venta de mostrador sin datos del cliente la cuenta es de quien vendió: ahí solo se regresa | `DecisionDelDinero`, `PedidoACancelarDesdeEntidad` |
| R4b | Si nadie eligió y no hay dueño (cancelador automático, ramo del cliente, reinicio de una prueba 🧪), no se anota nada y el mensaje lo dice. Sin esto esas cancelaciones fallaban con «no se pueden dejar a su favor» | `DecisionDelDinero.decidir` |
| R6 | El saldo nunca queda negativo | `SaldoAFavor.exigirQueAlcance` |
| R8 | Un abono puede salir completo del saldo, completo en efectivo o transferencia, o una parte de cada uno (`montoConSaldo`). Las dos partes se guardan con la misma referencia (`pago_ref`), así «Anular» quita las dos y regresa al saldo lo que salió de él. Así se liquida un Apartado con lo que el cliente tiene a favor más lo que falte | `AbonoConSaldo`, `AbonoServiceImpl.registrarAbono` |
| R7 | Transferir desde un Apartado cancelado: lo que pagó ese pedido, sin pasar del saldo; nada si se regresó o ya se usó | `SaldoAFavorService.disponibleParaTransferir` |
| R9 | Dinero de más (R-E1 de la doc 162): si al editar un Apartado o Ir pagando su total queda abajo de lo pagado, la diferencia se regresa (salida con motivo `DINERO_DE_MAS`) o se deja a favor (movimiento `DINERO_DE_MAS`). Sin elegir, a favor; sin elegir y sin dueño, error que pide regresarlo. Mismas reglas que R2–R5 | `PedidoConDineroDeMas`, `DineroDeMasService` |
| R10 | Lo pagado de un pedido = sus abonos menos lo que ya salió como dinero de más. No se anula un pago si el pedido quedaría pagado en negativo | `AbonoServiceImpl.ajustarEstadoALosAbonos`, `revisarQueNoQuedePagadoNegativo` |
| R11 | «Ya se regresó el dinero de este pedido» (R7) solo cuenta la salida de la cancelación, no la del dinero de más | `SalidasDeDineroJdbcAdapter.hayDelPedido` |
| R12 | Venta de contado pagada con el saldo (`montoConSaldo` en Cobrar pedido y en Venta directa): una parte o todo sale del saldo (movimiento `PAGO` del pedido), sin pasar del total ni del saldo; lo que falta se cobra en efectivo o transferencia, nunca con tarjeta (no hay forma de cobrar en la terminal solo una parte). Solo en contado: en Apartado o Ir pagando el saldo se usa al abonar (R8). Sin dueño, error. En los reportes la venta cuenta sin lo que salió del saldo (D8 de dineroporfecha) | `PagoDeContadoConSaldo`, `SaldoAFavorService.pagarContadoCon`, `ContadoConSaldoAFavor` |

Se revisa **antes** de tocar el stock (`revisar`) y se guarda dentro de la misma transacción de la cancelación.

## Tablas

`salida_dinero` y `saldo_a_favor_movimiento` (`migration_dinero_al_cancelar.sql`), con JDBC. Sin ellas todo sigue como
antes y el mensaje avisa que no quedó registro.

## Pendiente

- Cancelar un contado que se pagó en parte con saldo: hoy todo su total cuenta como dinero del cliente (R1); si se elige regresarlo,
  sale como dinero regresado también la parte que vino del saldo. Falta decidir si esa parte vuelve al saldo.
- Regresar en efectivo, después, un saldo que se dejó a favor.
- El dinero de más en una devolución parcial (R-G2). El de editar un pedido pagado (R-E1) ya está (R9).
