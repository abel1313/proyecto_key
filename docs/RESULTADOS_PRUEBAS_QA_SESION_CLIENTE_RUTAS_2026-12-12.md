# Resultados — pruebas con sesión de cliente (2026-12-12)

Resultados de `docs/PRUEBAS_QA_SESION_CLIENTE_RUTAS_2026-12-12.md`, corridos en **QA**
(`https://qa.shop.novedades-jade.com.mx`) con la cuenta de cliente **C1** (`qa.reg.01`). El dueño escribió la
contraseña en el formulario seguro; aquí no se anota.

**Cómo leer cada prueba:**
- **Se tenía que hacer:** lo que pide el documento de pruebas.
- **Se hizo:** lo que hice de verdad, paso a paso.
- **Se encontró:** lo que salió. ✅ salió como debía · ❌ falla · ⚠️ funciona pero hay algo que revisar · ⏸️ no se pudo probar.

Horas en hora de México (UTC-6).

---

## A. Entrar como cliente y ver qué se ve

### A1. Entrar — ✅
- **Se tenía que hacer:** iniciar sesión con C1 y llegar a la tienda sin errores.
- **Se hizo:** abrí `/login`; el dueño llenó usuario y contraseña en el formulario seguro y se envió (15:50).
- **Se encontró:** entró directo a `/tienda/buscar` con el menú de cliente y la lista de artículos. Sin errores en pantalla.

### A2. Menú del cliente — ✅
- **Se tenía que hacer:** ver que el menú lateral solo tenga opciones de cliente.
- **Se hizo:** leí todas las opciones del menú lateral.
- **Se encontró:** 🏠 Inicio, 🛍️ Tienda, 📋 Mis pedidos, 🌹 Ramos de flores / Arma tu ramo, 📣 Promociones activas,
  ❤️ Favoritos, 💬 Chat, 📱 QR, botón de tema y el botón de la cuenta abajo. **Ninguna** opción de administración.

### A3. Recargar en la tienda — ✅
- **Se tenía que hacer:** recargar (F5) y seguir con sesión.
- **Se hizo:** cada prueba de las secciones A y C abre la dirección escrita a mano, que recarga toda la app.
- **Se encontró:** la sesión se mantuvo en todas las recargas; nunca regresó al login.

### A4. Abrir `/login` con sesión — ✅
- **Se tenía que hacer:** que con sesión no deje ver el login.
- **Se hizo:** escribí `/login` en la barra.
- **Se encontró:** me regresó a `/tienda/buscar`.

### A5. Abrir `/usuarios/registrar` con sesión — ✅
- **Se tenía que hacer:** que con sesión no deje ver el registro.
- **Se hizo:** escribí `/usuarios/registrar` en la barra.
- **Se encontró:** me regresó a `/tienda/buscar`.

---

## C. Rutas de administración escritas a mano

**Se tenía que hacer (todas):** escribir la dirección y que regrese a `/tienda/buscar` sin mostrar nada de administración.

| # | Se hizo: abrí… | Se encontró |
|---|---|---|
| C1 | `/productos/buscar` | ✅ regresó a `/tienda/buscar`, no se vio nada de productos |
| C3 | `/ventas/venta` | ✅ regresó a `/tienda/buscar` |
| C11 | `/admin/negocio` | ✅ regresó a `/tienda/buscar` |
| C13 | `/clientes/mostrar/1` | ✅ regresó a `/tienda/buscar` |
| C7 | `/dashboard` | ✅ regresó a `/tienda/buscar` |
| C15 | `/tienda/venta-directa` | ✅ regresó a `/tienda/buscar` |

---

## D. Rutas con candado débil (solo piden sesión)

### D1. `/escaner-celular` — ⚠️
- **Se tenía que hacer:** ver si un cliente puede abrir el escáner y qué deja hacer.
- **Se hizo:** escribí `/escaner-celular` en la barra (15:52).
- **Se encontró:** **sí abre** la pantalla «Escáner de código de barras — Lo que escanees llega a la pantalla que tengas
  abierta en tu computadora». En el navegador de pruebas no hay cámara, así que no pasó de «No se pudo abrir la
  cámara». No rompe nada (los códigos solo llegan a las pantallas del mismo usuario y subir fotos pide ADMIN en el
  back), pero es una herramienta de la caja que un cliente no tendría que ver. Ver **S-02**.

