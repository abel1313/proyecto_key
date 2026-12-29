package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.excepcion.DineroDevueltoException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * [Hexagonal: Domain] Java puro. Cómo se reparte un abono entre el saldo a favor y lo que se cobra (R8).
 * <p>
 * Un abono puede salir completo del saldo, completo en efectivo o transferencia, o una parte de cada uno. Las dos partes
 * se guardan como un solo pago (se anulan juntas). Así un Apartado, que se paga completo, se puede liquidar con lo que el
 * cliente tiene a favor más lo que falte.
 *
 * @param total     lo que baja la deuda del pedido con este pago
 * @param delSaldo  la parte que sale del saldo a favor (0 si no se usa)
 */
public record AbonoConSaldo(BigDecimal total, BigDecimal delSaldo) {

    /** Forma de pago con la que se guarda la parte que sale del saldo. */
    public static final String FORMA_DE_PAGO_DEL_SALDO = "SALDO_A_FAVOR";

    public AbonoConSaldo {
        if (total == null || total.signum() <= 0) {
            throw new DineroDevueltoException("El monto del abono tiene que ser mayor a cero");
        }
        if (delSaldo == null || delSaldo.signum() < 0) {
            throw new DineroDevueltoException("Lo que se usa del saldo a favor no puede ser negativo");
        }
        if (delSaldo.compareTo(total) > 0) {
            throw new DineroDevueltoException(String.format(
                    "Del saldo a favor no se pueden usar $%.2f en un abono de $%.2f", delSaldo, total));
        }
    }

    /**
     * Arma el reparto con lo que manda la pantalla.
     *
     * @param formaDePago   SALDO_A_FAVOR = todo sale del saldo (como antes de R8)
     * @param montoConSaldo la parte del saldo cuando el resto se cobra con {@code formaDePago}; null o 0 = no se usa
     */
    public static AbonoConSaldo de(double monto, String formaDePago, Double montoConSaldo) {
        BigDecimal total = centavos(monto);
        if (FORMA_DE_PAGO_DEL_SALDO.equals(formaDePago)) {
            return new AbonoConSaldo(total, total);
        }
        return new AbonoConSaldo(total, montoConSaldo == null ? BigDecimal.ZERO : centavos(montoConSaldo));
    }

    public boolean usaSaldo() {
        return delSaldo.signum() > 0;
    }

    /** Lo que se cobra en efectivo o transferencia; 0 si todo sale del saldo. */
    public BigDecimal aCobrar() {
        return total.subtract(delSaldo);
    }

    public boolean hayQueCobrar() {
        return aCobrar().signum() > 0;
    }

    /** Tiene dos partes (saldo y cobro): se guardan con la misma referencia para anularlas juntas. */
    public boolean esMixto() {
        return usaSaldo() && hayQueCobrar();
    }

    private static BigDecimal centavos(double monto) {
        return BigDecimal.valueOf(monto).setScale(2, RoundingMode.HALF_UP);
    }
}
