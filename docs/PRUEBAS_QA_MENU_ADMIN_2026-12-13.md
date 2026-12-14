# Pruebas QA — menú por menú con la cuenta de administrador (2026-12-13)

Documento 3 de las pruebas con sesión. El 2 fue
[PRUEBAS_QA_MENU_CLIENTE_2026-12-13.md](PRUEBAS_QA_MENU_CLIENTE_2026-12-13.md) (la misma app vista
por un cliente). Este recorre la app **como la usa el administrador**, un menú a la vez: no se
pasa al siguiente hasta terminar, anotar y corregir el que va.

- **Ambiente:** QA (`qa.shop.novedades-jade.com.mx`), navegador.
- **Cuenta:** la de administrador de QA (usuario `abel`). La contraseña no se escribe en ningún documento.
- **Qué se busca en cada menú:** que cada pantalla haga lo que tiene que hacer, que rechace los datos
  malos (vacíos, negativos, letras donde van números, textos enormes, duplicados) y que lo que se
  guarda se vea igual en la tienda del cliente.
- **Lo que no se hace en estas pruebas:** cobrar de verdad, mandar mensajes a clientes reales
  (WhatsApp, Facebook, correos) ni publicar en redes. Donde haga falta, se llega hasta el paso
  anterior y se anota.
- **Datos de prueba:** todo lo que se crea lleva `QA` en el nombre (ej. `QA PRODUCTO 01`) para
  encontrarlo y darlo de baja al final. Productos y artículos no se borran: se deshabilitan (baja lógica).
- **Resultados:** `RESULTADOS_PRUEBAS_QA_MENU_ADMIN_2026-12-13.md` (se crea con la primera prueba),
  cada prueba en la forma «Se tenía que hacer / Se hizo / Se encontró».

## Lo que se ve al entrar

Al entrar, la cuenta cae en **Catálogo → Productos**. El menú de la izquierda tiene, de arriba abajo:
Inicio, el botón **Negocio abierto/cerrado**, Tienda, Escáner, Escáner QR, y 10 grupos de admin.

## Regla que se revisa en todos los menús: todo configurable (pedido del dueño, 2026-12-13)

Cada pantalla y cada botón que cambia datos tiene que poder darse o quitarse **por perfil (rol)** y
**por usuario**, desde la app, sin tocar código. Cómo está hecho hoy (leído del código en `qa`):

- **Perfil (rol):** en 🛡️ Gestión de roles se le dan pantallas para ver (lectura), pantallas para
  cambiar (escritura) y acciones finas (botones como «filtro por fecha» o «escanear código»).
- **Usuario:** en 👥 Usuarios se le puede **sumar o quitar una pantalla** encima de lo que da su rol
  (`usuario_submenu`, con `concedido` sí/no). Las acciones finas, en cambio, solo se dan por rol.
- **Menús y submenús:** en 🗂️ Menús y submenús se dan de alta los menús y pantallas que luego se
  reparten a los roles.

En cada menú se anota, además de si funciona, **qué no se puede configurar**: un botón que se ve
para todos aunque cambie datos, un grupo que solo se ve si el rol se llama `ROLE_ADMIN`, etc.

## Orden de los menús

Se empieza por perfiles y menús, a pedido del dueño: así se entiende cómo se reparten los permisos
antes de revisar cada pantalla, y en cada menú siguiente se prueba también con un perfil que **no**
tenga ese permiso.

| # | Menú | Pantallas | Estado |
|---|---|---|---|
| 1 | 🛡️ Perfiles y menús (dentro de Sistema) | Menús y submenús, Gestión de roles, permisos en Usuarios | ⏳ Siguiente |
| 2 | 📦 Catálogo | Productos, Grupos de precio por cantidad, Campañas, Fletes, Agregar producto, Agregar artículo, Carga rápida de imágenes, Cargar Excel, Categorías | Pendiente |
| 3 | 🚚 Envíos | Zonas de entrega, Entregas por zona | Pendiente |
| 4 | 💰 Ventas | Venta directa, Créditos / Abonos, Gastos | Pendiente |
| 5 | 📋 Pedidos | Mis pedidos (vista admin), Historial de pagos (MP) | Pendiente |
| 6 | 📊 Reportes | Dashboard, Reportes de ventas, Corte de caja | Pendiente |
| 7 | 👥 Clientes | Buscar y dar de alta clientes | Pendiente |
| 8 | 🎰 Rifas | Rifa de artículos, Rifa mensual, Ver rifas activas, Boletos | Pendiente |
| 9 | 🌹 Flores eternas | Ramos, Arma tu ramo, Catálogos, Entregas, Frases por aprobar, Administrar ramos armados | Pendiente |
| 10 | 📣 Marketing | Promociones activas, Gestionar promociones, Cinta de anuncios, Publicar en redes, Hashtags | Pendiente |
| 11 | 🛠️ Resto de Sistema | Negocio & Contactos, Filtros por defecto, Chat en vivo, WhatsApp, Imágenes de presentación, Diagnóstico y Reconciliación de imágenes, Limpiar caché, Personalización | Pendiente |
| 12 | Sueltos | Negocio abierto/cerrado, Escáner, Escáner QR, Tienda vista como admin, botón de la cuenta | Pendiente |

