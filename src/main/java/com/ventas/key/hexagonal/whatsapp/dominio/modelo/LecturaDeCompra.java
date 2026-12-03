package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee, con reglas fijas y sin la IA, lo que el cliente escribió al pedir un artículo por su código de barras: qué códigos trae y cuántas
 * piezas pidió («quiero 1 de este 8151010066332», «dos del LCC-236»). Java puro.
 */
public final class LecturaDeCompra {

    private static final Pattern CANDIDATO = Pattern.compile("[A-Za-z0-9#\\-]{5,25}");
    private static final Pattern NUMERO = Pattern.compile("(?<![A-Za-z0-9#-])\\d{1,6}(?![A-Za-z0-9#-])");
    private static final Map<String, Integer> PALABRAS = Map.ofEntries(
            Map.entry("un", 1), Map.entry("uno", 1), Map.entry("una", 1), Map.entry("dos", 2), Map.entry("tres", 3),
            Map.entry("cuatro", 4), Map.entry("cinco", 5), Map.entry("seis", 6), Map.entry("siete", 7), Map.entry("ocho", 8),
            Map.entry("nueve", 9), Map.entry("diez", 10), Map.entry("once", 11), Map.entry("doce", 12), Map.entry("mil", 1000));
    private static final Pattern AFIRMACION = Pattern.compile("(si|ok|okay|claro|dale|va|listo|de acuerdo|esta bien|por favor|sale)");

    private LecturaDeCompra() {
    }

    /** Las palabras que podrían ser un código de barras (5 a 25 caracteres, con al menos un dígito), sin repetir y en orden. */
    public static List<String> candidatosDeCodigo(String texto) {
        List<String> r = new ArrayList<>();
        if (texto == null) {
            return r;
        }
        Matcher m = CANDIDATO.matcher(texto);
        while (m.find()) {
            String c = m.group();
            if (c.chars().anyMatch(Character::isDigit) && !r.contains(c)) {
                r.add(c);
            }
        }
        return r;
    }

    /**
     * Quita del texto las LÍNEAS que traen el código de barras de un artículo que hoy no se ofrece (sin foto, sin stock, deshabilitado…).
     * Es el último candado: aunque la IA repita de memoria un artículo que ya no está en el catálogo, el cliente nunca lo ve.
     *
     * @param fueraDeVenta dice si ese código corresponde a un artículo que NO se ofrece hoy
     */
    public static String sinLineasDeLoQueNoSeOfrece(String texto, java.util.function.Predicate<String> fueraDeVenta) {
        if (texto == null || texto.isBlank()) {
            return texto;
        }
        List<String> quedan = new ArrayList<>();
        boolean quito = false;
        for (String linea : texto.split("\\n", -1)) {
            boolean fuera = false;
            for (String candidato : candidatosDeCodigo(linea)) {
                if (fueraDeVenta.test(candidato)) {
                    fuera = true;
                    break;
                }
            }
            if (fuera) {
                quito = true;
            } else {
                quedan.add(linea);
            }
        }
        return quito ? String.join("\n", quedan).replaceAll("\\n{3,}", "\n\n").trim() : texto;
    }

    private static final java.util.Set<String> PALABRAS_DE_ETIQUETA = java.util.Set.of(
            "codigo", "barras", "precio", "mxn", "pesos", "cuesta", "stock", "disponible", "piezas", "pieza", "campana", "normal");

    /** El texto de una línea sin el código, los precios ni las etiquetas («Precio:», «código de barras:»): lo que queda es el nombre que escribió la IA. */
    private static String soloElNombre(String linea, String codigo) {
        String t = linea == null ? "" : (codigo == null || codigo.isEmpty() ? linea : linea.replace(codigo, " "));
        t = t.replaceAll("\\$\\s?[\\d.,]+", " ").replaceAll("[\\d]+", " ");
        StringBuilder sb = new StringBuilder();
        for (String w : sinAcentos(t).split("[^a-z]+")) {
            if (w.length() >= 3 && !PALABRAS_DE_ETIQUETA.contains(w)) {
                sb.append(w).append(' ');
            }
        }
        return sb.toString().trim();
    }

