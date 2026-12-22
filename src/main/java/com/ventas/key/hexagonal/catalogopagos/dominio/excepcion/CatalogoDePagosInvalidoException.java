package com.ventas.key.hexagonal.catalogopagos.dominio.excepcion;

/**
 * [Hexagonal: dentro del hexágono] [Clean: Entities] Un dato del catálogo de pagos no cumple la regla: 400.
 */
public class CatalogoDePagosInvalidoException extends RuntimeException {

    public CatalogoDePagosInvalidoException(String mensaje) {
        super(mensaje);
    }
}
