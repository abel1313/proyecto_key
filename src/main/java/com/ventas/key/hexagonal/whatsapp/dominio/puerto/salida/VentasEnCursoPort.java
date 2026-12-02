package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LineaEnCurso;

import java.time.Instant;
import java.util.List;

/**
 * Lo que el cliente va confirmando por WhatsApp antes de decir «es todo» (regla R24). Se guarda aparte, de forma
 * PERSISTENTE (sobrevive a un reinicio y se puede retomar otro día) y NO descuenta stock: el stock solo se descuenta cuando
 * se crea el Apartado. Una venta por conversación. [Hexagonal: Driven Port]
 */
public interface VentasEnCursoPort {

    /** Lo que lleva hasta ahora, en el orden en que lo fue confirmando. Vacía si no hay venta. */
    List<LineaEnCurso> lineas(long clienteId);

    /** Pone ese artículo con ESA cantidad total (si ya estaba, la reemplaza). */
    void guardarLinea(long clienteId, int articuloId, int cantidad, Instant ahora);

    /** Borra lo que no se ha movido desde antes de {@code limite} (ventas abandonadas); devuelve cuántas filas quitó. */
    int borrarSinMovimientoDesde(Instant limite);

    /** Quita ese artículo de la venta en curso (los demás se quedan). */
    void quitarLinea(long clienteId, int articuloId);

    /** Fase F: las ventas en curso de TODAS las conversaciones (pantalla del administrador), la más reciente primero. Solo lectura. */
    default List<com.ventas.key.hexagonal.whatsapp.dominio.modelo.VentaEnCursoDeCliente> todas() {
        return List.of();
    }

    /** Borra toda la venta en curso de esa conversación (se creó el Apartado, o el cliente quiso empezar de nuevo). */
    void vaciar(long clienteId);
}
