-- ============================================================
-- Migración: permisos propios del Detalle de producto (Catálogo > Productos, ruta productos/buscar)
-- 2026-12-15, pedido del dueño en las pruebas de QA: "vamos en detalle primero que quede bien,
-- revisa los permisos y si tiene o se puede configurar y que se haga bien".
--
-- Antes:
--   - El botón "Detalle" de la tarjeta no tenía permiso propio: lo veía cualquiera con la pantalla.
--   - Dentro del Detalle, quitar fotos (✕) y "Compartir imágenes" con sus artículos solo salían
--     si la cuenta era ROLE_ADMIN. No se podía dar a otro perfil desde Gestión de roles.
--
-- Esta migración agrega 3 acciones a productos/buscar:
--   ver-detalle                   -> se da a TODO perfil que hoy ve la pantalla (nadie pierde nada).
--   quitar-imagenes               -> solo ROLE_ADMIN (como hoy).
--   compartir-imagenes-articulos  -> solo ROLE_ADMIN (como hoy).
--
-- Solo agrega filas. Se puede correr más de una vez (WHERE NOT EXISTS).
-- Orden de despliegue: esta migración -> back -> front. Después: volver a entrar (el permiso viaja en el JWT).
-- ============================================================

-- Cada valor se escribe una sola vez (SonarCloud marca los textos repetidos). Las comparaciones
-- usan CAST(... AS BINARY): una variable trae la intercalación de la conexión y, si la tabla tiene
-- otra (ej. utf8mb4_unicode_ci contra utf8mb4_0900_ai_ci), MySQL truena con «Illegal mix of
-- collations». Comparar en binario funciona con cualquier intercalación (probado 2026-12-15).
SET @ruta_productos          = 'productos/buscar';
SET @accion_ver_detalle      = 'ver-detalle';
SET @accion_quitar_imagenes  = 'quitar-imagenes';
SET @accion_compartir_fotos  = 'compartir-imagenes-articulos';
SET @perfil_admin            = 'ROLE_ADMIN';

INSERT INTO accion_submenu (submenu_id, clave, etiqueta, descripcion, orden)
SELECT s.id, nuevas.clave, nuevas.etiqueta, nuevas.descripcion, nuevas.orden
FROM submenu s
CROSS JOIN (
    SELECT @accion_ver_detalle AS clave,
           'Ver detalle (👁 "Detalle" en la tarjeta)' AS etiqueta,
           'Botón "Detalle" de la tarjeta y la foto de la tarjeta: abren la pantalla con precio, marca, contenido, existencias y fotos del producto.' AS descripcion,
           20 AS orden
    UNION ALL
    SELECT @accion_quitar_imagenes,
           'Quitar fotos en el Detalle (✕ sobre la foto)',
           'En el Detalle del producto: marcar fotos con la ✕ y quitarlas con "Eliminar". Las fotos se borran del producto y no se pueden recuperar.',
           21
    UNION ALL
    SELECT @accion_compartir_fotos,
           'Pasar fotos a sus artículos ("Compartir imágenes" en el Detalle)',
           'En el Detalle del producto: botón "Compartir imágenes", que copia las fotos del producto a todos sus artículos.',
           22
) nuevas
WHERE s.ruta = CAST(@ruta_productos AS BINARY)
  AND NOT EXISTS (
    SELECT 1 FROM accion_submenu existente
    WHERE existente.submenu_id = s.id AND existente.clave = CAST(nuevas.clave AS BINARY)
  );

-- ver-detalle: a todo perfil que hoy tiene la pantalla productos/buscar (y a ROLE_ADMIN).
INSERT INTO rol_accion (rol_id, accion_submenu_id)
SELECT DISTINCT r.id, a.id
FROM roles r
JOIN accion_submenu a ON a.clave = CAST(@accion_ver_detalle AS BINARY)
JOIN submenu s ON s.id = a.submenu_id AND s.ruta = CAST(@ruta_productos AS BINARY)
WHERE (r.nombre_rol = CAST(@perfil_admin AS BINARY)
       OR EXISTS (SELECT 1 FROM rol_submenu rs WHERE rs.rol_id = r.id AND rs.submenu_id = s.id))
  AND NOT EXISTS (
    SELECT 1 FROM rol_accion existente WHERE existente.rol_id = r.id AND existente.accion_submenu_id = a.id
  );

-- quitar-imagenes y compartir-imagenes-articulos: solo ROLE_ADMIN, como hasta hoy.
INSERT INTO rol_accion (rol_id, accion_submenu_id)
SELECT r.id, a.id
FROM roles r
JOIN accion_submenu a ON a.clave IN (CAST(@accion_quitar_imagenes AS BINARY), CAST(@accion_compartir_fotos AS BINARY))
JOIN submenu s ON s.id = a.submenu_id AND s.ruta = CAST(@ruta_productos AS BINARY)
WHERE r.nombre_rol = CAST(@perfil_admin AS BINARY)
  AND NOT EXISTS (
    SELECT 1 FROM rol_accion existente WHERE existente.rol_id = r.id AND existente.accion_submenu_id = a.id
  );

-- ============================================================
-- VERIFICACIÓN: 3 acciones; ver-detalle con los mismos perfiles que tienen la pantalla
-- (más ROLE_ADMIN); las otras dos solo con ROLE_ADMIN.
-- ============================================================
SELECT a.clave, a.orden, GROUP_CONCAT(r.nombre_rol ORDER BY r.nombre_rol) AS perfiles
FROM accion_submenu a
JOIN submenu s ON s.id = a.submenu_id AND s.ruta = CAST(@ruta_productos AS BINARY)
LEFT JOIN rol_accion ra ON ra.accion_submenu_id = a.id
LEFT JOIN roles r ON r.id = ra.rol_id
WHERE a.clave IN (CAST(@accion_ver_detalle AS BINARY), CAST(@accion_quitar_imagenes AS BINARY), CAST(@accion_compartir_fotos AS BINARY))
GROUP BY a.clave, a.orden
ORDER BY a.orden;
