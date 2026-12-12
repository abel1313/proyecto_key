package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * R35 — La máquina de estados de la identidad (quién hace el pedido y quién lo recibe). Java puro, sin Spring: recibe la identidad
 * actual y lo que escribió el cliente, y devuelve qué hacer. Nunca adivina cómo partir un nombre: si escribió varias palabras, PREGUNTA.
 *
 * <pre>
 * MISMO_QUE_RECIBE ──sí──────────────────────────────┐
 *        └──no──▶ NOMBRE_DE_QUIEN_RECIBE ────────────┤
 *                                                    ▼
 *                                                 NOMBRE ──una palabra──▶ TIENE_SEGUNDO_NOMBRE ──sí──▶ SEGUNDO_NOMBRE ─┐
 *                                                    │                            └──no─────────────────────────────────┤
 *                                                    └──varias palabras──▶ NOMBRE_TRAE_APELLIDOS ──sí──▶ (COMPLETA)     │
 *                                                                                   └──no───────────────────────────────┤
 *                                                                                                                       ▼
 *                                                          QUIERE_APELLIDOS ──no──▶ (COMPLETA)
 *                                                                 └──sí──▶ APELLIDO_PATERNO ──▶ APELLIDO_MATERNO ──▶ (COMPLETA)
 * </pre>
 */
public final class PreguntasDeIdentidad {

    /** Tope de largo de cada dato (nombre, segundo nombre, cada apellido, nombre de quien recibe). */
    public static final int MAX_LARGO = 60;
    /** Mínimo de letras del nombre de quien pide y del de quien recibe (el mismo mínimo de {@link ValidadorDeSolicitud}). */
    public static final int MIN_LETRAS_NOMBRE = 2;

    private PreguntasDeIdentidad() {
    }

    /** Lo que resulta de una respuesta del cliente. */
    public sealed interface Resultado permits Preguntar, Completa, Soltar {
        IdentidadDelPedido identidad();
    }

    /** Se le manda {@code texto} (siempre termina con la pregunta del paso que sigue o del mismo paso). */
    public record Preguntar(IdentidadDelPedido identidad, String texto) implements Resultado {
    }

    /** Ya tiene todo: el servicio le confirma lo anotado y sigue con lo demás. */
    public record Completa(IdentidadDelPedido identidad) implements Resultado {
    }

    /** El cliente se fue a otra cosa (quitar, vaciar, cancelar, otro artículo, una persona…): la máquina queda en pausa y lo atiende el flujo normal. */
    public record Soltar(IdentidadDelPedido identidad) implements Resultado {
    }

    /** Arranca (o retoma) la máquina en el primer dato que falte. {@code actual} puede ser null. */
    public static Resultado empezar(IdentidadDelPedido actual, Instant ahora) {
        IdentidadDelPedido id = actual == null ? IdentidadDelPedido.nueva(ahora) : actual;
        PasoDeIdentidad paso = id.siguientePaso();
        if (paso == null) {
            return new Completa(id.enPausa(ahora));
        }
        boolean primera = id.mismoQueRecibe() == null;
        return new Preguntar(id.esperandoA(paso, ahora), (primera ? TextosDePedido.identidadEmpieza() : TextosDePedido.identidadRetoma())
                + pregunta(paso, id));
    }

