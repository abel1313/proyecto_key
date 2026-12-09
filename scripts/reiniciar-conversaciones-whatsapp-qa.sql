-- ============================================================================
-- WhatsApp — dejar TODAS las conversaciones en cero (SOLO QA, 2026-12-09)
--
-- Borra el historial, el estado de compra, la venta en curso y los clientes de WhatsApp, para volver a probar el bot desde cero
-- (el primer mensaje de cada número vuelve a ser «primera vez»: presentación, anuncio de campaña, contadores anti-abuso limpios).
--
-- NO toca: pedidos ya creados, artículos, stock de la tienda, clientes de la tienda ni nada que no empiece con whatsapp_.
-- La venta en curso (carrito antes del «es todo») no descuenta stock, así que borrarla no mueve inventario. Los Apartados/pedidos que el
-- bot ya haya CREADO sí se quedan (son pedidos reales de QA); si quieres borrarlos hay que hacerlo aparte, con cuidado.
--
-- SOLO EN LA BASE DE QA (inventario_key_qa). NUNCA en inventario_key (producción): ahí estarían las conversaciones de clientes reales.
-- La primera consulta muestra en qué base estás; si no dice inventario_key_qa, PARA.
--
-- Después de correrlo hay que REINICIAR el pod del back de QA: el bot guarda parte del estado en memoria (carrito mostrado,
-- confirmaciones pendientes, contadores de «no entendí», cooldowns) y la memoria no se limpia desde la base.
--
-- Respaldo antes (opcional pero recomendado):
--   mysqldump inventario_key_qa whatsapp_cliente whatsapp_mensaje whatsapp_estado_compra whatsapp_venta_en_curso > respaldo_whatsapp_qa.sql
--
-- Solo para los números ficticios del simulador (5215500000xxx) y conservar los demás (ej. tu propio WhatsApp):
-- cambia cada «WHERE 1 = 1» de abajo por el filtro indicado en su comentario.
-- ============================================================================

SELECT DATABASE() AS base_de_datos;   -- debe decir inventario_key_qa

SELECT (SELECT COUNT(*) FROM whatsapp_cliente)        AS clientes_antes,
       (SELECT COUNT(*) FROM whatsapp_mensaje)        AS mensajes_antes,
       (SELECT COUNT(*) FROM whatsapp_estado_compra)  AS estados_antes,
       (SELECT COUNT(*) FROM whatsapp_venta_en_curso) AS ventas_en_curso_antes;

START TRANSACTION;

-- Orden por llaves foráneas: primero lo que depende del cliente, al final el cliente.
-- Solo simulador: ... WHERE cliente_id IN (SELECT id FROM whatsapp_cliente WHERE telefono LIKE '5215500000%')
DELETE FROM whatsapp_mensaje        WHERE 1 = 1;
DELETE FROM whatsapp_estado_compra  WHERE 1 = 1;
DELETE FROM whatsapp_venta_en_curso WHERE 1 = 1;
-- Solo simulador: ... WHERE telefono LIKE '5215500000%'
DELETE FROM whatsapp_cliente        WHERE 1 = 1;

COMMIT;

-- Verificación: las cuatro cifras deben ser 0 (o, con el filtro del simulador, solo quedan los números que no son 5215500000xxx).
SELECT (SELECT COUNT(*) FROM whatsapp_cliente)        AS clientes_despues,
       (SELECT COUNT(*) FROM whatsapp_mensaje)        AS mensajes_despues,
       (SELECT COUNT(*) FROM whatsapp_estado_compra)  AS estados_despues,
       (SELECT COUNT(*) FROM whatsapp_venta_en_curso) AS ventas_en_curso_despues;
