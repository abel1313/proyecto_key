package com.ventas.key.hexagonal.botredes.dominio.modelo;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reglas de qué contesta el bot (ver {@code botredes/README.md}). El bot nunca deja a la persona
 * sin respuesta: si no puede contestar él, saluda, avisa al admin y se pausa.
 */
public final class PoliticaDeRespuesta {

    /**
     * Presentación del primer mensaje directo (lo pide Meta). Desde el 2026-12-22 el dueño la cambia en «⚙️ Reglas del
     * negocio» (regla PRESENTACION_REDES, que exige que diga «automático» o «virtual»); la infraestructura la pone aquí
     * con {@link #usarPresentacion}.
     */
    public static final String PRESENTACION_DE_FABRICA = "Soy el asistente automático de Novedades Jade.";

    private static volatile String presentacion = PRESENTACION_DE_FABRICA;

    static String presentacion() {
        return presentacion + " ";
    }

    /** Un texto vacío deja la de fábrica. */
    public static void usarPresentacion(String texto) {
        presentacion = texto == null || texto.isBlank() ? PRESENTACION_DE_FABRICA : texto.trim();
    }
    static final String SALUDO_ESCALADO_COMENTARIO = "En un momento te compartimos la información 💖";
    static final String SALUDO_ESCALADO_MENSAJE = "En un momento te atendemos 💖";
    static final String SALUDO_CORDIAL_COMENTARIO = "Gracias por tu comentario 💖";
    static final String SALUDO_CORDIAL_MENSAJE = "Gracias por escribirnos, ¿en qué te podemos ayudar? 💖";

    // Frases que delatan cómo funciona el bot por dentro. El cliente nunca debe leer que "le
    // mandamos un correo a la dueña" ni que "se escaló" su pregunta (pedido del dueño 2026-09-24).
    // No incluye "correo" suelto: la tienda puede dar su correo de contacto.
    private static final String FRASES_INTERNAS_COMUNES =
            "##"
                    + "|\\bescal(ar|o|é|e|aré|amos|ado|ada|ando)\\b"
                    + "|\\b(mand|envi)(é|e|o|amos|aré|aremos)\\s+(un\\s+)?(correo|mail|e-?mail|aviso)"
                    + "|\\b(notifiqu|notific)(é|e|amos|aré|ado)\\b"
                    + "|\\bbot\\s+en\\s+pausa\\b|\\bpausad[oa]\\b"
                    + "|\\bprompt\\b"
                    // P1 (2026-10-20): el mismo filtro lo usan ahora el chat de la tienda y el chat en vivo.
                    // Lista con FRASES, no palabras sueltas, para no detener respuestas normales.
                    + "|\\bopen\\s?ai\\b|\\bchat\\s?gpt\\b|\\bgpt-?\\d\\w*\\b|\\bdeep\\s?seek\\b"
                    + "|\\bmodelo\\s+de\\s+lenguaje\\b|\\bmis\\s+instrucciones\\b";

    // Cantidad exacta en existencia: "quedan 3", "solo queda 1", "tenemos 5 piezas".
    private static final String FRASES_DE_EXISTENCIA =
            "|\\bquedan?\\s+(solo\\s+|únicamente\\s+|apenas\\s+)?\\d+\\b"
                    + "|\\b(tenemos|hay)\\s+\\d+\\s+(piezas|pzas|unidades)\\b";

    // Solo para el CLIENTE: el código de barras y la cantidad exacta en existencia. A un administrador
    // el bot SÍ se los da (pedido del dueño 2026-11-03), así que a él no se le aplican (2026-11-04: el
    // filtro detenía la respuesta del bot a un admin y salía el saludo genérico).
    private static final String FRASES_SOLO_PARA_CLIENTE =
            // "administrador" e "instrucciones" delatan el funcionamiento interno ante un cliente, pero a un administrador el bot le puede
            // contestar "claro, administrador": sin esto se le cambiaba la respuesta por el saludo genérico.
            "|\\badministrador(a)?\\b|\\badmin\\b|\\binstrucciones\\b"
                    + "|\\bc[oó]digo\\s+de\\s+barras\\b"
                    + FRASES_DE_EXISTENCIA;

