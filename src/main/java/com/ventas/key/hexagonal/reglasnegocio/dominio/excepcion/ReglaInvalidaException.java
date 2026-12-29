package com.ventas.key.hexagonal.reglasnegocio.dominio.excepcion;

/**
 * [Hexagonal: dentro del hexágono] [Clean: Entities] El valor nuevo no cumple la regla: el controller lo devuelve
 * como 400 con este mensaje.
 */
public class ReglaInvalidaException extends RuntimeException {

    public ReglaInvalidaException(String mensaje) {
        super(mensaje);
    }
}
