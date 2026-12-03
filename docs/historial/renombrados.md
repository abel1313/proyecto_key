# Renombrados: modelo → producto y variante → artículo

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

## Renombrado: `modelo` → `producto` en pantalla (2026-10-20)

**Vocabulario vigente:** **Producto** = el producto base que agrupa (entidad `Producto`, tabla `producto`);
**Artículo** = lo que se vende (entidad `Variantes`, tabla `variantes`). El cliente final sigue leyendo
«producto» para lo que compra.

**Alcance: solo textos visibles** (pantallas del front, mensajes del back, nombres de menú y de acciones
en la BD). **No** se renombran: tablas, rutas, clases, campos JSON (`modelos`, `modeloId`, `tipo:"MODELO"`),
claves de permiso (`ver-todos-los-modelos`, `crear-variantes`; viajan en el JWT) ni la carpeta
`dominio/modelo` (es el «modelo» de la arquitectura, no del negocio).

Los nombres de Gestión de roles salen de `submenu`/`accion_submenu`: los cambia
`migration_renombre_producto_etiquetas.sql` (idempotente, crea respaldos `*_bkp_modelo_producto`).
No cambia claves de permiso, así que no hace falta volver a entrar; basta recargar la pantalla.
Detalle completo en `RENOMBRE_MODELO_A_PRODUCTO.md`.

---

## Renombrado en curso: `variante` → `artículo` (2026-09-22)

**El nombre real del negocio es "artículo", no "variante".** `variante` fue un nombre técnico que se
filtró hasta la pantalla, y hoy el admin lee "variante" donde piensa "artículo". Se está renombrando,
pero **no de golpe**: un rename masivo de `variantes` toca 13 tablas con FK, todos los endpoints
`/v1/variantes/...` y medio front.

### Cómo se hace

**Oportunista, no como tarea aparte.** Cada vez que se toque un archivo por cualquier otra razón y
ahí aparezca `variante`, se aprovecha y se renombra **lo que sea seguro renombrar en ese archivo**.
No se abre un PR "de renombrado" ni se barre el repo entero.

### Qué SÍ se renombra

- Textos de pantalla en el front: labels, títulos, botones, mensajes de error, tooltips, breadcrumbs.
- Mensajes que el back manda al usuario (`ExceptionErrorInesperado`, mensajes de validación).
- Comentarios y nombres de variables locales cuando ya se está editando ese bloque.
- Documentación nueva.

### Qué NO se renombra todavía

- **Nombres de tablas y columnas** (`variantes`, `variante_imagen`, `producto_id`…). Eso necesita
  migración coordinada con los 13 FKs.
- **Quitar las rutas viejas** (`/v1/variantes/...`). Desde 2026-10-06 (rama
  `rename/variante-a-articulo`) existe `/v2/articulos/...` conviviendo con `/v1/variantes/...` (mismo
  controller, mismas reglas de seguridad en espejo) y el front de esa rama ya llama a `/v2`. Las `/v1`
  se quedan hasta que el front de prod deje de usarlas. **Toda regla nueva de `/v1/variantes` en
  `SecurityConfig` va también con `/v2/articulos`**: si no, la ruta `/v2` cae en el GET público.
  Inventario y pruebas: `RENOMBRE_VARIANTE_A_ARTICULO.md`.
- **Nombres de clases y DTOs** (`Variantes`, `VarianteDto`, `VarianteServiceImpl`) mientras las rutas
  sigan diciendo `variantes` — que el código y la URL se llamen distinto confunde más de lo que ayuda.
- **Campos de request/response** (`varianteId`, `variantes: []`). Son contrato con el front.

### Dónde se hace — solo `dev` y `qa` por ahora

El renombrado se acumula en `dev` y `qa`. **A `main` no sube renombrado suelto**: los hotfixes que
van directo a prod llevan únicamente el arreglo, sin aprovechar para renombrar de paso — si no, cada
hotfix arrastra ruido a producción y el cherry-pick se vuelve imposible de revisar.

Cuando el renombrado esté completo y probado en QA, se promueve a `main` como un cambio propio.

### Aplica igual en el front (`producto_venta_online`)

Misma regla y mismo alcance: textos de pantalla sí, rutas de Angular y nombres de interfaces que
espejean el contrato del back todavía no.