    /** El cliente contestó mientras la máquina esperaba {@code id.esperando()}. */
    public static Resultado responder(IdentidadDelPedido id, String texto, Instant ahora) {
        PasoDeIdentidad paso = id.esperando();
        if (paso == null) {
            return empezar(id, ahora);
        }
        String t = texto == null ? "" : texto.trim();
        String n = normalizar(t);
        if (quiereCorregirElNombre(t)) {
            // «me equivoqué de nombre»: se empieza la identidad desde cero (nunca se edita a medias)
            return empezar(IdentidadDelPedido.nueva(ahora), ahora);
        }
        if (ContextoDeCampana.esSaludoPuro(t)) {
            // E05: «Hola» no es un nombre ni un intento fallido: se saluda y se repite la misma pregunta.
            return new Preguntar(id.esperandoA(paso, ahora), TextosDePedido.saludoYSeguimos() + pregunta(paso, id));
        }
        boolean esPasoSiNo = paso == PasoDeIdentidad.MISMO_QUE_RECIBE || paso == PasoDeIdentidad.NOMBRE_TRAE_APELLIDOS
                || paso == PasoDeIdentidad.TIENE_SEGUNDO_NOMBRE || paso == PasoDeIdentidad.QUIERE_APELLIDOS;
        if (esPasoSiNo && LecturaDeCompra.esMuletillaDeConfirmacion(t)) {
            // E05 (ronda 4): «ok», «va», «órale», «dale», «ajá», «mmm»… no contestan una pregunta de sí/no: se repite la misma, sin IA.
            return new Preguntar(id.esperandoA(paso, ahora), TextosDePedido.confirmaConSiONo() + pregunta(paso, id));
        }
        if (esOtraCosa(t, n)) {
            return new Soltar(id.enPausa(ahora));
        }
        if (esEspera(n)) {
            return new Preguntar(id.esperandoA(paso, ahora), TextosDePedido.identidadTeEspero() + pregunta(paso, id));
        }
        if (esPregunta(t, n)) {
            return new Preguntar(id.esperandoA(paso, ahora), TextosDePedido.identidadPreguntaFueraDeLugar() + pregunta(paso, id));
        }
        IdentidadDelPedido nueva = aplicar(id, paso, t, n, ahora);
        if (nueva == null) {
            // no se pudo usar la respuesta: se explica y se repite la MISMA pregunta
            boolean esSiNo = paso == PasoDeIdentidad.MISMO_QUE_RECIBE || paso == PasoDeIdentidad.NOMBRE_TRAE_APELLIDOS
                    || paso == PasoDeIdentidad.TIENE_SEGUNDO_NOMBRE || paso == PasoDeIdentidad.QUIERE_APELLIDOS;
            String porQue = esSiNo ? TextosDePedido.identidadNoEntendi()
                    : esSoloRelleno(t) ? TextosDePedido.identidadNoEsUnNombre() : porQueNoSirveElNombre(t, paso);
            return new Preguntar(id.esperandoA(paso, ahora), porQue + pregunta(paso, id));
        }
        PasoDeIdentidad siguiente = nueva.siguientePaso();
        if (siguiente == null) {
            return new Completa(nueva.enPausa(ahora));
        }
        return new Preguntar(nueva.esperandoA(siguiente, ahora), pregunta(siguiente, nueva));
    }

    /** La pregunta de cada paso (texto fijo en {@link TextosDePedido}). */
    public static String pregunta(PasoDeIdentidad paso, IdentidadDelPedido id) {
        return switch (paso) {
            case MISMO_QUE_RECIBE -> TextosDePedido.preguntaMismoQueRecibe();
            case NOMBRE_DE_QUIEN_RECIBE -> TextosDePedido.preguntaNombreDeQuienRecibe();
            case NOMBRE -> TextosDePedido.preguntaNombre(Boolean.FALSE.equals(id.mismoQueRecibe()));
            case NOMBRE_TRAE_APELLIDOS -> TextosDePedido.preguntaNombreTraeApellidos(id.nombre());
            case TIENE_SEGUNDO_NOMBRE -> TextosDePedido.preguntaTieneSegundoNombre(id.nombre());
            case SEGUNDO_NOMBRE -> TextosDePedido.preguntaSegundoNombre();
            case QUIERE_APELLIDOS -> TextosDePedido.preguntaQuiereApellidos();
            case APELLIDO_PATERNO -> TextosDePedido.preguntaApellidoPaterno();
            case APELLIDO_MATERNO -> TextosDePedido.preguntaApellidoMaterno();
        };
    }

