package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Un artículo tal como está en la base en este momento, para decidir si se puede apartar por WhatsApp.
 *
 * @param precioACobrar     el precio al que se vende hoy (el normal, o el descuento solo si el dueño lo dejó activo)
 * @param esCatalogoInterno producto «sombra» (flores eternas): nunca se vende por este canal
 * @param precioNormal      solo si el artículo se vende hoy CON DESCUENTO propio (R8): su precio normal, para mostrarlo tachado; null si no
 */
public record ArticuloParaPedido(int id, String nombre, double precioACobrar, int stock, boolean habilitado,
                                 boolean esCatalogoInterno, boolean tieneImagen, String codigoBarras, Double precioNormal) {

    /** Sin descuento propio. */
    public ArticuloParaPedido(int id, String nombre, double precioACobrar, int stock, boolean habilitado,
                              boolean esCatalogoInterno, boolean tieneImagen, String codigoBarras) {
        this(id, nombre, precioACobrar, stock, habilitado, esCatalogoInterno, tieneImagen, codigoBarras, null);
    }

    /** Sin código de barras. */
    public ArticuloParaPedido(int id, String nombre, double precioACobrar, int stock, boolean habilitado,
                              boolean esCatalogoInterno, boolean tieneImagen) {
        this(id, nombre, precioACobrar, stock, habilitado, esCatalogoInterno, tieneImagen, null, null);
    }

    /** Lo mismo que exige la tienda en línea para mostrarlo: habilitado, con stock, con imagen y no interno. */
    public boolean seOfrece() {
        return habilitado && !esCatalogoInterno && tieneImagen && stock > 0;
    }

    /** ¿Se vende hoy con descuento propio (más barato que su precio normal)? */
    public boolean conDescuento() {
        return precioNormal != null && precioNormal > precioACobrar + 0.005;
    }

    /** El precio «de antes» para mostrar tachado: el normal si tiene descuento; si no, el mismo que se cobra. */
    public double precioBase() {
        return conDescuento() ? precioNormal : precioACobrar;
    }
}
