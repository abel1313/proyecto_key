package com.ventas.key.hexagonal.apikey.dominio.excepcion;

/** Nombre repetido entre las no revocadas (409). */
public class NombreDeApiKeyRepetidoException extends RuntimeException {

    public NombreDeApiKeyRepetidoException() {
        super("Ya hay una clave con ese nombre");
    }
}
