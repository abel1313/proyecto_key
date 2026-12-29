-- ============================================================
-- Hotfix 2026-12-17 — grupos de pedidos cuyo titular ya está cancelado
--
-- Caso de producción: el grupo de #139 (titular) y #138. Se canceló #139, pero seguía siendo el
-- titular. La lista solo saca la card del titular, así que se veía #139 con el botón Cancelar
-- apagado, mientras #138 seguía vivo, debía dinero y no tenía card propia.
--
-- Desde el hotfix (R21 de hexagonal/grupopedido/README.md) el back ya no deja un grupo así al
-- cancelar. Este script arregla los que quedaron de antes, con la misma regla:
--   * Si en el grupo queda algún pedido vivo, el más viejo pasa a pagar y recoger
--     (fecha_hora_registro; si no tiene, fecha_pedido; empate: el número más chico).
--   * Si ya no queda ninguno vivo, el grupo se deshace (activo = 0).
--   * En los dos casos se anota una línea en observaciones de cada pedido del grupo, como lo
--     hace el back.
--
-- Idempotente: solo toca grupos activos cuyo titular está cancelado; la segunda vez no encuentra
-- ninguno. Respaldo de grupo_pedido antes de correrlo en prod (ver docs/migraciones.md).
--
-- Después de correrlo, la lista de Pedidos puede tardar hasta 2 minutos en verse bien (caché);
-- para verlo al momento: Sistema → limpiar cachés.
-- ============================================================

-- 0. Antes: qué grupos se van a tocar
SELECT g.id AS grupo, g.pedido_titular_id AS titular_cancelado,
       (SELECT COUNT(*) FROM grupo_pedido_miembro m JOIN pedidos p ON p.id = m.pedido_id
         WHERE m.grupo_id = g.id AND COALESCE(p.estado_pedido, '') <> 'cancelado') AS pedidos_vivos
FROM grupo_pedido g
JOIN pedidos titular ON titular.id = g.pedido_titular_id
WHERE g.activo = 1 AND titular.estado_pedido = 'cancelado';

-- 1. Cada grupo a arreglar con su nuevo titular (NULL = ya no queda ninguno vivo)
DROP TEMPORARY TABLE IF EXISTS grupos_con_titular_cancelado;
CREATE TEMPORARY TABLE grupos_con_titular_cancelado (
    grupo_id          INT NOT NULL PRIMARY KEY,
    titular_cancelado INT NOT NULL,
    nuevo_titular     INT NULL
);

INSERT INTO grupos_con_titular_cancelado (grupo_id, titular_cancelado, nuevo_titular)
SELECT g.id, g.pedido_titular_id,
       (SELECT p.id
          FROM grupo_pedido_miembro m
          JOIN pedidos p ON p.id = m.pedido_id
         WHERE m.grupo_id = g.id
           AND COALESCE(p.estado_pedido, '') <> 'cancelado'
         ORDER BY COALESCE(p.fecha_hora_registro, TIMESTAMP(p.fecha_pedido)) IS NULL,
                  COALESCE(p.fecha_hora_registro, TIMESTAMP(p.fecha_pedido)),
                  p.id
         LIMIT 1)
FROM grupo_pedido g
JOIN pedidos titular ON titular.id = g.pedido_titular_id
WHERE g.activo = 1 AND titular.estado_pedido = 'cancelado';

-- 2. Línea en la bitácora (observaciones) de cada pedido de esos grupos
UPDATE pedidos p
JOIN grupo_pedido_miembro m ON m.pedido_id = p.id
JOIN grupos_con_titular_cancelado arreglo ON arreglo.grupo_id = m.grupo_id
SET p.observaciones = CONCAT_WS('\n', NULLIF(p.observaciones, ''),
        IF(arreglo.nuevo_titular IS NULL,
           CONCAT('[', CURDATE(), '] El pedido #', arreglo.titular_cancelado, ' que pagaba y recogía el grupo #',
                  arreglo.grupo_id, ' estaba cancelado y ya no quedaba ningún pedido vivo: el grupo se deshizo'),
           CONCAT('[', CURDATE(), '] El pedido #', arreglo.titular_cancelado, ' que pagaba y recogía el grupo #',
                  arreglo.grupo_id, ' estaba cancelado: ahora paga y recoge el cliente del pedido #',
                  arreglo.nuevo_titular)));

-- 3. Pasar el titular al pedido vivo más viejo
UPDATE grupo_pedido g
JOIN grupos_con_titular_cancelado arreglo ON arreglo.grupo_id = g.id
SET g.pedido_titular_id = arreglo.nuevo_titular
WHERE arreglo.nuevo_titular IS NOT NULL;

-- 4. Deshacer los grupos donde ya no queda ningún pedido vivo
UPDATE grupo_pedido g
JOIN grupos_con_titular_cancelado arreglo ON arreglo.grupo_id = g.id
SET g.activo = 0, g.fecha_deshecho = NOW()
WHERE arreglo.nuevo_titular IS NULL;

-- 5. Qué se hizo
SELECT arreglo.grupo_id AS grupo, arreglo.titular_cancelado, arreglo.nuevo_titular,
       IF(arreglo.nuevo_titular IS NULL, 'grupo deshecho', 'titular cambiado') AS que_se_hizo
FROM grupos_con_titular_cancelado arreglo;

DROP TEMPORARY TABLE IF EXISTS grupos_con_titular_cancelado;

-- 6. Verificación: tiene que salir 0
SELECT COUNT(*) AS grupos_activos_con_titular_cancelado
FROM grupo_pedido g
JOIN pedidos titular ON titular.id = g.pedido_titular_id
WHERE g.activo = 1 AND titular.estado_pedido = 'cancelado';
