package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.excepcion.DineroDevueltoException;

/**
 * [Hexagonal: Domain] Java puro. Qué pasa con el dinero de un pedido que se cancela (regla R-D1).
 */
public enum DestinoDelDinero {
    /** Se le regresa al cliente: queda una salida de dinero ese día. */
    REGRESARLO,
    /** Se queda a favor del cliente para su siguiente compra. */
    DEJARLO_A_FAVOR;

    /** Texto que manda el front; vacío o nulo = no eligió. Un valor que no existe es un error. */
    public static DestinoDelDinero desdeTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return valueOf(texto.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new DineroDevueltoException("No se entiende qué hacer con el dinero: elige regresarlo o dejarlo a favor del cliente");
        }
    }
}
