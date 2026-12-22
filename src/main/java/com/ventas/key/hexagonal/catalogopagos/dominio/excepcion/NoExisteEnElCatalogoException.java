package com.ventas.key.hexagonal.catalogopagos.dominio.excepcion;

/**
 * [Hexagonal: dentro del hexágono] [Clean: Entities] Piden una tarifa, un IVA, un plan o una forma de pago que no
 * existe: 404.
 */
public class NoExisteEnElCatalogoException extends RuntimeException {

    public NoExisteEnElCatalogoException(String que, int id) {
        super("No existe " + que + " " + id);
    }
}
