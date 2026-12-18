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
    /** Al editar un pedido de crédito su total quedó abajo de lo que pagó el cliente y se le regresó la diferencia (R-E1). */
    public static final String MOTIVO_DINERO_DE_MAS = "DINERO_DE_MAS";

    public SalidaDeDinero {
        if (monto == null || monto.signum() <= 0) {
            throw new IllegalArgumentException("Una salida de dinero es de un monto mayor a cero");
        }
        monto = monto.setScale(2, RoundingMode.HALF_UP);
    }
}
