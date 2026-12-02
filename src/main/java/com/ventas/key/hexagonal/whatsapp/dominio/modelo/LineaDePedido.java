package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Una línea ya validada: el artículo existe y el precio salió de la base, no del modelo.
 *
 * @param precioUnitario precio con el que se cobra hoy (el que se manda al servicio de ventas, que decide el de campaña)
 * @param precioCampana  solo para MOSTRAR: el precio de campaña que le toca a quien ya cumplió la meta (null = no aplica)
 * @param codigoBarras   solo para MOSTRAR en el resumen (null si el artículo no tiene)
 * @param precioNormal   solo para MOSTRAR: el precio normal si el artículo se vende con descuento propio (null = no tiene)
 */
public record LineaDePedido(int articuloId, String nombre, int cantidad, double precioUnitario, Double precioCampana, String codigoBarras,
                            Double precioNormal) {

    public LineaDePedido(int articuloId, String nombre, int cantidad, double precioUnitario) {
        this(articuloId, nombre, cantidad, precioUnitario, null, null, null);
    }

    public LineaDePedido(int articuloId, String nombre, int cantidad, double precioUnitario, Double precioCampana) {
        this(articuloId, nombre, cantidad, precioUnitario, precioCampana, null, null);
    }

    public LineaDePedido(int articuloId, String nombre, int cantidad, double precioUnitario, Double precioCampana, String codigoBarras) {
        this(articuloId, nombre, cantidad, precioUnitario, precioCampana, codigoBarras, null);
    }

    /** El precio «de antes» (tachado): el normal si tiene descuento propio; si no, el de venta. */
    public double precioBase() {
        return precioNormal != null && precioNormal > precioUnitario ? precioNormal : precioUnitario;
    }

    /** El precio que se le muestra como el que paga: el de campaña si le toca; si no, con el que se cobra. */
    public double precioFinal() {
        return precioCampana != null ? precioCampana : precioUnitario;
    }

    /** Lo que se cobra con el precio de venta. */
    public double subtotal() {
        return precioUnitario * cantidad;
    }

    /** Lo que se le muestra: con el precio de campaña si le toca. */
    public double subtotalMostrado() {
        return precioFinal() * cantidad;
    }
}
