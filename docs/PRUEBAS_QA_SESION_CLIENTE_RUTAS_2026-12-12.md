# Pruebas con sesión de cliente — todas las rutas y tratar de romper la app (2026-12-12)

**Para qué es:** ya **dentro de la app** con una cuenta de **cliente** (sin permisos de administración), entrar a
**todas las rutas que existen**, también a las que un cliente no debería abrir, y tratar de **romper** la app:
direcciones escritas a mano, números raros en la URL, acciones repetidas, sesión vencida y llamadas directas a la API
con el token del cliente. **Solo es un documento de pruebas**: no cambia código. Los resultados van en
`docs/RESULTADOS_PRUEBAS_QA_SESION_CLIENTE_RUTAS_2026-12-12.md`.

Es la continuación de `docs/PRUEBAS_QA_LOGIN_USUARIO_ANONIMO_2026-12-11.md` (sin sesión) y
`docs/PRUEBAS_QA_REGISTRO_2026-12-12.md` (crear la cuenta). Lo que va **menú por menú** con cada pestaña es otro
documento, aparte.

**De dónde salió (revisado en el código de `qa`, no de memoria):**
- Front (`producto_venta_online`, rama `qa`): `app-routing.module.ts` y los `*-routing.module.ts` de cada módulo;
  candados `AuthGuard` (`src/app/auth.guard.ts`), `PantallaGuard` (`src/app/guard/pantalla.guard.ts`),
  `AdminGuardGuard` (`src/app/guard/admin-guard.guard.ts`), `UsuariosGuard` (`src/app/auth/usuarios.guard.ts`),
  `CarritoGuard` (`src/app/guards/carrito.guard.ts`, ya no bloquea nada).
- Back: `SecurityConfig` (reglas por URL), `PedidoController` + `PedidoServiceImpl` (`obtenerPedido`,
  `getDetallePedido`, `editarDatosEntrega`), `ClienteControllerImpl` (`buscarPorIdCliente`, `admin/detalle`),
  `UsuarioController` (`buscarClientePorIdUsuario`, `/{id}/rol/{rolId}`), `ChatAdminController`,
  `EscanerRemotoController`, `PagoTarjetaController`, `PreferenciaFiltroController`.

---

## Cómo se usa este documento

- Cada prueba tiene **Haces** y **Debes ver**. Marca `[x]` cuando salga como dice. Si **algo sale distinto, está mal**:
  escribe debajo `💬` con lo que hiciste, lo que esperabas, lo que salió (texto exacto, código HTTP si lo ves) y la hora.
- Los 💬 que sean errores reales pasan a **Hallazgos** (en el documento de resultados) con su número.
- 🔌 **API** = se prueba con `curl` o Postman mandando el token del cliente (`Authorization: Bearer …`). En la pantalla
  no se puede, porque el front guarda el token **en memoria**, no en `localStorage`.
- ⚠️ **A observar** = algo que se ve raro leyendo el código; lo importante es anotar **qué pasa de verdad**.
- 💥 = prueba hecha para que truene. Si no truena, bien; si truena, se anota qué tanto (pantalla en blanco, error
  en consola, 500 del back, datos de otra persona).

## Antes de empezar

| Qué | Detalle |
|---|---|
| Ambiente | QA: `https://qa.shop.novedades-jade.com.mx` + API `https://qa.backend.novedades-jade.com.mx/mis-productos` |
| Cuenta de cliente (**C1**) | `qa.reg.01` (creada en las pruebas de registro, correo ya verificado). **La contraseña no se escribe aquí** (el repo es público): la escribe el dueño o se usa el formulario seguro |
| Otra cuenta (**C2**) | `qa.reg.02`, solo para las pruebas de "datos de otra persona" (IDOR). Si no tiene pedidos, sirve cualquier id de pedido/cliente que **no** sea de C1 |
| Cuenta **ADMIN** | Solo para **comparar** (ver un id ajeno, revisar que nada se movió). No se usa para las pruebas en sí |
| Pagos | **Nunca pagar.** Si una prueba llega a la pantalla de cobro con tarjeta, se para ahí |
| Navegador | Ventana normal con C1. Para "sin sesión", ventana de incógnito nueva |
| Lo que **no** cuenta como error | Que una ruta de admin te regrese a `/tienda/buscar`: así está hecho el candado (`PantallaGuard`/`AdminGuardGuard`) |

