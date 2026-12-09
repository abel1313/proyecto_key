package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.ArrayList;
import java.util.List;

/**
 * Anotación de un solo turno (un mensaje del cliente → la respuesta del bot): quién escribió la respuesta y qué filtros la tocaron.
 * Solo se activa cuando alguien llama {@link #iniciar()} (hoy, el simulador de QA); en el flujo real {@link #marcar} no hace nada.
 * Vive en el hilo que procesa el mensaje, así que no mezcla turnos de clientes distintos.
 *
 * Pasos que se anotan: {@code IA} (se llamó a la IA), {@code IA_DESCARTADA:motivo} (el sistema tiró su texto y puso el suyo),
 * {@code IA_RETOCADA:motivo} (el sistema le cambió partes), {@code SISTEMA:regla} (una regla fija contestó),
 * {@code SISTEMA_ANEXO:campana} (el sistema agregó la línea de la campaña) y {@code SIN_RESPUESTA:motivo} (el bot se quedó callado A
 * PROPÓSITO y por qué: pausa porque pidió una persona, conversación tomada a mano, cooldown de 45 s, bloqueo de 30 h, límite del día…).
 * Un silencio sin {@code SIN_RESPUESTA} en la traza es un error.
 */
public final class TrazaDeTurno {

    private static final ThreadLocal<List<String>> PASOS = new ThreadLocal<>();

    private TrazaDeTurno() {
    }

    public static void iniciar() {
        PASOS.set(new ArrayList<>());
    }

    public static void marcar(String paso) {
        List<String> pasos = PASOS.get();
        if (pasos != null) {
            pasos.add(paso);
        }
    }

    public static List<String> terminar() {
        List<String> pasos = PASOS.get();
        PASOS.remove();
        return pasos == null ? List.of() : pasos;
    }

    /**
     * Resumen para leer de un vistazo: SISTEMA, IA, IA (retocada por el sistema), SISTEMA (descartó a la IA) o
     * SISTEMA (no contestó: motivo).
     */
    public static String quien(List<String> pasos) {
        for (String p : pasos) {
            if (p.startsWith("SIN_RESPUESTA:")) {
                return "SISTEMA (no contestó: " + p.substring("SIN_RESPUESTA:".length()) + ")";
            }
        }
        boolean usoIa = pasos.contains("IA");
        if (!usoIa) {
            return "SISTEMA";
        }
        if (pasos.stream().anyMatch(p -> p.startsWith("IA_DESCARTADA"))) {
            return "SISTEMA (descartó a la IA)";
        }
        if (pasos.contains("SISTEMA:pedido") || pasos.stream().anyMatch(p -> p.startsWith("SISTEMA:escalado"))) {
            return "SISTEMA (tras consultar a la IA)";   // la IA se consultó, pero el texto que salió es el del pedido (o del escalado) del sistema
        }
        if (pasos.stream().anyMatch(p -> p.startsWith("IA_RETOCADA"))) {
            return "IA (retocada por el sistema)";
        }
        return "IA";
    }
}
