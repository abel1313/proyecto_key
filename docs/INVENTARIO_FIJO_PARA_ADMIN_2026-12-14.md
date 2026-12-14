# Lo que hoy está fijo para el administrador (revisión del 2026-12-14)

Pedido del dueño (2026-12-14): *"todo en la pantalla tiene que ser configurable … si le quiero dar
permisos a un usuario o a un perfil"*. Este documento junta todo lo que hoy solo puede usar una cuenta
con el perfil `ROLE_ADMIN`, sin importar lo que se marque en **Gestión de roles**. Es la lista de
trabajo para dejarlo configurable, menú por menú, en el mismo orden que el plan de pruebas
([PRUEBAS_QA_MENU_ADMIN_2026-12-13.md](PRUEBAS_QA_MENU_ADMIN_2026-12-13.md)).

Se revisó el código de `qa` del back (`proyecto_key`) y del front (`producto_venta_online`).
No se cambió nada todavía.

## Cómo se da un permiso hoy (para leer la tabla)

| Tipo | Dónde se marca | Qué deja hacer |
|---|---|---|
| **Pantalla (Ver)** | Gestión de roles, casilla de la pantalla | Entrar a la pantalla y leer sus datos |
| **✏️ Editar** | Gestión de roles, casilla «Editar» | Guardar, cambiar y borrar en esa pantalla |
| **Acción** | Gestión de roles, lista de botones de la pantalla | Un botón o filtro puntual |
| **Por usuario** | Usuarios → editar usuario | Dar o quitar pantallas a una sola persona (acciones no) |

Lo que sale abajo como **fijo** no responde a ninguna de esas casillas: lo decide el nombre del perfil.

## Lo que se queda solo para el administrador a propósito

| Qué | Por qué |
|---|---|
| Gestión de roles y Menús y submenús no se le pueden quitar a `ROLE_ADMIN`, y `ROLE_ADMIN` no se borra | Si no, nadie podría volver a dar permisos |
| `ROLE_ADMIN` pasa siempre en el back aunque le falte una casilla | Red de seguridad por si falta una fila en el catálogo |
| Datos de prueba 🧪 (`/v1/admin/datos-prueba/**`) | Solo existe en QA para preparar pruebas |
| `/actuator/**` | Es del servidor, no de una pantalla |
| No pedir verificación de correo al entrar | Lo trae la cuenta del dueño |

---

## Menú 1 — Perfiles y menús

| # | Qué está fijo | Dónde | Qué pasa hoy | Propuesta |
|---|---|---|---|---|
| F1.1 | Botón **Negocio abierto/cerrado** del menú | front `navbar` (`isAdminUser`) | Solo lo ve `ROLE_ADMIN`, aunque otro perfil tenga «Negocio & Contactos» con Editar | Que salga con ✏️ Editar de `admin/negocio` (el back ya pide eso) |
| F1.2 | Las 4 pantallas de admin de **Flores** salen juntas | front `navbar` (`tieneAlguna`) | Dar una muestra las 4 en el menú (al entrar, la que no tiene lo regresa) | Que cada enlace dependa de su propia pantalla |
| F1.3 | Las 4 pantallas de admin de **Marketing** salen juntas | front `navbar` | Igual que Flores | Igual que Flores |
| F1.4 | Los grupos del menú izquierdo están escritos en el front | front `navbar.component.html` | Un menú o pantalla nueva de «Menús y submenús» no sale sola | Más grande: armar el menú con lo que guarda «Menús y submenús». Se propone dejarlo para el final |
| F1.5 | **Limpiar carrito** y la fila del carrito en el menú | front `navbar` | Solo `ROLE_ADMIN` | Que dependa de la pantalla Agregar artículo (`tienda/venta`) |
| F1.6 | `ROLE_ADMIN` sin ✏️ Editar en Grupos de precio, Campañas, Fletes, Filtros por defecto y Ayuda contextual | datos de QA | Al admin no le afecta, pero la pantalla no dice la verdad | Marcar las casillas (script o a mano en Gestión de roles) |

