package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.regex.Pattern;

/**
 * ¿El texto que salió PROMETE una foto? (R61). Sirve para avisar «no pude mandarte la foto» solo cuando de verdad se le dijo que iba.
 * Una pregunta («¿Te mando la foto? 📸») o un ofrecimiento («si quieres te mando la foto») no es una promesa: antes el cliente leía el aviso de
 * error sin que nadie le hubiera prometido nada. Java puro: sin Spring ni base.
 */
public final class PromesaDeFoto {

    private static final int COMO = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS;
    private static final String CARITAS = "[\\s\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{FE0F}]*";

    private static final Pattern PROMESA = Pattern.compile("(te (la|las|lo|los)? ?mando|te (la|las|lo|los) env[ií]o|📸)", COMO);
    /** La pregunta completa, con las caritas que la acompañan (el 📸 de «¿Te mando la foto? 📸» es de la pregunta). */
    private static final Pattern PREGUNTA = Pattern.compile("(¿[^?]*|[^.!?¿\\n]*)\\?" + CARITAS, COMO);
    private static final Pattern OFRECIMIENTO = Pattern.compile("\\bsi (quieres|gustas|me dices|te interesa|lo deseas|prefieres)\\b[^.!?\\n]*[.!]?" + CARITAS, COMO);

    private PromesaDeFoto() {
    }

    public static boolean esPromesa(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        String loQueAfirma = OFRECIMIENTO.matcher(PREGUNTA.matcher(texto).replaceAll(" ")).replaceAll(" ");
        return PROMESA.matcher(loQueAfirma).find();
    }
}
