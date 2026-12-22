# pedidoatrasado — Aviso de pedidos atrasados y cancelación de respaldo (2026-12-17)

Decisión del dueño (P-A1 en `docs/162_VENTAS_Y_PEDIDOS_COMO_FUNCIONA.md`): un pedido **Pendiente** que se atrasa ya no se
cancela a los 2 días. Sale en un aviso para que el dueño lo revise, y solo se cancela si pasa **un mes**.

> Desde el 2026-12-22 los «2 días» y el «un mes» son los valores de fábrica: se cambian en «⚙️ Reglas del negocio» (`DIAS_PARA_ATRASAR_SIN_FECHA`, `MESES_PARA_CANCELAR_PENDIENTE`). `PlazosDePedidoPendiente` recibe el valor como parámetro.

## Reglas (`dominio/modelo/PlazosDePedidoPendiente`)
- **A1 — Atrasado con fecha:** la fecha de recogida ya pasó (antes de hoy, hora de México).
- **A2 — Atrasado sin fecha:** sin fecha de recogida, hecho hace 2 días o más (día de `fecha_hora_registro`, o `fecha_pedido` si no hay hora).
- **A3 — Solo aviso:** el admin ve un aviso con cuántos hay; tocarlo abre Pedidos con «Solo atrasados» (filtro temporal que no se guarda).
- **A4 — Cancelación de respaldo:** un mes después de la fecha de recogida, o de `fecha_pedido` si no tiene. Pasa por
  `IPedidoService.deletePedidoById(id, "TIMEOUT")`: regresa el stock como cualquier cancelación y **sigue contando en contra
  del cliente en la rifa** (decisión del dueño, 2026-12-17).
- Solo cuentan los pedidos con `estado_pedido = 'Pendiente'` que todavía esperan entrega (no entregados ni cancelados).
  Es el mismo criterio que usaba la cancelación automática de antes.

## Dónde está cada cosa
| Pieza | Archivo |
|---|---|
| Reglas y plazos | `dominio/modelo/PlazosDePedidoPendiente` |
| Lista y conteo del aviso | `busquedapedido`: `CuandoSeEntrega.PENDIENTES_ATRASADOS` (`GET /v1/pedidos/buscar?entrega=PENDIENTES_ATRASADOS`) y `GET /v1/pedidos/atrasados/conteo` en `BuscarPedidosController` |
| Cancelación de respaldo | `mis/productos/scheduler/PedidoCancelacionScheduler` (todos los días a las 8:00) |
| Permiso | acción `aviso-atrasados` de la pantalla `pedidos/mis-pedidos` (`migration_accion_aviso_pedidos_atrasados.sql`), dada a `ROLE_ADMIN` |
