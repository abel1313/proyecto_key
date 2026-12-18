# Dominio `devolucion` — devolver artículos de un pedido ya cobrado

Regla R-G2 y sección 9 de `docs/162_VENTAS_Y_PEDIDOS_COMO_FUNCIONA.md` (2026-12-18). Antes, un pedido cobrado no se
podía tocar: el − del detalle rechaza un contado «Entregado» y solo baja el total de un crédito. Ahora el cliente puede
regresar parte de lo que se llevó.

## Reglas (viven en `dominio/modelo/PedidoADevolver` y `NotaDeDevolucion`)

| # | Regla |
|---|---|
| D1 | Solo se devuelve de un contado cobrado (estado «Entregado») o de un Apartado / Ir pagando liquidado («PAGADO»). Uno que se sigue pagando se edita con el − de siempre. |
| D2 | Por línea: piezas **buenas** (vuelven al stock del artículo, del producto y del color de flor) y **dañadas** (no vuelven). Ninguna negativa; una línea no sale dos veces; no más piezas de las que tiene. |
| D3 | Una pieza dañada es **pérdida a lo que costó** (decisión del dueño, 2026-12-18): el costo de su línea en la venta; si el pedido no tiene venta, el costo del producto. Se guarda en `pieza_danada` con el día de la tienda. |
| D4 | Una promoción se devuelve completa (todas sus líneas, todas sus piezas): el precio de combo existe porque se llevan juntas. |
| D5 | No se devuelve todo el pedido: para eso se cancela. |
| D6 | El pedido baja, se vuelve a calcular el precio por cantidad con lo que quedó (`RepreciarPorCantidadPort`) y la **misma venta** (mismo id y fecha) se queda con las líneas de ahora, con el costo con el que se vendió cada artículo. |
| D7 | Lo que el cliente pagó de más se resuelve con el caso de uso del dinero de más (R-E1): regresarlo (salida de dinero de hoy) o dejarlo a favor; sin elegir, a favor; sin datos del cliente, solo regresarlo. Después, lo pagado del pedido baja a su total. |
| D8 | La nota es opcional, hasta 200 letras y sin código (regla del 2026-12-16). |
| D9 | Todo pasa en una sola transacción (`DevolucionEnTransaccion`): si algo falla, no queda nada a medias. |

## Reportes

- **Dinero que entró** (R-A1, `dineroporfecha`): al contado devuelto se le suma de vuelta su dinero de más (regla D6 de
  `MovimientosDeDineroJdbcAdapter`): ese día sí entró lo cobrado, y lo regresado sale como «Dinero regresado» el día de la devolución.
- **Pérdida por dañados**: `ReporteDiarioDto.perdidaPorDanados` y `ReporteMensualDto.perdidaPorDanados` (también por día),
  desde `DevolverArticulosCasoUso.perdidaPorDia`. Sin la tabla, cero.

## Endpoint y permiso

- `POST /v1/devoluciones/pedido/{pedidoId}` — body `{ lineas: [{ detalleId, buenas, danadas }], nota, destinoDinero }`.
- Acción `devolver-articulos` de Mis pedidos (solo ROLE_ADMIN de arranque). Migración #30 `migration_devolucion_parcial.sql`,
  que también crea `pieza_danada`. Sin la migración, las piezas buenas sí se devuelven y las dañadas se rechazan con aviso.

## Piezas

- Modelo: `PedidoADevolver`, `LineaDevolvible`, `PiezasADevolver`, `PiezasDeLinea`, `PiezaDanada`, `NotaDeDevolucion`,
  `DineroDeLaDevolucion`, `ResultadoDevolucion`.
- Puertos de salida: `PedidoParaDevolverPort` (JPA: pedido, stock, venta), `PiezasDanadasPort` (JDBC), `DineroSobranteEnDevolucionPort`
  (usa `DineroDeMasCasoUso` de `dinerodevuelto`).
- Prueba 🧪 31 (`PrepararPruebaService.prueba31`).
