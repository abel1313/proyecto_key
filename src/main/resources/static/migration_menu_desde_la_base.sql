-- ============================================================
-- Migración: el menú izquierdo se arma desde la base (2026-12-22, pedido del dueño:
-- "primero hay que corregir eso en la base o agregarlo en la base para poder que sea configurable").
--
-- Antes los nombres, iconos, orden y grupos del menú estaban fijos en navbar.component.html y la
-- base (menu/submenu) solo decía quién veía cada pantalla: mover una pantalla de grupo en
-- «Menús y submenús» no cambiaba el menú. Desde esta versión el front pinta lo que da la base.
--
-- Qué hace:
--   1. submenu.quien_la_ve  -> quién la ve en el menú: TODOS, SIN_SESION, CON_SESION,
--      SOLO_CLIENTES (con sesión y no administrador) o CON_PERMISO (Gestión de roles, lo de siempre).
--   2. submenu.en_menu      -> 0 = es solo un permiso, no sale en el menú (Ayuda contextual).
--   3. Marca quién ve las pantallas públicas, tal como las pintaba el front a mano.
--   4. Pantalla nueva «Escáner de QR de clientes» (escaner-qr), que antes se colgaba del permiso
--      del Escáner del celular; se le da a quien ya tenía el Escáner del celular.
--   5. Organización nueva en 12 grupos (propuesta del 2026-12-22): Tienda, Vender, Pedidos y entregas,
--      Dinero, Reportes, Catálogo, Promociones y redes, Mensajes de clientes, Rifas, Flores eternas,
--      Configuración y Sistema. Envíos se queda vacío y se borra (solo si ya no tiene pantallas).
--
-- El orden de los grupos y de las pantallas sueltas va en la MISMA escala: el menú pone primero
-- lo de número más bajo, sea grupo (menu.orden) o pantalla suelta (submenu.orden con menu_id NULL).
-- Un grupo con una sola pantalla visible se pinta como enlace directo (ej. Tienda).
--
-- Va ANTES que el back de esta versión: sin las columnas nuevas el back no puede leer submenu
-- (ni entrar). Se puede correr dos veces. Después hay que volver a entrar (los permisos viajan
-- en el JWT y escaner-qr es una pantalla nueva).
-- ============================================================

SET NAMES utf8mb4;
SET @safe_updates_antes := @@SQL_SAFE_UPDATES;
SET SQL_SAFE_UPDATES = 0;

-- 1 y 2. Columnas nuevas (MySQL 8 no tiene ADD COLUMN IF NOT EXISTS).
SET @falta_quien_la_ve := (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
                           WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'submenu' AND COLUMN_NAME = 'quien_la_ve');
SET @sql_quien_la_ve := IF(@falta_quien_la_ve,
    'ALTER TABLE submenu ADD COLUMN quien_la_ve VARCHAR(20) NOT NULL DEFAULT ''CON_PERMISO''',
    'SELECT ''quien_la_ve ya existe''');
PREPARE paso FROM @sql_quien_la_ve; EXECUTE paso; DEALLOCATE PREPARE paso;

SET @falta_en_menu := (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
                       WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'submenu' AND COLUMN_NAME = 'en_menu');
SET @sql_en_menu := IF(@falta_en_menu,
    'ALTER TABLE submenu ADD COLUMN en_menu TINYINT(1) NOT NULL DEFAULT 1',
    'SELECT ''en_menu ya existe''');
PREPARE paso FROM @sql_en_menu; EXECUTE paso; DEALLOCATE PREPARE paso;

-- 3. Quién ve las pantallas públicas (igual que el *ngIf que tenían en navbar.component.html).
UPDATE submenu SET quien_la_ve = 'TODOS'         WHERE ruta IN ('home', 'qr');
UPDATE submenu SET quien_la_ve = 'SIN_SESION'    WHERE ruta = 'login';
UPDATE submenu SET quien_la_ve = 'CON_SESION'    WHERE ruta IN ('tienda/buscar', 'favoritos', 'pedidos/mis-pedidos',
                                                                'flores/ramos', 'flores/configurar', 'promociones');
UPDATE submenu SET quien_la_ve = 'SOLO_CLIENTES' WHERE ruta = 'chat';
UPDATE submenu SET en_menu = 0                   WHERE ruta = 'ayuda-contextual';

