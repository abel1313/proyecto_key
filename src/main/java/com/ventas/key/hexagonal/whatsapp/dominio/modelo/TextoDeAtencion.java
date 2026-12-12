package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * El motivo por el que una conversación necesita a una persona, como código (se guarda en la base) y como texto para la pantalla.
 * Java puro. Un código desconocido o null no tiene texto: la pantalla muestra su aviso de siempre.
 */
public final class TextoDeAtencion {

    public static final String MODO_DE_PRUEBA = "MODO_DE_PRUEBA";
    public static final String ENVIO_FALLIDO = "ENVIO_FALLIDO";
    public static final String LIMITE_DEL_DIA = "LIMITE_DEL_DIA";
    public static final String FUERA_DE_VENTANA = "FUERA_DE_VENTANA";
    public static final String ATENCION_DEL_BOT = "ATENCION_DEL_BOT";

    private TextoDeAtencion() {
    }

    public static String de(String codigo) {
        if (codigo == null) {
            return null;
        }
        return switch (codigo) {
            case "PIDIO_UNA_PERSONA" -> "Pidió hablar con una persona";
            case "PREGUNTA_PARA_UNA_PERSONA" -> "Preguntó algo que una persona debe confirmarle (el asistente sigue contestando)";
            case "PREGUNTO_POR_SU_PEDIDO" -> "Preguntó por su pedido: un administrador debe comunicarse con él";
            case "MANDO_UN_ADJUNTO" -> "Mandó un archivo que el asistente no puede leer";
            case "FALLO_EL_ASISTENTE" -> "El asistente no pudo contestar";
            case MODO_DE_PRUEBA -> "Escribió mientras el asistente está en modo de prueba";
            case ENVIO_FALLIDO -> "Un mensaje no se pudo enviar";
            case LIMITE_DEL_DIA -> "Llegó al límite de mensajes de hoy";
            case FUERA_DE_VENTANA -> "Pasaron más de 24 h: hace falta una plantilla para escribirle";
            case ATENCION_DEL_BOT -> "El asistente pidió que una persona lo revise";
            default -> null;
        };
    }
}
