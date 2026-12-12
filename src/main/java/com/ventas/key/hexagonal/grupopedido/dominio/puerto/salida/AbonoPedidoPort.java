package com.ventas.key.hexagonal.grupopedido.dominio.puerto.salida;

/**
 * Registra un abono en un pedido con el mismo camino que el abono normal.
 *
 * <p>[Hexagonal: Driven Port] [Clean: Interface Adapter]
 *
 * <p>No se reescribe el cobro: el abono normal ya valida el saldo, pasa el pedido a PAGADO y
 * crea la venta al liquidar. Dos caminos que cobran serian dos caminos que cobran distinto.
 */
public interface AbonoPedidoPort {

    /** @param pagoRef el mismo valor en todas las partes de un pago, para poder anularlo completo */
    void abonar(Integer pedidoId, long montoCentavos, String metodoPago, String nota, Integer usuarioId, String pagoRef);

    /** Sin referencia de pago: un abono suelto. Se conserva para no romper a quien ya llamaba así. */
    default void abonar(Integer pedidoId, long montoCentavos, String metodoPago, String nota, Integer usuarioId) {
        abonar(pedidoId, montoCentavos, metodoPago, nota, usuarioId, null);
    }
}
