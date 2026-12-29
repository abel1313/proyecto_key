package com.ventas.key.hexagonal.grupopedido.dominio.puerto.entrada;

/**
 * Que pasa con el grupo cuando se cancela el pedido que lo paga y recoge (R21).
 *
 * <p>[Hexagonal: Driving Port] [Clean: Use Case input boundary]
 *
 * <p>Va aparte de {@link UnirPedidosCasoUso} por la misma razon que {@link ConsultarGruposCasoUso}:
 * lo llaman las cancelaciones de {@code PedidoServiceImpl} y {@code AbonoServiceImpl}, y
 * {@code UnirPedidosService} depende de esos servicios para cobrar.
 */
public interface TitularAlCancelarCasoUso {

    /**
     * Se llama justo despues de cancelar un pedido, dentro de la misma transaccion. Si el pedido era
     * el titular de un grupo activo, el pedido vivo mas viejo pasa a pagar y recoger; si ya no queda
     * ninguno vivo, el grupo se deshace. Si no era titular, o no esta en un grupo, no hace nada.
     */
    void alCancelarPedido(Integer pedidoId, Integer usuarioId);
}
