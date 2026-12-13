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
  encontrarlo y darlo de baja al final. Nada se borra de verdad: se deshabilita (baja lógica).
- **Resultados:** `RESULTADOS_PRUEBAS_QA_MENU_ADMIN_2026-12-13.md` (se crea con la primera prueba),
  cada prueba en la forma «Se tenía que hacer / Se hizo / Se encontró».

## Lo que se ve al entrar

Al entrar, la cuenta cae en **Catálogo → Productos**. El menú de la izquierda tiene, de arriba abajo:
Inicio, el botón **Negocio abierto/cerrado**, Tienda, Escáner, Escáner QR, y 10 grupos de admin.

## Orden de los menús

Se empieza por Catálogo porque todo lo demás (ventas, pedidos, reportes, promociones, rifas) usa
productos y artículos. Sistema va al final porque ahí se cambian permisos y puede dejar a la cuenta
sin menú.

| # | Menú | Pantallas | Estado |
|---|---|---|---|
| 1 | 📦 Catálogo | Productos, Grupos de precio por cantidad, Campañas, Fletes, Agregar producto, Agregar artículo, Carga rápida de imágenes, Cargar Excel, Categorías | ⏳ Siguiente |
| 2 | 🚚 Envíos | Zonas de entrega, Entregas por zona | Pendiente |
| 3 | 💰 Ventas | Venta directa, Créditos / Abonos, Gastos | Pendiente |
| 4 | 📋 Pedidos | Mis pedidos (vista admin), Historial de pagos (MP) | Pendiente |
| 5 | 📊 Reportes | Dashboard, Reportes de ventas, Corte de caja | Pendiente |
| 6 | 👥 Clientes | Buscar y dar de alta clientes | Pendiente |
| 7 | 🎰 Rifas | Rifa de artículos, Rifa mensual, Ver rifas activas, Boletos | Pendiente |
| 8 | 🌹 Flores eternas | Ramos, Arma tu ramo, Catálogos, Entregas, Frases por aprobar, Administrar ramos armados | Pendiente |
| 9 | 📣 Marketing | Promociones activas, Gestionar promociones, Cinta de anuncios, Publicar en redes, Hashtags | Pendiente |
| 10 | 🛠️ Sistema | Usuarios, Negocio & Contactos, Filtros por defecto, Chat en vivo, WhatsApp, Imágenes de presentación, Diagnóstico y Reconciliación de imágenes, Limpiar caché, Menús y submenús, Gestión de roles, Personalización | Pendiente |
| 11 | Sueltos | Negocio abierto/cerrado, Escáner, Escáner QR, Tienda vista como admin, botón de la cuenta | Pendiente |

Cada menú se detalla aquí **cuando le toca**, no antes, para no escribir pruebas de pantallas que
pueden cambiar mientras se corrige el menú anterior.

---

## Menú 1 — 📦 Catálogo

Se prueba pantalla por pantalla en este orden: primero se crea un producto y su artículo, y con
ellos se prueban las demás.

### 1.1 Agregar producto (`/productos/agregar`)

| # | Prueba | Debe pasar |
|---|---|---|
| 1.1.1 | Crear `QA PRODUCTO 01` con nombre, código, marca, descripción, precio y existencias válidos | Se guarda y aparece en Catálogo → Productos |
| 1.1.2 | Guardar con el nombre vacío | No deja; dice qué falta |
| 1.1.3 | Precio o existencias negativos, en cero o con letras | No deja guardar números negativos ni letras |
| 1.1.4 | Repetir el código de barras de un producto que ya existe | Avisa antes de guardar; no quedan dos productos iguales sin que el admin lo sepa |
| 1.1.5 | Nombre de 300 caracteres o con emojis | Lo recorta o lo rechaza con aviso; no truena |
| 1.1.6 | Botón «🧮 Calcular precio» | Calcula sin dejar el precio en negativo |
| 1.1.7 | Escáner de código (abrir y cerrar) | Abre y cierra sin dejar la pantalla trabada |

### 1.2 Productos (`/productos/buscar`)

