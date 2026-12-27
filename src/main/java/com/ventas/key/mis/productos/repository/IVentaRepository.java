package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.Venta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface IVentaRepository extends BaseRepository<Venta, Integer> {

    List<Venta> findByPedidoIdOrderByIdAsc(int pedidoId);

    /**
     * La venta del pedido: la primera que se registro. Lo normal es que sea la unica, pero hay pedidos que se cobraron dos veces
     * (un Ir pagando liquidado que paso a contado dejaba «Cobrar» activo) y tienen dos: con una consulta de un solo resultado,
     * su detalle, sus abonos y su cancelacion daban error.
     */
    default Optional<Venta> findByPedidoId(int pedidoId) {
        return findByPedidoIdOrderByIdAsc(pedidoId).stream().findFirst();
    }

    /** Las ventas de mas de un pedido que se cobro dos veces; vacia en los demas. Al deshacer la venta del pedido se deshacen todas. */
    default List<Venta> ventasRepetidasDelPedido(int pedidoId) {
        return findByPedidoIdOrderByIdAsc(pedidoId).stream().skip(1).toList();
    }

    Optional<Venta> findByCodigoReclamo(String codigoReclamo);

    List<Venta> findByClienteIdOrderByFechaVentaDesc(int clienteId);

    // "Devuelta" (venta cancelada tras entrega, ver PedidoServiceImpl.deletePedidoById) se excluye
    // de fecha/reportes de ingresos para que el dinero reportado no cuente algo que se regreso.
    @Query("SELECT v FROM Venta v WHERE v.fechaVenta BETWEEN :desde AND :hasta " +
           "AND v.estadoVenta <> 'Devuelta' ORDER BY v.fechaVenta DESC")
    Page<Venta> buscarPorFecha(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            Pageable pageable);

    // Object[] como tipo de retorno directo hace que Spring Data trate el metodo como
    // "collection query" (QueryMethod#isCollectionQuery mira returnedType.isArray()) y
    // convierta la List<Object[]> de una sola fila en un array que envuelve esa fila:
    // el resultado real queda anidado en result[0] en vez de venir aplanado.
    // Por eso se expone como List<Object[]> y se aplana en el metodo default.
    @Query("SELECT SUM(v.totalVenta), SUM(v.gananciaTotal), COUNT(v) FROM Venta v " +
           "WHERE v.fechaVenta BETWEEN :desde AND :hasta AND v.estadoVenta <> 'Devuelta'")
    List<Object[]> sumVentasRaw(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    default Object[] sumVentas(LocalDateTime desde, LocalDateTime hasta) {
        List<Object[]> filas = sumVentasRaw(desde, hasta);
        return filas.isEmpty() ? new Object[]{null, null, 0L} : filas.get(0);
    }

    @Query("SELECT FUNCTION('DATE', v.fechaVenta), SUM(v.totalVenta), SUM(v.gananciaTotal), COUNT(v) " +
           "FROM Venta v WHERE v.fechaVenta BETWEEN :desde AND :hasta AND v.estadoVenta <> 'Devuelta' " +
           "GROUP BY FUNCTION('DATE', v.fechaVenta) ORDER BY FUNCTION('DATE', v.fechaVenta)")
    List<Object[]> sumVentasPorDia(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);
}
