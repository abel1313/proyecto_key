package com.ventas.key.hexagonal.carritoguardado.dominio.excepcion;

import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.CarritoGuardado;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.LineaGuardada;

/**
 * [Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>Petición inválida: el controller la devuelve como 400 con este mensaje.
 */
public class CarritoGuardadoInvalidoException extends RuntimeException {

    private CarritoGuardadoInvalidoException(String mensaje) {
        super(mensaje);
    }

    public static CarritoGuardadoInvalidoException sinArticulos() {
        return new CarritoGuardadoInvalidoException("El carrito no tiene artículos: no hay nada que guardar");
    }

    public static CarritoGuardadoInvalidoException demasiadasLineas(int lineas) {
        return new CarritoGuardadoInvalidoException(String.format(
                "El carrito trae %d artículos distintos y se guardan hasta %d", lineas, CarritoGuardado.MAX_LINEAS));
    }

    public static CarritoGuardadoInvalidoException articuloRepetido(int articuloId) {
        return new CarritoGuardadoInvalidoException("El artículo " + articuloId + " viene dos veces en el carrito");
    }

    public static CarritoGuardadoInvalidoException articuloSinId() {
        return new CarritoGuardadoInvalidoException("Una línea del carrito no dice qué artículo es");
    }

    public static CarritoGuardadoInvalidoException piezasInvalidas(int articuloId, int piezas) {
        return new CarritoGuardadoInvalidoException(String.format(
                "El artículo %d trae %d piezas: tiene que llevar al menos 1", articuloId, piezas));
    }

    public static CarritoGuardadoInvalidoException detalleNoEsObjeto(int articuloId) {
        return new CarritoGuardadoInvalidoException("El detalle del artículo " + articuloId + " tiene que ser un objeto JSON");
    }

    public static CarritoGuardadoInvalidoException detalleDemasiadoGrande(int articuloId, int caracteres) {
        return new CarritoGuardadoInvalidoException(String.format(
                "El detalle del artículo %d mide %d caracteres y el máximo es %d (sin la foto)",
                articuloId, caracteres, LineaGuardada.MAX_CARACTERES_DETALLE));
    }

    public static CarritoGuardadoInvalidoException nombreLargo(int caracteres) {
        return new CarritoGuardadoInvalidoException(String.format(
                "El nombre mide %d letras y el máximo es %d", caracteres, CarritoGuardado.MAX_CARACTERES_NOMBRE));
    }

    public static CarritoGuardadoInvalidoException notaLarga(int caracteres) {
        return new CarritoGuardadoInvalidoException(String.format(
                "La nota mide %d letras y el máximo es %d", caracteres, CarritoGuardado.MAX_CARACTERES_NOTA));
    }
}
