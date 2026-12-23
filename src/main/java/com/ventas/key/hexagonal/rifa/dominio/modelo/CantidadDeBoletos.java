package com.ventas.key.hexagonal.rifa.dominio.modelo;

import com.ventas.key.hexagonal.rifa.dominio.excepcion.CantidadDeBoletosFueraDeRangoException;

/**
 * Cuantos boletos iguales se cargan de una vez desde la fila "agregar boleto" (2026-12-23).
 *
 * <p>Pedido del dueño: si una persona hizo 4 veces lo mismo en la misma publicacion, se pone
 * 4 en vez de cargar 4 filas. Cada boleto sigue siendo una fila (el sorteo no cambia); esto
 * solo dice cuantas filas iguales se crean. Sin cantidad es 1, como antes.</p>
 *
 * <p>[Hexagonal: Domain Model] [Clean: Entity]</p>
 */
public record CantidadDeBoletos(int valor) {

    /** Tope para que un error de dedo (400 en vez de 4) no llene la rifa de boletos. */
    public static final int MAXIMO = 50;

    public CantidadDeBoletos {
        if (valor < 1 || valor > MAXIMO) {
            throw new CantidadDeBoletosFueraDeRangoException(MAXIMO);
        }
    }

    /** null (no vino en la peticion) es un boleto, como antes de que existiera el campo. */
    public static CantidadDeBoletos de(Integer pedida) {
        return new CantidadDeBoletos(pedida == null ? 1 : pedida);
    }

    public static CantidadDeBoletos uno() {
        return new CantidadDeBoletos(1);
    }
}
