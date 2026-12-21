# Resultados de pruebas QA del menú de administrador (desde 2026-12-13)

Plan: [PRUEBAS_QA_MENU_ADMIN_2026-12-13.md](PRUEBAS_QA_MENU_ADMIN_2026-12-13.md).
Ambiente: QA (`qa.shop.novedades-jade.com.mx`), cuenta de administrador `abel`.
Cada prueba dice qué se tenía que hacer, qué se hizo y qué se encontró.

---

## Menú 1 — Perfiles y menús

### 1.1.1 Ver la lista de menús — ✅ Pasa

- **Se tenía que hacer:** entrar a Menús y submenús y ver qué menús hay.
- **Se hizo:** se abrió `/gestion-menu`.
- **Se encontró:** 10 menús más «Sin grupo»: Tienda, Catálogo, Envíos, Pedidos, Ventas, Reportes, Rifas,
  Flores eternas, Marketing y Sistema. Cada uno tiene ✏️ y 🗑️ («Sin grupo» no). El menú pide nombre,
  icono y orden; la pantalla pide nombre, ruta, icono, orden, descripción y descripción del botón.
  La página dice que esto «luego arma el sidebar», pero el menú izquierdo está escrito en el front
  (ver 1.4.4).

### 1.1.2 Comparar con el menú izquierdo — ⚠️ Pasa con observaciones

- **Se tenía que hacer:** ver que cada pantalla del menú izquierdo esté en Menús y submenús.
- **Se hizo:** se comparó grupo por grupo, y se contaron las pantallas de `ROLE_ADMIN` en Gestión de roles.
- **Se encontró:**
  - `ROLE_ADMIN` tiene 55 pantallas: Tienda 1, Catálogo 9, Envíos 2, Pedidos 2, Ventas 4, Reportes 3,
    Rifas 4, Flores 6, Marketing 5, Sistema 13 y Sin grupo 6.
  - Catálogo y Envíos coinciden con el menú izquierdo, pero el orden guardado no es el que se ve.
  - «📷 Escáner del celular» está dentro de Ventas, y en el menú izquierdo sale suelto arriba.
  - «Escáner QR» y el botón **Negocio abierto/cerrado** no son pantallas: no se pueden dar ni quitar.

### 1.2.1 Ver los perfiles — ⚠️ Pasa con observaciones

- **Se tenía que hacer:** abrir Gestión de roles y revisar qué perfiles hay y qué deja configurar.
- **Se hizo:** se abrió `/gestion-menu/roles` y se revisó `ROLE_ADMIN` grupo por grupo. No se cambió nada.
- **Se encontró:**
  - Perfiles en QA: `ROLE_ADMIN` (55 pantallas, no se puede borrar), `ROLE_USER` (0), `ROLE_USUARIO` (1),
    `ROLE_EMPLEADO` (0), `ROLE_CAJERO` (0), y dos que quedaron de pruebas viejas: `ROLE_QA_PRUEBA_17` y
    `ROLE_QA_PRUEBA_18`.
  - «Menús y submenús» y «Gestión de roles» están protegidas para `ROLE_ADMIN` (🔒). Está bien.
  - Por pantalla se marca «ver» y «✏️ Editar», y hay **acciones** (botones y filtros) que se dan por perfil:
    los 9 filtros de Productos, sus botones (eliminar, habilitar, crear artículos, compartir imagen,
    editar, escanear, Excel sin artículos), escanear en Agregar producto y Carga rápida, generar código,
    eliminar y editar en Categorías, agregar/editar/eliminar en Gastos, actualizar/eliminar/reactivar en
    Usuarios, «Limpiar BD» en Reconciliación, eliminar menú y submenú, eliminar rol, eliminar variable en
    Personalización y verificar correo en Clientes.
  - `ROLE_ADMIN` no tiene ✏️ Editar en Grupos de precio, Campañas, Fletes, Filtros por defecto y Ayuda
    contextual (1.4.7).

### Hallazgo del código: rutas que solo deja pasar a `ROLE_ADMIN` (1.4.6)

El dueño pidió que todo se pueda dar a un usuario o a un perfil. En el back hay **32 reglas** que piden
`ROLE_ADMIN` sin importar las casillas de Gestión de roles. Si se le da una de estas pantallas a otro
perfil, la pantalla sale pero el back contesta 403:

- Grupos de precio, campañas, fletes y cálculos de precio.
- Ventas, pagos, Mercado Pago, devolver pago con tarjeta y aceptar meses sin intereses.
- Pedidos de admin (buscar, ver, notificar, datos del cliente, precio, pasar a cliente, editar y borrar)
  y cobrar de contado un grupo de pedido.
- Reportes: revisión de ventas, corte de caja y ventas por categoría.
- Imágenes y su caché, fotos del escáner por canal, responder reseñas y datos de prueba.

**Recomendación:** cambiar esas reglas a `pantalla(...)` / `pantallaEscribir(...)` de su pantalla, como
ya están las de productos, gastos o roles. `ROLE_ADMIN` sigue pasando siempre, así que al admin no le cambia nada.

### Cómo está hecho Perfiles y menús (para tenerlo claro)

Hay tres pantallas y un dato que viaja en la sesión:

| Pieza | Qué guarda | Dónde vive |
|---|---|---|
| **Menús y submenús** (`/gestion-menu`) | El catálogo: cada menú (grupo) y sus pantallas, con nombre, ruta, icono y orden | tablas `menu` y `submenu` |
| **Gestión de roles** (`/gestion-menu/roles`) | Por perfil: qué pantallas **ve**, en cuáles **✏️ Edita** y qué **acciones** (botones y filtros) tiene | `rol_submenu`, `rol_submenu_escritura`, `rol_accion` |
| **Usuarios → editar usuario** | El perfil de la persona y sus **excepciones**: darle o quitarle una pantalla solo a ella | `usuario_submenu` (columna `concedido`) |
| **La sesión (JWT)** | Al entrar, el back calcula las pantallas que la persona tiene (perfil + excepciones) y las mete en la sesión | por eso, después de cambiar permisos, la persona tiene que **volver a entrar** |

Cómo se usa eso:

- **El back** revisa cada llamada con las reglas de `SecurityConfig`: `pantalla("ruta")` para leer y
  `pantallaEscribir("ruta")` para guardar. `ROLE_ADMIN` pasa siempre. Las 32 reglas de arriba (1.4.6)
  todavía piden `ROLE_ADMIN` a secas.
- **El front** esconde lo que no se tiene: cada enlace del menú izquierdo sale solo si la ruta está en
  las pantallas de la sesión. Pero **qué grupos y qué enlaces existen** está escrito en el código del menú
  (`navbar`), no sale de Menús y submenús.

