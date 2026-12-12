package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.AbonoPedidoAnulado;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IAbonoAnuladoRepository extends BaseRepository<AbonoPedidoAnulado, Integer> {

    List<AbonoPedidoAnulado> findByPedidoIdOrderByFechaAnulacionDesc(Integer pedidoId);
}
