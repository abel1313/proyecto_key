# Tablas: trampas de nombres e inventario

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

## Regla — toda tabla nueva se anota aquí

Cada vez que se cree una tabla, se agrega a la lista de abajo **en el mismo cambio** que
la crea. Sin eso, la única forma de saber qué tabla usa una entidad es abrir el `@Table`
de cada `@Entity` a mano.

**Anotar siempre:** nombre real de la tabla, para qué es, y **qué `@Entity` la mapea** —
porque varias no coinciden en el nombre (`Imagen` → `imagenes_copy`, no `imagenes`).

### ⚠️ Trampa: nombres que no coinciden con la entidad

| Entidad Java | Tabla real | Ojo con |
|---|---|---|
| `Imagen` | **`imagenes_copy`** | existe también `imagenes` — es la vieja, **no se usa** |
| `ProductoImagen` | **`producto_imagen_copy`** | existe también `producto_imagen` — vieja, **no se usa** |
| `GrupoPrecioCantidadEntidad` / `GrupoPrecioCantidadProductoEntidad` | `grupo_precio_cantidad` / `grupo_precio_cantidad_producto` | los nombres coinciden; el dominio vive en `hexagonal/preciocantidad` (las entidades JPA están en `mis/productos/entity` porque el escaneo de JPA solo cubre ese paquete). `producto_id` es único: un producto, un grupo |
| `CampanaEntidad` / `CampanaProductoEntidad` | `campana` / `campana_producto` | los nombres coinciden; el dominio vive en `hexagonal/campana` (entidades en `mis/productos/entity` por el escaneo de JPA). Una sola campaña encendida a la vez (lo cuida `CampanasJpaAdapter.activarSola`); `(campana_id, producto_id)` único |
| `CompraLoteEntidad` / `CompraLoteGastoEntidad` / `CompraLoteProductoEntidad` | `compra_lote` / `compra_lote_gasto` / `compra_lote_producto` | los nombres coinciden (y `venta_detalle_lote`, sin entidad: se lee y escribe con JDBC en `LigasDeVentaJdbcAdapter` para que un fallo no tire la venta); el dominio vive en `hexagonal/flete` (viajes de compra y su flete, solo ROLE_ADMIN). OJO: NO es `lotes_productos` (`LotesProductos`, precio + stock por producto, sin uso en la lógica de negocio) |
| `ReporteGeneradoEntidad` | `reporte_generado` | los nombres coinciden; el dominio vive en `hexagonal/reportecategoria` (reporte por categoría / productos elegidos, solo ROLE_ADMIN) |
| `CampanaPersonaEntidad` / `CampanaPersonaPedidoEntidad` | `campana_persona` / `campana_persona_pedido` | persona con código (uuid único, teléfono guardado con los últimos 10 dígitos, `cliente_id` / `cliente_sin_registro_id` del cliente de su primera compra) y la liga persona↔pedido↔campaña. La meta ya NO usa el monto de la liga: se calcula al vuelo con lo pagado (ventas de contado y abonos) entre las fechas de la campaña. Ids simples, FKs en la migración |
| (sin entidad: JDBC en `SalidasDeDineroJdbcAdapter` / `SaldoAFavorJdbcAdapter`) | `salida_dinero` / `saldo_a_favor_movimiento` | dinero al cancelar un pedido (R-D1, 2026-12-17; dominio `hexagonal/dinerodevuelto`). `salida_dinero`: lo que se le regresó al cliente (fecha de la tienda, monto, pedido, quién). `saldo_a_favor_movimiento`: renglones del saldo a favor, con signo (+ al cancelar, - al pagar o transferir con él), de un cliente con cuenta **o** sin registro (CHECK: uno de los dos). Migración `migration_dinero_al_cancelar.sql` |
| (sin entidad: JDBC en `PiezasDanadasJdbcAdapter`) | `pieza_danada` | piezas que el cliente regresó dañadas al devolver artículos de un pedido ya cobrado (R-G2, 2026-12-18; dominio `hexagonal/devolucion`). No vuelven al stock; `perdida` = `costo_unitario` × `cantidad` (lo que costó, decisión del dueño) y sale en Reportes como «Pérdida por dañados» el día de la tienda (`fecha`). Llave a `pedidos`; CHECK cantidad > 0. Migración #30 `migration_devolucion_parcial.sql` |
| `ProductoCalculoPrecioEntidad` | `producto_calculo_precio` | un cálculo de precio del producto (costos por pieza, comisión de tarjeta elegida, margen, precio calculado vs. cobrado). Las reglas (ganancia y margen real) viven en `hexagonal/calculoprecio/dominio`; el último registro del producto es el vigente. Id simple, FK en la migración |
| `DetallePedidoPrecioGrupo` | `detalle_pedido_precio_grupo` | el id de la fila es el de la línea (`detalle_pedidos.id`), no se genera. La entidad de la línea (`DetallePedido`) no cambia: lleva un campo `@Transient precioAntesDeGrupo` que solo viaja del cobro al guardado |
| `WhatsappClienteEntidad` / `WhatsappMensajeEntidad` | `whatsapp_cliente` / `whatsapp_mensaje` | los nombres coinciden; el dominio vive en `hexagonal/whatsapp` (entidades en `mis/productos/entity` por el escaneo de JPA). **Todas las fechas están en UTC.** `whatsapp_mensaje.wa_message_id` es único (no se procesa dos veces el mismo mensaje de Meta). Tablas `utf8mb4` por los emojis. Alta: `migration_whatsapp_cloud.sql` |
| _(sin entidad)_ `VentasEnCursoJdbcAdapter` | `whatsapp_venta_en_curso` | artículos confirmados por el cliente en su venta en curso del bot (R24): `cliente_id` → `whatsapp_cliente` (ON DELETE CASCADE), `variante_id` SIN llave foránea a propósito, único `(cliente_id, variante_id)`. No descuenta stock. Fechas UTC. Alta: `migration_whatsapp_venta_en_curso.sql` |
| _(sin entidad)_ `EstadoDeCompraJdbcAdapter` | `whatsapp_estado_compra` | estado de la compra del bot por conversación y clave (carrito mostrado, identidad, forma de pago, confirmaciones, borrador del resumen), valor JSON: `cliente_id` → `whatsapp_cliente` (ON DELETE CASCADE), único `(cliente_id, clave)`. Fechas UTC. Alta: `migration_whatsapp_estado_compra.sql` |
| `ImagenPresentacion` | `imagen_presentacion` | la columna se llama `url_imagen` pero el campo Java es `nombreArchivo` |
| `Usuario` | **`usuario_modificacion`** | existe también `usuarios` — una FK a un usuario va a `usuario_modificacion(id)` |

