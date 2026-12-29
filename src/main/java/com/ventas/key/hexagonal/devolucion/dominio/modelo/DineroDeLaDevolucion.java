package com.ventas.key.hexagonal.devolucion.dominio.modelo;

import java.math.BigDecimal;

/**
 * Qué pasó con el dinero que le sobró al pedido al devolver o al corregir un precio: cuánto, a dónde fue (REGRESARLO, DEJARLO_A_FAVOR o
 * NO_SE_COBRO) y en palabras.
 */
public record DineroDeLaDevolucion(BigDecimal monto, String destino, String frase) {

    /** Al corregir un precio: la diferencia nunca se le cobró al cliente, así que no sale dinero ni queda a favor. */
    public static final String NO_SE_COBRO = "NO_SE_COBRO";

    public static DineroDeLaDevolucion noSeCobro(BigDecimal diferencia) {
        return new DineroDeLaDevolucion(diferencia, NO_SE_COBRO,
                String.format("La diferencia de $%.2f no se le había cobrado: solo se corrigió lo cobrado.", diferencia));
    }

    public static DineroDeLaDevolucion ninguno() {
        return new DineroDeLaDevolucion(BigDecimal.ZERO, null, "");
    }
}
