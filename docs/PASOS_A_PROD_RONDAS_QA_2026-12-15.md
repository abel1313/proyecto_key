# Pasos para llevar a prod lo de las rondas de QA (12 al 15 de diciembre de 2026)

Lista para el día en que `qa` suba a `main`. Junta lo que hay que correr en la base de prod
(`inventario_key`), en qué orden, cómo comprobar cada paso y qué hay que hacer después.

Lo que se corrigió en estas rondas está en `qa`; `main` no lo tiene todavía. Al subir `qa` a `main`
se van todos los PR de abajo juntos.

> **Lo más importante:** el front nuevo (PR 16 del front) esconde el botón «Detalle» de Productos a
> quien no tenga el permiso `ver-detalle`. Si el front sube **antes** del script del paso 3, **ni el
> administrador** puede abrir el Detalle (le sale «Esa pantalla no está disponible para tu cuenta»).
> Eso pasó en QA el 2026-12-15 y se arregló corriendo el script y volviendo a entrar.

## Orden: respaldo → scripts → back → front → volver a entrar

### Paso 1. Respaldo de prod

Antes de tocar nada (regla de `docs/migraciones.md`):

```bash
mysqldump -u root -p --single-transaction --routines --triggers inventario_key | gzip > ~/prod_antes_$(date +%Y%m%d_%H%M).sql.gz
ls -lh ~/prod_antes_*.sql.gz
```

Comprobar que el archivo pesa megas. **Nunca** se restaura un respaldo encima de prod.

Cómo llevar cada `.sql` al VPS y en qué terminal va cada comando: «Receta para correr un `.sql` en
el VPS» en `docs/migraciones.md`. Todos los scripts de esta lista son idempotentes: si dicen «ya
existe», se sigue.

### Paso 2. `migration_usuario_submenu_escritura.sql`

Crea la tabla vacía `usuario_submenu_escritura` (✏️ Editar dado o quitado a una sola persona, encima
de su perfil). Viene del PR 26 del back. Corrida en QA el 2026-12-14.

```bash
mysql -u root -p inventario_key < ~/migration_usuario_submenu_escritura.sql
```

Verificación (va al final del script; también se puede correr sola en `mysql>`):

```sql
SELECT table_name AS tabla,
       (SELECT COUNT(*) FROM usuario_submenu_escritura) AS excepciones
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'usuario_submenu_escritura';
```

Debe salir **1 fila**: `usuario_submenu_escritura | 0`.

### Paso 3. `migration_accion_productos_detalle.sql`

Da de alta 3 permisos de Productos (`productos/buscar`). Viene del PR 36 del back. Corrida en QA el
2026-12-15.

| Permiso | Para qué | Quién lo recibe |
|---|---|---|
| `ver-detalle` | Botón «🔍 Detalle» y foto de la tarjeta | ROLE_ADMIN y todo perfil que ya ve Productos |
| `quitar-imagenes` | La ✕ sobre las fotos en el Detalle | Solo ROLE_ADMIN |
| `compartir-imagenes-articulos` | «Compartir imágenes con sus artículos» en el Detalle | Solo ROLE_ADMIN |

```bash
mysql -u root -p inventario_key < ~/migration_accion_productos_detalle.sql
```

Hay que correr **el archivo completo**: la verificación del final usa variables que el mismo script
define arriba. Lo que debe salir:

| clave | orden | perfiles |
|---|---|---|
| ver-detalle | 20 | ROLE_ADMIN y los demás perfiles que en prod tengan Productos |
| quitar-imagenes | 21 | ROLE_ADMIN |
| compartir-imagenes-articulos | 22 | ROLE_ADMIN |

En QA salió `ver-detalle → ROLE_ADMIN,ROLE_QA_PRUEBA_17`. En prod la lista de `ver-detalle` puede
traer otros perfiles; lo que importa es que esté ROLE_ADMIN y que las otras dos tengan solo
ROLE_ADMIN.

### Paso 4. Revisar dos columnas que `main` ya usa

