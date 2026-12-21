package com.ventas.key.hexagonal.cinta.dominio.excepcion;

/** Una regla de la frase de la cinta no se cumple. El mensaje va en palabras del dueño y se le muestra tal cual. */
public class FraseDeCintaInvalidaException extends RuntimeException {
    public FraseDeCintaInvalidaException(String mensaje) {
        super(mensaje);
    }
}