Cada menú se detalla aquí **cuando le toca**, no antes, para no escribir pruebas de pantallas que
pueden cambiar mientras se corrige el menú anterior.

---

## Menú 1 — 🛡️ Perfiles y menús

Para no dejar sin menú a la cuenta `abel`, **nunca se le quitan permisos a su rol**. Se crea un
perfil de prueba `QA PERFIL` y se le asigna a la cuenta de cliente de prueba `qa.reg.03`; con ella
se comprueba lo que ve.

### 1.1 Menús y submenús (`/gestion-menu`)

| # | Prueba | Debe pasar |
|---|---|---|
| 1.1.1 | Abrir la pantalla | Lista todos los menús y sus pantallas (nombre, ruta, ícono, orden) |
| 1.1.2 | Comparar esa lista con el menú de la izquierda | Toda pantalla del menú izquierdo está en la lista; se anota la que falte |
| 1.1.3 | Crear el menú `QA MENU` con una pantalla `QA PANTALLA` | Se guarda; se anota si aparece o no en el menú izquierdo |
| 1.1.4 | Nombre vacío, ruta vacía, ruta repetida, orden negativo | No deja guardar |
| 1.1.5 | Editar el orden de una pantalla de `QA MENU` | Cambia de lugar en la lista |
| 1.1.6 | Borrar `QA PANTALLA` y `QA MENU` | Pide confirmación y desaparecen |
| 1.1.7 | Intentar borrar un menú que tiene pantallas asignadas a un rol | No deja, o avisa qué se pierde |

### 1.2 Gestión de roles (`/gestion-menu/roles`)

| # | Prueba | Debe pasar |
|---|---|---|
| 1.2.1 | Ver los roles que existen y lo que tiene cada uno | Se ve por rol: pantallas de lectura, de escritura y acciones |
| 1.2.2 | Crear `QA PERFIL` | Se guarda sin permisos |
| 1.2.3 | Nombre vacío o repetido (ej. otro `ROLE_ADMIN`) | No deja |
| 1.2.4 | Darle a `QA PERFIL` solo **Catálogo → Productos** de lectura | Al entrar con `qa.reg.03` (después de asignarle el perfil y volver a entrar) solo ve esa pantalla de admin y no puede guardar cambios |
| 1.2.5 | Darle escritura a la misma pantalla | Ahora sí puede actualizar un producto |
| 1.2.6 | Darle la acción «escanear código» | Le aparece el escáner; al quitarla, desaparece |
| 1.2.7 | Darle **una sola** pantalla de Flores (Catálogos) | Solo debe ver esa; se anota si le aparecen las 4 |
| 1.2.8 | Darle **una sola** pantalla de Marketing (Cinta de anuncios) | Solo debe ver esa; se anota si le aparecen las 4 |
| 1.2.9 | Quitarle todo a `QA PERFIL` | Vuelve a ver solo lo de un cliente |
| 1.2.10 | «Cambios sin guardar»: cambiar algo y salir sin guardar | Avisa antes de salir |
| 1.2.11 | Borrar `QA PERFIL` mientras `qa.reg.03` lo tiene | No deja, o avisa; nadie se queda sin rol |
| 1.2.12 | Con `qa.reg.03`, abrir a mano la liga de una pantalla que no tiene (ej. `/gestion-menu/roles`) | No la deja entrar, y el back responde 403 si se llama directo |

### 1.3 Permisos por usuario (`/usuarios/buscar` → editar usuario)

| # | Prueba | Debe pasar |
|---|---|---|
| 1.3.1 | Abrir `qa.reg.03` y cambiarle el rol a `QA PERFIL` | Se guarda; al volver a entrar ve lo de ese perfil |
| 1.3.2 | Sumarle una pantalla que su perfil no da (ej. Reportes → Dashboard) | Solo ese usuario la ve, el perfil no cambia |
| 1.3.3 | Quitarle una pantalla que su perfil sí da | Solo a ese usuario se le quita |
| 1.3.4 | Ver si se le puede dar o quitar una **acción** (botón) solo a él | Se anota si existe; hoy el código solo lo deja por perfil |
| 1.3.5 | Regresarlo a su rol de cliente y quitar sus excepciones | Vuelve a ver solo lo de cliente |

