# Todas las consultas (GET) de la API

Generado del código el 2026-12-29: 221 consultas. La clave de administrador en **solo lectura** las puede pedir.
No todas sirven para un asistente (imágenes, temas, archivos). La API manda: lo que la clave no tenga permitido contesta 403.
Si se agrega o cambia un endpoint, este archivo hay que regenerarlo.

Van detrás de `$NOVEDADES_JADE_URL`, con el header `X-API-Key`. `{id}` se cambia por el número. Después de `?` van los parámetros que acepta.

## abonos

- `/v1/abonos/reporte/cancelados`
- `/v1/abonos/reporte/estado-cuenta`
- `/v1/abonos/reporte/pagados`
- `/v1/abonos/{pedidoId}`
- `/v1/abonos/{pedidoId}/anulados`

## accion-submenu

- `/v1/accion-submenu/getAll`

## acepta-msi

- `/v1/acepta-msi/articulo/{varianteId}`
- `/v1/acepta-msi/articulos?ids=`
- `/v1/acepta-msi/producto/{productoId}`

## admin

- `/v1/admin/datos-prueba/avance`
- `/v1/admin/datos-prueba/escenarios`
- `/v1/admin/reconciliacion/imagenes/resultado`

## boletoRifa

- `/v1/boletoRifa/estado/{configurarRifaId}`
- `/v1/boletoRifa/porConcursante/{concursanteId}`
- `/v1/boletoRifa/publico/estado/{configurarRifaId}`
- `/v1/boletoRifa/publico/premio/{configurarRifaId}/{premioId}`

## calculos-precio

- `/v1/calculos-precio?nombre=&desde=&hasta=&page=&size=`
- `/v1/calculos-precio/comisiones`
- `/v1/calculos-precio/producto/{productoId}?max=`
- `/v1/calculos-precio/producto/{productoId}/ultimo`

## campanas

- `/v1/campanas`
- `/v1/campanas/activa`
- `/v1/campanas/{id}`
- `/v1/campanas/{id}/reporte`

## carga-imagenes

- `/v1/carga-imagenes/borradores`
- `/v1/carga-imagenes/estado?productoIds=`
- `/v1/carga-imagenes/fallidas`

## carritos-guardados

- `/v1/carritos-guardados`

## catalogo-pagos

- `/v1/catalogo-pagos`

## chat

- `/v1/chat/admin/diagnostico-bot/{sesionId}`
- `/v1/chat/admin/historial/{sesionId}?pagina=&size=`
- `/v1/chat/admin/sesiones`
- `/v1/chat/historial/cliente/{clienteId}?pagina=&size=`
- `/v1/chat/historial/usuario/{usuarioId}?pagina=&size=`
- `/v1/chat/historial/{sesionId}?pagina=&size=`
- `/v1/chat/version`

## chatbot

- `/v1/chatbot/buscar?q=&offset=`

## cinta

- `/v1/cinta/activos`
- `/v1/cinta/promociones-para-ligar`

## clientes

- `/v1/clientes/admin/detalle/{idCliente}`
- `/v1/clientes/buscar?nombre=&page=&size=&activos=`
- `/v1/clientes/buscarPorIdCliente/{idCliente}`

## clientes-sin-registro

- `/v1/clientes-sin-registro/buscar?texto=`

## colores-flor

- `/v1/colores-flor/por-tipo-flor/{tipoFlorId}`

## compartir

- `/v1/compartir/articulo/{id}`

## concursante

- `/v1/concursante/clientesPorMes?mes=`
- `/v1/concursante/elegibles/{configurarRifaId}`
- `/v1/concursante/porRifa/{configurarRifaId}`

## configurarRifa

- `/v1/configurarRifa/activas`
- `/v1/configurarRifa/activas/hoy`
- `/v1/configurarRifa/buscar?desde=&hasta=&tipo=&mesReferencia=`

## configurarRifaVariante

- `/v1/configurarRifaVariante/palabrasClave/{rifaId}`
- `/v1/configurarRifaVariante/porRifa/{rifaId}`

## correos-enviados

- `/v1/correos-enviados?buscar=&desde=&hasta=&resultado=&pagina=&tamano=`