### Qué se puede configurar y qué no (resumen para el dueño)

| Se puede configurar hoy | No se puede, o tiene un riesgo |
|---|---|
| Crear perfiles nuevos | El menú izquierdo está escrito en el código: un menú o pantalla nueva no aparece sola (1.1.3) |
| Darle a un perfil Ver, ✏️ Editar y acciones por pantalla | **Renombrar un perfil le borra todos sus permisos** (1.2.6). En `ROLE_ADMIN` sería grave |
| Dar o quitar una pantalla (solo Ver) a una persona | A una persona no se le puede dar Editar ni acciones sueltas, solo por perfil (1.3.4) |
| Crear menús y pantallas en el catálogo | Las acciones (botones) solo se crean con SQL; no hay pantalla para eso |
| | `ROLE_ADMIN` se puede renombrar desde la pantalla (1.2.3) |
| | Se pueden crear dos perfiles con el mismo nombre (1.2.3); un segundo `ROLE_USUARIO` rompería el registro de clientes |
| | Se pueden crear dos pantallas con la misma ruta (1.1.4) |
| | Borrar un menú o una pantalla le quita ese permiso a todos los perfiles y personas sin avisar (1.1.7) |
| | Quien tenga ✏️ Editar en Usuarios puede ponerle `ROLE_ADMIN` a cualquiera, incluso a sí mismo |
| | Quien tenga ✏️ Editar en Gestión de roles puede darle todo a su propio perfil |
| | Las excepciones por persona solo las ve `ROLE_ADMIN` (la pantalla de editar usuario es solo de admin) |

### 1.1.3 Crear `🧪 QA MENU` con la pantalla `QA PANTALLA` — ❌ No aparece en el menú izquierdo

- **Se tenía que hacer:** crear un menú y una pantalla nuevos y ver si salen en el menú izquierdo.
- **Se hizo:** se creó `🧪 QA MENU` y dentro `QA PANTALLA` con la ruta `qa/pantalla-prueba`.
- **Se encontró:** los dos se guardan y salen en Gestión de roles y en las excepciones del usuario, pero
  **nunca** salen en el menú izquierdo, ni después de recargar. El menú izquierdo es una lista fija del
  front (`GROUP_ROUTES` en `navbar.component.ts`).

### 1.1.4 Datos malos al crear — ⚠️ Pasa con observaciones

- **Se tenía que hacer:** probar nombre vacío, ruta vacía, ruta repetida y orden negativo.
- **Se hizo:** se intentó cada uno en el menú y en la pantalla.
- **Se encontró:**
  - Nombre de menú vacío: no deja ✅. Nombre de menú repetido: no deja, con aviso ✅.
  - Pantalla con nombre o ruta vacíos: no deja ✅.
  - **Orden −1: lo acepta** ⚠️.
  - **Ruta repetida (`productos/buscar`): la acepta** ❌. Quedan dos pantallas con la misma ruta; dar una
    y no la otra deja el permiso a medias. Se borró la repetida.

### 1.1.5 Borrar la única pantalla de un menú — ⚠️ Pasa con observaciones

- **Se tenía que hacer:** ver qué pasa al borrar la última pantalla de un menú.
- **Se hizo:** se intentó borrar la única pantalla de `🧪 QA MENU`.
- **Se encontró:** el back no deja (bien) ✅, pero el front solo dice «Error al eliminar el registro», sin
  decir por qué ⚠️.

### 1.1.6 Borrar una pantalla — ✅ Pasa

- **Se hizo:** se borró la pantalla de ruta repetida. Pide confirmación y desaparece.

### 1.1.7 Borrar un menú con pantallas dadas a un perfil — ✅ Pasa (con aviso pendiente)

- **Se encontró en el código:** al borrar un menú o una pantalla, la base borra sola (en cascada) esa
  pantalla de todos los perfiles y de las excepciones de cada persona, **sin avisar** a quién se le quitó.
- **Se hizo (2026-12-14, 19:45, en la limpieza):** se borró `🧪 QA MENU`, que tenía la pantalla
  `QA PANTALLA` (`/qa/pantalla-prueba`). Pide confirmación con el texto «Sus submenús se eliminan
  también». El menú desapareció y `QA PANTALLA` no quedó suelta en «Sin grupo»: se borró junto con él ✅.
  El aviso no dice cuántos perfiles o personas tenían esa pantalla ⚠️ (recomendación 3).

### 1.2.2 Crear un perfil — ✅ Pasa

- **Se hizo:** se creó `ROLE_QA_PERFIL`. Quedó con 0 pantallas.

### 1.2.3 Nombre vacío o repetido, y tocar `ROLE_ADMIN` — ❌ Falla

- **Se encontró:**
  - Nombre vacío: no deja ✅.
  - **Nombre repetido (`ROLE_CAJERO`): lo crea** ❌. Se borró el repetido.
  - `ROLE_ADMIN`: el 🗑️ está apagado ✅, pero **el ✏️ sí deja cambiarle el nombre** ❌ (se canceló, no se
    cambió). Varias partes del back buscan el perfil por el nombre `ROLE_ADMIN`.

### 1.2.4 Marcar acciones antes de Ver — ✅ Pasa

- Las acciones y Editar salen apagadas con el aviso «Primero hay que marcar Ver».

### 1.2.5 Dar Productos (Ver, Editar y escanear) y avisar cambios sin guardar — ✅ Pasa

- Al marcar sale «Cambios sin guardar en esta pantalla» con Descartar y 💾 Actualizar. Al guardar dice
  «Actualizado» y el perfil pasa a «1 pantallas».

### 1.2.6 Renombrar un perfil — ❌ Falla grave

- **Se tenía que hacer:** cambiarle el nombre a un perfil que ya tiene permisos.
- **Se hizo:** `ROLE_QA_PERFIL` (con Productos Ver, Editar y escanear) se renombró a `ROLE_QA_PERFIL2`.
- **Se encontró:** el perfil quedó con **0 pantallas**, también después de recargar. El renombrar manda
  solo `{id, nombreRol}` y el back guarda el perfil completo con las listas vacías
  (`AbstractController.update` → `save`). **Si alguien renombra `ROLE_ADMIN`, el admin se queda sin nada.**

### 1.2.7 Borrar un perfil que tiene personas — ✅ Protegido (visto en el código)

- La confirmación dice «No se puede eliminar si hay usuarios con este rol asignado», y el back lo
  bloquea desde el 2026-11-15 (`RolesServiceImpl.delete` cuenta las personas con ese perfil). No se
  apretó «Sí, eliminar» sobre `ROLE_USUARIO` para no arriesgar el perfil de los clientes.

### 1.3.1 Ver las excepciones de una persona — ✅ Pasa

