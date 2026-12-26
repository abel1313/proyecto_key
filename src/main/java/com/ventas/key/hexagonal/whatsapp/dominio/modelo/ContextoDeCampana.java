package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.Optional;

/**
 * Lo que el modelo necesita saber de la campaña vigente (regla R25). Java puro: arma el texto a partir de la campaña y del avance
 * del número que escribe; el sistema decide si ya cumplió la meta, el modelo solo repite lo que aquí dice.
 *
 * <p>Se manda SIEMPRE que haya campaña vigente, aunque el bot no tome pedidos: el aviso de la campaña no depende de ese interruptor.</p>
 */
public final class ContextoDeCampana {

    private ContextoDeCampana() {
    }

    /** Se consultó y de verdad no hay campaña vigente: el bot lo dice con amabilidad en vez de inventar una. */
    public static final String SIN_CAMPANA = "CAMPAÑAS: en este momento NO hay ninguna campaña vigente. Si el cliente pregunta por campañas, "
            + "promociones o descuentos de campaña, díselo con amabilidad y no inventes ninguna ni prometas descuentos; puede volver a "
            + "preguntar más adelante.";

    /** No se pudo consultar: el bot NO afirma que no hay campaña (podría haberla). */
    public static final String NO_SE_PUDO_CONSULTAR = "CAMPAÑAS: ahora mismo no puedes consultar si hay una campaña vigente (NO digas que no "
            + "hay ni que sí hay, no inventes nada). Si el cliente pregunta por campañas, dile que una persona se lo confirma y escribe ##HUMANO##.";

