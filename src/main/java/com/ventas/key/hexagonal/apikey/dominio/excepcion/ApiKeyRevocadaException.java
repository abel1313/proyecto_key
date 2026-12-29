package com.ventas.key.hexagonal.apikey.dominio.excepcion;

/** Cambiar algo en una revocada (409). */
public class ApiKeyRevocadaException extends RuntimeException {

    public ApiKeyRevocadaException() {
        super("Esta clave está revocada. Genera una nueva.");
    }
}