    /** Aplica la respuesta al paso; null si no se pudo usar (se repite la pregunta). */
    private static IdentidadDelPedido aplicar(IdentidadDelPedido id, PasoDeIdentidad paso, String t, String n, Instant ahora) {
        switch (paso) {
            case MISMO_QUE_RECIBE: {
                if (esOtraPersona(n) || esNo(n)) {
                    // «no, lo recibe Ana López»: si ya trae el nombre se toma; si no, se pregunta enseguida
                    String nombre = nombreValido(sinPrefijos(t), MIN_LETRAS_NOMBRE);
                    return id.conMismoQueRecibe(false, nombre, ahora);
                }
                if (esSi(n) || esYoMismo(n)) {
                    return id.conMismoQueRecibe(true, null, ahora);
                }
                return null;
            }
            case NOMBRE_DE_QUIEN_RECIBE: {
                String nombre = nombreValido(sinPrefijos(t), MIN_LETRAS_NOMBRE);
                return nombre == null ? null : id.conRecibe(nombre, ahora);
            }
            case NOMBRE: {
                String nombre = nombreValido(sinPrefijos(t), MIN_LETRAS_NOMBRE);
                return nombre == null ? null : id.conNombre(nombre, ahora);
            }
            case NOMBRE_TRAE_APELLIDOS: {
                if (esSi(n)) {
                    return id.conNombreTraeApellidos(true, ahora);
                }
                if (esNo(n)) {
                    return id.conNombreTraeApellidos(false, ahora);
                }
                return null;
            }
            case TIENE_SEGUNDO_NOMBRE: {
                if (esNo(n) || NO_TENGO.matcher(n).matches()) {
                    return id.conSegundoNombre(false, null, ahora);
                }
                if (esSi(n)) {
                    // «sí, Tiburcio» / «sí, es Tiburcio»: si ya lo trae se toma; si no, se pregunta cuál
                    String dicho = nombreValido(sinPrefijos(sinSi(t)), 1);
                    return id.conSegundoNombre(true, dicho, ahora);
                }
                // lo escribió directo («Tiburcio»)
                String directo = nombreValido(sinPrefijos(t), 1);
                return directo == null ? null : id.conSegundoNombre(true, directo, ahora);
            }
            case SEGUNDO_NOMBRE: {
                if (esNo(n) || NO_TENGO.matcher(n).matches()) {
                    return id.conSegundoNombre(false, null, ahora);
                }
                String s = nombreValido(sinPrefijos(t), 1);
                return s == null ? null : id.conSegundoNombre(true, s, ahora);
            }
            case QUIERE_APELLIDOS: {
                if (esNo(n)) {
                    return id.conApellidos(false, "", "", ahora);
                }
                if (esSi(n)) {
                    String dicho = nombreValido(sinPrefijos(sinSi(t)), 1);
                    // «sí, Pérez» (UNA palabra) = paterno; con varias no se adivina cuál es cuál: se pregunta el paterno
                    return id.conApellidos(true, dicho != null && !IdentidadDelPedido.variasPalabras(dicho) ? dicho : null, null, ahora);
                }
                String directo = nombreValido(sinPrefijos(t), 1);
                if (directo != null && !IdentidadDelPedido.variasPalabras(directo)) {
                    return id.conApellidos(true, directo, null, ahora);
                }
                if (directo != null) {
                    return id.conApellidos(true, null, null, ahora);   // escribió dos o más palabras: se pregunta el paterno por separado
                }
                return null;
            }
            case APELLIDO_PATERNO: {
                if (esNo(n) || NO_TENGO.matcher(n).matches()) {
                    return id.conApellidos(true, "", id.apellidoMaterno(), ahora);
                }
                String a = nombreValido(sinPrefijos(t), 1);
                return a == null ? null : id.conApellidos(true, a, id.apellidoMaterno(), ahora);
            }
            case APELLIDO_MATERNO: {
                if (esNo(n) || NO_TENGO.matcher(n).matches()) {
                    return id.conApellidos(true, id.apellidoPaterno(), "", ahora);
                }
                String a = nombreValido(sinPrefijos(t), 1);
                return a == null ? null : id.conApellidos(true, id.apellidoPaterno(), a, ahora);
            }
            default:
                return null;
        }
    }

    // ---- lectura de la respuesta --------------------------------------------------------------------------------------

    /** Solo letras (con acentos), espacios, guion y apóstrofo; al menos una letra. */
    private static final Pattern NOMBRE = Pattern.compile("^[\\p{L}\\p{M}]+(?:[ '’\\-][\\p{L}\\p{M}]+)*$");

