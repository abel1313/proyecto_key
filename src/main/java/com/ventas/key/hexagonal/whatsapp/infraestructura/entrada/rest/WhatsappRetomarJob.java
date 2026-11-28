package com.ventas.key.hexagonal.whatsapp.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ClienteWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada.RecibirMensajeWhatsappCasoUso;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * R23. Cada minuto busca las conversaciones cuya pausa del bot ya venció y le pide al procesador que el bot las retome
 * (contesta lo que el cliente dejó sin respuesta). El job solo REPARTE trabajo: lo pesado (la IA, Meta) corre en el pool
 * de WhatsApp y con el candado por número, nunca en el hilo del scheduler ni en el del webhook.
 *
 * <p>Sin pisarse: {@code corriendo} evita dos vueltas a la vez en este pod, y entre pods manda la actualización atómica
 * {@code limpiarPausaVencida}: solo uno apaga la pausa y por tanto solo uno contesta. Se apaga con
 * {@code whatsapp.bot.retomar-habilitado=false}.</p>
 *
 * <p>[Hexagonal: Driving Adapter] [Clean: Controller]</p>
 */
@Component
@ConditionalOnProperty(name = "whatsapp.bot.retomar-habilitado", havingValue = "true", matchIfMissing = true)
class WhatsappRetomarJob {

    private static final Logger log = LoggerFactory.getLogger(WhatsappRetomarJob.class);

    /** Tope por vuelta (la consulta también trae máximo 20): la cola del webhook es de 100. */
    private static final int MAX_POR_VUELTA = 20;

    private final RecibirMensajeWhatsappCasoUso casoUso;
    private final WhatsappProcesador procesador;
    private final AtomicBoolean corriendo = new AtomicBoolean(false);

    WhatsappRetomarJob(RecibirMensajeWhatsappCasoUso casoUso, WhatsappProcesador procesador) {
        this.casoUso = casoUso;
        this.procesador = procesador;
    }

    @Scheduled(fixedDelayString = "${whatsapp.bot.retomar-cada-ms:60000}", initialDelayString = "${whatsapp.bot.retomar-cada-ms:60000}")
    void retomarVencidas() {
        if (!corriendo.compareAndSet(false, true)) {
            return;
        }
        try {
            List<ClienteWhatsapp> vencidas = casoUso.conversacionesConPausaVencida();
            int encoladas = 0;
            for (ClienteWhatsapp cliente : vencidas) {
                if (encoladas++ >= MAX_POR_VUELTA) {
                    break; // la cola es compartida con los webhooks: nunca se llena de golpe con retomados
                }
                if (!procesador.encolarRetomar(cliente)) {
                    break; // cola llena: lo que falte se intenta en la siguiente vuelta
                }
            }
        } catch (Exception e) {
            log.error("WhatsApp: error buscando conversaciones por retomar", e);
        } finally {
            corriendo.set(false);
        }
    }
}
