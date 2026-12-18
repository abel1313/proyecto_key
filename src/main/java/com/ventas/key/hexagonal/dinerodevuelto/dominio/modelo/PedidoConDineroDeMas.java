package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.excepcion.DineroDevueltoException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

/**
 * [Hexagonal: Domain] Java puro. Un pedido de crédito al que, después de editarlo, le sobra dinero: su total quedó abajo de
 * lo que el cliente ya pagó (regla R-E1 de la doc 162).
 *
 * <ul>
 *   <li>R-E1.1 Solo Apartado o Ir pagando que no estén cancelados: en un contado el cobro se corrige al cambiar el pedido, y
 *       un cancelado ya repartió su dinero con la cancelación.</li>
 *   <li>R-E1.2 El dinero de más es lo pagado menos el total. Lo pagado ya viene sin el dinero de más que se sacó antes.</li>
 * </ul>
 *
 * @param totalPagado lo que el cliente ha pagado, sin lo que ya se le regresó o se le dejó a favor como dinero de más
 * @param dueno a nombre de quién quedaría el saldo; nulo si el pedido no tiene datos del cliente
 */
public record PedidoConDineroDeMas(int pedidoId, String tipoPedido, String estadoPedido, BigDecimal totalPedido,
                                   BigDecimal totalPagado, DuenoDelSaldo dueno) {

    private static final Set<String> TIPOS_CREDITO = Set.of("APARTADO", "FIADO");
    private static final BigDecimal UN_CENTAVO = new BigDecimal("0.01");

    public BigDecimal dineroDeMas() {
        if (!TIPOS_CREDITO.contains(tipoPedido) || "cancelado".equals(estadoPedido)) {
            return BigDecimal.ZERO;
        }
        BigDecimal sobra = cero(totalPagado).subtract(cero(totalPedido)).setScale(2, RoundingMode.HALF_UP);
        return sobra.compareTo(UN_CENTAVO) < 0 ? BigDecimal.ZERO : sobra;
    }

    /** Falla con un mensaje claro si no hay nada que sacar. */
    public BigDecimal exigirDineroDeMas() {
        BigDecimal sobra = dineroDeMas();
        if (sobra.signum() <= 0) {
            throw new DineroDevueltoException("Al pedido #" + pedidoId + " no le sobra dinero: lo pagado no pasa de su total");
        }
        return sobra;
    }

    private static BigDecimal cero(BigDecimal monto) {
        return monto == null ? BigDecimal.ZERO : monto;
    }
}
