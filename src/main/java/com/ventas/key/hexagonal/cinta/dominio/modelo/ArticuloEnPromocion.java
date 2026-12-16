package com.ventas.key.hexagonal.cinta.dominio.modelo;

import java.math.BigDecimal;

/** Un producto de un descuento por cantidad y el precio al que queda cada pieza al juntar el mínimo. */
public record ArticuloEnPromocion(String nombre, BigDecimal precio) {
}
