-- ============================================================================
-- WhatsApp — ventas en curso del bot (R24)
-- Fecha: 2026-11-28 (corrida en QA con MySQL real el 2026-11-28: 1 tabla y 6 columnas)
--
-- Crea whatsapp_venta_en_curso: los artículos que un cliente ya confirmó por WhatsApp («¿es este?» → «sí») mientras arma
-- su pedido, ANTES de decir «es todo». Una fila por conversación y artículo.
--
--   * NO descuenta stock: el stock solo se descuenta cuando el bot crea el Apartado (que vuelve a validar todo).
--   * Es persistente: sobrevive a un reinicio del servidor y el cliente puede retomar la venta otro día.
--   * Se borra sola si se borra la conversación (ON DELETE CASCADE); al crear el Apartado el sistema borra la venta en curso.
--   * variante_id apunta al artículo (tabla variantes) pero SIN llave foránea a propósito: si un artículo se da de baja
--     o se borra, la venta en curso no debe bloquear nada; el bot lo detecta al validar y se lo dice al cliente.
--
-- Fechas en UTC, igual que las demás tablas de WhatsApp. utf8mb4.
-- Idempotente: se puede correr dos veces. Solo agrega; no toca nada existente.
-- Requiere migration_whatsapp_cloud.sql (usa whatsapp_cliente).
-- Sin esta tabla el bot NO puede guardar artículos (solo importa con whatsapp.bot.pedidos-habilitado = true).
-- ============================================================================

CREATE TABLE IF NOT EXISTS whatsapp_venta_en_curso (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    cliente_id    BIGINT      NOT NULL,
    variante_id   INT         NOT NULL,
    cantidad      INT         NOT NULL,
    creado_at     DATETIME    NOT NULL,
    actualizado_at DATETIME   NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wa_venta_en_curso (cliente_id, variante_id),
    CONSTRAINT fk_wa_venta_en_curso_cliente FOREIGN KEY (cliente_id) REFERENCES whatsapp_cliente (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Verificación: debe devolver 1 fila (la tabla) y las 6 columnas.
SELECT COUNT(*) AS tabla_creada FROM information_schema.tables
 WHERE table_schema = DATABASE() AND table_name = 'whatsapp_venta_en_curso';
SELECT COUNT(*) AS columnas FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'whatsapp_venta_en_curso';
