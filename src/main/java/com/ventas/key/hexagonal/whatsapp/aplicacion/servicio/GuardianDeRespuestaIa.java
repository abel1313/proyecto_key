package com.ventas.key.hexagonal.whatsapp.aplicacion.servicio;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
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

    /** R70: «cuando juntas $1,499 en compras, ya cumpliste la meta», «al llegar a la meta…», «si compras…»: explica cómo es, no dice cómo va él. */
    private static final Pattern EXPLICA_COMO_ES = Pattern.compile(
            "\\b(cuando|si|al|una vez que|en cuanto|quien|para que|hasta que) (?:\\w+ ){0,4}?(junt\\w+|lleg\\w+|cumpl\\w+|alcan\\w+|sum\\w+|complet\\w+|compr\\w+|acumul\\w+)\\b");
    /** Lo que solo se puede decir de ESTE cliente: su avance, lo que lleva o lo que le falta. Eso nunca lo dice la IA. */
    private static final Pattern HABLA_DE_SU_AVANCE = Pattern.compile(
            "te faltan? (\\$|\\d)|\\bllevas \\$|tu (avance|acumulado)|\\bya (cumpliste|alcanzaste|llegaste)\\b(?!.{0,40}\\bmeta\\b)|\\$[\\d,.]+ mas\\b|\\bfelicidades\\b");

    /** ¿La oración dice algo de la meta que la IA no puede decir? Explicar cómo funciona la campaña sí puede. */
    private static boolean afirmaAlgoDeSuMeta(String oracion) {
        String t = sinAcentos(oracion);
        return DICE_META.matcher(t).find() && (HABLA_DE_SU_AVANCE.matcher(t).find() || !EXPLICA_COMO_ES.matcher(t).find());
    }

    static String sinAcentos(String t) {
        return Normalizer.normalize(t == null ? "" : t.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** ¿La IA afirma que ya agregó (o va a agregar) algo? Una pregunta («¿te lo agrego?») no cuenta. */
    static boolean afirmaUnaAccionSobreElCarrito(String texto) {
        return AFIRMA_ACCION.matcher(sinAcentos(texto)).find();
    }

    /** Marcador de un renglón de lista: «1.», «2)», «-», «•» o «*» seguido de espacio (se separa para que no quede suelto al quitar el texto). */
    private static final Pattern MARCADOR_DE_LISTA = Pattern.compile("^(\\s*)(\\d+[.)]|[-•*])(\\s+)(.*)$");

    /**
     * Quita las oraciones donde la IA habla de meta, avance o descuento ganado. Devuelve el texto sin ellas (puede quedar vacío).
     * Un renglón de lista que se queda sin texto se omite entero (antes quedaba «2.» o «-» vacío) y la lista numerada se renumera.
     */
    static String sinAfirmacionesDeMeta(String texto) {
        if (texto == null) {
            return null;
        }
        List<String> renglones = new ArrayList<>();
        boolean seOmitioUnRenglon = false;
        for (String linea : texto.split("\n", -1)) {
            String limpia = quitarOracionesDeLinea(linea);
            if (limpia == null) {
                seOmitioUnRenglon = true; // el renglón de lista se quedó sin texto: se omite
                continue;
            }
            renglones.add(limpia);
        }
        // Solo se renumera si se omitió un renglón: una lista que no se tocó queda tal cual (aunque no empiece en 1).
        String unido = seOmitioUnRenglon ? renumerar(renglones) : String.join("\n", renglones);
        return unido.replaceAll("\n{3,}", "\n\n").trim();
    }

    /** La línea sin sus oraciones de meta; {@code null} si era un renglón de lista y no quedó nada de su texto. */
    private static String quitarOracionesDeLinea(String linea) {
        if (!DICE_META.matcher(sinAcentos(linea)).find()) {
            return linea;
        }
        Matcher m = MARCADOR_DE_LISTA.matcher(linea);
        boolean esLista = m.matches();
        String cuerpo = esLista ? m.group(4) : linea;
        String sinMeta = quitarOraciones(cuerpo);
        if (esLista) {
            return sinMeta.isBlank() ? null : m.group(1) + m.group(2) + m.group(3) + sinMeta;
        }
        return sinMeta;
    }

    /** Si la lista numerada perdió un renglón (1, 3, 4) se vuelve a numerar (1, 2, 3); lo que no es lista numerada no se toca. */
    private static String renumerar(List<String> renglones) {
        StringBuilder sb = new StringBuilder();
        int siguiente = 1;
        boolean enLista = false;
        for (int i = 0; i < renglones.size(); i++) {
            String r = renglones.get(i);
            Matcher m = NUMERADO.matcher(r);
            if (m.matches()) {
                if (!enLista) {
                    siguiente = 1;
                    enLista = true;
                }
                r = m.group(1) + siguiente + m.group(3) + m.group(4) + m.group(5);
                siguiente++;
            } else if (!r.isBlank()) {
                enLista = false;
            }
            if (i > 0) {
                sb.append('\n');
            }
            sb.append(r);
        }
        return sb.toString();
    }

    private static final Pattern NUMERADO = Pattern.compile("^(\\s*)(\\d+)([.)])(\\s+)(.*)$");

    private static String quitarOraciones(String linea) {
        StringBuilder sb = new StringBuilder();
        for (String oracion : linea.split("(?<=[.!?¡])\\s+")) {
            if (!afirmaAlgoDeSuMeta(oracion)) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(oracion);
            }
        }
        return sb.toString();
    }
}
