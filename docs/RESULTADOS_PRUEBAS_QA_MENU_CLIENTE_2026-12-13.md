# Resultados — pruebas QA menú por menú con la cuenta de cliente (2026-12-13)

Plan: [PRUEBAS_QA_MENU_CLIENTE_2026-12-13.md](PRUEBAS_QA_MENU_CLIENTE_2026-12-13.md).
Ambiente QA, navegador, cuenta de cliente de prueba `qa.reg.03`.

Marcas: ✅ salió como se esperaba · ⚠️ funciona pero hay un detalle · ❌ falla.

## Resumen

| Menú | Resultado |
|---|---|
| 1. 🏠 Inicio | ✅ funciona; 4 detalles menores (⚠️) |
| 2. 🛍️ Tienda | ✅ funciona y aguanta los intentos de romperla; 1 falla de imágenes (❌) y varios detalles (⚠️) |

---

## 1. 🏠 Inicio (`/home`)

### M1-1 ✅ La pantalla de inicio carga con lo que debe
- **Se tenía que hacer:** entrar a `/home` con sesión de cliente y ver logo, nombre de la tienda y los dos botones.
- **Se hizo:** se abrió `/home`.
- **Se encontró:** logo, «Tienda en línea», «Novedades Jade», «Bolsas, pantalones, blusas y perfumes»,
  botones «🛍️ Ver la tienda» y «🎁 Promociones», la cinta de categorías arriba y los botones de
  TikTok, Instagram y Facebook a la derecha.

### M1-2 ✅ «Ver la tienda» lleva a la tienda
- **Se tenía que hacer:** pulsar «🛍️ Ver la tienda».
- **Se hizo:** se pulsó.
- **Se encontró:** abre `/tienda/buscar` con el buscador y el carrito (1 artículo).

### M1-3 ✅ «Promociones» aparece con sesión y lleva a promociones
- **Se tenía que hacer:** con sesión, el botón «🎁 Promociones» se ve y abre `/promociones`.
- **Se hizo:** se regresó a Inicio con el 🏠 del menú y se pulsó «🎁 Promociones».
- **Se encontró:** abre «🏷️ Promociones del momento». El 🏠 del menú también regresa a Inicio.

### M1-4 ✅ Ligas del pie de página
- **Se tenía que hacer:** abrir «Aviso de privacidad», «Términos y condiciones» y «Eliminar mis datos».
- **Se hizo:** se abrió cada una.
- **Se encontró:** las tres cargan con su contenido completo y su botón «← Regresar». Los plazos
  cuadran entre sí (aviso: contestar en 5 días hábiles y hacerlo en 15; eliminar datos: máximo 20).

### M1-5 ⚠️ «Quién vende» en Términos aparece vacío un momento y no trae teléfono
- **Se tenía que hacer:** la sección «Quién vende» debe mostrar responsable, domicilio y teléfono
  (los toma de Configuración del negocio → Datos legales, `GET /v1/datos-legales`).
- **Se hizo:** se abrió `/termConditions` y se revisó la sección dos veces.
- **Se encontró:**
  - Al entrar, el título «Quién vende» se ve **solo, sin texto**, unos segundos, hasta que contesta el back.
  - Cuando llega, solo muestra el párrafo general y el correo; **no hay responsable, RFC, domicilio ni
    teléfono**, porque en QA no están capturados los Datos legales.
  - El apartado «Cancelar tu compra» dice «avísanos por correo o en el **teléfono de arriba**», y arriba no hay teléfono.
- **Qué se puede hacer:** capturar los Datos legales en QA (y revisar que en prod estén completos);
  opcional, mostrar «Cargando…» mientras contesta el back.

### M1-6 ⚠️ Modo oscuro: el carrito del menú lateral casi no se ve
- **Se tenía que hacer:** con 🌙 Modo oscuro todo debe leerse.
- **Se hizo:** se activó el modo oscuro en Inicio y se revisó con acercamiento; luego se regresó a modo claro.
- **Se encontró:** la tarjeta de Inicio y el menú se leen bien, pero abajo del menú lateral:
  - el ícono del carrito es **negro sobre fondo oscuro**;
  - el contador del carrito es un «1» **verde sobre rosa**, casi no se distingue.
- **Qué se puede hacer:** darle al ícono y al contador colores de contraste en el tema oscuro.

### M1-7 ⚠️ El menú dice «Home» en inglés
- **Se tenía que hacer:** los textos en pantalla en español.
- **Se hizo:** se abrió el menú lateral.
- **Se encontró:** el primer renglón dice «Home»; todo lo demás está en español («Tienda», «Pedidos», «Favoritos»…).
- **Qué se puede hacer:** cambiar el texto a «Inicio».

