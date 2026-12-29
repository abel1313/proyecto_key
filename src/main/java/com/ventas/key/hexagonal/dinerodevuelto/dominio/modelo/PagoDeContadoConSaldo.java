package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.excepcion.DineroDevueltoException;

import java.math.BigDecimal;

/**
 * [Hexagonal: Domain] Java puro. Un pedido de contado pagado (todo o una parte) con el saldo a favor (R12).
 * <p>
 * Lo que sale del saldo no pasa del total del pedido, y con saldo lo que falta solo se cobra en efectivo o transferencia:
 * la tarjeta cobra comisión sobre toda la venta y la terminal cobraría el total, no lo que falta.
 *
 * @param total    el total del pedido
 * @param delSaldo la parte que sale del saldo a favor
 */
public record PagoDeContadoConSaldo(BigDecimal total, BigDecimal delSaldo) {

    public PagoDeContadoConSaldo {
        if (total == null || total.signum() <= 0) {
            throw new DineroDevueltoException("El total del pedido tiene que ser mayor a cero para usar el saldo a favor");
        }
        if (delSaldo == null || delSaldo.signum() <= 0) {
            throw new DineroDevueltoException("Lo que se usa del saldo a favor tiene que ser mayor a cero");
        }
        if (delSaldo.compareTo(total) > 0) {
            throw new DineroDevueltoException(String.format(
                    "Del saldo a favor no se pueden usar $%.2f en un pedido de $%.2f", delSaldo, total));
        }
    }

    /** @param restoSinTerminal la forma de pago del resto es efectivo o transferencia */
    public static PagoDeContadoConSaldo de(BigDecimal total, BigDecimal delSaldo, boolean restoSinTerminal) {
        if (!restoSinTerminal) {
            throw new DineroDevueltoException("Con el saldo a favor, lo que falta se cobra en efectivo o transferencia, no con tarjeta");
        }
        return new PagoDeContadoConSaldo(total, delSaldo);
    }

    /** Lo que se cobra en efectivo o transferencia; 0 si todo sale del saldo. */
    public BigDecimal aCobrar() {
        return total.subtract(delSaldo);
    }
}
