-- ============================================================
-- Migración: dar de baja a un cliente sin borrar nada (2026-12-25).
--
-- Pedido del dueño: «que no muestre clientes con el nombre de personas que a la mejor ya murieron,
-- aunque sean cliente o usuario del sistema», sin eliminar ventas, productos vendidos ni reportes.
--
-- Qué hace (solo agrega, no borra ni cambia datos que existan):
--   1. clientes.activo     TINYINT(1) NOT NULL DEFAULT 1  -> todos los clientes de hoy quedan activos.
--   2. clientes.fecha_baja DATETIME NULL                  -> cuándo se dio de baja.
--   3. Acción "baja-cliente" en la pantalla Clientes (clientes/buscar), solo para ROLE_ADMIN:
--      botones «Dar de baja», «Ver dados de baja» y «Reactivar».
--
-- Idempotente: correrla dos veces deja lo mismo. Córrela ANTES del back (la entidad Cliente ya mapea
-- las dos columnas: sin ellas falla todo lo que lee clientes). Después: volver a entrar (los permisos
-- viajan dentro del token).
-- ============================================================

SET @dbname = DATABASE();

SET @col_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE table_schema = @dbname AND table_name = 'clientes' AND column_name = 'activo');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE clientes ADD COLUMN activo TINYINT(1) NOT NULL DEFAULT 1',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE table_schema = @dbname AND table_name = 'clientes' AND column_name = 'fecha_baja');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE clientes ADD COLUMN fecha_baja DATETIME NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

START TRANSACTION;

INSERT INTO accion_submenu (submenu_id, clave, etiqueta, descripcion, orden)
SELECT s.id, 'baja-cliente', 'Dar de baja / reactivar cliente',
       'Botones «Dar de baja», «Ver dados de baja» y «Reactivar» en Clientes. La baja no borra nada: el cliente deja de salir en las listas y su nombre se ve como «Cliente dado de baja» en ventas, pedidos y reportes.',
       (SELECT COALESCE(MAX(a.orden), 0) + 1 FROM accion_submenu a WHERE a.submenu_id = s.id)
FROM submenu s
WHERE s.ruta = 'clientes/buscar'
  AND NOT EXISTS (SELECT 1 FROM accion_submenu e WHERE e.submenu_id = s.id AND e.clave = 'baja-cliente');

-- Solo ROLE_ADMIN (se puede dar a otros roles desde Gestión de roles).
INSERT INTO rol_accion (rol_id, accion_submenu_id)
SELECT r.id, a.id
FROM roles r
JOIN submenu s ON s.ruta = 'clientes/buscar'
JOIN accion_submenu a ON a.submenu_id = s.id AND a.clave = 'baja-cliente'
WHERE r.nombre_rol = 'ROLE_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM rol_accion e WHERE e.rol_id = r.id AND e.accion_submenu_id = a.id);

COMMIT;

-- Verificación: debe dar 1 fila con columnas_nuevas = 2, activos = total y tiene_admin = 1.
SELECT a.clave,
       (SELECT COUNT(*) FROM information_schema.COLUMNS
         WHERE table_schema = DATABASE() AND table_name = 'clientes'
           AND column_name IN ('activo', 'fecha_baja')) AS columnas_nuevas,
       (SELECT COUNT(*) FROM clientes) AS total_clientes,
       (SELECT COUNT(*) FROM clientes WHERE activo = 1) AS activos,
       (SELECT COUNT(*) FROM rol_accion ra JOIN roles r ON r.id = ra.rol_id
         WHERE ra.accion_submenu_id = a.id AND r.nombre_rol = 'ROLE_ADMIN') AS tiene_admin
FROM accion_submenu a JOIN submenu s ON s.id = a.submenu_id
WHERE s.ruta = 'clientes/buscar' AND a.clave = 'baja-cliente';
