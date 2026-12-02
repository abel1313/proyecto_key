package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

import java.time.Instant;
import java.util.Optional;

/**
 * El estado de la conversación de compra del bot (carrito mostrado, identidad, forma de pago, confirmaciones, borrador del
 * resumen…) guardado POR CLIENTE y POR CLAVE, para que un reinicio del servidor a media compra no lo pierda (Fase A, 2026-12-02).
 * Cada valor se guarda tal cual como un documento; el puerto no sabe qué significa. [Hexagonal: Driven Port]
 */
public interface EstadoDeCompraPort {

    <T> Optional<T> leer(long clienteId, String clave, Class<T> tipo);

    void guardar(long clienteId, String clave, Object valor, Instant ahora);

    void borrar(long clienteId, String clave);

    /** Borra todo el estado de compra de esa conversación (empezar de nuevo, pedido creado). */
    void borrarTodo(long clienteId);

    /** Barrido de limpieza: borra lo que no se mueve desde {@code limite}. Devuelve cuántas filas quitó. */
    int borrarSinMovimientoDesde(Instant limite);
}