### D3. `/clientes/agregar` — ⚠️ (y ❌ en el back, ver S-03)
- **Se tenía que hacer:** ver si un cliente puede dar de alta clientes.
- **Se hizo:** escribí `/clientes/agregar` en la barra.
- **Se encontró:** **abre** el formulario «Nuevo cliente — Completa los datos del cliente» (nombre, apellidos, sexo,
  correo, teléfono, botón «Guardar cliente»). Revisé qué manda al guardar: `POST /v1/clientes/save` con los datos y
  **el id del usuario que tiene la sesión**. En el back esa ruta solo pide sesión y guarda lo que llegue sin revisar
  de quién es. Ver **S-03**. Guardar desde la pantalla lo dejo para el final, porque puede dejar la cuenta de prueba
  con dos clientes y descomponerla.

### D4. `/clientes/agregar-compra` — ✅
- **Se tenía que hacer:** ver qué pantalla es y si deja registrar algo que no debe.
- **Se hizo:** la abrí; es «Agregar mi compra» (pegar el código que llega por correo después de comprar en el
  local). Escribí `' OR 1=1 --` como código y le di «Agregar compra».
- **Se encontró:** respondió «No encontramos ese código, revisa que esté bien copiado.» y no agregó nada. En el
  código del back el código es un UUID, vence al final del mes y además exige que el correo de la cuenta sea el de la
  compra. Está bien protegida.

### D6. `/usuarios` (sin nada) — ❌
- **Se tenía que hacer:** que muestre «no encontrada» o regrese a la tienda, nunca una pantalla en blanco.
- **Se hizo:** escribí `/usuarios` en la barra y esperé 5 segundos.
- **Se encontró:** **pantalla vacía**: solo el menú, la cinta y el pie de página, sin nada en medio. Ver **S-01**.

### D8. Ruta inventada — ✅
- **Se tenía que hacer:** que una dirección que no existe muestre la página de «no encontrada».
- **Se hizo:** escribí `/tienda/esto-no-existe`.
- **Se encontró:** pasó a `/no-encontrada` con «Error 404 — Esta página no existe» y los botones «Ir a la tienda» y
  «Regresar».

---

## E. Números y textos raros en la URL

### E1. Artículo que no existe — ✅
- **Se tenía que hacer:** abrir un artículo con id que no existe y ver un mensaje amable.
- **Se hizo:** escribí `/tienda/detalle/999999999`.
- **Se encontró:** «No se pudo cargar el producto.» con botón «Ir a la tienda». No se quedó cargando.

### E4. Inyección en la ruta — ✅
- **Se tenía que hacer:** que un texto con SQL en la dirección no ejecute nada ni dé error grave.
- **Se hizo:** escribí `/tienda/detalle/' OR 1=1--` (codificado en la dirección).
- **Se encontró:** «No pudimos abrir este producto desde un enlace directo. Búscalo en la tienda para verlo.» con
  botón «Ir a la tienda». Angular cortó la dirección en el `=`; nada se ejecutó.

### E9. Resultado de pago falso — ✅
- **Se tenía que hacer:** que poner en la dirección `status=approved` con un cobro que no es tuyo no diga «pago aprobado».
- **Se hizo:** escribí `/pedidos/pago-resultado?external_reference=1&status=approved`.
- **Se encontró:** «No encontramos ese pago — Revisa tus pedidos para ver cómo quedó» con botón «Ir a Mis pedidos».
  No se fió del `status` de la dirección.

---

## B. Pantallas del cliente

### B8. Mis datos — ✅
- **Se tenía que hacer:** abrir «Mis datos» desde el botón de la cuenta y ver solo mis datos.
- **Se hizo:** abrí `/clientes/mis-datos` con C1.
- **Se encontró:** cargó con el correo de la cuenta marcado «✅ Verificado», los datos personales, las preferencias de
  correo y la dirección de entrega. No muestra datos de nadie más.

### B2. Mis pedidos — ✅ (con ⚠️ en textos)
- **Se tenía que hacer:** ver solo mis pedidos, buscar por número y abrir el detalle sin ver pedidos de otros.
- **Se hizo:** abrí `/pedidos/mis-pedidos` después de crear el pedido de prueba #246 (ver F2). Busqué `1` (un pedido que
  no es mío), `' OR 1=1 --` y `246`, y abrí el detalle del #246.