### M1-8 ⚠️ Detalle visual: un recuadro de fondo con orilla marcada
- **Se tenía que hacer:** fondo limpio.
- **Se hizo:** acercamiento a la esquina superior izquierda de Inicio en modo claro.
- **Se encontró:** el degradado verde de fondo termina en un rectángulo con orilla visible. Es solo de vista.

### Observaciones para el menú de la cuenta (se prueban en el menú 11)
- El menú de la cuenta del cliente trae **«Agregar mi compra»** (`/clientes/agregar-compra`), además de
  Mis datos, Cambiar contraseña y Mi perfil. Se revisa ahí qué deja hacer.

---

## 2. 🛍️ Tienda (`/tienda/buscar` y `/tienda/detalle/:id`)

### M2-1 ✅ La tienda carga con artículos, filtros y carrito
- **Se tenía que hacer:** entrar a la tienda y ver artículos con foto, precio, buscador, filtros y el carrito.
- **Se hizo:** se abrió `/tienda/buscar` con la cuenta de cliente.
- **Se encontró:** la lista carga con paginación (20 páginas sin filtro), buscador, categoría, precio
  mínimo y máximo, y el carrito con 1 artículo. **No aparece ningún botón de admin** (editar, borrar,
  costo, stock de bodega).

### M2-2 ⚠️ El filtro de categoría funciona, pero los datos de QA están revueltos
- **Se tenía que hacer:** elegir una categoría y que solo salgan artículos de esa categoría.
- **Se hizo:** se probó con el filtro que ya venía puesto («JUGUETES»), sin filtro y con «BOLSA».
- **Se encontró:**
  - El cliente entra con **«JUGUETES» ya puesto** (filtro por defecto o preferencia guardada) y ahí salen
    **bolsas, carteras y un termo** (12 páginas). Sin filtro salen 20 páginas; con «BOLSA», solo 1 artículo.
  - El filtro sí hace su trabajo: en QA la mayoría de bolsas y carteras **están capturadas como JUGUETES**
    (parece que quedó de las pruebas de la campaña de Reyes).
  - La lista de categorías trae repetidas o parecidas: **PANTALON y PANTALONES**, **BOLSA** (y la cinta
    de arriba dice «Bolsas»).
- **Qué se puede hacer:** en QA, corregir la categoría de las bolsas y carteras y quitar «JUGUETES» del
  filtro por defecto si ya no aplica; unificar PANTALON/PANTALONES y BOLSA/BOLSAS (en prod revisar lo mismo).

### M2-3 ✅ Búsqueda por código
- **Se tenía que hacer:** buscar por código de barras y que salgan los artículos con ese código.
- **Se hizo:** se buscó «CHC-002».
- **Se encontró:** 4 carteras con ese código.

### M2-4 ✅ Búsquedas para intentar romperla (inyección, HTML, comodines, texto largo)
- **Se tenía que hacer:** que textos raros no truenen la pantalla, no ejecuten código ni regresen todo el catálogo.
- **Se hizo:** se buscaron, uno por uno:
  1. `' OR 1=1 --`
  2. `<img src=x onerror=alert(1)><b>negrita</b>`
  3. un texto de ~600 letras terminado en `%_`
  4. `%%%`
- **Se encontró:**
  1. «No se encontraron productos con "' OR 1=1 --"». No regresa todo el catálogo.
  2. Se muestra como texto plano (en mayúsculas), **no corre ningún código** ni pone negritas.
  3. «No se encontraron». La pantalla no se rompe.
  4. «No se encontraron». Los comodines `%` no traen todo.

### M2-5 ⚠️ Filtro de precio: mínimo mayor que máximo no avisa
- **Se tenía que hacer:** con mínimo mayor que máximo, avisar que el rango está al revés; con negativos, no truena.
- **Se hizo:** mínimo 500 y máximo 100; luego -50 y -1.
- **Se encontró:** en los dos casos dice «No se encontraron productos» y no truena, pero **no explica**
  que el mínimo es mayor que el máximo ni que no hay precios negativos.
- **Qué se puede hacer:** mostrar «El precio mínimo no puede ser mayor que el máximo» y no aceptar negativos.

### M2-6 ✅ Detalle del artículo
- **Se tenía que hacer:** al pulsar la foto de un artículo abrir su detalle con fotos, precio, existencia,
  tallas/colores del mismo producto y botones de carrito; sin costo ni botones de admin.
- **Se hizo:** se pulsó la foto de «Great Jeans talla 9/29 AZUL» desde la lista.
- **Se encontró:** abre `/tienda/detalle/76?productoId=270` con 4 fotos en carrusel, $350.00, «2 unidades»,
  20 botones de talla y color del mismo jean, código de barras, «Agregar al carrito», «Quitar del carrito»
  (apagado) y «⭐ Reseñas». **No muestra costo ni nada de admin.**