## dashboard

- `/v1/dashboard/accesos?desde=&hasta=&pagina=&size=`
- `/v1/dashboard/graficas/capital-parado?dias=`
- `/v1/dashboard/graficas/clientes?meses=`
- `/v1/dashboard/graficas/comparativo-mes`
- `/v1/dashboard/graficas/cuando-se-vende?dias=`
- `/v1/dashboard/graficas/entregas-por-zona?dias=`
- `/v1/dashboard/graficas/ganancia-por-producto?dias=&limite=`
- `/v1/dashboard/graficas/pedidos-por-estado?dias=`
- `/v1/dashboard/graficas/por-cobrar`
- `/v1/dashboard/graficas/ventas-gastos-mensual?meses=`
- `/v1/dashboard/graficas/ventas-por-forma-pago?desde=&hasta=`
- `/v1/dashboard/resumen`

## datos-legales

- `/v1/datos-legales`

## dinero-devuelto

- `/v1/dinero-devuelto/cliente-sin-registro/{clienteSinRegistroId}`
- `/v1/dinero-devuelto/pedido/{pedidoId}`
- `/v1/dinero-devuelto/salidas?desde=&hasta=`

## dipomex

- `/v1/dipomex/getCodigoPostal/{codigoPostal}`

## entregas-zona

- `/v1/entregas-zona/{lugarEntregaId}/pendientes?desde=&hasta=`

## escaner

- `/v1/escaner/canal`
- `/v1/escaner/canal/codigos?desde=&esperar=&acepta=`
- `/v1/escaner/sesiones/{id}`
- `/v1/escaner/sesiones/{id}/codigos?desde=&esperar=`

## favoritos

- `/v1/favoritos?pagina=&size=`
- `/v1/favoritos/ids`

## fletes

- `/v1/fletes`
- `/v1/fletes/guardados?productoIds=`
- `/v1/fletes/ligas/sin-viaje?productoId=&desde=&hasta=`
- `/v1/fletes/por-producto/{productoId}`
- `/v1/fletes/reportes`
- `/v1/fletes/{id}`
- `/v1/fletes/{id}/reporte`
- `/v1/fletes/{id}/reporte/archivo?formato=`
- `/v1/fletes/{viajeId}/ligas`

## flores

- `/v1/flores/pedidos/frases-pendientes?pagina=&size=`
- `/v1/flores/pedidos/{pedidoId}/detalle`

## ganadorRifa

- `/v1/ganadorRifa/estado/{configurarRifaId}`

## gastos

- `/v1/gastos/buscar?fecha=&fechaInicio=&fechaFin=&categoria=&page=&size=`
- `/v1/gastos/reporte?fechaInicio=&fechaFin=`

## grupos-pedido

- `/v1/grupos-pedido/candidatos?pedidoId=&buscar=&pagina=`
- `/v1/grupos-pedido/por-pedido/{pedidoId}`
- `/v1/grupos-pedido/{grupoId}`

## grupos-precio-cantidad

- `/v1/grupos-precio-cantidad`
- `/v1/grupos-precio-cantidad/producto/{productoId}`
- `/v1/grupos-precio-cantidad/{id}`

## imagenes

- `/v1/imagenes/file/{imagenId}`
- `/v1/imagenes/v3/file/{imagenId}`
- `/v1/imagenes/v3/{idProducto}/imagenes`
- `/v1/imagenes/v3/{id}`
- `/v1/imagenes/v3/{id}/detalle?size=&page=`
- `/v1/imagenes/{idProducto}/imagenes`
- `/v1/imagenes/{productoId}`
- `/v1/imagenes/{productoId}/detalle?size=&page=`

## logos

- `/logos`
- `/logos/activo`
- `/logos/{id}/imagen`

## lugares-entrega

- `/v1/lugares-entrega/{lugarEntregaId}/anillos`

## menu-lateral

- `/v1/menu-lateral/sin-sesion`

## mp

- `/v1/mp/historial?pagina=&size=`
- `/v1/mp/historial/estado/{estado}?pagina=&size=`
- `/v1/mp/historial/mp?desde=&hasta=`
- `/v1/mp/historial/pedido/{pedidoId}?pagina=&size=`

