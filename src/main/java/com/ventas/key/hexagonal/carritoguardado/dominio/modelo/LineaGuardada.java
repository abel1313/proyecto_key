package com.ventas.key.hexagonal.carritoguardado.dominio.modelo;

import com.ventas.key.hexagonal.carritoguardado.dominio.excepcion.CarritoGuardadoInvalidoException;

/**
 * [Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>Una línea del carrito: qué artículo, cuántas piezas aparta, y cómo la tenía el carrito
 * (precio, "Usar" descuento, piezas con descuento...) para dejarla igual al retomarla. Ese
 * detalle lo arma el front y aquí solo se cuida su tamaño (R6); el precio se vuelve a validar
 * al vender, como en cualquier venta.
 */
public record LineaGuardada(int articuloId, int piezas, String detalleJson) {

    public static final int MAX_CARACTERES_DETALLE = 4000;

    public LineaGuardada {
        if (articuloId <= 0) {
            throw CarritoGuardadoInvalidoException.articuloSinId();
        }
        if (piezas <= 0) {
            throw CarritoGuardadoInvalidoException.piezasInvalidas(articuloId, piezas);
        }
        String detalle = detalleJson == null ? "{}" : detalleJson.trim();
        if (!detalle.startsWith("{") || !detalle.endsWith("}")) {
            throw CarritoGuardadoInvalidoException.detalleNoEsObjeto(articuloId);
        }
        if (detalle.length() > MAX_CARACTERES_DETALLE) {
            throw CarritoGuardadoInvalidoException.detalleDemasiadoGrande(articuloId, detalle.length());
        }
        detalleJson = detalle;
    }
}
