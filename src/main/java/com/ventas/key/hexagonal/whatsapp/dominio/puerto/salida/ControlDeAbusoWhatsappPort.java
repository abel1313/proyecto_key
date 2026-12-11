package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

/**
 * Bloqueos y cooldown (los mismos del chat del sitio) y el tope de mensajes por DÍA de WhatsApp (R11).
 *
 * <p>[Hexagonal: Driven Port] [Clean: Interface Adapter]</p>
 */
public interface ControlDeAbusoWhatsappPort {

    boolean bloqueado(String clave);

    /**
     * Por qué {@link #bloqueado} dio true, para el log y la traza del simulador (el bot se queda callado y debe quedar el motivo):
     * {@code bloqueo_30h} (3 mensajes sin sentido seguidos) o {@code cooldown_45s} (después de uno), con lo que falta.
     */
    default String motivoDelBloqueo(String clave) {
        return "bloqueo_o_cooldown";
    }

    /** ¿Ya gastó los mensajes de HOY (día de México)? El contador arranca en cero cada día a las 00:00. */
    boolean limiteExcedido(String clave);

    /**
     * Igual que {@link #limiteExcedido(String)}, pero avisando si el cliente está en medio de una venta (carrito, pregunta pendiente,
     * resumen o datos). Con venta en curso el número pasa al tope MÁS ALTO y se queda con él el resto de la ventana de 12 h,
     * así después de crear o cancelar el pedido todavía puede preguntar por él. Por omisión no distingue (un solo tope).
     */
    default boolean limiteExcedido(String clave, boolean conVentaEnCurso) {
        return limiteExcedido(clave);
    }

    /** El tope de mensajes por día que aplica a cada número sin venta. */
    int limiteDiario();

    /** El tope que aplica a ESTE número ahora (el más alto si ya tuvo venta en curso en la ventana). Por omisión, {@link #limiteDiario()}. */
    default int limiteDiario(String clave) {
        return limiteDiario();
    }

    /** ¿Este número ya tuvo una venta en curso en su ventana de 12 h? (para decirlo en el correo al administrador). Por omisión, no. */
    default boolean tuvoVentaEnCurso(String clave) {
        return false;
    }

    /** true solo la PRIMERA vez que se pregunta en el día para esa clave: sirve para mandar un solo correo por número y por día. */
    boolean primerAvisoDeLimiteDelDia(String clave);

    void registrarMensaje(String clave);

    void registrarNoEntendido(String clave);

    void registrarEntendido(String clave);
}