- **Se hizo:** se abrió `qa.prueba17` en Usuarios → editar.
- **Se encontró:** sale su perfil (lista con todos, incluido `ROLE_ADMIN`) y «🔓 Excepciones de pantalla»,
  agrupadas por menú. Cada pantalla es un botón de tres estados: «Según su rol», «✅ Se le dio acceso» y
  «🚫 Se le quitó acceso».

### 1.3.2 y 1.3.3 Dar y quitar una pantalla a una sola persona — ⚠️ Falta confirmar

- **Se hizo:** se le dio clic tres veces a Catálogo › Productos.
- **Se encontró:**
  - 1.er clic: «✅ Se le dio acceso» y el grupo dice «1 excepción(es)» ✅.
  - 2.º clic: debía cambiar a «🚫 Se le quitó acceso», pero **siguió diciendo «Se le dio acceso»**, sin
    error ⚠️.
  - 3.er clic: mostró un momento «🚫 Se le quitó acceso» y luego «Según su rol».
  - En el back el cambio se guarda bien (busca la excepción y le cambia `concedido`). Parece que la
    pantalla muestra el estado **un clic tarde**. Falta confirmarlo recargando la página entre clics.
- Quedó sin excepciones.

### 1.3.4 Dar Editar o una acción a una sola persona — ❌ No existe

- Las excepciones por persona solo cubren **Ver**. Editar y las acciones solo se dan por perfil
  (`submenusEscritura` y las acciones salen solo del perfil).

### 1.2.8 en adelante: probar el perfil con una cuenta de prueba — ✅ funciona, con 2 huecos

- **Se hizo (2026-12-14):** a `ROLE_QA_PRUEBA_17` se le dejaron solo 3 pantallas: Tienda, Catálogo ›
  Productos (solo Ver) y Clientes (solo Ver), sin Editar ni acciones. Como admin, en Usuarios se le puso
  ese perfil a la cuenta `qa.reg.03` (tenía `ROLE_USUARIO`), se salió y se entró con `qa.reg.03`.
- **Punto de partida:** con `ROLE_USUARIO` (cliente normal), abrir a mano `/usuarios/buscar` muestra
  «Esa pantalla no está disponible para tu cuenta» y lo regresa a la Tienda. ✅

| Qué se revisó con `qa.reg.03` y el perfil de prueba | Resultado |
|---|---|
| El menú muestra Productos (dentro de Catálogo) y Clientes, que da el perfil | ✅ Solo esas 2 de Catálogo y Clientes; nada de Ventas, Reportes, Sistema, Rifas, etc. |
| El menú también muestra Mis pedidos, Ramos de flores, Arma tu ramo, Promociones activas, Favoritos, Chat y QR | ⚠️ Salen aunque el perfil no los tiene: son del cliente y están fijos en el código para cualquier cuenta con sesión. No se pueden quitar desde Gestión de roles. |
| Productos (`/productos/buscar`) sin Editar | ✅ Abre y cada producto solo trae «🔍 Detalle». No salen Actualizar, Artículos, Imagen ni Deshabilitar. |
| Clientes (`/clientes/buscar`) sin Editar | ✅ Abre la lista y cada cliente solo trae «👁» (ver). |
| Abrir a mano `/gestion-menu/roles` | ✅ «Esa pantalla no está disponible para tu cuenta» y lo manda a la Tienda. |
| Abrir a mano `/usuarios/buscar` | ✅ Mismo aviso y lo manda a la Tienda. |
| Abrir a mano `/productos/agregar` (el perfil no la tiene) | ❌ **Sí abre** el formulario «Agregar Producto». La ruta solo pide sesión (`producto-routing.module.ts`: `canActivate: [AuthGuard]`, sin `PantallaGuard`). Al guardar, el back sí lo frena: `POST /v1/productos/save` pide la pantalla `productos/agregar` o Editar en Productos (`SecurityConfig` ~331), así que contestaría 403. No se guardó nada para comprobarlo (revisado en el código). |
| Back de Clientes | ⚠️ Leído en el código: `GET /v1/clientes/buscar` pide la pantalla y `PUT update` / `DELETE` piden Editar (✅). Pero el resto de `/v1/clientes/**` (por ejemplo `save`) solo pide sesión (`SecurityConfig` ~466). El comentario dice que el control de dueño está en `ClienteControllerImpl`; falta probar que una cuenta sin la pantalla no pueda dar de alta clientes de otros. |

**Conclusión:** los permisos por perfil sí responden: el menú se arma con lo que trae el perfil, Ver sin
Editar quita los botones de guardar, y las pantallas que no tiene se bloquean en el front y en el back. Los
huecos son (1) pantallas del cliente que siempre salen y no se configuran y (2) rutas como
`/productos/agregar` que abren sin revisar la pantalla (el back sí frena el guardado).

**Qué decidió el dueño y qué se hizo (2026-12-14):**

