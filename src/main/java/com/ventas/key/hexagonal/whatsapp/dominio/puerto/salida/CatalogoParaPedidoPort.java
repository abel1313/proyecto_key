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

    /**
     * R34: TODAS las opciones habilitadas (no internas) de ese código de barras, para que el sistema pregunte cuál cuando son varias. Si
     * alguna se ofrece hoy (stock, foto) devuelve solo las que se ofrecen; si ninguna, devuelve una sola (para decirle al cliente el
     * motivo). Vacía si el código no existe. Por defecto, la única de {@link #porCodigoDeBarras}.
     */
    default java.util.List<ArticuloParaPedido> opcionesPorCodigoDeBarras(String codigo) {
        return porCodigoDeBarras(codigo).map(java.util.List::of).orElse(java.util.List.of());
    }

    /**
     * Fase E: los artículos que SE OFRECEN hoy (habilitados, con stock y con foto) cuyo nombre coincide con lo que escribió el cliente, con
     * tolerancia a errores de dedo; los de mejor coincidencia primero. Vacía si ninguno coincide con claridad.
     */
    default java.util.List<ArticuloParaPedido> buscarPorNombre(String termino, int max) {
        return java.util.List.of();
    }

    /**
     * C2-02: los nombres de artículos habilitados que HOY no se ofrecen (sin stock o sin foto) y que coinciden CLARAMENTE con lo que escribió el
     * cliente (todas las palabras de uno y del otro). Solo para decirle «de momento no contamos con este producto»: no se muestran ni se agregan.
     */
    default java.util.List<String> nombresQueExistenPeroNoSeOfrecen(String termino) {
        return java.util.List.of();
    }

    /** Las categorías (palabra clave) del catálogo que se ofrece hoy, en mayúsculas y sin repetir. Es lo que se le da a la IA para que traduzca lo que pide el cliente. */
    default java.util.List<String> categoriasDisponibles() {
        return java.util.List.of();
    }

    /**
     * Artículos que SE OFRECEN hoy para mostrarle al cliente una lista: dentro de la {@code categoria} (si viene) y, si viene {@code palabra},
     * primero los que la traen en el NOMBRE (con tolerancia a errores de dedo) y después los que la traen en la descripción, marca, color o presentación.
     * Sin palabra: toda la categoría. Se salta los primeros {@code desde} y devuelve hasta {@code max}.
     */
    default java.util.List<ArticuloParaPedido> buscarParaVer(String categoria, String palabra, int desde, int max) {
        return java.util.List.of();
    }

    /** Cómo es el artículo según la base (color, talla, presentación, marca, descripción), para comprobar lo que el cliente pide de él. */
    default Optional<com.ventas.key.hexagonal.whatsapp.dominio.modelo.DetalleDelArticulo> detalleDelArticulo(int id) {
        return Optional.empty();
    }

    /** ¿Algún artículo de ese producto se ofrece hoy (habilitado, con stock, con imagen y no interno)? El mismo filtro de la tienda. */
    boolean productoSeOfrece(int productoId);
}
