-- ============================================================================================
-- Cinta de anuncios: frases ligadas a la campaña o a un descuento por cantidad (2026-12-16)
--
-- Pedido del dueño: que la campaña activa y los descuentos por cantidad salgan en la cinta de
-- arriba SOLO mientras estén activos, que al darles clic el cliente lea una explicación, y que
-- sea configurable. Se agregan 3 columnas a `cinta_promocion` (entidad CintaPromocion):
--
--   explicacion     : lo que ve el cliente al darle clic a la frase (opcional, hasta 300).
--   campana_id      : la frase solo se ve mientras ESA campaña esté activa y en sus fechas.
--   grupo_precio_id : la frase solo se ve mientras ESE descuento por cantidad (tabla
--                     grupo_precio_cantidad) esté activo y en sus fechas.
--
-- Sin llaves foráneas a propósito: si se borra la campaña o el descuento, la frase solo deja
-- de verse (el back la trata como promoción no vigente); no bloquea el borrado.
-- Las frases que ya existen quedan igual (las 3 columnas en NULL = se ven como siempre).
--
-- Idempotente: correrla dos veces no repite nada. Solo agrega columnas; no borra ni cambia datos.
-- Orden: correr ANTES de subir el back que la usa (sin las columnas, la cinta sale vacía).
-- ============================================================================================

SET @existe := (SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'cinta_promocion' AND column_name = 'explicacion');
SET @sql := IF(@existe = 0, 'ALTER TABLE cinta_promocion ADD COLUMN explicacion VARCHAR(300) NULL', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @existe := (SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'cinta_promocion' AND column_name = 'campana_id');
SET @sql := IF(@existe = 0, 'ALTER TABLE cinta_promocion ADD COLUMN campana_id INT NULL', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @existe := (SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'cinta_promocion' AND column_name = 'grupo_precio_id');
SET @sql := IF(@existe = 0, 'ALTER TABLE cinta_promocion ADD COLUMN grupo_precio_id INT NULL', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ============================================================
-- VERIFICACIÓN: deben salir las 3 columnas, todas NULL permitido.
-- ============================================================
SELECT column_name, column_type, is_nullable
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'cinta_promocion'
  AND column_name IN ('explicacion', 'campana_id', 'grupo_precio_id')
ORDER BY column_name;
