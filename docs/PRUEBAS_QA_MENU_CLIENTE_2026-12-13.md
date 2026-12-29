# Pruebas QA — menú por menú con la cuenta de cliente (2026-12-13)

Documento 2 de las pruebas con sesión. El 1 fue
[PRUEBAS_QA_SESION_CLIENTE_RUTAS_2026-12-12.md](PRUEBAS_QA_SESION_CLIENTE_RUTAS_2026-12-12.md)
(rutas y API). Este recorre la app **como la usa un cliente normal**, un menú a la vez.

- **Ambiente:** QA (`qa.shop.novedades-jade.com.mx`), navegador.
- **Cuenta:** la de cliente de prueba `qa.reg.03` (rol cliente, sin permisos de admin).
  La contraseña no se escribe en ningún documento.
- **Qué se busca en cada menú:** que haga lo que tiene que hacer y que **no** deje hacer lo que
  no le toca a un cliente.
- **Lo que no se hace en estas pruebas:** pagar, confirmar pedidos de verdad ni aceptar términos
  por el cliente. Donde haga falta, se llega hasta el paso anterior y se anota.
- **Resultados:** [RESULTADOS_PRUEBAS_QA_MENU_CLIENTE_2026-12-13.md](RESULTADOS_PRUEBAS_QA_MENU_CLIENTE_2026-12-13.md),
  con cada prueba en la forma «Se tenía que hacer / Se hizo / Se encontró».
- **Después:** los mismos menús con una cuenta de admin (documento aparte).

## Orden de los menús

| # | Menú | Debe hacer | No debe dejar |
|---|---|---|---|
| 1 | 🏠 Inicio | Mostrar logo, nombre y botones «Ver la tienda» y «Promociones»; ligas del pie (aviso de privacidad, términos, eliminar mis datos); verse bien en modo claro y oscuro | — |
| 2 | 🛍️ Tienda | Buscar por nombre y código, filtrar, abrir el detalle de un artículo, agregar al carrito | Ver o cambiar precios de costo, existencias internas o botones de admin |
| 3 | 🛒 Carrito y hacer pedido | Cambiar cantidades, quitar artículos, llegar al resumen del pedido | Pedir más piezas de las que hay, cantidades negativas o en cero, precios alterados |
| 4 | 📋 Mis pedidos | Ver solo sus pedidos, su detalle y editar la entrega mientras se pueda | Ver o editar pedidos de otra cuenta |
| 5 | 🌹 Ramos y Arma tu ramo | Ver ramos, armar uno y mandarlo al carrito | Cantidades negativas o fuera de rango |
| 6 | 🎁 Promociones activas | Ver las promociones vigentes y agregarlas | Crear, editar o borrar promociones |
| 7 | ❤️ Favoritos | Agregar, ver y quitar favoritos | Ver favoritos de otra cuenta |
| 8 | 💬 Chat | Platicar con soporte y con el asistente virtual | Ver chats de otros; que el asistente diga cómo está hecho |
| 9 | 📱 QR | Mostrar el QR de la tienda | — |
| 10 | 🌙 Tema oscuro | Cambiar de tema y que todo se lea | — |
| 11 | Botón de la cuenta | Mis datos, Mi perfil, Agregar mi compra, cambiar contraseña y salir | Cambiar datos de otra cuenta |