`migration_abono_anulado.sql` (columna `abono_pedido.pago_ref`) y `migration_filtros_defecto.sql`
(columna `configuracion_negocio.filtros_defecto_json`) aparecen como pendientes para prod en el
registro, pero el código de `main` ya las usa. Si faltaran, en prod ya fallarían los abonos y la
configuración del negocio. Antes de subir, comprobar que existen (solo lectura):

```sql
SELECT table_name, column_name
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND ((table_name = 'abono_pedido' AND column_name = 'pago_ref')
    OR (table_name = 'configuracion_negocio' AND column_name = 'filtros_defecto_json'));
```

Deben salir **2 filas**. Si falta alguna, correr su script (son idempotentes) y anotarlo en
`docs/migraciones.md`.

### Paso 5. Subir el back

Unir `qa` a `main` en `proyecto_key` y esperar a que termine el deploy. Del back, en estas rondas,
van estos PR con código:

| PR | Qué arregla |
|---|---|
| 10, 12 | Correcciones de las pruebas de registro y candados para clientes |
| 18, 19 | Correcciones del menú del cliente |
| 24 | Pagos anulados: solo los ve el dueño del pedido |
| 26, 27 | Perfiles y menús: renombrar sin borrar permisos, nombre repetido y Editar por persona (necesita el paso 2) |
| 31 | Agregar producto: rechaza código de barras repetido y datos vacíos |
| 32 | Agregar artículo: rechaza stock negativo y artículos repetidos |
| 33 | Categorías: nombre vacío, texto de repetido y borrar de verdad |
| 34 | Grupos de precio: rechaza promoción más cara que el precio normal |
| 36 | Productos: buscadores validados en el back (sin código, máximo 100 letras, `%` sin comodín), Detalle con precio y permisos (necesita el paso 3) |

Los demás PR de esas fechas (5–9, 11, 13–17, 20–23, 25, 30, 35) son solo documentos.

### Paso 6. Subir el front

Unir `qa` a `main` en `producto_venta_online` **después** del back:

| PR | Qué arregla |
|---|---|
| 3 | Correcciones de pantalla de login y registro |
| 4 | Carrito sin sesión, escáner solo admin, topes de texto y armador de ramos |
| 5, 6 | Correcciones del menú del cliente |
| 7 | Foto en el carrito para lo agregado desde el detalle |
| 8 | Cada pantalla pide su propio permiso al abrirla |
| 9 | Perfiles y menús: menús nuevos en el menú izquierdo y Editar por persona |
| 12 | Agregar producto: no acepta solo espacios |
| 13 | Búsqueda de admin encuentra todo y aviso de stock negativo |
| 14 | Categorías: nombre de solo espacios |
| 15 | Grupos de precio: no guardar promoción más cara |
| 16 | Seleccionar todo al dar clic en los buscadores y Detalle con precio, marca y permisos (necesita el paso 3) |

### Paso 7. Volver a entrar

Los permisos viajan dentro de la sesión. **Todos los usuarios** (empezando por el administrador)
tienen que cerrar sesión y volver a entrar para que les lleguen los permisos nuevos. Mientras no lo
hagan, el admin no ve el botón «Detalle».

### Paso 8. Comprobar en prod (5 minutos)

1. Productos → una tarjeta muestra «🔍 Detalle»; al abrirlo salen precio, marca, la ✕ en las fotos y
   «Compartir imágenes con sus artículos».
2. En el buscador de Productos escribir `javascript:alert` → sale «La búsqueda no puede llevar
   código. Escribe solo el nombre o el código.»
3. Dar clic en un buscador que ya tiene texto → se selecciona todo.
4. Abrir `/productos/detalle-producto/9999999` → regresa a la lista de Productos.
5. Gestión de roles → ROLE_ADMIN → Catálogo → Productos: aparecen los 3 permisos nuevos.

Si algo falla, **no** se restaura el respaldo: se revisa qué paso faltó (casi siempre es el paso 3 o
el paso 7).

## Después

- Marcar en `docs/migraciones.md` (registro y lista «Pendiente para prod») lo corrido, con fecha y
  el resultado de cada verificación.
- Este archivo se puede borrar cuando todo esté en prod.
