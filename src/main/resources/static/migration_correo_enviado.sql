-- ============================================================
-- Migración: historial de correos enviados (2026-12-29)
--
-- Guarda a quién se le mandó cada correo, con qué asunto y si salió. Nunca el contenido ni códigos.
-- El historial empieza el día que se sube el back. Solo agrega una tabla.
--
-- Idempotente: se puede correr dos veces. Córrela ANTES del back.
-- ============================================================

CREATE TABLE IF NOT EXISTS correo_enviado (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    fecha        DATETIME     NOT NULL,
    destinatario VARCHAR(255) NOT NULL,
    asunto       VARCHAR(255) NOT NULL,
    resultado    VARCHAR(10)  NOT NULL,
    error        VARCHAR(255) NULL,
    PRIMARY KEY (id),
    KEY idx_correo_enviado_fecha (fecha),
    KEY idx_correo_enviado_destinatario (destinatario)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- VERIFICACIÓN: una fila con tabla_creada = 1
SELECT COUNT(*) AS tabla_creada FROM information_schema.tables
 WHERE table_schema = DATABASE() AND table_name = 'correo_enviado';
