package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ClienteWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.Pagina;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Los clientes (números) y la marca de su último mensaje entrante.
 *
 * <p>[Hexagonal: Driven Port] [Clean: Interface Adapter]</p>
 */
public interface ClientesWhatsappPort {

    ClienteWhatsapp buscarOCrear(String telefono, String nombre, Instant ahora);

    Optional<ClienteWhatsapp> porId(long id);

    /** La conversación de ese número (solo dígitos, con el 52), si existe. Nunca la crea. */
    Optional<ClienteWhatsapp> porTelefono(String telefono);

    /** Actualiza la marca del último mensaje entrante (nunca hacia atrás) y la última actividad. */
    void registrarEntrante(long id, Instant enviadoEn, Instant ahora, String resumen);

    /** Actualiza la última actividad y el último mensaje cuando nosotros escribimos. */
    void registrarSaliente(long id, String resumen, Instant ahora);

    /** Una persona contestó (o el bot escaló): el bot se aparta un rato (regla R10). */
    void pausarBot(long id, Instant desde);

    /** Una persona tomó la conversación a mano: el bot no contesta hasta que se la devuelvan. */
    void tomarConversacion(long id, Instant desde);

    void reanudarBot(long id);

    /**
     * Conversaciones cuya ventana de pausa del bot ya venció ({@code pausa_bot_desde <= limite}) y que NO están tomadas
     * a mano («Tomar» no vence). Las más viejas primero, con un tope.
     */
    List<ClienteWhatsapp> conPausaVencida(Instant limite);

    /**
     * Apaga la marca de pausa de forma atómica SOLO si sigue vencida ({@code pausa_bot_desde <= limite}) y no está tomada a mano.
     * Devuelve {@code true} solo a quien de verdad la apagó: así, dos corridas del job (o dos pods) nunca retoman dos veces, y una
     * respuesta de una persona que renovó la ventana justo antes no se pisa.
     */
    boolean limpiarPausaVencida(long id, Instant limite);

    /** Marca (o quita, y con ello borra el motivo y la hora) «requiere atención». Sin motivo. */
    void marcarAtencion(long id, boolean requiere);

    /**
     * Marca la conversación y guarda POR QUÉ y desde cuándo ({@code TextoDeAtencion}). Si ya estaba marcada con un motivo se conserva el primero,
     * salvo que ahora pidió una persona (ese pasa por encima de cualquier otro).
     */
    void marcarAtencion(long id, String motivo, Instant ahora);

    /** Cuántas conversaciones están marcadas «requiere atención» (para el icono de la aplicación). */
    long contarQueRequierenAtencion();

    /** Conversaciones para la pantalla: primero las marcadas «requiere atención», después la de actividad más reciente. */
    Pagina<ClienteWhatsapp> listar(int pagina, int size);
}
