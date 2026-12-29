package com.ventas.key.hexagonal.carritoguardado.dominio.excepcion;

/**
 * [Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>El controller la devuelve como 404.
 */
public class CarritoGuardadoNoEncontradoException extends RuntimeException {

    public CarritoGuardadoNoEncontradoException(int carritoId) {
        super("No existe el carrito guardado " + carritoId);
    }
}
