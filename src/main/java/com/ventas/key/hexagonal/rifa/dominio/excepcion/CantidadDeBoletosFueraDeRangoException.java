package com.ventas.key.hexagonal.rifa.dominio.excepcion;

/**
 * Se pidieron menos de 1 o mas del maximo de boletos de una sola vez.
 *
 * <p>[Hexagonal: Domain Exception] [Clean: Entity]</p>
 */
public class CantidadDeBoletosFueraDeRangoException extends CargaBoletosException {

    public CantidadDeBoletosFueraDeRangoException(int maximo) {
        super("La cantidad de boletos tiene que ser de 1 a " + maximo + ".");
    }
}