## Menú 2 — Catálogo

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F2.1 | Grupos de precio (`/v1/grupos-precio-cantidad/**`) | back `SecurityConfig` | Ver: `productos/grupos-precio`; guardar: su Editar. Venta directa y Agregar artículo leen los grupos: también su pantalla |
| F2.2 | Campañas (`/v1/campanas/**`) | back | Ver y guardar con `productos/campanas`; la campaña activa y el código del cliente, también con Venta directa |
| F2.3 | Fletes (`/v1/fletes/**`) | back | `productos/fletes`; leerlos desde Agregar producto, también con esa pantalla |
| F2.4 | Cálculos de precio (`/v1/calculos-precio/**`) | back | Con Agregar producto / Productos |
| F2.5 | Casilla «Acepta meses sin intereses» (`/v1/acepta-msi/**`) | back + controlador (`AceptaMsiController`) + front (`add`, `update-variante`) | Ver con Productos; cambiarla con su Editar |
| F2.6 | Borrar imágenes (`DELETE /v1/imagenes/**`) | back | Con Editar de Productos, Agregar artículo, Carga rápida o Flores catálogos |
| F2.7 | Editar artículo (`tienda/update`) | front, guarda `AdminGuardGuard` | No tiene pantalla propia: que la cuide Editar de Productos o Agregar artículo |
| F2.8 | Datos internos en el detalle del producto y del artículo (borrar fotos, compartir imagen, acciones de admin) | front `detalle-producto`, `detalle-variante` | Acción nueva «Ver datos internos» o Editar de Productos |
| F2.9 | Campos de cálculo, flete y meses en Agregar producto | front `add.component` | Con Editar de Productos |
| F2.10 | El buscador trae artículos sin stock o dados de baja | back `ProductosServiceImpl`, `VarianteServiceImpl` (`isAdminContext`) | Ya existe la acción «Ver todos los productos»: usarla aquí también |

## Menú 3 — Envíos

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F3.1 | Zonas de flores (`flores/zonas`) | front, guarda `AdminGuardGuard` | Que la cuide «Entregas por zona» |

## Menú 4 — Ventas

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F4.1 | Ventas (`/v1/ventas/**`: guardar venta, total de ventas, buscar, asignar cliente) | back | Con Venta directa (`tienda/venta-directa`) |
| F4.2 | Cobro con terminal Mercado Pago (`/v1/mp/**`) y opciones de pago (`/v1/pagos/**`) | back + `PagoTarjetaController` (canal terminal) | Ver: Venta directa o Mis pedidos; historial con «Historial MP» |
| F4.3 | Devolver un pago con tarjeta (`/v1/pagos-tarjeta/*/devolver`) | back | Acción nueva «Devolver pago» en Mis pedidos (es dinero, mejor aparte) |
| F4.4 | Venta directa y Agregar artículo muestran código de barras, stock y «otro precio» solo al admin; el admin vende y el cliente compra | front `venta-variante`, `venta-directa` | Acción nueva «Vender en mostrador» en Agregar artículo |

## Menú 5 — Pedidos

Aquí está lo más grande: la pantalla «Mis pedidos» la usan el cliente (sus pedidos) y el negocio
(los de todos). Hoy «ser negocio» es «ser `ROLE_ADMIN`».

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F5.1 | Buscar en todos los pedidos (`buscar`, `buscarClientePedido`, `getAll`, `getOne`) | back | Acción nueva «Ver los pedidos de todos los clientes» |
| F5.2 | Notificar, datos del cliente, datos visibles, pasar artículo a otro cliente, cambiar precio, editar y borrar (`PUT`/`DELETE /v1/pedidos/**`) | back | Una acción por botón, como ya están «Entregar» o «Cambiar forma de cobro» |
| F5.3 | Cobrar de contado un grupo de pedidos | back | Acción «Confirmar cobro» (la misma que confirmar un pedido) |
| F5.4 | El servicio decide «ve todo» o «solo lo suyo» con `isAdminContext()` (unos 15 lugares) | back `PedidoServiceImpl`, `PedidoDatosClienteService` | Que use la acción de F5.1 |
| F5.5 | En pantalla, los botones ya piden su acción **y además** ser admin (`isAdmin && tieneAccion`) | front `mis-pedidos`, `detalle-pedido` (unos 60 lugares) | Quitar el «y además ser admin»; la vista de negocio con la acción de F5.1 |
| F5.6 | Historial MP | front `historial-mp` | Con su pantalla |
| F5.7 | Editar un ramo de un pedido | back `RamoPedidoDetalleController` (`@PreAuthorize`) | Acción «Editar ramo» que ya existe en Mis pedidos |

