package com.ventas.key.mis.productos.models.abonos;

import java.math.BigDecimal;

/**
 * Lo que se hizo con el dinero de mas de un pedido (R-E1).
 *
 * @param destino REGRESARLO o DEJARLO_A_FAVOR
 * @param saldoAFavor lo que el cliente tiene a favor despues; nulo si se le regreso
 */
public record DineroDeMasResponse(int pedidoId, BigDecimal monto, String destino, String mensaje, BigDecimal saldoAFavor) {
}