    /**
     * @param tomaPedidos el bot arma pedidos (interruptor de la fase 2): solo entonces se habla del QR por correo y del aviso de privacidad
     * @param anunciar    visita nueva (primer mensaje, o volvió después de varias horas): se menciona la campaña en una línea y se ofrece explicarla
     */
    public static String bloque(InfoDeCampana c, Optional<AvanceDeCampana> avance, boolean tomaPedidos, boolean anunciar) {
        boolean tieneMeta = c.meta() != null && c.meta().signum() > 0;
        StringBuilder sb = new StringBuilder("CAMPAÑA VIGENTE «").append(limpio(c.nombre())).append("» (del ")
                .append(c.inicio()).append(" al ").append(c.fin()).append("):\n");
        sb.append("- REGLA DE ORO: usa SOLO los datos de este bloque (nombre, fechas, meta y juguetes). NO inventes beneficios, "
                + "descuentos, regalos, condiciones ni fechas que no estén escritos aquí. Si el cliente pregunta algo que no está aquí, dile que "
                + "una persona se lo confirma y escribe ##HUMANO##.\n");
        if (c.descripcion() != null && !c.descripcion().isBlank()) {
            sb.append("- DESCRIPCIÓN ESCRITA POR EL DUEÑO (es lo ÚNICO que sabes de en qué consiste la campaña aparte de los datos de abajo; úsala tal "
                    + "cual y no le agregues beneficios ni condiciones):\n\"\"\"\n").append(conMarcadores(c.descripcion().trim(), c)).append("\n\"\"\"\n");
        } else {
            sb.append("- La campaña NO tiene una descripción escrita: di solo su nombre, fechas y meta; no expliques en qué "
                    + "consiste más allá de eso.\n");
        }
        if (tieneMeta) {
            sb.append("- Regla de la campaña (así la calcula el sistema): quien junta ").append(TextosDePedido.dinero(c.meta().doubleValue()))
                    .append(" en compras durante la campaña pasa a ser cliente recurrente y los juguetes de la campaña se le dan al "
                            + "precio de campaña. Cada cliente tiene un QR personal para ir sumando.\n");
            sb.append("- QUÉ CUENTA PARA LA META: suma lo que el cliente ya PAGÓ durante la campaña, de CUALQUIER producto de la tienda (bolsas, "
                + "carteras, ropa, termos, lo que sea): lo de contado y lo abonado de un Apartado o de Ir pagando. Un Apartado sin pagar todavía "
                + "no suma. Los juguetes de la MISMA compra con la que quiere cumplir la meta no cuentan para cumplirla. NUNCA digas que «solo "
                + "los juguetes entran en la promoción» ni que los demás productos no cuentan: los demás productos son los que hacen llegar a "
                + "la meta, y los juguetes de la campaña son lo que se compra con precio de campaña al cumplirla.\n");
        } else {
            sb.append("- Esta campaña no tiene meta de compras; explícala solo con lo que dice la lista de juguetes.\n");
        }
        if (!c.juguetes().isEmpty()) {
            sb.append("- Juguetes de la campaña, con su precio de venta. Es para que sepas cuáles entran, NO para listarlos. Es la ÚNICA lista vigente: "
                    + "si en mensajes anteriores se habló de un juguete que NO aparece aquí, ya no se ofrece y NO lo vuelvas a mencionar:\n");
            for (InfoDeCampana.JugueteDeCampana j : c.juguetes()) {
                sb.append("  · ").append(limpio(j.nombre()));
                if (j.codigoBarras() != null && !j.codigoBarras().isBlank()) {
                    sb.append(" (código de barras: ").append(limpio(j.codigoBarras())).append(")");
                }
                // El precio de campaña no viaja: a la IA se le prohíbe decirlo y lo pone el sistema al cumplir la meta (2026-12-25).
                if (j.precioVenta() != null) {
                    sb.append(": ").append(TextosDePedido.dinero(j.precioVenta()));
                }
                sb.append("\n");
            }
        }
        if (anunciar) {
            sb.append("- ANUNCIO OBLIGATORIO EN ESTA RESPUESTA (al cliente todavía no se le ha hablado de la campaña y no sabe que existe): "
                    + "DESPUÉS de saludar y de contestar lo que preguntó, termina tu mensaje con UNA línea que diga el nombre de la campaña y "
                    + "lo que dice este bloque de ella (por ejemplo, que hay juguetes con precio de campaña) y pregunta si quiere que se la "
                    + "expliques. NO la expliques completa si no lo pide. Si no le interesa o cambia de tema, sigue normal y no insistas.\n");
        } else {
            sb.append("- No la ofrezcas en cada mensaje: habla de la campaña solo si el cliente la menciona o pregunta por ella.\n");
        }
        sb.append("- SI PIDE QUE SE LA EXPLIQUES, en corto y sin listar juguetes ni sus precios.");
        if (tieneMeta) {
            // Con estas palabras: GuardianDeRespuestaIa quita las frases de «ya cumpliste», «alcanzaste»…, y la explicación salía sin la meta.
            sb.append(" SIEMPRE di la meta, así: «Junta ").append(TextosDePedido.dinero(c.meta().doubleValue())).append(" en compras del ")
                    .append(c.inicio()).append(" al ").append(c.fin()).append(" y los juguetes de la campaña te salen a precio especial».");
        }
        if (tomaPedidos) {
            sb.append(" Explica también para qué es el QR: le llega al correo que dé con su primer pedido y sirve para ir sumando sus compras "
                    + "hacia la meta; el QR solo NO da el precio de campaña. Ya explicada, no la repitas (revisa el historial).");
        } else {
            sb.append(" Si quiere comprar o conocer su QR, pásalo con una persona (##HUMANO##): por aquí todavía no tomas pedidos.");
        }
        sb.append('\n');
        // Fase D (2026-12-02): el avance de cada cliente es dato sensible. La IA NO lo ve ni da montos: si el cliente pregunta si ya cumplió, el
        // SISTEMA contesta solo sí / no (calculando lo ya pagado + su carrito), y los montos van únicamente en su correo y ticket.
        sb.append("- NUNCA enumeres los juguetes de la campaña: el sistema los muestra de 10 en 10. Si el cliente los pide, contéstale en una línea que "
                + "le muestras la lista y que escriba «ver juguetes de la campaña». Cuando muestres artículos, UNA línea por artículo y máximo 10.\n");
        sb.append("- PRECIOS: muestra SIEMPRE solo el precio de venta (también el de los juguetes de la campaña). El precio de campaña y el tachado "
                + "los pone el SISTEMA cuando el cliente ya aceptó su carrito y cumplió la meta; tú nunca lo calcules ni lo escribas.\n");
        sb.append("- AVANCE DEL CLIENTE: NUNCA digas cuánto lleva, cuánto le falta ni el QR de nadie. Si pregunta si ya cumplió la meta, el sistema le "
                + "contesta solo «sí» o «no»; tú no des cifras. Los montos le llegan a su correo con su ticket. NUNCA des datos de otra persona. "
                + "Si quiere consultar con otro teléfono o correo, dile que una persona le ayuda y usa ##HUMANO##.\n");
        sb.append("- SI DICE QUE YA TIENE SU QR (o pregunta cómo usarlo): NO le digas que con presentarlo se aplica el precio de campaña ni lo busques "
                + "tú: dile que una persona lo valida y escribe ##HUMANO##. No le preguntes tú por su QR.\n");
        if (tomaPedidos) {
            sb.append("- PRIVACIDAD: el aviso de privacidad lo pide el SISTEMA al final de los datos del pedido; tú no lo pidas. Con ese «sí» se crea "
                    + "su QR de la campaña.\n");
        }
        return sb.toString();
    }