### 1.4 Lo que ya se ve en el código y hay que confirmar en pantalla

| # | Qué | Por qué importa |
|---|---|---|
| 1.4.1 | El botón **Negocio abierto/cerrado** sale solo si el rol se llama `ROLE_ADMIN` | No se le puede dar a otro perfil |
| 1.4.2 | Las 4 pantallas de admin de **Flores** salen juntas si el perfil tiene cualquiera | No se puede dar solo una |
| 1.4.3 | Las 4 pantallas de admin de **Marketing** salen juntas si el perfil tiene cualquiera | Igual que Flores |
| 1.4.4 | Los grupos del menú izquierdo están escritos en el código del front | Un menú nuevo creado en Menús y submenús no aparece solo |
| 1.4.5 | Dentro de las pantallas, muchos botones sí piden una acción de permiso (filtros y botones de Productos, Categorías, Gastos, Usuarios, Menús, Roles, etc.) | Revisar en cada menú qué botones quedan sin acción y los ve cualquiera con la pantalla |
| 1.4.6 | 32 rutas del back solo dejan pasar a `ROLE_ADMIN`, sin importar las casillas (grupos de precio, campañas, fletes, ventas, pagos, pedidos de admin, corte de caja, revisión de ventas, imágenes, entre otras) | Si se le da esa pantalla a otro perfil, la ve pero el back le contesta 403 |
| 1.4.7 | `ROLE_ADMIN` no tiene marcado **✏️ Editar** en Grupos de precio, Campañas, Fletes, Filtros por defecto y Ayuda contextual | Al admin no le afecta, pero las casillas no dicen lo que de verdad puede hacer |

La lista completa de lo que está fijo para el admin, menú por menú, está en
[INVENTARIO_FIJO_PARA_ADMIN_2026-12-14.md](INVENTARIO_FIJO_PARA_ADMIN_2026-12-14.md).

### Al terminar el menú 1

`qa.reg.03` regresa a su rol de cliente sin excepciones, y se borran `QA PERFIL`, `QA MENU` y
`QA PANTALLA`. Se anota en resultados qué quedó.

---

## Menú 2 — 📦 Catálogo

Se prueba pantalla por pantalla en este orden: primero se crea un producto y su artículo, y con
ellos se prueban las demás.

### 2.1 Agregar producto (`/productos/agregar`)

| # | Prueba | Debe pasar |
|---|---|---|
| 2.1.1 | Crear `QA PRODUCTO 01` con nombre, código, marca, descripción, precio y existencias válidos | Se guarda y aparece en Catálogo → Productos |
| 2.1.2 | Guardar con el nombre vacío | No deja; dice qué falta |
| 2.1.3 | Precio o existencias negativos, en cero o con letras | No deja guardar números negativos ni letras |
| 2.1.4 | Repetir el código de barras de un producto que ya existe | Avisa antes de guardar; no quedan dos productos iguales sin que el admin lo sepa |
| 2.1.5 | Nombre de 300 caracteres o con emojis | Lo recorta o lo rechaza con aviso; no truena |
| 2.1.6 | Botón «🧮 Calcular precio» | Calcula sin dejar el precio en negativo |
| 2.1.7 | Escáner de código (abrir y cerrar) | Abre y cierra sin dejar la pantalla trabada |

### 2.2 Productos (`/productos/buscar`)

| # | Prueba | Debe pasar |
|---|---|---|
| 2.2.1 | Buscar `QA PRODUCTO 01` por nombre y por código | Lo encuentra por los dos |
| 2.2.2 | Buscar algo que no existe y texto raro (`%`, `'`, `<b>`) | «Sin resultados», sin error |
| 2.2.3 | Filtros (vienen 4 activos al entrar) y quitar todos | Los resultados cambian con cada filtro; se pueden quitar |
| 2.2.4 | 🔍 Detalle | Muestra los datos guardados en 2.1.1 |
| 2.2.5 | ✏️ Actualizar: cambiar precio y descripción | Se guarda y se ve igual en la tienda del cliente |
| 2.2.6 | ✏️ Actualizar con datos malos (los de 2.1.2 a 2.1.5) | Mismos rechazos que al crear |
| 2.2.7 | 📤 Imagen: subir una foto `.jpg` y luego un archivo que no es imagen | La foto se ve; el otro archivo se rechaza |
| 2.2.8 | 🔒 Deshabilitar y volver a habilitar | Deshabilitado ya no sale en la tienda; habilitado vuelve |
| 2.2.9 | Casillas de selección y botón ✕ de una tarjeta | Hacen lo que dicen y piden confirmación antes de quitar algo |
| 2.2.10 | 📥 Excel sin artículos | Descarga un Excel que se abre |
| 2.2.11 | Paginación | Avanza y regresa sin repetir ni perder productos |