- **Hueco 1, corregido en el front** (PR #8 de `producto_venta_online`, a `qa`): si el perfil no tiene una
  pantalla, no sale en el menú (ya pasaba) **y tampoco abre escribiendo la dirección**. La causa era que el
  `PantallaGuard` puesto en el módulo completo dejaba pasar con cualquier pantalla del mismo grupo (con
  «Productos» abría «Agregar producto»). Ahora cada pantalla pide la suya exacta en Productos, Configuración
  (`admin/*`), Rifas, Gastos, Gestión de menú/roles y Reportes/Corte de caja. Actualizar y Detalle de
  producto los cuida «Productos», y el alta de gasto «Gastos», porque se abren desde esa lista.
  ✅ Probado en `qa` ya unido (2026-12-14, 19:22): con `qa.reg.03` y el perfil de prueba, abrir a mano
  `/productos/agregar` da «Esa pantalla no está disponible para tu cuenta.» y regresa a la Tienda.
  `/productos/buscar` sigue abriendo y su «🔍 Detalle» abre el detalle del producto.
- **Hueco 2, se queda así:** las pantallas del cliente las ve toda cuenta con sesión. Lo que el dueño pidió
  cuidar es que **cada quien vea solo lo suyo**. Revisado en el código del back:

| Qué | Cómo se cuida | Resultado |
|---|---|---|
| Mis pedidos (`findPedido`, por cliente y por número) | Si no es admin, usa el cliente de la sesión e ignora el de la dirección | ✅ |
| Detalle del pedido y cambiar datos de entrega | Si no es admin y el pedido no es suyo, lo rechaza | ✅ |
| Buscar pedidos de todos (`buscarClientePedido`, `getAll`) | Solo administrador | ✅ |
| Mis datos (`/v1/clientes/save`) | Si no es admin, solo puede guardar con su propia cuenta; el número de cliente que mande se ignora si aún no tiene | ✅ |
| Ver un cliente por número, correo y preferencias | Solo el dueño o el admin (403 «No autorizado») | ✅ |
| Favoritos | Siempre los de la cuenta de la sesión | ✅ |
| Chat (historial por usuario, cliente o conversación) | Solo el dueño o el admin | ✅ |
| Ramos de flores (detalle, revalidar, cancelar) | Solo el dueño o el admin | ✅ |
| Pagos anulados de un pedido (`/v1/abonos/{pedido}/anulados`) | Bastaba la pantalla de Mis pedidos para ver los de cualquier pedido | ❌ → corregido en el PR #24 del back: solo dueño, admin o quien puede anular pagos |

  El PR #24 ya está en `qa` (2026-12-14). La primera subida a QA falló porque el servidor de Maven
  respondió «demasiadas peticiones» (429), no por el código; se volvió a correr y pasó.
  ⏳ Falta confirmarlo con dos cuentas de cliente: que una no vea los pedidos, datos, favoritos ni pagos
  anulados de la otra. Desde el navegador no se puede pedir el pedido de otro cambiando el número, así que
  la parte de los pagos anulados se prueba llamando a la API con la sesión de un cliente (casos en
  `docs/148_TESTS_PENDIENTES.md`).

**Limpieza de QA (2026-12-14, 19:45, con la cuenta de administrador):**

- `qa.reg.03` regresó a `ROLE_USUARIO` (su perfil de cliente) ✅.
- Se borró el perfil de prueba `ROLE_QA_PERFIL2` (0 pantallas, nadie lo tenía) ✅.
- Se borró el menú de prueba `🧪 QA MENU` con su pantalla (ver 1.1.7) ✅.
- Se dejaron como estaban `ROLE_QA_PRUEBA_17`, `ROLE_QA_PRUEBA_18` y sus usuarios `qa.prueba17` y
  `qa.prueba18`, porque son de pruebas anteriores; se borran solo si el dueño lo pide.

### Recomendaciones para Perfiles y menús (sin cambiar código todavía)

En orden de urgencia:

1. **Renombrar un perfil no debe borrar sus permisos.** Que el renombrar solo cambie el nombre (un
   método propio en `RolesServiceImpl`), y que `ROLE_ADMIN` no se pueda renombrar.
2. **No dejar dos perfiles con el mismo nombre** ni dos pantallas con la misma ruta (validar en el back
   y poner índice único en la base).
3. **Avisar antes de borrar un menú o pantalla** cuántos perfiles y personas la tienen.
4. **Cuidar quién puede dar `ROLE_ADMIN`:** que solo un `ROLE_ADMIN` pueda asignar `ROLE_ADMIN` o tocar
   su propio perfil.
5. **Arreglar el estado de las excepciones** (mostrar lo que el back guardó después de cada clic).
6. Mensaje claro al borrar la última pantalla de un menú, y no aceptar orden negativo.
7. Más adelante: armar el menú izquierdo con lo que guarda Menús y submenús (F1.4 del inventario), y
   permitir Editar y acciones por persona si hace falta.
8. **Que toda pantalla del panel revise su permiso al abrirse**, no solo la sesión. Hoy `/productos/agregar`
   abre para cualquiera con sesión (el back frena el guardado, pero la persona llena todo y al final le sale
   error). Poner `PantallaGuard` con `data: { pantalla: 'productos/agregar' }` y revisar las demás rutas del
   panel que solo tienen `AuthGuard`.
9. **Que las pantallas del cliente** (Mis pedidos, Ramos de flores, Arma tu ramo, Promociones activas,
   Favoritos, Chat) **también se puedan configurar** por perfil, en vez de salir fijas para toda cuenta con
   sesión. Así un perfil de empleado puede no verlas.

### Re-prueba de las 4 fallas ya corregidas (2026-12-14) — ✅ las 4 pasan

Correcciones: PR #26 y #27 del back y PR #9 del front, ya en `qa`. Antes de probar, el dueño corrió en
QA `migration_usuario_submenu_escritura.sql` (anotado en `docs/migraciones.md`). Cuenta: `abel`
(administrador).

| Falla | Qué se hizo | Resultado |
|---|---|---|
| 1.2.6 Renombrar un perfil le borraba los permisos | Se renombró `ROLE_QA_PRUEBA_17` (3 pantallas) y se regresó a su nombre | ✅ Conserva sus 3 pantallas |
| 1.2.3 Nombres repetidos y tocar `ROLE_ADMIN` | Crear y renombrar con un nombre que ya existe (con mayúsculas o minúsculas distintas), y con nombre vacío | ✅ No deja; con vacío dice «El nombre del perfil no puede ir vacío.». El ✏️ de `ROLE_ADMIN` y `ROLE_USUARIO` sale apagado |
| 1.3.4 A una persona solo se le podía dar Ver | En `qa.prueba17`, Catálogo → Productos, se le dio vuelta al botón ✏️: «Editar según su rol» → «Puede editar» → «No puede editar» → «Editar según su rol» | ✅ Cada clic se guarda; «Puede editar» sigue ahí al salir y volver a abrir la persona. Se dejó en «Editar según su rol» |
| 1.1.3 Un menú nuevo no salía en el menú izquierdo | Se creó el menú `🧪 QA prueba menú nuevo` con dos pantallas: `QA Aviso de privacidad` (ruta `privacidad`, que sí existe) y `QA ruta inventada` (ruta `qa-ruta-que-no-existe`). Se le dieron las dos a `abel` como excepción | ✅ Al guardar la ruta inventada avisa «Guardado, pero la ruta no existe en la tienda» y la tabla marca «⚠️ no existe en la app». En el menú izquierdo apareció el grupo 🧪 solo con `QA Aviso de privacidad`; la ruta inventada no sale |

⏳ Falta ver el efecto de 1.3.4 entrando como `qa.prueba17` (necesita que el dueño ponga su contraseña).

**Detalles encontrados en la re-prueba (sin corregir):**

- En las excepciones de Usuarios, las filas que ahora tienen el botón ✏️ se ven apretadas: el nombre de la
  pantalla se parte en una columna angosta y el texto del ✏️ se enciman con el de Ver (pantalla de 1440 px).
- El contador «N excepción(es)» de un grupo solo aparece después de abrirlo.
- Sigue lo de 1.1.5: al borrar la última pantalla de un menú, el back no deja (a propósito), pero la
  pantalla solo dice «Error al eliminar el registro». La causa: `AbstractController.delete` atrapa todo y
  responde 500 con ese texto fijo, así que el motivo nunca llega.
- El ⚠️ que sale junto al nombre de una pantalla en Menús y submenús quiere decir «sin descripción» (el
  botón ℹ️ de Gestión de roles no tendrá nada que mostrar). No es falla.

**Limpieza (2026-12-14, 21:07):** a `abel` se le regresaron las dos pantallas de prueba a «según su rol»;
se borró `QA Aviso de privacidad` y luego el menú `🧪 QA prueba menú nuevo` (con eso se fue
`QA ruta inventada`). El grupo 🧪 ya no sale en el menú izquierdo.

---

## Menú 2 — 📦 Catálogo (2026-12-15)

Cuenta: `abel` (administrador). Productos de prueba: códigos `QA2026121501` («QA PRODUCTO
DUPLICADO»), `QA2026121502` («QA EMOJI 👜✨ PRUEBA») y `QA2026121599`. Se les da de baja lógica al
final del menú.

### Resumen

| Pantalla | Resultado | Correcciones |
|---|---|---|
| 2.1 Agregar producto | ❌ 2 fallas → corregidas y ✅ re-probadas; segunda vuelta (2026-12-16): ❌ código en textos y precio $0 → corregidos y ✅ re-probados | Back PR #31, #46 y #47, front PR #12, #29 y #30 (unidos) |
| 2.2 Productos | ✅ Pasa (2.2.7 subir imagen queda para el dueño) | — |
| 2.3 Agregar artículo | ❌ 3 fallas → corregidas y ✅ re-probadas; segunda vuelta (2026-12-16): ❌ código en textos → corregido y ✅ re-probado; permisos por perfil ✅ | Back PR #32 y #48, front PR #13, #31 y #32 (unidos) |
| 2.4 Carga rápida de imágenes | ⏸ Para el dueño (hay que subir fotos) | — |
| 2.5 Categorías | ❌ 2 fallas → corregidas y ✅ re-probadas (2026-12-16) | Back PR #33, front PR #14 (unidos) |
| 2.6 Grupos de precio | ❌ 5 fallas → corregidas y ✅ re-probadas (2026-12-15) | Back PR #34 y #39, front PR #15 y #18 (unidos) |
| 2.7 Campañas | ❌ 5 fallas → corregidas y ✅ re-probadas (2026-12-16) | Back PR #40, front PR #19 y #20 (unidos) |
| 2.8 Fletes | ✅ Pasa; flete vacío = $0 se queda (decisión del dueño) y lo vendido usa el flete actual | Back PR #45, front PR #28 (unidos) |
| 2.9 Cargar Excel | ⏸ Para el dueño (hay que subir un archivo) | — |
| 2.10 Campaña y descuentos en la cinta (nuevo) | ✅ Pasa en QA (2026-12-16); 2 detalles de la pantalla del admin corregidos, ⏳ falta subirlos | Back PR #42, front PR #21 (unidos) |

### 2.1 Agregar producto

- ✅ 2.1.1, 2.1.5, 2.1.6 y 2.1.7.
- ❌ 2.1.2: un nombre de solo espacios se guardaba.
- ❌ 2.1.4: un código de barras repetido pisaba el otro producto sin avisar.
- Re-prueba tras PR #31 y #12: ✅ solo espacios → «No puede ser solo espacios» y Guardar apagado;
  ✅ stock −5 → «No puede ser negativo»; ✅ código repetido → aviso 409 que dice de qué producto es, y
  ese producto no cambió.

#### 2.1 segunda vuelta (2026-12-16)

- ❌ A. Código en los textos: un nombre y una descripción con etiquetas o script se guardaban.
  Arreglo: back PR #46 (rechaza código en nombre, marca, descripción, color y contenido → 400) y
  front PR #29 (el campo dice «No puede llevar código. Escribe solo el texto.» y Guardar se apaga).
  Re-prueba ✅ en el front. El 400 del back no se alcanza desde el navegador porque el front bloquea
  antes; se revisó en el código.
- ✅ B. Letras en precio de compra → «Número válido requerido» y Guardar apagado.
- ❌ C. Precio de venta $0 se guardaba. Decisión del dueño: no se deja. Back PR #47 (400 «El precio
  de venta tiene que ser mayor a $0.») y front PR #30. Re-prueba ✅: venta 0 → «Tiene que ser mayor a
  $0.»; con 0.01 se activa Guardar.
