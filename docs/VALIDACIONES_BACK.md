# Validaciones que hace el back — hecho y pendiente

Pedido del dueño (2026-12-16): **toda validación que se agregue o se toque en el front también la
hace el back**, para que nadie se la salte con un script (Postman, curl, la consola del navegador).
Aquí se anota lo que ya valida el back y lo que todavía falta, para hacerlo al final. Lo más nuevo
va arriba en cada lista. Los tests que le faltan a cada cosa están en `148_TESTS_PENDIENTES.md`.

## Ya lo valida el back

| Fecha | Qué | Dónde |
|---|---|---|
| 2026-12-16 | 💲 precio de un artículo: el normal no se cambia ahí; descuento número, hasta 2 decimales, menor al normal | `hexagonal/precio` (R11) |
| 2026-12-16 | Descuento solo a algunas piezas: cada línea del pedido/venta se valida contra el catálogo y el stock se cuenta entre líneas del mismo artículo | `PedidoServiceImpl`, `VentaServiceImpl` (`validarPrecioCatalogo`) |
| 2026-12-16 | Artículo: talla, color, presentación, marca, contenido y descripción sin código (HTML/script) | `TextoSinCodigo`, `VarianteServiceImpl.rechazarTextosConCodigo` |
| 2026-12-16 | Producto: precio de venta mayor a $0 | `ProductosServiceImpl.rechazarSiNoEsMayorACero` |
| 2026-12-16 | Producto: nombre, marca, descripción, color y contenido sin código | `ProductosServiceImpl.validarDatosDelProducto` |
| 2026-12-15 | Grupos de precio por cantidad: nombre sin código y ≤ 100, mínimo entero ≥ 2, producto que exista | `GrupoPrecioCantidad`, `AdministrarGruposService` |
| 2026-12-15 | Producto: código de barras repetido, nombre vacío | `ProductosServiceImpl.guardarProducto` |

## Falta (el front lo valida, el back todavía no)

- [ ] Largo máximo de talla, color y demás textos del artículo: el front pone `maxlength`; revisar si el back lo rechaza con el mismo límite y, si no, agregarlo.
- [ ] Revisar campo por campo el resto de formularios (clientes, gastos, direcciones, chat) contra `TextoSinCodigo`, cuando se toquen.

Regla para quien siga: al tocar una validación del front, agregar la misma en el back, una línea en
la tabla de arriba y su entrada en `148_TESTS_PENDIENTES.md`. Si se queda solo en el front, anotarla
en «Falta».