| # | Prueba | Debe pasar |
|---|---|---|
| 1.2.1 | Buscar `QA PRODUCTO 01` por nombre y por código | Lo encuentra por los dos |
| 1.2.2 | Buscar algo que no existe y texto raro (`%`, `'`, `<b>`) | «Sin resultados», sin error |
| 1.2.3 | Filtros (vienen 4 activos al entrar) y quitar todos | Los resultados cambian con cada filtro; se pueden quitar |
| 1.2.4 | 🔍 Detalle | Muestra los datos guardados en 1.1.1 |
| 1.2.5 | ✏️ Actualizar: cambiar precio y descripción | Se guarda y se ve igual en la tienda del cliente |
| 1.2.6 | ✏️ Actualizar con datos malos (los de 1.1.2 a 1.1.5) | Mismos rechazos que al crear |
| 1.2.7 | 📤 Imagen: subir una foto `.jpg` y luego un archivo que no es imagen | La foto se ve; el otro archivo se rechaza |
| 1.2.8 | 🔒 Deshabilitar y volver a habilitar | Deshabilitado ya no sale en la tienda; habilitado vuelve |
| 1.2.9 | Casillas de selección y botón ✕ de una tarjeta | Hacen lo que dicen y piden confirmación antes de quitar algo |
| 1.2.10 | 📥 Excel sin artículos | Descarga un Excel que se abre |
| 1.2.11 | Paginación | Avanza y regresa sin repetir ni perder productos |

### 1.3 Agregar artículo (`/tienda/venta`)

| # | Prueba | Debe pasar |
|---|---|---|
| 1.3.1 | Crear el artículo `QA PRODUCTO 01` color AZUL, con precio y existencias | Se guarda y sale en la tienda con su color |
| 1.3.2 | Mismo producto, otro color (ROJO) | Salen los dos colores en el detalle de la tienda |
| 1.3.3 | Existencias o precio negativos, en cero o con letras | No deja |
| 1.3.4 | Repetir exactamente el mismo artículo (mismo color, talla y marca) | Avisa del duplicado |

### 1.4 Carga rápida de imágenes (`/carga-imagenes`)

| # | Prueba | Debe pasar |
|---|---|---|
| 1.4.1 | Buscar el producto por nombre y por código (escrito o escaneado) | Lo encuentra |
| 1.4.2 | Subir 2 fotos al artículo AZUL | Se ven en el detalle del artículo en la tienda |
| 1.4.3 | Subir un archivo que no es imagen o uno muy pesado | Lo rechaza con aviso |

### 1.5 Categorías (`/palabras-clave`)

| # | Prueba | Debe pasar |
|---|---|---|
| 1.5.1 | Crear la categoría `QA CATEGORIA` | Se guarda y sale en el filtro de categorías de la tienda |
| 1.5.2 | Repetida, vacía o solo espacios | No deja |
| 1.5.3 | ✏️ Editar y 🗑️ quitar | Edita; al quitar pide confirmación |
| 1.5.4 | Paginación (‹ Anterior, Siguiente ›) | Sin repetir ni perder categorías |

### 1.6 Grupos de precio por cantidad (`/productos/grupos-precio`)

Ya tiene guías propias: [103](103_PRUEBAS_QA_2026-11-07_GRUPOS_PRECIO.md) y
[104](104_PRUEBAS_QA_2026-11-07_GRUPOS_PRECIO_EDICION.md). Aquí solo se repasa:

| # | Prueba | Debe pasar |
|---|---|---|
| 1.6.1 | Crear un grupo con `QA PRODUCTO 01` (ej. 3 piezas a menor precio) | El precio baja en el carrito al llegar a 3 piezas |
| 1.6.2 | Cantidad 0, negativa o precio mayor al normal | No deja |

### 1.7 Campañas (`/productos/campanas`)

Guías propias: [100](100_PRUEBAS_QA_2026-11-07_CAMPANAS_ENTREGA1.md) a
[105](105_PRUEBAS_QA_2026-11-08_CAMPANAS_FLUJO.md). Aquí solo se repasa:

| # | Prueba | Debe pasar |
|---|---|---|
| 1.7.1 | Crear una campaña de prueba con fechas válidas | Se guarda y se ve |
| 1.7.2 | Fecha de fin antes de la de inicio | No deja |

### 1.8 Fletes (`/productos/fletes`)

Guías propias: [048](048_GUIA_PRUEBAS_FLETES_QA.md) y
[106](106_PRUEBAS_QA_2026-11-11_FLETES_ENTREGA1.md). Aquí solo se repasa:

| # | Prueba | Debe pasar |
|---|---|---|
| 1.8.1 | Crear un flete de prueba | Se guarda y se ve |
| 1.8.2 | Costo negativo o vacío | No deja |

### 1.9 Cargar Excel (`/tienda/cargar-excel`)

| # | Prueba | Debe pasar |
|---|---|---|
| 1.9.1 | Subir un Excel con el formato que pide la pantalla, con 2 renglones `QA` | Crea esos 2 y dice cuántos cargó |
| 1.9.2 | Subir el mismo Excel otra vez | No duplica los productos |
| 1.9.3 | Subir un archivo que no es Excel o un Excel con columnas cambiadas | Lo rechaza diciendo qué está mal |

### Al terminar el menú 1

Se deshabilitan `QA PRODUCTO 01`, sus artículos y `QA CATEGORIA`, y se anota en resultados qué
quedó creado en QA.
