-- ============================================================
-- Migración: ✏️ Editar por persona (2026-12-14, falla 1.3.4 de QA de Perfiles y menús)
-- Ejecutar a mano en cada base (ddl-auto: none). Correrla en inventario_key_qa cubre dev y qa.
--
-- usuario_submenu_escritura -- excepción de Editar para una sola persona, encima de lo que da
--                              su perfil en rol_submenu_escritura (mismo esquema que usuario_submenu).
--     concedido = 1 -> puede editar esa pantalla aunque su perfil no lo dé
--     concedido = 0 -> no puede editarla aunque su perfil sí lo dé
--
-- Solo agrega una tabla vacía: no cambia ni borra nada que exista. Idempotente.
-- Córrela ANTES de subir el back que la usa. Si el back sube primero, el login sigue
-- funcionando (lee solo lo del perfil) y el log avisa que falta la tabla.
-- ============================================================

CREATE TABLE IF NOT EXISTS usuario_submenu_escritura (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    usuario_id INT NOT NULL,
    submenu_id INT NOT NULL,
    concedido  BOOLEAN NOT NULL,
    UNIQUE KEY uk_usuario_submenu_escritura (usuario_id, submenu_id),
    CONSTRAINT fk_usuario_submenu_escritura_usuario FOREIGN KEY (usuario_id) REFERENCES usuario_modificacion (id) ON DELETE CASCADE,
    CONSTRAINT fk_usuario_submenu_escritura_submenu FOREIGN KEY (submenu_id) REFERENCES submenu (id) ON DELETE CASCADE
);

-- ============================================================
-- VERIFICACIÓN (debe salir 1 fila con la tabla y 0 excepciones)
-- ============================================================
SELECT table_name AS tabla,
       (SELECT COUNT(*) FROM usuario_submenu_escritura) AS excepciones
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'usuario_submenu_escritura';
