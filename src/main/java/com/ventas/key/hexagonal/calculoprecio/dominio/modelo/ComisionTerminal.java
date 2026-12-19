package com.ventas.key.hexagonal.calculoprecio.dominio.modelo;

import java.math.RoundingMode;
import java.math.BigDecimal;

/**
 * [Clean: Entity] Lo que se queda la terminal de tarjeta por una forma de pago (contado, 3 meses sin intereses…): la tarifa en % del precio
 * y el IVA en % de esa tarifa. Es el catálogo que ya usa el cobro; la calculadora solo lo lee.
 */
public record ComisionTerminal(int pagosYMesesId, String descripcion, BigDecimal tarifaPct, BigDecimal ivaPct) {

    public ComisionTerminal {
        tarifaPct = tarifaPct == null ? BigDecimal.ZERO : tarifaPct;
        ivaPct = ivaPct == null ? BigDecimal.ZERO : ivaPct;
    }

    /**
     * Comisión total que se descuenta del precio cobrado: la tarifa más el IVA de esa tarifa (3.5 % con 16 % de IVA = 4.06 %), igual que al
     * registrar la venta (2026-12-19; antes se sumaban 3.5 + 16).
     */
    public BigDecimal totalPct() {
        BigDecimal ivaDeLaTarifa = tarifaPct.multiply(ivaPct).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
        return tarifaPct.add(ivaDeLaTarifa).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros();
    }
}
