# Reglas de negocio: quién es el comprador y SQL directo que cambia pedidos

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

## Regla — quién es el comprador de un pedido: el nombre de la venta primero (2026-10-13)

El dueño lo pidió dos veces (2026-09-22 en Mis pedidos y 2026-10-13 en Entregas por zona): *"se tiene que
tomar primero el nombre que se puso en la venta, y si no hay, entonces el de quien hizo la venta"*.

La Venta directa sin registrar al cliente guarda dos cosas en el pedido: la **cuenta del administrador**
que atendió (`cliente_id`; el pedido necesita una) y el **nombre escrito** (`nombre_receptor`). La cuenta
del admin **nunca** es el comprador. El orden es siempre:

1. cliente sin registro (`cliente_sin_registro`) → 2. nombre escrito (`nombre_receptor`) → 3. cuenta (`cliente`).

En Java hay **una sola implementación**: `Utils/CompradorDelPedido` (`nombre`, `nombreDelTitular`,
`correo`, `telefono`). Cualquier pantalla, reporte, ticket o correo que necesite "el nombre del cliente de
un pedido" **la usa**; no se vuelve a escribir un `if (pedido.getCliente() != null)` a mano. En SQL el
equivalente es `COALESCE(csr.nombre_persona, NULLIF(TRIM(p.nombre_receptor), ''), c.nombre_persona)`. El
correo y el teléfono, en cambio, **no** caen a los de la cuenta cuando la venta trae un cliente sin registro
(el aviso o el comprobante le llegaría a quien atendió). Una búsqueda por nombre de cliente busca también en
`nombre_receptor`.

Al probar algo así, la prueba usa **los mismos datos que la pantalla**
(`EscenariosPruebaPort.ventaDirectaConNombreEscrito()`, R22 de `datosprueba`): con un cliente sin registro
el pedido no lleva la cuenta del admin y el fallo no se reproduce.

---

## Regla — SQL directo que cambia pedidos: avisar al caché de Mis pedidos (2026-10-14)

La lista de Mis pedidos (`GET /v1/pedidos/buscar`) se guarda en Redis con una **versión** que sube con
cada cambio (R18 de `hexagonal/busquedapedido/README.md`). Los cambios por JPA y las peticiones POST/PUT/
PATCH/DELETE que salen bien ya suben la versión solos. **Lo que Hibernate no ve es el SQL directo**
(`JdbcTemplate`, `NamedParameterJdbcTemplate`, y cualquier `@Modifying @Query` — JPQL o nativo: un
`UPDATE Cliente c SET …` masivo tampoco dispara el listener). El interceptor de peticiones lo cubre solo
cuando entra por una petición que no sea `/auth/`, `/chatbot/` ni de filtros; un job `@Scheduled`, un
listener de Rabbit o un webhook no lo cubre nadie.

**Regla:** todo SQL directo que cambie algo que se ve en la tarjeta de Mis pedidos o que usan sus filtros
(`pedidos`, `detalle_pedidos`, `abono_pedido`, `grupo_pedido`, `grupo_pedido_miembro`, nombre/correo/
teléfono de `clientes` y `clientes_sin_registro`, `lugares_entrega`, nombre de `producto`) llama
`VersionDeListasDePedidos.subirAlConfirmar("motivo")` justo después del `UPDATE`/`INSERT`/`DELETE`. Si no,
la pantalla puede enseñar el saldo o el estado viejo hasta 120 s. Ya lo hacen:
`PedidosParaEntregarJdbcAdapter` (Entregado), `ClienteServiceImpl.verificarCorreo` y
`UsuarioVerificacionService` (correo del cliente, que entran por `/auth/`). No hace falta en lo que no sale
en la tarjeta (el stock de `producto`, códigos de verificación, huérfanos de `clientes_sin_registro`).

El caché se apaga sin tocar código con `pedidos.lista.cache.habilitado=false` (variable de entorno
`PEDIDOS_LISTA_CACHE_HABILITADO=false` en el deployment). No limpiar "solo la de Ir pagando" ni ninguna
otra parte: la versión invalida todo junto a propósito (R18).


