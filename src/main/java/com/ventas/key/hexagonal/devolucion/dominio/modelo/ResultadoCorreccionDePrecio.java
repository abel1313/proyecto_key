package com.ventas.key.hexagonal.devolucion.dominio.modelo;

import java.math.BigDecimal;

/** Cómo quedó un pedido cobrado después de corregir el precio de una de sus líneas, y qué pasó con la diferencia. */
public record ResultadoCorreccionDePrecio(int pedidoId, String nombreDelArticulo, BigDecimal precioAntes, BigDecimal precioNuevo,
                                          BigDecimal totalAntes, BigDecimal totalNuevo, DineroDeLaDevolucion dinero) {
}
