package com.ventas.key.hexagonal.whatsapp.aplicacion.servicio;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reglas puras (sin Spring ni base) que revisan lo que redactó la IA antes de que llegue al cliente. La IA solo conversa: nunca
 * afirma que agregó algo al carrito, ni dice si cumplió la meta, ni da montos de campaña; eso lo decide y lo dice el SISTEMA.
 *
 * <p>[Hexagonal: lógica de aplicación sin infraestructura]</p>
 */
final class GuardianDeRespuestaIa {

    private GuardianDeRespuestaIa() {
    }

    /** «Agregué / agregaré / añadí / quedó agregado»: afirma que hizo una acción sobre el carrito (el sistema es quien lo hace). */
    private static final Pattern AFIRMA_ACCION = Pattern.compile(
            "\\b(ya (lo |la |los |las )?(agregue|anadi|puse|meti)|(lo |la |los |las )?(agregue|agregare|anadi|anadire|pondre|meti)"
                    + "|quedo (agregad\\w+|anadid\\w+)|queda asi|ahora tu carrito|tu carrito queda)\\b");

    /** Frases de meta/campaña que solo el sistema puede decir (y solo al preguntar). */
    private static final Pattern DICE_META = Pattern.compile(
            "cumpliste|ya cumpl\\w+ (la |tu )?meta|alcanzaste|ya llegaste a (la |tu )?meta|te falta[n]? \\$|te faltan? \\d|acumulado|"
                    + "tu avance|ya tienes el descuento|ya tienes tu descuento|llevas \\$");

    static String sinAcentos(String t) {
        return Normalizer.normalize(t == null ? "" : t.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** ¿La IA afirma que ya agregó (o va a agregar) algo? Una pregunta («¿te lo agrego?») no cuenta. */
    static boolean afirmaUnaAccionSobreElCarrito(String texto) {
        return AFIRMA_ACCION.matcher(sinAcentos(texto)).find();
    }

    /** Quita las oraciones donde la IA habla de meta, avance o descuento ganado. Devuelve el texto sin ellas (puede quedar vacío). */
    static String sinAfirmacionesDeMeta(String texto) {
        if (texto == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String linea : texto.split("\n", -1)) {
            String limpia = quitarOraciones(linea);
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(limpia);
        }
        return sb.toString().replaceAll("\n{3,}", "\n\n").trim();
    }

    private static String quitarOraciones(String linea) {
        if (!DICE_META.matcher(sinAcentos(linea)).find()) {
            return linea;
        }
        StringBuilder sb = new StringBuilder();
        for (String oracion : linea.split("(?<=[.!?¡])\\s+")) {
            if (!DICE_META.matcher(sinAcentos(oracion)).find()) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(oracion);
            }
        }
        return sb.toString();
    }
}
