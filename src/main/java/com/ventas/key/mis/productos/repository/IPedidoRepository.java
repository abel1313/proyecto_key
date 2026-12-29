package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.Pedido;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface IPedidoRepository extends BaseRepository<Pedido,Integer>{

    /** Bloquea el pedido para cambiarle el estado (cancelar, quitar articulos): dos cancelaciones a la vez no pueden devolver el stock dos veces. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT p FROM Pedido p WHERE p.id = :id")
    java.util.Optional<Pedido> findByIdWithLock(@org.springframework.data.repository.query.Param("id") Integer id);

    List<Pedido> findByEstadoPedidoAndFechaRecogidaIsNotNullAndFechaRecogidaLessThanEqual(
            String estadoPedido, LocalDate fecha);

    /**
     * Pedidos Pendiente sin entregar que ya pasaron el mes de respaldo (A4 de {@code hexagonal/pedidoatrasado}): su fecha
     * de recogida, o la fecha en que se hicieron si no tienen, es {@code fechaBaseLimite} o antes.
     */
    @Query("SELECT p FROM Pedido p WHERE p.estadoPedido = 'Pendiente' AND p.entregado = false"
            + " AND ((p.fechaRecogida IS NOT NULL AND p.fechaRecogida <= :fechaBaseLimite)"
            + " OR (p.fechaRecogida IS NULL AND p.fechaPedido <= :fechaBaseLimite))")
    List<Pedido> pendientesQuePasaronElMes(@org.springframework.data.repository.query.Param("fechaBaseLimite") LocalDate fechaBaseLimite);

    // "Entregas por zona" (2026-09-04): pedidos pendientes de una zona real (no "recoger en
    // tienda") dentro de la semana de pedido -- excluye ramos de flores, que tienen su propio
    // flujo de fecha/hora por pedido (RamoPedidoDetalle), no se agrupan por viaje semanal.
    //
    // 2026-09-15: se agrego APARTADO. Antes solo listaba 'Pendiente' y el dueno reporto que los
    // pedidos que el levanta NUNCA salian aqui. El motivo: 'Pendiente' lo pone el checkout de la
    // tienda (el cliente pidiendo desde su cuenta), pero cuando el dueno toma un pedido en el EN
    // VIVO lo captura por Venta directa anotando nombre, zona y fecha, y lo marca APARTADO --
    // porque en este negocio APARTADO significa "esto se lo entrego despues", que es justo lo que
    // arma el viaje de zona. Venta directa nunca guarda 'Pendiente' (los de credito quedan con su
    // propio tipo y los de contado en 'Entregado'), asi que el filtro los dejaba fuera a todos.
    //
    // Se dejan FUERA a proposito 'Entregado' (ya se entrego o se pago y se llevo en el momento) y
    // 'cancelado'. Esta consulta solo AMPLIA lo que ve la pantalla: no toca ventas, reportes,
    // dashboard ni el auto-cancelador (ese usa su propio metodo con 'Pendiente' literal).
    @Query("SELECT p FROM Pedido p WHERE p.lugarEntrega.id = :lugarEntregaId " +
           "AND p.entregado = false AND LOWER(p.estadoPedido) <> 'cancelado' " +
           "AND p.fechaPedido BETWEEN :desde AND :hasta " +
           "AND NOT EXISTS (SELECT 1 FROM RamoPedidoDetalle r WHERE r.pedido = p)")
    List<Pedido> findPendientesDeZonaEnRango(@Param("lugarEntregaId") Integer lugarEntregaId,
                                              @Param("desde") LocalDate desde,
                                              @Param("hasta") LocalDate hasta);

    // APARTADO = el producto NO se entrega hasta pagarse completo (a diferencia de FIADO,
    // que ya se entregó y solo queda pendiente el cobro) — por eso "pendiente de entregar"
    // solo cuenta APARTADO activos, no FIADO.
    @Query("SELECT COUNT(p) FROM Pedido p WHERE p.tipoPedido = 'APARTADO' AND p.estadoPedido = 'APARTADO'")
    long countPendientesEntregar();

    @Query("SELECT COUNT(p) FROM Pedido p WHERE p.estadoPedido IN ('APARTADO', 'FIADO')")
    long countCreditosActivos();

    @Query("SELECT COALESCE(SUM(p.totalPedido - p.totalPagado), 0) FROM Pedido p " +
           "WHERE p.estadoPedido IN ('APARTADO', 'FIADO')")
    Double sumMontoPorCobrar();

    @Query(value = """
        SELECT
            COALESCE(SUM(CASE WHEN p.estado_pedido = 'Entregado' THEN 1 ELSE 0 END), 0),
            COALESCE(SUM(CASE WHEN p.motivo_cancelacion IN ('TIMEOUT', 'NO_SE_PRESENTO') THEN 1 ELSE 0 END), 0),
            COALESCE((
                SELECT SUM(dp.cantidad)
                FROM detalle_pedidos dp
                INNER JOIN pedidos p2 ON p2.id = dp.pedido_id
                WHERE (
                    -- Pedido normal entregado en ese mes
                    (p2.tipo_pedido NOT IN ('APARTADO','FIADO') AND p2.estado_pedido = 'Entregado'
                     AND DATE_FORMAT(p2.fecha_pedido, '%Y-%m') = :mes)
                    OR
                    -- Crédito: contar en el mes que se liquidó
                    (p2.tipo_pedido IN ('APARTADO','FIADO') AND p2.estado_pedido = 'PAGADO'
                     AND :mes = (SELECT DATE_FORMAT(MAX(ap.fecha_pago), '%Y-%m')
                                 FROM abono_pedido ap WHERE ap.pedido_id = p2.id))
                )
                AND ((:sinRegistro = FALSE AND p2.cliente_id = :clienteId)
                  OR (:sinRegistro = TRUE  AND p2.cliente_sin_registro_id = :clienteId))
            ), 0)
        FROM pedidos p
        WHERE (:sinRegistro = FALSE AND p.cliente_id = :clienteId)
           OR (:sinRegistro = TRUE  AND p.cliente_sin_registro_id = :clienteId)
    """, nativeQuery = true)
    List<Object[]> calcularScore(@Param("clienteId") Integer clienteId,
                                @Param("sinRegistro") boolean sinRegistro,
                                @Param("mes") String mes);



    @Query(value = """
    SELECT 
      JSON_OBJECT(
        'cliente', JSON_OBJECT(
        'id', c.id,
        'nombreCliente', IF(c.activo = 0, 'Cliente dado de baja', c.nombre_persona),
        'correoElectronico', c.correo_electronico,
        'numeroTelefonico', c.numero_telefonico\s
        ),
        'pedido', JSON_OBJECT(
          'id', p.id,
          'fecha_pedido', DATE_FORMAT(COALESCE(p.fecha_hora_registro, p.fecha_pedido), '%d/%m/%Y %H:%i'),
          'estado_pedido', p.estado_pedido,
          'tipoPedido', p.tipo_pedido,
          'totalPagado', p.total_pagado,

          'entregado', IF(p.entregado = 1, CAST('true' AS JSON), CAST('false' AS JSON)),
          'detalles', JSON_ARRAYAGG(
            JSON_OBJECT(
              'producto', dp.producto_id,
              'cantidad', dp.cantidad,
              'precio_unitario', dp.precio_unitario,
              'sub_total', dp.sub_total
            )
          )
        )
      ) AS pedido_json
    FROM pedidos p
    INNER JOIN detalle_pedidos dp ON p.id = dp.pedido_id
    INNER JOIN clientes c ON c.id = p.cliente_id
    WHERE c.id = :id
    GROUP BY p.id, p.fecha_pedido, p.estado_pedido, c.id
    ORDER BY p.fecha_pedido DESC
    """, nativeQuery = true)
    List<String> findPedidoPorId(@Param("id") int id, Pageable pegable);



    @Query(value = """
    SELECT 
      JSON_OBJECT(
        'cliente', JSON_OBJECT(
        'id', c.id,
        'nombreCliente', IF(c.activo = 0, 'Cliente dado de baja', c.nombre_persona),
        'correoElectronico', c.correo_electronico,
        'numeroTelefonico', c.numero_telefonico\s
        ),
        'pedido', JSON_OBJECT(
          'id', p.id,
          'fecha_pedido', DATE_FORMAT(COALESCE(p.fecha_hora_registro, p.fecha_pedido), '%d/%m/%Y %H:%i'),
          'estado_pedido', p.estado_pedido,
          'tipoPedido', p.tipo_pedido,
          'totalPagado', p.total_pagado,

          'entregado', IF(p.entregado = 1, CAST('true' AS JSON), CAST('false' AS JSON)),
          'detalles', JSON_ARRAYAGG(
            JSON_OBJECT(
                              'nombre_producto', pro.nombre,
              'producto', dp.producto_id,
              'cantidad', dp.cantidad,
              'precio_unitario', dp.precio_unitario,
              'sub_total', dp.sub_total
            )
          )
        )
      ) AS pedido_json
    FROM pedidos p
    INNER JOIN detalle_pedidos dp ON p.id = dp.pedido_id
    INNER JOIN clientes c ON c.id = p.cliente_id
                INNER JOIN producto pro
        on pro.id = dp.producto_id 
    WHERE c.id = :id
    GROUP BY p.id, p.fecha_pedido, p.estado_pedido, c.id
    ORDER BY p.fecha_pedido DESC
    """, nativeQuery = true)
    Page<String> findPedidoPorId2(@Param("id") int id, Pageable pegable);


    @Query(value = """
    SELECT 
      JSON_OBJECT(
        'cliente', JSON_OBJECT(
        'id', c.id,
        'nombreCliente', IF(c.activo = 0, 'Cliente dado de baja', c.nombre_persona),
        'correoElectronico', c.correo_electronico,
        'numeroTelefonico', c.numero_telefonico\s
        ),
        'pedido', JSON_OBJECT(
          'id', p.id,
          'fecha_pedido', DATE_FORMAT(COALESCE(p.fecha_hora_registro, p.fecha_pedido), '%d/%m/%Y %H:%i'),
          'estado_pedido', p.estado_pedido,
          'tipoPedido', p.tipo_pedido,
          'totalPagado', p.total_pagado,

          'entregado', IF(p.entregado = 1, CAST('true' AS JSON), CAST('false' AS JSON)),
          'detalles', JSON_ARRAYAGG(
            JSON_OBJECT(
              'nombre_producto', pro.nombre,
              'producto', dp.producto_id,
              'cantidad', dp.cantidad,
              'precio_unitario', dp.precio_unitario,
              'sub_total', dp.sub_total
            )
          )
        )
      ) AS pedido_json
    FROM pedidos p
    INNER JOIN detalle_pedidos dp ON p.id = dp.pedido_id
    INNER JOIN clientes c ON c.id = p.cliente_id
        INNER JOIN producto pro
        on pro.id = dp.producto_id 
    WHERE c.id = :idCliente and p.id = :idPedido
    GROUP BY p.id, p.fecha_pedido, p.estado_pedido, c.id
    ORDER BY p.fecha_pedido DESC
    """, nativeQuery = true)
    Page<String> pediodPorId(@Param("idPedido") int idPedido,@Param("idCliente") int idCliente, Pageable pegable);

    // El COALESCE pone al cliente SIN REGISTRO primero. Una venta de mostrador guarda dos
    // clientes en el pedido: cliente_id con la cuenta del admin que atendio (el pedido necesita
    // una) y cliente_sin_registro_id con la persona real que compro. Con el orden al reves, el
    // nombre del admin nunca era null y ganaba siempre: la card mostraba al admin como
    // comprador de todas las ventas de mostrador (2026-09-22). nombre_receptor entra como
    // ultimo recurso antes de caer en la cuenta del admin, para los pedidos viejos que se
    // cargaron sin cliente sin registro.
    //
    // Unir pedidos (2026-09-23): de un grupo activo solo sale el pedido titular, que en la card
    // muestra el total de todos. Los demas se esconden, salvo que se busquen por su numero
    // exacto, para poder abrirlos. Mismo filtro en buscarTodosLosPedidos.
    @Query(value = """
    SELECT
      JSON_OBJECT(
        'cliente', JSON_OBJECT(
          'id',                COALESCE(csr.id, c.id),
          'nombreCliente',     IF(p.datos_visibles = 'CLIENTE', COALESCE(csr.nombre_persona, IF(c.activo = 0, 'Cliente dado de baja', c.nombre_persona)), COALESCE(csr.nombre_persona, NULLIF(TRIM(p.nombre_receptor), ''), IF(c.activo = 0, 'Cliente dado de baja', c.nombre_persona))),
          'correoElectronico', IF(csr.id IS NOT NULL, csr.correo_electronico, c.correo_electronico),
          'numeroTelefonico',  IF(csr.id IS NOT NULL, csr.numero_telefonico, c.numero_telefonico),
          'sinRegistro',       csr.id IS NOT NULL
        ),
        'pedido', JSON_OBJECT(
          'id', p.id,
          'fecha_pedido', DATE_FORMAT(COALESCE(p.fecha_hora_registro, p.fecha_pedido), '%d/%m/%Y %H:%i'),
          'estado_pedido', p.estado_pedido,
          'tipoPedido', p.tipo_pedido,
          'totalPagado', p.total_pagado,

          'entregado', IF(p.entregado = 1, CAST('true' AS JSON), CAST('false' AS JSON)),
          'nombreReceptor', p.nombre_receptor,
          'datosVisibles', p.datos_visibles,
          'lugarEntregaId', le.id,
          'lugarEntregaNombre', le.nombre,
          'urlFacebook', p.url_facebook,
          'fechaEntrega', DATE_FORMAT(p.fecha_recogida, '%Y-%m-%d'),
          'horaEntrega', p.hora_recogida,
          'recogeEnLocal', IF(le.id IS NULL OR le.es_recoger_en_tienda = 1, CAST('true' AS JSON), CAST('false' AS JSON)),
          'detalles', JSON_ARRAYAGG(
            JSON_OBJECT(
              'nombre_producto', pro.nombre,
              'producto', dp.producto_id,
              'cantidad', dp.cantidad,
              'precio_unitario', dp.precio_unitario,
              'sub_total', dp.sub_total
            )
          )
        )
      ) AS pedido_json
    FROM pedidos p
    INNER JOIN detalle_pedidos dp ON p.id = dp.pedido_id
    LEFT  JOIN clientes c              ON c.id   = p.cliente_id
    LEFT  JOIN clientes_sin_registro csr ON csr.id = p.cliente_sin_registro_id
    LEFT  JOIN lugares_entrega le      ON le.id  = p.lugar_entrega_id
    INNER JOIN producto pro ON pro.id = dp.producto_id
    WHERE (c.nombre_persona     LIKE CONCAT('%', :buscar, '%')
       OR c.correo_electronico LIKE CONCAT('%', :buscar, '%')
       OR c.numero_telefonico  LIKE CONCAT('%', :buscar, '%')
       OR csr.nombre_persona   LIKE CONCAT('%', :buscar, '%')
       OR csr.numero_telefonico LIKE CONCAT('%', :buscar, '%')
       OR (:buscar REGEXP '^[0-9]+$' AND p.id = CAST(:buscar AS UNSIGNED)))
      AND (:lugarEntregaId IS NULL OR p.lugar_entrega_id = :lugarEntregaId)
      AND (:sinFiltroTipo = TRUE OR p.tipo_pedido IN (:tipoPedido))
      AND (:sinFiltroEstado = TRUE OR UPPER(p.estado_pedido) IN (:estadoPedido))
      AND (NOT EXISTS (SELECT 1 FROM grupo_pedido_miembro gm
                       INNER JOIN grupo_pedido g ON g.id = gm.grupo_id
                       WHERE gm.pedido_id = p.id AND g.activo = 1 AND g.pedido_titular_id <> p.id)
           OR (:buscar REGEXP '^[0-9]+$' AND p.id = CAST(:buscar AS UNSIGNED)))
    GROUP BY p.id, p.fecha_pedido, p.estado_pedido, c.id, csr.id, le.id, le.nombre
    ORDER BY p.fecha_pedido DESC
    """, nativeQuery = true)
    Page<String> buscarPedidosPorCliente(@Param("buscar") String buscar,
                                          @Param("lugarEntregaId") Integer lugarEntregaId,
                                          @Param("sinFiltroTipo") boolean sinFiltroTipo,
                                          @Param("tipoPedido") List<String> tipoPedido,
                                          @Param("sinFiltroEstado") boolean sinFiltroEstado,
                                          @Param("estadoPedido") List<String> estadoPedido,
                                          Pageable pegable);


    // Elegibilidad de rifa por mes: cualquiera que haya comprado ese mes entra,
    // sin importar si tiene correo o telefono registrado.
    //
    // El COALESCE pone al cliente SIN REGISTRO primero, no al registrado. Una venta de
    // mostrador guarda dos: cliente_id con la cuenta del admin que atendio (el pedido necesita
    // una) y cliente_sin_registro_id con la persona real. Al reves, el nombre del admin nunca
    // era null y ganaba siempre, asi que el admin entraba al sorteo por cada venta que hacia y
    // el cliente que compro quedaba afuera (2026-09-22).
    @Query(value = """
        SELECT DISTINCT
            COALESCE(csr.id, c.id)                                           AS clientePedidoId,
            COALESCE(csr.nombre_persona, IF(c.activo = 0, 'Cliente dado de baja', c.nombre_persona))                   AS nombre,
            IF(csr.id IS NOT NULL, csr.numero_telefonico, c.numero_telefonico)             AS telefono,
            IF(csr.id IS NOT NULL, csr.correo_electronico, c.correo_electronico)           AS correo,
            csr.id IS NOT NULL                                               AS sinRegistro
        FROM pedidos p
        LEFT  JOIN clientes c              ON c.id   = p.cliente_id
        LEFT  JOIN clientes_sin_registro csr ON csr.id = p.cliente_sin_registro_id
        WHERE (
            -- Pedido normal: usar fecha del pedido
            (p.tipo_pedido NOT IN ('APARTADO','FIADO') AND DATE_FORMAT(p.fecha_pedido, '%Y-%m') = :mes)
            OR
            -- Crédito: contar en el mes en que se liquidó (último abono)
            (p.tipo_pedido IN ('APARTADO','FIADO') AND p.estado_pedido = 'PAGADO'
             AND :mes = (SELECT DATE_FORMAT(MAX(ap.fecha_pago), '%Y-%m')
                         FROM abono_pedido ap WHERE ap.pedido_id = p.id))
        )
        ORDER BY nombre
    """, nativeQuery = true)
    List<Object[]> findClientesUnicosPorMes(@Param("mes") String mes);

    @Query(value = """
        SELECT DISTINCT
            COALESCE(csr.id, c.id)                                           AS clientePedidoId,
            COALESCE(csr.nombre_persona, IF(c.activo = 0, 'Cliente dado de baja', c.nombre_persona))                   AS nombre,
            IF(csr.id IS NOT NULL, csr.numero_telefonico, c.numero_telefonico)             AS telefono,
            IF(csr.id IS NOT NULL, csr.correo_electronico, c.correo_electronico)           AS correo,
            csr.id IS NOT NULL                                               AS sinRegistro
        FROM pedidos p
        LEFT  JOIN clientes c              ON c.id   = p.cliente_id
        LEFT  JOIN clientes_sin_registro csr ON csr.id = p.cliente_sin_registro_id
        WHERE (p.cliente_id IS NOT NULL OR p.cliente_sin_registro_id IS NOT NULL)
          AND (p.tipo_pedido NOT IN ('APARTADO','FIADO') OR p.estado_pedido = 'PAGADO')
        ORDER BY nombre
    """, nativeQuery = true)
    List<Object[]> findTodosClientesConCompras();


    @Query(value = """
    SELECT
      JSON_OBJECT(
        'cliente', JSON_OBJECT(
          'id',                COALESCE(csr.id, c.id),
          'nombreCliente',     IF(p.datos_visibles = 'CLIENTE', COALESCE(csr.nombre_persona, IF(c.activo = 0, 'Cliente dado de baja', c.nombre_persona)), COALESCE(csr.nombre_persona, NULLIF(TRIM(p.nombre_receptor), ''), IF(c.activo = 0, 'Cliente dado de baja', c.nombre_persona))),
          'correoElectronico', IF(csr.id IS NOT NULL, csr.correo_electronico, c.correo_electronico),
          'numeroTelefonico',  IF(csr.id IS NOT NULL, csr.numero_telefonico, c.numero_telefonico),
          'sinRegistro',       csr.id IS NOT NULL
        ),
        'pedido', JSON_OBJECT(
          'id', p.id,
          'fecha_pedido', DATE_FORMAT(COALESCE(p.fecha_hora_registro, p.fecha_pedido), '%d/%m/%Y %H:%i'),
          'estado_pedido', p.estado_pedido,
          'tipoPedido', p.tipo_pedido,
          'totalPagado', p.total_pagado,

          'entregado', IF(p.entregado = 1, CAST('true' AS JSON), CAST('false' AS JSON)),
          'nombreReceptor', p.nombre_receptor,
          'datosVisibles', p.datos_visibles,
          'lugarEntregaId', le.id,
          'lugarEntregaNombre', le.nombre,
          'urlFacebook', p.url_facebook,
          'fechaEntrega', DATE_FORMAT(p.fecha_recogida, '%Y-%m-%d'),
          'horaEntrega', p.hora_recogida,
          'recogeEnLocal', IF(le.id IS NULL OR le.es_recoger_en_tienda = 1, CAST('true' AS JSON), CAST('false' AS JSON)),
          'detalles', JSON_ARRAYAGG(
            JSON_OBJECT(
              'nombre_producto', pro.nombre,
              'producto', dp.producto_id,
              'cantidad', dp.cantidad,
              'precio_unitario', dp.precio_unitario,
              'sub_total', dp.sub_total
            )
          )
        )
      ) AS pedido_json
    FROM pedidos p
    INNER JOIN detalle_pedidos dp ON p.id = dp.pedido_id
    LEFT  JOIN clientes c              ON c.id   = p.cliente_id
    LEFT  JOIN clientes_sin_registro csr ON csr.id = p.cliente_sin_registro_id
    LEFT  JOIN lugares_entrega le      ON le.id  = p.lugar_entrega_id
    INNER JOIN producto pro ON pro.id = dp.producto_id
    WHERE (:lugarEntregaId IS NULL OR p.lugar_entrega_id = :lugarEntregaId)
      AND (:sinFiltroTipo = TRUE OR p.tipo_pedido IN (:tipoPedido))
      AND (:sinFiltroEstado = TRUE OR UPPER(p.estado_pedido) IN (:estadoPedido))
      AND NOT EXISTS (SELECT 1 FROM grupo_pedido_miembro gm
                      INNER JOIN grupo_pedido g ON g.id = gm.grupo_id
                      WHERE gm.pedido_id = p.id AND g.activo = 1 AND g.pedido_titular_id <> p.id)
    GROUP BY p.id, p.fecha_pedido, p.estado_pedido, c.id, csr.id, le.id, le.nombre
    ORDER BY p.fecha_pedido DESC
    """, nativeQuery = true)
    Page<String> buscarTodosLosPedidos(@Param("lugarEntregaId") Integer lugarEntregaId,
                                        @Param("sinFiltroTipo") boolean sinFiltroTipo,
                                        @Param("tipoPedido") List<String> tipoPedido,
                                        @Param("sinFiltroEstado") boolean sinFiltroEstado,
                                        @Param("estadoPedido") List<String> estadoPedido,
                                        Pageable pegable);



    /**
     * Ids de los pedidos que se pueden unir con uno de forma de cobro {@code tipo} (grupopedido,
     * buscador de "Unir pedidos"): misma forma de cobro, no cancelados, no cobrados de contado y
     * fuera de cualquier grupo activo. Numero: empieza con lo escrito. Texto: nombre del cliente, el de
     * la cuenta o el que se escribio en la venta (nombre del receptor), que es el que enseña la card
     * (2026-10-13: antes no buscaba por este ultimo y no aparecia lo que se escribio en la venta).
     */
    @Query(value = """
        SELECT p.id FROM pedidos p
        LEFT JOIN clientes c ON c.id = p.cliente_id
        LEFT JOIN clientes_sin_registro csr ON csr.id = p.cliente_sin_registro_id
        WHERE COALESCE(p.tipo_pedido, 'NORMAL') = :tipo
          AND COALESCE(p.estado_pedido, '') NOT IN ('cancelado', 'Entregado')
          AND p.id <> :excluir
          AND NOT EXISTS (SELECT 1 FROM grupo_pedido_miembro m JOIN grupo_pedido g ON g.id = m.grupo_id
                          WHERE g.activo = 1 AND m.pedido_id = p.id)
          AND (:buscar = ''
               OR (:buscar REGEXP '^[0-9]+$' AND CAST(p.id AS CHAR) LIKE CONCAT(:buscar, '%'))
               OR c.nombre_persona LIKE CONCAT('%', :buscar, '%')
               OR csr.nombre_persona LIKE CONCAT('%', :buscar, '%')
               OR p.nombre_receptor LIKE CONCAT('%', :buscar, '%'))
        ORDER BY p.id DESC
        """,
        countQuery = """
        SELECT COUNT(*) FROM pedidos p
        LEFT JOIN clientes c ON c.id = p.cliente_id
        LEFT JOIN clientes_sin_registro csr ON csr.id = p.cliente_sin_registro_id
        WHERE COALESCE(p.tipo_pedido, 'NORMAL') = :tipo
          AND COALESCE(p.estado_pedido, '') NOT IN ('cancelado', 'Entregado')
          AND p.id <> :excluir
          AND NOT EXISTS (SELECT 1 FROM grupo_pedido_miembro m JOIN grupo_pedido g ON g.id = m.grupo_id
                          WHERE g.activo = 1 AND m.pedido_id = p.id)
          AND (:buscar = ''
               OR (:buscar REGEXP '^[0-9]+$' AND CAST(p.id AS CHAR) LIKE CONCAT(:buscar, '%'))
               OR c.nombre_persona LIKE CONCAT('%', :buscar, '%')
               OR csr.nombre_persona LIKE CONCAT('%', :buscar, '%')
               OR p.nombre_receptor LIKE CONCAT('%', :buscar, '%'))
        """,
        nativeQuery = true)
    Page<Integer> candidatosParaUnir(@Param("tipo") String tipo,
                                     @Param("excluir") Integer excluir,
                                     @Param("buscar") String buscar,
                                     Pageable pageable);
}
