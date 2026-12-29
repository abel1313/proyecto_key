package com.ventas.key.hexagonal.devolucion.infraestructura.entrada.rest.dto;

import java.math.BigDecimal;

/** Corregir el precio de una línea de un pedido cobrado. {@code destinoDinero}: REGRESARLO, DEJARLO_A_FAVOR o NO_SE_COBRO. */
public record CorregirPrecioRequest(Integer detalleId, BigDecimal precioUnitario, String destinoDinero, String nota) {
}
