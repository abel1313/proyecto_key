package com.ventas.key.hexagonal.whatsapp.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ClienteWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.EstadoDeEntrega;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MensajeEntrante;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada.RecibirMensajeWhatsappCasoUso;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Procesa el payload FUERA del hilo del webhook: el controlador responde 200 a Meta de inmediato y
 * esto corre aparte (el chatbot y la API de Meta tardan segundos). Los mensajes de un mismo número se
 * procesan de uno en uno (un candado por número), para que dos mensajes seguidos no hagan que el bot
 * conteste dos veces a la vez ni fuera de orden. Alcanza con un solo pod, igual que {@code botredes}.
 */
@Component
class WhatsappProcesador {

    private static final Logger log = LoggerFactory.getLogger(WhatsappProcesador.class);
    private static final int CANDADOS = 64;

    private final Executor ejecutor;
    private final RecibirMensajeWhatsappCasoUso casoUso;
    /** Conversaciones que ya esperan en la cola para retomarse: no se vuelven a encolar (R23). */
    private final Set<Long> retomando = ConcurrentHashMap.newKeySet();
    private final ReentrantLock[] candados = new ReentrantLock[CANDADOS];

    WhatsappProcesador(@Qualifier("whatsappExecutor") Executor ejecutor, RecibirMensajeWhatsappCasoUso casoUso) {
        this.ejecutor = ejecutor;
        this.casoUso = casoUso;
        for (int i = 0; i < CANDADOS; i++) {
            candados[i] = new ReentrantLock();
        }
    }

    /** {@code false} si la cola está llena: el controlador responde 503 y Meta reintenta más tarde. */
    boolean encolar(PayloadWhatsapp payload) {
        try {
            ejecutor.execute(() -> procesar(payload));
            return true;
        } catch (RejectedExecutionException e) {
            log.warn("WhatsApp: la cola de procesamiento está llena, se pide a Meta que reintente");
            return false;
        }
    }

    /**
     * R23: el job de retomado pide aquí que el bot retome una conversación. Corre en el mismo pool y con el mismo candado por
     * número que el webhook, así no se cruza con un mensaje nuevo del mismo cliente. {@code false} si la cola está llena (el
     * job lo vuelve a intentar en su siguiente vuelta: la pausa sigue marcada como vencida).
     */
    boolean encolarRetomar(ClienteWhatsapp cliente) {
        if (!retomando.add(cliente.id())) {
            return true; // ya está esperando en la cola o corriendo
        }
        try {
            ejecutor.execute(() -> {
                try {
                    retomar(cliente);
                } finally {
                    retomando.remove(cliente.id());
                }
            });
            return true;
        } catch (RejectedExecutionException e) {
            retomando.remove(cliente.id());
            log.warn("WhatsApp: la cola está llena, el retomado de la conversación {} espera a la siguiente vuelta", cliente.id());
            return false;
        }
    }

    void retomar(ClienteWhatsapp cliente) {
        ReentrantLock candado = candados[Math.floorMod(String.valueOf(cliente.telefono()).hashCode(), CANDADOS)];
        candado.lock();
        try {
            casoUso.retomarConversacion(cliente.id());
        } catch (Exception e) {
            log.error("WhatsApp: error retomando la conversación {}", cliente.id(), e);
        } finally {
            candado.unlock();
        }
    }

    void procesar(PayloadWhatsapp payload) {
        for (EstadoDeEntrega estado : payload.estados()) {
            try {
                casoUso.registrarEstadoDeEntrega(estado);
            } catch (Exception e) {
                log.error("WhatsApp: error registrando el estado de {}", estado.waMessageId(), e);
            }
        }
        for (MensajeEntrante mensaje : payload.mensajes()) {
            ReentrantLock candado = candados[Math.floorMod(String.valueOf(mensaje.telefono()).hashCode(), CANDADOS)];
            candado.lock();
            try {
                casoUso.recibir(mensaje);
            } catch (Exception e) {
                // El mensaje ya se guardó antes de contestar; un fallo aquí no debe perder los demás del lote.
                log.error("WhatsApp: error procesando el mensaje {}", mensaje.waMessageId(), e);
            } finally {
                candado.unlock();
            }
        }
    }
}
