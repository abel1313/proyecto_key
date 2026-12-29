-- ============================================================
-- Migración: permiso del aviso de pedidos atrasados (2026-12-17).
--
-- Qué hace:
--   Da de alta la acción "aviso-atrasados" en la pantalla Mis pedidos (pedidos/mis-pedidos) y se la da a
--   ROLE_ADMIN. Quien la tiene ve, en todas las páginas, el aviso ⏰ con cuántos pedidos Pendiente van atrasados
--   (hexagonal/pedidoatrasado). Se puede dar a otros roles desde Gestión de roles.
--
-- No cambia nada más. Idempotente: correrla dos veces deja lo mismo. Hay que volver a entrar después de correrla
-- (los permisos viajan dentro del token). Orden de despliegue: esta migración → back → front.
-- ============================================================

START TRANSACTION;

-- La acción, al final de las de Mis pedidos (orden = la más alta + 1) y en su propia categoría.
INSERT INTO accion_submenu (submenu_id, clave, etiqueta, descripcion, categoria, orden)
SELECT s.id, 'aviso-atrasados', 'Aviso de pedidos atrasados (⏰)',
       'Aviso en todas las páginas con cuántos pedidos Pendiente van atrasados. Al tocarlo abre Mis pedidos con «Solo atrasados».',
       'Avisos',
       (SELECT COALESCE(MAX(a.orden), 0) + 1 FROM accion_submenu a WHERE a.submenu_id = s.id)
FROM submenu s
WHERE s.ruta = 'pedidos/mis-pedidos'
  AND NOT EXISTS (SELECT 1 FROM accion_submenu e WHERE e.submenu_id = s.id AND e.clave = 'aviso-atrasados');

-- Solo ROLE_ADMIN.
INSERT INTO rol_accion (rol_id, accion_submenu_id)
SELECT r.id, a.id
FROM roles r
JOIN submenu s ON s.ruta = 'pedidos/mis-pedidos'
JOIN accion_submenu a ON a.submenu_id = s.id AND a.clave = 'aviso-atrasados'
WHERE r.nombre_rol = 'ROLE_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM rol_accion e WHERE e.rol_id = r.id AND e.accion_submenu_id = a.id);

COMMIT;

-- Verificación: debe dar 1 fila con la acción y tiene_admin = 1.
SELECT a.clave, a.etiqueta, a.categoria, a.orden,
       (SELECT COUNT(*) FROM rol_accion ra JOIN roles r ON r.id = ra.rol_id
         WHERE ra.accion_submenu_id = a.id AND r.nombre_rol = 'ROLE_ADMIN') AS tiene_admin
FROM accion_submenu a JOIN submenu s ON s.id = a.submenu_id
WHERE s.ruta = 'pedidos/mis-pedidos' AND a.clave = 'aviso-atrasados';
