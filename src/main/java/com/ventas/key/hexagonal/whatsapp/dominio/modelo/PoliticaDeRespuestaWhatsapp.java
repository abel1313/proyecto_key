package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import com.ventas.key.hexagonal.botredes.dominio.modelo.PoliticaDeRespuesta;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Traduce lo que contestó el chatbot (con sus marcas {@code ##HUMANO##}, {@code ##ESCALAR##},
 * {@code ##FAREWELL##}, {@code ##BUSCAR[..]##}) en lo que se le manda al cliente (regla R9).
 *
 * <p>Reusa el filtro de "algo interno" de {@code botredes}: lo que el bot nunca debe decir al
 * cliente (cómo funciona por dentro, qué IA es, códigos de barras, existencias exactas) es la misma
 * regla en todos los canales.</p>
 */
public final class PoliticaDeRespuestaWhatsapp {

    /** R11: se manda UNA vez al día cuando el cliente ya gastó sus mensajes de hoy y no está en medio de una venta. */
    public static final String LIMITE_DEL_DIA =
            "Por ahora ya no puedo seguir atendiéndote por aquí 😊 Un administrador te seguirá atendiendo en cuanto pueda 💖";

    /**
     * Cómo se presenta el bot en el primer mensaje (regla R22). Desde el 2026-12-22 el dueño la cambia en «⚙️ Reglas del
     * negocio» (regla PRESENTACION_WHATSAPP, que exige que siga diciendo «virtual»); la infraestructura la pone aquí con
     * {@link #usarPresentacion}. Mientras tanto vale la de fábrica.
     */
    public static final String PRESENTACION_DE_FABRICA = "Te atiende Jade, la asistente virtual de Novedades Jade 💖";

    private static volatile String presentacion = PRESENTACION_DE_FABRICA;

    public static String presentacion() {
        return presentacion;
    }

    /** Un texto vacío deja la de fábrica. La validación (que diga «virtual») la hace la regla antes de guardarlo. */
    public static void usarPresentacion(String texto) {
        presentacion = texto == null || texto.isBlank() ? PRESENTACION_DE_FABRICA : texto.trim();
    }

    // Cualquier marca ##ALGO## o ##ALGO[...]## que el modelo haya dejado.
    private static final Pattern MARCAS = Pattern.compile("##[A-Z]+(\\[[^\\]]*\\])?##");

    // Si el modelo acompañó la marca con un texto largo, no se manda: se usa el saludo de siempre.
    private static final int MAX_LARGO_AL_ESCALAR = 300;

    private PoliticaDeRespuestaWhatsapp() {
    }

    public static RespuestaDelBot interpretar(String respuestaCruda, boolean esPrimeraVez) {
        String cruda = respuestaCruda == null ? "" : respuestaCruda;
        boolean pideUnaPersona = cruda.contains("##HUMANO##") || cruda.contains("##ESCALAR##")
                || prometeAvisarSinLaMarca(cruda);
        // Las marcas del pedido ({@code ##PEDIDO{..}##}, {@code ##CANCELAR[..]##}) y las «ref» del catálogo nunca llegan al
        // cliente, aunque el bot no tome pedidos (regla R16).
        String limpia = negritasDeWhatsapp(MARCAS.matcher(InterpreteDeMarcas.limpiar(cruda)).replaceAll("").trim());

        if (pideUnaPersona) {
            boolean sirve = !limpia.isBlank() && limpia.length() <= MAX_LARGO_AL_ESCALAR
                    && !PoliticaDeRespuesta.mencionaAlgoInternoEnWhatsapp(limpia);
            return new RespuestaDelBot.Escalar(sirve ? limpia : saludoEscalado(esPrimeraVez), MotivoDeEscalada.PIDIO_UNA_PERSONA);
        }
        if (limpia.isBlank() || PoliticaDeRespuesta.mencionaAlgoInternoEnWhatsapp(limpia)) {
            return new RespuestaDelBot.Escalar(saludoEscalado(esPrimeraVez), MotivoDeEscalada.FALLO_EL_ASISTENTE);
        }
        if (PoliticaDeRespuesta.soloSaluda(limpia)) {
            // Un "Hola" pelón no es una respuesta cordial (regla de respeto de todos los bots).
            return new RespuestaDelBot.Contestar(limpia + " ¿En qué te puedo ayudar? 😊");
        }
        return new RespuestaDelBot.Contestar(limpia);
    }

    /**
     * R54 (2026-12-25): la IA copió del historial «lo revisa y te lo confirma una persona… ya le avisé» SIN escribir ##HUMANO##: el cliente lo
     * leía y no salía ningún aviso. Esas frases son del sistema; si la IA las escribe, cuenta como si hubiera puesto la marca.
     */
    static boolean prometeAvisarSinLaMarca(String cruda) {
        String texto = cruda.toLowerCase(java.util.Locale.ROOT);
        return texto.contains(MARCA_LO_REVISA_UNA_PERSONA) || YA_AVISO.matcher(texto).find() || diceQueUnaPersonaLoVe(texto);
    }

    /**
     * R62: «eso te lo confirma una persona», «lo voy a consultar con la encargada y te aviso»: también se le prometió que alguien lo ve, y sin
     * ##HUMANO## nadie se enteraba. No cuenta preguntarlo u ofrecerlo («¿quieres que te lo confirme una persona?», «si quieres…») ni explicar
     * que al hacer su pedido una persona acuerda la entrega.
     */
    private static boolean diceQueUnaPersonaLoVe(String enMinusculas) {
        String sinPreguntas = PREGUNTA.matcher(enMinusculas).replaceAll(". ");
        boolean noLoSabe = false;
        boolean lePasaAUnaPersona = false;
        for (String frase : sinPreguntas.split("[.!\\n]+")) {
            if (LO_VE_UNA_PERSONA.matcher(frase).find() && !SOLO_LO_OFRECE.matcher(frase).find()) {
                return true;
            }
            // R73: «un descuento solo lo puede ver una persona», «una persona te confirma el costo». El día, el pago y los abonos sí se acuerdan
            // con una persona: ahí eso es la respuesta.
            if (LO_DECIDE_UNA_PERSONA.matcher(frase).find() && !OFRECE.matcher(frase).find()
                    && (DE_DINERO.matcher(frase).find() || (!SE_ACUERDA.matcher(frase).find() && !AL_HACER_SU_PEDIDO.matcher(frase).find()))) {
                return true;
            }
            noLoSabe |= diceQueNoLoSabe(frase);
            lePasaAUnaPersona |= UNA_PERSONA_LE_ESCRIBE.matcher(frase).find() && !OFRECE.matcher(frase).find();
        }
        // R73: «no tengo el costo de la entrega. Pero si haces tu pedido, una persona se pondrá en contacto»: lo que no supo no lo ve nadie.
        return noLoSabe && lePasaAUnaPersona;
    }

    /** «No tengo información del costo de entrega», «no cuento con ese dato». El día y la hora se acuerdan al hacer su pedido: eso no es un dato que falte. */
    private static boolean diceQueNoLoSabe(String frase) {
        Matcher m = NO_LO_SABE.matcher(frase);
        while (m.find()) {
            String loQueNoSabe = frase.substring(m.start()).split("[,;:]| pero | aunque ")[0];
            if (!NO_LO_SABE_Y_ES_LA_RESPUESTA.matcher(loQueNoSabe).find() && (DE_DINERO.matcher(loQueNoSabe).find() || !DEL_DIA.matcher(loQueNoSabe).find())) {
                return true;
            }
        }
        return false;
    }

    /** R75: «confirmará» se reconoce igual si la á llega como una sola letra o como «a» más el acento aparte. */
    private static final int CON_ACENTOS = Pattern.UNICODE_CHARACTER_CLASS | Pattern.CANON_EQ;
    private static final Pattern PREGUNTA = Pattern.compile("(¿[^?]*|[^.!?¿\\n]*)\\?");
    private static final String QUIEN = "(?:una persona|alguien|la encargada|el encargado|la dueña|el dueño|el equipo|un administrador|una administradora|un asesor|una asesora|mis compañer[oa]s)";
    private static final Pattern LO_VE_UNA_PERSONA = Pattern.compile(
            "\\b(?:te|se) l[oa]s? (?:confirma|confirmará|confirmaría|va a confirmar|revisa|revisará|va a revisar|resuelve|resolverá|responde|responderá|contesta|contestará) " + QUIEN + "\\b"
            + "|\\b" + QUIEN + "(?: del (?:equipo|negocio)| de la tienda)? (?:te )?l[oa]s? (?:confirma|confirmará|va a confirmar|revisa|revisará|va a revisar|checa|checará)\\b"
            + "|\\b(?:consult|pregunt|verific|cheq|chec|confirm|revis)\\p{L}*(?: \\p{L}+){0,3} con " + QUIEN + "\\b"
            + "|\\b(?:le|les) (?:pregunto|voy a preguntar|aviso|voy a avisar|consulto) a " + QUIEN + "\\b"
            // R69: «esa información la maneja una persona del equipo», «los cambios los ve la encargada», «te avisaré para que te respondan»
            + "|\\b(?:l[oa]s? |esa información |ese dato |eso )(?:maneja|manejan|ve|ven|atiende|atienden) " + QUIEN + "\\b"
            + "|\\b(?:te|les|le) (?:avisaré|voy a avisar|aviso) para que (?:te |le |lo |la ){0,3}(?:responda|contesten|contest|confirm|atiend|ayud|respondan)\\p{L}*"
            + "|\\b(?:ya )?(?:quedó|quedo|está|queda) avisad[oa]\\b"
            + "|\\ben un momento (?:te|le) (?:atendemos|atienden|atiende|atenderá|atenderán)\\b"
            + "|\\bte aviso en cuanto (?:me |lo |te ){0,3}(?:confirm|digan|respond|contest)\\p{L}*", CON_ACENTOS);
    private static final Pattern SOLO_LO_OFRECE = Pattern.compile(
            "\\bsi (?:quieres|gustas|prefieres|lo deseas|te parece|necesitas)\\b|\\b(?:al|cuando|después de|en cuanto) (?:hacer|hagas|confirmar|confirmes|terminar|termines) (?:tu|el|su) (?:pedido|compra)\\b"
            + "|\\bpuedes? (?:consultar|preguntar|confirmar|verificar)"
            // R68: que las fechas de los abonos se acuerdan con una persona es la respuesta, no un pendiente.
            + "|\\bfechas\\b[^.]*\\babonos?\\b|\\babonos?\\b[^.]*\\bfechas\\b|\\bcantidad\\b[^.]*\\bfechas\\b", CON_ACENTOS);

    private static final String QUIEN_ES = QUIEN + "(?: del (?:equipo|negocio)| de la tienda)?";
    /** R73: lo que solo puede ver, dar o confirmar una persona. */
    private static final Pattern LO_DECIDE_UNA_PERSONA = Pattern.compile(
            "\\bl[oa]s? (?:puede|pueden|podría|podrían|tiene que|tienen que|debe) (?:ver|dar|autorizar|confirmar|revisar|decidir|hacer|aplicar|ofrecer|checar|decir|resolver|aprobar|responder|contestar)(?:te|le)? "
                    + "(?:solo |solamente |únicamente )?" + QUIEN + "\\b"
            + "|\\b" + QUIEN_ES + " (?:te )?(?:puede|podrá|podría|pueden|debe|tiene que) (?:confirmar|autorizar|revisar|decir|dar|ver|resolver|precisar|informar|aprobar)\\p{L}*\\b"
            + "|\\b" + QUIEN_ES + " te (?:confirma|confirmará|va a confirmar|dice|dirá|va a decir|informa|informará|indica|indicará|da|dará|precisa|precisará) (?:el|la|los|las|si|cuánto|cuál|cuáles|qué|ese|esa|eso|esos|esas)\\b",
            CON_ACENTOS);
    /** El día, el pago, la entrega y los abonos se acuerdan con una persona: decirlo es la respuesta. */
    private static final Pattern SE_ACUERDA = Pattern.compile("\\b(?:días?|horas?|horario|fechas?|cuándo|abonos?|datos|cuenta|transferencia|pagos?|pagar|entregas?|pedido|cita)\\b", CON_ACENTOS);
    private static final Pattern DEL_DIA = Pattern.compile("\\b(?:días?|horas?|horario|fechas?|cuándo)\\b", CON_ACENTOS);
    private static final Pattern DE_DINERO = Pattern.compile("\\b(?:costos?|cuánto (?:cuesta|cobr|sale)\\p{L}*|cobr\\p{L}*|tarifas?|descuentos?|rebajas?)\\b", CON_ACENTOS);
    private static final Pattern AL_HACER_SU_PEDIDO = Pattern.compile(
            "\\b(?:al|cuando|después de|en cuanto|si) (?:hacer|hagas|haces|confirmar|confirmes|terminar|termines) (?:tu|el|su|un) (?:pedido|compra)\\b", CON_ACENTOS);
    private static final Pattern NO_LO_SABE = Pattern.compile(
            "\\bno (?:tengo|tenemos|cuento con|contamos con|manejo|manejamos|dispongo de|disponemos de|me aparece|me aparecen|encuentro|veo)(?: \\p{L}+){0,3} (?:información|info|datos?|detalles?)\\b"
            + "|\\bno (?:tengo|tenemos|cuento con|contamos con|manejo|dispongo de|me aparece|me aparecen|encuentro|veo)(?: \\p{L}+){0,2} (?:el|los|un|la|las) (?:costos?|precios?|tarifas?|medidas?)\\b"
            + "|\\bno (?:sé|sabemos|sabría|conozco|conocemos)\\b|\\b(?:desconozco|desconocemos)\\b"
            + "|\\bno (?:puedo|podría|podemos|me es posible) (?:confirmar|decir|indicar|informar|precisar)\\p{L}*\\b"
            + "|\\bno (?:puedo|podría|podemos|me es posible) dar\\p{L}*(?: \\p{L}+){0,2} (?:información|info|datos?|detalles?|costos?|respuesta)\\b", CON_ACENTOS);
    /** No decir cuántas piezas hay ni los datos de otra persona ES la respuesta: ahí no falta nada. */
    private static final Pattern NO_LO_SABE_Y_ES_LA_RESPUESTA = Pattern.compile("\\b(?:cuántas|piezas|existencias|unidades|cantidad exacta|otras? personas?|otros clientes|privacidad)\\b", CON_ACENTOS);
    private static final Pattern UNA_PERSONA_LE_ESCRIBE = Pattern.compile(
            "\\b" + QUIEN_ES + " (?:también )?(?:se (?:pone|pondrá|va a poner|pondría|comunica|comunicará|va a comunicar)"
                    + "|(?:te |l[oa]s? ){1,3}(?:contacta|contactará|va a contactar|escribe|escribirá|llama|llamará|confirma|confirmará|va a confirmar|dice|dirá|da|dará|informa|informará|avisa|avisará|responde|responderá|ayuda|ayudará|revisa|revisará))\\b"
            + "|\\b(?:se pondrá en contacto|se comunicará|consult\\p{L}*|pregunt\\p{L}*|verific\\p{L}*|acord\\p{L}*|acuerd\\p{L}*)(?: \\p{L}+){0,8} (?:con|a) " + QUIEN + "\\b", CON_ACENTOS);
    private static final Pattern OFRECE = Pattern.compile("\\bsi (?:quieres|gustas|prefieres|lo deseas|te parece|necesitas)\\b", CON_ACENTOS);

    private static final Pattern DEL_QR = Pattern.compile("\\bqr\\b", CON_ACENTOS);
    private static final Pattern LO_ATIENDE_UNA_PERSONA = Pattern.compile("\\b" + QUIEN + "\\b", CON_ACENTOS);
    private static final Pattern VALIDARLO = Pattern.compile("\\b(?:valid|ayud|revis|confirm|atiend|atend|asist|apoy|hablar|comun)\\p{L}*", CON_ACENTOS);

    /**
     * R78: «si ya tienes tu QR, una persona te puede ayudar a validarlo. Escribe «quiero hablar con una persona»»: el QR solo lo valida una
     * persona y la IA se lo dejó al cliente. Quien llama lo usa cuando el cliente está hablando de su QR; preguntarle si quiere que lo vea una persona no cuenta.
     */
    public static boolean diceQueUnaPersonaVeElQr(String cruda) {
        if (cruda == null) {
            return false;
        }
        String sinPreguntas = PREGUNTA.matcher(cruda.toLowerCase(java.util.Locale.ROOT)).replaceAll(". ");
        return DEL_QR.matcher(sinPreguntas).find() && java.util.Arrays.stream(sinPreguntas.split("[.!\\n]+"))
                .anyMatch(frase -> LO_ATIENDE_UNA_PERSONA.matcher(frase).find() && VALIDARLO.matcher(frase).find());
    }

    /** R60: «**así**» no se ve en negritas en WhatsApp (salen los asteriscos): se deja «*así*», aunque la IA no siga la indicación. */
    static String negritasDeWhatsapp(String texto) {
        return texto == null ? null : texto.replaceAll("\\*{2,}[ \\t]*([^*\\n]+?)[ \\t]*\\*{2,}", "*$1*");
    }

    private static final Pattern YA_AVISO = Pattern.compile("\\bya (?:le |les )?avisé\\b", CON_ACENTOS);

    public static String saludoEscalado(boolean esPrimeraVez) {
        return saludo(esPrimeraVez) + "En un momento te atendemos por aquí mismo 😊";
    }

    /** Foto, audio, sticker, ubicación o contacto sin texto: el bot no los puede leer, los ve una persona. */
    public static String saludoAdjunto(boolean esPrimeraVez) {
        return saludo(esPrimeraVez) + "Recibimos tu mensaje. En un momento te atendemos por aquí mismo 😊";
    }

    /** «¡Hola!» y la presentación solo en el primer mensaje; a mitad de la conversación se contesta directo. */
    static String saludo(boolean esPrimeraVez) {
        return esPrimeraVez ? "¡Hola! " + presentacion() + " " : "";
    }

    /** Marca del primer aviso de fuera de horario: sirve para no repetirlo si el cliente insiste (regla R12). */
    public static final String INICIO_AVISO_FUERA_DE_HORARIO = "Ahorita no hay una persona disponible";

    /**
     * El cliente pidió una persona y ahorita no hay: se le dice el horario y se le ofrece seguir con el asistente.
     * No se aparta al bot ni se promete que "en un momento" lo atienden (regla R12).
     */
    public static String fueraDeHorario(boolean esPrimeraVez, HorarioDeAtencion horario) {
        return saludo(esPrimeraVez) + INICIO_AVISO_FUERA_DE_HORARIO + " (nuestro horario de atención es de "
                + horario.aTexto() + "), pero ya le avisé al equipo: en cuanto una persona vea tu mensaje te responde por "
                + "aquí 💖 Mientras tanto, si necesitas algo más, aquí estoy para ayudarte 😊";
    }

    /** Marca del aviso corto (cuando insiste): también cuenta como «ya se le dijo el horario» (hallazgo M6). */
    public static final String INICIO_AVISO_REPETIDO = "Ya avisé al equipo";

    /** Si el cliente insiste y ya se le dijo el horario: no se repite el aviso, se confirma y se queda disponible. */
    public static String fueraDeHorarioRepetido(HorarioDeAtencion horario) {
        return "¡Claro! 💖 " + INICIO_AVISO_REPETIDO + ": en cuanto una persona vea tu mensaje te responde por aquí "
                + "(se atiende de " + horario.aTexto() + "). Mientras tanto, si necesitas algo más, aquí estoy 😊";
    }

    /** El asistente no pudo contestar (el cliente no pidió una persona) y ahorita no hay nadie. */
    public static String fallaFueraDeHorario(boolean esPrimeraVez, HorarioDeAtencion horario) {
        return saludo(esPrimeraVez) + "Gracias por escribirnos 💖 Con eso no te puedo ayudar yo por aquí, pero ya le "
                + "avisé al equipo: una persona lo revisa y te responde (se atiende de " + horario.aTexto() + ") 💖 Si necesitas algo más, aquí estoy para ayudarte 😊";
    }

    /** Foto, audio u otro archivo cuando no hay nadie: se pide que lo escriba y se le dice cuándo lo ve una persona. */
    public static String adjuntoFueraDeHorario(boolean esPrimeraVez, HorarioDeAtencion horario) {
        return saludo(esPrimeraVez) + "Recibimos tu mensaje, pero por aquí no puedo ver fotos ni audios. Si me escribes "
                + "lo que necesitas te ayudo con gusto; ya le avisé al equipo y una persona lo "
                + "revisa y te responde (se atiende de " + horario.aTexto() + ") 💖";
    }

    /** Lo comparten los avisos de «eso te lo confirma una persona»: así el segundo aviso seguido sale corto. */
    public static final String MARCA_LO_REVISA_UNA_PERSONA = "lo revisa y te lo confirma una persona del equipo";

    /**
     * La IA no supo algo (costo de envío, una política, su clave de rastreo…) y el cliente NO pidió una persona (hallazgo #3 del
     * 2026-12-03): se le avisa que una persona se lo confirma y el bot NO se aparta, sigue contestando lo demás. Texto fijo del
     * sistema, no el de la IA (la IA a veces ofrecía «¿te gustaría que te atendieran?» o prometía «en un momento te atendemos»).
     */
    public static String loRevisaUnaPersona(boolean esPrimeraVez, boolean yaSeLeDijo) {
        if (yaSeLeDijo) {
            return "Eso también " + MARCA_LO_REVISA_UNA_PERSONA + ", ya le avisé 💖 ¿Te ayudo con algo más? 😊";
        }
        return saludo(esPrimeraVez) + "Eso " + MARCA_LO_REVISA_UNA_PERSONA + ": ya le avisé y te responde por aquí en cuanto "
                + "lo vea 💖 Mientras tanto sigo contigo, pregúntame lo que necesites 😊";
    }

    /** Lo mismo fuera del horario: no se promete que «en cuanto lo vea» sea ahorita; se dice el horario una vez (R12). */
    public static String loRevisaUnaPersonaFueraDeHorario(boolean esPrimeraVez, HorarioDeAtencion horario, boolean yaSeLeDijoElHorario) {
        if (yaSeLeDijoElHorario) {
            return "Eso también " + MARCA_LO_REVISA_UNA_PERSONA + " 💖 " + INICIO_AVISO_REPETIDO + ": te responde por aquí en cuanto "
                    + "lo vea (se atiende de " + horario.aTexto() + "). Mientras tanto sigo contigo 😊";
        }
        return saludo(esPrimeraVez) + "Eso " + MARCA_LO_REVISA_UNA_PERSONA + ". " + INICIO_AVISO_FUERA_DE_HORARIO
                + " (nuestro horario de atención es de " + horario.aTexto() + "), pero ya le avisé y te responde por aquí en cuanto "
                + "lo vea 💖 Mientras tanto sigo contigo, pregúntame lo que necesites 😊";
    }

    public static final String MARCA_PEDIDO_A_UN_ADMINISTRADOR = "un administrador se comunica contigo";
    /** El inicio del texto corto («ya le avisé»): también cuenta como «ya se le dijo» para no alternar entre el largo y el corto. */
    public static final String MARCA_PEDIDO_YA_AVISADO = "Ya le avisé al administrador sobre tu pedido";

    /**
     * El cliente preguntó por un pedido que ya hizo (saldo, entrega, cancelarlo…). El bot no sabe de pedidos hechos: texto fijo cordial,
     * el administrador se comunica por aquí. El bot sigue disponible para lo demás.
     */
    public static String suPedidoLoVeUnAdministrador(boolean esPrimeraVez, boolean yaSeLeDijo) {
        if (yaSeLeDijo) {
            return MARCA_PEDIDO_YA_AVISADO + " 💖 En un momento se comunica contigo por aquí 😊";
        }
        return saludo(esPrimeraVez) + "Con gusto 😊 Sobre tu pedido, en un momento " + MARCA_PEDIDO_A_UN_ADMINISTRADOR
                + " por aquí 💖 Mientras tanto, si necesitas otra cosa, aquí estoy.";
    }

    /** Lo mismo fuera del horario: no se promete que sea ahorita; se dice el horario una vez (R12). */
    public static String suPedidoLoVeUnAdministradorFueraDeHorario(boolean esPrimeraVez, HorarioDeAtencion horario, boolean yaSeLeDijoElHorario) {
        if (yaSeLeDijoElHorario) {
            return MARCA_PEDIDO_YA_AVISADO + " 💖 " + INICIO_AVISO_REPETIDO + ": se comunica contigo por aquí en cuanto pueda "
                    + "(se atiende de " + horario.aTexto() + ") 😊";
        }
        return saludo(esPrimeraVez) + "Con gusto 😊 Sobre tu pedido: " + INICIO_AVISO_FUERA_DE_HORARIO + " (nuestro horario de atención es de "
                + horario.aTexto() + "), pero ya le avisé al administrador y se comunica contigo por aquí en cuanto pueda 💖";
    }

    /** El cliente pidió una persona y se arrepintió («mejor no, sigo contigo») antes de que alguien le contestara: el bot vuelve. */
    public static final String SEGUIMOS_CONTIGO = "¡Claro! 😊 Aquí sigo contigo. ¿En qué te ayudo? 💖";
}
