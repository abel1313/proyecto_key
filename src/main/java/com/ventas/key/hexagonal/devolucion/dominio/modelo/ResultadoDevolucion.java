package com.ventas.key.hexagonal.devolucion.dominio.modelo;

import java.math.BigDecimal;

/** Cómo quedó el pedido después de la devolución. */
public record ResultadoDevolucion(int pedidoId, int piezasAlStock, int piezasDanadas, BigDecimal perdida, BigDecimal totalAntes,
                                  BigDecimal totalNuevo, DineroDeLaDevolucion dinero) {
}
