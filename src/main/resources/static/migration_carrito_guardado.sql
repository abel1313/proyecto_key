-- ============================================================
-- Migracion: carritos guardados (2026-12-22, dominio hexagonal carritoguardado)
--
-- El admin arma un carrito y todavia no sabe para quien es: ahora lo puede guardar sin cliente,
-- atender a otra persona y retomarlo despues. Mientras esta guardado, sus piezas se restan del
-- stock (del articulo y de su producto, como una venta), asi que no se pueden poner en otro
-- carrito. Al retomarlo o descartarlo regresan al stock.
--
-- Backend: /v1/carritos-guardados (CarritoGuardadoController), solo ROLE_ADMIN.
--
-- Solo agrega 2 tablas vacias. Sin ellas la app arranca igual (ddl-auto: none) y vende igual;
-- solo el boton "Guardar carrito" responde error. Correrla ANTES del back.
--
-- Idempotente: CREATE TABLE IF NOT EXISTS. Correr primero en inventario_key_qa (cubre dev y qa)
-- y despues en inventario_key (prod). No agrega permisos (usa ROLE_ADMIN), no hay que volver a entrar.
--
-- OJO: la entidad Usuario mapea a usuario_modificacion, no a usuarios.
-- Las filas nunca se borran: estado GUARDADO -> RETOMADO o DESCARTADO (baja logica).
-- ============================================================

CREATE TABLE IF NOT EXISTS carrito_guardado (
    id          INT          NOT NULL AUTO_INCREMENT,
    nombre      VARCHAR(80)  NOT NULL COMMENT 'Como lo reconoce el admin en la lista',
    nota        VARCHAR(255) NULL,
    estado      VARCHAR(12)  NOT NULL DEFAULT 'GUARDADO' COMMENT 'GUARDADO | RETOMADO | DESCARTADO',
    usuario_id  INT          NOT NULL COMMENT 'Quien lo guardo (usuario_modificacion.id)',
    creado      DATETIME     NOT NULL,
    cerrado     DATETIME     NULL COMMENT 'Cuando se retomo o descarto',
    PRIMARY KEY (id),
    KEY idx_carrito_guardado_estado (estado, creado),
    CONSTRAINT fk_carrito_guardado_usuario FOREIGN KEY (usuario_id)
        REFERENCES usuario_modificacion (id)
);

CREATE TABLE IF NOT EXISTS carrito_guardado_linea (
    id                   INT  NOT NULL AUTO_INCREMENT,
    carrito_guardado_id  INT  NOT NULL,
    variante_id          INT  NOT NULL COMMENT 'El articulo; sus piezas estan apartadas mientras el carrito este GUARDADO',
    cantidad             INT  NOT NULL,
    detalle              TEXT NOT NULL COMMENT 'La linea como la tenia el carrito del navegador (JSON, sin foto)',
    PRIMARY KEY (id),
    KEY idx_carrito_guardado_linea_carrito (carrito_guardado_id),
    KEY idx_carrito_guardado_linea_variante (variante_id),
    CONSTRAINT fk_carrito_guardado_linea_carrito FOREIGN KEY (carrito_guardado_id)
        REFERENCES carrito_guardado (id),
    CONSTRAINT fk_carrito_guardado_linea_variante FOREIGN KEY (variante_id)
        REFERENCES variantes (id)
);

-- Verificacion: debe devolver 2 filas (carrito_guardado y carrito_guardado_linea).
SELECT table_name
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name IN ('carrito_guardado', 'carrito_guardado_linea')
ORDER BY table_name;
