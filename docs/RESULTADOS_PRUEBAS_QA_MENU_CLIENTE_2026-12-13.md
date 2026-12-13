# Resultados — pruebas QA menú por menú con la cuenta de cliente (2026-12-13)

Plan: [PRUEBAS_QA_MENU_CLIENTE_2026-12-13.md](PRUEBAS_QA_MENU_CLIENTE_2026-12-13.md).
Ambiente QA, navegador, cuenta de cliente de prueba `qa.reg.03`.

Marcas: ✅ salió como se esperaba · ⚠️ funciona pero hay un detalle · ❌ falla.

## Resumen

| Menú | Resultado |
|---|---|
| 1. 🏠 Inicio | ✅ funciona; 4 detalles menores (⚠️) |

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
