package com.ventas.key.hexagonal.devolucion.dominio.modelo;

import java.math.BigDecimal;

/** Qué pasó con el dinero que le sobró al pedido al devolver: cuánto, a dónde fue (REGRESARLO o DEJARLO_A_FAVOR) y en palabras. */
public record DineroDeLaDevolucion(BigDecimal monto, String destino, String frase) {

    public static DineroDeLaDevolucion ninguno() {
        return new DineroDeLaDevolucion(BigDecimal.ZERO, null, "");
    }
}
