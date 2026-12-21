package com.ventas.key.hexagonal.dineroporfecha.dominio.modelo;

import java.math.BigDecimal;

/** Lo que entró en todo el periodo con una forma de pago. */
public record EntradaPorForma(String forma, int movimientos, BigDecimal monto, BigDecimal comision) {
}
