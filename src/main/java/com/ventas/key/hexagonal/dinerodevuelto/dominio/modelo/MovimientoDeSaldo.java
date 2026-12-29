package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * [Hexagonal: Domain] Java puro. Un renglón del saldo a favor de un cliente. El saldo es la suma de sus renglones,
 * así queda el historial de dónde salió y en qué se usó cada peso.
 *
 * @param monto siempre positivo; {@link #montoConSigno()} le pone el signo del tipo
 */
public record MovimientoDeSaldo(DuenoDelSaldo dueno, TipoDeMovimiento tipo, BigDecimal monto, int pedidoId,
                                LocalDateTime fechaHora, Integer usuarioId, String nota) {

    public MovimientoDeSaldo {
        if (dueno == null || tipo == null || monto == null || monto.signum() <= 0) {
            throw new IllegalArgumentException("Un movimiento de saldo lleva dueño, tipo y un monto mayor a cero");
        }
        monto = monto.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal montoConSigno() {
        return tipo.signo() > 0 ? monto : monto.negate();
    }
}