Además, en `imagenes_copy` la columna **`base_64` guarda el NOMBRE DEL ARCHIVO**, no
base64 — nombre heredado de cuando sí se guardaba el binario en la BD.

### Inventario (83 tablas, `inventario_key_qa` al 2026-10-21)

**Productos y catálogo**
`producto` · `variantes` · `codigo_barras` · `palabra_clave` · `lotes_productos` · `favorito` · `resena`

**Imágenes**
`imagenes_copy` (entidad `Imagen`) · `producto_imagen_copy` (entidad `ProductoImagen`) · `variante_imagen` · `imagen_presentacion` · `logo`
*Muertas:* `imagenes` · `producto_imagen`
*Backups:* `producto_imagen_copy_bkp_20260811` · `variante_imagen_bkp_20260811`

**Ventas y pedidos**
`ventas` · `detalle_venta` · `detalle_venta_variantes` (columna `tipo_precio`: a qué precio se vendió la línea) · `pedidos` · `detalle_pedidos` · `abono_pedido` · `abono_pedido_anulado` (entidad `AbonoPedidoAnulado`: pagos anulados con su motivo; los sacó de `abono_pedido`) · `grupo_pedido` (entidad `GrupoPedido`) · `grupo_pedido_miembro` (entidad `GrupoPedidoMiembro`) · `detalle_pagos` · `tipo_pago` · `pagos_y_meses` · `meses_intereses` · `iva_terminal` · `tarifa_terminal` · `mp_payment_intent` · `carrito_guardado` (entidad `CarritoGuardadoFila`: carritos que el admin guardó sin cliente; estado GUARDADO/RETOMADO/DESCARTADO, nunca se borra; dominio `carritoguardado`, 2026-12-22) · `carrito_guardado_linea` (entidad `CarritoGuardadoLineaFila`: artículo, piezas apartadas y la línea del carrito en JSON)

