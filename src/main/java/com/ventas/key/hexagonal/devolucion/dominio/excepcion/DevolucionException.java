package com.ventas.key.hexagonal.devolucion.dominio.excepcion;

/** Regla de la devolución que no se cumple. El mensaje va tal cual a la pantalla. */
public class DevolucionException extends RuntimeException {

    public DevolucionException(String mensaje) {
        super(mensaje);
    }
}
