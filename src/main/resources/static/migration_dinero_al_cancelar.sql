-- ============================================================
-- Migración: dinero al cancelar un pedido (regla R-D1 de la doc 162, 2026-12-17).
--
-- Qué hace:
--   1. salida_dinero: el dinero que se le regresó al cliente al cancelar (fecha, monto, pedido y quién).
--      Los reportes lo restan el día de la salida.
--   2. saldo_a_favor_movimiento: los renglones del saldo a favor de un cliente (con cuenta o sin registro).
--      El monto va con signo: entra (+) al cancelar, sale (-) al pagar o transferir con él. El saldo es la suma.
--
-- Solo crea dos tablas vacías. No toca pedidos, abonos, ventas ni permisos (no hay que volver a entrar).
-- Idempotente: correrla dos veces deja lo mismo.
-- Orden de despliegue: esta migración → back → front. Si el back sube sin ella, cancelar sigue funcionando
-- como antes y el mensaje avisa «No quedó registrado».
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS salida_dinero (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    fecha       DATE          NOT NULL COMMENT 'Día de la tienda (hora de México) en que salió el dinero',
    fecha_hora  DATETIME      NOT NULL,
    monto       DECIMAL(12,2) NOT NULL,
    pedido_id   INT           NOT NULL,
    motivo      VARCHAR(30)   NOT NULL COMMENT 'CANCELACION',
    usuario_id  INT           NULL     COMMENT 'Quién lo regresó (usuarios.id); NULL si fue automático',
    INDEX idx_salida_dinero_fecha (fecha),
    INDEX idx_salida_dinero_pedido (pedido_id),
    CONSTRAINT fk_salida_dinero_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos (id),
    CONSTRAINT chk_salida_dinero_monto CHECK (monto > 0)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS saldo_a_favor_movimiento (
    id                      INT AUTO_INCREMENT PRIMARY KEY,
    cliente_id              INT           NULL COMMENT 'Cliente con cuenta (clientes.id)',
    cliente_sin_registro_id INT           NULL COMMENT 'Cliente sin registro (clientes_sin_registro.id)',
    tipo                    VARCHAR(20)   NOT NULL COMMENT 'CANCELACION, PAGO, PAGO_ANULADO o TRANSFERENCIA',
    monto                   DECIMAL(12,2) NOT NULL COMMENT 'Con signo: + entra, - sale',
    pedido_id               INT           NOT NULL COMMENT 'Pedido cancelado, pagado o de donde se transfirió',
    fecha_hora              DATETIME      NOT NULL,
    usuario_id              INT           NULL,
    nota                    VARCHAR(200)  NULL,
    INDEX idx_saldo_favor_cliente (cliente_id),
    INDEX idx_saldo_favor_sin_registro (cliente_sin_registro_id),
    INDEX idx_saldo_favor_pedido (pedido_id, tipo),
    CONSTRAINT fk_saldo_favor_cliente FOREIGN KEY (cliente_id) REFERENCES clientes (id),
    CONSTRAINT fk_saldo_favor_sin_registro FOREIGN KEY (cliente_sin_registro_id) REFERENCES clientes_sin_registro (id),
    CONSTRAINT fk_saldo_favor_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos (id),
    CONSTRAINT chk_saldo_favor_un_dueno CHECK ((cliente_id IS NULL) <> (cliente_sin_registro_id IS NULL)),
    CONSTRAINT chk_saldo_favor_monto CHECK (monto <> 0)
) DEFAULT CHARSET = utf8mb4;

-- Verificación: debe devolver 2 filas (una por tabla).
SELECT table_name AS tabla
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('salida_dinero', 'saldo_a_favor_movimiento')
ORDER BY table_name;