    // WhatsApp (decisión del dueño 2026-12-01): el bot SÍ dice el código de barras (así reconoce el cliente el artículo) y puede decir que «un
    // administrador se comunica» para acordar la entrega; sigue sin decir la existencia exacta ni nada técnico.
    private static final Pattern ALGO_INTERNO_WHATSAPP = Pattern.compile(
            FRASES_INTERNAS_COMUNES + "|\\binstrucciones\\b" + FRASES_DE_EXISTENCIA,
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern ALGO_INTERNO = Pattern.compile(
            FRASES_INTERNAS_COMUNES + FRASES_SOLO_PARA_CLIENTE,
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern ALGO_INTERNO_PARA_ADMIN = Pattern.compile(
            FRASES_INTERNAS_COMUNES,
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern SALUDO_AL_INICIO = Pattern.compile(
            "^\\s*¡?\\s*(hola|buenas|buen d[ií]a|buenos d[ií]as|buenas tardes|buenas noches)\\s*[!,.]*\\s*(😊)?\\s*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private PoliticaDeRespuesta() {
    }

    /**
     * Traduce la respuesta cruda del chatbot, con sus marcas ##ESCALAR##, ##GRACIAS## (seguida de
     * la frase de agradecimiento), ##FAREWELL## y ##BUSCAR[..]##.
     */
    public static ResultadoDelCerebro interpretar(String respuesta) {
        if (respuesta == null) {
            return new ResultadoDelCerebro.NoEntendido();
        }
        if (respuesta.contains("##ESCALAR##")) {
            return new ResultadoDelCerebro.Escalar();
        }
        if (respuesta.contains("##GRACIAS##")) {
            return new ResultadoDelCerebro.Agradecer(respuesta.replace("##GRACIAS##", "").trim());
        }
        if (respuesta.contains("##FAREWELL##")) {
            return new ResultadoDelCerebro.NoEntendido();
        }
        String limpia = respuesta.replaceAll("##BUSCAR\\[[^\\]]*\\]##", "").trim();
        return limpia.isBlank() ? new ResultadoDelCerebro.NoEntendido() : new ResultadoDelCerebro.Contestar(limpia);
    }

    public static Accion decidir(Canal canal, ResultadoDelCerebro resultado, boolean esPrimeraVez) {
        if (resultado instanceof ResultadoDelCerebro.Contestar contestar) {
            if (mencionaAlgoInterno(contestar.texto())) {
                return escalar(canal, esPrimeraVez, "la respuesta del bot mencionaba algo interno y no se publicó");
            }
            if (soloSaluda(contestar.texto())) {
                return agradecer(canal, esPrimeraVez, null);
            }
            return new Accion(contestar.texto(), false, false, null);
        }
        if (resultado instanceof ResultadoDelCerebro.Agradecer agradecer) {
            return agradecer(canal, esPrimeraVez, agradecer.frase());
        }
        if (resultado instanceof ResultadoDelCerebro.Escalar) {
            return escalar(canal, esPrimeraVez, "el bot no tenía el dato");
        }
        // No entendió. En un comentario público basta con un saludo; en un mensaje directo la
        // persona espera respuesta, así que lo atiende el admin.
        return canal == Canal.COMENTARIO
                ? agradecer(canal, esPrimeraVez, null)
                : escalar(canal, esPrimeraVez, "el bot no entendió el mensaje");
    }

    /**
     * El saludo lo pone siempre el código; el chatbot solo aporta la frase según lo que la persona
     * comentó ("¡Muchas gracias por compartir! 💖"). Si la frase no sirve, va la de siempre.
     */
    private static Accion agradecer(Canal canal, boolean esPrimeraVez, String frase) {
        String cuerpo = frase == null ? "" : SALUDO_AL_INICIO.matcher(frase).replaceFirst("").trim();
        boolean sirve = !cuerpo.isBlank() && cuerpo.length() <= 200 && !mencionaAlgoInterno(cuerpo);
        if (!sirve) {
            cuerpo = canal == Canal.COMENTARIO ? SALUDO_CORDIAL_COMENTARIO : SALUDO_CORDIAL_MENSAJE;
        }
        return new Accion(saludo(canal, esPrimeraVez) + cuerpo, false, false, null);
    }

    // El chatbot a veces contesta un "¡Hola! 😊" pelón a un saludo. Eso no es una respuesta cordial
    // (pasó en QA el 2026-09-24): se cambia por el agradecimiento.
    public static boolean soloSaluda(String texto) {
        String letras = texto.replaceAll("[^\\p{L}\\s]", "").trim().toLowerCase();
        return letras.matches("(hola|buenas|buen d[ií]a|buenos d[ií]as|buenas tardes|buenas noches)");
    }

    /** Igual que {@link #mencionaAlgoInterno} pero para el canal de WhatsApp: el código de barras y «administrador» están permitidos. */
    public static boolean mencionaAlgoInternoEnWhatsapp(String texto) {
        return texto != null && ALGO_INTERNO_WHATSAPP.matcher(texto).find();
    }

    public static boolean mencionaAlgoInterno(String texto) {
        return queMenciona(texto).isPresent();
    }

    /**
     * La frase que hizo saltar el filtro, para dejarla en el log y revisar si fue una falsa alarma.
     * Solo devuelve el fragmento que coincidió, nunca el mensaje completo del cliente.
     */
    public static Optional<String> queMenciona(String texto) {
        return queMenciona(texto, false);
    }

    /** {@code paraAdministrador}: quien lee es un administrador, a quien sí se le puede decir el código de barras y las existencias. */
    public static Optional<String> queMenciona(String texto, boolean paraAdministrador) {
        if (texto == null) {
            return Optional.empty();
        }
        Matcher m = (paraAdministrador ? ALGO_INTERNO_PARA_ADMIN : ALGO_INTERNO).matcher(texto);
        return m.find() ? Optional.of(m.group()) : Optional.empty();
    }

    /** Foto, audio o sticker sin texto: el bot no los puede leer. */
    public static Accion paraAdjunto(Canal canal, boolean esPrimeraVez) {
        return escalar(canal, esPrimeraVez, "mandó una foto, audio o sticker");
    }

    public static Accion escalar(Canal canal, boolean esPrimeraVez, String motivo) {
        String texto = saludo(canal, esPrimeraVez)
                + (canal == Canal.COMENTARIO ? SALUDO_ESCALADO_COMENTARIO : SALUDO_ESCALADO_MENSAJE);
        return new Accion(texto, true, true, motivo);
    }

    // Solo en mensajes directos se presenta como asistente automático, y solo la primera vez. En
    // los comentarios públicos no (decisión del dueño, 2026-09-24).
    private static String saludo(Canal canal, boolean esPrimeraVez) {
        boolean presentarse = esPrimeraVez && canal == Canal.MENSAJE_DIRECTO;
        return "¡Hola! 😊 " + (presentarse ? presentacion() : "");
    }
}