    /** Palabras que no son parte de un nombre: si vienen, el cliente está diciendo otra cosa («quiero ver la foto», «gracias»…). */
    private static final Set<String> NO_SON_NOMBRE = Set.of(
            "quiero", "quisiera", "foto", "fotos", "imagen", "precio", "precios", "cuesta", "cuanto", "cuantos", "gracias", "hola",
            "buenas", "buenos", "pedido", "pedidos", "envio", "envios", "entrega", "entregan", "pago", "pagar", "tarjeta",
            "transferencia", "articulo", "articulos", "producto", "productos", "carrito", "ver", "mandame", "manda", "dime",
            "puedes", "tienen", "tienes", "hay", "cuando", "donde", "como", "porque", "para", "este", "esta", "eso", "esa", "ese",
            "ok", "okay", "sale", "bueno", "favor", "tambien", "mas", "ya", "nada", "todo", "espera", "momento", "perdon", "oye",
            "mi", "mis", "tu", "tus", "su", "sus", "mama", "papa", "esposa", "esposo", "hermana", "hermano", "hija", "hijo",
            "amiga", "amigo", "novia", "novio", "tia", "tio", "abuela", "abuelo", "prima", "primo", "jefe", "jefa", "nombre",
            "apellido", "apellidos", "llamo", "llama", "recibe", "recibo", "si", "no", "claro", "otra", "otro", "persona",
            "yo", "el", "ella", "lo", "le", "que", "con", "sin", "por", "es", "soy", "son", "tengo", "tiene");
    /**
     * O4a (2026-12-08): respuestas de relleno («órale», «va», «dale», «ok», «sí», «listo», «ajá», «simón»…). Si TODA la respuesta son
     * estas palabras, no es un nombre: se rechaza y se vuelve a pedir con {@link TextosDePedido#identidadNoEsUnNombre()}. Solo cuenta
     * cuando vienen solas: «Simón Pérez» sí se acepta.
     */
    private static final Set<String> RELLENO = Set.of(
            "orale", "ora", "va", "vaa", "vale", "dale", "ok", "okay", "oki", "okey", "si", "sii", "sip", "simon", "no", "nop", "nel",
            "claro", "gracias", "grax", "listo", "lista", "aja", "ajam", "sale", "bueno", "perfecto", "ya", "pues", "que", "cool",
            "de", "acuerdo", "esta", "bien", "muy", "mil");

    /** True si lo que escribió son solo palabras de relleno («órale», «va», «ok gracias», «¡Sí!»): no es un nombre. */
    public static boolean esSoloRelleno(String texto) {
        if (texto == null) {
            return false;
        }
        String n = normalizar(texto);
        if (n.isEmpty()) {
            return false;
        }
        for (String p : n.split(" ")) {
            if (!RELLENO.contains(p)) {
                return false;
            }
        }
        return true;
    }

    /**
     * O4c (2026-12-08): por qué no se pudo anotar un nombre/apellido, para no decir «sin números ni símbolos» cuando el problema
     * es otro. Con números o símbolos → {@link TextosDePedido#identidadNombreConSimbolos()}; solo letras pero menos de
     * {@link #MIN_LETRAS_NOMBRE} → {@link TextosDePedido#identidadNombreMuyCorto()}; parece una frase o una duda («pues sí pero no
     * sé», más de 3 palabras) → {@link TextosDePedido#identidadPareceFrase(PasoDeIdentidad)} (E05 turno 8); cualquier otra razón
     * (palabras que no son de un nombre, demasiado largo) → el texto general {@link TextosDePedido#identidadNombreInvalido()}.
     */
    static String porQueNoSirveElNombre(String t, PasoDeIdentidad paso) {
        String s = t == null ? "" : limpiarAdornos(sinPrefijos(t)).replaceAll("\\s+", " ").trim();
        if (!s.isEmpty() && !NOMBRE.matcher(s).matches()) {
            return TextosDePedido.identidadNombreConSimbolos();
        }
        long letras = s.codePoints().filter(Character::isLetter).count();
        if (letras < MIN_LETRAS_NOMBRE) {
            return TextosDePedido.identidadNombreMuyCorto();
        }
        if (pareceFrase(s)) {
            return TextosDePedido.identidadPareceFrase(paso);
        }
        return TextosDePedido.identidadNombreInvalido();
    }

    /** Muletillas de duda o de frase: si vienen en una respuesta que no sirvió como nombre, el cliente escribió una frase, no un nombre. */
    private static final Pattern DUDA = Pattern.compile(
            "\\b(no se|no lo se|ni idea|pues|pero|no tengo|creo|creo que|tal vez|quizas|quiza|a lo mejor|igual|osea|o sea|mmm+|este|nose|"
                    + "no recuerdo|no me acuerdo|la verdad)\\b");

    /** E05 turno 8: la respuesta (ya rechazada como nombre) es una frase o una duda: más de 3 palabras o trae una muletilla. */
    static boolean pareceFrase(String s) {
        String n = normalizar(s == null ? "" : s);
        if (n.isEmpty()) {
            return false;
        }
        return n.split(" ").length > 3 || DUDA.matcher(n).find();
    }

    /** Partículas que sí pueden ir dentro de un nombre o apellido («De la Cruz», «Del Valle», «San Juan», «María y José»). */
    private static final Set<String> PARTICULAS = Set.of("de", "del", "la", "las", "los", "y", "san", "santa", "da", "di", "van", "von", "mc");

