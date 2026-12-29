package com.ventas.key.hexagonal.correoenviado.dominio.excepcion;

public class FiltroDeCorreosNoValeException extends RuntimeException {

    public FiltroDeCorreosNoValeException(String mensaje) {
        super(mensaje);
    }
}
