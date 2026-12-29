package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lo que un cliente escribe con una lista del sistema a la vista y no es elegir de ella. Java puro: sin Spring ni base.
 * <ul>
 *   <li>R64: «mándame la foto de la 3», «fotos de la 1 y la 4»: qué lugares de la lista pide en foto.</li>
 *   <li>R65: «¿cuántas hay de la 1?», «¿cuántas piezas tienes del great jeans talla 9?», «¿alcanza para 6?»: pregunta existencias.</li>
 *   <li>R66: «termos», «quiero ver termos», «mejor termos», «otra cosa»: pide ver algo distinto a lo de la lista.</li>
 * </ul>
 * Solo LEE lo que dijo; qué artículo es y cuántas hay lo dice siempre el sistema con el catálogo real.
 */
public final class LecturaConListaALaVista {

    private static final Map<String, Integer> LUGARES = Map.ofEntries(
            Map.entry("primera", 1), Map.entry("primero", 1), Map.entry("primer", 1), Map.entry("uno", 1), Map.entry("segunda", 2),
            Map.entry("segundo", 2), Map.entry("dos", 2), Map.entry("tercera", 3), Map.entry("tercero", 3), Map.entry("tercer", 3),
            Map.entry("tres", 3), Map.entry("cuarta", 4), Map.entry("cuarto", 4), Map.entry("cuatro", 4), Map.entry("quinta", 5),
            Map.entry("quinto", 5), Map.entry("cinco", 5));
    private static final String LUGAR = "\\d{1,2}|primera|primero|segunda|segundo|tercera|tercero|cuarta|cuarto|quinta|quinto";

    private LecturaConListaALaVista() {
    }

    private static Integer lugar(String dicho) {
        return dicho.chars().allMatch(Character::isDigit) ? Integer.valueOf(dicho) : LUGARES.get(dicho);
    }

    // ─────────────── R64: la foto por su número ───────────────

    private static final Set<String> RELLENO_DE_FOTO = Set.of(
            "foto", "fotos", "fotografia", "fotografias", "imagen", "imagenes", "me", "manda", "mandas", "mandame", "mandarias", "mande", "pasa", "pasas",
            "pasame", "ensenas", "ensename", "muestras", "muestrame", "das", "dame", "envia", "envias", "enviame", "puedes", "podrias", "quiero",
            "quisiera", "ver", "la", "el", "las", "los", "una", "un", "unas", "de", "del", "y", "e", "o", "opcion", "opciones", "numero", "numeros",
            "num", "no", "articulo", "producto", "por", "favor", "porfa", "porfavor", "plis", "gracias", "hola", "oye", "si", "claro", "ok", "va",
            "bueno", "tambien", "pues", "entonces", "primero", "a", "tienes", "hay", "como", "es", "se", "ve", "ven", "que", "esta", "este");
    private static final Pattern CUANTAS_FOTOS = Pattern.compile("\\b(\\d{1,2}|dos|tres|cuatro|cinco) (?=(fotos|fotografias|imagenes)\\b)");
    private static final Pattern EL_PRIMERO = Pattern.compile("\\b(del|de el|el) primero\\b");
    /** Tantas fotos de un jalón como mucho. */
    public static final int MAXIMO_DE_FOTOS = 3;

    /**
     * «La foto de la 3», «foto 1», «¿me mandas la foto del 2?», «fotos de la 1 y la 4», «la foto de la segunda»: los lugares de la lista (desde
     * 1, sin repetir). Vacía si dice algo más que números («foto del great jeans talla 9», «foto del termo de 750 ml»): ahí nombra un artículo.
     */
    public static List<Integer> lugaresParaLaFoto(String texto) {
        List<Integer> r = new ArrayList<>();
        String t = CUANTAS_FOTOS.matcher(BusquedaDeArticulos.normalizar(texto)).replaceAll("");
        t = EL_PRIMERO.matcher(t).replaceAll("$1 1");   // «primero» suelto es relleno («primero mándame la foto»)
        for (String w : t.split(" ")) {
            if (w.isEmpty() || RELLENO_DE_FOTO.contains(w)) {
                continue;
            }
            Integer n = w.matches("\\d{1,2}") || LUGARES.containsKey(w) ? lugar(w) : null;
            if (n == null) {
                return List.of();
            }
            if (!r.contains(n)) {
                r.add(n);
            }
        }
        return r;
    }

    // ─────────────── R65: cuántas hay ───────────────

    /**
     * Lo que preguntó de las existencias: {@code paraCuantas} piezas que necesita («¿alcanza para 6?»; null si solo pregunta cuántas hay),
     * {@code lugar} en la lista («de la 1»; null si no lo dijo) y {@code nombre} de lo que nombró (vacío si no nombró nada).
     */
    public record PreguntaDeExistencias(Integer paraCuantas, Integer lugar, String nombre) {

        /** «¿Cuántas hay?», «¿alcanza para 6?»: no dice de cuál. */
        public boolean sinDecirCual() {
            return lugar == null && nombre.isBlank();
        }
    }

