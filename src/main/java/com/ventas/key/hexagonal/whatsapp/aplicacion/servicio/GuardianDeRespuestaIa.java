package com.ventas.key.hexagonal.whatsapp.aplicacion.servicio;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.TextosDePedido;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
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

    // ─────────────── R76: piezas de cualquier artículo ───────────────

    private static final String VARIAS_PIEZAS = "Puedes llevar varias piezas a su precio de venta 😊 ";
    private static final String VARIAS_PIEZAS_SIN_MAYOREO = "No vendemos por mayoreo, pero puedes llevar varias piezas a su precio de venta 😊 ";
    private static final String PREGUNTA_DE_CUAL = "¿De cuál artículo? Así reviso si alcanza 💖";
    private static final String DIME_CUANTAS = "Dime cuántas quieres y reviso si alcanza 💖";
    /** También separa antes de «¿»: entre la oración y la pregunta suele ir solo un emoji. */
    private static final String ORACION_O_PREGUNTA = "(?<=[.!?])\\s+|\\s+(?=¿)";

    private static final String QUE_QUIERA = "que (?:tu |usted )?(?:quieras?|gustes?|desees?|necesites?|prefieras?|elijas|ocupes|te gusten?)\\b";
    /** «12 piezas de cualquier artículo», «una docena del modelo que gustes», «varias piezas de lo que quieras». */
    private static final Pattern PIEZAS_DE_CUALQUIERA = Pattern.compile(
            "\\b(?:\\d{1,4}|docenas?|doce|diez|varias|muchas)(?: (?:piezas?|unidades))?(?: a(?:l| su) precio(?: de venta)?)? (?:de|del|en) "
                    + "(?:cualquier|(?:(?:los?|las?|el) )?(?:(?:articulos?|productos?|modelos?) )?" + QUE_QUIERA + ")");
    /** «Puedes llevar las piezas que quieras», «te aparto la cantidad de piezas que necesites». «Dime las piezas que quieras» no ofrece nada. */
    private static final Pattern LAS_PIEZAS_QUE_QUIERA = Pattern.compile("\\b(?:las|cuantas|cantidad de)(?: \\d{1,4})? piezas " + QUE_QUIERA);
    private static final Pattern LO_OFRECE = Pattern.compile("\\b(?:llev|apart|compr|agreg|vend|ofre|pued|podr)\\w*");
    private static final Pattern SOLO_LE_PREGUNTA = Pattern.compile("\\b(?:dime|dinos|cuentame|indicame|escribeme|mandame|confirmame)\\b");
    /** Ya aclara que depende de las que haya, o habla de la campaña: esa oración se queda como está. */
    private static final Pattern YA_LO_ACLARA = Pattern.compile("\\b(?:depende|segun|sujet[oa]s?|revis\\w+|mientras|siempre que|siempre y cuando|si (?:hay|alcanza|tenemos)|no de todos|no todos"
            + "|no (?:te |le )?(?:puedo|podemos) (?:apartar|asegurar|prometer|garantizar)\\w*)\\b");
    private static final Pattern DE_LA_CAMPANA = Pattern.compile("\\b(?:campana|meta|premio|qr|codigos?)\\b");
    private static final Pattern YA_HAY_ARTICULO = Pattern.compile("\\$ ?\\d|codigo de barras|cod\\. barras|\\bpiezas " + QUE_QUIERA + " (?:de|del) (?!lo |cualquier|los que|las que)|\\b(?:de|del) (?:ese|esa|este|esta)\\b");

    /** R77: «puedes llevar 12 piezas a su precio de venta», «sí tenemos 12»: da por hecho que hay esas piezas. */
    private static final Pattern PUEDE_LLEVAR = Pattern.compile("\\b(?:pued|podr|podem)\\w* (?:\\w+ )?(?:llev|compr|apart|agreg|ped|vend|surt)\\w*"
            + "|\\bte (?:apart|agreg|vend|llev|surt)\\w*|\\bclaro,? (?:que (?:si )?)?(?:hay|tenemos|tengo|alcanzan?)\\b");
    /** Lo que sigue a la cantidad y no son piezas: «12 de enero», «12 horas», «12:30». */
    private static final String OTRA_COSA = "(?! ?(?:de (?:enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|octubre|noviembre|diciembre)"
            + "|horas?|dias?|minutos?|modelos?|pm|am)\\b)(?! ?%)(?![.:,]\\d)";
    /** «Sí» con acento afirma; sin acento es la condición («si tenemos»), que ya aclara que depende. */
    private static final Pattern SI_QUE_AFIRMA = Pattern.compile("(?<!\\p{L})[Ss]í(?!\\p{L})");

    /** Después de la cantidad, la oración no nombra nada: «12 a su precio de venta», «las 12 😊». «12 bolsas guess» y «12 de la guess» sí. */
    private static final String SIN_NOMBRAR_NADA = "(?! (?!(?:a|al|sin|por|en|y|o|con|para|si|cada|mas|hoy|ya|iguales|juntas|cuando|porfa)\\b)[a-z])";

    /** R77: ¿la oración dice que puede llevar las piezas que pidió? Si no ha dicho de cuál y la IA sí («12 de la bolsa guess»), se queda. */
    private static boolean ofreceLasQuePidio(String t, BusquedaDeArticulos.Termino porRevisar) {
        if (porRevisar == null || !PUEDE_LLEVAR.matcher(t).find()) {
            return false;
        }
        int piezas = porRevisar.cantidad();
        String cuantas = piezas == 12 ? "(?:12|doce|una docena)" : String.valueOf(piezas);
        return Pattern.compile("(?<![\\d$.,:/])(?<!\\$ |\\ba las )" + cuantas + "(?!\\d)(?: (?:piezas|unidades|articulos|productos))?+"
                + (porRevisar.texto().isBlank() ? SIN_NOMBRAR_NADA : "") + OTRA_COSA).matcher(t).find();
    }

    /**
     * R76: ¿la oración ofrece piezas sin saber de cuál artículo ni si alcanzan? R77: {@code porRevisar} = las que ya
     * dijo y no se revisan todavía (null si no hay): tampoco se le dice que puede llevar esas.
     */
    private static boolean ofrecePiezasSinRevisar(String oracion, BusquedaDeArticulos.Termino porRevisar) {
        String t = sinAcentos(SI_QUE_AFIRMA.matcher(oracion).replaceAll("claro")).replaceAll("[*_~]", "");
        boolean ofrece = PIEZAS_DE_CUALQUIERA.matcher(t).find()
                || LAS_PIEZAS_QUE_QUIERA.matcher(t).find() && LO_OFRECE.matcher(t).find() && !SOLO_LE_PREGUNTA.matcher(t).find()
                || ofreceLasQuePidio(t, porRevisar);
        return ofrece && !YA_LO_ACLARA.matcher(t).find() && !DE_LA_CAMPANA.matcher(t).find();
    }

    /**
     * R76: «te puedo apartar 12 piezas de cualquier artículo» no se puede cumplir con todos. Se quita esa oferta (y lo que preguntaba
     * después, porque ahora pregunta esto) y se le pregunta de cuál: al decirlo, el sistema revisa si alcanza (R45). El texto que no ofrece
     * eso regresa igual. R77: si ya había dicho de cuál, se
     * confirma con «¿Estás buscando *X*?»: con su «sí» lo busca el sistema con esas piezas.
     */
    static String sinPiezasDeCualquierArticulo(String texto, BusquedaDeArticulos.Termino porRevisar) {
        if (texto == null || Arrays.stream(texto.split("\n")).flatMap(l -> Arrays.stream(l.split(ORACION_O_PREGUNTA)))
                .noneMatch(o -> ofrecePiezasSinRevisar(o, porRevisar))) {
            return texto;
        }
        List<String> renglones = new ArrayList<>();
        boolean dijoMayoreo = false;
        for (String linea : texto.split("\n", -1)) {
            List<String> quedan = new ArrayList<>();
            boolean quitoLaDeAntes = false;
            for (String oracion : linea.split(ORACION_O_PREGUNTA)) {
                boolean ofrece = ofrecePiezasSinRevisar(oracion, porRevisar);
                boolean soloEmoji = oracion.chars().noneMatch(Character::isLetterOrDigit);
                dijoMayoreo |= ofrece && sinAcentos(oracion).contains("mayoreo");
                quitoLaDeAntes = ofrece || oracion.contains("?") || soloEmoji && quitoLaDeAntes;
                if (!quitoLaDeAntes) {
                    quedan.add(oracion);
                }
            }
            renglones.add(String.join(" ", quedan));
        }
        String resto = String.join("\n", renglones).replaceAll("\n{3,}", "\n\n").trim();
        String t = sinAcentos(texto).replaceAll("[*_~]", "");
        String pregunta = YA_HAY_ARTICULO.matcher(t).find() ? DIME_CUANTAS : PREGUNTA_DE_CUAL;
        if (porRevisar != null) {   // ya dijo cuántas: solo falta de cuál
            pregunta = porRevisar.texto().isBlank() ? PREGUNTA_DE_CUAL : TextosDePedido.estasBuscando(porRevisar.texto());
        }
        String aviso = (dijoMayoreo ? VARIAS_PIEZAS_SIN_MAYOREO : VARIAS_PIEZAS) + pregunta;
        return resto.isBlank() ? aviso : resto + "\n" + aviso;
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
