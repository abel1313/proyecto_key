package com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ClienteWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.EstadoDeEntrega;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MensajeEntrante;

import java.util.List;

/**
 * Lo que Meta le avisa a la aplicación por el webhook.
 *
 * <p>[Hexagonal: Driving Port] [Clean: Use Case Input Boundary]</p>
 */
public interface RecibirMensajeWhatsappCasoUso {

    /** Un cliente escribió: se guarda (una sola vez por id de Meta), se abre la ventana y, si toca, contesta el bot. */
    void recibir(MensajeEntrante mensaje);

    /** Meta avisa que un mensaje nuestro llegó, se leyó o falló. */
    void registrarEstadoDeEntrega(EstadoDeEntrega estado);

    /** R23. Conversaciones cuya ventana de pausa del bot ya venció (no incluye las tomadas a mano). */
    List<ClienteWhatsapp> conversacionesConPausaVencida();

    /**
     * R23. Retoma la conversación: si su pausa sigue vencida la apaga y, si el cliente dejó mensajes sin respuesta y la ventana de
     * 24 h sigue abierta, el bot contesta el último con todo el historial. Quien llama debe tener el candado del número.
     */
    void retomarConversacion(long clienteId);
}