    /**
     * Candado de «nombre ajeno»: quita lo que redactó la IA cuando junta el nombre de un artículo con el código de OTRO («Camioneta
     * fricción — código 8151010001609» cuando ese código es de «Lancha carros»). Solo juzga si hay un nombre escrito en la línea, o en la línea
     * de arriba si la línea del código no trae nombre (formato «nombre / Precio / Código»); si no hay nombre, no hay con qué comparar y la deja.
     * Al quitar, se quita desde la línea del nombre hasta la del código.
     *
     * @param nombreAjeno recibe (código, nombre escrito) y dice si ese nombre NO corresponde al artículo de ese código
     */
    public static String sinLineasConNombreAjeno(String texto, java.util.function.BiPredicate<String, String> nombreAjeno) {
        if (texto == null || texto.isBlank()) {
            return texto;
        }
        String[] lineas = texto.split("\\n", -1);
        boolean[] quitar = new boolean[lineas.length];
        boolean quito = false;
        for (int i = 0; i < lineas.length; i++) {
            for (String codigo : candidatosDeCodigo(lineas[i])) {
                String nombre = soloElNombre(lineas[i], codigo);
                int desde = i;
                if (nombre.isEmpty()) {
                    // La línea del código no trae nombre: se busca arriba (máx. 3 líneas), saltando blancos y líneas de solo «Precio: $X».
                    for (int j = i - 1; j >= 0 && i - j <= 3; j--) {
                        if (lineas[j].isBlank()) {
                            continue;
                        }
                        if (!candidatosDeCodigo(lineas[j]).isEmpty()) {
                            break;
                        }
                        String arriba = soloElNombre(lineas[j], "");
                        if (!arriba.isEmpty()) {
                            nombre = arriba;
                            desde = j;
                            break;
                        }
                    }
                }
                if (!nombre.isEmpty() && nombreAjeno.test(codigo, nombre)) {
                    for (int k = desde; k <= i; k++) {
                        quitar[k] = true;
                    }
                    quito = true;
                }
            }
        }
        if (!quito) {
            return texto;
        }
        List<String> quedan = new ArrayList<>();
        for (int i = 0; i < lineas.length; i++) {
            if (!quitar[i]) {
                quedan.add(lineas[i]);
            }
        }
        return String.join("\n", quedan).replaceAll("\\n{3,}", "\n\n").trim();
    }

    /** Las piezas que pidió (número o palabra), sin contar el código; null si no dijo cuántas. */
    public static Integer cantidad(String texto, String codigoUsado) {
        if (texto == null) {
            return null;
        }
        String t = texto;
        if (codigoUsado != null && !codigoUsado.isBlank()) {
            t = t.replace(codigoUsado, " ");
        }
        Matcher m = NUMERO.matcher(t);
        if (m.find()) {
            return Integer.valueOf(m.group());
        }
        for (String palabra : sinAcentos(t).split("[^a-z]+")) {
            Integer n = PALABRAS.get(palabra);
            if (n != null) {
                return n;
            }
        }
        return null;
    }

    private static final Pattern PIDE_DATOS_PARA_PAGAR = Pattern.compile(
            "(clabe|cuenta (bancaria|para)|datos (bancarios|de (la )?(cuenta|transferencia)|para (transferir|pagar|depositar))"
                    + "|numero de cuenta|transferencia|transferir|depositar|deposito|anticipo|enganche|adelanto|como (te )?(pago|abono|deposito)"
                    + "|donde (te )?(pago|deposito|transfiero)|a donde (te )?(pago|deposito|transfiero)|quiero (pagar|abonar))");

