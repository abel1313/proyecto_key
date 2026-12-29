package com.ventas.key.hexagonal.dineroporfecha.dominio.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * El dinero de un periodo: cada día con movimiento (del más viejo al más nuevo) y lo que entró por forma de pago.
 * Los días sin movimiento no vienen.
 */
public record DineroDelPeriodo(LocalDate desde, LocalDate hasta, List<DineroDelDia> dias, List<EntradaPorForma> porForma) {

    public BigDecimal entradas() {
        return dias.stream().map(DineroDelDia::entradas).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal salidas() {
        return dias.stream().map(DineroDelDia::salidas).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal neto() {
        return entradas().subtract(salidas());
    }

    /** Lo que entró en un mes del periodo (cero si no hubo movimiento). */
    public BigDecimal entradasDelMes(YearMonth mes) {
        return dias.stream().filter(d -> YearMonth.from(d.dia()).equals(mes))
                .map(DineroDelDia::entradas).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
