package com.ventas.key.hexagonal.devolucion.dominio.puerto.salida;

import com.ventas.key.hexagonal.devolucion.dominio.modelo.PedidoADevolver;

import java.math.BigDecimal;
import java.util.Optional;

/** El pedido, su stock y su venta, en la misma transacción de la devolución. */
public interface PedidoParaDevolverPort {

    /** El pedido con sus líneas, bloqueado hasta que termine la devolución. */
    Optional<PedidoADevolver> leerConCandado(int pedidoId);

    /** Le quita piezas a una línea; si se queda sin piezas, la línea se borra. */
    void quitarPiezas(int pedidoId, int detalleId, int cantidad);

    /** Regresa piezas al stock del artículo y de su producto. */
    void regresarAlStock(int varianteId, int productoId, int cantidad);

    /** Le pone a la línea un precio corregido a mano: el recálculo por cantidad ya no lo cambia. */
    void fijarPrecio(int pedidoId, int detalleId, BigDecimal precioNuevo);

    /** Lo cobrado de un contado baja al total del pedido, sin anotar salida ni saldo (la diferencia nunca se cobró). */
    void bajarLoCobradoAlTotal(int pedidoId);

    /** Vuelve a calcular el precio por cantidad con lo que quedó y guarda el total nuevo del pedido. */
    BigDecimal recalcularTotal(int pedidoId);

    /** La venta del pedido se queda con su id y su fecha; sus líneas pasan a ser las del pedido de ahora. */
    void rehacerVenta(int pedidoId, Integer usuarioId);

    /** Deja anotado en las observaciones del pedido qué se devolvió. */
    void anotar(int pedidoId, String renglon);
}