    private static final Pattern CUANTAS_HAY = Pattern.compile(
            "\\b(cuantas|cuantos)\\b.*\\b(tienes|tienen|hay|queda|quedan|tendras|tendran|manejas|manejan|disponibles?|existencias?|me puedes dar|puedo llevar)\\b"
                    + "|\\b(hay|tienes|tienen|cuanta|que|tendras) (?:\\w+ )?(existencias?|disponibilidad)\\b|^(existencias?|disponibilidad)\\b");
    /** «¿Cuántos modelos tienes?», «¿cuántos días me lo guardan?», «¿cuántos boletos llevo?»: cuenta otra cosa, no las piezas de un artículo. */
    private static final Pattern CUENTA_OTRA_COSA = Pattern.compile(
            "\\bcuant[oa]s (?:\\w+ )?(modelos?|colores|tallas?|opciones|estilos?|tipos?|articulos?|productos?|cosas|marcas?|anos?|dias?|meses|semanas?|horas?|minutos"
                    + "|veces|lugares|puntos|tiendas?|sucursales|pagos?|abonos?|personas?|clientes?|boletos?|sellos?|fotos?|pedidos?|compras?|envios?|pesos)\\b"
                    + "|\\b(campana|meta|premio|rifa|carrito|mi pedido|mi apartado|llevo|pesos|dinero|abono)\\b");
    private static final String CANTIDAD = "(\\d{1,3}|una docena|media docena|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|once|doce|quince|veinte)";
    private static final Pattern PARA_CUANTAS = Pattern.compile(
            "\\b(?:alcanza|alcanzan|alcanzaria|alcanzarian|alcanzara|alcanzaran)\\b(?:.*?\\bpara)? (?:las |los |unas |unos |mis )?" + CANTIDAD + "\\b"
                    + "|\\b(?:completas|completan|completarias|completarian|ajustas|ajustan) (?:las |los |unas |unos |con )?" + CANTIDAD + "\\b"
                    + "|\\b(?:tienes|tienen|hay|tendras|tendran|habra)(?: suficientes?)?(?: piezas)? para (?:las |los |unas |unos )?" + CANTIDAD + "\\b(?! (?:anos?|meses))");
    private static final Pattern NO_SON_PIEZAS = Pattern.compile("\\b\\d{1,3} (anos?|meses|dias|pesos|mxn|ml|litros?|cm)\\b");
    private static final Pattern EN_LA_LISTA = Pattern.compile("\\b(?:de la|del|de el|la|el|opcion|la opcion) (" + LUGAR + ")\\b");
    private static final Set<String> NO_ES_DEL_NOMBRE = Set.of(
            "cuanta", "queda", "quedan", "quedaran", "existencia", "existencias", "disponible", "disponibles", "disponibilidad", "puedo", "dar", "pza", "pzas",
            "total", "tienda", "stock", "alcanza", "alcanzan", "alcanzaria", "alcanzarian", "alcanzara", "completas", "completan", "completarias",
            "ajustas", "ajustan", "suficiente", "suficientes", "dime", "oye", "opcion", "sabes", "saber", "quisiera", "me", "te", "les", "le", "todavia",
            "aun", "hoy", "entonces", "favor", "son", "mas", "ahi", "ellas", "ellos", "ella", "esas", "esos", "estas", "estos", "eso", "esto", "media",
            "habra", "ver", "mismo", "misma", "modelo", "exactamente", "aprox", "aproximadamente", "mis");

    /** ¿Pregunta cuántas piezas hay, o si alcanza para las que necesita? Vacío si no, o si pregunta de dinero, la campaña o su pedido. */
    public static Optional<PreguntaDeExistencias> preguntaExistencias(String texto) {
        String t = BusquedaDeArticulos.normalizar(texto);
        if (t.isEmpty() || t.split(" ").length > 14 || LecturaDeCompra.mencionaUnPrecio(texto) || CUENTA_OTRA_COSA.matcher(t).find()
                || NO_SON_PIEZAS.matcher(t).find()) {
            return Optional.empty();
        }
        Integer paraCuantas = null;
        String resto = t;
        Matcher alcanza = PARA_CUANTAS.matcher(t);
        if (alcanza.find()) {
            int grupo = alcanza.group(1) != null ? 1 : alcanza.group(2) != null ? 2 : 3;
            paraCuantas = cantidad(alcanza.group(grupo));
            resto = t.substring(0, alcanza.start(grupo)) + t.substring(alcanza.end(grupo));
        }
        if (paraCuantas == null && !CUANTAS_HAY.matcher(t).find()) {
            return Optional.empty();
        }
        Integer lugar = null;
        Matcher enLista = EN_LA_LISTA.matcher(resto);
        if (enLista.find()) {
            lugar = lugar(enLista.group(1));
            resto = resto.substring(0, enLista.start()) + " " + resto.substring(enLista.end());
        }
        StringBuilder nombre = new StringBuilder();
        for (String w : BusquedaDeArticulos.extraer(resto).texto().split(" ")) {
            if (!w.isEmpty() && !NO_ES_DEL_NOMBRE.contains(w)) {
                nombre.append(nombre.length() == 0 ? "" : " ").append(w);
            }
        }
        return Optional.of(new PreguntaDeExistencias(paraCuantas, lugar, nombre.toString()));
    }

