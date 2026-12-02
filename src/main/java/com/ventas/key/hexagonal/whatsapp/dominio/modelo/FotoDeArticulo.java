package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Lo que se manda cuando el cliente quiere ver un artículo (regla R27): su foto con nombre, precio y código de barras. Todo sale de la
 * base; el modelo solo dice cuál artículo.
 *
 * @param codigoBarras  null si el producto no tiene
 * @param urlImagen     liga pública (HTTPS) de la imagen, la que Meta descarga para mandarla
 * @param precioCampana precio de campaña que le toca a ESTE cliente (ya cumplió la meta); null = se muestra solo el de venta
 */
public record FotoDeArticulo(String nombre, double precio, String codigoBarras, String urlImagen, Double precioCampana) {

    public FotoDeArticulo(String nombre, double precio, String codigoBarras, String urlImagen) {
        this(nombre, precio, codigoBarras, urlImagen, null);
    }

    public FotoDeArticulo conPrecioDeCampana(Double precioCampana) {
        return new FotoDeArticulo(nombre, precio, codigoBarras, urlImagen, precioCampana);
    }

    /** Pie de la foto: nombre, precio (igual que en el carrito) y, si lo hay, el código de barras. */
    public String pie() {
        StringBuilder sb = new StringBuilder(nombre == null ? "ARTÍCULO" : TextosDePedido.producto(nombre.trim()));
        sb.append("\nPrecio: ").append(TextosDePedido.precioMostrado(precio, precioCampana));
        if (codigoBarras != null && !codigoBarras.isBlank()) {
            sb.append("\nCódigo de barras: ").append(codigoBarras.trim());
        }
        return sb.toString();
    }
}