-- 5a. Grupos: se renombran los que cambian de tema y se crean los nuevos.
UPDATE menu SET nombre = 'Vender',              icono = '🛒' WHERE nombre = 'Ventas';
UPDATE menu SET nombre = 'Pedidos y entregas',  icono = '📋' WHERE nombre = 'Pedidos';
UPDATE menu SET nombre = 'Promociones y redes', icono = '📣' WHERE nombre = 'Marketing';

INSERT INTO menu (nombre, icono, orden) SELECT 'Dinero', '💵', 12
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE nombre = 'Dinero');
INSERT INTO menu (nombre, icono, orden) SELECT 'Mensajes de clientes', '💬', 16
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE nombre = 'Mensajes de clientes');
INSERT INTO menu (nombre, icono, orden) SELECT 'Configuración', '⚙️', 19
WHERE NOT EXISTS (SELECT 1 FROM menu WHERE nombre = 'Configuración');

-- Orden de los grupos (misma escala que las pantallas sueltas: Inicio 1 ... Entrar 33).
UPDATE menu SET orden = 2  WHERE nombre = 'Tienda';
UPDATE menu SET orden = 10 WHERE nombre = 'Vender';
UPDATE menu SET orden = 11 WHERE nombre = 'Pedidos y entregas';
UPDATE menu SET orden = 12 WHERE nombre = 'Dinero';
UPDATE menu SET orden = 13 WHERE nombre = 'Reportes';
UPDATE menu SET orden = 14 WHERE nombre = 'Catálogo';
UPDATE menu SET orden = 15 WHERE nombre = 'Promociones y redes';
UPDATE menu SET orden = 16 WHERE nombre = 'Mensajes de clientes';
UPDATE menu SET orden = 17 WHERE nombre = 'Rifas';
UPDATE menu SET orden = 18 WHERE nombre = 'Flores eternas';
UPDATE menu SET orden = 19 WHERE nombre = 'Configuración';
UPDATE menu SET orden = 20 WHERE nombre = 'Sistema';

-- 4. Pantalla nueva: Escáner de QR de clientes (en Vender, junto al Escáner del celular).
INSERT INTO submenu (menu_id, nombre, ruta, icono, descripcion, orden, tiene_escritura, quien_la_ve, en_menu)
SELECT (SELECT id FROM menu WHERE nombre = 'Vender'), 'Escáner de QR de clientes', 'escaner-qr', '🎁',
       'El celular lee el QR del código de cliente de una campaña (cámara o foto) y lo manda al campo «Código del cliente» de Venta directa.',
       3, 0, 'CON_PERMISO', 1
WHERE NOT EXISTS (SELECT 1 FROM submenu WHERE ruta = 'escaner-qr');

-- Quien ya podía abrirlo (por tener el Escáner del celular) lo sigue viendo.
INSERT INTO rol_submenu (rol_id, submenu_id)
SELECT tiene_escaner.rol_id, escaner_qr.id
FROM rol_submenu tiene_escaner
JOIN submenu escaner_celular ON escaner_celular.id = tiene_escaner.submenu_id AND escaner_celular.ruta = 'escaner-celular'
JOIN submenu escaner_qr ON escaner_qr.ruta = 'escaner-qr'
WHERE NOT EXISTS (SELECT 1 FROM rol_submenu ya WHERE ya.rol_id = tiene_escaner.rol_id AND ya.submenu_id = escaner_qr.id);

INSERT INTO usuario_submenu (usuario_id, submenu_id, concedido)
SELECT excepcion.usuario_id, escaner_qr.id, excepcion.concedido
FROM usuario_submenu excepcion
JOIN submenu escaner_celular ON escaner_celular.id = excepcion.submenu_id AND escaner_celular.ruta = 'escaner-celular'
JOIN submenu escaner_qr ON escaner_qr.ruta = 'escaner-qr'
WHERE NOT EXISTS (SELECT 1 FROM usuario_submenu ya WHERE ya.usuario_id = excepcion.usuario_id AND ya.submenu_id = escaner_qr.id);

-- 5b. Cada pantalla a su grupo, con su orden, nombre e icono (los que ya muestra el menú).
-- Pantallas sueltas (sin grupo).
UPDATE submenu SET menu_id = NULL, nombre = 'Inicio', orden = 1  WHERE ruta = 'home';
UPDATE submenu SET menu_id = NULL, orden = 30                    WHERE ruta = 'favoritos';
UPDATE submenu SET menu_id = NULL, orden = 31                    WHERE ruta = 'chat';
UPDATE submenu SET menu_id = NULL, orden = 32                    WHERE ruta = 'qr';
UPDATE submenu SET menu_id = NULL, orden = 33                    WHERE ruta = 'login';