    private static Integer cantidad(String dicha) {
        int n = switch (dicha) {
            case "una docena", "doce" -> 12;
            case "media docena", "seis" -> 6;
            case "dos" -> 2;
            case "tres" -> 3;
            case "cuatro" -> 4;
            case "cinco" -> 5;
            case "siete" -> 7;
            case "ocho" -> 8;
            case "nueve" -> 9;
            case "diez" -> 10;
            case "once" -> 11;
            case "quince" -> 15;
            case "veinte" -> 20;
            default -> Integer.parseInt(dicha);
        };
        return n < 1 ? null : n;
    }

    private static final Pattern Y_DE_OTRO = Pattern.compile("(?:y|oye|tambien|a ver) (?:que tal )?(?:de la|del|de el|la|el) (" + LUGAR + ")");

    /** «¿Y de la 2?», «y la 2?», «¿y del tercero?» después de decirle cuántas hay de otra: pregunta lo mismo de ese lugar. Null si no. */
    public static Integer yDeOtroLugar(String texto) {
        Matcher m = Y_DE_OTRO.matcher(BusquedaDeArticulos.normalizar(texto));
        return m.matches() ? lugar(m.group(1)) : null;
    }

    private static final Pattern Y_PARA_CUANTAS = Pattern.compile("(?:(?:y|e|oye|pero|entonces|bueno|a ver|ok) ){0,3}para (?:las |los |unas |unos |mis )?" + CANTIDAD
            + "(?: (?:piezas?|pzas?))?");

    /** «¿Y para 2?» con un artículo esperando: pregunta si alcanza para esas (R74). Null si no. */
    public static Integer yParaCuantas(String texto) {
        Matcher m = Y_PARA_CUANTAS.matcher(BusquedaDeArticulos.normalizar(texto));
        return m.matches() ? cantidad(m.group(1)) : null;
    }

    // ─────────────── R66: quiere ver otra cosa ───────────────

    private static final Set<String> PIDE_VER = Set.of(
            "ver", "veo", "veamos", "mirar", "checar", "muestra", "muestras", "muestrame", "muestreme", "mostrar", "mostrarme", "ensena", "ensenas",
            "ensename", "enseneme", "ensenar", "ensenarme", "interesa", "interesan", "interesaria", "interesarian", "mejor", "prefiero", "preferiria");
    private static final Set<String> TAMPOCO_ES_EL_NOMBRE = Set.of("cosa", "cosas", "oye", "entonces", "bueno", "mas", "algunas", "algunos", "opciones", "modelos");
    private static final Pattern OTRA_COSA = Pattern.compile(
            "(?:(?:no|mejor|quiero|quisiera|busco|ver|muestrame|ensename|tienes|dame|y|pero|ninguna|ninguno|estoy buscando) ){0,12}"
                    + "(?:otra cosa|otras cosas|otro tipo de cosas?|algo diferente|algo distinto|otros? (?:productos?|articulos?)|cosas diferentes|cosas distintas)"
                    + "(?: (?:por favor|porfa|gracias))?");

    /** «Quiero ver termos» → «termos», y si lo pidió con un verbo de ver (o «mejor…», «me interesan…»). */
    public record LoQueQuiereVer(String nombre, boolean pideVer) {
    }

    /** Le quita al nombre lo que no es del artículo («ver termos» → «termos»), para no buscar «ver termos» en la tienda. */
    public static LoQueQuiereVer loQueQuiereVer(String nombreConVerbos, String texto) {
        List<String> nombre = new ArrayList<>();
        for (String w : BusquedaDeArticulos.normalizar(nombreConVerbos).split(" ")) {
            if (!w.isEmpty() && !PIDE_VER.contains(w) && !TAMPOCO_ES_EL_NOMBRE.contains(w)) {
                nombre.add(w);
            }
        }
        boolean pideVer = false;
        for (String w : BusquedaDeArticulos.normalizar(texto).split(" ")) {
            pideVer |= PIDE_VER.contains(w);
        }
        return new LoQueQuiereVer(String.join(" ", nombre), pideVer);
    }

    /** «Otra cosa», «no, mejor otra cosa», «algo diferente»: no quiere nada de la lista, pero todavía no dice qué. */
    public static boolean pideOtraCosa(String texto) {
        return OTRA_COSA.matcher(BusquedaDeArticulos.normalizar(texto)).matches();
    }

    private static final Pattern SENALA_O_ACOTA = Pattern.compile("^(?:de|del|con|en|la|el|los|las|ese|esa|esos|esas|este|esta|para|por|sin|a)\\b.*");

    /** «Termos», «termos stanley»: solo el nombre. «La rosa», «de mezclilla» o «esa bolsa» señalan o acotan lo que ya ve: no cuentan. */
    public static boolean soloNombra(String texto) {
        String t = BusquedaDeArticulos.normalizar(texto);
        return !t.isEmpty() && t.split(" ").length <= 4 && !SENALA_O_ACOTA.matcher(t).matches() && LecturaDeCompra.coloresEnElTexto(texto).isEmpty();
    }
}
