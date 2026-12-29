package com.ventas.key.hexagonal.precio.dominio.excepcion;

/**
 * [Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>RuntimeException: {@code ExceptionGlobal} la devuelve como 400 con este mensaje.
 */
public class PrecioInvalidoException extends RuntimeException {

    private PrecioInvalidoException(String mensaje) {
        super(mensaje);
    }

    public static PrecioInvalidoException ventaObligatoria() {
        return new PrecioInvalidoException("El precio normal es obligatorio y debe ser mayor a 0");
    }

    public static PrecioInvalidoException rebajaNegativa() {
        return new PrecioInvalidoException("El precio con descuento no puede ser negativo. Déjalo en 0 si no lleva descuento");
    }

    public static PrecioInvalidoException rebajaMayorQueVenta(double rebaja, double venta) {
        return new PrecioInvalidoException(String.format(
                "El precio con descuento ($%.2f) no puede ser mayor al normal ($%.2f). "
                        + "Si quieres cobrar más, sube el precio normal", rebaja, venta));
    }

    public static PrecioInvalidoException descuentoParaUsar(double venta) {
        return new PrecioInvalidoException(String.format(
                "Para vender este artículo con descuento, el precio con descuento tiene que ser mayor a 0 "
                        + "y menor al normal ($%.2f)", venta));
    }

    public static PrecioInvalidoException noEsNumero() {
        return new PrecioInvalidoException("El precio con descuento tiene que ser un número");
    }

    public static PrecioInvalidoException masDeDosDecimales() {
        return new PrecioInvalidoException("El precio con descuento solo puede llevar hasta dos decimales (centavos)");
    }

    /** Hotfix 2026-12-16: el descuento de un articulo, si lo lleva, tiene que ser menor al normal (lo mismo que pide el 💲). */
    public static PrecioInvalidoException descuentoNoMenorAlNormal(double venta) {
        return new PrecioInvalidoException(String.format(
                "El precio con descuento tiene que ser menor al normal ($%.2f). Déjalo vacío si no lleva descuento", venta));
    }

    /** Hotfix 2026-12-16: el 💲 no cambia el precio normal; ese se cambia al editar el producto. */
    public static PrecioInvalidoException normalNoSeCambiaAqui(double normal) {
        return new PrecioInvalidoException(String.format(
                "Aquí no se cambia el precio normal ($%.2f). Se cambia al editar el producto", normal));
    }

    public static PrecioInvalidoException articuloNoExiste(Integer varianteId) {
        return new PrecioInvalidoException("No existe el artículo " + varianteId);
    }

    public static PrecioInvalidoException productoNoExiste(Integer productoId) {
        return new PrecioInvalidoException("No existe el producto " + productoId);
    }
}
