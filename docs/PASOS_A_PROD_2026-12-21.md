# Pasos para subir `qa` a prod (2026-12-21)

Junta en un solo orden lo que hay que hacer para llevar a prod todo lo que hoy está en `qa`: las
rondas de QA del 12 al 15 de diciembre (`PASOS_A_PROD_RONDAS_QA_2026-12-15.md`, que nunca se llegó a
subir) y todo lo de la revisión de menús del 16 al 21 de diciembre. Lo que quedó sin probar está en
`PENDIENTES_PRUEBAS_QA_2026-12-21.md`.

Los PR de subida:

- Back: rama `promo/qa-a-main-2026-12-21` → `main`. Es `qa` más los dos hotfix que solo estaban en
  `main` (#61 titular cancelado en un grupo y #72 verificar correo), así `main` no pierde nada.
- Front: rama `promo/qa-a-master-2026-12-21` → `master`. Es `qa` **sin el pago con tarjeta**, igual
  que la subida del 2026-12-09 (el pago con tarjeta sigue esperando su validación en QA y su
  migración `migration_pago_tarjeta.sql`).

## Orden: respaldo → scripts → back → front → volver a entrar

Todos los scripts están en `src/main/resources/static/`, son idempotentes y se corrieron en QA. Si
alguno dice «ya existe», se sigue. Cómo llevarlos al VPS: «Receta para correr un `.sql` en el VPS»
en `docs/migraciones.md`.

### Paso 1. Respaldo de prod

```bash
mysqldump -u root -p --single-transaction --routines --triggers inventario_key | gzip > ~/prod_antes_$(date +%Y%m%d_%H%M).sql.gz
ls -lh ~/prod_antes_*.sql.gz
```

Comprobar que pesa megas. **Nunca** se restaura un respaldo encima de prod.

### Paso 2. Revisar dos columnas que `main` ya usa (solo lectura)

```sql
SELECT table_name, column_name
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND ((table_name = 'abono_pedido' AND column_name = 'pago_ref')
    OR (table_name = 'configuracion_negocio' AND column_name = 'filtros_defecto_json'));
```

Deben salir **2 filas**. Si falta una, correr su script (`migration_abono_anulado.sql` o
`migration_filtros_defecto.sql`) antes de seguir.

### Paso 3. Los scripts, en este orden

Cada uno trae su consulta de verificación al final.

| # | Script | Debe salir | Si se olvida |
|---|---|---|---|
| 1 | `migration_cinta_promocion_ligas.sql` | 3 columnas: `campana_id`, `explicacion`, `grupo_precio_id` | **Fallan las frases de la cinta** (la entidad ya pide las columnas) |
| 2 | `migration_usuario_submenu_escritura.sql` | 1 fila: `usuario_submenu_escritura \| 0` | El login sigue; solo no se guarda Editar por persona |
| 3 | `migration_accion_productos_detalle.sql` | Los 3 permisos de Productos (ver `PASOS_A_PROD_RONDAS_QA_2026-12-15.md`, paso 3) | **Ni el admin abre el Detalle de Productos** |
| 4 | `migration_accion_aviso_pedidos_atrasados.sql` | 1 fila con `tiene_admin = 1` | No sale el aviso ⏰ de atrasados |
| 5 | `migration_dinero_al_cancelar.sql` | 2 filas: `saldo_a_favor_movimiento`, `salida_dinero` | Cancelar funciona, pero el dinero regresado no queda registrado |
| 6 | `migration_devolucion_parcial.sql` (necesita la 5) | 1 fila con `tabla_creada = 1` y `tiene_admin = 1` | No sale «↩ Devolver artículos» |

```bash
mysql -u root -p inventario_key < ~/migration_cinta_promocion_ligas.sql
mysql -u root -p inventario_key < ~/migration_usuario_submenu_escritura.sql
mysql -u root -p inventario_key < ~/migration_accion_productos_detalle.sql
mysql -u root -p inventario_key < ~/migration_accion_aviso_pedidos_atrasados.sql
mysql -u root -p inventario_key < ~/migration_dinero_al_cancelar.sql
mysql -u root -p inventario_key < ~/migration_devolucion_parcial.sql
```

`migration_pantalla_escaner_celular.sql` también es nueva en `qa`, pero ya se corrió en prod el
2026-12-13: no hace falta.

### Paso 4. Subir el back

Unir el PR del back a `main` y esperar a que termine el deploy. No hay variables ni configuración
nueva: lo único que cambia es que el Dockerfile ya no compila los tests y que se quitó
`pedidos.dias-limite-recogida`, que nadie usaba.

### Paso 5. Subir el front

Unir el PR del front a `master` **después** del back.

### Paso 6. Volver a entrar

Los scripts 3, 4 y 6 dan permisos nuevos y los permisos viajan dentro de la sesión. **Todos**
(empezando por el administrador) cierran sesión y vuelven a entrar.

### Paso 7. Comprobar en prod (5 minutos)

1. Productos → una tarjeta muestra «🔍 Detalle» y al abrirlo salen precio y fotos.
2. Mis pedidos → arriba sale el ⏰ con los atrasados (si hay).
3. Un pedido cobrado → en el detalle sale «↩ Devolver artículos» (no presionarlo).
4. Tienda → la cinta de promociones carga.
5. Menú lateral → el botón 🔴/🟢 pregunta antes de abrir o cerrar (presionar Cancelar).

Si algo falla, **no** se restaura el respaldo: se revisa qué paso faltó (casi siempre es el paso 3
o el paso 6).

## Después

- Marcar en `docs/migraciones.md` (registro y «Pendiente para prod») cada script corrido, con fecha
  y resultado.
- Unir `main` de regreso a `qa` (PR `main` → `qa`), para que QA también tenga el código del hotfix #61.
- Este archivo y el del 2026-12-15 se pueden borrar cuando todo esté en prod.
