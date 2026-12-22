# carritoguardado — carritos que el admin guarda sin cliente

Pedido del dueño (2026-12-22): *"cuando estoy en el carrito ya elegí los artículos, pero antes de
seguir a la venta directa aún no tengo el cliente… quiero guardar ese carrito y tenerlo en algún
lugar para retomarlo después, y en lo que lo retomo puedo hacer otro carrito y hacer la venta; si el
carrito que guardo tiene un artículo que solo tenía 1 de stock, ya no puedo ponerlo en otro carrito
hasta que lo quite del anterior. Todo esto solo es para administrador."*

Hasta ahora el carrito vivía solo en el navegador (`localStorage`) y no apartaba stock: un Apartado
en Venta directa sí aparta, pero pide cliente.

## Reglas

| # | Regla | Dónde vive |
|---|---|---|
| R1 | Se guarda **sin cliente**. El nombre es opcional (sin nombre: «Carrito sin nombre»), máximo 80; nota opcional, máximo 255. | `CarritoGuardado.nuevo` |
| R2 | Al guardar se **aparta el stock**: se resta del artículo y de su producto, igual que una venta, con los mismos bloqueos y el mismo mensaje si no alcanza o está deshabilitado. Si a una línea no le alcanza, **no se guarda nada** (rollback). | `CarritosGuardadosService.guardar` + `ApartarStockJpaAdapter.apartar` |
| R3 | **Retomar** devuelve las piezas al stock y entrega las líneas para cargarlas en el carrito del navegador; la venta normal las vuelve a restar al cobrar. | `retomar` |
| R4 | **Descartar** devuelve las piezas al stock. | `descartar` |
| R5 | Un carrito se retoma o se descarta **una sola vez** (409 si otra pestaña ya lo hizo): el stock nunca se devuelve dos veces. La fila se bloquea al cerrarla. | `CarritoGuardado.cerrarComo` + `buscarParaCerrar` |
| R6 | El detalle de cada línea (precio, "Usar" descuento, piezas con descuento…) lo arma el front, sin la foto en base64; máximo 4000 caracteres. El precio se vuelve a validar al vender, como en toda venta. | `LineaGuardada` |
| R7 | Solo **ROLE_ADMIN**. Todos los admin ven todos los carritos guardados. | `SecurityConfig` |

**Borrado:** baja lógica. La fila pasa de `GUARDADO` a `RETOMADO` o `DESCARTADO` y se queda.

**Lo que no hace (a propósito, para no tocar la venta):** al retomar, las piezas quedan libres un
momento hasta que se cobra; si alguien más las vende en ese rato, la venta avisa que no hay stock
como siempre. Los combos (promociones) no se guardan.

## Endpoints

`/v1/carritos-guardados` — `GET` (los que siguen guardados), `POST` (201), `POST /{id}/retomar`
(200, con `stockLibre` por línea), `DELETE /{id}` (204). Contrato en `docs/018_CAMBIOS_FRONT.md`.

## Tablas

`carrito_guardado` y `carrito_guardado_linea`, mapeadas por `mis/productos/entity/CarritoGuardadoFila`
y `CarritoGuardadoLineaFila` (Spring solo escanea entidades dentro de `mis/productos`). Migración:
`resources/static/migration_carrito_guardado.sql`.
