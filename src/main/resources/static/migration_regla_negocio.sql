-- ============================================================
-- Migración: «⚙️ Reglas del negocio» (2026-12-22)
--
-- Plazos y reglas de pedidos, revisión de ventas, tareas automáticas y textos del ticket y de los bots,
-- antes escritos en el código. Cada regla se guarda en regla_negocio SOLO cuando el administrador la
-- cambia; si no hay fila, vale el valor de fábrica (el mismo que tenía el código). Así, correr esto no
-- cambia nada de lo que pasa hoy. «Volver al de fábrica» borra la fila de esa regla.
-- Comisiones, IVA y meses sin intereses no necesitan tabla nueva: se editan sobre las que ya existen.
--
-- Idempotente: se puede correr dos veces.
-- ============================================================

CREATE TABLE IF NOT EXISTS regla_negocio (
    clave           VARCHAR(60)  NOT NULL,
    valor           VARCHAR(500) NOT NULL,
    actualizado     DATETIME     NOT NULL,
    actualizado_por VARCHAR(100) NULL,
    PRIMARY KEY (clave)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Pantalla «Reglas del negocio» en Sistema, después de «Negocio & Contactos», solo ROLE_ADMIN.
INSERT INTO submenu (menu_id, nombre, ruta, icono, descripcion, orden, tiene_escritura)
SELECT b.menu_id, 'Reglas del negocio', 'admin/reglas-negocio', '⚙️',
       'Plazos de pedidos, comisiones, IVA, meses sin intereses y textos del ticket y de los bots.',
       b.orden + 2, 1
FROM submenu b
WHERE b.ruta = 'admin/negocio'
  AND NOT EXISTS (SELECT 1 FROM submenu e WHERE e.ruta = 'admin/reglas-negocio');

INSERT INTO rol_submenu (rol_id, submenu_id)
SELECT ro.id, s.id
FROM roles ro
CROSS JOIN submenu s
WHERE s.ruta = 'admin/reglas-negocio'
  AND ro.nombre_rol = 'ROLE_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM rol_submenu e WHERE e.rol_id = ro.id AND e.submenu_id = s.id);

-- El administrador también la puede editar (sin esto, Gestión de roles muestra ROLE_ADMIN con «Ver»
-- marcado y «✏️ Editar» sin marcar en esta pantalla; añadido el 2026-12-22 tras la prueba de roles en QA).
INSERT INTO rol_submenu_escritura (rol_id, submenu_id)
SELECT ro.id, s.id
FROM roles ro
CROSS JOIN submenu s
WHERE s.ruta = 'admin/reglas-negocio'
  AND ro.nombre_rol = 'ROLE_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM rol_submenu_escritura e WHERE e.rol_id = ro.id AND e.submenu_id = s.id);

-- ============================================================
-- VERIFICACIÓN
-- ============================================================
-- 1) La tabla existe y está vacía (todas las reglas en su valor de fábrica): devuelve 0.
-- SELECT COUNT(*) FROM regla_negocio;
-- 2) La pantalla está en el menú: 1 fila.
-- SELECT s.id, s.ruta, s.nombre, s.menu_id, s.orden FROM submenu s WHERE s.ruta = 'admin/reglas-negocio';
-- 3) El administrador la ve: 1 fila.
-- SELECT ro.nombre_rol, s.ruta FROM rol_submenu rs JOIN roles ro ON ro.id = rs.rol_id JOIN submenu s ON s.id = rs.submenu_id WHERE s.ruta = 'admin/reglas-negocio';
-- 4) El administrador la puede editar: 1 fila.
-- SELECT ro.nombre_rol, s.ruta FROM rol_submenu_escritura e JOIN roles ro ON ro.id = e.rol_id JOIN submenu s ON s.id = e.submenu_id WHERE s.ruta = 'admin/reglas-negocio';
-- Después de correrlo hay que volver a entrar (los permisos viajan en el JWT).
