package com.ventas.key.hexagonal.dinerodevuelto.dominio.excepcion;

/** [Hexagonal: Domain] Una regla del dinero que se le regresa al cliente no se cumple. El mensaje va en palabras del dueño. */
public class DineroDevueltoException extends RuntimeException {
    public DineroDevueltoException(String mensaje) {
        super(mensaje);
    }
}
