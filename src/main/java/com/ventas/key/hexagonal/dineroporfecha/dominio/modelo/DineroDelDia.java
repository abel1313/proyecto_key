package com.ventas.key.hexagonal.dineroporfecha.dominio.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;

/** El dinero que entró y el que salió un día (regla D5: neto = entradas − salidas). */
public record DineroDelDia(LocalDate dia, BigDecimal entradas, BigDecimal salidas) {

    public BigDecimal neto() {
        return entradas.subtract(salidas);
    }
}
