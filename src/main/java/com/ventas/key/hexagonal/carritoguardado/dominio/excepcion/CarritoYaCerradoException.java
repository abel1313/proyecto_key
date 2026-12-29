package com.ventas.key.hexagonal.carritoguardado.dominio.excepcion;

import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.EstadoCarritoGuardado;

/**
 * [Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>R3/R4: el carrito ya se retomó o se descartó (por ejemplo, desde otra pestaña). El controller
 * la devuelve como 409 y el stock no se mueve dos veces.
 */
public class CarritoYaCerradoException extends RuntimeException {

    public CarritoYaCerradoException(Integer carritoId, EstadoCarritoGuardado estado) {
        super(String.format("El carrito guardado %d ya se %s: recarga la lista", carritoId,
                estado == EstadoCarritoGuardado.RETOMADO ? "retomó" : "descartó"));
    }
}
