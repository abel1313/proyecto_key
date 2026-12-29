# Dominio: precio

Cambiar el precio de un producto desde la tarjeta de Tienda (botón 💲), sin tener que armar una
promoción ni entrar a editar el producto completo.

## Por qué existe (2026-09-22)

A un producto le bajaron el precio. Como no había forma rápida de cambiarlo, se armó una promoción
solo para eso — y la promoción se registró como **pago en efectivo** cuando el cliente en realidad
iba a ir pagando. El pedido quedó "Entregado" de contado y no se le podían registrar abonos.

## Los tres precios (viven en el producto; un artículo puede tener los suyos)

| Campo | Para qué |
|---|---|
| `precio_costo` | Lo que costó. Nunca se vende a esto. Aquí solo sirve para avisar. |
| `precio_venta` | El normal al cliente. |
| `precio_rebaja` | El precio con descuento. 0 = sin descuento. Es precio de catálogo válido para cobrar. |

## Reglas

- **R1** — El precio normal es obligatorio y mayor a 0.
- **R2** — El descuento va de 0 (sin descuento) hasta el normal. Para cobrar **más**, se sube el
  normal; el descuento nunca puede quedar arriba del normal.
- **R3** — Venderlo por debajo del costo **se permite** (rematar es decisión del negocio), pero la
  respuesta lo marca (`vendeBajoCosto`) para que la pantalla avise.
- **R4** — Cambia el catálogo, no lo ya vendido: pedidos y ventas existentes conservan el precio
  con el que se hicieron.
- **R5** (2026-09-29) — Un artículo puede tener **precio propio** (normal + descuento, siempre los
  dos juntos, con R1 y R2). Sin precio propio usa los del producto. Cambiar el precio del producto
  no pisa a los artículos que tienen el suyo. Para leerlo: `Variantes.precioNormal()` y
  `precioDescuento()`, nunca `getProducto().getPrecioVenta()` directo.
- **R6** — "Usar el del producto" le quita el precio propio al artículo.
- **R7** (2026-09-29) — El descuento **nunca se cobra solo**: se cobra el normal, y el descuento
  únicamente si el admin lo elige (check "Usar" en el carrito, "Otro precio" en el pedido). La
  única excepción es R8.
- **R8** (2026-09-29) — El admin puede **activar el descuento de un artículo** (check "Precio
  descuento" del 💲, columna `variantes.usar_descuento`). Mientras esté activo, el artículo se vende
  al descuento para todos: tienda, carrito, chatbot y pedidos de clientes. Solo se puede activar
  con un descuento > 0 y menor al normal. En el carrito, quitar "Usar" cobra el normal solo en esa
  venta. "Usar el del producto" (R6) lo apaga. Para leerlo: `Variantes.precioACobrar()` y
  `cobraConDescuento()`.
- **R9** (2026-09-30) — El precio con descuento **no viaja en las listas** de artículos, ni para el
  admin: quedaba en el navegador de todo el catálogo aunque nadie lo pidiera. Se consulta uno por
  uno con `GET /v1/precios/articulo/{varianteId}/descuento` (admin o `cambiar-precio`), cuando el
  admin lo destapa, lo aplica o abre el 💲.

- **R10** (2026-12-16, hotfix) — **Descuento solo a algunas piezas.** Un artículo con varias
  piezas (ej. termo $350, stock 2) puede llevar el descuento guardado **sin activarlo** (R8 apagado):
  la tienda sigue en el normal y en la venta el admin lo da solo a las piezas que elija. El pedido
  o la venta llegan con **dos detalles del mismo artículo** (1 × $320 y 1 × $350); cada línea se
  valida contra el catálogo (normal, o descuento si es admin) y el stock se cuenta entre las dos.
- **R11** (2026-12-16) — El 💲 **no cambia el precio normal**: si `precioVenta` no es el que el
  artículo ya tiene → 400 «Aquí no se cambia el precio normal…». El descuento tiene que ser número,
  con hasta 2 decimales y menor al normal (vacío/0 = sin descuento). Lo validan
  `ReglasDePrecio.descuentoValido`, `PreciosDeArticulo.conPrecios` y
  `CambiarPrecioArticuloService.rechazarSiCambiaElNormal`.

## Permiso

Acción `cambiar-precio` de `tienda/buscar` → `migration_accion_tienda_cambiar_precio.sql`.

## Endpoint

- `PUT /v1/precios/articulo/{varianteId}` — body `{ precioVenta, precioRebaja, usarDescuento }`. Solo ese artículo.
- `DELETE /v1/precios/articulo/{varianteId}` — vuelve al precio del producto.
- `GET /v1/precios/articulo/{varianteId}/descuento` — el descuento cobrable de ese artículo (R9).
- `PUT /v1/precios/producto/{productoId}` — el del producto (el front ya no lo usa).

Columnas del precio propio: `variantes.precio_venta` / `precio_rebaja` (`migration_precio_variante.sql`).
Descuento activo (R8): `variantes.usar_descuento` (`migration_usar_descuento_variante.sql`).