- ✅ D. Calculadora de flete: cambiar el flete de un producto pregunta si se actualiza el viaje; «No»
  deja el viaje igual. Texto nuevo del aviso ✅ tras PR #29.
- ✅ Producto con 1 de stock: el diálogo de artículos ya trae ese 1 repartido y se guarda bien.
- Detalle menor sin corregir: con textos inválidos el pie dice «Falta llenar» aunque estén llenos.

### 2.2 Productos

- ✅ 2.2.1 Buscar por nombre y por código. Hay que tocar «Limpiar filtros» primero, porque la pantalla
  abre con Habilitados + JUGUETES.
- ✅ 2.2.2 Búsquedas raras (`%`, comillas, etiquetas) → «No se encontraron productos», sin error.
- ✅ 2.2.3 Filtros Habilitados / No habilitados.
- ✅ 2.2.4 Detalle. Observación: no muestra precio ni marca.
- ✅ 2.2.5 Editar precio y descripción.
- ✅ 2.2.6 Datos malos al editar: solo espacios, precio −10, quitar más stock del que hay y código de
  otro producto no dejan guardar.
- ⏸ 2.2.7 Subir imagen: el navegador de pruebas se reinicia al abrir el selector de archivos. Para el
  dueño.
- ✅ 2.2.8 Deshabilitar y habilitar. Observación: no pide confirmación (se puede deshacer).
- ✅ 2.2.9 La ✕ pide confirmación y Cancelar no cambia nada.
- ✅ 2.2.10 Excel sin artículos se descarga sin error (falta que el dueño lo abra).
- ✅ 2.2.11 La lista carga de 10 en 10 sin repetidos ni huecos.

#### Re-prueba de Productos con los PR 36 (back) y 16 (front), 2026-12-15

Con el script `migration_accion_productos_detalle.sql` corrido en QA por el dueño y después de volver
a entrar como `abel`:

- ✅ Buscar con una etiqueta de imagen con `onerror` → «La búsqueda no puede llevar código. Escribe
  solo el nombre o el código.» Lo rechaza el back.
- ✅ Buscar `javascript:alert` → el mismo mensaje.
- ✅ El buscador no deja escribir más de 100 letras.
- ✅ Buscar `%A%` → «No se encontraron productos» (el `%` ya no funciona como comodín).
- ✅ Dar clic en el buscador con texto selecciona todo (SONAJA → clic → escribir «x» deja «X»).
- ✅ Las tarjetas muestran «🔍 Detalle» y la foto abre el Detalle.
- ✅ Detalle de Great Jeans (id 270): Marca JEANS, $350.00, 10 unidades, ✕ en cada foto y el botón
  «Compartir imágenes con sus artículos». Contenido y categoría no salen porque ese producto no los
  tiene.