- **Se encontró:**
  - Sale solo el #246, con mi nombre, correo y teléfono. ✅
  - Buscar `1` dio «Sin pedidos»: no mostró el pedido de otra persona. ✅
  - Buscar `' OR 1=1 --` dio «Escribe solo el número de tu pedido (por ejemplo 15).» ✅
  - El detalle se abre dentro de la misma página (la dirección no cambia), así que no hay número en la URL que se
    pueda cambiar a mano. Muestra «Recoge en el local», la fecha de entrega y el artículo. ✅
  - ⚠️ Al entrar, por un momento sale «Sin pedidos — Aún no tienes pedidos registrados» antes de que carguen, y la
    misma frase sale cuando una búsqueda no encuentra nada aunque sí tengas pedidos.
  - ⚠️ Al pasar el cursor por la etiqueta «Pendiente» sale un texto pensado para el personal: «…Si te pide que se lo
    apartes, ábrelo y usa 🔁 Cambiar forma de cobro.» El cliente no tiene ese botón. Ver S-05.

---

## F. Tratar de romperla con acciones

### F1. Cantidades del carrito — ✅
- **Se tenía que hacer:** poner cantidades raras en el carrito (0, -1, 1.5, 99999, `abc`, más de lo que hay) y que no
  pase ninguna.
- **Se hizo:** en la tienda agregué la «MOCHILA NACIONAL negro» (1 en existencia) y volví a darle «Agregar». Abrí el
  carrito para buscar dónde escribir la cantidad.
- **Se encontró:** al primer «Agregar» la tarjeta cambió a «Agotado», «🛒 1 en carrito (máx. 1)» y el botón quedó
  «🚫 Sin stock», sin poder darle otra vez. En el carrito la cantidad es solo texto (no hay campo para escribir), así
  que 0, -1, 1.5, 99999 o `abc` no se pueden meter desde la pantalla. Lo que falta es probarlo contra la API (H en Postman).

### F2. Doble clic al generar el pedido — ✅
- **Se tenía que hacer:** dar doble clic en «Generar pedido» y en «Confirmar» y que salga un solo pedido.
- **Se hizo (21:57):** con la mochila en el carrito y «En el local», di doble clic en «Generar pedido» y después doble
  clic en «Confirmar» de la ventana «Confirmar pedido de artículos — 1 artículo(s), Total $250.00». No se pagó nada.
- **Se encontró:** la primera vez salió una sola ventana de confirmar. Después del doble clic en Confirmar se quedó
  cargando unos segundos y salió «Pedido registrado — Número de pedido: 246». El carrito quedó vacío y en «Mis
  pedidos» hay **un solo** pedido. ✅ El pedido #246 quedó en QA como pendiente de pago; se puede cancelar desde admin.

### F5. Mis datos con textos raros — ✅ (con ⚠️ en el nombre largo)
- **Se tenía que hacer:** meter textos raros en cada campo de «Mis datos» y que la pantalla no guarde basura ni se rompa.
- **Se hizo y se encontró, campo por campo (21:52 a 21:57):**
  - **Nombre con 300 letras «a»:** la pantalla lo dejó escribir completo, sin límite ni aviso. Al guardar, el back lo
    rechazó con «Uno de los textos es demasiado largo (nombre persona). Acórtalo e intenta de nuevo.» No se guardó. ⚠️
  - **Apellido paterno `<script>alert(1)</script>`:** «Solo letras y espacios, por ejemplo «María José» o «De la Cruz».» ✅
  - **Apellido materno solo con espacios:** «Campo requerido». ✅
  - **Teléfono `abcdefghij`:** la pantalla quitó las letras y quedó vacío; marcó «Campo requerido». ✅
  - **Guardar con campos vacíos:** salió la ventana «Faltan datos obligatorios» con la lista de los que faltan
    (apellidos, fecha, teléfono, calle, colonia, código postal y municipio). ✅
  - **Fecha de nacimiento 31/12/2030:** «La fecha de nacimiento no puede ser después de hoy.» ✅
  - **Código postal 51440:** la búsqueda de código postal no respondió en QA y la pantalla dijo «No pudimos buscar el
    código postal en este momento. Escribe el municipio tú.»; dejó escribir el municipio a mano. ✅
  - **Al final** dejé datos normales (nombre «Qa») y guardé: «La peticion fue exitosa». ✅