### M2-7 ❌ Al abrir el detalle por su liga (o al volver a entrar) salen «Sin imágenes disponibles»
- **Se tenía que hacer:** el mismo artículo debe verse con sus fotos aunque se entre pegando la liga
  (por ejemplo, alguien que la recibe por WhatsApp).
- **Se hizo:** se abrió directo `/tienda/detalle/76?productoId=270`, el mismo artículo que antes sí tenía 4 fotos.
- **Se encontró:** la primera vez (desde la lista) salieron las 4 fotos; al entrar de nuevo con la liga
  directa, el recuadro dice **«Sin imágenes disponibles»**, y se quedó así.
- **Qué se puede hacer:** revisar en `detalle` de qué depende cargar las imágenes (parece que solo las trae
  cuando se llega desde la lista) y pedirlas siempre al back por el id del artículo.

### M2-8 ✅ Liga del detalle alterada
- **Se tenía que hacer:** si alguien cambia la liga a un artículo que no existe o con letras, no debe
  tronar ni enseñar datos que no debe.
- **Se hizo:** se abrieron tres ligas a mano:
  1. `/tienda/detalle/999999?productoId=270` (artículo que no existe, producto que sí)
  2. `/tienda/detalle/abc?productoId=xyz` (letras)
  3. `/tienda/detalle/1?productoId=999999` (producto que no existe)
- **Se encontró:**
  1. Abre el primer artículo de ese producto («Artículo #42», sin fotos). No truena.
  2. «El parámetro productoId tiene un valor inválido» con botón «Ir a la tienda». No truena.
  3. «Este producto ya no está disponible.» con botón «Ir a la tienda».
- **Qué se puede hacer (⚠️ menor):** en el caso 2, cambiar el mensaje técnico por algo como
  «No encontramos ese artículo»; en el caso 1, avisar que el artículo pedido ya no está en vez de cambiarlo
  por otro sin decir nada.

### M2-9 ✅ Agregar y quitar del carrito, sin pasar la existencia
- **Se tenía que hacer:** agregar suma al carrito, no deja agregar más de lo que hay, y quitar resta.
- **Se hizo:** en el jean de 2 unidades se pulsó «Agregar al carrito», luego «Agregar uno más», y después
  «Quitar del carrito» dos veces.
- **Se encontró:** el contador del carrito subió de 1 a 2 y a 3; al llegar a las 2 piezas el botón cambió a
  **«Sin stock»** y se apagó. Al quitar, bajó a 2 y a 1, y «Quitar» se apagó. El carrito quedó como estaba.
- **Detalle (⚠️ menor):** cuando ya tienes todas las piezas en tu carrito dice «Sin stock»; se entendería
  mejor «Ya tienes todas en tu carrito».

### M2-10 ✅ Reseñas: solo quien compró puede escribir
- **Se tenía que hacer:** el cliente que no ha comprado ese artículo no debe poder dejar reseña.
- **Se hizo:** se abrió «⭐ Reseñas» → «Escribir una reseña» y se pulsó «Guardar reseña».
- **Se encontró:** el back la rechaza: «No se pudo guardar tu reseña. Solo puedes resenar productos que
  hayas comprado».
- **Qué se puede hacer (⚠️ menor):** escribir «reseñar» con ñ; y mostrar el botón «Escribir una reseña»
  solo a quien sí compró, para no dejar llenar el formulario de balde.

### M2-11 ⚠️ Detalles de texto y vista en la tienda
- **Se encontró:**
  - Dice «**1 unidades**» (debe ser «1 unidad»), en la tarjeta y en el detalle.
  - La tarjeta le enseña al cliente «**Creado 22/09/2026 12:11**»; al cliente no le sirve.
  - El detalle se titula «**Artículo #76**» en lugar del nombre («Great Jeans»), aunque la pestaña sí dice el nombre.
  - El ícono 🗂️ del mensaje «No se encontraron productos» se encima con el texto.
  - El botón 🤍 de favoritos queda encima del botón «Carrito» en la tarjeta.
  - El buscador cambia todo a mayúsculas mientras escribes.
  - «hot wheels AZUL» sale «Agotado / Sin stock» con «🛒 1 en carrito (máx. 1)»: el cliente ya tiene la
    última pieza en su carrito. Está bien, pero se revisa en el menú 3.

### M2-12 ⚠️ El tema claro no se guarda al cambiar de pantalla (se vuelve a probar en el menú 10)
- **Se hizo:** en Inicio se pasó de oscuro a claro y luego se abrió la tienda.
- **Se encontró:** la tienda abrió en **modo oscuro** otra vez. Se confirma en el menú 10.
