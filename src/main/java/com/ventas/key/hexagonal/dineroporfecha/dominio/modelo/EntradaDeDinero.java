package com.ventas.key.hexagonal.dineroporfecha.dominio.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Dinero que entró un día con una forma de pago, tal como lo entrega el puerto (ya sumado por día y forma).
 *
 * @param movimientos cuántas ventas de contado y abonos lo forman
 * @param comision    lo que se queda la terminal de las ventas con tarjeta (los abonos no llevan comisión)
 */
public record EntradaDeDinero(LocalDate dia, String forma, int movimientos, BigDecimal monto, BigDecimal comision) {
}