### 2.3 Agregar artículo (`/tienda/venta`)

| # | Prueba | Debe pasar |
|---|---|---|
| 2.3.1 | Crear el artículo `QA PRODUCTO 01` color AZUL, con precio y existencias | Se guarda y sale en la tienda con su color |
| 2.3.2 | Mismo producto, otro color (ROJO) | Salen los dos colores en el detalle de la tienda |
| 2.3.3 | Existencias o precio negativos, en cero o con letras | No deja |
| 2.3.4 | Repetir exactamente el mismo artículo (mismo color, talla y marca) | Avisa del duplicado |

### 2.4 Carga rápida de imágenes (`/carga-imagenes`)

| # | Prueba | Debe pasar |
|---|---|---|
| 2.4.1 | Buscar el producto por nombre y por código (escrito o escaneado) | Lo encuentra |
| 2.4.2 | Subir 2 fotos al artículo AZUL | Se ven en el detalle del artículo en la tienda |
| 2.4.3 | Subir un archivo que no es imagen o uno muy pesado | Lo rechaza con aviso |

### 2.5 Categorías (`/palabras-clave`)

| # | Prueba | Debe pasar |
|---|---|---|
| 2.5.1 | Crear la categoría `QA CATEGORIA` | Se guarda y sale en el filtro de categorías de la tienda |
| 2.5.2 | Repetida, vacía o solo espacios | No deja |
| 2.5.3 | ✏️ Editar y 🗑️ quitar | Edita; al quitar pide confirmación |
| 2.5.4 | Paginación (‹ Anterior, Siguiente ›) | Sin repetir ni perder categorías |

### 2.6 Grupos de precio por cantidad (`/productos/grupos-precio`)

Ya tiene guías propias: [103](103_PRUEBAS_QA_2026-11-07_GRUPOS_PRECIO.md) y
[104](104_PRUEBAS_QA_2026-11-07_GRUPOS_PRECIO_EDICION.md). Aquí solo se repasa:

| # | Prueba | Debe pasar |
|---|---|---|
| 2.6.1 | Crear un grupo con `QA PRODUCTO 01` (ej. 3 piezas a menor precio) | El precio baja en el carrito al llegar a 3 piezas |
| 2.6.2 | Cantidad 0, negativa o precio mayor al normal | No deja |

### 2.7 Campañas (`/productos/campanas`)

Guías propias: [100](100_PRUEBAS_QA_2026-11-07_CAMPANAS_ENTREGA1.md) a
[105](105_PRUEBAS_QA_2026-11-08_CAMPANAS_FLUJO.md). Aquí solo se repasa:

| # | Prueba | Debe pasar |
|---|---|---|
| 2.7.1 | Crear una campaña de prueba con fechas válidas | Se guarda y se ve |
| 2.7.2 | Fecha de fin antes de la de inicio | No deja |

### 2.8 Fletes (`/productos/fletes`)

Guías propias: [048](048_GUIA_PRUEBAS_FLETES_QA.md) y
[106](106_PRUEBAS_QA_2026-11-11_FLETES_ENTREGA1.md). Aquí solo se repasa:

| # | Prueba | Debe pasar |
|---|---|---|
| 2.8.1 | Crear un flete de prueba | Se guarda y se ve |
| 2.8.2 | Costo negativo o vacío | No deja |

### 2.9 Cargar Excel (`/tienda/cargar-excel`)

| # | Prueba | Debe pasar |
|---|---|---|
| 2.9.1 | Subir un Excel con el formato que pide la pantalla, con 2 renglones `QA` | Crea esos 2 y dice cuántos cargó |
| 2.9.2 | Subir el mismo Excel otra vez | No duplica los productos |
| 2.9.3 | Subir un archivo que no es Excel o un Excel con columnas cambiadas | Lo rechaza diciendo qué está mal |

### Al terminar el menú 2

Se deshabilitan `QA PRODUCTO 01`, sus artículos y `QA CATEGORIA`, y se anota en resultados qué
quedó creado en QA.
