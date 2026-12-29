package com.ventas.key.hexagonal.precio.dominio.modelo;

import com.ventas.key.hexagonal.precio.dominio.excepcion.PrecioInvalidoException;

/**
 * R1 y R2 del README, las mismas para el precio de un producto y el de un articulo.
 *
 * <p>[Hexagonal: dentro del hexagono] [Clean: Entities]
 */
final class ReglasDePrecio {

    private ReglasDePrecio() {
    }

    /** Valida el par y devuelve el descuento normalizado (null = 0 = sin descuento). */
    static double descuentoValido(Double venta, Double rebaja) {
        if (venta == null || !Double.isFinite(venta) || venta <= 0) {
            throw PrecioInvalidoException.ventaObligatoria();
        }
        double descuento = rebaja == null ? 0.0 : rebaja;
        if (!Double.isFinite(descuento)) {
            throw PrecioInvalidoException.noEsNumero();
        }
        // Solo el descuento: el normal ya existe y puede venir de un calculo con mas decimales.
        if (masDeDosDecimales(descuento)) {
            throw PrecioInvalidoException.masDeDosDecimales();
        }
        if (descuento < 0) {
            throw PrecioInvalidoException.rebajaNegativa();
        }
        if (descuento > venta) {
            throw PrecioInvalidoException.rebajaMayorQueVenta(descuento, venta);
        }
        return descuento;
    }

    /** Centavos de mas (ej. 320.005): la pantalla solo deja dos decimales y el back tambien (2026-12-16). */
    static boolean masDeDosDecimales(double monto) {
        return Math.abs(monto * 100 - Math.rint(monto * 100)) > 1e-6;
    }

    /** Lo mas barato a lo que se puede llegar a cobrar: el descuento si hay, si no el normal. */
    static double minimoCobrable(double venta, double rebaja) {
        return rebaja > 0 ? rebaja : venta;
    }
}
