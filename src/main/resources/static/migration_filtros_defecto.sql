-- ============================================================
-- Migración: filtros por defecto de tienda/buscar y productos/buscar (2026-12-02)
--
-- Antes «JUGUETES» estaba escrito en el código del front. Ahora hay una pantalla
-- (Sistema → Filtros por defecto) donde el administrador elige, por cada filtro, su valor y en cuál
-- de las dos pantallas aplica. Se guarda en configuracion_negocio.filtros_defecto_json
-- ({clave: {valor, tienda, productos}}); NULL = ningún filtro por defecto.
--
-- La primera vez deja la categoría JUGUETES en las dos pantallas (lo que ya hacían), así nada cambia hoy.
-- Idempotente: si la columna ya existe NO toca lo que el administrador haya elegido.
-- ============================================================

SET @existe := (SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'configuracion_negocio'
                  AND COLUMN_NAME = 'filtros_defecto_json');

SET @sql := IF(@existe = 0,
    'ALTER TABLE configuracion_negocio ADD COLUMN filtros_defecto_json TEXT NULL',
    'SELECT ''columna ya existe'' AS aviso');
PREPARE s1 FROM @sql; EXECUTE s1; DEALLOCATE PREPARE s1;

SET @sql := IF(@existe = 0,
    'UPDATE configuracion_negocio SET filtros_defecto_json = ''{"filtros":{"filtroCategoria":{"valor":"JUGUETES","tienda":true,"productos":true}}}'' WHERE id = 1',
    'SELECT ''sin cambios'' AS aviso');
PREPARE s2 FROM @sql; EXECUTE s2; DEALLOCATE PREPARE s2;

-- Pantalla «Filtros por defecto» en Sistema, justo después de «Negocio & Contactos», solo ROLE_ADMIN.
INSERT INTO submenu (menu_id, nombre, ruta, icono, descripcion, orden, tiene_escritura)
SELECT b.menu_id, 'Filtros por defecto', 'admin/filtros-defecto', '🔎',
       'Qué filtros vienen puestos al abrir Tienda → Buscar y Productos → Buscar. Solo administrador.',
       b.orden + 1, 1
FROM submenu b
WHERE b.ruta = 'admin/negocio'
  AND NOT EXISTS (SELECT 1 FROM submenu e WHERE e.ruta = 'admin/filtros-defecto');

INSERT INTO rol_submenu (rol_id, submenu_id)
SELECT ro.id, s.id
FROM roles ro
CROSS JOIN submenu s
WHERE s.ruta = 'admin/filtros-defecto'
  AND ro.nombre_rol = 'ROLE_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM rol_submenu e WHERE e.rol_id = ro.id AND e.submenu_id = s.id);

-- ============================================================
-- VERIFICACIÓN (cada una debe devolver al menos 1 fila)
-- ============================================================
-- SELECT id, filtros_defecto_json FROM configuracion_negocio;
-- SELECT s.id, s.ruta, s.nombre, s.menu_id, s.orden FROM submenu s WHERE s.ruta IN ('admin/negocio', 'admin/filtros-defecto');
-- SELECT ro.nombre_rol, s.ruta FROM rol_submenu rs JOIN roles ro ON ro.id = rs.rol_id JOIN submenu s ON s.id = rs.submenu_id WHERE s.ruta = 'admin/filtros-defecto';