## Menú 6 — Reportes

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F6.1 | Corte de caja y revisión de ventas | back + front (pestaña y componente) | Con la pantalla «Corte de caja» (`reportes/corte-caja`) |
| F6.2 | Ventas por categoría | back + front | Con Reportes, o acción nueva |
| F6.3 | Precios calculados | front | Con Reportes |

## Menú 7 — Clientes

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F7.1 | Ver y editar un cliente completo (`clientes/mostrar/:id`) | front `AdminGuardGuard` | Con Clientes y su Editar |
| F7.2 | Ver o cambiar datos de otro cliente | back `ClienteControllerImpl` (8 lugares) | Con Clientes y su Editar |

## Menú 8 — Rifas

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F8.1 | Buscar premios con el buscador completo | front `rifa-mes`, `boletos-rifa`, `agregar-rifa` | Con la pantalla de la rifa |

## Menú 9 — Flores

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F9.1 | Configurar ramo: opciones de negocio | front `configurar-ramo` | Con Ramos admin |
| F9.2 | Ver si un ramo es de otro cliente | back `RamoPedidoDetalleController` | Con Mis pedidos (F5.1) |

## Menú 10 — Marketing

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F10.1 | Ver qué piezas trae una promoción | front `promociones` | Con Promociones admin |
| F10.2 | Responder reseñas (`/v1/resenas/*/responder`) y borrar reseñas de otros | back + front `detalle-variante` | Acción nueva «Responder reseñas» |

## Menú 11 — Sistema

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F11.1 | Caché de imágenes (`/v1/imagenes/cache/**`) y su sección en pantalla | back + front `cache.component` | Con la pantalla Caché |
| F11.2 | Chat en vivo: sesiones, historial, cerrar y diagnóstico (`@PreAuthorize`) | back `ChatAdminController` | Con la pantalla Chat en vivo (`admin/chat`) |
| F11.3 | Editar usuario (`usuarios/update`) y su sección de perfil y excepciones | front `AdminGuardGuard`, `add-usuarios` | Con Usuarios y su Editar |
| F11.4 | Página de demostración de tablas | front `AdminGuardGuard` | Se queda solo para admin (no es del negocio) |
| F11.5 | Los avisos por correo de stock bajo y de pedido nuevo van a todas las cuentas `ROLE_ADMIN` | back `StockBajoService`, `PedidoServiceImpl` | Opcional: acción «Recibir avisos» para elegir quién los recibe |

## Menú 12 — Sueltos

| # | Qué está fijo | Dónde | Propuesta |
|---|---|---|---|
| F12.1 | Fotos del escáner del celular (`POST /v1/escaner/canal/fotos`) | back | Con Editar del «Escáner del celular» |
| F12.2 | El chatbot da información completa solo a `ROLE_ADMIN` | back `ChatbotController` | Ya se cambia con la variable `chatbot.info-completa.roles`; se deja así |

---

## Cuánto es

| Dónde | Lugares |
|---|---|
| Back, reglas de rutas (`SecurityConfig`) | 32 |
| Back, `@PreAuthorize` en controladores | 5 |
| Back, revisiones dentro del código (`isAdminContext`, `ROLE_ADMIN`) | unas 50 |
| Front, botones y secciones (`isAdmin`, `ROLE_ADMIN`) | unos 200, casi todos en Pedidos y Venta |
| Front, pantallas con `AdminGuardGuard` | 5 |

## Cómo se propone corregirlo

1. Menú por menú, en el orden de arriba. En cada menú: se corrige back y front, se anota en
   `CAMBIOS_FRONT.md` y `TESTS_PENDIENTES.md`, se sube a `qa` y se prueba con el perfil `QA PERFIL`.
2. Cada acción nueva lleva su script `migration_accion_*.sql`, probado dos veces en una base desechable,
   y se le da a `ROLE_ADMIN` de arranque para que el dueño no pierda nada.
3. Al admin no le cambia nada en ningún paso: el back lo sigue dejando pasar siempre.
