package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Lo que se manda cuando el cliente quiere ver un artículo (regla R27): su foto con nombre, precio y código de barras. Todo sale de la
 * base; el modelo solo dice cuál artículo.
 *
 * @param codigoBarras null si el producto no tiene
 * @param urlImagen    liga pública (HTTPS) de la imagen, la que Meta descarga para mandarla
 */
public record FotoDeArticulo(String nombre, double precio, String codigoBarras, String urlImagen) {

    /** Pie de la foto: nombre, precio y, si lo hay, el código de barras (lo que el cliente usa para pedirlo). */
    public String pie() {
        StringBuilder sb = new StringBuilder(nombre == null ? "Artículo" : nombre.trim());
        sb.append("\nPrecio: ").append(TextosDePedido.dinero(precio));
        if (codigoBarras != null && !codigoBarras.isBlank()) {
            sb.append("\nCódigo de barras: ").append(codigoBarras.trim());
        }
        return sb.toString();
    }
}