- ✅ Detalle de un producto que no existe (id 9999999) → regresa a la lista de Productos.
- ❌→✅ Antes de correr el script, con el front nuevo, el admin no veía «Detalle» y al abrirlo por
  dirección salía «Esa pantalla no está disponible para tu cuenta». Se arregló con el script y
  volviendo a entrar. Por eso en prod el script va antes del front
  (`docs/PASOS_A_PROD_RONDAS_QA_2026-12-15.md`).
- ✅ La etiqueta «🔒 Deshabilitado» sale en el Detalle del producto QA apagado «QA Prueba 18 M-OFF»
  (id 651), con su marca, precio, stock y, para admin, la ✕ sobre la foto y «Compartir imágenes con sus
  artículos».
- ⚪ «Sin precio»: no se pudo probar. La etiqueta solo sale cuando el producto no tiene precio de venta
  (`precioVenta` vacío) y en QA no hay ningún producto así.
- ⚪ Perfil que no es admin: revisado solo en la configuración, por decisión del dueño (2026-12-15).
  Como admin, en Usuarios, `qa.prueba17` tiene `ROLE_QA_PRUEBA_17`; en Gestión de roles ese perfil tiene
  Productos con solo «Ver detalle» de las acciones del Detalle («Quitar fotos» y «Pasar fotos a sus
  artículos» sin marcar). No se pudo ver en pantalla porque la contraseña de `qa.prueba17` no entró en QA
  («Usuario o contraseña incorrectos»). Una cuenta de cliente (`qa.reg.03`) no ve Productos: al abrir
  `/productos/buscar` regresa a la tienda con «Esa pantalla no está disponible para tu cuenta» ✅.
- ✅ Agregar artículos con el PR 17 del front (stock lleno solo), probado en QA sin guardar nada:
  - «Jeans Skinny» (libre 1), 1 artículo → stock 1 sin tocar «Aplicar».
  - «Jeans holgado con bordado» (libre 6), 1 artículo → stock 6.
  - Mismo producto, 6 artículos → cada uno con stock 1 («Repartido: 6 · Te quedan 0»).
  - Escribir 3 a mano en el artículo 1 y bajar a 2 artículos → el 1 se queda en 3 y el 2 queda vacío
    con «⚠️ Falta: stock»; «Guardar» queda apagado hasta llenarlo.

### 2.3 Agregar artículo

- ✅ 2.3.1 y 2.3.2 Alta de un artículo (ROJO · M). No se pudo ver en la tienda porque sin foto no sale.
- ❌ 2.3.3 Stock −1 se guardaba.
- ❌ 2.3.4 El mismo color, talla y marca se guardaba dos veces.
- ❌ Extra: en Productos, el buscador de admin no encontraba productos sin foto.
- Re-prueba tras PR #32 y #13: ✅ los tres.

#### 2.3 segunda vuelta (2026-12-16)

- ❌ Código en los textos: un artículo con etiquetas en presentación, marca y descripción y
  «javascript:» en contenido neto se guardaba. Arreglo: back PR #48 (`Utils/TextoSinCodigo`, 400) y
  front PR #32 (mismo aviso en Agregar y en Editar artículo).
  Re-prueba ✅: talla con script y descripción con una imagen con onerror → «No puede llevar código.»
  y Guardar apagado; un color normal («Rojo y negro») no marca error. Al editar un artículo viejo que
  ya traía código, la pantalla marca esos campos y no deja actualizar. En la tienda ese texto se ve
  como texto, no se ejecuta.
- ✅ Stock: letras no entran; −5 → «no puede ser negativo»; más de lo libre → «solo quedan N» y
  Guardar apagado.
