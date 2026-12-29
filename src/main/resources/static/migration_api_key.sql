-- ============================================================
-- Migración: «🔑 API keys» (2026-12-29)
--
-- Claves para que un asistente externo (OpenClaw) use la app sin usuario ni contraseña, con los
-- permisos de un perfil de Gestión de roles. Crea api_key y api_key_bitacora y da de alta la
-- pantalla admin/api-keys solo para ROLE_ADMIN. Solo agrega: no toca ningún dato existente.
-- La clave nunca se guarda: solo su SHA-256 y sus últimos 4 caracteres.
--
-- Idempotente: se puede correr dos veces. Córrela ANTES del back.
-- ============================================================

CREATE TABLE IF NOT EXISTS api_key (
    id             INT          NOT NULL AUTO_INCREMENT,
    nombre         VARCHAR(60)  NOT NULL,
    clave_sha256   CHAR(64)     NOT NULL,
    ultimos4       CHAR(4)      NOT NULL,
    rol_id         INT          NOT NULL,
    modo           VARCHAR(25)  NOT NULL,
    permisos_extra VARCHAR(100) NOT NULL DEFAULT '',
    vence          DATETIME     NULL,
    ultimo_uso     DATETIME     NULL,
    creada         DATETIME     NOT NULL,
    creada_por     INT          NOT NULL,
    revocada       DATETIME     NULL,
    revocada_por   INT          NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_api_key_sha256 (clave_sha256)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS api_key_bitacora (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    api_key_id  INT          NOT NULL,
    fecha       DATETIME     NOT NULL,
    movimiento  VARCHAR(20)  NOT NULL,
    usuario_id  INT          NULL,
    metodo      VARCHAR(10)  NULL,
    ruta        VARCHAR(200) NULL,
    codigo_http INT          NULL,
    PRIMARY KEY (id),
    KEY idx_api_key_bitacora_clave (api_key_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Pantalla «API keys», en el mismo grupo que «Limpiar caché» (Sistema).
INSERT INTO submenu (menu_id, nombre, ruta, icono, descripcion, orden, tiene_escritura, quien_la_ve, en_menu)
SELECT (SELECT g.menu_id FROM (SELECT menu_id FROM submenu WHERE ruta = 'admin/cache' LIMIT 1) g),
       'API keys', 'admin/api-keys', '🔑',
       'Claves para que un asistente externo use la app con los permisos que se le den.',
       (SELECT o.siguiente FROM (SELECT COALESCE(MAX(orden), 0) + 1 AS siguiente FROM submenu) o),
       1, 'CON_PERMISO', 1
FROM (SELECT 1) AS una_fila
WHERE NOT EXISTS (SELECT 1 FROM submenu e WHERE e.ruta = 'admin/api-keys');

INSERT INTO rol_submenu (rol_id, submenu_id)
SELECT ro.id, s.id
FROM roles ro
CROSS JOIN submenu s
WHERE s.ruta = 'admin/api-keys'
  AND ro.nombre_rol = 'ROLE_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM rol_submenu e WHERE e.rol_id = ro.id AND e.submenu_id = s.id);

INSERT INTO rol_submenu_escritura (rol_id, submenu_id)
SELECT ro.id, s.id
FROM roles ro
CROSS JOIN submenu s
WHERE s.ruta = 'admin/api-keys'
  AND ro.nombre_rol = 'ROLE_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM rol_submenu_escritura e WHERE e.rol_id = ro.id AND e.submenu_id = s.id);

-- ============================================================
-- VERIFICACIÓN: una sola fila con tablas = 2, pantalla = 1, admin_ve = 1, admin_edita = 1
-- ============================================================
SELECT
  (SELECT COUNT(*) FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name IN ('api_key', 'api_key_bitacora')) AS tablas,
  (SELECT COUNT(*) FROM submenu WHERE ruta = 'admin/api-keys') AS pantalla,
  (SELECT COUNT(*) FROM rol_submenu rs JOIN roles ro ON ro.id = rs.rol_id
     JOIN submenu s ON s.id = rs.submenu_id
    WHERE s.ruta = 'admin/api-keys' AND ro.nombre_rol = 'ROLE_ADMIN') AS admin_ve,
  (SELECT COUNT(*) FROM rol_submenu_escritura rs JOIN roles ro ON ro.id = rs.rol_id
     JOIN submenu s ON s.id = rs.submenu_id
    WHERE s.ruta = 'admin/api-keys' AND ro.nombre_rol = 'ROLE_ADMIN') AS admin_edita;
-- Después de correrlo hay que volver a entrar (los permisos viajan en el JWT).
