package com.ventas.key.hexagonal.carritoguardado.dominio.modelo;

/**
 * [Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>Un carrito guardado nunca se borra (baja lógica): pasa de GUARDADO a RETOMADO o DESCARTADO,
 * y en los dos casos devuelve el stock que tenía apartado (R3, R4).
 */
public enum EstadoCarritoGuardado {
    /** Esperando: sus piezas están apartadas y no se pueden vender en otro carrito. */
    GUARDADO,
    /** El admin lo volvió a cargar en el carrito para venderlo: ya no aparta nada. */
    RETOMADO,
    /** El admin lo tiró: sus piezas regresaron al stock. */
    DESCARTADO
}