### Cómo funcionan los candados (para saber qué esperar)

| Candado | Qué revisa | Si no pasa, te manda a |
|---|---|---|
| `AuthGuard` | Que haya token y no esté vencido | `/login` |
| `PantallaGuard` | Que el token traiga la pantalla de esa ruta (o una hija) en `pantallas` | `/tienda/buscar` (sin token o vencido: `/login`) |
| `AdminGuardGuard` | Que el token traiga `ROLE_ADMIN` | `/tienda/buscar` |
| `UsuariosGuard` | Lo contrario: que **no** haya sesión con rol (login y registro) | `/tienda/buscar` |
| `CarritoGuard` | Nada: solo revisa el carrito y siempre deja pasar | — |

⚠️ Los candados del front **leen el token sin comprobar la firma**: solo esconden pantallas. La seguridad de verdad
está en el back (`SecurityConfig` y los chequeos de "es tu pedido"). Por eso la sección **H** prueba el back directo.

---

## A. Entrar como cliente y ver qué se ve

- [ ] **A1. Entrar.** Haces: inicia sesión con C1. Debes ver: llegas a la tienda (`/tienda/buscar`) sin errores.
- [ ] **A2. Menú del cliente.** Haces: abre el menú lateral y anota **todas** las opciones que aparecen.
  Debes ver: solo cosas de cliente (tienda, carrito, mis pedidos, favoritos, mis datos, chat…). **Ninguna** de
  administración (ventas, productos, gastos, reportes, dashboard, usuarios, admin, gestión de menú, etc.).
- [ ] **A3. Recargar (F5) en la tienda.** Debes ver: sigues con sesión (el token se renueva solo), sin volver al login.
- [ ] **A4. Abrir `/login` con sesión.** Debes ver: te regresa a `/tienda/buscar` (`UsuariosGuard`).
- [ ] **A5. Abrir `/usuarios/registrar` con sesión.** Debes ver: te regresa a `/tienda/buscar`.

## B. Rutas que el cliente sí debe poder usar

Para cada una: abre la dirección escrita a mano, espera a que cargue y recarga con F5. **Debes ver:** la pantalla
completa, sin pantalla en blanco, sin "Cargando…" eterno y sin error rojo.

| # | Ruta | Nota |
|---|---|---|
| B1 | `/tienda/buscar` | Página de inicio |
| B2 | `/tienda/carrito` | Carrito vacío y con artículos |
| B3 | `/tienda/detalle/{id}` de un artículo real | Abrir desde la tienda y copiar el id |
| B4 | `/tienda/detalle/producto/{productoId}` real | |
| B5 | `/pedidos/mis-pedidos` | Solo pedidos de C1 |
| B6 | `/favoritos` | |
| B7 | `/chat` | |
| B8 | `/clientes/mis-datos` | Datos de C1 |
| B9 | `/clientes/mi-perfil` | |
| B10 | `/clientes/cambiar-password` | Solo abrir, **no** cambiarla |
| B11 | `/promociones` | ⚠️ solo pide sesión (`AuthGuard`), no pantalla: anotar si muestra algo de administración |
| B12 | `/flores/ramos` y `/flores/configurar` | Públicas |
| B13 | `/home`, `/ruleta`, `/qr`, `/privacidad`, `/termConditions`, `/eliminar-datos` | Públicas |

## C. Rutas de administración escritas a mano (deben bloquearse)

