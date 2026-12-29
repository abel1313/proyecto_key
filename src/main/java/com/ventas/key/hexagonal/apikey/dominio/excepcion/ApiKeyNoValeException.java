package com.ventas.key.hexagonal.apikey.dominio.excepcion;

/** Falta un dato o no vale (400). */
public class ApiKeyNoValeException extends RuntimeException {

    public ApiKeyNoValeException(String mensaje) {
        super(mensaje);
    }
}
