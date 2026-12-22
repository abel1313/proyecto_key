package com.ventas.key.hexagonal.carritoguardado.dominio.puerto.salida;

/**
 * [Hexagonal: Driven Port] [Clean: Interface Adapter]
 *
 * <p>Mueve el stock del artículo y de su producto juntos, como una venta y su cancelación.
 */
public interface ApartarStockPort {

    /** Resta las piezas. Si el artículo o su producto no alcanzan o están deshabilitados, lanza el mismo error que la venta. */
    void apartar(int articuloId, int piezas);

    /** Suma las piezas de regreso y devuelve el stock libre que le queda al artículo. */
    int devolver(int articuloId, int piezas);

    /** Para que los listados no sigan mostrando el stock viejo. */
    void avisarQueCambioElStock();
}
