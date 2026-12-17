package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.excepcion.DineroDevueltoException;

import java.math.BigDecimal;

/**
 * [Hexagonal: Domain] Java puro. Lo que tiene a favor un cliente.
 * R6. Nunca se usa más de lo que tiene: el saldo no queda negativo.
 */
public record SaldoAFavor(DuenoDelSaldo dueno, BigDecimal saldo) {

    public void exigirQueAlcance(BigDecimal monto) {
        if (monto == null || monto.signum() <= 0) {
            throw new DineroDevueltoException("El monto a usar del saldo a favor tiene que ser mayor a cero");
        }
        if (saldo.compareTo(monto) < 0) {
            throw new DineroDevueltoException(String.format(
                    "El cliente solo tiene $%.2f a favor y se quieren usar $%.2f", saldo, monto));
        }
    }
}
