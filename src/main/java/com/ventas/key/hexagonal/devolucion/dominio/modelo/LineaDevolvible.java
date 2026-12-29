package com.ventas.key.hexagonal.devolucion.dominio.modelo;

import java.math.BigDecimal;

/**
 * Una línea del pedido tal como está hoy. {@code costoUnitario} es lo que costó cada pieza: el de la línea de la venta,
 * o el costo del producto si el pedido no tiene venta. {@code promocionId} es null si la línea no es de un combo.
 * {@code precioUnitario} es el precio por pieza con el que se cobró la línea.
 */
public record LineaDevolvible(int detalleId, int varianteId, int productoId, String nombre, int cantidad, Integer promocionId,
                              BigDecimal costoUnitario, BigDecimal precioUnitario) {

    public boolean esDePromocion() {
        return promocionId != null;
    }
}