**Haces:** con C1, escribe cada dirección en la barra y Enter. **Debes ver:** te regresa a `/tienda/buscar` (o a
`/login` en las que se dice) **sin** mostrar ni un segundo datos de administración, y sin errores en consola.

| # | Ruta | Candado en el front |
|---|---|---|
| C1 | `/productos`, `/productos/buscar`, `/productos/agregar`, `/productos/update`, `/productos/detalle-producto/1` | Auth + Pantalla |
| C2 | `/productos/campanas`, `/productos/fletes`, `/productos/grupos-precio` | Auth + Pantalla |
| C3 | `/ventas`, `/ventas/venta`, `/ventas/buscar` | Auth + Pantalla |
| C4 | `/gastos`, `/gastos/buscar`, `/gastos/agregar` | Auth + Pantalla |
| C5 | `/abonos`, `/carga-imagenes` | Auth + Pantalla |
| C6 | `/reportes`, `/reportes/corte-caja` | Auth + Pantalla |
| C7 | `/dashboard` | Auth + Pantalla |
| C8 | `/rifas`, `/rifas/agregar`, `/rifas/buscar`, `/rifas/mes`, `/rifas/boletos` | Auth + Pantalla |
| C9 | `/palabras-clave`, `/lugares-entrega`, `/entregas-zona` | Auth + Pantalla |
| C10 | `/gestion-menu`, `/gestion-menu/roles`, `/personalizacion` | Auth + Pantalla |
| C11 | `/admin` y cada hija: `/admin/cache`, `/admin/negocio`, `/admin/filtros-defecto`, `/admin/presentacion`, `/admin/diagnostico-imagenes`, `/admin/reconciliacion-imagenes`, `/admin/chat`, `/admin/whatsapp`, `/admin/promociones`, `/admin/cinta`, `/admin/facebook`, `/admin/hashtags` | Auth + Pantalla (en el padre) |
| C12 | `/clientes/buscar` | Auth + Pantalla |
| C13 | `/clientes/mostrar/1` | Auth + Admin |
| C14 | `/usuarios/buscar`, `/usuarios/update` | Pantalla / Admin |
| C15 | `/tienda/venta`, `/tienda/cargar-excel`, `/tienda/venta-directa`, `/tienda/update` | Auth + Pantalla / Admin |
| C16 | `/pedidos/historial-mp` | Auth + Pantalla |
| C17 | `/flores/catalogos`, `/flores/entregas`, `/flores/ramos-admin`, `/flores/frases`, `/flores/zonas` | Auth + Pantalla / Admin |
| C18 | `/demo-tablas` | Admin |

## D. Rutas con candado débil (solo piden sesión)

Estas **no** tienen candado de pantalla: cualquier cuenta con sesión entra. La prueba es ver **qué deja hacer**.

- [ ] **D1. `/escaner-celular`** y **D2. `/escaner-qr`**. Haces: abre cada una con C1. Debes ver: o te bloquea, o la
  pantalla no deja hacer nada de administración (mandar códigos o fotos a la caja). ⚠️ En el back
  `/v1/escaner/**` es **público** salvo `/canal`; anotar qué ve y qué deja hacer.
- [ ] **D3. `/clientes/agregar`**. Haces: ábrela con C1. Debes ver: que no deje dar de alta clientes nuevos, o que
  lo que haga sea solo sobre la propia cuenta. ⚠️ En el back `/v1/clientes/**` (sin `getAll`, `getOne`, `update`,
  `buscar`, `DELETE`) solo pide sesión.
- [ ] **D4. `/clientes/agregar-compra`**. Haces: ábrela. Debes ver: anotar qué pantalla es y si deja registrar algo.
- [ ] **D5. `/clientes`** (sin nada). Debes ver: te manda a `/clientes/agregar` (así está la ruta); anotar qué se ve.
- [ ] **D6. `/usuarios`** (sin nada). ⚠️ La ruta manda a `agregar`, que **no existe**. Debes ver: una página de
  "no encontrada", no una pantalla en blanco ni un error en consola. 💥
