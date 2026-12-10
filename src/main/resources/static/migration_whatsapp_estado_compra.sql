-- ============================================================================
-- WhatsApp — estado de la conversación de compra del bot (Fase A, 2026-12-02)
--
-- Crea whatsapp_estado_compra: el estado de la compra de cada cliente (carrito ya mostrado, identidad, forma de pago,
-- confirmaciones y cantidades pendientes, borrador del resumen que espera el «sí»). Una fila por conversación y clave; el valor
-- es un JSON. Antes vivía en memoria y un deploy a mitad de una compra lo perdía («tu resumen ya venció»).
--
--   * NO guarda stock ni dinero. La venta en curso (artículos y piezas) sigue en whatsapp_venta_en_curso.
--   * Se borra sola si se borra la conversación (ON DELETE CASCADE) y el barrido nocturno quita lo que lleva días sin moverse.
--   * Sin esta tabla el bot sigue contestando, pero no recuerda el estado entre mensajes (se loguea un aviso por cada intento).
--
-- Fechas en UTC. utf8mb4. Idempotente: se puede correr dos veces. Solo agrega.
-- Requiere migration_whatsapp_cloud.sql (usa whatsapp_cliente). SOLO EN QA primero.
-- ============================================================================

CREATE TABLE IF NOT EXISTS whatsapp_estado_compra (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    cliente_id     BIGINT       NOT NULL,
    clave          VARCHAR(40)  NOT NULL,
    valor          MEDIUMTEXT   NOT NULL,
    actualizado_at DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wa_estado_compra (cliente_id, clave),
    KEY ix_wa_estado_compra_actualizado (actualizado_at),
    CONSTRAINT fk_wa_estado_compra_cliente FOREIGN KEY (cliente_id) REFERENCES whatsapp_cliente (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Verificación: tabla_creada = 1 y columnas = 5.
SELECT COUNT(*) AS tabla_creada FROM information_schema.tables
 WHERE table_schema = DATABASE() AND table_name = 'whatsapp_estado_compra';
SELECT COUNT(*) AS columnas FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name = 'whatsapp_estado_compra';
