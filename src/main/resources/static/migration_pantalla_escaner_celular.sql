-- ============================================================
-- Migración: pantalla «Escáner del celular» (2026-12-12, QA sesión de cliente).
--
-- Antes /escaner-celular y /escaner-qr solo pedían sesión: cualquier cliente con cuenta podía abrirlas y usar el canal
-- de su cuenta. El dueño pidió que solo las vea el administrador y que sea configurable. Se crea la pantalla 'escaner-celular'
-- (sirve para las dos rutas) en el menú Ventas, después de «Venta directa» (si no existe, después de «Buscar» de la tienda;
-- si no hay ninguna de las dos, no se crea y nadie que no sea ROLE_ADMIN pasa). Se da solo a ROLE_ADMIN; para dársela a otro
-- rol se marca en Gestión de roles.
-- Idempotente: se puede correr dos veces.
-- ============================================================

INSERT INTO submenu (menu_id, nombre, ruta, icono, descripcion, orden, tiene_escritura)
SELECT b.menu_id, 'Escáner del celular', 'escaner-celular', '📷',
       'El celular lee códigos de barras, el QR del código de cliente y toma fotos, y los manda a la computadora de la misma cuenta.',
       b.orden + 1, 0
FROM submenu b
WHERE b.ruta = 'tienda/venta-directa'
  AND NOT EXISTS (SELECT 1 FROM submenu e WHERE e.ruta = 'escaner-celular');

INSERT INTO submenu (menu_id, nombre, ruta, icono, descripcion, orden, tiene_escritura)
SELECT b.menu_id, 'Escáner del celular', 'escaner-celular', '📷',
       'El celular lee códigos de barras, el QR del código de cliente y toma fotos, y los manda a la computadora de la misma cuenta.',
       b.orden + 1, 0
FROM submenu b
WHERE b.ruta = 'tienda/buscar'
  AND NOT EXISTS (SELECT 1 FROM submenu e WHERE e.ruta = 'escaner-celular');

INSERT INTO rol_submenu (rol_id, submenu_id)
SELECT ro.id, s.id
FROM roles ro
CROSS JOIN submenu s
WHERE s.ruta = 'escaner-celular'
  AND ro.nombre_rol = 'ROLE_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM rol_submenu e WHERE e.rol_id = ro.id AND e.submenu_id = s.id);

-- ============================================================
-- VERIFICACIÓN
-- ============================================================
-- SELECT s.id, s.ruta, s.nombre, s.menu_id, s.orden FROM submenu s WHERE s.ruta IN ('tienda/venta-directa', 'tienda/buscar', 'escaner-celular');
-- SELECT ro.nombre_rol, s.ruta FROM rol_submenu rs JOIN roles ro ON ro.id = rs.rol_id JOIN submenu s ON s.id = rs.submenu_id WHERE s.ruta = 'escaner-celular';
-- Después de correrla hay que volver a entrar (los permisos viajan en el JWT).
