package com.ventas.key.hexagonal.reglasnegocio.dominio.excepcion;

/**
 * [Hexagonal: dentro del hexágono] [Clean: Entities] Piden una clave que no es ninguna regla: 404.
 */
public class ReglaNoExisteException extends RuntimeException {

    public ReglaNoExisteException(String clave) {
        super("No existe la regla «" + clave + "»");
    }
}