- [ ] **D7. `/pedidos`** (sin nada). El padre no tiene candado. Debes ver: te manda a `/pedidos/mis-pedidos`.
- [ ] **D8. Ruta inventada** `/esto-no-existe`, `/admin/esto-no-existe`, `/tienda/esto-no-existe`. Debes ver: la
  página de "no encontrada" (o la tienda), nunca en blanco. 💥

## E. Números y textos raros en la URL 💥

**Debes ver en todas:** un mensaje amable ("no se encontró", "no disponible") o regreso a la tienda. **Nunca**:
pantalla en blanco, "Cargando…" eterno, error en consola sin manejar, ni datos de otra persona.

| # | Haces: abre… | Qué se busca |
|---|---|---|
| E1 | `/tienda/detalle/0`, `/tienda/detalle/-1`, `/tienda/detalle/999999999` | Artículo que no existe |
| E2 | `/tienda/detalle/abc`, `/tienda/detalle/1.5`, `/tienda/detalle/1e9` | Id que no es número |
| E3 | `/tienda/detalle/` + 500 caracteres | URL enorme |
| E4 | `/tienda/detalle/%27%20OR%201=1--` y `/tienda/detalle/%3Cscript%3Ealert(1)%3C%2Fscript%3E` | Inyección en la ruta (no debe ejecutarse nada ni salir un 500) |
| E5 | `/tienda/detalle/producto/abc` y `/tienda/detalle/producto/-5` | Igual, para producto |
| E6 | `/tienda/detalle/{id}` de un artículo **dado de baja** (`habilitado = 0`; pedirlo al ADMIN) | No debe dejar comprarlo |
| E7 | `/codigo-campana/00000000-0000-0000-0000-000000000000` y `/codigo-campana/no-es-uuid` | Campaña que no existe |
| E8 | `/pedidos/pago-resultado` sin nada, `?external_reference=abc`, `?external_reference=-1` | El código solo cree en `external_reference` |
| E9 | `/pedidos/pago-resultado?external_reference={id de cobro de otra persona}&status=approved` | Debe decir que no existe (404 del back = "no es tuyo"), **nunca** "pago aprobado" |
| E10 | `/tienda/buscar?` con parámetros inventados largos (ej. `?q=` + 2000 letras, `?page=-1&size=100000`) | Que no truene ni pida 100 000 renglones |

## F. Romper con acciones (sin pagar) 💥

- [ ] **F1. Cantidad en el carrito.** Haces: agrega un artículo y pon cantidad `0`, `-1`, `1.5`, `99999`, `abc`,
  y más de lo que hay en existencia. Debes ver: no deja pasar ninguno; el total nunca queda negativo ni `NaN`.
- [ ] **F2. Doble clic al confirmar pedido.** Haces: con un carrito válido, da doble clic (o varios rápidos) en el
  botón que crea el pedido. Debes ver: **un solo** pedido en Mis pedidos.
- [ ] **F3. Atrás después de crear un pedido.** Haces: crea el pedido y presiona Atrás del navegador, luego vuelve a
  confirmar. Debes ver: no se crea uno repetido con el carrito ya vaciado.
- [ ] **F4. Dos pestañas.** Haces: abre el carrito en dos pestañas, confirma en una y luego en la otra. Debes ver:
  la segunda no crea un pedido vacío ni duplicado.
- [ ] **F5. Mis datos con textos raros.** Haces: en `/clientes/mis-datos`, prueba nombre de 300 letras, `<b>hola</b>`,
  `<script>alert(1)</script>`, emojis, solo espacios; teléfono con letras. **Guarda solo si deja** y luego regresa los
  datos como estaban. Debes ver: valida antes de mandar; si guarda, el texto se muestra **como texto**, sin ejecutarse.