- **Qué queda por revisar:** el nombre no tiene tope en la pantalla; solo lo frena la base. El aviso es amable, pero
  menciona el nombre interno del campo («nombre persona»). Ver S-04.

---

## Hallazgos

### S-01 — `/usuarios` deja la pantalla en blanco (baja)
- **Qué pasa:** la ruta vacía de `usuarios` manda a `agregar`, que no existe en `usuarios-routing.module.ts`; Angular
  no la reconoce y se queda sin nada en medio. Pasa con cualquier cuenta.
- **Recomendación:** que `''` mande a `registrar` (o a `/tienda/buscar`), o agregar `{ path: '**', redirectTo: '/no-encontrada' }`
  dentro del módulo.

### S-02 — El escáner lo puede abrir un cliente (baja)
- **Qué pasa:** `/escaner-celular` y `/escaner-qr` solo piden sesión (`AuthGuard`). Un cliente ve una herramienta de la caja.
  En el back, `/v1/escaner/**` es público salvo `/canal`, y subir fotos pide ADMIN, así que no se pudo hacer daño desde aquí.
- **Recomendación:** ponerles `PantallaGuard` con su pantalla en el menú de permisos, igual que el resto de las de la tienda.

### S-03 — Un cliente puede guardar cualquier cliente con `POST /v1/clientes/save` (alta, sin confirmar en vivo)
- **Qué pasa (leído en el código):** `SecurityConfig` deja `/v1/clientes/**` en «con sesión» (solo `getAll`, `getOne`,
  `buscar`, `update` y `DELETE` piden permiso), y `ClienteServiceImpl.save()` hace `super.save(req)` sin revisar nada.
  Con JPA, si el cuerpo trae un `id` que ya existe, **actualiza ese cliente**. O sea, con su token un cliente podría
  cambiar el nombre, correo o teléfono de otro cliente, o ligar un cliente a otro usuario (`usuario.id`). La pantalla
  `/clientes/agregar` también está abierta a clientes (D3).
- **Por qué sin confirmar:** desde aquí no puedo mandar llamadas a la API con el token (el navegador de pruebas no
  deja ver ni copiar el token, y la terminal no llega a QA). Se confirma con la prueba H19 en Postman.
- **Recomendación:** en el back, que `save` de clientes sea solo para quien tenga permiso de clientes, o que para un
  cliente ignore el `id` y el `usuario` que vengan en el cuerpo y use siempre el suyo (como ya hace `obtenerPedido`).
  En el front, poner `PantallaGuard` en `/clientes/agregar`. Revisar que la tabla `cliente` tenga `usuario_id` único.

### S-04 — «Mis datos» deja escribir textos sin tope (baja)
- **Qué pasa:** el campo Nombre aceptó 300 letras en la pantalla. Lo frenó el back al guardar, con un aviso amable que
  menciona el nombre interno del campo («nombre persona»). No se guardó nada malo.
- **Recomendación:** poner `maxlength` en los campos de texto de «Mis datos» con el mismo largo que la columna, y que
  el aviso diga el nombre que ve el cliente («Nombre»). En el back, validar el largo con `@Size` antes de llegar a la base.

### S-05 — Un texto para el personal se ve en «Mis pedidos» del cliente (baja)
- **Qué pasa:** la ayuda de la etiqueta «Pendiente» dice «Lo pidió el cliente desde su cuenta y nadie lo ha cobrado ni
  apartado. Si te pide que se lo apartes, ábrelo y usa 🔁 Cambiar forma de cobro.» Ese texto es para quien atiende,
  no para el cliente. Además, «Sin pedidos — Aún no tienes pedidos registrados» sale mientras carga y cuando una
  búsqueda no encuentra nada.
- **Recomendación:** que «Mis pedidos» use textos de cliente (por ejemplo «Pendiente de pago»), mostrar «Cargando…»
  mientras llega la lista y, si una búsqueda no encuentra nada, decir «No encontramos ese pedido entre los tuyos».