    /** «Pásame la clabe», «¿cómo te pago?», «quiero dar un anticipo»: pide los datos para pagar. Mensajes largos no cuentan (hasta 15 palabras). */
    public static boolean pideDatosParaPagar(String texto) {
        if (texto == null) {
            return false;
        }
        String t = sinAcentos(texto).replaceAll("[^a-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
        return !t.isEmpty() && t.split(" ").length <= 15 && PIDE_DATOS_PARA_PAGAR.matcher(t).find();
    }

    /** «Mi carrito», «cuánto llevo», «ver juguetes de la campaña»: peticiones claras que NO son la respuesta a «¿es este?» y no deben re-preguntarse. */
    public static boolean pideVerCampanaOCarrito(String texto) {
        String t = sinAcentos(texto == null ? "" : texto).replaceAll("[^a-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
        return t.contains("carrito") || t.contains("llevo") || t.contains("que tengo") || t.contains("campana") || t.contains("juguete") || t.contains("quitar")
                || t.contains("quita") || t.contains("persona") || t.contains("administrador") || t.contains("cancel");
    }

    /** Un «sí», «ok», «dale»… solo (sin más). */
    public static boolean esAfirmacion(String texto) {
        if (texto == null) {
            return false;
        }
        // 👍 👌 ✅ solos (con o sin tono de piel) valen como «sí»
        String soloEmojis = texto.replaceAll("[\\s\\uFE0F\\u200D]|\\uD83C[\\uDFFB-\\uDFFF]", "");
        if (soloEmojis.matches("(\\uD83D\\uDC4D|\\uD83D\\uDC4C|\\u2705|\\uD83D\\uDE4C)+")) {
            return true;
        }
        String t = sinAcentos(texto).replaceAll("[^a-z ]", " ").trim().replaceAll("\\s+", " ");
        return AFIRMACION.matcher(t).matches();
    }

    private static final Pattern FIN_DE_COMPRA = Pattern.compile(
            "(no|no gracias|nada|nada mas|no nada mas|ya nada mas|es todo|eso es todo|ya es todo|es todo gracias|eso es todo gracias|ya es todo gracias"
                    + "|solo eso|solo eso gracias|solo esos|solo es eso|eso seria todo|seria todo|eso es todo por ahora|por ahora es todo)");

    /** «Es todo», «nada más», «no, gracias»… solo (sin más): el cliente terminó de elegir. */
    public static boolean esFinDeCompra(String texto) {
        if (texto == null) {
            return false;
        }
        String t = sinAcentos(texto).replaceAll("[^a-z ]", " ").trim().replaceAll("\\s+", " ");
        return FIN_DE_COMPRA.matcher(t).matches();
    }

    /** «código de barras: X», «Código de barras: X», «cód. barras: X», «cod barras X» (sin importar mayúsculas). */
    private static final Pattern CODIGO_EN_RENGLON = Pattern.compile(
            "(?iu)c[o\u00f3]d(?:igo|\\.)?\\s*(?:de\\s+)?barras\\s*[:\uff1a]?\\s*([A-Za-z0-9#\\-]{3,25})");
    private static final Pattern NEGRITA = Pattern.compile("\\*([^*\\n]{2,80})\\*");
    private static final Pattern QUIERE_COMPRAR = Pattern.compile(
            "\\b(quiero|quisiera|queria|quiera|dame|deme|me das|me da|me pasas|agrega|agregame|agregalo|agregala|anota|anotame|anotalo|llevo|me llevo|"
                    + "me lo llevo|me la llevo|necesito|ocupo|pido|compro|apartame|aparto|apartar|apartalo|apartala|va ese|ese quiero|me interesa|lo quiero|la quiero)\\b");

    /** Un artículo que el bot (o el sistema) le mostró al cliente: el nombre tal como se mostró y su código de barras. */
    public record Mostrado(String nombre, String codigo) {
    }

    private static final Pattern VERBO_HABLAR = Pattern.compile(
            "\\b(hablar|habla|hablarle|hablarles|comunic\\w*|pasa\\w*|pase\\w*|contact\\w*|atienda\\w*|atender\\w*|platicar|conversar|escrib\\w*|chatear|"
                    + "quiero|necesito|ocupo|prefiero|puedo|pueden|podria|podrian|hay|existe)\\b");
    private static final Pattern PERSONA = Pattern.compile(
            "\\b(persona|personas|humano|humana|admin|administrador|administradora|asesor|asesora|encargado|encargada|dueno|duena|vendedor|vendedora|"
                    + "agente|representante|gerente|alguien real|alguien de verdad|alguien del negocio|alguien de la tienda)\\b");
    private static final Pattern NEGADO = Pattern.compile("\\b(no|nunca|tampoco)\\s+(quiero|necesito|ocupo|hace falta|es necesario|gracias|hables|pases|me pases)\\b");
    /** Pregunta o pide VER productos (no es una compra concreta): «quiero ver carritos», «qué tienes», «muéstrame». */
    private static final Pattern NAVEGANDO = Pattern.compile(
            "\\b(ver|veo|muestra|muestrame|mostrar|ensena|ensename|fotos?|imagenes|catalogo|opciones|que tienes|que tienen|cuales|cuanto cuesta|precio|precios)\\b");

    /**
     * ¿Pide hablar con una persona («quiero hablar con una persona», «pásame con un administrador», «necesito un asesor», «hay alguien real?»)?
     * Decide el SISTEMA (no depende de que la IA escriba la marca). Negado («no quiero hablar con una persona») no cuenta.
     */
    public static boolean pidePersona(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        String n = normalizar(texto);
        if (NEGADO.matcher(n).find() || !PERSONA.matcher(n).find()) {
            return false;
        }
        // «una persona» sola puede ser «lo recibe otra persona»: hace falta pedirla (hablar, pasar, comunicar, quiero un asesor…)
        return VERBO_HABLAR.matcher(n).find() && !n.contains("recibe") && !n.contains("recibo") && !n.contains("recoge") && !n.contains("recoja");
    }

    /** ¿Solo está viendo o preguntando (no pidiendo llevarse algo concreto)? */
    public static boolean estaNavegando(String texto) {
        return texto != null && NAVEGANDO.matcher(normalizar(texto)).find();
    }

    private static final Pattern PREGUNTA_SI_HAY = Pattern.compile("\\b(tienes|tienen|tendras|tendran|hay|manejas|manejan|venden|vendes|trabajas|trabajan)\\b");

    /**
     * «¿Tienes la bolsa cartera café?», «¿hay pantalón negro?», «¿manejan carteras coach?»: pregunta si existe un artículo. La contesta el
     * buscador del SISTEMA (con el catálogo real), no la IA, que ofrecía otros artículos o inventaba códigos. Mensajes largos no cuentan.
     */
    public static boolean preguntaSiHay(String texto) {
        if (texto == null) {
            return false;
        }
        String n = normalizar(texto);
        return !n.isEmpty() && n.split(" ").length <= 12 && PREGUNTA_SI_HAY.matcher(n).find();
    }

    /** ¿El cliente está pidiendo llevarse algo («quiero…», «dame…», «me llevo…»)? Preguntar el precio de algo NO cuenta. */
    public static boolean quiereComprar(String texto) {
        return texto != null && QUIERE_COMPRAR.matcher(normalizar(texto)).find();
    }

    /**
     * Los artículos (nombre + código de barras) que aparecen en lo que el bot le escribió al cliente. Lee TODOS los formatos que salen hoy:
     * la lista de la IA («• *NOMBRE* (código de barras: X): $400», con o sin negritas, «Código» con mayúscula, «cód. barras»), el «Encontré:
     * *NOMBRE* — $… — código de barras: X» y el carrito del sistema, y el pie de una foto («NOMBRE / Precio: … / Código de barras: X»).
     * Tolera espacios invisibles de WhatsApp (U+00A0, U+2060…).
     */
    public static List<Mostrado> articulosMostrados(List<String> textosDelBot) {
        List<Mostrado> r = new ArrayList<>();
        if (textosDelBot == null) {
            return r;
        }
        for (String texto : textosDelBot) {
            if (texto == null || texto.isBlank()) {
                continue;
            }
            String[] lineas = limpiarInvisibles(texto).split("\\n");
            for (int i = 0; i < lineas.length; i++) {
                Matcher m = CODIGO_EN_RENGLON.matcher(lineas[i]);
                if (!m.find()) {
                    continue;
                }
                String codigo = m.group(1);
                String nombre = nombreAntesDelCodigo(lineas[i].substring(0, m.start()));
                for (int j = i - 1; nombre == null && j >= 0 && j >= i - 3; j--) {
                    // Pie de foto: el código va en su propio renglón; el nombre es el renglón de arriba que no es el precio ni la liga.
                    String arriba = lineas[j].trim();
                    String a = sinAcentos(arriba);
                    if (arriba.isEmpty() || a.startsWith("precio") || a.startsWith("http")) {
                        continue;
                    }
                    nombre = nombreAntesDelCodigo(arriba);
                }
                if (nombre != null) {
                    r.add(new Mostrado(nombre, codigo));
                }
            }
        }
        return r;
    }

    private static String nombreAntesDelCodigo(String antes) {
        Matcher negrita = NEGRITA.matcher(antes);
        String nombre = null;
        while (negrita.find()) {
            String n = negrita.group(1).trim();
            if (!n.startsWith("$") && n.chars().anyMatch(Character::isLetter)) {
                nombre = n;   // el primer texto en negritas que no es un precio
                break;
            }
        }
        if (nombre == null) {
            String n = antes.replaceAll("~[^~]*~", " ");
            int corte = primerCorte(n);
            n = corte >= 0 ? n.substring(0, corte) : n;
            n = n.replaceAll("^[\\s\\p{So}\\p{Pd}\\u2022\\u00b7*>]+", "")      // viñetas, emojis, guiones
                    .replaceAll("^\\d{1,3}\\s*[.)]\\s+", "")                 // «1. » «2) »
                    .replaceAll("^\\d{1,3}\\s*[\u00d7x]\\s+", "")             // «1 × » del carrito
                    .replaceAll("(?iu)^encontr[e\u00e9]\\s*:?\\s*", "")
                    .replace("*", "").trim();
            nombre = n;
        }
        nombre = nombre.replaceAll("[\\s:\\-\u2013\u2014(]+$", "").trim();
        return nombre.length() < 3 || nombre.chars().noneMatch(Character::isLetter) ? null : nombre;
    }

    private static int primerCorte(String n) {
        int corte = -1;
        for (String s : new String[]{"(", "$", " \u2014 ", " \u2013 ", " - ", ": "}) {
            int i = n.indexOf(s);
            if (i > 0 && (corte < 0 || i < corte)) {
                corte = i;
            }
        }
        return corte;
    }

    /**
     * El cliente nombró un artículo que el bot acaba de mostrar («quiero 1 bolsa tote bag de favor»): devuelve su código de barras.
     * Cuenta si (a) TODAS las palabras del nombre mostrado están en lo que escribió, o (b) lo que escribió (sin «quiero», «de favor», la
     * cantidad…) son palabras del nombre («quiero la tote bag»). Gana la coincidencia completa más larga; si dos artículos distintos empatan, o
     * la coincidencia parcial sirve para más de uno, devuelve null (no se adivina: sigue la conversación).
     */
    public static String codigoDeLoMostrado(String mensajeCliente, List<String> textosDelBot) {
        if (mensajeCliente == null || textosDelBot == null) {
            return null;
        }
        java.util.Set<String> dichas = palabrasConValor(mensajeCliente);
        if (dichas.isEmpty()) {
            return null;
        }
        String mejorCodigo = null;
        int mejorLargo = 0;
        boolean empate = false;
        java.util.Set<String> parciales = new java.util.LinkedHashSet<>();
        for (Mostrado mostrado : articulosMostrados(textosDelBot)) {
            java.util.Set<String> delNombre = palabrasConValor(mostrado.nombre());
            if (delNombre.isEmpty()) {
                continue;
            }
            if (dichas.containsAll(delNombre)) {
                int largo = normalizar(mostrado.nombre()).length();
                if (largo > mejorLargo) {
                    mejorLargo = largo;
                    mejorCodigo = mostrado.codigo();
                    empate = false;
                } else if (largo == mejorLargo && !mostrado.codigo().equalsIgnoreCase(mejorCodigo)) {
                    empate = true;
                }
            } else if (delNombre.containsAll(dichas) && dichas.stream().anyMatch(p -> p.length() >= 4)) {
                parciales.add(mostrado.codigo().toUpperCase(Locale.ROOT));
            }
        }
        if (mejorCodigo != null) {
            return empate ? null : mejorCodigo;
        }
        if (parciales.size() == 1) {
            String unico = parciales.iterator().next();
            for (Mostrado mostrado : articulosMostrados(textosDelBot)) {
                if (mostrado.codigo().equalsIgnoreCase(unico)) {
                    return mostrado.codigo();
                }
            }
        }
        return null;
    }

    private static final java.util.Set<String> SIN_VALOR = java.util.Set.of(
            "quiero", "quisiera", "queria", "quiera", "dame", "deme", "da", "das", "me", "mi", "mis", "te", "tu", "la", "el", "los", "las", "lo",
            "le", "les", "un", "una", "uno", "unos", "unas", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once",
            "doce", "mil", "de", "del", "al", "a", "en", "con", "por", "para", "favor", "porfa", "porfavor", "plis", "pls", "please", "y", "o",
            "que", "si", "no", "este", "esta", "ese", "esa", "esto", "eso", "estos", "estas", "esos", "esas", "aqui", "ahi", "pieza", "piezas",
            "pz", "pza", "pzs", "llevo", "lleva", "llevar", "compro", "comprar", "pido", "pedir", "agrega", "agregame", "agregalo", "agregala",
            "agregar", "anota", "anotame", "anotalo", "aparta", "apartame", "apartalo", "apartala", "apartar", "aparto", "necesito", "ocupo",
            "busco", "tambien", "mas", "otra", "otro", "solo", "gracias", "hola", "ok", "va", "sale", "bueno", "buena", "tienes", "tienen", "hay",
            "codigo", "barras", "cod", "precio", "seria", "interesa", "pasas", "ya", "es", "son", "su", "sus", "nos", "nomas", "nada");

    /** Palabras que identifican algo (sin «quiero», «de favor», números…), en singular sencillo («bolsas» → «bolsa»). */
    private static java.util.Set<String> palabrasConValor(String texto) {
        java.util.Set<String> r = new java.util.LinkedHashSet<>();
        for (String p : normalizar(texto).split(" ")) {
            if (p.isEmpty() || p.chars().allMatch(Character::isDigit) || SIN_VALOR.contains(p)) {
                continue;
            }
            r.add(p.length() > 4 && p.endsWith("s") ? p.substring(0, p.length() - 1) : p);
        }
        return r;
    }

    private static final Map<String, Integer> ORDINALES = Map.ofEntries(
            Map.entry("primera", 1), Map.entry("primero", 1), Map.entry("primer", 1), Map.entry("segunda", 2), Map.entry("segundo", 2),
            Map.entry("tercera", 3), Map.entry("tercero", 3), Map.entry("cuarta", 4), Map.entry("cuarto", 4), Map.entry("quinta", 5),
            Map.entry("quinto", 5));
    private static final Pattern ELIGE_NUMERO = Pattern.compile(
            "(?:(?:quiero|dame|me llevo|la|el|opcion|numero|la opcion|el numero|la del|el del|la de|el de)\\s+)*(\\d{1,2}|[a-z]+)");

    private static final Pattern CANTIDAD_SOLA = Pattern.compile(
            "(?:(?:quiero|dame|me llevo|ponme|mandame|son|serian|seran)\\s+)?(\\d{1,2})(?:\\s+(?:pieza|piezas|pza|pzas|unidad|unidades))?");

    /** El mensaje es solo una cantidad («2», «quiero 3», «2 piezas»): la cantidad, o null. Para cuando se espera un sí/no sobre un artículo. */
    public static Integer cantidadSola(String texto) {
        if (texto == null) {
            return null;
        }
        Matcher m = CANTIDAD_SOLA.matcher(normalizar(texto));
        return m.matches() ? Integer.valueOf(m.group(1)) : null;
    }

    private static final Pattern QUIERE_UN_NUMERO = Pattern.compile("(?:quiero|dame|me llevo|ponme|mandame)\\s+(\\d{1,2})");

    /**
     * «quiero 2» justo después de una lista numerada puede ser la opción 2 o 2 piezas: no es lenguaje, es ambiguo. Devuelve ese número
     * cuando el mensaje es solo «verbo de querer + número» (para preguntar); «2», «la 2» u «opción 2» siguen siendo la opción, y
     * «quiero 2 piezas» es cantidad. Null si no es el caso ambiguo.
     */
    public static Integer numeroAmbiguoEnEleccion(String texto) {
        if (texto == null) {
            return null;
        }
        Matcher m = QUIERE_UN_NUMERO.matcher(normalizar(texto));
        return m.matches() ? Integer.valueOf(m.group(1)) : null;
    }

    /**
     * El cliente contesta cuál de varias opciones quiere (mismo código, varias tallas o colores): «2», «la 2», «la segunda», «la rosa».
     * Devuelve la posición (desde 0) o -1 si no se entiende o sirve para más de una.
     */
    public static int eleccion(String texto, List<String> nombresDeLasOpciones) {
        if (texto == null || nombresDeLasOpciones == null || nombresDeLasOpciones.isEmpty()) {
            return -1;
        }
        String t = normalizar(texto);
        Matcher m = ELIGE_NUMERO.matcher(t);
        if (m.matches()) {
            String dicho = m.group(1);
            Integer n = dicho.chars().allMatch(Character::isDigit) ? Integer.valueOf(dicho) : ORDINALES.get(dicho);
            if (n != null) {
                return n >= 1 && n <= nombresDeLasOpciones.size() ? n - 1 : -1;
            }
        }
        return eleccionPorNombre(texto, nombresDeLasOpciones);
    }

    /**
     * Cuál de varias opciones nombró el cliente por lo que la distingue (la talla o el color: las palabras que NO comparten todas):
     * «quiero la bolsa tote bag rosa» → la rosa. -1 si no nombró ninguna o sirve para más de una. No lee números (ahí el «1» es la cantidad).
     */
    public static int eleccionPorNombre(String texto, List<String> nombresDeLasOpciones) {
        if (texto == null || nombresDeLasOpciones == null || nombresDeLasOpciones.isEmpty()) {
            return -1;
        }
        java.util.Set<String> dichas = sinGenero(palabrasConValor(texto));
        java.util.Set<String> comunes = null;
        List<java.util.Set<String>> porOpcion = new ArrayList<>();
        for (String nombre : nombresDeLasOpciones) {
            java.util.Set<String> p = sinGenero(palabrasConValor(nombre));
            porOpcion.add(p);
            if (comunes == null) {
                comunes = new java.util.HashSet<>(p);
            } else {
                comunes.retainAll(p);
            }
        }
        int elegida = -1;
        for (int i = 0; i < porOpcion.size(); i++) {
            java.util.Set<String> propias = new java.util.HashSet<>(porOpcion.get(i));
            propias.removeAll(comunes);
            propias.removeIf(p -> p.length() < 2 || p.equals("tall"));   // «talla» sola no distingue
            boolean nombrada = propias.stream().anyMatch(dichas::contains);
            if (nombrada) {
                if (elegida >= 0) {
                    return -1;   // lo que dijo sirve para dos opciones: se pregunta
                }
                elegida = i;
            }
        }
        return elegida;
    }

    /** «negra» y «negro», «roja» y «rojo» cuentan igual al elegir una opción. */
    private static java.util.Set<String> sinGenero(java.util.Set<String> palabras) {
        java.util.Set<String> r = new java.util.HashSet<>();
        for (String p : palabras) {
            r.add(p.length() >= 4 && (p.endsWith("a") || p.endsWith("o")) ? p.substring(0, p.length() - 1) : p);
        }
        return r;
    }

    /** Lo que el bot pregunta cuando ya va a pedir los datos del pedido (quién recibe, lugar, nombre, correo, teléfono, forma de apartado…). */
    private static final Pattern PREGUNTA_DE_DATOS = Pattern.compile(
            "(lo recib|la recib|los recib|las recib|quien recib|quien lo recib|quien la recib|recibe otra persona|recibes tu|a nombre de|tu nombre"
                    + "|como te llamas|tu correo|tu email|tu telefono|tu numero|este mismo numero|numero de contacto|en que lugar|a que lugar"
                    + "|que lugar te|donde te lo|donde te la|donde se lo|donde se la|donde lo entreg|donde la entreg|donde te entreg|lugar de entrega"
                    + "|cual lugar|en cual de esos lugares|tu direccion|apartado o ir pagando|ir pagando o|forma de apartado|forma de pago"
                    + "|aviso de privacidad|mismos datos|sigues usando|tus datos)");
    /** Afirmaciones que dan por hecho un dato que el cliente no dio en esta compra. */
    private static final Pattern DA_POR_HECHO = Pattern.compile(
            "(ya tengo tu nombre|ya tengo tus datos|ya tengo tu correo|ya tengo tu telefono|te pido tus datos|necesito tus datos)");

    /**
     * ¿La respuesta de la IA ya está pidiendo (o dando por hechos) los datos del pedido? Solo se revisan las PREGUNTAS («¿…?») y unas pocas
     * afirmaciones («ya tengo tu nombre…»), para no frenar una respuesta que solo dice en qué lugares entregamos. Se usa con la venta en
     * curso VACÍA: ahí ningún dato se puede pedir todavía (R34).
     */
    public static boolean pideDatosDelPedido(String respuesta) {
        if (respuesta == null || respuesta.isBlank()) {
            return false;
        }
        String t = sinAcentos(limpiarInvisibles(respuesta));
        if (DA_POR_HECHO.matcher(t.replaceAll("\\s+", " ")).find()) {
            return true;
        }
        // Cada oración que lleva «?» completa: «Lo recibes tú, ¿correcto?» cuenta aunque el «¿» esté a la mitad.
        for (String oracion : t.split("[.!\\n]+")) {
            if (oracion.indexOf('?') >= 0 && PREGUNTA_DE_DATOS.matcher(oracion.replaceAll("\\s+", " ")).find()) {
                return true;
            }
        }
        return false;
    }

    private static String limpiarInvisibles(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFC)
                .replaceAll("[\u00a0\u2007\u202f]", " ")
                .replaceAll("[\u200b-\u200d\u2060\ufeff]", "");
    }

    private static String normalizar(String s) {
        return sinAcentos(s).replaceAll("[^a-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
    }

    private static final Pattern NEGACION = Pattern.compile("(no|nel|no es ese|no es esa|ese no|esa no|no ese|no esa|no gracias|otro|otra|ninguno)");

    private static final Pattern EMPIEZA_AFIRMANDO = Pattern.compile(
            "^(si|sii+|sip|simon|claro|correcto|exacto|exactamente|ese|esa|ese mismo|esa misma|dale|ok|okay|va|vale|asi es|afirmativo|perfecto|aja|uhum|por supuesto|desde luego|de acuerdo|listo|sale"
                    + "|agrega\\w*|anade\\w*|ponl[oa]|metel[oa]|me l[oa] llevo|l[oa] quiero|ese quiero|esa quiero|ese es|esa es|el mismo|la misma|l[oa] (podrias|puedes|podemos) agregar\\w*|(podrias|puedes) agregar\\w*|me l[oa] agregas|me l[oa] anades)\\b.*");

    /**
     * «Sí» al confirmar un artículo: acepta también «sí, es correcto», «ese mismo», «claro que sí»… mientras no traiga un «no».
     * (Más amplio que {@link #esAfirmacion}, que solo acepta la palabra sola.)
     */
    public static boolean esConfirmacion(String texto) {
        if (texto == null) {
            return false;
        }
        if (esAfirmacion(texto)) {
            return true;
        }
        String t = normalizar(texto);
        return !t.isEmpty() && t.length() <= 60 && EMPIEZA_AFIRMANDO.matcher(t).matches()
                && !java.util.Arrays.asList(t.split(" ")).contains("no");
    }

    /** «Quiero ver las fotos de mis productos», «mándame foto de lo que llevo»: pide fotos de lo que ya lleva en su pedido. */
    public static boolean pideFotosDeLoQueLleva(String texto) {
        if (texto == null) {
            return false;
        }
        String t = " " + normalizar(texto) + " ";
        boolean foto = t.contains(" foto") || t.contains(" imagen") || t.contains(" verlos ") || t.contains(" verlo ");
        boolean suyo = t.contains(" mis ") || t.contains(" llevo ") || t.contains(" pedido ") || t.contains(" carrito ")
                || t.contains(" elegi ") || t.contains(" escogi ") || t.contains(" agregue ") || t.contains(" los que ") || t.contains(" lo que ");
        return foto && suyo;
    }

    /** «¿Me muestras una foto de este artículo?»: pide la foto de UN artículo (la de lo que ya lleva va por {@link #pideFotosDeLoQueLleva}). */
    public static boolean pideFoto(String texto) {
        if (texto == null) {
            return false;
        }
        String t = " " + normalizar(texto) + " ";
        return t.contains(" foto") || t.contains(" fotografia") || t.contains(" imagen") || t.contains(" como es ") || t.contains(" como se ve ");
    }

    private static final Pattern RENGLON_DE_ARTICULO = Pattern.compile("^\\s*[\u2022\\-\\*\u2043]?\\s*.*c[o\u00f3]d(igo|\\.)?\\s*(de\\s+)?barras.*$", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Renglón que abre un artículo: viñeta + nombre en negritas («• *MOCHILA NACIONAL* …»). */
    private static final Pattern INICIO_DE_ARTICULO = Pattern.compile("^\\s*[•\\-\\*⁃]\\s*\\*[^*\\n]{2,80}\\*");
    /** Línea que continúa al artículo de arriba («- Precio: $250», «- Código de barras: X», o con sangría). */
    private static final Pattern CONTINUA_ARTICULO = Pattern.compile(
            "(?iu)^\\s*[•\\-\\*⁃]?\\s*(precio|c[oó]d|stock|color|talla|marca|disponible|\\$)|^\\s{2,}\\S");

    /**
     * Tope de artículos por respuesta (decisión del dueño: máximo 10 y variados). Si la respuesta trae más de {@code max} renglones de artículo
     * (los que llevan «código de barras»), se queda con {@code max} AL AZAR (sin cambiar su orden) para que no salgan siempre los mismos, y
     * avisa que hay más. Lo que no es renglón de artículo (saludo, cierre) se conserva.
     */
    public static String limitarArticulos(String texto, int max, java.util.Random azar) {
        if (texto == null || max < 1) {
            return texto;
        }
        String[] lineas = limpiarInvisibles(texto).split("\\n", -1);
        // Un artículo es un BLOQUE: su renglón («• *Nombre* …») y las líneas que lo continúan («- Precio: $250», «- Código de barras: X»).
        // Se cuentan los bloques con o sin código de barras (antes solo las líneas con código y la lista multilínea se pasaba del tope).
        int[] bloqueDe = new int[lineas.length];
        java.util.Arrays.fill(bloqueDe, -1);
        int bloques = 0;
        boolean abierto = false;
        for (int i = 0; i < lineas.length; i++) {
            String l = lineas[i];
            boolean inicio = INICIO_DE_ARTICULO.matcher(l).find()
                    || (!abierto && RENGLON_DE_ARTICULO.matcher(l).matches() && CODIGO_EN_RENGLON.matcher(l).find());
            if (inicio) {
                abierto = true;
                bloqueDe[i] = bloques++;
            } else if (abierto && !l.isBlank() && CONTINUA_ARTICULO.matcher(l).find()) {
                bloqueDe[i] = bloques - 1;
            } else {
                abierto = false;
            }
        }
        if (bloques <= max) {
            return texto;
        }
        List<Integer> quitar = new ArrayList<>();
        for (int b = 0; b < bloques; b++) {
            quitar.add(b);
        }
        java.util.Collections.shuffle(quitar, azar);
        java.util.Set<Integer> fueraBloques = new java.util.HashSet<>(quitar.subList(0, bloques - max));
        java.util.Set<Integer> fuera = new java.util.HashSet<>();
        for (int i = 0; i < lineas.length; i++) {
            if (bloqueDe[i] >= 0 && fueraBloques.contains(bloqueDe[i])) {
                fuera.add(i);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lineas.length; i++) {
            if (!fuera.contains(i)) {
                sb.append(lineas[i]);
                if (i < lineas.length - 1) {
                    sb.append('\n');
                }
            }
        }
        return sb.toString().replaceAll("\\n{3,}", "\n\n").trim()
                + "\n\nTengo más opciones 😊 Dime qué tipo de producto buscas (por ejemplo carros o muñecas) y te muestro de ese.";
    }

    /**
     * Reescribe cada renglón de artículo de la respuesta de la IA («• *X* (código de barras: Y): $…») con lo que diga {@code renglonPorCodigo}
     * (nombre y precio SALIDOS DE LA BASE, con la misma regla de precios de todo el bot). Si devuelve null para un código, ese renglón se deja tal cual.
     */
    public static String reescribirRenglonesDeArticulo(String texto, java.util.function.BiFunction<String, String, String> renglonPorCodigo) {
        if (texto == null || texto.isBlank()) {
            return texto;
        }
        String[] lineas = limpiarInvisibles(texto).split("\\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lineas.length; i++) {
            String linea = lineas[i];
            if (RENGLON_DE_ARTICULO.matcher(linea).matches()) {
                Matcher m = CODIGO_EN_RENGLON.matcher(linea);
                if (m.find()) {
                    String nuevo = renglonPorCodigo.apply(m.group(1), linea);
                    if (nuevo != null) {
                        linea = nuevo;
                    }
                }
            }
            sb.append(linea);
            if (i < lineas.length - 1) {
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    /** Un «no», «ese no», «otro»… solo (sin más): no es el artículo que se le confirmó. */
    public static boolean esNegacion(String texto) {
        return texto != null && NEGACION.matcher(normalizar(texto)).matches();
    }

    /** El cliente eligió por el ID del artículo («el 1543», «id 1543»). Devuelve la posición (desde 0) o -1. */
    public static int eleccionPorId(String texto, List<Integer> ids) {
        if (texto == null || ids == null) {
            return -1;
        }
        Matcher m = Pattern.compile("\\d{1,9}").matcher(texto);
        while (m.find()) {
            int n = Integer.parseInt(m.group());
            int i = ids.indexOf(n);
            if (i >= 0) {
                return i;
            }
        }
        return -1;
    }

    private static String sinAcentos(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
