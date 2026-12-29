package com.ventas.key.hexagonal.carritoguardado.dominio.modelo;

import java.util.Map;

/**
 * [Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>El carrito que se acaba de retomar y cuántas piezas tiene ya libres cada artículo, para que
 * el carrito del navegador no deje subir la cantidad por encima del stock real.
 */
public record CarritoRetomado(CarritoGuardado carrito, Map<Integer, Integer> stockLibrePorArticulo) {

    public CarritoRetomado {
        stockLibrePorArticulo = Map.copyOf(stockLibrePorArticulo);
    }
}