- [ ] **F6. Cambiar contraseña con datos malos.** Haces: en `/clientes/cambiar-password`, contraseña actual equivocada,
  nueva débil, nuevas que no coinciden. **No** cambiarla de verdad. Debes ver: mensajes claros, nada se guarda.
- [ ] **F7. Favoritos repetidos.** Haces: marca y desmarca el mismo favorito muchas veces rápido. Debes ver: queda en
  el estado del último clic; no hay favoritos repetidos.
- [ ] **F8. Chat.** Haces: manda un mensaje de 1000+ caracteres, uno con `<script>…</script>` y varios seguidos muy
  rápido. Debes ver: el contador corta en 1000, el HTML se ve como texto y no se bloquea la pantalla.
- [ ] **F9. Reseña con HTML** (si hay donde dejar reseña). Igual que F8. Debes ver: se ve como texto.
- [ ] **F10. Entrega de un pedido propio.** Haces: en un pedido de C1, cambia los datos de entrega con textos largos y
  vacíos. Debes ver: valida; en un pedido **cancelado** no deja editar.

## G. Sesión 💥

- [ ] **G1. Cerrar sesión y Atrás.** Haces: cierra sesión y presiona Atrás varias veces. Debes ver: no vuelve a
  mostrar Mis pedidos ni Mis datos; si las abre, sin datos y te manda al login.
- [ ] **G2. Cerrar sesión y abrir rutas con sesión.** Haces: tras cerrar sesión abre `/pedidos/mis-pedidos`,
  `/clientes/mis-datos`, `/favoritos`, `/chat`. Debes ver: te manda a `/login`.
- [ ] **G3. Cerrar sesión en una pestaña.** Haces: abre dos pestañas con sesión, cierra sesión en una y en la otra
  intenta guardar algo (favorito, mis datos). Debes ver: la segunda pide entrar de nuevo, no guarda.
- [ ] **G4. Sesión vencida.** Haces: deja la app quieta más tiempo que la vida del token y luego navega. Debes ver:
  se renueva sola o te manda al login con un aviso, sin pantalla rota.
- [ ] **G5. Recargar en cada ruta de B.** Ya incluido en B; anotar aquí cualquiera que pierda la sesión al recargar.

## H. API directa con el token del cliente 🔌

**Haces:** consigue el token de C1 (en las herramientas del navegador, pestaña Red: el encabezado `Authorization` de
cualquier llamada) y llama a la API con `curl`/Postman. **Debes ver** el código que dice cada renglón. Un `500`
donde se espera `403`/`404` también se anota (⚠️ varios chequeos de "no es tuyo" lanzan `RuntimeException`, que
puede salir como 500 o 400 en vez de 403).

