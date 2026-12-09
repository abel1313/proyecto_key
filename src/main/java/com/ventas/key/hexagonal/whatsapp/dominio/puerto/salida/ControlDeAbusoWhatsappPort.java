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

    /** El tope de mensajes por día que aplica a cada número. */
    int limiteDiario();

    /** true solo la PRIMERA vez que se pregunta en el día para esa clave: sirve para mandar un solo correo por número y por día. */
    boolean primerAvisoDeLimiteDelDia(String clave);

    void registrarMensaje(String clave);

    void registrarNoEntendido(String clave);

    void registrarEntendido(String clave);
}