    private static final Pattern PREFIJOS = Pattern.compile(
            "^(?iu)(mi nombre es|me llamo|soy|su nombre es|se llama|lo recibe|la recibe|los recibe|las recibe|lo va a recibir|"
                    + "la va a recibir|recibe|el nombre es|es)\\s+");
    private static final Pattern NO_INICIAL = Pattern.compile("^(?iu)(no|nop|nel)\\b[\\s,.;:!]*");
    private static final Pattern SI_INICIAL = Pattern.compile("^(?iu)(s[ií]|sip|claro|ok|okay|va|dale)\\b[\\s,.;:!]*");
    private static final Pattern NO_TENGO = Pattern.compile("(no tengo|no tengo segundo nombre|no tengo apellido|ninguno|ninguna|no aplica|sin apellido|sin segundo nombre)");
    private static final Pattern OTRA_PERSONA = Pattern.compile(
            "(otra persona|alguien mas|alguien mas lo recibe|no soy yo|lo recibe|la recibe|lo reciba|la reciba|lo va a recibir|la va a recibir|lo recibira|la recibira)");
    private static final Pattern YO_MISMO = Pattern.compile(
            "(yo|soy yo|yo mismo|yo misma|yo lo recibo|yo la recibo|lo recibo yo|la recibo yo|yo lo recojo|yo la recojo|si soy yo|si yo|si yo mismo|si yo misma|"
                    + "si lo recibo yo|si yo lo recibo)");
    /** El cliente se va claramente a otra cosa: se suelta la máquina y lo atiende el flujo normal (sistema o IA). */
    private static final Pattern OTRA_COSA = Pattern.compile(
            "\\b(quita|quitar|quitale|quitame|quitalo|quitala|elimina|eliminar|borra|borrar|borralo|vacia|vaciar|vacialo|cancela|cancelar|cancelalo|"
                    + "cancelala|ya no quiero|empezar de nuevo|empezamos de nuevo|agrega|agregar|agregame|tambien quiero|cambiar|cambia|"
                    + "una persona|asesor|asesora|humano|alguien real|hablar con)\\b");
    private static final Pattern ESPERA = Pattern.compile(
            "(espera|esperame|espere|un momento|un momentito|un segundo|dame un momento|deme un momento|ahorita te digo|ahorita le digo|ahorita|luego te digo|"
                    + "despues te digo|dejame ver|dejame preguntar)");
    private static final Pattern EMPIEZA_PREGUNTANDO = Pattern.compile(
            "^(que|como|cuando|donde|por que|para que|cuanto|cuanta|cuantos|cuantas|cuales|puedo|se puede|hay)\\b.*");
    private static final Pattern MUCHOS_DIGITOS = Pattern.compile("\\d{4,}");

    private static final Pattern CORREGIR = Pattern.compile(
            "(me equivoque|me confundi|corrige|corregir|corrijo|cambia|cambiar|esta mal|estan mal|no es asi|mal escrito).*"
                    + "(nombre|apellido|quien recibe|quien lo recibe|quien la recibe)"
                    + "|(nombre|apellido).*(esta mal|estan mal|mal escrito|no es asi)");

    /** «Me equivoqué en el nombre», «cambia quien lo recibe»: quiere corregir su identidad (se le pregunta todo de nuevo). */
    public static boolean quiereCorregirElNombre(String texto) {
        return texto != null && CORREGIR.matcher(normalizar(texto)).find();
    }

    static boolean esOtraCosa(String t, String n) {
        // «quiero que lo reciba mi hermana» habla de la identidad: no es «quiero otro artículo»
        return OTRA_COSA.matcher(n).find() || (MUCHOS_DIGITOS.matcher(t).find() && Telefonos.diezDigitos(t) == null)
                || (LecturaDeCompra.quiereComprar(t) && !n.contains("recib") && !n.contains("nombre") && !n.contains("apellido"));
    }

    static boolean esEspera(String n) {
        return ESPERA.matcher(n).matches();
    }

    static boolean esPregunta(String t, String n) {
        return t.indexOf('?') >= 0 || t.indexOf('¿') >= 0 || EMPIEZA_PREGUNTANDO.matcher(n).matches();
    }

    static boolean esSi(String n) {
        return !n.isEmpty() && !esNo(n) && (LecturaDeCompra.esConfirmacion(n) || SI_INICIAL.matcher(n).find());
    }

    static boolean esNo(String n) {
        return NO_INICIAL.matcher(n).find() || n.equals("negativo") || n.equals("nope");
    }

    private static boolean esOtraPersona(String n) {
        return OTRA_PERSONA.matcher(n).find();
    }