## negocio

- `/v1/negocio/config`
- `/v1/negocio/contactos`
- `/v1/negocio/estado`
- `/v1/negocio/filtros-por-defecto`
- `/v1/negocio/redes-sociales`
- `/v1/negocio/redes-sociales/publico`

## pagos

- `/v1/pagos/iva`
- `/v1/pagos/opciones`
- `/v1/pagos/opciones-estructuradas`
- `/v1/pagos/opciones-por-tipo/{tipoPagoId}`
- `/v1/pagos/tarifas`
- `/v1/pagos/tipos-pago`

## pagos-tarjeta

- `/v1/pagos-tarjeta/pedido/{pedidoId}/meses`

## palabras-clave

- `/v1/palabras-clave/buscar?nombre=&pagina=&size=`

## pedidos

- `/v1/pedidos/atrasados/conteo`
- `/v1/pedidos/buscar?buscar=&formaCobro=&estado=&dinero=&totalDesde=&totalHasta=&registroDesde=&registroHasta=&entrega=&lugarEntregaId=&modoEntrega=&unidos=&soloRamos=&soloConPromocion=&orden=&pagina=&tamano=`
- `/v1/pedidos/buscarClientePedido?buscar=&lugarEntregaId=&tipoPedido=&estadoPedido=&size=&page=`
- `/v1/pedidos/findPedido/{idPedido}/{idCliente}?size=&page=`
- `/v1/pedidos/findPedido/{id}?size=&page=`
- `/v1/pedidos/{id}/detalle`

## precios

- `/v1/precios/articulo/{varianteId}/descuento`

## preferencias-filtro

- `/v1/preferencias-filtro/{pantalla}`

## presentacion

- `/v1/presentacion/imagenes?tipo=`
- `/v1/presentacion/imagenes/todas`
- `/v1/presentacion/imagenes/{id}/imagen`
- `/v1/presentacion/v3/imagenes?tipo=`
- `/v1/presentacion/v3/imagenes/todas`
- `/v1/presentacion/v3/imagenes/{id}/imagen`

## productos

- `/v1/productos/admin/categorias`
- `/v1/productos/admin/diagnostico-imagenes/{productoId}`
- `/v1/productos/admin/filtrar?nombreOCodigo=&conStock=&conImagenes=&habilitado=&codigoGenerado=&todosLosCodigos=&fechaDesde=&fechaHasta=&categoria=&sinCategoria=&stockPrimero=&size=&page=`
- `/v1/productos/admin/no-habilitados?size=&page=`
- `/v1/productos/admin/sin-articulos/reporte`
- `/v1/productos/admin/sin-stock?size=&page=`
- `/v1/productos/admin/sin-variantes/reporte`
- `/v1/productos/buscarNombreOrCodigoBarra?size=&page=&nombre=&todos=`
- `/v1/productos/findById/{id}`
- `/v1/productos/obtenerProductos?size=&page=`

## productos-eje

- `/v1/productos-eje/data`

## promociones

- `/v1/promociones/activas?pagina=&size=`
- `/v1/promociones/admin?pagina=&size=`
- `/v1/promociones/correo/elegibles`

## qr-destinos

- `/v1/qr-destinos`
- `/v1/qr-destinos/publico`

## ramos-armados

- `/v1/ramos-armados/activos?pagina=&size=`
- `/v1/ramos-armados/admin?pagina=&size=`

## redes-sociales

- `/v1/redes-sociales/facebook/webhook?modo=&tokenRecibido=&challenge=`
- `/v1/redes-sociales/hashtags-default`
- `/v1/redes-sociales/tiktok/conexion`
- `/v1/redes-sociales/tiktok/estado/{publishId}`
- `/v1/redes-sociales/tiktok/url-autorizacion?redirectUri=&state=`
- `/v1/redes-sociales/tiktok/videos`
- `/v1/redes-sociales/tiktok/whoami`

## reglas-negocio

- `/v1/reglas-negocio`
- `/v1/reglas-negocio/publicas`

## reportes