    /**
     * ¿El mensaje es un saludo («hola», «buenas tardes», «buen día», «qué tal», «hola, ¿tienes bolsas?»)? Corto (hasta 8 palabras) y empieza con un saludo.
     * Sirve para anunciar la campaña solo cuando el cliente saluda, no con cada pregunta.
     */
    public static boolean esSaludo(String texto) {
        if (texto == null) {
            return false;
        }
        String n = java.text.Normalizer.normalize(texto.toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
        if (n.isEmpty()) {
            return false;
        }
        String[] p = n.split(" ");
        if (p.length > 8) {
            return false;
        }
        String primera = p[0];
        if (primera.matches("h?ola+|hola\\w{0,3}|hols?|hoal|holi+s?|hol|hla+|ola+s|buenas|buenos|buen|hey|saludos|ey")) {
            return true;
        }
        return (primera.equals("que") || primera.equals("q")) && p.length > 1 && p[1].equals("tal");
    }

    /** Palabras que caben en un saludo PURO («hola», «buenas tardes», «buen día», «qué tal», «hola buenas noches»). */
    private static final java.util.Set<String> PALABRAS_DE_SALUDO = java.util.Set.of(
            "hola", "holaa", "holaaa", "holis", "holi", "ola", "olas", "hol", "hla", "buenas", "buenos", "buena", "buen", "dia", "dias",
            "tarde", "tardes", "noche", "noches", "hey", "ey", "saludos", "que", "q", "tal", "onda", "como", "estas", "esta", "estan");

    /**
     * E05 (2026-12-08): ¿el mensaje es SOLO un saludo («Hola», «buenas tardes», «buen día», «hola, ¿qué tal?»), sin pedir nada más?
     * A diferencia de {@link #esSaludo}, «hola, ¿tienes bolsas?» NO es saludo puro (trae una pregunta que hay que contestar).
     */
    public static boolean esSaludoPuro(String texto) {
        if (!esSaludo(texto)) {
            return false;
        }
        String n = java.text.Normalizer.normalize(texto.toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
        String[] p = n.split(" ");
        if (p.length > 5) {
            return false;
        }
        for (String w : p) {
            if (!PALABRAS_DE_SALUDO.contains(w) && !w.matches("h?ola+|holi+s?")) {
                return false;
            }
        }
        return true;
    }

    /**
     * La descripción del dueño puede llevar marcadores que se llenan con los datos reales de la campaña, así el monto nunca queda
     * desactualizado: {@code #META_MONTO} (también {@code #MONTO}), {@code #FECHA_INICIO}, {@code #FECHA_FIN} y {@code #NOMBRE}.
     * Sin meta, {@code #META_MONTO} se deja como "la meta de la campaña".
     */
    static String conMarcadores(String texto, InfoDeCampana c) {
        boolean tieneMeta = c.meta() != null && c.meta().signum() > 0;
        String monto = tieneMeta ? TextosDePedido.dinero(c.meta().doubleValue()) : "la meta de la campaña";
        String r = texto.replaceAll("(?i)#(META_)?MONTO_?", java.util.regex.Matcher.quoteReplacement(monto));
        r = r.replaceAll("(?i)#FECHA_INICIO", java.util.regex.Matcher.quoteReplacement(String.valueOf(c.inicio())));
        r = r.replaceAll("(?i)#FECHA_FIN", java.util.regex.Matcher.quoteReplacement(String.valueOf(c.fin())));
        return r.replaceAll("(?i)#NOMBRE", java.util.regex.Matcher.quoteReplacement(limpio(c.nombre())));
    }

    private static final java.time.format.DateTimeFormatter DIA = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /**
     * R70: la explicación de la campaña cuando el cliente la pide. La escribe el SISTEMA con los mismos datos que lee la IA (la IA unas veces la
     * daba sin el monto de la meta y otras decía que los juguetes nunca cuentan). Si el dueño escribió su descripción, va tal cual.
     */
    public static String explicacionParaCliente(InfoDeCampana c, boolean tomaPedidos) {
        boolean tieneMeta = c.meta() != null && c.meta().signum() > 0;
        String fechas = "del " + c.inicio().format(DIA) + " al " + c.fin().format(DIA);
        String delDueno = c.descripcion() == null ? "" : conMarcadores(c.descripcion().trim(), c);
        StringBuilder sb = new StringBuilder("🎁 La campaña «").append(limpio(c.nombre())).append("» va ").append(fechas).append(".");
        if (!delDueno.isBlank()) {
            sb.append("\n\n").append(delDueno);
        }
        if (tieneMeta) {
            String meta = TextosDePedido.dinero(c.meta().doubleValue());
            // Si el dueño ya dijo el monto o para qué es el QR, no se le dice dos veces al cliente.
            if (!delDueno.contains(meta)) {
                sb.append("\n\nJunta ").append(meta).append(" en compras ").append(fechas)
                        .append(" y los juguetes de la campaña te salen a precio especial. Cuenta lo que ya hayas pagado de cualquier producto de la "
                                + "tienda, de contado o en abonos. Lo único que no cuenta son los juguetes de la misma compra con la que quieras llegar a la meta.");
            }
            if (tomaPedidos && !delDueno.toLowerCase(java.util.Locale.ROOT).matches("(?s).*\\bqr\\b.*")) {
                sb.append("\n\nCon tu primer pedido te llega a tu correo un QR: sirve para ir sumando tus compras hacia la meta. El QR por sí solo no da el "
                        + "precio especial, ese se aplica cuando cumplas la meta.");
            }
        } else if (delDueno.isBlank()) {
            sb.append(" Son juguetes a precio especial.");
        }
        if (!c.juguetes().isEmpty()) {
            sb.append("\n\nSi quieres verlos, escribe «ver juguetes de la campaña» 😊");
        }
        return sb.toString();
    }

    private static String limpio(String t) {
        if (t == null) {
            return "";
        }
        String s = t.replaceAll("[\\p{Cntrl}\\r\\n]+", " ").trim();
        return s.length() > 100 ? s.substring(0, 100) : s;
    }

    /**
     * La lista de juguetes de la campaña que arma el SISTEMA (no la IA, que mostraba solo unos cuantos): {@code pagina} desde 0, de
     * {@code tamano} en {@code tamano}. Con la meta cumplida se ve el precio de venta tachado y el de campaña; si no, el de venta y lo que
     * costaría al cumplirla.
     */
    /** Primer renglón de la lista de campaña que arma el sistema: con él se reconoce que lo último que vio el cliente fue esa lista. */
    public static final String ENCABEZADO_LISTA = "Estos son los juguetes de la campaña:";

    public static String listaParaCliente(InfoDeCampana c, boolean cumplio, int pagina, int tamano) {
        java.util.List<InfoDeCampana.JugueteDeCampana> todos = c.juguetes();
        if (todos.isEmpty()) {
            return "De momento no tenemos juguetes con precio de campaña disponibles 😕";
        }
        int desde = Math.min(Math.max(0, pagina) * tamano, Math.max(0, todos.size() - 1));
        int hasta = Math.min(todos.size(), desde + tamano);
        // Nunca se dice «ya cumpliste» aquí: eso solo lo contesta el sistema cuando el cliente pregunta por su meta.
        StringBuilder sb = new StringBuilder(ENCABEZADO_LISTA).append('\n');
        for (int i = desde; i < hasta; i++) {
            InfoDeCampana.JugueteDeCampana j = todos.get(i);
            sb.append("• *").append(limpio(j.nombre())).append("*");
            if (j.codigoBarras() != null && !j.codigoBarras().isBlank()) {
                sb.append(" (código de barras: ").append(limpio(j.codigoBarras())).append(")");
            }
            sb.append(": ");
            double camp = j.precioCampana().doubleValue();
            if (j.precioVenta() == null || j.precioVenta() <= camp) {
                sb.append(TextosDePedido.dinero(j.precioVenta() == null ? camp : j.precioVenta()));
            } else if (cumplio) {
                sb.append(TextosDePedido.precioMostrado(j.precioVenta(), camp));
            } else {
                // Mientras no se calcule la meta del cliente (acepta su carrito o la pregunta) todo es precio de venta, sin avisos.
                sb.append(TextosDePedido.dinero(j.precioVenta()));
            }
            sb.append('\n');
        }
        sb.append("\nMostrando ").append(desde + 1).append(" a ").append(hasta).append(" de ").append(todos.size()).append(". ");
        sb.append(hasta < todos.size() ? "Dime «ver más» para seguir o el nombre o código del que quieras 😊"
                : "Esos son todos 😊 Dime el nombre o el código del que quieras.");
        return sb.toString();
    }

    private static final java.util.regex.Pattern PIDE_DESCUENTOS = java.util.regex.Pattern.compile(
            "(descuento|precio de campana|precios de campana|ofertas?|promocion|promociones|rebaja)");
    private static final java.util.regex.Pattern PIDE_VER = java.util.regex.Pattern.compile(
            "(muestra|mostrar|ensena|ver|cuales|lista|dame|pasame|manda|que|tienes|hay)");

    private static final java.util.regex.Pattern DUDA_DE_LA_CAMPANA = java.util.regex.Pattern.compile(
            "\\b(qr|(ya |si |no )?(me|nos) toca|cuentan? para|sirven? para|(me|nos) faltan?|(la|mi) meta|como (funciona|participo|le hago|gano|obtengo|consigo)"
            + "|si (ya )?(me )?(llevo|compro|junto|pago|gasto|aparto)|cuanto (hay|tengo) que|a partir de cuanto|hasta cuando|cuando (termina|acaba|empieza|vence))\\b");
    private static final java.util.regex.Pattern PIDE_LA_LISTA = java.util.regex.Pattern.compile(
            "\\b(muestra(me)?|muestrame|mostrar(me)?|ensena(me)?|quiero ver|(para|a) ver|ver (los|las|que)|cuales|lista|que juguetes)\\b");

    private static String sinAcentosMin(String s) {
        return java.text.Normalizer.normalize(s.toLowerCase(), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("[^a-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
    }

    /** «Muéstrame juguetes para ver los descuentos», «¿cuáles están en descuento?»: pide ver los juguetes con su precio de campaña. */
    public static boolean pideVerLosDescuentos(String texto) {
        if (texto == null) {
            return false;
        }
        String n = sinAcentosMin(texto);
        // R63: «ya tengo mi QR, ¿ya me toca el precio de campaña?», «¿hay descuento si llevo 5?» preguntan cómo le toca, no piden la lista: se le
        // enseñaban 10 artículos y nadie le contestaba.
        if (DUDA_DE_LA_CAMPANA.matcher(n).find() && !PIDE_LA_LISTA.matcher(n).find()) {
            return false;
        }
        // «los juguetes de la campaña día de reyes», «qué juguetes hay en la campaña»: también los arma el sistema (10 por página).
        if (n.contains("juguete") && (n.contains("campana") || n.contains("campa a"))) {
            return true;
        }
        return PIDE_DESCUENTOS.matcher(n).find() && (n.contains("juguete") || PIDE_VER.matcher(n).find());
    }

    /** «Ver más», «más», «los siguientes», «otros»: pide la siguiente página de una lista. */
    public static boolean pideVerMas(String texto) {
        if (texto == null) {
            return false;
        }
        String n = sinAcentosMin(texto);
        return n.matches("(si )?(ver )?(muestrame |dame |quiero ver |quiero )?(mas|otros|otras|siguientes|los siguientes|los demas|el resto|mas por favor|ver mas|mas juguetes|otros juguetes)( por favor| gracias)?");
    }
}