**Clientes**
`clientes` · `clientes_sin_registro` · `direcciones` · `codigo_postal` (entidad `CodigoPostalGuardado`: códigos postales ya consultados al servicio externo, con municipio, estado y colonias en JSON; dominio `codigopostal`)

**Usuarios, roles y permisos**
`usuarios` · `usuarios_roles` · `roles` · `permisos` · `usuario_permiso` · `rol_permiso` · `menu` · `submenu` · `usuario_submenu` · `rol_submenu` · `rol_submenu_escritura` · `usuario_submenu_escritura` (entidad `UsuarioSubmenuEscritura`: ✏️ Editar dado o quitado a una sola persona, encima de su perfil; 2026-12-14) · `accion_submenu` · `rol_accion` · `historial_acceso` · `sesion_refresh` · `usuario_modificacion` (entidad `Usuario`) · `preferencia_filtro` (entidad `PreferenciaFiltro`: filtros guardados de cada persona del personal en tienda/buscar y productos/buscar, dominio `preferenciafiltro`)

**Flores eternas**
`ramo_armado` · `ramo_armado_accesorio` · `ramo_pedido_detalle` · `ramo_pedido_detalle_color` · `accesorio_ramo` · `tipo_flor` · `color_flor` · `cantidad_flor_valida` · `frase_liston_predefinida` · `lugares_entrega` · `lugar_entrega_anillo`

**Rifas**
`configurar_rifa` · `configurar_rifa_variante` · `boletos_rifa` · `boleto_rifa_url_compartido` · `concursantes` · `ganador_rifa` · `historial_rifa_variante`

**Chat**
`chat_sesion` · `chat_mensaje`

**Pago con tarjeta** (rama `feature/pago-tarjeta`)
`pago_tarjeta_intento` (entidad `PagoTarjetaIntento`) · `pago_tarjeta_devolucion` (entidad `PagoTarjetaDevolucion`)

**Marketing y redes**
`promociones` · `promocion_detalle` · `cinta_promocion` (entidad `CintaPromocion`; desde 2026-12-16 con `explicacion`, `campana_id` y `grupo_precio_id`, ver `migration_cinta_promocion_ligas.sql`) · `hashtags_default` · `publicacion_social` · `comentario_social` · `comentario_pausa` · `mensaje_directo_social` (entidad `MensajeDirectoSocial`) · `mensaje_directo_pausa` (entidad `MensajePausa`) · `tiktok_token` · `qr_destino`

**API keys y correos** (2026-12-29)
`api_key` (entidad `ApiKeyFila`: clave de un asistente externo; solo su SHA-256 y últimos 4; `rol_id` → `roles` sin llave foránea; dominio `hexagonal/apikey`) · `api_key_bitacora` (entidad `ApiKeyBitacoraFila`) · `correo_enviado` (entidad `CorreoEnviadoFila`: destinatario, asunto y resultado, nunca el contenido; dominio `hexagonal/correoenviado`)

**Configuración y negocio**
`configuracion_negocio` · `datos_legales_negocio` (sin entidad: `DatosLegalesJdbcAdapter`, una fila con id = 1, dominio `datoslegales`) · `tema_variable` · `tema_variable_bkp_20261001` (respaldo de `tema_variable` antes del diseño Jade, lo crea `migration_tema_jade.sql`; sin entidad) · `gastos_surtir` · `inversion` · `regla_negocio` (entidad `ReglaNegocioFila`: reglas de «⚙️ Reglas del negocio» que el admin cambió; sin fila = valor de fábrica; dominio `reglasnegocio`, 2026-12-22)

