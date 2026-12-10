-- ============================================================
-- WhatsApp: por qué y desde cuándo una conversación necesita a una persona (tabla whatsapp_cliente).
-- La pantalla de WhatsApp hoy solo sabe «requiere_atencion» sí/no. Con estas dos columnas puede decir, por ejemplo,
-- «Pidió hablar con una persona · hoy 21:30».
--   atencion_motivo  VARCHAR(40) NULL : PIDIO_UNA_PERSONA, MANDO_UN_ADJUNTO, FALLO_EL_ASISTENTE… (NULL = sin motivo guardado)
--   atencion_desde   DATETIME    NULL : cuándo se marcó (UTC, como todas las fechas de WhatsApp)
-- NULL en todo lo que ya existe. Solo agrega dos columnas, no borra ni cambia datos. Idempotente.
-- Requiere migration_whatsapp_cloud.sql (usa whatsapp_cliente). Correrla ANTES de subir el back que la usa
-- (la entidad ya mapeará las columnas). SOLO EN QA primero.
-- ============================================================

SET @dbname = DATABASE();

SET @c1 = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE table_schema = @dbname AND table_name = 'whatsapp_cliente' AND column_name = 'atencion_motivo');
SET @sql = IF(@c1 = 0, 'ALTER TABLE whatsapp_cliente ADD COLUMN atencion_motivo VARCHAR(40) NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c2 = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE table_schema = @dbname AND table_name = 'whatsapp_cliente' AND column_name = 'atencion_desde');
SET @sql = IF(@c2 = 0, 'ALTER TABLE whatsapp_cliente ADD COLUMN atencion_desde DATETIME NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- VERIFICACION: debe devolver 2 filas (atencion_desde datetime, atencion_motivo varchar).
SELECT column_name, data_type FROM information_schema.COLUMNS
 WHERE table_schema = DATABASE() AND table_name = 'whatsapp_cliente'
   AND column_name IN ('atencion_motivo', 'atencion_desde') ORDER BY column_name;
