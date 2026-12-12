-- ============================================================================================
-- Anular un abono (2026-12-11)
--
-- Un abono dado por error se anula con un motivo obligatorio. El abono NO se borra: su fila pasa
-- a `abono_pedido_anulado` (con el motivo, quién y cuándo) y sale de `abono_pedido`, así todo lo
-- que ya suma o cuenta abonos (saldo, corte, reportes, filtros) deja de contarlo sin tocarlos.
--
--   1. abono_pedido.pago_ref        : id compartido por las partes de UN pago al grupo (un abono a
--                                     pedidos unidos se reparte en varias filas; anularlo anula todas).
--                                     NULL en los abonos de siempre (sueltos).
--   2. abono_pedido_anulado          : los pagos anulados, con su motivo.
--   3. accion `anular-abono`         : permiso en Gestión de roles (Mis pedidos), solo ROLE_ADMIN por default.
--
-- Idempotente: correrla dos veces no duplica nada. Solo agrega, no borra ni cambia datos.
-- Después de correrla: volver a entrar (los permisos viajan en el JWT).
-- ============================================================================================

-- ── 1. pago_ref ──────────────────────────────────────────────────────────────────────────────
SET @existe := (SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'abono_pedido' AND column_name = 'pago_ref');
SET @sql := IF(@existe = 0,
    'ALTER TABLE abono_pedido ADD COLUMN pago_ref VARCHAR(36) NULL, ADD INDEX idx_abono_pago_ref (pago_ref)',
    'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ── 2. abono_pedido_anulado ─────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS abono_pedido_anulado (
    id                  INT AUTO_INCREMENT PRIMARY KEY,
    abono_id_original   INT          NULL,
    pedido_id           INT          NOT NULL,
    monto               DOUBLE       NOT NULL,
    fecha_pago          DATE         NOT NULL,
    metodo_pago         VARCHAR(15)  NOT NULL,
    nota                VARCHAR(200) NULL,
    monto_dado          DOUBLE       NULL,
    pago_ref            VARCHAR(36)  NULL,
    motivo_anulacion    VARCHAR(200) NOT NULL,
    fecha_anulacion     DATETIME     NOT NULL,
    anulado_por_usuario INT          NULL,
    INDEX idx_abono_anulado_pedido (pedido_id),
    CONSTRAINT fk_abono_anulado_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos (id)
);

-- ── 3. Gestión de roles ─────────────────────────────────────────────────────────────────────
INSERT INTO accion_submenu (submenu_id, clave, etiqueta, descripcion, categoria, orden)
SELECT s.id, 'anular-abono', 'Anular un pago (abono)',
       'Botón "Anular" en cada pago del detalle del pedido. Pide un motivo obligatorio y deja el pago en el historial de pagos anulados.',
       'Tarjeta de pedido', 23
FROM submenu s
WHERE s.ruta = 'pedidos/mis-pedidos'
  AND NOT EXISTS (SELECT 1 FROM accion_submenu e WHERE e.submenu_id = s.id AND e.clave = 'anular-abono');

INSERT INTO rol_accion (rol_id, accion_submenu_id)
SELECT r.id, a.id
FROM roles r
JOIN submenu s ON s.ruta = 'pedidos/mis-pedidos'
JOIN accion_submenu a ON a.submenu_id = s.id AND a.clave = 'anular-abono'
WHERE r.nombre_rol = 'ROLE_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM rol_accion e WHERE e.rol_id = r.id AND e.accion_submenu_id = a.id);

-- ── VERIFICACIÓN (deben dar 1, 1, 1 y 1) ────────────────────────────────────────────────────
SELECT COUNT(*) AS columna_pago_ref FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'abono_pedido' AND column_name = 'pago_ref';
SELECT COUNT(*) AS tabla_anulado FROM information_schema.tables
 WHERE table_schema = DATABASE() AND table_name = 'abono_pedido_anulado';
SELECT COUNT(*) AS accion_creada FROM accion_submenu a JOIN submenu s ON s.id = a.submenu_id
 WHERE s.ruta = 'pedidos/mis-pedidos' AND a.clave = 'anular-abono';
SELECT COUNT(*) AS admin_la_tiene FROM rol_accion ra JOIN roles r ON r.id = ra.rol_id
 JOIN accion_submenu a ON a.id = ra.accion_submenu_id AND a.clave = 'anular-abono'
 WHERE r.nombre_rol = 'ROLE_ADMIN';