-- Vender
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Vender'), orden = 1 WHERE ruta = 'tienda/venta-directa';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Vender'), orden = 2 WHERE ruta = 'escaner-celular';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Vender'), orden = 3 WHERE ruta = 'escaner-qr';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Vender'), orden = 4 WHERE ruta = 'clientes/buscar';

-- Pedidos y entregas
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Pedidos y entregas'), orden = 1, icono = '📝' WHERE ruta = 'pedidos/mis-pedidos';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Pedidos y entregas'), orden = 2 WHERE ruta = 'lugares-entrega';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Pedidos y entregas'), orden = 3 WHERE ruta = 'entregas-zona';

-- Dinero
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Dinero'), orden = 1 WHERE ruta = 'abonos';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Dinero'), orden = 2, icono = '💲' WHERE ruta = 'pedidos/historial-mp';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Dinero'), orden = 3 WHERE ruta = 'gastos/buscar';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Dinero'), orden = 4 WHERE ruta = 'productos/fletes';

-- Reportes (el Dashboard ya no usa la casita de Inicio)
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Reportes'), orden = 1, icono = '📉' WHERE ruta = 'dashboard';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Reportes'), orden = 2 WHERE ruta = 'reportes';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Reportes'), orden = 3 WHERE ruta = 'reportes/corte-caja';

-- Catálogo
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Catálogo'), orden = 1, nombre = 'Productos'        WHERE ruta = 'productos/buscar';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Catálogo'), orden = 2, nombre = 'Agregar producto' WHERE ruta = 'productos/agregar';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Catálogo'), orden = 3, nombre = 'Agregar artículo' WHERE ruta = 'tienda/venta';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Catálogo'), orden = 4 WHERE ruta = 'palabras-clave';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Catálogo'), orden = 5 WHERE ruta = 'carga-imagenes';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Catálogo'), orden = 6 WHERE ruta = 'tienda/cargar-excel';

-- Promociones y redes
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Promociones y redes'), orden = 1 WHERE ruta = 'promociones';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Promociones y redes'), orden = 2 WHERE ruta = 'admin/promociones';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Promociones y redes'), orden = 3 WHERE ruta = 'productos/grupos-precio';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Promociones y redes'), orden = 4 WHERE ruta = 'productos/campanas';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Promociones y redes'), orden = 5 WHERE ruta = 'admin/cinta';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Promociones y redes'), orden = 6 WHERE ruta = 'admin/facebook';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Promociones y redes'), orden = 7 WHERE ruta = 'admin/hashtags';

-- Mensajes de clientes
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Mensajes de clientes'), orden = 1 WHERE ruta = 'admin/chat';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Mensajes de clientes'), orden = 2 WHERE ruta = 'admin/whatsapp';

-- Rifas
UPDATE submenu SET orden = 1, nombre = 'Rifa de artículos' WHERE ruta = 'rifas/agregar';

-- Configuración
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Configuración'), orden = 1 WHERE ruta = 'admin/negocio';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Configuración'), orden = 2 WHERE ruta = 'admin/reglas-negocio';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Configuración'), orden = 3 WHERE ruta = 'admin/filtros-defecto';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Configuración'), orden = 4 WHERE ruta = 'admin/presentacion';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Configuración'), orden = 5 WHERE ruta = 'personalizacion';

-- Sistema
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Sistema'), orden = 1 WHERE ruta = 'usuarios/buscar';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Sistema'), orden = 2 WHERE ruta = 'gestion-menu/roles';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Sistema'), orden = 3 WHERE ruta = 'gestion-menu';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Sistema'), orden = 4 WHERE ruta = 'admin/diagnostico-imagenes';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Sistema'), orden = 5 WHERE ruta = 'admin/reconciliacion-imagenes';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Sistema'), orden = 6 WHERE ruta = 'admin/cache';
UPDATE submenu SET menu_id = (SELECT id FROM menu WHERE nombre = 'Sistema'), orden = 7 WHERE ruta = 'ayuda-contextual';

