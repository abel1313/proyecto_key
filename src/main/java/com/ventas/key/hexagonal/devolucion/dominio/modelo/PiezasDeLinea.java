package com.ventas.key.hexagonal.devolucion.dominio.modelo;

import java.math.BigDecimal;

/** Lo que sale de una línea ya revisado contra las reglas. */
public record PiezasDeLinea(LineaDevolvible linea, int buenas, int danadas) {

    public int total() {
        return buenas + danadas;
    }

    /** Lo que se pierde por las piezas dañadas: lo que costaron. */
    public BigDecimal perdida() {
        BigDecimal costo = linea.costoUnitario() == null ? BigDecimal.ZERO : linea.costoUnitario();
        return costo.multiply(BigDecimal.valueOf(danadas));
    }
}
