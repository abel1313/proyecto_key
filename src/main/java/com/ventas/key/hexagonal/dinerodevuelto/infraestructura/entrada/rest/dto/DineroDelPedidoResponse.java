package com.ventas.key.hexagonal.dinerodevuelto.infraestructura.entrada.rest.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Lo que necesita el diálogo de Cancelar (y el de Abonar) de un pedido.
 *
 * @param dineroAlCancelar lo que se regresa o queda a favor si se cancela hoy (0 = no hay que elegir nada)
 * @param duenoNombre a nombre de quién quedaría el saldo; nulo si el pedido no tiene datos del cliente
 * @param puedeDejarseAFavor falso en una venta de mostrador sin datos del cliente: el dinero solo se puede regresar
 * @param saldoAFavor lo que ese cliente tiene a favor hoy
 * @param disponible falso si falta la migración: el front no ofrece el saldo y la cancelación funciona como antes
 * @param dineroDeMas lo que le sobra a un pedido de crédito al que se le bajó el total después de pagarlo (R-E1); 0 = nada
 */
public record DineroDelPedidoResponse(int pedidoId, BigDecimal dineroAlCancelar, String duenoNombre, boolean puedeDejarseAFavor,
                                      BigDecimal saldoAFavor, boolean disponible, List<MovimientoResponse> movimientos,
                                      BigDecimal dineroDeMas) {

    public record MovimientoResponse(String tipo, BigDecimal monto, int pedidoId, String fechaHora, String nota) {
    }
}
