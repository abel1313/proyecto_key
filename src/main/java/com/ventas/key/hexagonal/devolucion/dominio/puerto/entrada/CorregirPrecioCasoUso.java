package com.ventas.key.hexagonal.devolucion.dominio.puerto.entrada;

import com.ventas.key.hexagonal.devolucion.dominio.modelo.ResultadoCorreccionDePrecio;

import java.math.BigDecimal;

/** Bajar el precio de una línea de un pedido ya cobrado, porque se cobró mal (pedido del dueño, 2026-12-22). */
public interface CorregirPrecioCasoUso {

    /**
     * La línea queda con el precio nuevo (fijo: el precio por cantidad ya no lo cambia), el pedido y su venta bajan, y la diferencia
     * ({@code destinoDinero}) se regresa (REGRESARLO), queda a favor (DEJARLO_A_FAVOR; vacío = a favor) o no se había cobrado
     * (NO_SE_COBRO, solo contado).
     */
    ResultadoCorreccionDePrecio corregir(int pedidoId, int detalleId, BigDecimal precioNuevo, String destinoDinero, String nota,
                                         Integer usuarioId);
}
