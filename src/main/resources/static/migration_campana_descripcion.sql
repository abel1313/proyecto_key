-- ============================================================
-- Descripción de la campaña (tabla campana).
-- El dueño la escribe en Catálogo → Campañas con sus propias palabras; el bot de WhatsApp la usa TAL CUAL para explicar de qué
-- trata la campaña y no inventa nada que no esté ahí (junto con nombre, fechas, meta y juguetes con su precio, que ya salen de la base).
-- NULL = campaña sin descripción (todas las que ya existen): el bot solo dice nombre, fechas, meta y juguetes.
-- Solo agrega una columna, no borra ni cambia datos. Idempotente (mismo patrón que migration_horario_fin_semana.sql).
-- Correrla ANTES de subir el back que la usa: la entidad CampanaEntidad ya mapea la columna y sin ella falla cualquier consulta de campañas.
-- ============================================================

SET @dbname = DATABASE();

SET @col_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE table_schema = @dbname AND table_name = 'campana' AND column_name = 'descripcion');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE campana ADD COLUMN descripcion TEXT NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- VERIFICACION: debe devolver 1 fila (descripcion, text).
SELECT column_name, data_type FROM information_schema.COLUMNS
 WHERE table_schema = DATABASE() AND table_name = 'campana' AND column_name = 'descripcion';