- ✅ Pantalla (PR #31 del front): el buscador de producto ya tiene altura normal y Volver es solo la
  flecha, pegada al formulario.
- Permisos por perfil, con `qa.prueba17` (perfil `ROLE_QA_PRUEBA_17`):
  - ✅ Solo Ver: el back responde 403 y no guarda nada. ⚠️ En el front Guardar sigue activo.
  - ✅ Ver y Editar: guarda el artículo.
  - ⚠️ Una talla larga solo da error al guardar (el campo no tiene límite).
  - Al terminar se dejó el perfil sin Agregar artículo y `qa.reg.03` otra vez como usuario normal.
- Propuestas para el front (sin hacer): sin Editar, avisar al abrir y apagar Guardar; poner límite
  de largo a talla y demás textos; un mensaje más claro cuando el back dice que no hay permiso.

### 2.4 Carga rápida de imágenes

⏸ Todo pide subir fotos. Además, la pantalla no hace lo que dice el documento: cada foto crea un
producto borrador. Hay que actualizar el documento o la pantalla.

### 2.5 Categorías

- ✅ Nombre vacío no deja.
- ❌ Nombre de solo espacios se guardaba (quedó una categoría en blanco en QA).
- ✅ Repetido («bolsa») no deja, pero el texto decía «…ya está registrado». Se cambió a «ya existe.
  Escribe un valor diferente.».
- ✅ Paginación y editar.
- ❌ Quitar pedía confirmación pero no borraba: el servicio no tenía su propio borrado y el genérico no
  hace nada.
- 2.5.1: el filtro de la tienda solo lista categorías que tienen artículos con stock y foto. Es así a
  propósito; el documento espera otra cosa.
- Correcciones en PR #33 y #14, ya unidos. Re-prueba en QA:
  - ✅ (2026-12-15) Solo espacios ya no se guarda y el repetido dice «ya existe. Escribe un valor
    diferente.».
  - ✅ (2026-12-16) Quitar sí borra: se creó «QA PRUEBA QUITAR CATEGORIA», se quitó con «Sí, eliminar»
    y ya no aparece al recargar. Ojo: es un borrado de verdad, no baja lógica; el aviso dice que los
    productos y artículos que la usan quedan sin categoría.
- Limpieza: la categoría en blanco ya no está en la lista (quedan 21 categorías en 3 páginas).
  ⏳ `QA CATEGORIA EDITADA` sigue en QA; se quita cuando el dueño lo diga.

### 2.6 Grupos de precio por cantidad

- ✅ 2.6.2 Mínimo 0 y −1 → Guardar apagado.
- ❌ 2.6.2 Un precio de promoción ($100) más caro que el precio normal ($95) se guardaba. No tenía
  efecto (siempre se cobra el más barato), pero confundía. Corregido en PR #34 y #15: la pantalla
  muestra el precio normal, avisa y apaga Guardar, y el back contesta 400.
- ✅ 2.6.1 `QA GRUPO` con «QA PRODUCTO DUPLICADO» a $80 y mínimo 2 (solo hay 2 piezas habilitadas):
  con 2 piezas el carrito cobra $80 c/u ($160) y muestra $95 tachado; al quitar una vuelve a $95; con
  mínimo 3 y 2 piezas cobra $190.
- ✅ Re-prueba tras PR #34 y #15 (2026-12-15): al editar `QA GRUPO` con promoción de $100 sale
  «Normal $95.00: la promoción no puede ser mayor» y Guardar queda apagado.

#### Revisión a detalle (2026-12-15)

Se revisó la pantalla y el back de punta a punta, con entradas raras y permisos por perfil.

| Prueba | Antes | Después de PR #39 (back) y #18 (front) |
|---|---|---|
| Mínimo de piezas 2.5 | ❌ Se guardaba como 2 sin avisar | ✅ «El mínimo de piezas debe ser un número entero de 2 o más.» y Guardar apagado; el back contesta 400 si llega con decimales |
| Nombre `QA <script>alert(1)</script>` | ❌ Se guardaba | ✅ «El nombre no puede llevar código. Escribe solo el nombre.» y Guardar apagado; el back contesta 400 |
| Nombre `<b>QA NEGRITA</b>` en la ventana de Eliminar | ❌ Se pintaba como HTML (negritas, sin etiquetas) | ✅ Se ve el texto tal cual, con sus etiquetas |
| Nombre de más de 100 caracteres | ❌ El back contestaba un 409 engañoso («ya está en otro grupo») | ✅ 400 «no puede pasar de 100 caracteres» (revisado en el código) |
| Producto que no existe en el catálogo | ❌ Mismo 409 engañoso | ✅ 400 «El producto N no existe en el catálogo…» (revisado en el código) |
| Permisos | ❌ El back solo dejaba entrar a `ROLE_ADMIN`, sin importar Gestión de roles | ✅ Ver la pantalla = permiso de la pantalla `productos/grupos-precio`; crear, editar, apagar y eliminar = ✏️ Editar. En la pantalla, Nuevo grupo, Editar, Apagar y Eliminar solo salen con Editar |

- ✅ Como admin se ven Nuevo grupo, Editar, Apagar y Eliminar.
- ✅ Guardar `QA GRUPO` con sus datos de siempre ($80, mínimo 2) sigue funcionando con las validaciones
  nuevas del back.
- ✅ Los grupos viejos con un nombre que ya no se aceptaría (`<b>QA NEGRITA</b>`) se siguen listando; la
  validación solo aplica al crear o editar.
- ⏸ Perfil que no sea admin: no se pudo entrar con `qa.prueba17` (la contraseña no entró). Queda revisado
  en el código y en Gestión de roles. Para probarlo: dar a un perfil solo Ver de «Grupos de precio por
  cantidad» → ve la lista sin botones; con ✏️ Editar → ve los botones y puede guardar.
- No hace falta script: la pantalla ya existe en el menú y el permiso se marca en Gestión de roles.
  **Para prod:** después de subir el back, los perfiles que no sean admin y deban usar esta pantalla
  necesitan que se les marque en Gestión de roles (antes entraban solo los admin).
- Observaciones (no son fallas): al agregar un producto su promoción empieza igual al precio normal (sin
  descuento) y así se puede guardar; varios productos del catálogo del formulario salen sin nombre.
- Datos de QA: el grupo `<b>QA NEGRITA</b>` ya se eliminó (2026-12-15).

### 2.7 Campañas

- ✅ 2.7.2 Con fecha de fin (18 dic) antes que la de inicio (20 dic) sale «La fecha de inicio no puede
  ser después de la de fin.» y Guardar queda apagado, aunque ya tenga juguete y precio.
- ✅ 2.7.1 `QA CAMPANA` (20 → 22 dic, «moto caja» a $80) se guardó **apagada** y avisó que se encima con
  «dia de reyes». No se activó; se eliminó al terminar. «dia de reyes» sigue vigente.
- Observación: el buscador del catálogo de la campaña no busca nada si no se elige categoría primero,
  aunque la caja dice «nombre o código de barras». Solo dice «No hay productos con ese filtro».

#### 2.7 en detalle: código malicioso, precios y permisos (2026-12-15 y 2026-12-16)

Primera vuelta con el código viejo (2026-12-15):

| Prueba | Antes | Después de corregir (re-prueba 2026-12-16) |
|---|---|---|
| Nombre `QA <b>CAMPANA</b>` | ❌ Guardar encendido; el back lo guardaba | ✅ «El nombre no puede llevar código. Escribe solo el nombre.» bajo el campo y en los motivos; Guardar apagado. El back responde 400 si llega por fuera |
| Descripción con una etiqueta script (la lee el bot de WhatsApp) | ❌ Se guardaba | ✅ «La descripción no puede llevar código. Escribe solo el texto.»; Guardar apagado. El back responde 400 |
| «moto caja» a $150 con venta de $100 | ❌ Se guardaba (así nunca se cobra) | ✅ «No puede ser mayor que el precio de venta.» bajo el precio, motivo con el nombre del juguete y Guardar apagado. El back responde 400 |
| Botones con un perfil sin Editar | ❌ Se veían todos; el back no hacía caso a Gestión de roles | ✅ Ver la lista pide la pantalla `productos/campanas`; crear, editar, activar, duplicar y eliminar piden ✏️ Editar; Reporte, personas y pedidos siguen solo para admin |

Lo que ya pasaba y sigue pasando:

- ✅ Fechas al revés → «La fecha de inicio no puede ser después de la de fin.»
- ✅ El nombre se ve como texto en la lista y en la ventana de Eliminar (las etiquetas se ven tal cual).

Re-prueba del camino bueno (2026-12-16, cuenta admin):

- ✅ Con fechas 22 → 23 dic y los tres datos malos, Guardar sigue apagado.
- ✅ Nombre `QA Juguetes < 100` (un «<» que no es código), descripción de dos renglones y «moto caja» a
  $99.99 → se guardó **apagada**, el nombre se ve tal cual y la descripción conservó el salto de renglón.
  Solo salió el aviso informativo de que se encima con «dia de reyes». No se activó; se eliminó al terminar.
- ✅ El admin ve Nueva campaña y en cada tarjeta Editar, Activar/Apagar, Reporte, Duplicar y Eliminar.
- ✅ El encabezado dice «Catálogo».

Datos reales que ya no dejan guardar «dia de reyes» (se abrió en Editar y se canceló sin guardar):

- ✅ Salen primero los 3 juguetes con precio de campaña mayor que el de venta, con el aviso «⚠ 3 juguetes
  con el precio de campaña mayor que el de venta…»: **rex toy story** ($900 contra $650), **moto caja**
  ($400 contra $100) y **carro volante** ($400 contra $285). Después sale el que no tiene descuento
  (Termo hollowen, $280 igual a su venta).
- ❌ Falla nueva: **carro volante está agotado** y su casilla de precio estaba bloqueada, así que no se podía
  bajar; la única salida era quitarlo de la campaña. Corregido en front PR #20 (unido el 2026-12-16): la
  casilla se habilita mientras el precio esté más caro que la venta. ✅ Re-probado el 2026-12-16: en
  Editar, la casilla de carro volante (agotado, $400 contra $285) ya se puede escribir; se canceló sin guardar.
- **Para el dueño:** para volver a guardar «dia de reyes» hay que bajar esos 3 precios (o quitar los
  juguetes). Mientras no se edite, la campaña sigue funcionando igual.

**Para prod:** después de subir el back, los perfiles que no sean admin y deban usar Campañas necesitan
que se les marque la pantalla en Gestión de roles (antes solo entraba el admin). En prod hay que revisar
«dia de reyes» igual que aquí antes de editarla.

### 2.8 Fletes

- ✅ 2.8.1 `QA FLETE 2` se guardó y salió en la lista. Se eliminó al terminar.
- ✅ 2.8.2 Flete −50 → «El flete total no puede ser negativo.» y Guardar apagado (el back también lo
  rechaza).
- ⚠️ 2.8.2 Flete vacío: se guarda como $0. Es a propósito en el código (la pantalla empieza en 0 y el
  back toma vacío como 0, porque un viaje puede no tener flete). El documento dice que no debe dejar;
  falta que el dueño decida cuál de los dos se queda.
- Decisión del dueño (2026-12-16): se queda en $0 y se puede editar después. ✅ Probado: un viaje en
  $0 se editó a $250 y la tarjeta lo muestra.
- ❌ Lo ya vendido copiaba el flete por pieza del momento de la venta; si el viaje estaba en $0, esas
  piezas no recuperaban nada aunque luego se subiera el flete. Arreglo: back PR #45 (lo vendido y el
  reporte por categoría usan el flete por pieza actual) y front PR #28 (texto del aviso). Re-prueba ✅:
  en «QA Flete 1» subir el flete por pieza de $20 a $25 subió lo recuperado de $20 a $25 sin venta nueva.

