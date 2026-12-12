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
