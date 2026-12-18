package com.ventas.key.hexagonal.devolucion.dominio.puerto.salida;

import com.ventas.key.hexagonal.devolucion.dominio.modelo.DineroDeLaDevolucion;

/** El dinero que le sobra al pedido después de bajar su total (R-D1 / R-E1). */
public interface DineroSobranteEnDevolucionPort {

    /**
     * Si lo pagado pasa del total nuevo, la diferencia se regresa o queda a favor. Sin sobrante, {@link DineroDeLaDevolucion#ninguno()}.
     * {@code totalAntes} es el total del pedido antes de esta devolución: un contado cobrado lo pagó completo (su {@code total_pagado}
     * no siempre se guarda), así que lo que sobra es {@code totalAntes} menos el total nuevo.
     */
    DineroDeLaDevolucion resolver(int pedidoId, java.math.BigDecimal totalAntes, String destinoDinero, Integer usuarioId);
}
