-- ============================================================
-- Migración #30: devolver artículos de un pedido ya cobrado (regla R-G2 y sección 9 de la doc 162, 2026-12-18).
--
-- Qué hace:
--   1. pieza_danada: las piezas que el cliente regresó dañadas. No vuelven al stock; lo que costaron (costo × piezas)
--      cuenta como «Pérdida por dañados» en el reporte el día de la devolución.
--   2. La acción `devolver-articulos` en Mis pedidos (botón «↩ Devolver artículos»), solo para ROLE_ADMIN de arranque.
--      Mueve stock, la venta y dinero: se le puede dar a otro perfil desde Gestión de roles, sin tocar código.
--
-- No toca pedidos, ventas, stock ni dinero. Después de correrla hay que volver a entrar (los permisos viajan en el token).
-- Idempotente: correrla dos veces deja lo mismo.
-- Orden de despliegue: esta migración → back → front. Sin ella, el back devuelve piezas buenas pero rechaza las dañadas
-- con «Falta correr la migración de las devoluciones», y el botón no sale (el front lo esconde sin la acción).
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS pieza_danada (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    pedido_id       INT           NOT NULL,
    variante_id     INT           NOT NULL COMMENT 'Artículo que regresó dañado (variantes.id)',
    producto_id     INT           NOT NULL COMMENT 'Su producto (producto.id)',
    cantidad        INT           NOT NULL,
    costo_unitario  DECIMAL(12,2) NOT NULL COMMENT 'Lo que costó cada pieza: el de la línea de la venta, o el del producto',
    perdida         DECIMAL(12,2) NOT NULL COMMENT 'costo_unitario × cantidad',
    nota            VARCHAR(200)  NULL     COMMENT 'Por qué la regresó el cliente',
    fecha           DATE          NOT NULL COMMENT 'Día de la tienda (hora de México) de la devolución',
    fecha_hora      DATETIME      NOT NULL,
    usuario_id      INT           NULL     COMMENT 'Quién registró la devolución (usuarios.id)',
    INDEX idx_pieza_danada_fecha (fecha),
    INDEX idx_pieza_danada_pedido (pedido_id),
    CONSTRAINT fk_pieza_danada_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos (id),
    CONSTRAINT chk_pieza_danada_cantidad CHECK (cantidad > 0),
    CONSTRAINT chk_pieza_danada_montos CHECK (costo_unitario >= 0 AND perdida >= 0)
) DEFAULT CHARSET = utf8mb4;

INSERT INTO accion_submenu (submenu_id, clave, etiqueta, descripcion, categoria, orden)
SELECT s.id, 'devolver-articulos', 'Devolver artículos de un pedido ya cobrado',
       'Botón «↩ Devolver artículos» en un pedido de contado cobrado o en un Apartado / Ir pagando liquidado. Las piezas buenas vuelven al stock, las dañadas cuentan como pérdida y el dinero que sobra se regresa o queda a favor del cliente.',
       'Detalle del pedido', 18
FROM submenu s
WHERE s.ruta = 'pedidos/mis-pedidos'
  AND NOT EXISTS (SELECT 1 FROM accion_submenu e WHERE e.submenu_id = s.id AND e.clave = 'devolver-articulos');

INSERT INTO rol_accion (rol_id, accion_submenu_id)
SELECT r.id, a.id
FROM roles r
CROSS JOIN accion_submenu a
JOIN submenu s ON s.id = a.submenu_id AND s.ruta = 'pedidos/mis-pedidos'
WHERE r.nombre_rol = 'ROLE_ADMIN'
  AND a.clave = 'devolver-articulos'
  AND NOT EXISTS (SELECT 1 FROM rol_accion e WHERE e.rol_id = r.id AND e.accion_submenu_id = a.id);

-- Verificación: debe devolver 1 fila con tabla_creada = 1 y tiene_admin = 1.
SELECT a.clave,
       (SELECT COUNT(*) FROM information_schema.tables t
        WHERE t.table_schema = DATABASE() AND t.table_name = 'pieza_danada') AS tabla_creada,
       (SELECT COUNT(*) FROM rol_accion ra JOIN roles r ON r.id = ra.rol_id
        WHERE ra.accion_submenu_id = a.id AND r.nombre_rol = 'ROLE_ADMIN') AS tiene_admin
FROM accion_submenu a
JOIN submenu s ON s.id = a.submenu_id AND s.ruta = 'pedidos/mis-pedidos'
WHERE a.clave = 'devolver-articulos';
