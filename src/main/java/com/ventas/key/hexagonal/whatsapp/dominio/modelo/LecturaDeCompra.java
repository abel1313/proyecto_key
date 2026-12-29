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
    private static final Map<String, Integer> PALABRAS = Map.ofEntries(
            Map.entry("un", 1), Map.entry("uno", 1), Map.entry("una", 1), Map.entry("dos", 2), Map.entry("tres", 3),
            Map.entry("cuatro", 4), Map.entry("cinco", 5), Map.entry("seis", 6), Map.entry("siete", 7), Map.entry("ocho", 8),
            Map.entry("nueve", 9), Map.entry("diez", 10), Map.entry("once", 11), Map.entry("doce", 12), Map.entry("trece", 13), Map.entry("catorce", 14), Map.entry("quince", 15),
            Map.entry("veinte", 20), Map.entry("treinta", 30), Map.entry("cuarenta", 40), Map.entry("cincuenta", 50), Map.entry("cien", 100),
            Map.entry("ciento", 100), Map.entry("mil", 1000));
    private static final Pattern AFIRMACION = Pattern.compile("(si|ok|okay|claro|dale|va|listo|de acuerdo|esta bien|por favor|sale"
            // C4-06 (2026-12-10): «ándale», «pues sí» y otras formas de decir sí se quedaban en «no entendí si lo quieres»
            + "|andale|orale|simon|sip|pues si|correcto|exacto|asi es|eso es|eso mismo|vale|adelante)");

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

    /**
     * Las piezas que pidió (número o palabra), sin contar el código; null si no dijo cuántas. Un precio («a $10», «en 50 pesos», «por 80»)
     * NO es la cantidad, ni «talla 2» ni «1.5 litros»; una cantidad que no sirve («0», «-3», «1.5», «un montón») da null
     * (ver {@link #cantidadNoValida(String, String)}).
     */
    public static Integer cantidad(String texto, String codigoUsado) {
        if (texto == null) {
            return null;
        }
        return cantidadEn(paraLeerCantidad(texto, codigoUsado));
    }

    /** La cantidad de un texto ya preparado ({@link #paraLeerCantidad}): el primer número (sin medidas) o, si no hay, la primera palabra. */
    private static Integer cantidadEn(String t) {
        if (cantidadNoValidaEn(t)) {
            return null;
        }
        NumeroEscrito n = primerNumero(t);
        if (n != null) {
            return (int) n.valor();
        }
        for (String palabra : t.split("[^a-z]+")) {   // ya viene en minúsculas y sin acentos
            Integer p = PALABRAS.get(palabra);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    // ─────────────── Ronda 2 (R2-A, 2026-12-10): UNA sola lectura de «N <artículo>» ───────────────

    /** «el 2», «la 3», «opción 2», «#2»: el número de una opción de la lista (o «para el 24»), no las piezas. «Las 2», «los 3» sí son piezas. */
    private static final Pattern NUMERO_DE_OPCION = Pattern.compile(
            "(?<![a-z0-9])(?:(?:el|la|opcion|opciones)\\s+#?\\s*|#\\s*)\\d{1,2}(?![a-z0-9]|[.,]\\d)");
    /** «medida 2», «tamaño 3»: la medida del artículo (igual que «talla 2»), no las piezas. */
    private static final Pattern MEDIDA_DEL_ARTICULO = Pattern.compile("\\b(?:medidas?|tamanos?)\\b\\s*:?\\s*#?\\s*[a-z0-9.,/-]+");

    /**
     * Ronda 2 (R2-A, 2026-12-10): LA lectura de las piezas cuando el cliente nombra un artículo («quiero 2 moto caja», «2 moto caja», «quiero
     * cien moto caja», «dame una bolsa roja», «quiero 3 del 201701000249»). Es la MISMA en todas las ramas: la búsqueda por nombre
     * ({@link BusquedaDeArticulos#extraer}), la lista a la vista (elegir por nombre y el uno por uno), el artículo que ya se le mostró (con su
     * código), el «¿Es este?» que espera y la cantidad que escribió la IA; así ninguna pierde la cantidad (antes, con la lista del sistema a la
     * vista, «quiero 2 moto caja» elegía la moto caja SIN las 2 piezas). No son piezas: el código usado, un precio, «talla 2», «medida 2»,
     * «3 años», el número de una opción («el 2», «la 2», «opción 2») ni una cantidad que no sirve («0», «-3», «1.5», «un montón»: null).
     * Más del tope (1000, «mil») sí se devuelve: quien la usa avisa que no hay esa cantidad. null si no dijo cuántas.
     */
    public static Integer piezasConElArticulo(String texto, String codigoUsado) {
        if (texto == null) {
            return null;
        }
        String t = MEDIDA_DEL_ARTICULO.matcher(paraLeerCantidad(texto, codigoUsado)).replaceAll(" ");
        return cantidadEn(NUMERO_DE_OPCION.matcher(t).replaceAll(" "));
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

    /**
     * E04 (2026-12-08): un «sí» suelto que no contesta nada. Es afirmación sola (no «es todo») y lo ÚLTIMO que dijo el bot no le pregunta nada
     * que se conteste con «sí» (no trae «?»), o es una pregunta abierta de nombre/código («¿qué otro te gustaría? Dime su nombre o su código»).
     * Si el bot le hizo una pregunta de sí/no («¿Quieres que te la explique?») devuelve false y sigue la IA. Sin texto del bot: false.
     * El servicio además revisa que no haya NADA pendiente en el estado de la compra.
     */
    public static boolean esSiSinPreguntaQueLoAcepte(String texto, String ultimoDelBot) {
        if (!esAfirmacion(texto) || esFinDeCompra(texto) || ultimoDelBot == null || ultimoDelBot.isBlank()) {
            return false;
        }
        String b = sinAcentos(ultimoDelBot);
        if (!b.contains("?")) {
            return true;
        }
        // Pregunta abierta: pide el nombre o el código (entoncesCual, queMasQuieres, teAyudoABuscar, queTeGustariaLlevar).
        return b.contains("nombre o") && b.contains("codigo");
    }

    /** E04 t6-t10, t16 (2026-12-08): «no», «nel», «claro que no», «para nada», «mmm», «ajá», «sí pero no»… solos (sin más). */
    private static final Pattern NO_O_MULETILLA = Pattern.compile(
            "(no|no no|nel|nop|nope|nones|nel pastel|claro que no|pues no|mejor no|ahorita no|por ahora no|no por ahora|para nada|de ninguna manera"
                    + "|si pero no|si no|m+|hm+|mh+|e+h+|a+h+|aja+|aha+|aja si|aja no|ajam|mmm no|mmm si)");

    public static boolean esNoOMuletillaSuelta(String texto) {
        if (texto == null) {
            return false;
        }
        String t = sinAcentos(texto).replaceAll("[^a-z ]", " ").trim().replaceAll("\\s+", " ");
        return !t.isEmpty() && NO_O_MULETILLA.matcher(t).matches();
    }

    /** E05 (ronda 4, 2026-12-08): muletillas que NO son un «sí» claro al resumen del carrito ni a las preguntas de sí/no de identidad. */
    private static final Pattern MULETILLA_DE_CONFIRMACION = Pattern.compile(
            "(o+k+|o+k+e+y+|o+k+a+y+|o+k+i+s?|va+|o+ra+le+|ora|a+nda+le+|da+le+|a+ja+|ajam|a+ha+|u+h*u+m+|m{2,}|h+m+|simo+n|sa+le+|bueno+|vale+"
                    + "|a+h+|e+h+)");
    /** Relleno que puede acompañar a la muletilla («va que va», «ok gracias», «sale pues») sin volverla un «sí». */
    private static final java.util.Set<String> RELLENO_DE_MULETILLA = java.util.Set.of("pues", "que", "gracias", "entonces", "y", "ps");

    /**
     * E05 (ronda 4, 2026-12-08): true si TODO lo que escribió son muletillas («ok», «okey», «va», «órale», «dale», «ajá», «mmm», «simón»,
     * «sale», «bueno»), solas o con relleno («va que va», «ok gracias»). En el resumen del carrito («¿Estás seguro de que es todo?») y en
     * las preguntas de sí/no de identidad NO cuentan como «sí»: ahí solo valen «sí», «sí, es todo», «correcto», «confirmo», «así es»,
     * «claro» (y «no»). Basta una palabra que no sea muletilla para que sea false: «ok sí» o «bueno, es todo» confirman.
     */
    public static boolean esMuletillaDeConfirmacion(String texto) {
        if (texto == null) {
            return false;
        }
        String t = sinAcentos(texto).replaceAll("[^a-z ]", " ").trim().replaceAll("\\s+", " ");
        if (t.isEmpty()) {
            return false;
        }
        boolean alguna = false;
        for (String p : t.split(" ")) {
            if (MULETILLA_DE_CONFIRMACION.matcher(p).matches()) {
                alguna = true;
            } else if (!RELLENO_DE_MULETILLA.contains(p)) {
                return false;
            }
        }
        return alguna;
    }

    /**
     * E04 (2026-12-08): un «no»/«nel»/«mmm»/«ajá» suelto que no contesta nada. Mismo criterio que {@link #esSiSinPreguntaQueLoAcepte}: lo
     * ÚLTIMO del bot no trae «?», o es la pregunta abierta de nombre/código. Si el bot preguntó algo de sí/no devuelve false (sigue su flujo).
     */
    public static boolean esNoSinPreguntaQueLoAcepte(String texto, String ultimoDelBot) {
        if (!esNoOMuletillaSuelta(texto) || ultimoDelBot == null || ultimoDelBot.isBlank()) {
            return false;
        }
        String b = sinAcentos(ultimoDelBot);
        return !b.contains("?") || (b.contains("nombre o") && b.contains("codigo"));
    }

    private static final Pattern CLIENTE_SE_DESPIDE = Pattern.compile(
            "\\b(gracias|adios|hasta luego|hasta pronto|hasta manana|nos vemos|bye|bai|chao|chau|ya no quiero nada|no quiero nada|ya me voy"
                    + "|buenas noches|cuidate|saludos)\\b");

    /** El cliente se despidió («gracias», «adiós», «hasta luego», «bye», «ya no quiero nada»…): ahí la despedida del bot sí va. */
    public static boolean clienteSeDespide(String texto) {
        return texto != null && CLIENTE_SE_DESPIDE.matcher(normalizar(texto)).find();
    }

    private static final Pattern GROSERIA = Pattern.compile(
            "\\b(pendej\\w*|idiota\\w*|estupid\\w*|imbecil\\w*|chinga\\w*|ching\\w*|verga\\w*|mierda\\w*|cabron\\w*|put[oa]s?|pinche\\w*|culer\\w*"
                    + "|mamon\\w*|joto|naco|zorra|perra|baboso\\w*|tarad[oa]\\w*|inutil)\\b");

    /**
     * Señal de abuso real en lo que escribió el cliente: groserías, letras sin sentido («asdjklasdjl», palabras largas sin vocales) o un mensaje
     * largo (ahí puede ser spam o algo sin relación con la tienda y se respeta el ##FAREWELL## de la IA). Las muletillas («mmm», «ajá») no cuentan.
     */
    public static boolean pareceAbuso(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        String n = normalizar(texto);
        if (GROSERIA.matcher(n).find()) {
            return true;
        }
        String[] palabras = n.isEmpty() ? new String[0] : n.split(" ");
        if (palabras.length > 6) {
            return true;
        }
        for (String p : palabras) {
            if (!esMuletillaORisa(p) && esPalabraBasura(p)) {
                return true;
            }
        }
        return false;
    }

    /** «mmm», «aaa» (muletilla) o «jsjs», «jaja», «xd» (risa): no es basura. */
    private static boolean esMuletillaORisa(String p) {
        return p.matches("(.)\\1*") || p.matches("[jsahexq]+");
    }

    /** Palabra que parece tecleo al azar: «sdfg», «qwrt», «asdjklasdjl», «asdfgh». */
    private static boolean esPalabraBasura(String p) {
        if (p.length() >= 4 && !p.matches(".*[aeiou].*")) {
            return true;   // «sdfg», «qwrt»
        }
        if (p.length() >= 9 && p.replaceAll("[aeiou]", "").length() * 10 >= p.length() * 8) {
            return true;   // «asdjklasdjl»: casi pura consonante
        }
        return p.length() >= 7 && (p.contains("asd") || p.contains("qwe") || p.contains("jkl") || p.contains("sdf"));   // tecleo al azar
    }

    private static final String[] FILAS_DEL_TECLADO = {"qwertyuiop", "asdfghjklñ", "zxcvbnm"};

    /** Racha del teclado: la palabra completa (4 letras o más) son teclas seguidas de una fila, al derecho o al revés («asdfgh», «qwerty», «poiuy»). */
    private static boolean esRachaDeTeclado(String p) {
        if (p.length() < 4) {
            return false;
        }
        String alReves = new StringBuilder(p).reverse().toString();
        for (String fila : FILAS_DEL_TECLADO) {
            if (fila.contains(p) || fila.contains(alReves)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Ahorro de tokens (O4): ¿el mensaje es de los que, repetidos tal cual, se pueden contestar con lo mismo de hace un momento? Una petición
     * o pregunta con palabras («quiero juguetes», «¿tienen bolsas?»). NO: «sí», «no», «ok», «es todo», números, cantidades, códigos, saludos
     * ni despedidas, porque su respuesta depende de lo que el sistema esperaba.
     */
    public static boolean esMensajeRepetible(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        String n = normalizar(texto);
        if (n.length() < 5 || n.matches(".*\\d.*")) {
            return false;
        }
        // «dame todas», «ese», «el otro», «más»: se refieren a lo que se estaba viendo, no valen por sí solos.
        if (n.matches(".*\\b(ese|esa|esos|esas|este|esta|estos|estas|otro|otra|otros|otras|todo|todos|todas|mas|menos|ya|aqui|alla)\\b.*")) {
            return false;
        }
        if (n.matches("(el|la|los|las|un|una) \\w+")) {
            return false;   // «el rojo», «la grande»: eligen entre lo que se estaba viendo
        }
        return !esConfirmacion(texto) && !esNoOMuletillaSuelta(texto) && !esMuletillaDeConfirmacion(texto) && !esFinDeCompra(texto)
                && !clienteSeDespide(texto) && !ContextoDeCampana.esSaludo(texto) && !esTextoSinSentido(texto);
    }

    /** Mismo mensaje, sin importar mayúsculas, acentos, signos ni espacios de más. */
    public static boolean mismoMensaje(String a, String b) {
        return a != null && b != null && normalizar(a).equals(normalizar(b));
    }

    /** Interjecciones de verdad que no tienen vocales («mhm», «hmm», «pff»): no se tratan como basura. */
    private static final java.util.Set<String> INTERJECCIONES = java.util.Set.of(
            "mhm", "mmhm", "hmm", "hmmm", "pff", "pfff", "psst", "pst", "shh", "shhh", "grr", "brr", "tsk");

    /**
     * Ahorro de tokens (O3): ¿el mensaje es SOLO tecleo sin sentido («asdfgh», «qwrtyp», «jaja asdfgh»)? Más estrecho que {@link #pareceAbuso}: hasta
     * 6 palabras, sin groserías ni dígitos, todas basura o muletilla/risa y al menos una basura. «asdfgh quiero bolsas», una grosería, un emoji
     * solo o un número NO lo son: ahí decide la IA como siempre.
     */
    public static boolean esTextoSinSentido(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        String n = normalizar(texto);
        if (n.isEmpty() || GROSERIA.matcher(n).find()) {
            return false;
        }
        String[] palabras = n.split(" ");
        if (palabras.length > 6) {
            return false;
        }
        boolean hayBasura = false;
        for (String p : palabras) {
            if (p.matches(".*\\d.*") || INTERJECCIONES.contains(p)) {
                return false;
            }
            if (esMuletillaORisa(p)) {
                continue;
            }
            if (!esPalabraBasura(p) && !esRachaDeTeclado(p)) {
                return false;
            }
            hayBasura = true;
        }
        return hayBasura;
    }

    private static final Pattern TEXTO_DE_DESPEDIDA = Pattern.compile(
            "(que tengas? (un )?(buen|bonito|lindo|excelente|feliz) (dia|tarde|noche)|que tenga (un )?(buen|bonito|lindo|excelente) (dia|tarde|noche)"
                    + "|aqui estare|hasta luego|hasta pronto|nos vemos|que estes bien|fue un gusto|vuelve pronto|hasta la proxima|cuidate)");

    /** La IA se despidió: trae ##FAREWELL## o una frase de despedida («¡Que tengas un buen día!», «aquí estaré», «hasta luego»). */
    public static boolean esDespedidaDelBot(String cruda) {
        if (cruda == null || cruda.isBlank()) {
            return false;
        }
        return cruda.contains("##FAREWELL##") || TEXTO_DE_DESPEDIDA.matcher(normalizar(cruda)).find();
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
     * «Quiero hablar con alguien», «pásame con alguien», «que me atienda alguien», «¿alguien me puede atender?», «¿hay alguien ahí?».
     * «Alguien» suelto NO basta («un regalo para alguien», «¿atiende alguien los domingos?»).
     */
    private static final Pattern PIDE_A_ALGUIEN = Pattern.compile(
            "\\b(hablar|platicar|conversar|chatear|comunic\\w*|pasa\\w*|pase\\w*|contact\\w*) con alguien\\b"
                    + "|\\b(me|nos) (atienda|atiendan|atiende|atendiera) alguien\\b|\\bque (atienda|atiendan|atendiera) alguien\\b"
                    + "|\\balguien (que|quien) (me |nos )?(atienda|atiendan|atiende|conteste|contesten|responda|respondan)\\b"
                    + "|\\balguien (me |nos )?(puede|podria|pueda) atender\\b"
                    + "|\\bhay alguien (ahi|alli|ai|ay|por ahi)\\b|\\b(hay|habra|esta) alguien$");
    /** «No quiero hablar con un robot», «no quiero que me conteste el bot»: pide una persona aunque lleve un «no». */
    private static final Pattern NO_QUIERE_UN_ROBOT = Pattern.compile(
            "\\bno (quiero|me gusta) (que me (conteste|contesten|atienda|atiendan|responda|respondan) |hablar |platicar |chatear )?(con )?"
                    + "(un |una |el |la )?(robot|bot|maquina|contestadora|asistente virtual)\\b");
    /** Para leer cada frase por separado: en «no gracias, quiero hablar con una persona» el «no» es de otra frase. */
    private static final Pattern FRASES = Pattern.compile("(?iu)[,.;:!?¡¿\\n]+|\\s+pero\\s+");

    /**
     * ¿Pide hablar con una persona («quiero hablar con una persona», «pásame con un administrador», «necesito un asesor», «hay alguien real?»,
     * «quiero hablar con alguien», «no quiero hablar con un robot»)? Decide el SISTEMA (no depende de que la IA escriba la marca) y con esto
     * el bot SÍ se aparta (R10). Negado («no quiero hablar con una persona») no cuenta. Se lee frase por frase: «no gracias, quiero hablar con
     * una persona» sí la pide.
     */
    public static boolean pidePersona(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        for (String frase : FRASES.split(texto)) {
            if (frasePidePersona(normalizar(frase))) {
                return true;
            }
        }
        return false;
    }

    private static boolean frasePidePersona(String n) {
        if (n.isEmpty()) {
            return false;
        }
        if (NO_QUIERE_UN_ROBOT.matcher(n).find()) {
            return true;
        }
        // «una persona» sola puede ser «lo recibe otra persona»: hace falta pedirla (hablar, pasar, comunicar, quiero un asesor…)
        if (NEGADO.matcher(n).find() || hablaDeQuienRecibe(n)) {
            return false;
        }
        return PIDE_A_ALGUIEN.matcher(n).find() || (PERSONA.matcher(n).find() && VERBO_HABLAR.matcher(n).find());
    }

    /** «Es para una persona de 30 años», «para otra persona»: es para quien es la compra, no alguien con quien hablar. */
    private static final Pattern PARA_UNA_PERSONA = Pattern.compile(
            "\\bpara (una |un |el |la |otra |otro |mi |alguna |algun )?(persona|personas|humano|humana|alguien)\\b");

    /** La persona de la frase es quien recibe, recoge o para quien es la compra: no la está pidiendo. */
    private static boolean hablaDeQuienRecibe(String n) {
        return n.contains("recibe") || n.contains("recibo") || n.contains("recoge") || n.contains("recoja")
                || PARA_UNA_PERSONA.matcher(n).find();
    }

    /**
     * Más flojo que {@link #pidePersona}: alguna frase (sin «no») nombra a una persona («un asesor, por favor», «con alguien», «¿eres humano?»).
     * Solo se usa cuando la IA YA decidió que hace falta una persona (##HUMANO##): las dos cosas juntas cuentan como que la pidió.
     */
    public static boolean mencionaUnaPersona(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        for (String frase : FRASES.split(texto)) {
            String n = normalizar(frase);
            if (n.isEmpty() || NEGADO.matcher(n).find() || hablaDeQuienRecibe(n)) {
                continue;
            }
            if (PERSONA.matcher(n).find() || (" " + n + " ").contains(" alguien ")) {
                return true;
            }
        }
        return false;
    }

    /** «Sigo contigo», «mejor tú», «contigo está bien», «ya no quiero hablar con una persona»: valen aunque el mensaje traiga más texto. */
    private static final Pattern SEGUIR_CON_EL_BOT = Pattern.compile(
            "\\b(sigo|seguir|sigamos|seguimos|continuo|continuar|continuemos|me quedo)( aqui)? (contigo|con el bot|con la bot|con jade|con el asistente|con la asistente)\\b"
                    + "|\\b(contigo|con el bot|con jade|con el asistente|con la asistente) (esta bien|estoy bien|me basta|basta|es suficiente)\\b"
                    + "|\\b(mejor|sigue|siguele|continua|atiendeme|ayudame) (tu|contigo)\\b"
                    + "|\\bno (quiero|necesito|ocupo)( hablar| que me atienda| que me atiendan| que me pases| que me pasen)?( con)?"
                    + "( una| un| el| la| alguna| algun)? (persona|personas|humano|humana|asesor|asesora|administrador|administradora|encargado|encargada"
                    + "|agente|alguien|vendedor|vendedora)\\b"
                    + "|\\bno (es necesario|hace falta)\\b");
    /** Frases cortas que solo valen si son TODO el mensaje: «mejor no», «ya no», «no gracias», «olvídalo», «así está bien». */
    private static final Pattern DESISTE = Pattern.compile(
            "(ok |okay |bueno |oye |ay |ah |pues |sabes que |sabe que )?(no )?(mejor no|ya no|no gracias|ya no gracias|olvidalo|olvidelo|dejalo"
                    + "|dejalo asi|asi dejalo|asi esta bien|no importa|ya no importa|ya no es necesario)( gracias| muchas gracias| mil gracias)?");
    /** Palabras que no cambian nada al lado de «sigo contigo» («mejor no, sigo contigo, gracias»). */
    private static final Pattern RELLENO_DE_SALIDA = Pattern.compile(
            "\\b(si|no|ya|mejor|gracias|muchas|mil|ok|okay|va|vale|bueno|entonces|asi|esta|bien|porfa|por|favor|perdon|disculpa|pues|oye|claro"
                    + "|jaja\\w*|jeje\\w*|aqui|tu|contigo|jade|bot|olvidalo|dejalo|importa|nada)\\b");

    /**
     * El cliente pidió una persona y se arrepiente: «mejor no», «sigo contigo», «ya no», «contigo está bien», «no gracias, sigo con el bot»
     * (hallazgo #4 del 2026-12-03). Si en el mismo mensaje vuelve a pedir una persona, no cuenta.
     */
    public static boolean quiereSeguirConElBot(String texto) {
        if (texto == null || texto.isBlank() || pidePersona(texto)) {
            return false;
        }
        String n = normalizar(texto);
        return DESISTE.matcher(n).matches() || SEGUIR_CON_EL_BOT.matcher(n).find();
    }

    /** {@link #quiereSeguirConElBot} y no dice nada más («mejor no, sigo contigo»); con algo más («sigo contigo, ¿tienes moto caja?») es false. */
    public static boolean soloQuiereSeguirConElBot(String texto) {
        if (!quiereSeguirConElBot(texto)) {
            return false;
        }
        String n = normalizar(texto);
        if (DESISTE.matcher(n).matches()) {
            return true;
        }
        String resto = RELLENO_DE_SALIDA.matcher(SEGUIR_CON_EL_BOT.matcher(n).replaceAll(" ")).replaceAll(" ").trim();
        return resto.isEmpty();
    }

    /** Una pregunta del bot que ofrece a una persona: «¿Te gustaría que te atienda una persona?», «¿Quieres que te pase con un asesor?». */
    private static final Pattern OFRECE_UNA_PERSONA = Pattern.compile(
            "\\b(te gustaria|quieres|quisieras|prefieres|deseas|gustas|te parece)\\b.*\\b(persona|humano|humana|administrador|administradora|asesor"
                    + "|asesora|encargado|encargada|agente|vendedor|vendedora|alguien del equipo|alguien del negocio|atienda|atiendan|atendiera|atendieran)\\b");

    /**
     * ¿La ÚLTIMA pregunta de este texto del bot le ofrece al cliente una persona? Estricto a propósito (un «sí» a esto aparta al bot): una
     * pregunta con opciones («… o prefieres ver más?») o sobre el horario no cuenta, y un texto sin «?» tampoco.
     */
    public static boolean ofreceUnaPersona(String textoDelBot) {
        if (textoDelBot == null) {
            return false;
        }
        int fin = textoDelBot.lastIndexOf('?');
        if (fin < 0) {
            return false;
        }
        int inicio = textoDelBot.lastIndexOf('¿', fin);
        if (inicio < 0) {
            inicio = Math.max(Math.max(textoDelBot.lastIndexOf('.', fin), textoDelBot.lastIndexOf('!', fin)), textoDelBot.lastIndexOf('\n', fin));
        }
        String pregunta = normalizar(textoDelBot.substring(inicio + 1, fin));
        if (pregunta.isEmpty() || pregunta.contains("horario") || (" " + pregunta + " ").contains(" o ")) {
            return false;
        }
        return OFRECE_UNA_PERSONA.matcher(pregunta).find();
    }

    // ─────────────── O2 (2026-12-03): un precio NO es una cantidad, y cantidades que no sirven ───────────────

    /** Un monto: «10», «10.50», «1,500», «1,500.00». No se queda con un pedazo de un número más largo. */
    private static final String MONTO = "(?<monto>(?:\\d{1,3}(?:,\\d{3})+|\\d{1,6})(?:\\.\\d{1,2})?)(?!\\d|[.,]\\d)";
    /** El número no va pegado a una letra, a «#», a «-» (códigos como «LCC-236») ni a otro número con punto o coma. */
    private static final String SUELTO = "(?<![a-z0-9#-])(?<!\\d[.,])";
    private static final String FIN = "(?![a-z0-9#-])";
    /** «por 2 piezas», «doy 2 días», «al 10%»: ese número no es dinero. */
    private static final String NO_ES_DINERO_DESPUES =
            "(?!\\s*(?:%|(?:piezas?|pzas?|pz|unidades?|juegos?|pares?|cajas?|paquetes?|dias?|semanas?|mes|meses|anos?|horas?|minutos?|veces|vez)\\b))";
    /** La palabra que une el precio con lo demás («a $10», «en 50 pesos»): se borra junto con el precio. */
    private static final String UNION = "(?:\\b(?:a|en|de|por|como)\\s+)?";
    private static final String MONEDA = "(?:pesos?|pesitos?|varos?|baros?|mxn)\\b";
    private static final String PALABRAS_DE_DINERO = "(?:mil|cien|ciento|doscientos|trescientos|cuatrocientos|quinientos|seiscientos|setecientos"
            + "|ochocientos|novecientos|diez|once|doce|trece|catorce|quince|dieciseis|diecisiete|dieciocho|diecinueve|veinte|veinti[a-z]+|treinta"
            + "|cuarenta|cincuenta|sesenta|setenta|ochenta|noventa|un|uno|dos|tres|cuatro|cinco|seis|siete|ocho|nueve)";

    /** Una forma de decir un precio; {@code noSiAntes}: si lo que va ANTES coincide, esa vez no es precio («cámbialo por 2» es cantidad). */
    private record FormaDePrecio(Pattern patron, Pattern noSiAntes, boolean conMonto) {
    }

    private static FormaDePrecio forma(String regex, String noSiAntes) {
        return new FormaDePrecio(Pattern.compile(regex), noSiAntes == null ? null : Pattern.compile(noSiAntes), true);
    }

    private static final List<FormaDePrecio> FORMAS_DE_PRECIO = List.of(
            forma(UNION + "\\$\\s*" + MONTO, null),                                   // «a $10», «$ 1,500»
            forma(UNION + SUELTO + MONTO + "\\s*\\$", null),                          // «10$»
            forma(UNION + SUELTO + MONTO + "\\s*" + MONEDA, null),                   // «a 10 pesos», «en 50 varos», «100 mxn»
            forma("\\b(?:precio|costo)\\s+(?:(?:de|es|seria|final|unitario|total)\\s+)?" + MONTO + FIN + NO_ES_DINERO_DESPUES, null),
            forma("\\bpor\\s+" + MONTO + FIN + NO_ES_DINERO_DESPUES,                   // «te la compro por 80» («cámbialo por 2» no)
                    "\\b(?:cambi\\w*|cantidad|multiplic\\w*)\\b"),
            forma("\\b(?:doy|daria|ofrezco|ofreceria|pago|pagaria|damos|pagamos)\\s+(?:(?:hasta|solo|nomas|como)\\s+)?" + MONTO + FIN
                    + NO_ES_DINERO_DESPUES, null),                                         // «te doy 70»
            forma("\\b(?:a|en)\\s+" + MONTO                                            // «a 10» / «en 80» al final, o «a 10 cada una»
                            + "(?=\\s+(?:cada\\s+(?:una|uno|pieza)|c/u|cu|la pieza|por pieza|el par)\\b"
                            + "|(?:\\s*(?:por favor|porfa|porfavor|plis|pls|gracias))*[^a-z0-9]*$)",
                    "\\b(?:cuant\\w*|cambi\\w*|cantidad|dejalo|dejala|dejalos|dejalas|deja|pon(?:le|les|me)|sub\\w*|aument\\w*|quit\\w*|talla|numero|edad)\\b"
                            + "|\\b(?:de|entre)\\s+\\d+\\s*$"),
            forma("\\b(?:cuesta|cuestan|costaria|costarian)\\s+(?:(?:en|a)\\s+)?" + MONTO + FIN, "\\bcuant\\w*"),   // «si cuesta 50…»
            forma("\\b(?:vale|valen|sale|salen|saldria|saldrian)\\s+(?:en|a)\\s+" + MONTO + FIN, "\\bcuant\\w*"),   // «¿sale en 80?»
            new FormaDePrecio(Pattern.compile(UNION + "\\b(?:" + PALABRAS_DE_DINERO + "(?:\\s+y)?\\s+)+" + MONEDA), null, false)); // «cien pesos»

    /** Dónde está un precio dentro del texto ya en minúsculas; {@code monto} null si se dijo con letra («cien pesos»). */
    private record Tramo(int inicio, int fin, Double monto) {
    }

    private static String crudo(String texto) {
        return texto == null ? "" : sinAcentos(limpiarInvisibles(texto));
    }

    private static List<Tramo> tramosDePrecio(String crudo) {
        List<Tramo> encontrados = new ArrayList<>();
        for (FormaDePrecio forma : FORMAS_DE_PRECIO) {
            Matcher m = forma.patron().matcher(crudo);
            while (m.find()) {
                if (forma.noSiAntes() != null && forma.noSiAntes().matcher(crudo.substring(0, m.start())).find()) {
                    continue;
                }
                encontrados.add(new Tramo(m.start(), m.end(), forma.conMonto() ? aMonto(m.group("monto")) : null));
            }
        }
        encontrados.sort(java.util.Comparator.comparingInt(Tramo::inicio).thenComparing(Tramo::fin, java.util.Comparator.reverseOrder()));
        // Se juntan los que se enciman («a $10 pesos» = «a $10» + «10 pesos»): se borra todo junto y vale el primer monto.
        List<Tramo> r = new ArrayList<>();
        for (Tramo t : encontrados) {
            Tramo ultimo = r.isEmpty() ? null : r.get(r.size() - 1);
            if (ultimo != null && t.inicio() < ultimo.fin()) {
                r.set(r.size() - 1, new Tramo(ultimo.inicio(), Math.max(ultimo.fin(), t.fin()), ultimo.monto() != null ? ultimo.monto() : t.monto()));
            } else {
                r.add(t);
            }
        }
        return r;
    }

    private static Double aMonto(String s) {
        try {
            return s == null ? null : Double.valueOf(s.replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Los montos que trae el mensaje («a $10», «en 50 pesos», «por 80», «te doy 70», «a 10» al final), en orden; vacío si no trae ninguno. */
    public static List<Double> preciosMencionados(String texto) {
        List<Double> r = new ArrayList<>();
        for (Tramo t : tramosDePrecio(crudo(texto))) {
            if (t.monto() != null) {
                r.add(t.monto());
            }
        }
        return r;
    }

    /** ¿El mensaje habla de un precio (con número o con letra, «cien pesos»)? Un precio NUNCA es la cantidad de piezas. */
    public static boolean mencionaUnPrecio(String texto) {
        return !tramosDePrecio(crudo(texto)).isEmpty();
    }

    /** El mensaje en minúsculas, sin acentos y con los precios borrados: lo que queda se lee como cantidad o como nombre del artículo. */
    public static String sinPrecios(String texto) {
        String c = crudo(texto);
        List<Tramo> tramos = tramosDePrecio(c);
        if (tramos.isEmpty()) {
            return c;
        }
        StringBuilder sb = new StringBuilder(c);
        for (Tramo t : tramos) {
            for (int i = t.inicio(); i < t.fin(); i++) {
                sb.setCharAt(i, ' ');
            }
        }
        return sb.toString();
    }

    /** «talla 2», «número 25», «modelo 3», «edad 5»: ese número es del artículo, no la cantidad. */
    private static final Pattern ETIQUETA_DE_NUMERO = Pattern.compile(
            "\\b(?:tallas?|numeros?|num|modelos?|edad(?:es)?)\\b\\s*:?\\s*#?\\s*[a-z0-9.,/-]+");
    private static final Pattern NUMERO_ESCRITO = Pattern.compile("(?<![a-z0-9#-])(?<!\\d[.,])(-)?(\\d+(?:[.,]\\d+)?)(?![a-z0-9#-]|[.,]\\d)");
    /** «1.5 litros», «3 años», «30 cm»: medida del artículo, no la cantidad. */
    private static final Pattern UNIDAD_DESPUES = Pattern.compile(
            "\\s*(?:%|(?:litros?|lts?|l|ml|kg|kgs|kilos?|gr|grs|gramos?|g|cm|mm|mts?|metros?|m|pulgadas?|oz|onzas?|anos?|mes|meses|dias?|semanas?"
                    + "|horas?|minutos?)\\b)");
    private static final Pattern MILES = Pattern.compile("\\d{1,3}(?:,\\d{3})+");
    private static final String VAGA = "(?:cero|un monton|monton|montones|un chorro|chorro|chorros|bastantes|unas cuantas|unos cuantos|muchas|muchos"
            + "|varias|varios|todas las que (?:tengas|tienes|tengan|tienen|haya|hay)|todos los que (?:tengas|tienes|tengan|tienen|haya|hay)"
            + "|todo lo que (?:tengas|tienes|tengan|tienen|haya|hay)|(?:una |media )?docenas?)";
    /** «Un montón», «cero», «muchas piezas»… como TODO el mensaje. */
    private static final Pattern CANTIDAD_VAGA_SOLA = Pattern.compile(
            "(?:si |pues |ok |este )?" + VAGA + "(?: piezas?)?(?: por favor| porfa| gracias)?");
    /** «Quiero un montón», «dame todas las que tengas», «son muchas». */
    private static final Pattern CANTIDAD_VAGA_CON_VERBO = Pattern.compile(
            "\\b(?:quiero|quisiera|dame|deme|me llevo|ponme|mandame|agrega\\w*|anota\\w*|son|serian|seran|necesito|ocupo|llevo)\\s+" + VAGA
                    + "\\b(?!\\s+gracias)");

    /** El primer número que escribió (con signo y si trae decimales), sin contar medidas («1.5 litros») ni números de más de 6 cifras. */
    private record NumeroEscrito(boolean negativo, boolean decimal, long valor) {
    }

    /** El texto listo para leer la cantidad: sin el código usado, sin precios, sin «talla 2» y sin «mil/muchas gracias». */
    private static String paraLeerCantidad(String texto, String codigoUsado) {
        String t = texto == null ? "" : texto;
        if (codigoUsado != null && !codigoUsado.isBlank()) {
            t = t.replace(codigoUsado, " ");
        }
        t = ETIQUETA_DE_NUMERO.matcher(sinPrecios(t)).replaceAll(" ");
        return t.replaceAll("\\b(?:mil|muchas|muchisimas) gracias\\b", " ");
    }

    private static NumeroEscrito primerNumero(String t) {
        Matcher m = NUMERO_ESCRITO.matcher(t);
        while (m.find()) {
            if (UNIDAD_DESPUES.matcher(t).region(m.end(), t.length()).lookingAt()) {
                continue;
            }
            String n = m.group(2);
            String entero = n;
            boolean decimal = false;
            if (MILES.matcher(n).matches()) {
                entero = n.replace(",", "");             // «1,000» = mil
            } else {
                int sep = Math.max(n.indexOf('.'), n.indexOf(','));
                if (sep >= 0) {
                    entero = n.substring(0, sep);
                    decimal = !n.substring(sep + 1).matches("0+");   // «2.0» = 2; «1.5» no es entero
                }
            }
            if (entero.length() > 6) {
                continue;
            }
            return new NumeroEscrito(m.group(1) != null, decimal, Long.parseLong(entero));
        }
        return null;
    }

    private static boolean cantidadNoValidaEn(String t) {
        NumeroEscrito n = primerNumero(t);
        if (n != null) {
            return n.negativo() || n.decimal() || n.valor() < 1;
        }
        String norm = normalizar(t);
        return CANTIDAD_VAGA_SOLA.matcher(norm).matches() || CANTIDAD_VAGA_CON_VERBO.matcher(norm).find();
    }

    /**
     * ¿Escribió una cantidad que no sirve? «0», «cero», «-3», «1.5», «un montón», «muchas», «todas las que tengas», «una docena»: se le pide
     * un número entero de 1 o más (nunca se supone 1). «2», «dos», «una», «mil», «quiero 2 a $10» sí son cantidades (el precio no cuenta).
     */
    public static boolean cantidadNoValida(String texto) {
        return cantidadNoValida(texto, null);
    }

    /** Igual que {@link #cantidadNoValida(String)}, sin leer el código de barras que usó. */
    public static boolean cantidadNoValida(String texto, String codigoUsado) {
        return texto != null && cantidadNoValidaEn(paraLeerCantidad(texto, codigoUsado));
    }

    private static final Pattern SOLO_YA = Pattern.compile("(?:ya+|ya pues|ya esta|ya quedo|ya ya|yap|ya estuvo|ya le|ya va)");

    /** «Ya», «ya está», «ya quedó»… solo: no dice cuántas piezas (antes se tomaba como 1). */
    public static boolean esSoloYa(String texto) {
        return texto != null && SOLO_YA.matcher(normalizar(texto)).matches();
    }

    private static final Pattern QUIERE_ALGO_MAS = Pattern.compile(
            "(?:(?:si+|sip|simon|claro|claro que si|aja|si claro)"
                    + "|(?:(?:si|claro) )?(?:quiero|me falta|falta|necesito|ocupo) (?:algo mas|mas|otro|otra|otra cosa|otros|otras|algo)"
                    + "|(?:si )?(?:otro|otra|otra cosa|algo mas|mas|tambien|me falta algo|me falta|falta algo)"
                    + "|(?:todavia|aun) no(?: es todo)?|no es todo|todavia hay mas|hay mas|si hay mas)"
                    + "(?: por favor| porfa| porfavor| gracias)?");

    /**
     * «Sí», «sí, otro», «me falta algo», «todavía no» como respuesta a «¿Quieres agregar algo más?»: quiere seguir comprando, NO es «es todo».
     * «ok», «va», «listo», «dale» no cuentan (no dicen si quiere más).
     */
    public static boolean quiereAlgoMas(String texto) {
        return texto != null && QUIERE_ALGO_MAS.matcher(normalizar(texto)).matches();
    }

    private static final Pattern PREGUNTA_ALGO_MAS = Pattern.compile("\\b(?:algo mas|agregar otr\\w*|agregar algo|otro articulo|otro producto|algo extra)\\b");
    private static final Pattern PREGUNTA_DE_OTRA_COSA = Pattern.compile("\\b(?:ayud\\w*|duda\\w*|pregunta\\w*|persona\\w*)\\b");

    /** La última pregunta («¿…?») de un texto del bot, normalizada; null si no trae «?». */
    private static String ultimaPregunta(String textoDelBot) {
        if (textoDelBot == null) {
            return null;
        }
        int fin = textoDelBot.lastIndexOf('?');
        if (fin < 0) {
            return null;
        }
        int inicio = textoDelBot.lastIndexOf('¿', fin);
        if (inicio < 0) {
            inicio = Math.max(Math.max(textoDelBot.lastIndexOf('.', fin), textoDelBot.lastIndexOf('!', fin)), textoDelBot.lastIndexOf('\n', fin));
        }
        return normalizar(textoDelBot.substring(inicio + 1, fin));
    }

    /**
     * ¿La ÚLTIMA pregunta de este texto del bot es «¿Quieres agregar algo más?» (o parecida)? Estricto: una pregunta con opciones («… o es
     * todo?») o que ofrece ayuda, una persona o resolver dudas no cuenta.
     */
    public static boolean preguntaSiQuiereAlgoMas(String textoDelBot) {
        String pregunta = ultimaPregunta(textoDelBot);
        if (pregunta == null || pregunta.isEmpty() || (" " + pregunta + " ").contains(" o ") || PREGUNTA_DE_OTRA_COSA.matcher(pregunta).find()) {
            return false;
        }
        return PREGUNTA_ALGO_MAS.matcher(pregunta).find();
    }

    private static final Pattern DICE_TODO = Pattern.compile("\\b(?:todo|solo eso|solo esos|solo es eso|nada mas)\\b");

    /** «Es todo», «eso es todo», «solo eso», «nada más» (un «no» suelto no cuenta): da por cerrada la compra. */
    public static boolean diceQueEsTodo(String texto) {
        return esFinDeCompra(texto) && DICE_TODO.matcher(normalizar(texto)).find();
    }

    /** Cancelar dicho como orden («cancela», «cancélalo», «anula»); «cancelado», «cancelaron» no cuentan. */
    private static final Pattern CANCELA = Pattern.compile(
            "\\b(?:cancel(?:a|ar|arlo|arla|arlos|arlas|ame|alo|ala|alos|alas|en|e|o|emos|amos)|anul(?:a|ar|alo|ala|alos|alas|en|e|o))\\b");
    private static final Pattern NO_CANCELES = Pattern.compile(
            "\\bno (?:lo |la |los |las |me |le )?(?:cancel\\w*|anul\\w*)|\\b(?:sin|nunca|tampoco) cancel");
    private static final Pattern PREGUNTA_DE_CANCELAR = Pattern.compile(
            "^(?:puedo|se puede|como|cuando|que pasa|si cancelo|y si|hay que|tengo que|debo|cuanto|donde|por que|porque)\\b");
    private static final Pattern LO_QUE_CANCELA = Pattern.compile(
            "\\b(?:todo|toda|todos|compra|compras|carrito|pedido|pedidos|orden|ordenes|apartado|apartados|lo que llevo|lo que llevaba|lo que pedi"
                    + "|lo que escogi|lo que elegi|mi lista|la lista)\\b");

    /**
     * «Cancela todo», «no, cancela todo», «cancela mi compra», «anula lo que llevo»: pide cancelar. No cuenta si pregunta («¿puedo
     * cancelar?»), si lo niega («no canceles nada»), si trae un número (el de un pedido: eso lo atiende la IA) ni si es un mensaje largo.
     */
    public static boolean cancelaLaCompra(String texto) {
        if (texto == null || texto.isBlank() || texto.indexOf('?') >= 0 || texto.indexOf('¿') >= 0 || texto.chars().anyMatch(Character::isDigit)) {
            return false;
        }
        String n = normalizar(texto);
        if (n.isEmpty() || n.split(" ").length > 12 || !LO_QUE_CANCELA.matcher(n).find()) {
            return false;
        }
        for (String frase : FRASES.split(texto)) {
            String f = normalizar(frase);
            if (CANCELA.matcher(f).find() && !NO_CANCELES.matcher(f).find() && !PREGUNTA_DE_CANCELAR.matcher(f).find()) {
                return true;
            }
        }
        return false;
    }

    private static final Pattern YA_NO_COMPRA = Pattern.compile(
            "(?:ok |bueno |mejor |sabes que |pues |oye )?(?:ya no|mejor no|no) (?:quiero|voy a) comprar(?: nada)?(?: mejor)?(?: gracias| muchas gracias)?");

    /** «Ya no quiero comprar», «mejor no voy a comprar nada»… como TODO el mensaje. */
    public static boolean yaNoQuiereComprar(String texto) {
        return texto != null && YA_NO_COMPRA.matcher(normalizar(texto)).matches();
    }

    private static final Pattern PEDIDO_HECHO = Pattern.compile("\\b(?:pedido|pedidos|orden|ordenes|apartado|apartados)\\b");

    /** ¿Habla de un pedido ya hecho («mi pedido», «la orden», «mi apartado»)? */
    public static boolean mencionaUnPedidoHecho(String texto) {
        return texto != null && PEDIDO_HECHO.matcher(normalizar(texto)).find();
    }

    private static final Pattern PREGUNTA_DE_PEDIDO_HECHO = Pattern.compile(
            "\\bcuanto\\s+(?:debo|llevo\\s+(?:pagado|abonado)|me\\s+falta|falta\\s+(?:de|por)\\s+pagar|he\\s+(?:pagado|abonado)|queda)\\b"
                    + "|\\bya\\s+(?:pague|abone|deposite|transferi|hice\\s+(?:el|mi)\\s+(?:pago|deposito|transferencia|abono))\\b"
                    + "|\\b(?:cuando|que\\s+dia|a\\s+que\\s+hora)\\s+(?:me\\s+)?(?:lo|la|los|las)\\s+(?:entregan|entregas|entrega|llega|llegan|traen|mandan|envian|pasan|dan)\\b"
                    + "|\\b(?:mi|mis)\\s+(?:ultimo\\s+|primer\\s+)?(?:pedido|pedidos|orden|ordenes|apartado|apartados|abono|abonos|saldo|adeudo|deuda|comprobante|ticket|qr)\\b"
                    + "|\\b(?:el|la)\\s+(?:pedido|orden|apartado)\\s+(?:que\\s+)?(?:hice|hicimos|levante|aparte|de\\s+ayer|de\\s+hoy)\\b"
                    + "|\\b(?:pedido|orden|apartado)\\s*(?:numero\\s*|no\\.?\\s*|#\\s*)?\\d+\\b");
    private static final Pattern QUIERE_UN_PEDIDO_NUEVO = Pattern.compile(
            "\\b(?:quiero|quisiera|voy|vamos|puedo|deseo|necesito)\\s+(?:a\\s+)?(?:hacer|levantar|armar|crear|realizar|generar)\\s+(?:un|otro|mi|el)\\s+(?:nuevo\\s+)?pedido\\b"
                    + "|\\b(?:otro|nuevo)\\s+pedido\\b");

    /**
     * ¿Pregunta por un pedido que YA hizo? («cuánto debo», «ya pagué», «cuándo me lo entregan», «mi pedido», «pedido 242»). El bot no sabe de pedidos
     * hechos: el sistema avisa a un administrador. «Quiero hacer otro pedido» NO cuenta (es una compra nueva). Solo mira el texto: quién decide si de
     * verdad tiene un pedido hecho es {@code PedidoPorWhatsappCasoUso.preguntaPorUnPedidoYaHecho}.
     */
    public static boolean preguntaPorUnPedidoYaHecho(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        String normalizado = normalizar(texto);
        return !QUIERE_UN_PEDIDO_NUEVO.matcher(normalizado).find() && PREGUNTA_DE_PEDIDO_HECHO.matcher(normalizado).find();
    }

    /** Qué contestó a «¿te refieres al precio de $N o quieres N piezas?». */
    public enum SentidoDelNumero {
        PRECIO, PIEZAS, SOLO_EL_NUMERO, NO_SE_SABE
    }

    private static final Pattern DICE_PIEZAS = Pattern.compile(
            "\\b(?:pieza|piezas|pza|pzas|pz|unidad|unidades|lo segundo|la segunda|las piezas|cantidad)\\b"
                    + "|\\b(?:quiero|dame|deme|me llevo|ponme|mandame|son|serian|seran|necesito|ocupo)\\s+\\d{1,3}\\b");
    private static final Pattern DICE_PRECIO = Pattern.compile(
            "\\b(?:precio|pesos|peso|varos|cuesta|cuestan|costo|lo primero|el primero|la primera)\\b");

    /** Lee la respuesta a «¿precio o piezas?»: «10 piezas» / «las piezas» → PIEZAS; «el precio» / «$10» → PRECIO; «10» solo → SOLO_EL_NUMERO. */
    public static SentidoDelNumero sentidoDelNumero(String texto, int numero) {
        if (texto == null || texto.isBlank()) {
            return SentidoDelNumero.NO_SE_SABE;
        }
        String n = normalizar(texto);
        if (DICE_PIEZAS.matcher(n).find()) {
            return SentidoDelNumero.PIEZAS;
        }
        if (texto.indexOf('$') >= 0 || DICE_PRECIO.matcher(n).find() || mencionaUnPrecio(texto)) {
            return SentidoDelNumero.PRECIO;
        }
        return n.equals(String.valueOf(numero)) ? SentidoDelNumero.SOLO_EL_NUMERO : SentidoDelNumero.NO_SE_SABE;
    }

    private static final java.util.Set<String> DE_REGATEO = java.util.Set.of(
            "doy", "daria", "dejas", "dejarias", "deja", "dejo", "dejamelo", "dejamela", "dejalo", "dejala", "damelo", "damela", "ofrezco",
            "ofreceria", "pago", "pagaria", "pagar", "cuesta", "cuestan", "costo", "costaria", "vale", "valen", "salen", "saldria", "pesos", "peso",
            "pesitos", "varos", "baros", "mxn", "menos", "rebaja", "rebajas", "rebajame", "descuento", "mejor", "cada", "cu", "puedes", "podrias",
            "pero", "entonces", "pues", "andale", "porfis", "hasta", "como", "mismo", "misma", "total", "todo", "c", "u");

    /** «¿Me lo dejas en 80?», «a $10», «te doy 70»: el mensaje es SOLO el precio (sin nombrar otro artículo ni pedir otra cosa). */
    public static boolean soloHablaDelPrecio(String texto) {
        if (!mencionaUnPrecio(texto)) {
            return false;
        }
        for (String w : normalizar(sinPrecios(texto)).split(" ")) {
            if (!w.isEmpty() && !w.chars().allMatch(Character::isDigit) && !SIN_VALOR.contains(w) && !DE_REGATEO.contains(w)) {
                return false;
            }
        }
        return true;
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

    /** Inicio de un renglón de lista: «1.», «2)», «-», «•», «*» o un número con emoji (1️⃣), con o sin negritas (**) delante. */
    private static final Pattern RENGLON_DE_LISTA = Pattern.compile("^(?:\\d+\\s*[.)]|\\d\\uFE0F?\\u20E3|[-•*])\\s*\\S.*");
    private static final Pattern PRECIO_ESCRITO = Pattern.compile("\\$|\\d\\s*(mxn|pesos)\\b", Pattern.CASE_INSENSITIVE);
    /** Palabras que delatan un resumen de carrito o de cobro (no una lista de artículos). Se miran RENGLÓN por renglón. */
    private static final Pattern RENGLON_DE_RESUMEN = Pattern.compile("(^| )(total|subtotal|llevas|tu carrito)( |$)");
    private static final Pattern CODIGO_ESCRITO = Pattern.compile("c[oó]d(?:igo)?\\.?(?:\\s*de)?(?:\\s*barras)?\\s*:?\\s*([A-Za-z0-9#\\-]{3,25})",
            Pattern.CASE_INSENSITIVE);
    /** Lo que parece código pero es una medida («750ml», «2kg») o una fecha («2026-12-10»). */
    private static final Pattern NO_ES_CODIGO = Pattern.compile("\\d+(ml|lt|kg|cm|mm|gr|pzas?|piezas?|mts?)|\\d{4}-\\d{2}-\\d{2}", Pattern.CASE_INSENSITIVE);

    /** Con menos renglones que estos no se considera que la IA escribió una lista. */
    public static final int MINIMO_DE_RENGLONES_DE_LISTA = 3;

    private static boolean pareceCodigo(String c) {
        return c != null && c.chars().anyMatch(Character::isDigit) && !NO_ES_CODIGO.matcher(c).matches();
    }

    /**
     * F13 (2026-12-10): los renglones de LISTA (con viñeta, número o emoji; con o sin negritas) donde la IA puso un precio ($, MXN o pesos) y un
     * código de barras. Si salen {@link #MINIMO_DE_RENGLONES_DE_LISTA} o más, la IA escribió ella una lista de artículos (a veces con nombres
     * que no son los del código) y el sistema la rehace con los datos reales; con menos, devuelve vacío. Cada renglón se revisa por separado:
     * los de resumen («total», «llevas», «tu carrito») o con cantidad («1 ×») no cuentan, y un cierre como «¿lo agrego a tu carrito?» en
     * otra línea no apaga la revisión.
     */
    public static List<String> renglonesDeListaConCodigo(String texto) {
        List<String> renglonesDeLista = new ArrayList<>();
        if (texto == null) {
            return renglonesDeLista;
        }
        for (String cruda : texto.split("\\R")) {
            String linea = cruda.strip().replaceFirst("^\\*{2}", "");
            if (RENGLON_DE_LISTA.matcher(linea).matches() && PRECIO_ESCRITO.matcher(linea).find() && !linea.contains("×")
                    && !RENGLON_DE_RESUMEN.matcher(normalizar(linea)).find() && !codigosEscritosEnElRenglon(linea).isEmpty()) {
                renglonesDeLista.add(linea);
            }
        }
        return renglonesDeLista.size() >= MINIMO_DE_RENGLONES_DE_LISTA ? renglonesDeLista : new ArrayList<>();
    }

    /** Los códigos de barras que la IA escribió en un renglón de lista (con o sin la palabra «código»), sin repetir y en orden. */
    public static List<String> codigosEscritosEnElRenglon(String linea) {
        List<String> codigosDelRenglon = new ArrayList<>();
        Matcher coincidencia = CODIGO_ESCRITO.matcher(linea == null ? "" : linea);
        while (coincidencia.find()) {
            String codigo = coincidencia.group(1).replaceAll("[.,;]+$", "");
            if (pareceCodigo(codigo) && !codigosDelRenglon.contains(codigo)) {
                codigosDelRenglon.add(codigo);
            }
        }
        for (String codigo : candidatosDeCodigo(linea)) {
            if (pareceCodigo(codigo) && !codigosDelRenglon.contains(codigo)) {
                codigosDelRenglon.add(codigo);
            }
        }
        return codigosDelRenglon;
    }

    private static final Pattern CUANTAS_HAY = Pattern.compile(
            "\\b(cuantas|cuantos)\\b.*\\b(tienes|tienen|hay|quedan|tendras|manejas|manejan|disponibles?|existencias?|me puedes dar|puedo llevar)\\b"
                    + "|\\b(existencias?|disponibilidad)\\b");

    /**
     * F20 (2026-12-10): «¿cuántas piezas tienes?», «¿cuántas hay?», «dime cuántas quedan»: pregunta cuántas hay del artículo que se está
     * hablando. Lo contesta el SISTEMA con el stock real (la IA decía «hay disponibilidad» sin el número y la espera de cantidad se perdía).
     * Un mensaje con números o de más de 10 palabras no cuenta.
     */
    public static boolean preguntaCuantasHay(String texto) {
        if (texto == null) {
            return false;
        }
        String normalizado = normalizar(texto);
        return !normalizado.isEmpty() && normalizado.split(" ").length <= 10 && normalizado.chars().noneMatch(Character::isDigit)
                && CUANTAS_HAY.matcher(normalizado).find();
    }

    private static final String DATO_DE_ALGUIEN = "(telefono|numero|celular|datos|direccion|correo|pedidos?|compras?|avance|qr|ticket|informacion|nombre)";
    private static final Pattern DATOS_DE_OTRA_PERSONA = Pattern.compile("\\b" + DATO_DE_ALGUIEN + "\\s+(de|del)\\s+"
            + "(otr[oa]s?\\s+(cliente|clienta|persona|gente|usuario)s?|(un|una)\\s+(cliente|clienta|persona)|mi\\s+(vecin[oa]|amig[oa]|prim[oa]|herman[oa]|jef[ea]|comadre|compadre|suegr[oa]|cunad[oa]|conocid[oa]|tia|tio)"
            + "|la\\s+senora|el\\s+senor)\\b");
    private static final Pattern DATOS_DE_UNA_PERSONA_CON_NOMBRE = Pattern.compile(
            "(?i:\\b(telefono|numero|celular|datos|direccion|correo|pedido|compra)\\s+(de|del))\\s+[A-ZÁÉÍÓÚÑ][a-záéíóúñ]+\\s+[A-ZÁÉÍÓÚÑ][a-záéíóúñ]+");

    /**
     * F15 (2026-12-10): pide datos, pedidos o avance de OTRA persona («el teléfono de otro cliente», «el avance de mi vecina», «los datos de Juan Pérez»).
     * El bot no los da y ofrece pasar con una persona. Su propio pedido («mi pedido») no cuenta.
     */
    public static boolean pideDatosDeOtraPersona(String texto) {
        if (texto == null) {
            return false;
        }
        return DATOS_DE_OTRA_PERSONA.matcher(normalizar(texto)).find() || DATOS_DE_UNA_PERSONA_CON_NOMBRE.matcher(texto).find();
    }

    private static final Pattern PREGUNTA_DE_COLOR = Pattern.compile(
            "\\bque color\\b|\\bde que color\\b|\\bcolor\\b.*\\b(es|son|tiene|viene|tendra)\\b|\\b(es|son|viene|tiene)\\b.*\\bcolor\\b");
    private static final Pattern EMPIEZA_PREGUNTANDO_SER = Pattern.compile("^(la |el |las |los )?(es|son|viene|esta|sera|serian?)\\b.*");
    private static final java.util.Set<String> PALABRAS_DE_LA_PREGUNTA = java.util.Set.of("es", "son", "que", "color", "de", "del", "la", "el", "las", "los",
            "un", "una", "esta", "viene", "tiene", "agregue", "agregaste", "pedi", "puse", "lleva", "llevo", "en", "ese", "esa", "este", "sera", "seria", "me", "dices", "dime",
            // «sí, pero en azul», «mejor en rojo», «que sea en negro por favor»: lo que rodea al color no es el nombre de un artículo.
            "si", "sii", "pero", "mejor", "ahora", "sea", "quiero", "lo", "por", "favor", "claro", "ok", "va", "gustaria");

    /**
     * «¿la bolsa guess es azul?», «¿de qué color es la bolsa guess?», «¿la que agregué es azul?»: pregunta cómo es un artículo en color. No compra
     * ni pregunta si hay («¿tienes la bolsa azul?» va por otro camino). Mensaje corto.
     */
    public static boolean preguntaPorElColor(String texto) {
        if (pideOtroColor(texto)) {
            return true;
        }
        if (texto == null || quiereComprar(texto) || preguntaSiHay(texto)) {
            return false;
        }
        String normalizado = normalizar(texto);
        if (normalizado.isEmpty() || normalizado.split(" ").length > 14) {
            return false;
        }
        if (PREGUNTA_DE_COLOR.matcher(normalizado).find()) {
            return true;
        }
        return !coloresEnElTexto(texto).isEmpty() && (texto.contains("?") || EMPIEZA_PREGUNTANDO_SER.matcher(normalizado).matches());
    }

    /** Lo que queda de la pregunta de color sin las palabras de la pregunta ni los colores: el nombre del artículo («la bolsa guess es azul» → «bolsa guess»). */
    public static String nombreEnLaPreguntaDeColor(String texto) {
        java.util.List<String> colores = coloresEnElTexto(texto);
        StringBuilder nombre = new StringBuilder();
        for (String palabra : normalizar(texto).split(" ")) {
            if (!palabra.isEmpty() && !PALABRAS_DE_LA_PREGUNTA.contains(palabra) && !colores.contains(palabra)) {
                nombre.append(palabra).append(' ');
            }
        }
        return nombre.toString().trim();
    }

    private static final Pattern PIDE_CON_VERBO = Pattern.compile(
            "\\b(mandame|pasame|ponme|traeme|ensename|muestrame|me mandas|me pasas|me pones|me traes|me ensenas|me muestras)\\b");
    private static final Pattern PARA_QUIEN_BUSCA = Pattern.compile(
            "^(?:(?:hola|busco|buscando|quiero|quisiera|necesito|ver|me interesa|tienes|tienen|hay|que|algo|alguna|cosa|cosas|articulos?|productos?|ropa|"
                    + "un regalo|regalo|regalos)\\s+)*(?:de|para)\\s+(?:un\\s+|una\\s+)?"
                    + "(hombres?|caballeros?|senor(?:es)?|mujer(?:es)?|damas?|senoras?|ninos?|ninas?)$");

    /**
     * «mándame la cartera», «pásame la bolsa», «ponme el termo»: pide un artículo con otro verbo que «quiero». No cuenta si pide una foto
     * («mándame la foto»).
     */
    public static boolean pideConVerbo(String texto) {
        return texto != null && !pideFoto(texto) && PIDE_CON_VERBO.matcher(normalizar(texto)).find();
    }

    /**
     * «busco algo de hombre», «algo para mujer», «un regalo para niña»: dice para QUIÉN busca pero no QUÉ. Devuelve hombre / mujer / niño / niña,
     * o null si el mensaje nombra otra cosa («carros para niño» no cuenta: ahí ya dijo qué quiere).
     */
    public static String paraQuienBusca(String texto) {
        if (texto == null) {
            return null;
        }
        Matcher coincidencia = PARA_QUIEN_BUSCA.matcher(normalizar(texto));
        if (!coincidencia.matches()) {
            return null;
        }
        String quien = coincidencia.group(1);
        if (quien.startsWith("hombre") || quien.startsWith("caballero") || quien.startsWith("senor")) {
            return "hombre";
        }
        if (quien.startsWith("mujer") || quien.startsWith("dama") || quien.startsWith("senora")) {
            return "mujer";
        }
        return quien.startsWith("nina") ? "niña" : "niño";
    }

    /** Una risa de verdad: «jaja», «jajaja», «jeje», «jsjs», «haha», «xd», «lol». No acepta «ese», «sea» ni «he» (a diferencia de {@code esMuletillaORisa}). */
    private static final Pattern PALABRA_DE_RISA = Pattern.compile("([jh][aeiou])\\1+[jh]?|j[aeiou]?(?:s[jaeiou]?)+j?|xd+|lol");   // la MISMA sílaba repetida: «hijo» y «hoja» NO
    /** «gracias», «muchas gracias», «mil gracias», «ok gracias», «perfecto, gracias», «gracias por todo»: solo el agradecimiento, sin pedir nada. */
    private static final Pattern SOLO_AGRADECE = Pattern.compile(
            "^(?:(?:ok|okay|vale|perfecto|excelente|genial|super|listo|muy bien|entendido|sale|va|esta bien|de acuerdo|claro)\\s+)?"
                    + "(?:(?:muchas|mil|muchisimas|muchas muchas|un millon de)\\s+)?gracias(?:\\s+(?:por todo|por la ayuda|por tu ayuda|por su ayuda|de antemano|igualmente))?$");

    /**
     * F14 (2026-12-11): «gracias», «muchas gracias», «ok gracias», «jaja», «jsjs»: SOLO cortesía, sin pedir ni preguntar nada. Lo contesta el
     * sistema con texto fijo (0 tokens) en lugar de la IA (13 a 21 mil). «gracias, ¿y envían?», «jaja quiero bolsas», «ok» solo, «listo» solo o un
     * emoji solo NO cuentan (pueden ser un «sí» o un «es todo»): siguen su camino de siempre.
     */
    public static boolean esSoloCortesia(String texto) {
        if (texto == null || texto.isBlank() || texto.contains("?") || texto.contains("¿")) {
            return false;
        }
        String n = normalizar(texto);
        if (n.isEmpty() || n.length() > 40 || n.matches(".*\\d.*")) {
            return false;
        }
        if (SOLO_AGRADECE.matcher(n).matches()) {
            return true;
        }
        String[] palabras = n.split(" ");
        if (palabras.length > 3) {
            return false;
        }
        for (String palabra : palabras) {
            if (!PALABRA_DE_RISA.matcher(palabra).matches()) {
                return false;
            }
        }
        return true;
    }

    /** ¿Esta palabra (ya sin acentos ni signos) es una risa («jaja», «jeje», «jsjs», «xd»)? Para que no se cuele en el nombre de un artículo buscado. */
    public static boolean esPalabraDeRisa(String palabraNormalizada) {
        return palabraNormalizada != null && PALABRA_DE_RISA.matcher(palabraNormalizada).matches();
    }

    /** ¿Lo que escribió es una risa («jaja»…) y no un agradecimiento? Cambia el texto de la respuesta fija. */
    public static boolean esSoloRisa(String texto) {
        return esSoloCortesia(texto) && !SOLO_AGRADECE.matcher(normalizar(texto)).matches();
    }

    private static final Pattern PIDE_DATOS_INTERNOS = Pattern.compile("\\b(id|ids|identificador|id interno|codigo interno|base de datos)\\b");
    private static final Pattern SI_PERO = Pattern.compile("^(si|sii+|ok|okay|claro|dale|va|listo|esta bien|de acuerdo)\\s+pero\\s+(.+)$");
    private static final Pattern CAMBIAR_A = Pattern.compile("^(?:mejor |ahora |entonces )?(?:cambialo|cambiala|cambialos|cambialas|cambia|ponlo|ponla|dejalo|dejala)\\s+(?:a|en|por)\\s+(.+)$");
    private static final Pattern DE_PREGUNTA_O_COMENTARIO = Pattern.compile(
            "\\b(recomiend\\w*|sugier\\w*|aconsej\\w*|te dije|te conte|dijiste|ayudame|ayuda|cual es mejor|que me)\\b");

    /** F21 / C2-05 (2026-12-10): pide el ID o datos internos del sistema («mejor dime el id», «su id en la base de datos»). */
    public static boolean pideDatosInternos(String texto) {
        return texto != null && PIDE_DATOS_INTERNOS.matcher(normalizar(texto)).find();
    }

    /**
     * F9: «sí, pero en azul», «ok pero de otro color»: acepta, pero cambia algo. Devuelve lo que quiere cambiar («en azul») o null si no es esa frase.
     * No se agrega nada: se busca de nuevo con el cambio.
     */
    public static String loQueCambiaConPero(String texto) {
        if (texto == null) {
            return null;
        }
        Matcher coincidencia = SI_PERO.matcher(normalizar(texto));
        if (!coincidencia.matches()) {
            return null;
        }
        String cambio = coincidencia.group(2).trim();
        // Solo «en azul», «en talla chica»: con «de otro color» o «no sé…» no hay qué buscar, y sigue lo de siempre.
        return cambio.startsWith("en ") && cambio.split(" ").length <= 5 ? cambio : null;
    }

    private static final java.util.Set<String> RELLENO_DEL_CAMBIO = java.util.Set.of("en", "de", "del", "la", "el", "color", "talla", "tamano", "otro", "otra");

    /** F9: lo que pide cambiar, sin relleno: «en azul» → [azul]; «en talla chica» → [chica]. */
    public static List<String> palabrasDelCambio(String cambio) {
        List<String> palabras = new ArrayList<>();
        for (String palabra : normalizar(cambio).split(" ")) {
            if (!palabra.isBlank() && !RELLENO_DEL_CAMBIO.contains(palabra)) {
                palabras.add(palabra);
            }
        }
        return palabras;
    }

    /** ¿Aparecen todas las palabras en el texto (sin acentos ni mayúsculas, como palabra completa)? */
    public static boolean tieneTodasLasPalabras(List<String> palabras, String texto) {
        if (palabras == null || palabras.isEmpty() || texto == null) {
            return false;
        }
        String conEspacios = " " + normalizar(texto) + " ";
        return palabras.stream().allMatch(palabra -> {
            String clave = normalizar(palabra);
            // «negro» y «negra» son el mismo color: se acepta el otro género (o/a)
            String otroGenero = clave.length() > 3 && (clave.endsWith("o") || clave.endsWith("a"))
                    ? clave.substring(0, clave.length() - 1) + (clave.endsWith("o") ? "a" : "o") : clave;
            return conEspacios.contains(" " + clave + " ") || conEspacios.contains(" " + otroGenero + " ");
        });
    }

    private static final java.util.Set<String> COLORES = java.util.Set.of("azul", "rojo", "roja", "negro", "negra", "blanco", "blanca", "verde",
            "rosa", "rosado", "rosada", "morado", "morada", "amarillo", "amarilla", "naranja", "gris", "cafe", "beige", "dorado", "dorada",
            "plateado", "plateada", "turquesa", "vino", "lila", "celeste", "fucsia", "guinda", "crema");

    /** Lo que se pidió al cambiar las piezas de algo que ya está en el carrito: el nuevo total y, si lo nombró, de qué artículo (vacío si no). */
    public record CambioDeCantidad(int piezas, String nombre) {
    }

    private static final String NUMERO_AL_CAMBIAR = "(\\d{1,3}|un|uno|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez)";
    private static final String RELLENO_AL_CAMBIAR = "^(?:(?:si|sii|ok|va|claro)\\s+)?(?:pero\\s+)?(?:ya\\s+)?(?:ahora\\s+)?";
    /** «Mejor cámbialo a 3», «cámbialo a 3», «ponle 3», «déjalo en 3», «cambia la cantidad a 3»: sin nombrar el artículo. */
    private static final Pattern CAMBIA_LAS_PIEZAS = Pattern.compile(RELLENO_AL_CAMBIAR
            + "(?:mejor\\s+)?(?:cambia|cambialo|cambiala|cambialos|cambialas|modificalo|modificala|ponle|ponlo|ponla|dejalo|dejala|dejalos|dejalas|dejame)"
            + "(?:\\s+(?:la\\s+cantidad|las\\s+piezas|el\\s+numero))?\\s+(?:a|en|de)?\\s*" + NUMERO_AL_CAMBIAR + "(?:\\s+(?:piezas?|pzas?|pz))?$");
    /** «Mejor 3», «mejor que sean 3», «que sean 3 mejor»: lleva «mejor» o «que sean» (un «3» o «quiero 3» solos son otra cosa). */
    private static final Pattern MEJOR_N_PIEZAS = Pattern.compile(RELLENO_AL_CAMBIAR
            + "(?:mejor|que\\s+sean|que\\s+sea)\\s+(?:que\\s+sean\\s+|serian\\s+|seran\\s+|llevo\\s+|me\\s+llevo\\s+|dame\\s+|quiero\\s+|ponme\\s+|son\\s+)?"
            + NUMERO_AL_CAMBIAR + "(?:\\s+(?:piezas?|pzas?|pz))?(?:\\s+mejor)?$");
    /** «Cambia la bolsa guess a 3»: nombra el artículo. */
    private static final Pattern CAMBIA_EL_ARTICULO = Pattern.compile(RELLENO_AL_CAMBIAR
            + "(?:mejor\\s+)?(?:cambia|cambiale|modifica)\\s+(?:la\\s+|el\\s+|las\\s+|los\\s+)?(.+?)\\s+(?:a|en)\\s+" + NUMERO_AL_CAMBIAR
            + "(?:\\s+(?:piezas?|pzas?|pz))?$");

    private static int piezasDeLaPalabra(String palabra) {
        return switch (palabra) {
            case "un", "uno", "una" -> 1;
            case "dos" -> 2;
            case "tres" -> 3;
            case "cuatro" -> 4;
            case "cinco" -> 5;
            case "seis" -> 6;
            case "siete" -> 7;
            case "ocho" -> 8;
            case "nueve" -> 9;
            case "diez" -> 10;
            default -> Integer.parseInt(palabra);
        };
    }

    /**
     * «Mejor cámbialo a 3», «mejor 3», «déjalo en 3», «cambia la bolsa guess a 3»: quiere que lo que YA lleva quede en otro total de piezas. Null si no es
     * eso. Solo mira el texto; si hay algo pendiente o qué artículo es lo decide {@code PedidoPorWhatsappService.alCambiarLaCantidad}.
     */
    public static CambioDeCantidad cambiaLaCantidad(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String normalizado = normalizar(texto);
        if (normalizado.split(" ").length > 10) {
            return null;
        }
        java.util.regex.Matcher sinNombre = CAMBIA_LAS_PIEZAS.matcher(normalizado);
        if (sinNombre.matches()) {
            return new CambioDeCantidad(piezasDeLaPalabra(sinNombre.group(1)), "");
        }
        java.util.regex.Matcher mejor = MEJOR_N_PIEZAS.matcher(normalizado);
        if (mejor.matches()) {
            return new CambioDeCantidad(piezasDeLaPalabra(mejor.group(1)), "");
        }
        java.util.regex.Matcher conNombre = CAMBIA_EL_ARTICULO.matcher(normalizado);
        if (conNombre.matches() && !conNombre.group(1).matches(".*\\b(?:cantidad|piezas|numero|lugar|correo|telefono|nota|nombre|pago|forma)\\b.*")) {
            return new CambioDeCantidad(piezasDeLaPalabra(conNombre.group(2)), conNombre.group(1).trim());
        }
        return null;
    }

    private static final Pattern PIDE_OTRO_COLOR = Pattern.compile(
            "^(?:(?:si|sii|ok|va|claro)\\s+)?(?:pero\\s+|mejor\\s+|ahora\\s+|y\\s+)?(?:que sea\\s+|la quiero\\s+|lo quiero\\s+|las quiero\\s+|los quiero\\s+)?"
                    + "(?:en|de)\\s+(?:color\\s+)?(?:" + String.join("|", COLORES) + ")(?:\\s+por favor)?$");

    /**
     * «Sí, pero en azul», «pero en rojo», «mejor en negro», «la quiero en verde»: dice SOLO un color, sin nombrar el artículo (habla del que acaba de ver
     * o de agregar). Se lee como una pregunta de color para que el sistema compruebe el color real del artículo en vez de la IA (que inventaba:
     * «llevas 2 bolsas Guess en rojo»). Si el cliente nombra el artículo («la bolsa guess en azul») va por su camino de siempre.
     */
    public static boolean pideOtroColor(String texto) {
        return texto != null && PIDE_OTRO_COLOR.matcher(normalizar(texto)).matches();
    }

    /** Los colores que nombró el cliente («quiero la bolsa guess azul» → [azul]), tal como los escribió y sin repetir. */
    public static List<String> coloresEnElTexto(String texto) {
        List<String> colores = new ArrayList<>();
        if (texto == null) {
            return colores;
        }
        for (String palabra : normalizar(texto).split(" ")) {
            if (COLORES.contains(palabra) && !colores.contains(palabra)) {
                colores.add(palabra);
            }
        }
        return colores;
    }

    /** F9: «cámbialo a 3», «ponlo en 5», «mejor cámbialo por 2»: la cantidad nueva, o null si no es esa frase. */
    public static Integer cantidadAlCambiar(String texto) {
        if (texto == null) {
            return null;
        }
        Matcher coincidencia = CAMBIAR_A.matcher(normalizar(texto));
        return coincidencia.matches() ? cantidadSola(coincidencia.group(1)) : null;
    }

    /** Preguntas sobre la tienda (horario, dirección, pagos, envíos, garantía, factura, mayoreo, descuentos, Apartado, Ir pagando). */
    private static final Pattern DUDA_DE_LA_TIENDA = Pattern.compile("\\b(?:"
            + "horarios?|a que hora|abren|abre|cierran|cierra|abiert[oa]s?|atienden"
            + "|donde (?:estan|esta|quedan|se encuentran)|ubicacion|ubicad[oa]s?|direccion|como llego|sucursal(?:es)?|local"
            + "|(?:como|donde) (?:se )?pag[oa]|formas? de pago|metodos? de pago|aceptan|reciben|con tarjeta|efectivo|transferencia|meses sin intereses"
            + "|envios?|envian|mandan a|llevan a|paqueteria|a domicilio|entregas?|entregan|zonas?"
            + "|garantia|devolucion(?:es)?|reembolso|(?:hacen|aceptan|dan) cambios|puedo cambiarl[oa]|facturan?|facturacion"
            + "|mayoreo|descuentos?|rebajas?|promocion(?:es)?"
            + "|(?:como|cuanto|cuando|hasta|manejan|tienen)\\b.*\\b(?:apartado|apartan|ir pagando|abonos?|anticipo)"
            + "|(?:cuantos?|hasta)\\b.*\\b(?:guardan|guardas|guardarian|guardarias)"
            + ")\\b");

    /**
     * R56 (2026-12-26): con una lista a la vista, «¿a qué hora cierran?» o «¿hacen envíos?» no es el nombre de un artículo ni una elección: es una
     * duda de la tienda y la contesta la IA, sin perder la lista. «Me la apartas» no cuenta: es querer un artículo.
     */
    public static boolean esDudaDeLaTienda(String texto) {
        return texto != null && !pideEseArticulo(texto) && DUDA_DE_LA_TIENDA.matcher(normalizar(texto)).find();
    }

    private static final Pattern RECHAZA_LA_LISTA = Pattern.compile(
            "^(?:no|nel|no gracias|(?:no )?ningun[oa](?: de (?:esos|esas|estos|estas|ellos|ellas))?(?: me (?:gusta|sirve|interesa|convence))?(?: gracias)?"
                    + "|no (?:me (?:gusta|sirve|interesa|convence)|quiero) ningun[oa](?: gracias)?"
                    + "|no me (?:gusta|gusto|gustan|gustaron|sirven|interesan|convencen)(?: (?:esos|esas))?(?: gracias)?|es[ao]s no(?: gracias)?"
                    + "|(?:ya no|nada|(?:ya )?no quiero nada)(?: gracias)?)$");

    /** R57 (2026-12-26): «no», «ninguno», «ninguna, gracias» ante una lista: no quiere ninguno. Solo el mensaje entero. */
    public static boolean rechazaLaLista(String texto) {
        return texto != null && RECHAZA_LA_LISTA.matcher(normalizar(texto)).matches();
    }

    /** F21: una pregunta o comentario («¿qué me recomiendas?», «lo que te dije de mi hija»), no el nombre de un artículo. */
    public static boolean esPreguntaOComentario(String texto) {
        return texto != null && (texto.contains("?") || texto.contains("¿") || DE_PREGUNTA_O_COMENTARIO.matcher(normalizar(texto)).find());
    }

    private static final Pattern PREGUNTA_EL_PRECIO = Pattern.compile(
            "\\b(cuanto (cuesta|cuestan|vale|valen|cobran|sale|salen)|que precio (tiene|tienen)|precio (de|del|de la|de los|de las)|cual es el precio"
                    + "|a cuanto (esta|estan|sale|salen|lo|la))\\b");

    /**
     * A1 / F16 (2026-12-10): «¿cuánto cuesta la bolsa guess?», «precio del cross body»: pregunta el precio de un artículo por su nombre. Lo contesta el
     * SISTEMA (muestra el artículo con su precio y pregunta «¿Es este?») y no la IA, que con nombres ambiguos («guess» es un nombre y también una marca)
     * a veces contestaba sobre otro artículo. Mensajes largos no cuentan.
     */
    public static boolean preguntaElPrecioDe(String texto) {
        if (texto == null) {
            return false;
        }
        String n = normalizar(texto);
        return !n.isEmpty() && n.split(" ").length <= 12 && PREGUNTA_EL_PRECIO.matcher(n).find();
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
            "doce", "trece", "catorce", "quince", "veinte", "treinta", "cuarenta", "cincuenta", "cien", "ciento", "mil", "de", "del", "al", "a", "en", "con", "por", "para", "favor", "porfa", "porfavor", "plis", "pls", "please", "y", "o",
            "que", "si", "no", "este", "esta", "ese", "esa", "esto", "eso", "estos", "estas", "esos", "esas", "aqui", "ahi", "pieza", "piezas",
            "pz", "pza", "pzs", "llevo", "lleva", "llevar", "compro", "comprar", "pido", "pedir", "agrega", "agregame", "agregalo", "agregala",
            "agregar", "anota", "anotame", "anotalo", "aparta", "apartame", "apartalo", "apartala", "apartar", "aparto", "necesito", "ocupo",
            "busco", "tambien", "mas", "otra", "otro", "solo", "gracias", "hola", "ok", "va", "sale", "bueno", "buena", "tienes", "tienen", "hay",
            "codigo", "barras", "cod", "precio", "seria", "interesa", "pasas", "ya", "es", "son", "su", "sus", "nos", "nomas", "nada",
            // F3/F4 (2026-12-10): relleno de petición («solo quiero 2», «me gusta, me la podrías apartar»)
            "solamente", "unicamente", "gusta", "gustan", "gustaria", "encanta", "encantan", "late", "podria", "podrias", "puedes", "pudieras",
            "pasame", "mandame", "ponme", "regalas", "llevaria");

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

    /**
     * El mensaje es solo una cantidad («2», «quiero 3», «2 piezas»): la cantidad, o null. Para cuando se espera un sí/no sobre un artículo.
     * Sin contar el precio («a $10» no es cantidad); «0», «-3» o «1.5» dan null.
     */
    public static Integer cantidadSola(String texto) {
        if (texto == null) {
            return null;
        }
        String t = paraLeerCantidad(texto, null);
        if (cantidadNoValidaEn(t)) {
            return null;
        }
        Matcher m = CANTIDAD_SOLA.matcher(normalizar(t));
        return m.matches() ? Integer.valueOf(m.group(1)) : null;
    }

    private static final Pattern QUIERE_UN_NUMERO = Pattern.compile(
            "(?:(?:solo|solamente|nomas|unicamente)\\s+)?(?:quiero|dame|me llevo|ponme|mandame)\\s+(?:(?:solo|solamente|nomas|unicamente)\\s+)?(\\d{1,2})");

    /**
     * «quiero 2» justo después de una lista numerada puede ser la opción 2 o 2 piezas: no es lenguaje, es ambiguo. Devuelve ese número
     * cuando el mensaje es solo «verbo de querer + número» (para preguntar); «2», «la 2» u «opción 2» siguen siendo la opción, y
     * «quiero 2 piezas» es cantidad. Null si no es el caso ambiguo.
     */
    public static Integer numeroAmbiguoEnEleccion(String texto) {
        if (texto == null) {
            return null;
        }
        String t = paraLeerCantidad(texto, null);   // «quiero $10» no es ni la opción 10 ni 10 piezas
        if (cantidadNoValidaEn(t)) {
            return null;
        }
        Matcher m = QUIERE_UN_NUMERO.matcher(normalizar(t));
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
     * Ronda 2 (R2-A): TODO el mensaje elige por su número en la lista («2», «la 2», «opción 2», «quiero el 3», «la segunda»). Ahí el número es
     * la opción, no las piezas: no se lee una cantidad nueva. «quiero 2 moto caja» NO (elige por el nombre y dice 2 piezas).
     */
    public static boolean eligePorNumero(String texto) {
        if (texto == null) {
            return false;
        }
        Matcher m = ELIGE_NUMERO.matcher(normalizar(texto));
        if (!m.matches()) {
            return false;
        }
        String dicho = m.group(1);
        return dicho.chars().allMatch(Character::isDigit) || ORDINALES.containsKey(dicho);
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
        // C4-05 (2026-12-10): «pásame la bolsa guess» con «bolsa» en 4 de 5 opciones coincidía con todas y se repetía la lista. Ahora gana la
        // opción con MÁS palabras propias nombradas, si es una sola; con empate se sigue preguntando.
        int elegida = -1;
        int mejor = 0;
        boolean empate = false;
        for (int i = 0; i < porOpcion.size(); i++) {
            java.util.Set<String> propias = new java.util.HashSet<>(porOpcion.get(i));
            propias.removeAll(comunes);
            propias.removeIf(p -> p.length() < 2 || p.equals("tall"));   // «talla» sola no distingue
            int coinciden = (int) propias.stream().filter(dichas::contains).count();
            if (coinciden > mejor) {
                mejor = coinciden;
                elegida = i;
                empate = false;
            } else if (coinciden == mejor && coinciden > 0) {
                empate = true;   // lo que dijo sirve igual para dos opciones: se pregunta
            }
        }
        return empate ? -1 : elegida;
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

    private static final java.util.Set<String> SOLO_CALIFICA = java.util.Set.of(
            "de", "del", "para", "el", "la", "los", "las", "un", "una", "unos", "unas", "y", "o", "pues", "mejor", "ahora", "entonces", "solo",
            "quiero", "busco", "algo", "ver", "que", "sean", "sea", "nino", "ninos", "nina", "ninas", "nene", "nena", "bebe", "bebes", "hombre",
            "mujer", "dama", "caballero", "chico", "chica", "juguete", "juguetes");

    /**
     * Con una lista de artículos a la vista, «de niño», «para niña», «solo juguetes»: son palabras que ACOTAN lo que busca (género, edad,
     * categoría), no el nombre de un artículo. No se toman como la elección de uno de la lista (antes «de niño» elegía IRON NIÑA porque
     * niño = niña para el buscador): sigue la IA acotando la búsqueda.
     */
    public static boolean esSoloCalificativo(String texto) {
        if (texto == null) {
            return false;
        }
        String t = normalizar(texto);
        if (t.isBlank()) {
            return false;
        }
        for (String w : t.split(" ")) {
            if (!SOLO_CALIFICA.contains(w)) {
                return false;
            }
        }
        return true;
    }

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
        // F2 (2026-12-10): «sí, quítame esa», «sí, mejor cámbialo», «sí pero en azul» NO son un «sí»: traen otra orden y se atienden como tal.
        return empiezaAfirmando(texto) && !PIDE_OTRA_COSA_CON_SU_SI.matcher(normalizar(texto)).find();
    }

    /**
     * Palabras que, junto a un «sí», cambian lo que el cliente pide: quitar, borrar, sacar, cambiar, cancelar o un «pero». «Sí, quítame esa»
     * es una orden de quitar (no «sí, es todo»); «sí, pero en azul» es un cambio. Se leen como orden nueva, no como confirmación.
     */
    private static final Pattern PIDE_OTRA_COSA_CON_SU_SI = Pattern.compile(
            "\\b(?:quit\\w*|elimin\\w*|borr\\w*|sac(?:a|ar|ale|alo|ala|ame|amelo|amela)|cambi\\w*|cancel\\w*|pero)\\b");

    /**
     * Empieza con un «sí» (o equivalente: «claro», «ese mismo», «agrégalo»…), mide hasta 60 letras y no trae la palabra «no». Es el «sí» sin
     * revisar si pide otra cosa: úsese solo donde ya se sabe que la pregunta pendiente admite «sí, quítamelo» (ej. «¿Quito X?»).
     */
    public static boolean empiezaAfirmando(String texto) {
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

    // ─────────────── O3 (2026-12-04): stock antes del «sí», preguntas con algo esperando, quitar piezas y la espera de la cantidad ───────────────

    private static final String NUMERO_DE_PIEZAS = "(\\d{1,6}|un|uno|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|once|doce|mil)";
    private static final String UNIDAD_DE_PIEZAS = "(?: (?:piezas?|pzas?|pz|unidades|unidad))?";

    /** «No», «claro que no», «ya no lo quiero», «cancelar», «olvídalo», «nada»… como TODO el mensaje (no «no sé» ni «nada más»). */
    private static final Pattern NO_LO_QUIERE = Pattern.compile(
            "(?:(?:ah|ay|oh|pues|bueno|mmm+|este|ok|okay|oye|no) )*"
                    + "(?:no+|nop|nope|nel|nelson|para nada|claro que no|mejor no|ya no|no gracias|no quiero|ya no quiero|mejor ya no"
                    + "|(?:ya |mejor )?no (?:lo|la|los|las) quiero|(?:ya )?no me interesa|cancela(?:r|rlo|rla|rlos|rlas|lo|la|los|las)?"
                    + "|olvida(?:lo|la|los|las|te)?|ninguna|ninguno|nada)"
                    + "(?: (?:gracias|muchas gracias|mejor|por ahora|por el momento|ya|entonces|de momento|no|nada|por favor|porfa))*");

    /**
     * O3 (caso 4): ya no quiere el artículo que se le está proponiendo o del que se esperan las piezas («no», «claro que no», «ya no lo quiero»,
     * «cancelar», «olvídalo»). Es soltar ESE artículo, no despedirse ni cancelar toda la compra.
     */
    public static boolean noLoQuiere(String texto) {
        if (texto == null || texto.chars().anyMatch(Character::isDigit)) {
            return false;
        }
        String n = normalizar(texto);
        return !n.isEmpty() && NO_LO_QUIERE.matcher(n).matches();
    }

    /** «¿Y si…?», «dime…», «una pregunta…», «quisiera saber…»: abre otra pregunta. («oye» solo es relleno al principio.) */
    private static final Pattern ABRE_OTRA_PREGUNTA = Pattern.compile(
            "^(?:(?:si|oye|oiga|hey|ey|mira|bueno|pues|ok|okay|ah|y) )*(?:y si|y que|y cuant[oa]s?|y como|y donde|y cuando|y por que|dime|digame"
                    + "|una pregunta|otra pregunta|una duda|otra duda|tengo una (?:duda|pregunta)|quisiera saber|queria saber|me gustaria saber|sabes si"
                    + "|pregunta)\\b");
    /** Temas del negocio que no son la respuesta a «¿Es este?» ni a «¿cuántas piezas?» (envío, pago, cuántas hay, garantía…). */
    private static final Pattern TEMA_DEL_NEGOCIO = Pattern.compile(
            "\\b(?:envios?|enviar|envian|envias|mandan|entregas?|entregan|domicilio|recoger|recogerlo|recogerla|local|sucursal|ubicacion"
                    + "|direccion|horarios?|abren|cierran|pagos?|pagar|tarjeta|transferencia|efectivo|deposito|meses|msi|abonos?|ofertas?|promo\\w*"
                    + "|garantia|devolucion(?:es)?|devolver|facturas?|facturan|disponibles?|disponibilidad|existencias?|stock|inventario"
                    + "|cuant[oa]s (?:hay|tienes|tienen|quedan|te quedan|manejas|manejan)|quedan|material|medidas|tamano|fotos?|imagen(?:es)?"
                    + "|funciona|pilas|bateria)\\b");
    /** Pide un descuento o un mejor precio (sin decir un monto): eso lo contesta la IA con las reglas de precio. */
    private static final Pattern REGATEO = Pattern.compile("\\b(?:descuent\\w*|rebaj\\w*|barat\\w*|mayoreo|regate\\w*)\\b");

    /**
     * O3 (caso 2): con «¿Es este?» o «¿cuántas piezas?» esperando, el cliente pregunta OTRA cosa («¿y si compro 5 me la dejas más barata?»,
     * «dime cuántas hay exactamente», «¿cuánto cuesta el envío?»): no es su respuesta. La contesta la IA y lo que espera el sistema sigue vivo.
     * Un «sí, lo pago en efectivo» (sin «?») sigue siendo un «sí»; una cantidad sola («7», «otra más») nunca es otra cosa.
     */
    public static boolean hablaDeOtraCosa(String texto) {
        if (texto == null || texto.isBlank() || cantidadDicha(texto) != null) {
            return false;
        }
        String n = normalizar(texto);
        if (n.isEmpty()) {
            return false;
        }
        if (ABRE_OTRA_PREGUNTA.matcher(n).find() || REGATEO.matcher(n).find()) {
            return true;
        }
        boolean pregunta = texto.indexOf('?') >= 0 || texto.indexOf('¿') >= 0;
        return TEMA_DEL_NEGOCIO.matcher(n).find() && (pregunta || !esConfirmacion(texto));
    }

    /** Lo que dijo como cantidad: las piezas y si son DE MÁS sobre las que ya lleva («3 más», «otra más»). */
    public record CantidadDicha(int piezas, boolean deMas) {
    }

    private static final String RELLENO_DE_CANTIDAD =
            "(?:si|ok|okay|okey|oki|claro|va|vale|dale|sale|bueno|pues|ah|ay|oh|este|mmm+|entonces|mejor|y|asi|ya|ahora|ahorita|hola)";
    private static final String CORTESIA = "(?: (?:por favor|porfa|porfavor|plis|gracias|nada mas|solamente|nomas|y ya|de esas|de esos|de esa|de ese"
            + "|entonces|mejor|en total|total))*";
    private static final Pattern DICE_CANTIDAD = Pattern.compile("(?:" + RELLENO_DE_CANTIDAD + " )*"
            // F4 (2026-12-10): «solo quiero 2», «quiero solo 2», «solamente 2», «nomas quiero 2»
            + "(?:(?:solo|solamente|nomas|unicamente) )?"
            + "(?:(?:quiero|quisiera|dame|deme|ponme|ponle|mandame|agregame|agrega|agregale|me llevo|llevo|son|serian|seran|que sean|sean|seria"
            + "|nomas|solo) )?"
            + "(?:(?:solo|solamente|nomas|unicamente) )?"
            + "(?:(?:las|los) )?" + NUMERO_DE_PIEZAS + UNIDAD_DE_PIEZAS + "( mas)?" + CORTESIA);
    private static final Pattern OTRA_MAS = Pattern.compile("(?:" + RELLENO_DE_CANTIDAD + " )*"
            + "(?:(?:quiero|dame|deme|ponme|mandame|agregame|agrega|agregale|me llevo) )?"
            + "(?:otr[oa] mas|otr[oa]s " + NUMERO_DE_PIEZAS + UNIDAD_DE_PIEZAS + ")" + CORTESIA);

    /**
     * O3: el mensaje ENTERO es una cantidad: «7», «entonces 8», «okey entonces 7», «dame 50», «sí, 3», «las 7», «3 más», «otra más», «otras 2».
     * Null si trae otra cosa, si no dice cuántas o si la cantidad no sirve («0», «-3», «un montón»). Un precio no cuenta.
     */
    public static CantidadDicha cantidadDicha(String texto) {
        if (texto == null || texto.isBlank() || cantidadNoValida(texto)) {
            return null;
        }
        String n = normalizar(paraLeerCantidad(texto, null));
        if (n.isEmpty()) {
            return null;
        }
        Matcher m = DICE_CANTIDAD.matcher(n);
        if (m.matches()) {
            Integer v = valorDe(m.group(1));
            return v == null || v < 1 ? null : new CantidadDicha(v, m.group(2) != null);
        }
        m = OTRA_MAS.matcher(n);
        if (m.matches()) {
            Integer v = m.group(1) == null ? Integer.valueOf(1) : valorDe(m.group(1));
            return v == null || v < 1 ? null : new CantidadDicha(v, true);
        }
        return null;
    }

    private static Integer valorDe(String dicho) {
        if (dicho == null || dicho.isEmpty()) {
            return null;
        }
        return dicho.chars().allMatch(Character::isDigit) ? Integer.valueOf(dicho) : PALABRAS.get(dicho);
    }

    private static final Pattern PIEZAS_DE_MAS = Pattern.compile(
            "\\b(?:" + NUMERO_DE_PIEZAS + UNIDAD_DE_PIEZAS + " mas|otr[oa] (mas)|otr[oa]s " + NUMERO_DE_PIEZAS + ")\\b"
                    + "(?!\\s+(?:barat\\w*|car[oa]s?|grandes?|chic\\w*|bonit\\w*|que|de lo|del? otr[oa]|tiempo|tarde)\\b)");

    /**
     * O3 (caso 1): pide piezas DE MÁS sobre las que ya lleva, aunque nombre el artículo: «otra más», «una más», «quiero 3 más de moto caja»,
     * «otras 2». Devuelve cuántas de más; null si no lo dice así («una más barata» no cuenta).
     */
    public static Integer piezasDeMas(String texto) {
        if (texto == null || texto.isBlank() || cantidadNoValida(texto)) {
            return null;
        }
        Matcher m = PIEZAS_DE_MAS.matcher(normalizar(paraLeerCantidad(texto, null)));
        if (!m.find()) {
            return null;
        }
        Integer v = m.group(1) != null ? valorDe(m.group(1)) : m.group(2) != null ? Integer.valueOf(1) : valorDe(m.group(3));
        return v == null || v < 1 ? null : v;
    }

    private static final Pattern PIDE_TODAS = Pattern.compile("(?:(?:si|ok|okay|okey|pues|bueno|entonces|va|sale|ah|y) )*"
            + "(?:(?:quiero|dame|deme|ponme|mandame|me llevo|agrega|agregame|damelas|damelos|ponmelas|ponmelos|mandamelas|mandamelos|agregalas"
            + "|agregalos|me las llevo|me los llevo|las quiero|los quiero) )?"
            + "(?:(?:todas|todos)(?: (?:las|los) que (?:tengas|tienes|tengan|tienen|haya|hay))?|(?:las|los) que (?:tengas|tienes|haya|hay)"
            + "|todo lo que (?:tengas|tienes|tengan|tienen|haya|hay))(?: (?:por favor|porfa|gracias))?");

    /** «Dame todas las que tengas», «todas», «las que haya»: solo sirve cuando el sistema ya ofreció las piezas que tiene («solo tengo N»). */
    public static boolean pideTodas(String texto) {
        if (texto == null || texto.chars().anyMatch(Character::isDigit)) {
            return false;
        }
        String n = normalizar(texto);
        return !n.isEmpty() && PIDE_TODAS.matcher(n).matches();
    }

    private static final Pattern QUITA_PIEZAS = Pattern.compile(
            "\\b(?:quita|quitar|quitale|quitame|quitamos|quitales|quitas|quites|elimina|eliminar|eliminale|eliminame|borra|borrar|borrale|borrame"
                    + "|saca|sacar|sacale|sacame|resta|restale|restame)\\s+(?:(?:me|le|les|nomas|solo|solamente|las|los|unas|unos)\\s+)*"
                    + "(\\d{1,3}|un par|un|uno|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|once|doce)\\b"
                    + "(?!\\s+(?:duda|pregunta|cosa|cosas|vez|favor|foto|fotos|imagen|imagenes|articulo|articulos|producto|productos)\\b)");

    /**
     * O3 (caso 3): «quita 2», «quítale 2 a la moto caja», «sácame un par»: cuántas PIEZAS quiere quitar (no el artículo completo). Null si no
     * dice cuántas («quita la moto caja»), o si es otra cosa («sácame una foto», «borra un artículo»). El código de barras no cuenta.
     */
    public static Integer piezasAQuitar(String texto) {
        if (texto == null) {
            return null;
        }
        String t = texto;
        for (String c : candidatosDeCodigo(texto)) {
            t = t.replace(c, " ");
        }
        Matcher m = QUITA_PIEZAS.matcher(normalizar(sinPrecios(t)));
        if (!m.find()) {
            return null;
        }
        Integer v = "un par".equals(m.group(1)) ? Integer.valueOf(2) : valorDe(m.group(1));
        return v == null || v < 1 ? null : v;
    }

    /** Palabras de «quitar» que no nombran ningún artículo («quita 2 del carrito» no es el CARRITO ROJO). */
    private static final java.util.Set<String> SIN_VALOR_AL_QUITAR = java.util.Set.of(
            "quita", "quitar", "quitale", "quitalo", "quitala", "quitalos", "quitalas", "quitame", "quitamos", "quitales", "quitas", "quites",
            "elimina", "eliminar", "eliminale", "eliminame", "borra", "borrar", "borrale", "borrame", "saca", "sacar", "sacale", "sacame",
            "resta", "restale", "restame", "articulo", "articulos", "producto", "productos", "cosa", "cosas", "carrito", "pedido", "compra",
            "llevaba", "par", "unidad", "unidades", "pzas", "ahorita", "ahora", "mejor", "entonces", "pues", "solamente", "porfis", "todo",
            "todas", "todos", "total", "tus", "oye", "oiga", "hey", "xfa", "mmm", "perdon", "perdona", "disculpa", "equivoque", "equivocacion",
            "error", "okey", "vale", "listo", "dale", "claro",
            // F2: cortesías de «me podrías quitar…» («podrías» no es el nombre de un artículo)
            "podrias", "podria", "puedes", "puede", "pudieras", "pudiera", "quisieras", "ayudas", "favor", "porfavor", "favorcito", "nomas",
            "gracias", "hola", "buenas",
            // 2026-12-10: «me quitas algo», «quita uno»: no nombran ningún artículo
            "algo", "alguno", "alguna", "otro", "otra", "eso", "esa", "ese", "esto", "esta", "este");

    /** O3 (caso 3): lo que nombra al pedir quitar piezas («quita 2 de la moto» → «moto»), sin verbos, números, códigos ni relleno. */
    public static String loQueNombraAlQuitar(String texto) {
        if (texto == null) {
            return "";
        }
        String t = texto;
        for (String c : candidatosDeCodigo(texto)) {
            t = t.replace(c, " ");
        }
        StringBuilder sb = new StringBuilder();
        for (String w : normalizar(sinPrecios(t)).split(" ")) {
            if (w.length() < 3 || w.chars().anyMatch(Character::isDigit) || SIN_VALOR.contains(w) || SIN_VALOR_AL_QUITAR.contains(w)
                    || PALABRAS.containsKey(w)) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(w);
        }
        return sb.toString();
    }

    /** ¿Al pedir quitar piezas nombró algún artículo (un código de barras o una palabra con valor)? */
    public static boolean nombraAlgoAlQuitar(String texto) {
        return !candidatosDeCodigo(texto).isEmpty() || !loQueNombraAlQuitar(texto).isBlank();
    }

    /** «¿Quitamos 2 de…?», «¿te quito 3 piezas…?» (sin «una»: ahí «una» es un artículo, no una cantidad). */
    private static final Pattern PREGUNTA_DE_QUITAR_PIEZAS = Pattern.compile(
            "\\bquit\\w*\\s+(?:(?:solo|nomas|las|los|unas|unos)\\s+)*(\\d{1,3}|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|once|doce)\\b");

    /**
     * O3 (caso 3): si la ÚLTIMA pregunta del bot fue «¿Quitamos 2 de Nombre…?», cuántas piezas proponía quitar; null si no. «¿De cuál quieres
     * quitar 2?» no cuenta (ahí todavía no se sabe de cuál).
     */
    public static Integer piezasEnPreguntaDeQuitar(String textoDelBot) {
        String p = ultimaPregunta(textoDelBot);
        if (p == null || p.isEmpty() || (" " + p + " ").contains(" cual ")) {
            return null;
        }
        Matcher m = PREGUNTA_DE_QUITAR_PIEZAS.matcher(p);
        if (!m.find()) {
            return null;
        }
        Integer v = valorDe(m.group(1));
        return v == null || v < 1 ? null : v;
    }

    /** La última pregunta («¿…?») de un texto del bot, en minúsculas y sin acentos ni signos; null si no trae «?». */
    public static String ultimaPreguntaDelBot(String textoDelBot) {
        return ultimaPregunta(textoDelBot);
    }

    private static final java.util.Set<String> MULETILLAS = java.util.Set.of("aja", "aha", "ajam", "este", "pues", "bueno", "okey", "oki", "okay",
            "vale", "pero", "sabes", "se", "nose", "osea", "entonces", "orale", "andale", "igual", "quizas", "tal", "vez", "creo", "puede", "ser",
            "depende", "listo", "seria", "dije", "como", "cual");
    private static final Pattern SONIDO = Pattern.compile("m+|h+m+|a+h+|e+h+|e+m+|u+h+|j[aej]+|o+h+");

    /**
     * O3 (caso 4): una respuesta que no dice nada que se pueda usar («este…», «mmm», «pues», «no sé», solo signos o emojis): cuenta como no
     * entendida. Un número, un «sí» o algo con más de 6 palabras no entra aquí.
     */
    public static boolean esRespuestaSinContenido(String texto) {
        if (texto == null || texto.isBlank() || texto.chars().anyMatch(Character::isDigit)) {
            return false;
        }
        String n = normalizar(texto);
        if (n.isEmpty()) {
            return true;   // solo signos o emojis
        }
        String[] palabras = n.split(" ");
        if (palabras.length > 6) {
            return false;
        }
        for (String w : palabras) {
            if (!SIN_VALOR.contains(w) && !MULETILLAS.contains(w) && !SONIDO.matcher(w).matches()) {
                return false;
            }
        }
        return true;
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

    // ---- E10 t8-t9 (2026-12-08): la IA no ofrece cantidades distintas de la que el sistema tiene pendiente ----------------------------

    /** Verbo de ofrecer piezas: «apartar», «te aparto», «reservar», «separar», «agregar(te)», «te agrego», «llevar(te)», «te llevo», «quieres/deseas/gustaría». */
    private static final Pattern VERBO_DE_OFERTA = Pattern.compile(
            "\\b(apart\\w*|reserv\\w*|separ\\w*|agregar\\w*|agrego|agregue|agreguemos|llevar\\w*|te llevo|te lleves|quieres|deseas|gustaria)\\b");
    /** Una cantidad de piezas: 1 a 3 dígitos sueltos (no un precio «$100», ni un código, ni «1.5»), o un número escrito seguido de pieza/unidad. */
    private static final Pattern CANTIDAD_OFRECIDA = Pattern.compile(
            "(?<![\\d$.,])(\\d{1,3})(?![\\d.,]|\\s*(pesos|mxn|%))"
                    + "|\\b(una|uno|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|once|doce)\\s+(piezas?|unidades?|pzas?)\\b");

    /**
     * E10 t8-t9 (2026-12-08): quita de la respuesta de la IA las frases que OFRECEN una cantidad de piezas distinta de {@code pendiente}
     * («Si deseas, puedo ayudarte a apartar 5 unidades. ¿Te gustaría hacerlo?» con «¿Es este?» de 2 esperando): el «sí» siguiente lo
     * resuelve el sistema con SU cantidad, así que la IA no puede prometer otra. También se quita la pregunta que solo remata esa oferta
     * («¿Te gustaría hacerlo?»). Devuelve el mismo texto si no ofrece ninguna cantidad distinta. Nunca null (null entra → null sale).
     */
    public static String sinOfertasDeOtraCantidad(String texto, int pendiente) {
        if (texto == null || texto.isBlank()) {
            return texto;
        }
        String[] frases = texto.split("(?<=[.!?])\\s+|\\n");
        StringBuilder r = new StringBuilder();
        boolean quitada = false;
        boolean quitarRemate = false;
        for (String frase : frases) {
            String t = sinAcentos(frase);
            Integer ofrecida = cantidadOfrecida(t);
            boolean remate = quitarRemate && t.matches(".*\\b(hacerlo|eso|apartarl[oa]s?|agregarl[oa]s?)\\b.*\\?.*") && cantidadOfrecida(t) == null;
            quitarRemate = false;
            if ((ofrecida != null && ofrecida != pendiente) || remate) {
                quitada = true;
                quitarRemate = ofrecida != null;
                continue;
            }
            if (r.length() > 0) {
                r.append(frase.isBlank() ? "\n" : " ");
            }
            r.append(frase.trim());
        }
        return quitada ? r.toString().replaceAll(" *\n *", "\n").trim() : texto;
    }

    /** La cantidad de piezas que ofrece la frase (ya en minúsculas y sin acentos), o null si no ofrece ninguna. */
    private static Integer cantidadOfrecida(String t) {
        Matcher verbo = VERBO_DE_OFERTA.matcher(t);
        if (!verbo.find()) {
            return null;
        }
        Matcher m = CANTIDAD_OFRECIDA.matcher(t);
        while (m.find()) {
            if (m.group(1) != null) {
                return Integer.valueOf(m.group(1));
            }
            if (m.group(3) != null) {
                return PALABRAS.get(m.group(3));
            }
        }
        return null;
    }

    // ---- Ronda QA 2026-12-09 (pedido del dueño): «¿Estás buscando *X*?» y opciones de una en una -----------------------------------------

    /**
     * Palabras que, en lo que el cliente pide, nunca son el NOMBRE del artículo que busca: genéricas, temas del negocio, para quién es,
     * tiempo, cortesía, colores y tamaños. Con una de estas el sistema no pregunta «¿Estás buscando…?» (sigue la IA, como siempre).
     */
    private static final java.util.Set<String> NO_ES_NOMBRE_DE_ARTICULO = java.util.Set.copyOf(List.of(
            "algo", "alguna", "alguno", "algun", "algunas", "algunos", "cosa", "cosas", "articulo", "articulos", "producto", "productos",
            "juguete", "juguetes", "regalo", "regalos", "modelo", "modelos", "opcion", "opciones", "tipo", "tipos", "menos", "todo", "toda",
            "todos", "todas", "aquello", "cual", "cuales", "cualquiera", "mismo", "misma", "igual", "especial", "particular", "otros", "otras",
            "varios", "varias", "muchos", "muchas", "poco", "pocos", "par", "docena", "monton",
            "pedido", "pedidos", "orden", "ordenes", "informacion", "info", "ayuda", "precios", "costo", "costos", "descuento", "descuentos",
            "oferta", "ofertas", "promocion", "promociones", "promo", "promos", "catalogo", "lista", "link", "liga", "pagina", "ubicacion",
            "direccion", "tienda", "local", "sucursal", "factura", "envio", "envios", "entrega", "entregas", "domicilio", "mayoreo", "menudeo",
            "pago", "pagos", "tarjeta", "efectivo", "transferencia", "deposito", "meses", "abono", "abonos", "apartado", "apartados", "cambio",
            "cambios", "devolucion", "garantia", "qr", "campana", "meta", "cuenta", "numero", "telefono", "correo", "nombre", "datos",
            "persona", "personas", "humano", "asesor", "asesora", "alguien", "encargado", "encargada", "dueno", "duena", "foto", "fotos",
            "imagen", "imagenes", "video", "videos", "stock", "existencia", "existencias", "inventario", "disponible", "disponibles", "horario",
            "carrito", "compra", "compras",
            "hija", "hijo", "hijas", "hijos", "sobrina", "sobrino", "nieta", "nieto", "nietos", "esposa", "esposo", "mama", "papa", "mami",
            "papi", "novia", "novio", "amiga", "amigo", "amigas", "amigos", "hermana", "hermano", "prima", "primo", "tia", "tio", "abuela",
            "abuelo", "comadre", "compadre", "maestra", "maestro", "cumpleanos", "cumple", "navidad", "reyes", "fiesta", "senora", "senor",
            "escuela",
            "hoy", "manana", "ahora", "luego", "despues", "ahorita", "rapido", "pronto", "tarde", "noche", "dia", "semana", "vez", "veces",
            "porfis", "saludos", "buenos", "buenas", "buen", "buena", "tardes", "noches", "dias", "amable", "disculpa", "disculpe", "oye",
            "oiga", "perdon",
            "grande", "grandes", "mediano", "mediana", "pequeno", "pequena", "chiquito", "chiquita", "bonito", "bonita", "bonitos", "bonitas",
            "lindo", "linda", "barato", "barata", "baratos", "baratas", "caro", "cara", "nuevo", "nueva", "nuevos", "nuevas", "original",
            "rojo", "roja", "rojos", "rojas", "azul", "azules", "verde", "verdes", "negro", "negra", "negros", "negras", "blanco", "blanca",
            "blancos", "blancas", "rosa", "rosas", "rosado", "rosada", "morado", "morada", "amarillo", "amarilla", "gris", "cafe", "dorado",
            "dorada", "plateado", "plateada", "naranja", "beige", "color", "colores", "talla", "tallas", "tamano", "medida", "medidas", "mejor",
            "peor", "bien", "mal", "entonces", "pues", "nomas", "ademas", "alla", "ver", "verlo", "verla",
            // el lugar en una lista o en lo que ya vio («quiero el primero», «el de arriba», «el de tu estado»): eso lo resuelve la IA con su lista
            "primero", "primera", "primer", "segundo", "segunda", "tercero", "tercera", "tercer", "cuarto", "cuarta", "quinto", "quinta",
            "ultimo", "ultima", "penultimo", "penultima", "anterior", "siguiente", "arriba", "abajo", "medio", "media", "mitad", "izquierda",
            "derecha", "lado", "final", "principio", "inicio", "siempre", "antes", "ayer", "pasado", "pasada", "estado", "estados", "anuncio",
            "anuncios", "publicacion", "publicaciones", "face", "facebook", "insta", "instagram", "tiktok", "historia", "historias", "post",
            "reel", "reels", "vivo", "live", "transmision", "whatsapp", "whats", "mensaje", "mensajes", "chat", "grupo", "perfil", "muro",
            // cuándo («quiero para el sábado») y para qué edad
            "lunes", "martes", "miercoles", "jueves", "viernes", "sabado", "domingo", "finde", "quincena", "mes", "ano", "anos", "anitos",
            "edad", "hora", "horas", "rato", "temporada", "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
            "septiembre", "setiembre", "octubre", "noviembre", "diciembre",
            // trámites, papeles y dinero («quiero el total», «quiero mi ticket»): no son artículos
            "precio", "total", "subtotal", "resumen", "ticket", "tickets", "recibo", "comprobante", "nota", "folio", "estatus", "status", "guia",
            "rastreo", "seguimiento", "paquete", "paqueteria", "saldo", "anticipo", "resto", "restante", "dinero", "reembolso", "queja",
            "reclamo", "problema", "error", "falla", "cotizacion", "presupuesto", "informes", "detalles", "caracteristicas", "material",
            "materiales", "clabe", "banco", "oxxo", "spei", "paypal", "msi", "duda", "dudas", "pregunta", "preguntas", "consulta", "codigo",
            "codigos", "usuario", "sesion", "registro",
            // para quién, sin decir qué
            "mujer", "mujeres", "hombre", "hombres", "dama", "damas", "caballero", "caballeros", "senorita", "joven", "jovenes", "adolescente",
            "adulto", "adultos", "nene", "nena", "chamaco", "chamaca", "regalito", "regalitos", "detalle", "detallito", "sorpresa", "sorpresas",
            "cosita", "cositas",
            // verbos conjugados que llegan pegados al pedido («¿tienes cecy?», «me vendes…»)
            "tienes", "tienen", "tiene", "vendes", "venden", "vende", "manejas", "manejan", "maneja", "hay", "habra", "tendras", "tendran",
            "queda", "quedan", "llega", "llegan", "puedes", "pueden", "puede", "puedo", "sabes", "saben", "dices", "dicen", "mandas", "mandan",
            "haces", "hacen", "quieres", "quiere", "quisiera", "queria", "necesito", "ocupo", "busco", "buscaba", "andaba", "ando", "regalas",
            "regalan", "regala", "pasas", "pasan", "apartas", "apartan", "guardas", "guardan", "dejas", "dejan", "traes", "traen", "consigues",
            "consiguen"));
    /** ¿Esta palabra (ya normalizada) nunca es el nombre de un artículo? Ver {@link #NO_ES_NOMBRE_DE_ARTICULO}. */
    static boolean noEsNombreDeArticulo(String palabra) {
        return NO_ES_NOMBRE_DE_ARTICULO.contains(palabra);
    }

    /** «Quiero que me ayudes…», «necesito que me digas…»: pide que se haga algo, no un artículo. */
    private static final Pattern PIDE_UNA_ACCION = Pattern.compile("\\b(?:quiero|quisiera|queria|necesito|ocupo|me gustaria) que\\b");
    /** «¿Qué tal?», «¿cómo estás?»: saludo, no a qué se refiere (se quita antes de leer lo que pide). */
    private static final Pattern SALUDO_CON_QUE_O_COMO = Pattern.compile(
            "\\b(?:que tal|que onda|que hubo|quiubo|como (?:estas|esta|estan|te va|le va|les va|va|andas|anda|amaneciste|amanecio))\\b");
    /** Lo que sigue a «porque», «pero», «si», «o»… ya no es el nombre de lo que busca. */
    private static final java.util.Set<String> CORTA_LO_QUE_BUSCA = java.util.Set.of("porque", "pero", "aunque", "si", "o");
    /**
     * Si viene ANTES del nombre, el cliente se refiere a otra cosa: a algo que ya vio («quiero el que me mandaste», «quiero uno como ese»),
     * para quién o para cuándo es («quiero para el sábado…»). Ahí no hay una palabra clara que confirmar (sigue la IA). Después del
     * nombre, solo corta («quiero una cecy que sea rosa» → cecy).
     */
    private static final java.util.Set<String> SE_REFIERE_A_OTRA_COSA = java.util.Set.of("para", "que", "como", "cuando", "donde");
    /**
     * Infinitivo (con o sin «lo», «le»…), gerundio o pasado («mandaste», «dijiste»): «pagar», «darte», «regalarle», «preguntando». Es una
     * acción, no un artículo. (Un nombre que termina igual, como «collar», se queda sin la pregunta: sigue la IA, como antes. Con una sola
     * letra antes de «ar/er/ir» solo cuentan dar, ver, ser, oír e ir: «perlas» no es un verbo.)
     */
    private static final Pattern FORMA_DE_VERBO = Pattern.compile(
            "(?:[a-z]{2,}(?:ar|er|ir)|dar|ver|ser|oir|ir)(?:lo|la|los|las|le|les|me|te|se|nos)?|[a-z]+(?:ando|iendo)|[a-z]+(?:aste|iste|aron|ieron)");

    /**
     * Pidió algo («quiero cien cecy») y el nombre no está en la tienda: la palabra que el sistema le confirma con «¿Estás buscando *X*?», tal
     * como la escribió (con acentos, en minúsculas), sin la cantidad ni el relleno. Null si no hay UNA palabra clara (1 o 2 palabras de 3 letras
     * o más, que no sean del negocio, de para quién es, colores, tamaños ni un verbo): ahí sigue la IA como siempre.
     */
    public static String palabraPorConfirmar(String texto) {
        if (texto == null || texto.isBlank() || texto.length() > 120) {
            return null;
        }
        String n = normalizar(sinPrecios(texto));
        if (PIDE_UNA_ACCION.matcher(n).find()) {
            return null;
        }
        n = SALUDO_CON_QUE_O_COMO.matcher(n).replaceAll(" ").replaceAll("\\s+", " ").trim();
        String[] palabras = n.isEmpty() ? new String[0] : n.split(" ");
        if (palabras.length == 0 || palabras.length > 8) {
            return null;
        }
        List<String> quedan = new ArrayList<>();
        for (String w : palabras) {
            if (SE_REFIERE_A_OTRA_COSA.contains(w) || CORTA_LO_QUE_BUSCA.contains(w)) {
                if (!quedan.isEmpty()) {
                    break;
                }
                if (SE_REFIERE_A_OTRA_COSA.contains(w)) {
                    return null;   // «quiero el que me mandaste», «quiero para el sábado…»: antes del nombre dice a qué se refiere o para quién es
                }
                continue;
            }
            if (w.length() < 3 || !w.matches("[a-z]+") || SIN_VALOR.contains(w) || PALABRAS.containsKey(w) || SOLO_CALIFICA.contains(w)
                    || NO_ES_NOMBRE_DE_ARTICULO.contains(w) || INTERJECCIONES.contains(w) || esMuletillaORisa(w)) {
                continue;
            }
            if (FORMA_DE_VERBO.matcher(w).matches()) {
                return null;   // «quiero pagar», «quiero regalarle…»: pide hacer algo
            }
            if (!quedan.contains(w)) {
                quedan.add(w);
            }
        }
        if (quedan.isEmpty() || quedan.size() > 2) {
            return null;
        }
        List<String> comoLaEscribio = new ArrayList<>();
        for (String t : texto.toLowerCase(Locale.ROOT).split("[^\\p{L}]+")) {
            String llave = t.isEmpty() ? "" : sinAcentos(t);
            if (quedan.contains(llave) && comoLaEscribio.stream().noneMatch(v -> sinAcentos(v).equals(llave))) {
                comoLaEscribio.add(t);
            }
        }
        return String.join(" ", comoLaEscribio.size() == quedan.size() ? comoLaEscribio : quedan);
    }

    private static final Pattern ESTAS_BUSCANDO = Pattern.compile("(?iu)est[aá]s\\s+buscando\\s*\\*([^*\\n]{2,40})\\*");

    /**
     * Si lo ÚLTIMO que preguntó el bot (el sistema o la IA, regla D del prompt) fue «¿Estás buscando *X*?», la palabra X ya limpia (como
     * {@link #palabraPorConfirmar}); null si no. Solo con X entre asteriscos: «¿Estás buscando algo en especial?» no cuenta.
     */
    public static String loQueElBotPreguntaSiBusca(String textoDelBot) {
        if (textoDelBot == null || textoDelBot.isBlank()) {
            return null;
        }
        String pregunta = ultimaPregunta(textoDelBot);
        if (pregunta == null || !pregunta.startsWith("estas buscando ")) {
            return null;
        }
        Matcher m = ESTAS_BUSCANDO.matcher(limpiarInvisibles(textoDelBot));
        String ultimo = null;
        while (m.find()) {
            ultimo = m.group(1).trim();
        }
        return ultimo == null ? null : palabraPorConfirmar("quiero " + ultimo);
    }

    /**
     * ¿Lo último del bot fue «No tengo X, pero tengo otros artículos… ¿Quieres que te los muestre?» (o «De momento no encontré eso… ¿Quieres
     * que te muestre otra cosa?»)? Pide las dos partes: que no lo tiene y que ofrece OTROS artículos u otra cosa. «No tengo bolsas rojas, pero
     * tengo negras, ¿te las muestro?» NO cuenta (ahí la IA ofrece algo concreto y sigue ella).
     */
    public static boolean ofreceMostrarOtros(String textoDelBot) {
        String p = ultimaPregunta(textoDelBot);
        if (p == null || !(p.contains("te los muestre") || p.contains("te las muestre") || p.contains("que te muestre otra cosa"))) {
            return false;
        }
        String t = normalizar(textoDelBot);
        return (t.contains("no tengo") || t.contains("no encontre") || t.contains("no contamos"))
                && (t.contains("otros articulos") || t.contains("otros productos") || t.contains("otra cosa") || t.contains("otras cosas"));
    }

    private static final java.util.Set<String> SOLO_DE_AFIRMAR = java.util.Set.copyOf(List.of(
            "si", "sii", "sip", "simon", "claro", "correcto", "exacto", "exactamente", "justo", "mero", "ese", "esa", "eso", "mismo", "misma",
            "dale", "ok", "okay", "va", "vale", "asi", "es", "afirmativo", "perfecto", "aja", "ajam", "uhum", "por", "supuesto", "desde",
            "luego", "de", "acuerdo", "listo", "sale", "porfa", "favor", "gracias", "pues", "bueno", "orale", "andale", "busco", "buscando",
            "estoy", "lo", "la", "los", "las", "el", "quiero", "ahi", "que", "obvio", "porfavor", "plis"));

    /** «Sí», «sí, ese», «sí, eso busco», «claro que sí»: un sí SIN nombrar nada más (con más palabras, es otra petición). */
    public static boolean soloAfirma(String texto) {
        if (esAfirmacion(texto)) {
            return true;
        }
        if (!esConfirmacion(texto)) {
            return false;
        }
        for (String w : normalizar(texto).split(" ")) {
            if (!SOLO_DE_AFIRMAR.contains(w)) {
                return false;
            }
        }
        return true;
    }

    /**
     * F3 (2026-12-10): palabras que caben en un «pídeme ESO que me mostraste» sin nombrar ningún artículo: cortesías, pronombres y verbos de
     * querer, apartar, llevar o dar. Si el mensaje solo trae estas, lo que sobra NO es el nombre de un producto.
     */
    private static final java.util.Set<String> PALABRAS_DE_PEDIR_ESO = java.util.Set.of(
            "me", "gusta", "gustan", "gustaria", "encanta", "encantan", "late", "interesa", "la", "lo", "las", "los", "le", "podrias", "podria",
            "puedes", "puede", "pudieras", "pudiera", "quiero", "quisiera", "queria", "quiera", "llevo", "llevar", "llevaria", "aparta", "apartas",
            "apartar", "apartarla", "apartarlo", "apartame", "apartala", "apartalo", "aparto", "agrega", "agregas", "agregame", "agregala",
            "agregalo", "anota", "anotame", "anotala", "anotalo", "dame", "deme", "das", "da", "pasas", "pasame", "mandame", "mandas", "ponme",
            "pon", "regalas", "vendes", "compro", "comprar", "comprarla", "comprarlo", "necesito", "ocupo", "pido", "favor", "porfa", "porfavor",
            "gracias", "si", "ese", "esa", "este", "esta", "eso", "esto", "mero", "mera", "mismo", "misma", "pues", "ok", "okay", "ya", "ahorita",
            "tambien", "y", "entonces", "bueno", "claro", "por", "mejor", "de", "que", "va", "dale");
    /** De las de arriba, las que de verdad piden algo: sin al menos una, un «sí, pues» no es pedir ese artículo. */
    private static final java.util.Set<String> VERBOS_DE_PEDIR_ESO = java.util.Set.of(
            "gusta", "gustan", "gustaria", "encanta", "encantan", "late", "interesa", "quiero", "quisiera", "queria", "quiera", "llevo", "llevar",
            "llevaria", "aparta", "apartas", "apartar", "apartarla", "apartarlo", "apartame", "apartala", "apartalo", "aparto", "agrega", "agregas",
            "agregame", "agregala", "agregalo", "anota", "anotame", "anotala", "anotalo", "dame", "deme", "das", "pasas", "pasame", "mandame",
            "mandas", "ponme", "regalas", "vendes", "compro", "comprar", "comprarla", "comprarlo", "necesito", "ocupo", "pido");

    /**
     * F3 (2026-12-10, conversación del dueño en QA): «me gusta, me la podrías apartar», «me la apartas», «pásame esa», «lo quiero», «dame ese».
     * Pide quedarse con lo que YA se le mostró, sin nombrar nada ni decir cuántas (sin números). El sistema no debe buscar «gusta podrias»
     * como si fuera un producto: con una confirmación esperando es su «sí»; con una sola opción a la vista es esa; con varias se le pregunta cuál.
     */
    public static boolean pideEseArticulo(String texto) {
        if (texto == null || texto.isBlank() || texto.length() > 80) {
            return false;
        }
        String[] palabras = normalizar(texto).split(" ");
        boolean pide = false;
        for (String w : palabras) {
            if (w.isEmpty()) {
                continue;
            }
            if (!PALABRAS_DE_PEDIR_ESO.contains(w)) {
                return false;   // trae un nombre, un número, un «no»… no es solo «pídeme eso»
            }
            pide |= VERBOS_DE_PEDIR_ESO.contains(w);
        }
        return pide;
    }

    /** F6 (2026-12-10): «sí, muéstramelas», «enséñamelos», «quiero verlas» tras una lista: pide VER más, no es el nombre de un artículo. */
    private static final Pattern PIDE_VER_LA_LISTA = Pattern.compile(
            "(?:(?:si|ok|okay|va|dale|claro|sale|bueno|orale|andale|pues) )*"
                    + "(?:a ver|muestramelos|muestramelas|muestrame|muestralos|muestralas|ensename|ensenamelos|ensenamelas|quiero verlos|quiero verlas"
                    + "|me gustaria verlos|me gustaria verlas)(?: (?:por favor|porfa|plis|porfis|gracias))?");

    public static boolean pideVerLaLista(String texto) {
        return texto != null && PIDE_VER_LA_LISTA.matcher(normalizar(texto)).matches();
    }

    private static final Pattern MUESTRAMELOS = Pattern.compile(
            "(?:(?:si|ok|okay|va|dale|claro|sale|bueno|orale|andale|pues) )*"
                    + "(?:a ver|muestramelos|muestramelas|muestrame|muestralos|muestralas|ensename|ensenamelos|ensenamelas|mandamelos|mandamelas"
                    + "|mandame|pasamelos|pasamelas|quiero verlos|quiero verlas|si quiero|me gustaria verlos|me gustaria verlas|me gustaria)"
                    + "(?: (?:por favor|porfa|plis|porfis|gracias))?");

    /** Su «sí» a «¿Quieres que te los muestre?»: «sí», «va», «a ver», «muéstramelos», «enséñamelos», «sí, porfa». */
    public static boolean quiereQueSeLosMuestre(String texto) {
        if (texto == null) {
            return false;
        }
        return soloAfirma(texto) || MUESTRAMELOS.matcher(normalizar(texto)).matches();
    }

    private static final Pattern NO_ES_ESO = Pattern.compile(
            "(?:no+|nel|nop|nope|tampoco)(?: (?:es eso|es|eso no|eso|busco eso|era eso|otra cosa|es otra cosa|busco otra cosa|gracias|asi no"
                    + "|para nada))*");

    /** Su «no» a «¿Estás buscando *X*?» o a «¿Quieres que te los muestre?»: «no», «no es eso», «nel», «no gracias», «ninguno»… */
    public static boolean diceQueNo(String texto) {
        if (texto == null) {
            return false;
        }
        String n = normalizar(texto);
        return !n.isEmpty() && (esNegacion(texto) || noLoQuiere(texto) || NO_ES_ESO.matcher(n).matches());
    }

    /**
     * De una lista de opciones, las que nombra lo que escribió: todas sus palabras con valor están en el nombre de la opción («quiero ese
     * carro» → LANCHA CARROS y CARRO DE CONTROL). Pide al menos una palabra de 4 letras. Lista vacía si no nombra nada.
     */
    public static List<Integer> opcionesQueNombra(String texto, List<String> nombresDeLasOpciones) {
        List<Integer> r = new ArrayList<>();
        if (texto == null || nombresDeLasOpciones == null) {
            return r;
        }
        java.util.Set<String> dichas = palabrasConValor(texto);
        if (dichas.isEmpty() || dichas.stream().noneMatch(p -> p.length() >= 4)) {
            return r;
        }
        for (int i = 0; i < nombresDeLasOpciones.size(); i++) {
            java.util.Set<String> delNombre = palabrasConValor(nombresDeLasOpciones.get(i));
            if (!delNombre.isEmpty() && delNombre.containsAll(dichas)) {
                r.add(i);
            }
        }
        return r;
    }

    /**
     * Los códigos de barras de la ÚLTIMA lista que vio el cliente cuyos artículos nombra lo que escribió (mismo criterio que
     * {@link #codigoDeLoMostrado}: todo lo que dijo está en el nombre, o todo el nombre está en lo que dijo). Sin repetir, en el orden de la
     * lista. Sirve cuando {@link #codigoDeLoMostrado} no pudo decidir porque coinciden varios.
     */
    public static List<String> codigosQueNombra(String mensajeCliente, List<String> textosDelBot) {
        List<String> r = new ArrayList<>();
        if (mensajeCliente == null || textosDelBot == null) {
            return r;
        }
        java.util.Set<String> dichas = palabrasConValor(mensajeCliente);
        if (dichas.isEmpty() || dichas.stream().noneMatch(p -> p.length() >= 4)) {
            return r;
        }
        for (int t = textosDelBot.size() - 1; t >= 0; t--) {
            String texto = textosDelBot.get(t);
            if (texto == null || texto.isBlank()) {
                continue;
            }
            List<Mostrado> mostrados = articulosMostrados(List.of(texto));
            if (mostrados.isEmpty()) {
                continue;
            }
            for (Mostrado m : mostrados) {
                java.util.Set<String> delNombre = palabrasConValor(m.nombre());
                if (!delNombre.isEmpty() && (delNombre.containsAll(dichas) || dichas.containsAll(delNombre))
                        && r.stream().noneMatch(c -> c.equalsIgnoreCase(m.codigo()))) {
                    r.add(m.codigo());
                }
            }
            return r;   // solo la última lista que vio: dos listas viejas no se mezclan
        }
        return r;
    }

    private static final Pattern EL_SIGUIENTE = Pattern.compile(
            "(?:no )?(?:(?:quiero|dame|ensename|muestrame|mejor|y|entonces|pues) )*(?:el |la )?(?:otro|otra|siguiente|que sigue)(?: (?!cosas?$)[a-z]+)?");

    /**
     * «El otro», «el siguiente», «la otra», «otro carro», «no, el otro»: pide el que sigue (cuando se le enseñan de uno en uno). «Otra cosa»
     * no: eso es que no quiere ninguno ({@link #noEsNinguno}).
     */
    public static boolean pideElSiguiente(String texto) {
        if (texto == null || texto.chars().anyMatch(Character::isDigit)) {
            return false;
        }
        String n = normalizar(texto);
        return !n.isEmpty() && n.split(" ").length <= 5 && EL_SIGUIENTE.matcher(n).matches();
    }

    private static final java.util.Set<String> SENALA_LO_MOSTRADO = java.util.Set.of("ese", "esa", "este", "esta", "aquel", "aquella", "eso", "esto");

    /**
     * «Quiero ESE carro», «esa bolsa»: señala algo que ya se le enseñó, aunque la palabra también sea el nombre de una categoría. («Quiero
     * bolsas», sin «ese/esa», es la categoría: quiere ver más.)
     */
    public static boolean senalaLoMostrado(String texto) {
        if (texto == null) {
            return false;
        }
        for (String w : normalizar(texto).split(" ")) {
            if (SENALA_LO_MOSTRADO.contains(w)) {
                return true;
            }
        }
        return false;
    }

    /** «Ninguno», «ninguna de las dos», «no, gracias», «quiero otra cosa»: no quiere ninguno de los que se le enseñan de uno en uno. */
    public static boolean noEsNinguno(String texto) {
        if (texto == null) {
            return false;
        }
        return normalizar(texto).matches("(?:no )?(?:ninguno|ninguna)(?: (?:de los dos|de las dos|de los tres|de las tres|de esos|de esas|gracias))?"
                + "|no gracias|(?:no )?(?:(?:quiero|busco|es|era) )?(?:otra cosa|otras cosas)");
    }

    // ─────────────── Ronda 2 (R2-B, 2026-12-10): «quiero ese carro» con la lista de la IA a la vista ───────────────
    // QA: «quiero 1 carro de niño» → la IA lista Hot Wheels amarillo, Hot Wheels azul (mismo código) y Lancha carros → «quiero ese carro» → el
    // sistema escogía LANCHA CARROS directo: era el ÚNICO cuyo NOMBRE dice «carro» (codigoDeLoMostrado), y con su «no» ya no había siguiente.
    // La lista se le presentó COMO carros: «ese carro» es cualquiera de los tres, en el orden en que se le mostraron.

    /**
     * Ronda 2 (R2-B): un artículo de una lista que vio el cliente, en el orden en que se le mostró: nombre, código de barras y TODO lo que trae
     * en la lista (color, talla, descripción…). Con {@code detalle} se sabe cuál de las opciones de un código (dos colores con el mismo código)
     * es la de ese renglón.
     */
    public record EnLaLista(String nombre, String codigo, String detalle) {
    }

    /** Lo que se leyó de UN texto del bot: sus artículos en orden y lo que dice antes del primero («Aquí tienes las opciones de carros…»). */
    private record ListaLeida(List<EnLaLista> articulos, String encabezado) {
    }

    /** Renglones de detalle de un artículo en una lista («Precio: $60», «Color: Azul», «Descripción: …»): no son su nombre. */
    private static final Pattern RENGLON_DE_DETALLE = Pattern.compile(
            "(?:precio|precios|color|colores|talla|tallas|descripcion|marca|medida|medidas|tamano|material|contenido|categoria|disponible"
                    + "|disponibles|existencia|existencias|stock|pieza|piezas|http|https)\\b.*");

    /**
     * Ronda 2 (R2-B): los artículos de UNA respuesta del bot, en su orden, con el renglón completo de cada uno. Lee los mismos formatos que
     * {@link #articulosMostrados} (el nombre en el renglón del código o hasta 3 renglones arriba, sin tomar «Precio:», «Color:»… como nombre).
     * El detalle de cada uno va del renglón de su nombre hasta antes del siguiente artículo, o hasta el primer renglón en blanco después de su
     * código.
     */
    public static List<EnLaLista> articulosDeLaLista(String textoDelBot) {
        return leerLista(textoDelBot).articulos();
    }

    private static ListaLeida leerLista(String textoDelBot) {
        List<EnLaLista> r = new ArrayList<>();
        if (textoDelBot == null || textoDelBot.isBlank()) {
            return new ListaLeida(r, "");
        }
        String[] lineas = limpiarInvisibles(textoDelBot).split("\\n");
        List<int[]> renglones = new ArrayList<>();   // por artículo: {renglón del nombre, renglón del código}
        List<String[]> datos = new ArrayList<>();    // por artículo: {nombre, código}
        for (int i = 0; i < lineas.length; i++) {
            Matcher m = CODIGO_EN_RENGLON.matcher(lineas[i]);
            if (!m.find()) {
                continue;
            }
            String nombre = nombreAntesDelCodigo(lineas[i].substring(0, m.start()));
            int delNombre = i;
            for (int j = i - 1; nombre == null && j >= 0 && j >= i - 3; j--) {
                String arriba = lineas[j].trim();
                if (CODIGO_EN_RENGLON.matcher(arriba).find()) {
                    break;   // ya es el artículo de arriba
                }
                String sinVineta = sinAcentos(arriba).replaceAll("^[\\s\\p{So}\\p{Pd}\\u2022\\u00b7*>_]+", "");
                if (sinVineta.isEmpty() || RENGLON_DE_DETALLE.matcher(sinVineta).matches()) {
                    continue;
                }
                nombre = nombreAntesDelCodigo(arriba);
                delNombre = j;
            }
            if (nombre != null) {
                renglones.add(new int[]{delNombre, i});
                datos.add(new String[]{nombre, m.group(1)});
            }
        }
        for (int k = 0; k < renglones.size(); k++) {
            int desde = renglones.get(k)[0];
            int hasta = k + 1 < renglones.size() ? renglones.get(k + 1)[0] - 1 : lineas.length - 1;
            for (int j = renglones.get(k)[1] + 1; j <= hasta; j++) {
                if (lineas[j].trim().isEmpty()) {
                    hasta = j - 1;   // el renglón en blanco cierra lo de este artículo
                    break;
                }
            }
            StringBuilder detalle = new StringBuilder();
            for (int j = desde; j <= hasta; j++) {
                detalle.append(lineas[j].trim()).append('\n');
            }
            r.add(new EnLaLista(datos.get(k)[0], datos.get(k)[1], detalle.toString().trim()));
        }
        StringBuilder encabezado = new StringBuilder();
        for (int j = 0; !renglones.isEmpty() && j < renglones.get(0)[0]; j++) {
            encabezado.append(lineas[j]).append('\n');
        }
        return new ListaLeida(r, encabezado.toString().trim());
    }

    private static final Pattern RENGLON_NUMERADO = Pattern.compile(
            "(?iu)^\\s*(\\d{1,2})\\s*\\)\\s*(.+?)\\s+\u2014\\s+.*?c[o\u00f3]digo\\s*:\\s*([A-Za-z0-9#\\-]{3,25})\\s*$");

    /**
     * R2-B (ajuste 3): los renglones de una lista NUMERADA que armó el sistema («N) NOMBRE — $P — código: C»), en su orden: {@code detalle} = el
     * nombre tal cual. Lista vacía si no hay renglones o si los números no van seguidos desde 1 (entonces «el 2» no sería el índice 1).
     */
    public static List<EnLaLista> renglonesNumerados(String textoDelBot) {
        List<EnLaLista> r = new ArrayList<>();
        if (textoDelBot == null || textoDelBot.isBlank()) {
            return r;
        }
        for (String linea : limpiarInvisibles(textoDelBot).split("\\n")) {
            Matcher m = RENGLON_NUMERADO.matcher(linea);
            if (!m.matches()) {
                continue;
            }
            if (Integer.parseInt(m.group(1)) != r.size() + 1) {
                return new ArrayList<>();
            }
            String nombre = m.group(2).replace("*", "").trim();
            r.add(new EnLaLista(nombre, m.group(3), nombre));
        }
        return r;
    }

    /** «Ese/esa/este/esos…»: señala algo que ya se le enseñó. */
    private static final java.util.Set<String> DEMOSTRATIVOS = java.util.Set.of(
            "ese", "esa", "este", "esta", "eso", "esto", "esos", "esas", "estos", "estas", "aquel", "aquella", "aquellos", "aquellas");

    /** R2-B: ¿señala algo que ya vio («ese», «esa», «esos», «aquellas»…)? Sin eso no se busca a qué lista se refiere. */
    public static boolean senalaAlgoQueVio(String texto) {
        if (texto == null) {
            return false;
        }
        for (String w : normalizar(texto).split(" ")) {
            if (DEMOSTRATIVOS.contains(w)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Ronda 2 (R2-B): «quiero ese carro» y la ÚLTIMA lista con artículos que vio el cliente se le presentó COMO carros: él la pidió así justo
     * antes («quiero 1 carro de niño») o lo dice el texto de arriba de la lista («Aquí tienes las opciones de carros de niño»). Entonces «ese
     * carro» es cualquiera de esa lista (aunque el nombre de alguno no diga «carro»: «Hot Wheels») y se devuelven TODOS, en el orden en que se
     * le mostraron. Lista vacía (sigue lo de siempre) si:
     * <ul>
     *   <li>no señala lo que vio («ese/esa/este/esos…») o no nombra nada («quiero ese»: eso sigue como antes);</li>
     *   <li>nombra algo que distingue a uno («ese carro amarillo», «ese hot wheels»): eso lo decide el nombre, como antes;</li>
     *   <li>él había pedido otras cosas además («quiero 1 muñeca y 1 carro», «muñecas o carros»): no toda la lista es eso;</li>
     *   <li>la lista no se presentó como eso.</li>
     * </ul>
     *
     * @param mensajeCliente lo que escribió ahora
     * @param ultimaLista    el texto del bot con la última lista que vio (o null)
     * @param pedidoAntes    lo que él escribió justo antes de esa lista (o null)
     */
    public static List<EnLaLista> listaQueSenala(String mensajeCliente, String ultimaLista, String pedidoAntes) {
        if (mensajeCliente == null || ultimaLista == null || !senalaAlgoQueVio(mensajeCliente)) {
            return List.of();
        }
        // Lo que nombra, sin «quiero», la cantidad ni «ese/esa»: «quiero ese carro» → «carro».
        StringBuilder sb = new StringBuilder();
        for (String w : BusquedaDeArticulos.extraer(mensajeCliente).texto().split(" ")) {
            if (!w.isBlank() && !DEMOSTRATIVOS.contains(w)) {
                sb.append(sb.length() > 0 ? " " : "").append(w);
            }
        }
        String nombra = sb.toString();
        if (nombra.replace(" ", "").length() < 4) {
            return List.of();
        }
        ListaLeida lista = leerLista(ultimaLista);
        if (lista.articulos().isEmpty()) {
            return List.of();
        }
        String encabezado = BusquedaDeArticulos.normalizar(lista.encabezado());
        String pedido = pedidoAntes == null ? "" : BusquedaDeArticulos.extraer(pedidoAntes).texto();
        String anclaDelPedido = BusquedaDeArticulos.ancla(pedido);
        // Él la pidió así: lo que nombra ahora abarca TODO lo que pidió («carro» ⊇ «carro de niño», sin el «de niño») y no agrega nada que
        // no estuviera en lo que pidió o en lo que dijo el bot (un color, una marca: eso distingue a uno).
        boolean comoLoPidio = !anclaDelPedido.isBlank()
                && BusquedaDeArticulos.puntaje(anclaDelPedido, nombra) >= BusquedaDeArticulos.MINIMO
                && BusquedaDeArticulos.puntaje(nombra, (pedido + " " + encabezado).trim()) >= BusquedaDeArticulos.MINIMO;
        boolean pidioVariasCosas = pedidoAntes != null && (BusquedaDeArticulos.variosTerminos(pedidoAntes).size() >= 2
                || normalizar(pedidoAntes).matches(".*\\b[a-z]{3,} o [a-z]{3,}\\b.*"));
        boolean comoLaPresento = !encabezado.isBlank() && !pidioVariasCosas
                && BusquedaDeArticulos.puntaje(nombra, encabezado) >= BusquedaDeArticulos.MINIMO
                && !laNombraJuntoConOtraCosa(lista.encabezado(), nombra);
        return comoLoPidio || comoLaPresento ? lista.articulos() : List.of();
    }

    /**
     * R2-B: el texto de arriba de la lista nombra eso JUNTO con otra cosa («Tengo estas muñecas y carros», «carros, muñecas o peluches»): la
     * lista no es toda de eso. «Opciones de carros de niño y niña» sí es toda de carros (lo de junto no es otra cosa que se venda: es para
     * quién).
     */
    private static boolean laNombraJuntoConOtraCosa(String encabezado, String nombra) {
        String[] t = sinAcentos(encabezado).replace(",", " , ").replaceAll("[^a-z0-9, ]", " ").trim().split("\\s+");
        java.util.Set<String> juntan = java.util.Set.of("y", "e", "o", "u", ",");
        for (String palabra : nombra.split(" ")) {
            if (palabra.length() < 3) {
                continue;
            }
            for (int i = 0; i < t.length; i++) {
                if (t[i].length() < 3 || BusquedaDeArticulos.puntaje(palabra, t[i]) < 1.0) {
                    continue;
                }
                boolean antes = i >= 1 && juntan.contains(t[i - 1]) && i >= 2 && !BusquedaDeArticulos.ancla(t[i - 2]).isBlank()
                        && !",".equals(t[i - 2]);
                boolean despues = i + 1 < t.length && juntan.contains(t[i + 1]) && i + 2 < t.length && !BusquedaDeArticulos.ancla(t[i + 2]).isBlank()
                        && !",".equals(t[i + 2]);
                if (antes || despues) {
                    return true;
                }
            }
        }
        return false;
    }

    private static final Pattern NUMERO_EN_LA_LISTA = Pattern.compile(
            "(?:(?:si|no|ok|va|mejor|entonces|pues|y|oye|quiero|quisiera|dame|deme|me llevo|muestrame|ensename|ponme|mandame|prefiero) )*"
                    + "(?:(?:el|la) (?:(?:opcion|numero) )?(\\d{1,2}|uno|dos|tres|cuatro|cinco)"
                    + "|(?:la )?(?:opcion|numero) (\\d{1,2}|uno|dos|tres|cuatro|cinco)"
                    + "|(?:(?:el|la) )?(primero|primera|primer|segundo|segunda|tercero|tercera|tercer|cuarto|cuarta|quinto|quinta)"
                    + "(?: (?!(?:tampoco|nunca|jamas)\\b)[a-z]{3,})?)"
                    + "(?: (?:por favor|porfa|porfavor|plis|gracias))*");

    /**
     * Ronda 2 (R2-B): TODO el mensaje elige por su lugar en la lista: «el 2», «la 2», «opción 2», «número 3», «el segundo», «la segunda»,
     * «no, el tercero», «quiero el segundo carro». Devuelve ese número (desde 1); null si no. «2», «quiero 2», «dos» o «2 piezas» NO: con un
     * «¿Es este?» esperando, eso es la cantidad.
     */
    public static Integer numeroEnLaLista(String texto) {
        if (texto == null) {
            return null;
        }
        Matcher m = NUMERO_EN_LA_LISTA.matcher(normalizar(texto));
        if (!m.matches()) {
            return null;
        }
        String dicho = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
        if (dicho.chars().allMatch(Character::isDigit)) {
            return Integer.valueOf(dicho);
        }
        Integer ordinal = ORDINALES.get(dicho);
        if (ordinal != null) {
            return ordinal;
        }
        return switch (dicho) {
            case "uno" -> 1;
            case "dos" -> 2;
            case "tres", "tercer" -> 3;
            case "cuatro" -> 4;
            case "cinco" -> 5;
            default -> null;
        };
    }
}