- `/v1/reportes/corte-caja?zonaId=&desde=&hasta=&pago=&entrega=`
- `/v1/reportes/revision-ventas?desde=&hasta=`
- `/v1/reportes/ventas/cliente/{clienteId}`
- `/v1/reportes/ventas/diario?fecha=`
- `/v1/reportes/ventas/mensual?mes=`
- `/v1/reportes/ventas/por-categoria?desde=&hasta=&categoria=&sinCategoria=&productoIds=&vista=&pagina=&size=`
- `/v1/reportes/ventas/por-categoria/generados?max=`
- `/v1/reportes/ventas/por-categoria/generados/{id}`
- `/v1/reportes/ventas/por-categoria/generados/{id}/archivo`
- `/v1/reportes/ventas/productos-mas-vendidos?desde=&hasta=&limite=`
- `/v1/reportes/ventas/promociones?desde=&hasta=`

## resenas

- `/v1/resenas/articulo/{varianteId}?pagina=&size=`
- `/v1/resenas/articulo/{varianteId}/resumen`
- `/v1/resenas/mis-resenas?pagina=&size=`
- `/v1/resenas/variante/{varianteId}?pagina=&size=`
- `/v1/resenas/variante/{varianteId}/resumen`

## rifa

- `/v1/rifa/getRifasPorHora?inicio=&fin=&palabraRifa=`
- `/v1/rifa/listConcursantes/{configurarRifaId}`

## rifas

- `/v1/rifas/{rifaId}/boletos-agrupados`

## stock

- `/v1/stock/admin/descuadrados`
- `/v1/stock/producto/{productoId}`

## submenu

- `/v1/submenu/porMenu/{menuId}`

## tema-variable

- `/v1/tema-variable/activo`

## usuarios

- `/v1/usuarios/buscarClientePorIdUsuario/{idUsuario}`
- `/v1/usuarios/getAllPage?buscar=&page=&size=&activos=`
- `/v1/usuarios/mi-menu`
- `/v1/usuarios/permisos`
- `/v1/usuarios/roles`
- `/v1/usuarios/{id}/cambio-correo-pendiente`
- `/v1/usuarios/{usuarioId}/submenus/efectivos`
- `/v1/usuarios/{usuarioId}/submenus/escritura/excepciones`
- `/v1/usuarios/{usuarioId}/submenus/excepciones`

## variantes

- `/v1/variantes/admin/diagnostico-imagenes/{varianteId}`
- `/v1/variantes/admin/filtrar?nombreOCodigo=&conStock=&conImagenes=&habilitado=&codigoGenerado=&todosLosCodigos=&fechaDesde=&fechaHasta=&talla=&color=&marca=&precioMin=&precioMax=&categoria=&pagina=&size=`
- `/v1/variantes/admin/sin-stock?pagina=&size=`
- `/v1/variantes/buscar?termino=&pagina=&size=`
- `/v1/variantes/buscar-filtrado?termino=&precioMin=&precioMax=&talla=&color=&marca=&categoria=&pagina=&size=`
- `/v1/variantes/filtros-disponibles`
- `/v1/variantes/para-pedido?termino=&pagina=&size=`
- `/v1/variantes/imagenes/{varianteId}`
- `/v1/variantes/imagenes/{varianteId}/paginado?pagina=&size=`
- `/v1/variantes/porProducto/{productoId}`
- `/v1/variantes/porProducto/{productoId}/paginado/resumen?pagina=&size=`
- `/v1/variantes/v3/imagenes/{varianteId}`

## ventas

- `/v1/ventas/buscar?fecha=&fechaInicio=&fechaFin=&page=&size=`
- `/v1/ventas/getTotalVentas`

## whatsapp

- `/v1/whatsapp/conversaciones?pagina=&size=`
- `/v1/whatsapp/conversaciones/por-telefono/{telefono}`
- `/v1/whatsapp/conversaciones/{id}`
- `/v1/whatsapp/conversaciones/{id}/mensajes?pagina=&size=`
- `/v1/whatsapp/pendientes`
- `/v1/whatsapp/plantillas`
- `/v1/whatsapp/simulador/catalogo?q=&max=`
- `/v1/whatsapp/ventas-en-curso`
- `/v1/whatsapp/webhook?modo=&tokenRecibido=&challenge=`
