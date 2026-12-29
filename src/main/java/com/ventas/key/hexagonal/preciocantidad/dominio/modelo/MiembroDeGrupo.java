package com.ventas.key.hexagonal.preciocantidad.dominio.modelo;

import com.ventas.key.hexagonal.preciocantidad.dominio.excepcion.GrupoDePrecioInvalidoException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro.
 *
 * <p>Un producto del grupo y el precio al que se cobra cada pieza cuando el grupo junta su mínimo. {@code nombre} y {@code precioNormal}
 * son solo para mostrar: el precio normal puede cambiar en el catálogo después de armar el grupo, así que aquí no se valida contra él (eso
 * lo hace el caso de uso al guardar, con {@link #promocionMayorQueSuPrecioNormal()}).
 *
 * @param precioNormal precio de venta del producto en el catálogo; {@code null} si no se conoce
 */
public record MiembroDeGrupo(int productoId, String nombre, BigDecimal precioPromocion, BigDecimal precioNormal) {

    public MiembroDeGrupo {
        if (precioPromocion == null || precioPromocion.signum() <= 0) {
            throw new GrupoDePrecioInvalidoException("El precio de promoción de " + (nombre == null ? "el producto " + productoId : nombre)
                    + " debe ser mayor a cero.");
        }
        precioPromocion = precioPromocion.setScale(2, RoundingMode.HALF_UP);
        precioNormal = precioNormal == null ? null : precioNormal.setScale(2, RoundingMode.HALF_UP);
    }

    /** Sin precio normal (lo que manda el front: el caso de uso lo busca en el catálogo). */
    public MiembroDeGrupo(int productoId, String nombre, BigDecimal precioPromocion) {
        this(productoId, nombre, precioPromocion, null);
    }

    /** Una «promoción» más cara que el precio normal no es promoción. Igual sí se permite: el producto suma piezas al grupo sin rebaja. */
    public boolean promocionMayorQueSuPrecioNormal() {
        return precioNormal != null && precioPromocion.compareTo(precioNormal) > 0;
    }
}
