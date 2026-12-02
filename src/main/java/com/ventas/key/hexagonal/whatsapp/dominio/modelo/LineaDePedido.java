package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Una línea ya validada: el artículo existe y el precio salió de la base, no del modelo.
 *
 * @param precioUnitario precio de venta (el que se manda al servicio de ventas, que decide el de campaña)
 * @param precioCampana  solo para MOSTRAR: el precio de campaña que le toca a quien ya cumplió la meta (null = no aplica)
 */
public record LineaDePedido(int articuloId, String nombre, int cantidad, double precioUnitario, Double precioCampana) {

    public LineaDePedido(int articuloId, String nombre, int cantidad, double precioUnitario) {
        this(articuloId, nombre, cantidad, precioUnitario, null);
    }

    /** Lo que se cobra con el precio de venta. */
    public double subtotal() {
        return precioUnitario * cantidad;
    }

    /** Lo que se le muestra: con el precio de campaña si le toca. */
    public double subtotalMostrado() {
        return (precioCampana != null ? precioCampana : precioUnitario) * cantidad;
    }
}