-- Textos de ayuda que decían dónde vivía la pantalla.
UPDATE submenu SET descripcion = REPLACE(descripcion, 'Vive en el menú: Sistema → WhatsApp', 'Vive en el menú: Mensajes de clientes → WhatsApp')
WHERE ruta = 'admin/whatsapp' AND INSTR(descripcion, 'Sistema → WhatsApp') > 0;
UPDATE submenu SET descripcion = REPLACE(descripcion, 'Vive en el grupo "Envíos" del menú.', 'Vive en el grupo "Pedidos y entregas" del menú.')
WHERE ruta = 'entregas-zona' AND INSTR(descripcion, '"Envíos"') > 0;

-- El menú ahora muestra la descripción al pasar el mouse. Estas tres la tenían escrita a mano en
-- el menú del front; se pasan a la base solo si todavía no tienen una.
UPDATE submenu SET descripcion = 'Lista de productos: el producto base, sin talla ni color (ej. Blusa Zara).'
WHERE ruta = 'productos/buscar' AND (descripcion IS NULL OR CHAR_LENGTH(descripcion) = 0);
UPDATE submenu SET descripcion = 'Da de alta el producto base (ej. Blusa Zara). Todavía no se vende: primero hay que agregarle artículos con su talla y color.'
WHERE ruta = 'productos/agregar' AND (descripcion IS NULL OR CHAR_LENGTH(descripcion) = 0);
UPDATE submenu SET descripcion = 'Da de alta lo que sí se vende (ej. Blusa Zara / M / Negro) a partir de un producto que ya existe. Esto es lo que ve el cliente en la Tienda.'
WHERE ruta = 'tienda/venta' AND (descripcion IS NULL OR CHAR_LENGTH(descripcion) = 0);

-- 5c. Envíos se quedó sin pantallas: se borra, solo si de verdad está vacío.
DELETE FROM menu
WHERE nombre = 'Envíos'
  AND NOT EXISTS (SELECT 1 FROM submenu WHERE submenu.menu_id = menu.id);

SET SQL_SAFE_UPDATES = @safe_updates_antes;

-- ============================================================
-- VERIFICACIÓN
-- ============================================================
-- 1) Columnas nuevas -> 2 filas.
-- SELECT COLUMN_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'submenu' AND COLUMN_NAME IN ('quien_la_ve', 'en_menu');
--
-- 2) Grupos -> 12 filas, en este orden: Tienda 2, Vender 10, Pedidos y entregas 11, Dinero 12, Reportes 13,
--    Catálogo 14, Promociones y redes 15, Mensajes de clientes 16, Rifas 17, Flores eternas 18, Configuración 19, Sistema 20.
--    (Sin «Envíos», «Ventas», «Pedidos» ni «Marketing».)
-- SELECT nombre, icono, orden FROM menu ORDER BY orden;
--
-- 3) Pantallas sin grupo -> 5: Inicio 1, Favoritos 30, Chat 31, Código QR de la tienda 32, Login 33.
-- SELECT nombre, ruta, orden, quien_la_ve FROM submenu WHERE menu_id IS NULL ORDER BY orden;
--
-- 4) Quién ve qué fuera de los permisos -> TODOS: home, qr · SIN_SESION: login · SOLO_CLIENTES: chat ·
--    CON_SESION: tienda/buscar, favoritos, pedidos/mis-pedidos, flores/ramos, flores/configurar, promociones.
-- SELECT quien_la_ve, GROUP_CONCAT(ruta ORDER BY ruta) FROM submenu WHERE quien_la_ve <> 'CON_PERMISO' GROUP BY quien_la_ve;
--
-- 5) Fuera del menú -> 1 fila: ayuda-contextual.
-- SELECT ruta FROM submenu WHERE en_menu = 0;
--
-- 6) Escáner de QR: mismos roles que el Escáner del celular -> las dos columnas iguales.
-- SELECT (SELECT COUNT(*) FROM rol_submenu rs JOIN submenu s ON s.id = rs.submenu_id WHERE s.ruta = 'escaner-celular') AS con_escaner,
--        (SELECT COUNT(*) FROM rol_submenu rs JOIN submenu s ON s.id = rs.submenu_id WHERE s.ruta = 'escaner-qr') AS con_escaner_qr;
--
-- 7) El menú completo, como lo pinta el front.
-- SELECT COALESCE(m.nombre, '(suelta)') AS grupo, COALESCE(m.orden, s.orden) AS lugar, s.orden, s.nombre, s.ruta
-- FROM submenu s LEFT JOIN menu m ON m.id = s.menu_id WHERE s.en_menu = 1 ORDER BY lugar, s.orden;
--
-- Después de correrla hay que volver a entrar (los permisos viajan en el JWT).