| # | Llamada | Debe responder |
|---|---|---|
| H1 | `GET /v1/ventas/...` (cualquiera) | 403 |
| H2 | `GET /v1/clientes/getAll` y `GET /v1/clientes/buscar?...` | 403 |
| H3 | `GET /v1/clientes/buscarPorIdCliente/{id de C2}` | 403 «No autorizado» |
| H4 | `GET /v1/clientes/admin/detalle/{id de C2}` | 403 |
| H5 | `GET /v1/pedidos/findPedido/{id cliente de C2}?size=10&page=0` | 200 pero con los pedidos **de C1**, nunca los de C2 |
| H6 | `GET /v1/pedidos/findPedido/{pedido de C2}/{cliente de C2}?size=10&page=0` | Vacío (no los de C2) |
| H7 | `GET /v1/pedidos/{pedido de C2}/detalle` | Error «No puedes ver el detalle…», nunca el detalle |
| H8 | `PUT /v1/pedidos/{pedido de C2}/entrega` con cualquier cuerpo | Error «No puedes editar la entrega…»; el pedido no cambia (revisar con ADMIN) |
| H9 | `GET /v1/pedidos/getAll`, `GET /v1/pedidos/buscar`, `GET /v1/pedidos/buscarClientePedido?size=10&page=0` | 403 |
| H10 | `POST /v1/pedidos/save`, `PUT /v1/pedidos/update/1`, `DELETE /v1/pedidos/delete` | 403 (`denyAll`) |
| H11 | `PUT /v1/pedidos/confirmar/{pedido de C1}` | 403 (solo ADMIN) |
| H12 | `GET /v1/usuarios/buscarClientePorIdUsuario/{id usuario de C2}` | 403 |
| H13 | `PUT /v1/usuarios/{id de C1}/rol/1` (darse rol de admin) | 403, y el rol **no** cambia |
| H14 | `GET /v1/chat/historial/usuario/{id usuario de C2}` y `/historial/cliente/{id cliente de C2}` | 403, nunca la conversación de otra persona |
| H15 | `GET /v1/chat/historial/{sesionId de otra persona}` | ⚠️ `/v1/chat/**` es público: anotar si devuelve la conversación ajena |
| H16 | `GET /v1/pagos-tarjeta/{intento de C2}` y `/pedido/{pedido de C2}/meses` | 403/404 |
| H17 | `POST /v1/pagos-tarjeta/{intento}/devolver` | 403 |
| H18 | `GET /v1/preferencias-filtro/admin-lo-que-sea` y `PUT` con un cuerpo enorme | Que no deje guardar basura sin límite |
| H19 | `POST /v1/clientes/save` (crear otro cliente) | ⚠️ solo pide sesión: anotar si un cliente puede crear clientes |
| H20 | `GET /v1/admin/datos-prueba/...`, `GET /v1/admin/cache/...` | 403 |
| H21 | `GET /actuator/env`, `/actuator/heapdump`, `/actuator/mappings` | 403 (con C1) y 401 (sin token) |
| H22 | `GET /v1/dashboard/...`, `/v1/reportes/corte-caja`, `/v1/gastos/...`, `/v1/negocio/...` | 403 |
| H23 | `POST /v1/productos/save`, `DELETE /v1/productos/deleteBy/1`, `PUT /v1/variantes/1/habilitar` | 403 |
| H24 | `GET /v1/escaner/sesiones/{id}` y `/sesiones/{id}/codigos` con ids seguidos (1, 2, 3…) | ⚠️ público: anotar si se ven códigos de otra sesión |
| H25 | `POST /v1/escaner/canal/fotos` | 403 |

### Token alterado

| # | Haces | Debe responder |
|---|---|---|
| H26 | Copia el token de C1, cambia en el payload `roles` a `["ROLE_ADMIN"]` (sin volver a firmar) y llama `GET /v1/ventas/...` | 401 |
| H27 | Igual, pero agregando pantallas de admin en `pantallas` | 401 |
| H28 | Token con `"alg":"none"` y sin firma | 401 |
| H29 | Token vencido (guardado de hace horas) | 401, y el front te manda al login |
| H30 | Token de C1 después de cerrar sesión | 401 (si el cierre de sesión invalida el token) — anotar qué pasa |

## I. Sin sesión (para comparar) 🔌

- [ ] **I1.** `GET /actuator/env` sin token → 401.
- [ ] **I2.** `GET /v3/api-docs` y `/swagger-ui/index.html` → ⚠️ públicos en QA; anotar si también lo están en prod.
- [ ] **I3.** `GET /v1/pedidos/findPedido/1?size=10&page=0` sin token → 401.
- [ ] **I4.** `GET /v1/chat/historial/1` sin token → anotar (ver H15).

---

## Qué se entrega al terminar

En `docs/RESULTADOS_PRUEBAS_QA_SESION_CLIENTE_RUTAS_2026-12-12.md`:
- Cada prueba con ✅ / ❌ / ⏸️ (no se pudo) y su 💬.
- **Hallazgos** numerados (`S-01`, `S-02`, …) con qué pasa, qué tan grave es y **qué se recomienda hacer**.
- Lo que no se pudo probar y por qué (por ejemplo, las pruebas 🔌 si no hay con qué mandar el token).
