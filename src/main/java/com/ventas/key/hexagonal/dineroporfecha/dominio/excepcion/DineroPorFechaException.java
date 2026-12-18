package com.ventas.key.hexagonal.dineroporfecha.dominio.excepcion;

/** Errores del dinero por fecha. */
public class DineroPorFechaException extends RuntimeException {

    private DineroPorFechaException(String mensaje) {
        super(mensaje);
    }

    public static DineroPorFechaException fechasInvalidas() {
        return new DineroPorFechaException("La fecha inicial no puede ser después de la final");
    }
}
