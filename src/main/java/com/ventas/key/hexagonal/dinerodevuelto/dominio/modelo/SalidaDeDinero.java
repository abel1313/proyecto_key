package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * [Hexagonal: Domain] Java puro. Dinero que sale de la caja: se le regresó al cliente (R-D1). Los reportes lo restan
 * el día de {@code fechaHora}.
 */
public record SalidaDeDinero(BigDecimal monto, int pedidoId, String motivo, LocalDateTime fechaHora, Integer usuarioId) {

    public static final String MOTIVO_CANCELACION = "CANCELACION";

    public SalidaDeDinero {
        if (monto == null || monto.signum() <= 0) {
            throw new IllegalArgumentException("Una salida de dinero es de un monto mayor a cero");
        }
        monto = monto.setScale(2, RoundingMode.HALF_UP);
    }
}
