package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

/**
 * [Hexagonal: Domain] Java puro. Lo que hace falta saber de un pedido para decidir qué dinero se le regresa al cancelarlo.
 *
 * <p>R1. Cuánto dinero hay en juego ({@link #dineroDelCliente()}):
 * <ul>
 *   <li>Apartado o Ir pagando: lo que ya pagó (sus abonos).</li>
 *   <li>Ir pagando que ya se llevó la mercancía y no está pagado: nada. Lo que pagó se queda con la tienda y lo que faltaba
 *       es pérdida (sección 2.3 de la doc 162); el stock no regresa.</li>
 *   <li>Contado entregado: el total, porque se cobró al entregar (es una devolución).</li>
 *   <li>Contado pendiente: nada, todavía no paga (los cobros con tarjeta se revisan antes y bloquean la cancelación).</li>
 * </ul>
 *
 * @param dueno de quién sería el saldo a favor; nulo si el pedido no tiene un cliente al que se le pueda dejar (ver el adaptador).
 */
public record PedidoACancelar(int pedidoId, String tipoPedido, String estadoPedido, boolean entregado,
                              BigDecimal totalPedido, BigDecimal totalPagado, DuenoDelSaldo dueno) {

    private static final Set<String> TIPOS_CREDITO = Set.of("APARTADO", "FIADO");

    public BigDecimal dineroDelCliente() {
        BigDecimal dinero;
        if (TIPOS_CREDITO.contains(tipoPedido)) {
            boolean irPagandoQueSeLoLlevo = "FIADO".equals(tipoPedido) && entregado && !"PAGADO".equals(estadoPedido);
            dinero = irPagandoQueSeLoLlevo ? BigDecimal.ZERO : cero(totalPagado);
        } else {
            dinero = "Entregado".equals(estadoPedido) ? cero(totalPedido) : BigDecimal.ZERO;
        }
        return dinero.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal cero(BigDecimal monto) {
        return monto == null ? BigDecimal.ZERO : monto;
    }
}