    private static boolean esYoMismo(String n) {
        return YO_MISMO.matcher(n).matches();
    }

    private static String sinSi(String t) {
        return SI_INICIAL.matcher(t.trim()).replaceFirst("").trim();
    }

    /** Quita «no,», «me llamo», «se llama», «lo recibe»… del principio para quedarse solo con el nombre. */
    static String sinPrefijos(String t) {
        String s = limpiarAdornos(t);
        s = NO_INICIAL.matcher(s).replaceFirst("").trim();
        for (int i = 0; i < 3; i++) {
            String antes = s;
            s = PREFIJOS.matcher(s).replaceFirst("").trim();
            if (s.equals(antes)) {
                break;
            }
        }
        return s;
    }

    /**
     * El nombre listo para guardar, o null si no vale: solo letras (con acentos), espacios, guion y apóstrofo; de 1 a 60 caracteres;
     * al menos {@code minLetras} letras; sin palabras que no son de un nombre; máximo 6 palabras. Las palabras escritas todo en
     * minúsculas se guardan con mayúscula inicial («abel» → «Abel»).
     */
    public static String nombreValido(String t, int minLetras) {
        if (t == null) {
            return null;
        }
        String s = limpiarAdornos(t).replaceAll("\\s+", " ").trim();
        if (s.isEmpty() || s.length() > MAX_LARGO || !NOMBRE.matcher(s).matches() || esSoloRelleno(s)) {
            return null;
        }
        long letras = s.codePoints().filter(Character::isLetter).count();
        String[] palabras = s.split(" ");
        if (letras < minLetras || palabras.length > 6) {
            return null;
        }
        boolean algunaQueNoEsParticula = false;
        for (String p : palabras) {
            String k = normalizar(p);
            if (NO_SON_NOMBRE.contains(k)) {
                return null;
            }
            algunaQueNoEsParticula |= !PARTICULAS.contains(k);
        }
        if (!algunaQueNoEsParticula) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String p : palabras) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            boolean todoMinusculas = p.equals(p.toLowerCase(Locale.ROOT));
            sb.append(todoMinusculas && !PARTICULAS.contains(normalizar(p)) ? Character.toUpperCase(p.charAt(0)) + p.substring(1) : p);
        }
        return sb.toString();
    }

    /** Quita emojis y la puntuación del final («Abel 😊», «Abel.»). */
    private static String limpiarAdornos(String t) {
        String s = Normalizer.normalize(t, Normalizer.Form.NFC)
                .replaceAll("[\\p{So}\\p{Sk}\\p{Cs}\\x{FE0F}\\x{200B}-\\x{200D}\\x{2060}\\x{FEFF}]", "")
                .replace(' ', ' ').trim();
        return s.replaceAll("^[\\s.,;:!¡]+|[\\s.,;:!¡]+$", "").trim();
    }

    static String normalizar(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replaceAll("[^a-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
    }

    // ---- candado sobre lo que redacta la IA ---------------------------------------------------------------------------

    private static final Pattern PREGUNTA_DE_IDENTIDAD = Pattern.compile(
            "(tu nombre|su nombre|como te llamas|como se llama|a nombre de|nombre completo|segundo nombre|apellido|quien recib|quien lo recib|"
                    + "quien la recib|lo recibes tu|la recibes tu|lo recibe otra persona|la recibe otra persona|recibe otra persona)");

    /**
     * R35: la identidad la pide el SISTEMA. Si la IA, aun así, pregunta por un nombre, apellidos o quién recibe, esa oración se quita
     * (solo las que llevan «?»). Devuelve el texto sin esas preguntas (puede quedar vacío).
     */
    public static String sinPreguntasDeIdentidad(String texto) {
        if (texto == null || texto.isBlank()) {
            return texto;
        }
        StringBuilder sb = new StringBuilder();
        for (String linea : texto.split("\n", -1)) {
            StringBuilder l = new StringBuilder();
            for (String oracion : linea.split("(?<=[.!?])\\s+")) {
                boolean esPreguntaDeIdentidad = oracion.indexOf('?') >= 0 && PREGUNTA_DE_IDENTIDAD.matcher(normalizar(oracion)).find();
                if (!esPreguntaDeIdentidad) {
                    if (l.length() > 0) {
                        l.append(' ');
                    }
                    l.append(oracion);
                }
            }
            sb.append(l).append('\n');
        }
        return sb.toString().replaceAll("\\n{3,}", "\n\n").trim();
    }
}
