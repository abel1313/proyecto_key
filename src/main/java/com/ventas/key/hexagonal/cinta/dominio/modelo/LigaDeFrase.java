package com.ventas.key.hexagonal.cinta.dominio.modelo;

/**
 * [Hexagonal: Domain] Java puro. La promoción de la que depende una frase de la cinta. Sin liga ({@link #NINGUNA}) la frase se ve
 * siempre que esté encendida, como hasta ahora; con liga, solo mientras esa promoción esté activa.
 */
public record LigaDeFrase(TipoDePromocion tipo, Integer promocionId) {

    public static final LigaDeFrase NINGUNA = new LigaDeFrase(null, null);

    /** Arma la liga con lo que guarda la tabla: a lo más una de las dos columnas trae valor. */
    public static LigaDeFrase desdeColumnas(Integer campanaId, Integer descuentoPorCantidadId) {
        if (campanaId != null && descuentoPorCantidadId != null) {
            throw new com.ventas.key.hexagonal.cinta.dominio.excepcion.FraseDeCintaInvalidaException(
                    "Una frase se liga a la campaña o a un descuento por cantidad, no a los dos.");
        }
        if (campanaId != null) {
            return new LigaDeFrase(TipoDePromocion.CAMPANA, campanaId);
        }
        if (descuentoPorCantidadId != null) {
            return new LigaDeFrase(TipoDePromocion.DESCUENTO_POR_CANTIDAD, descuentoPorCantidadId);
        }
        return NINGUNA;
    }

    public boolean estaLigada() {
        return tipo != null && promocionId != null;
    }

    public boolean esDescuentoPorCantidad() {
        return tipo == TipoDePromocion.DESCUENTO_POR_CANTIDAD && promocionId != null;
    }
}
