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

### Pendiente de este menú

1.1.3 a 1.1.7 (crear, validar y borrar `QA MENU` / `QA PANTALLA`), 1.2.2 a 1.2.12 (perfil `QA PERFIL`
asignado a `qa.reg.03`) y 1.3 (excepciones por usuario).
