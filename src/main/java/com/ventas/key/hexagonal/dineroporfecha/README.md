# Dominio: dineroporfecha (dinero que entra y sale por día) — R-A1, 2026-12-18

El dinero de los reportes cuenta **el día que entra**, no el día que se liquida el pedido (regla R-A1 de
`docs/162_VENTAS_Y_PEDIDOS_COMO_FUNCIONA.md`). **Solo lee.**

## Reglas
- **D1 — Ventas de contado:** una venta de un pedido sin abonos (o sin pedido) cuenta el día de la venta, con su forma de pago
  (y su comisión de terminal, como hoy). Las ventas «Devuelta» no cuentan, salvo que al cancelar quedó anotado qué pasó con su
  dinero (D4): entonces el dinero sí entró ese día y lo resta la salida.
- **D2 — Abonos:** cada abono de un pedido cuenta el día de su `fecha_pago`, con su forma de pago (efectivo,
  transferencia) y sin comisión, aunque el pedido no se haya terminado de pagar. Los pagos con **saldo a favor** no cuentan: ese
  dinero ya entró cuando se pagó el pedido de donde salió el saldo. La venta que se crea al liquidar **no** se cuenta otra vez.
- **D3 — Ventas de crédito viejas sin abonos:** si un Apartado o Ir pagando tiene venta pero ningún abono registrado (datos
  viejos), su venta cuenta como antes, el día de la venta.
- **D4 — Pedidos cancelados:** los abonos de un pedido cancelado cuentan solo si al cancelarlo quedó anotado qué pasó con su
  dinero (`salida_dinero` o `saldo_a_favor_movimiento` con motivo/tipo `CANCELACION`, desde R-D1). Los cancelados antes de eso no
  cuentan, igual que antes.
- **D5 — Salidas:** el dinero que se le regresó al cliente (`salida_dinero`: al cancelar y el dinero de más al editar) se resta el
  día que salió. Neto = entradas − salidas. Lo que se deja a favor no es salida: el dinero se queda en la tienda.
- **D6 — Ganancia y número de ventas no cambian:** siguen saliendo de las ventas por su fecha; la de un Ir pagando cuenta
  completa el día que se liquida (decisión del dueño, 2026-12-18).
- **D8 — Contado pagado con saldo a favor (R12 de dinerodevuelto, 2026-12-20):** a la venta se le resta lo que salió del saldo
  (movimientos `PAGO` menos `PAGO_ANULADO` del pedido): ese dinero ya entró el día que se pagó el pedido que se canceló.
- **D9 — Contado que se pagó con abonos (2026-12-25):** un Ir pagando o Apartado que se terminó de pagar y pasó a contado cuenta
  por sus abonos, cada uno el día que entró; su venta no se cuenta otra vez. Manda que el pedido tenga abonos, no el tipo que tiene
  hoy. Un pedido `Pendiente` con abonos de antes (un contado regresado a «Falta pagar») no cuenta: no está cobrado.
- **D7 — Ambiente sin la migración #29** (`salida_dinero`, `saldo_a_favor_movimiento`): no hay salidas y ningún cancelado cuenta.

## Quién lo usa
- Reportes de ventas diario y mensual (`ReporteVentasServiceImpl`): `totalVenta` = entradas; campos nuevos `salidasDeDinero` y
  `dineroNeto`; por día salen también los días que solo tuvieron abonos o salidas.
- Dashboard (`DashboardServiceImpl`): ventas de hoy y del mes = entradas.
- Reporte de gastos (`GastosServiceImpl`): `totalVentas` = entradas.
- Gráficas (`GraficasJdbcAdapter`): por forma de pago y por mes (y el comparativo del mes) usan las entradas.
- **No cambian:** corte de caja (no va por fechas: es lo abierto hoy), «Cuándo se vende», clientes, ganancia por producto y por
  categoría (van por venta y por línea vendida).

## Dónde está cada cosa
`dominio/modelo` (`EntradaDeDinero`, `DineroDelDia`, `EntradaPorForma`, `DineroDelPeriodo`), `dominio/puerto/{entrada,salida}`,
`aplicacion/servicio/ConsultarDineroPorFechaService` (Java puro), `infraestructura/salida/persistencia/MovimientosDeDineroJdbcAdapter`
(SQL de solo lectura), `infraestructura/config/DineroPorFechaBeans`.