### 2.9 Cargar Excel

⏸ Hay que subir un archivo. Para el dueño.

### 2.10 Campaña y descuentos por cantidad en la cinta de anuncios (2026-12-16)

Pedido del dueño: que la campaña y los descuentos por cantidad salgan en la cinta de arriba solo mientras
estén activos, que al darles clic se expliquen mejor o lleven al chat, que el texto sea configurable y que
el cliente nunca vea la palabra «grupo». Se hizo en back PR #42 y front PR #21. La migración
`migration_cinta_promocion_ligas.sql` la corrió el dueño en QA antes del back (las 3 columnas salen en la
consulta de verificación).

Pruebas en QA (Cinta de anuncios del admin y la cinta de la tienda, cuenta `abel`):

- ✅ Frase «QA Prueba precio por grupo» ligada al descuento `QA GRUPO` → sale en rojo «En la tienda no se
  usa la palabra «grupo»…» y Agregar se apaga. La misma regla la revisa el back (se probó con sus reglas
  de dominio: «GRÚPOS» se rechaza, «agrupado» pasa y una frase sin liga puede decir grupo).
- ✅ Frase con una etiqueta de imagen con onerror y explicación con `javascript:` → «El texto no puede
  llevar código. Escribe solo la frase.» y Agregar apagado.
- ✅ «QA Prueba piezas a precio especial» ligada a `QA GRUPO` (activo hoy) con explicación → sale en la
  cinta con «›». Al darle clic: la explicación, «Llevando 2 piezas o más de estos productos (puedes
  combinarlos), cada pieza queda a este precio:» y «QA PRODUCTO DUPLICADO $80.00». No dice «grupo».
- ✅ «💬 Preguntar en el chat» cierra la ventana y abre el chat con «Quiero saber más de: QA Prueba piezas
  a precio especial» escrito, **sin mandarlo**.
- ✅ «QA Prueba juguetes de reyes» ligada a la campaña «dia de reyes» (activa) sin explicación → en la
  ventana: «Pregúntanos en el chat cómo participar.» y «Válido hasta el 8 de enero.». No lista precios a
  propósito: el precio de campaña solo aplica a clientes recurrentes.
- ✅ «QA Prueba campaña apagada» ligada a «QA Prueba F Campaña de fletes» (apagada) → se guarda, el admin
  dice «hoy no se ve» y **no sale** en la cinta ni en `GET /v1/cinta/activos`.
- ✅ La ventana se cierra con Escape.
- ⚠️ Detalle: el título de la lista decía «6 de 6 visibles» aunque la frase de la campaña apagada no salía.
  Corregido (front, rama `fix/cinta-conteo-visibles`): ahora dice «5 de 6 se ven hoy». ⏳ Falta subirlo.
- ⚠️ Detalle: al abrir la pantalla, por un momento las frases ligadas decían «Campaña que ya no existe ·
  hoy no se ve», hasta que llegaba la lista de promociones. Asusta aunque no sea cierto. Corregido en la
  misma rama: mientras carga dice «revisando…» y, si la lista no llega, «no se pudo revisar si se ve hoy».
  ⏳ Falta subirlo.
- ⚠️ Al subir el back, QA respondió 502 unos 5 minutos mientras arrancaba. Se revisó que el back arranca
  bien en limpio; solo fue el tiempo de arranque.
- Sonar marcó el PR #42 con un posible error de confiabilidad; la única comparación dudosa (un entero
  contra un Integer) se cambió a `Objects.equals` en este cambio.

Se borraron las 3 frases de prueba al terminar; la cinta quedó con sus 4 frases de antes.

**Para prod:** correr `migration_cinta_promocion_ligas.sql` **antes** del back (sin las columnas, la cinta y
su pantalla fallan porque `ddl-auto` es `none`).

### Observaciones del menú 2 (no son fallas)

- Al volver a Productos, la categoría por defecto JUGUETES regresa aunque se haya limpiado.
- El precio de venta 0 se acepta al crear un producto.
- Deshabilitar un artículo o un producto no pide confirmación.
- `/productos/buscar` no ordena por fecha.

### Pendiente de limpiar en QA

Ya deshabilitados (2026-12-16): «QA PRODUCTO 02», el artículo talla «QA VYE» de «QA Prueba 14-QA
Productos» y el artículo talla «QA1» (el que traía código) de «QA PRODUCTO 04».

Baja lógica de `QA2026121501`, `QA2026121502` y `QA2026121599` con sus artículos (incluido el
AZUL · M con stock −1 y el AZUL · M repetido), y eliminar `QA GRUPO`.
