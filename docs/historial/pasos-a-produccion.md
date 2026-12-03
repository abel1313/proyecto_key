# Pasos y hotfix a producción (2026-10-15 y 2026-11-26)

> Movido desde `CLAUDE.md` el 2026-12-03 (limpieza pedida por el dueño). El texto es el original; lo que ya no aplica se marca ⚠️ POR VALIDAR.

## Paso a producción del 2026-10-15 (hecho)

- **Back:** `qa` → `main` (merge `--no-ff`), deploy verde. **Front:** `qa` → `master`, deploy verde.
- **SQL en `inventario_key`:** los 10 scripts del paso corridos (1–7 antes del deploy, 8–10 —diseño Jade— después del back y antes del front).
- **Todos los usuarios tuvieron que volver a entrar** (los permisos viajan en el JWT).
- Plan y bitácora: `PLAN_PASO_A_PROD_2026-10-15.md` y `PROD_SQL_2026-10-15.md`.

## Hotfix a producción del 2026-11-26 (hecho)

Tres hotfix directos a `main` (se bajaron a `qa` y a `dev` con `git cherry-pick`, no con merge, para no arrastrar lo que `main` no tiene):

| # | Commit en `main` | `qa` / `dev` | Qué cerró |
|---|---|---|---|
| 1 | `a2db9413` | `034c309f` / `155434fd` | El cobro ya no se cae si falta la tabla `detalle_pedido_precio_grupo` o su columna `origen`; tope de `size` en listados públicos (200) y `findAll` (1000); swagger y api-docs apagados en `application-docker.yml`; se quita un origen CORS viejo; `/auth/refresh` y `/auth/logout` exigen el header `X-Requested-With` (solo con el perfil de producción). |
| 2 | `8e7fe414` | `3cf5aee3` / `c46adaf9` | Se borra el endpoint `POST /v1/mp/test/simular-pago/{intentId}` (existía en prod y marcaba un pedido como pagado sin cobrar); el webhook de Facebook rechaza con 403 si `FACEBOOK_APP_SECRET` está vacío. |
| 3 | `8b220639` | `123431fa` / `22993432` | Reportes atorados (PENDIENTE/GENERANDO de más de 15 min) pasan solos a ERROR y ya no bloquean al admin; un margen fuera de [0,100) ya no tumba «Precios calculados». Sin migración. |

- **Prod se revisó con `VERIFICAR_MIGRACIONES_PROD.sql`** (en la raíz de este repo; son puros `SELECT` de solo lectura a `information_schema` y `submenu`, no cambia nada). Resultado del 2026-11-26: **32 objetos revisados, ninguno falta**. Es la forma de comprobar que prod tiene todo lo que usa el código de `main`; si algún día falta algo, el script dice qué migración correr (columna `migracion`, mismo número de la lista «Pendiente para prod»).
- La consulta de márgenes fuera de rango en `producto_calculo_precio` de prod dio **0 filas** (no había datos que el hotfix 3 tuviera que omitir).
- Detalle de contrato y casos a probar: `CAMBIOS_FRONT.md` y `TESTS_PENDIENTES.md`.

