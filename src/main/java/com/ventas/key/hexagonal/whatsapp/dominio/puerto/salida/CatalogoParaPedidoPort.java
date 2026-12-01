package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ArticuloParaPedido;

import java.util.Optional;

/** Lee un artículo tal como está en la base (precio, stock, habilitado, imagen). [Hexagonal: Driven Port] */
public interface CatalogoParaPedidoPort {

    Optional<ArticuloParaPedido> articulo(int id);

    /**
     * El artículo que se vende con ese código de barras (con o sin el «#» final), o vacío si no existe o es AMBIGUO (el producto tiene
     * varias tallas o colores a la venta: ahí decide la conversación, no el código).
     */
    Optional<ArticuloParaPedido> porCodigoDeBarras(String codigo);

    /** ¿Algún artículo de ese producto se ofrece hoy (habilitado, con stock, con imagen y no interno)? El mismo filtro de la tienda. */
    boolean productoSeOfrece(int productoId);
}
