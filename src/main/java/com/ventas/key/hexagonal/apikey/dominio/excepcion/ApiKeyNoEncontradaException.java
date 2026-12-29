package com.ventas.key.hexagonal.apikey.dominio.excepcion;

/** La clave que se quiere administrar no existe (404). */
public class ApiKeyNoEncontradaException extends RuntimeException {

    public ApiKeyNoEncontradaException() {
        super("No existe esa clave");
    }
}
