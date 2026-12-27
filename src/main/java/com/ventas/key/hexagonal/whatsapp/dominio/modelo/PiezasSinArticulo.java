package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * R77 (2026-12-26): «si compro 12 piezas, ¿me das mayoreo?» dice cuántas quiere ANTES de decir de cuál artículo. Aquí se lee esa cantidad y, en
 * el mensaje que sigue («de la bolsa guess»), el nombre del artículo. Java puro: sin Spring ni base. No busca nada en la tienda ni decide si
 * alcanza: eso lo hace el servicio con el stock real.
 */
public final class PiezasSinArticulo {

    /** Más larga que esto, la respuesta ya no es solo el nombre de un artículo. */
    private static final int MAX_PALABRAS = 8;
    private static final int MAX_LETRAS = 200;

    /** Van en la pregunta del mayoreo o en la respuesta («sería de la bolsa guess») y nunca son parte del nombre de un artículo. */
    private static final Set<String> NO_SON_DEL_NOMBRE = Set.of(
            "mayoreo", "mayorista", "mayoristas", "menudeo", "factura", "facturas", "facturan", "facturar", "facturacion", "descuento", "descuentos",
            "rebaja", "rebajas", "rebajan", "dan", "dar", "darias", "darian", "hacen", "haces", "hacer", "harias", "harian", "sale", "salen", "saldria",
            "aplica", "aplican", "barato", "barata", "baratos", "baratas", "mas", "economico", "economica", "comprando", "llevando", "comprar",
            "comprara", "compre", "llevara", "lleve", "llevarme", "llevaran", "serian", "seria", "sean", "sea", "son", "modelo", "modelos", "articulo", "articulos",
            "producto", "productos", "bueno", "entonces", "mejor", "creo", "digamos", "ejemplo", "como", "porfis", "mmm", "okey", "vale", "claro",
            "pza", "pzas", "pzs", "saldrian");

    /** Además de las de arriba y de las que {@link LecturaDeCompra} ya sabe que no son un artículo: con ellas todavía no dice de cuál. */
    private static final Set<String> SOLO_ACOMPANAN = Set.of(
            "mayor", "menor", "negocio", "revender", "reventa", "vender", "vendo", "venta", "ventas", "cobras", "cobrarias", "cobrarian", "dejarias",
            "dejarian", "bajas", "bajan", "bajarias", "baja", "quedaria", "quedarian", "saber", "puedo", "podemos", "cuando", "cuanta", "ustedes",
            "usted", "sus", "tus", "les", "nos", "pedir", "pidiendo", "pidiera", "trato", "beneficio", "preferencial", "maximo", "gustaria", "iguales",
            "alcanza", "alcanzan", "alcanzaria", "habria", "esta", "tal", "que", "queria", "pregunto", "preguntar", "info", "regalar", "eso");

    private static final Map<String, Integer> DOCENAS = Map.of("media docena", 6, "docena y media", 18);
    private static final Pattern DOCENA = Pattern.compile("\\b(?:(media docena|docena y media)|(?:(una?|dos|tres|cuatro|cinco|\\d{1,2}) )?docenas?)\\b");

    private static final String N = "(?:\\d{1,3}|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|once|doce|trece|catorce|quince|veinte|treinta|cuarenta|cincuenta|cien|docenas?)";
    private static final Pattern N_PIEZAS = Pattern.compile("\\b" + N + " (?:piezas?|pzas?|pzs?|unidades|iguales)\\b");
    /** «Si compro 12, ¿me haces precio?»: el número va pegado al verbo y lo que sigue no es una cosa («quiero 2 cosas» no son piezas). */
    private static final Pattern COMPRA_N = Pattern.compile("\\b(?:compr|llev|quier|quisier|ocup|necesit|pid|seri|agarr)[a-z]{0,8} (?:(?:como|unas?|unos|hasta|solo|por|de) ){0,2}" + N
            + "(?=$| (?:me|te|nos|les?|y|o|si|por|para|en|a|al|cuanto|que|hay|habra|haces|hacen|harias|harian|das|dan|darias|darian|seria|sale|salen|es|son|porfa|porfavor|gracias"
            + "|ya|ahorita|con|tienes|tienen|alcanzan?|facturan?|aplica|mayoreo)\\b)");
    /** Pregunta por la regla («¿a partir de 12 piezas es mayoreo?») o habla de lo que ya compró o de la campaña: no está pidiendo esas piezas. */
    private static final Pattern NO_LAS_PIDE = Pattern.compile("\\b(?:a partir de|desde|minimo|campana|meta|premio|qr|codigos?|pedidos?|carrito|apartad[oa]s?|pague|pedi|debo|ayer|anoche|pasad[oa]|ya (?:compre|llevo|tengo))\\b");
    /** Las quiere repartidas en varios artículos: no son N piezas de uno solo. */
    private static final Pattern DE_VARIOS = Pattern.compile("\\b(?:surtid[oa]s?|variad[oa]s?|combinad[oa]s?|mezclad[oa]s?|diferentes|distint[oa]s|varios|varias|de tod[oa]s?|(?:una?|\\d{1,2}) de cada)\\b");

    private PiezasSinArticulo() {
    }

    /** Las piezas que dijo sin nombrar ningún artículo (de 2 en adelante); null si no dijo cuántas, si dijo de cuál o si no las está pidiendo. */
    public static Integer leer(String texto) {
        if (texto == null || texto.length() > MAX_LETRAS || LecturaDeCompra.mencionaUnPrecio(texto) || LecturaDeCompra.piezasDeMas(texto) != null
                || !LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()) {
            return null;
        }
        String t = BusquedaDeArticulos.normalizar(texto).replaceAll("\\b(\\d{1,3})(?=(?:piezas?|pzas?|pzs?)\\b)", "$1 ");
        if (NO_LAS_PIDE.matcher(t).find() || sonDeVarios(texto)) {
            return null;
        }
        Integer docenas = enDocenas(texto);
        boolean dicePiezas = docenas != null || N_PIEZAS.matcher(t).find() || COMPRA_N.matcher(t).find();
        if (!dicePiezas || docenas == null && LecturaDeCompra.cantidadNoValida(texto) || nombraAlgo(t)) {
            return null;   // «quiero -3» no es una cantidad
        }
        Integer piezas = docenas != null ? docenas : LecturaDeCompra.piezasConElArticulo(t, null);
        return piezas == null || piezas < 2 ? null : piezas;
    }

    /** «Una docena» = 12, «media docena» = 6, «2 docenas» = 24; null si no habla de docenas. */
    public static Integer enDocenas(String texto) {
        Matcher m = DOCENA.matcher(BusquedaDeArticulos.normalizar(texto));
        if (!m.find()) {
            return null;
        }
        if (m.group(1) != null) {
            return DOCENAS.get(m.group(1));
        }
        Integer cuantas = m.group(2) == null ? Integer.valueOf(1) : LecturaDeCompra.cantidad(m.group(2), null);
        return cuantas == null ? null : cuantas * 12;
    }

    /** «Surtidas», «de varios modelos», «una de cada una»: las quiere repartidas, no de un solo artículo. */
    public static boolean sonDeVarios(String texto) {
        return texto != null && DE_VARIOS.matcher(BusquedaDeArticulos.normalizar(texto)).find();
    }

    /** «2 bolsas guess y 1 tote bag» nombra dos cosas; «12 bolsas guess, ¿me das mayoreo? ¿y dan factura?» nombra una. */
    public static boolean nombraVarios(String texto) {
        return BusquedaDeArticulos.variosTerminos(texto).stream().filter(t -> !soloElNombre(t.texto()).isBlank()).count() >= 2;
    }

    /** Lo que pidió sin lo que solo acompaña: «bolsas guess mayoreo dan factura» → «bolsas guess». Vacío si no queda nada. */
    public static String soloElNombre(String termino) {
        StringBuilder sb = new StringBuilder();
        for (String w : BusquedaDeArticulos.normalizar(termino).split(" ")) {
            if (!w.isEmpty() && !NO_SON_DEL_NOMBRE.contains(w)) {
                sb.append(sb.length() > 0 ? " " : "").append(w);
            }
        }
        return sb.toString();
    }

    /**
     * El artículo que nombra en su respuesta («de la bolsa guess», «sería de la tote bag», «¿y de la guess?»), con la cantidad si la dijo otra
     * vez. Null si no nombra ninguno, si nombra varios o si el mensaje es de otra cosa.
     */
    public static BusquedaDeArticulos.Termino articuloQueDice(String texto) {
        if (texto == null || texto.length() > MAX_LETRAS || sonDeVarios(texto) || BusquedaDeArticulos.normalizar(texto).split(" ").length > MAX_PALABRAS
                || LecturaDeCompra.esDudaDeLaTienda(texto) || LecturaDeCompra.hablaDeOtraCosa(texto) || LecturaDeCompra.pidePersona(texto)
                || LecturaDeCompra.pideVerCampanaOCarrito(texto) || LecturaDeCompra.esFinDeCompra(texto) || LecturaDeCompra.diceQueNo(texto)
                || LecturaDeCompra.mencionaUnPrecio(texto) || nombraVarios(texto)) {
            return null;
        }
        BusquedaDeArticulos.Termino dicho = BusquedaDeArticulos.extraer(texto);
        String nombre = soloElNombre(dicho.texto());
        return nombre.length() < 3 || !nombraAlgo(nombre) ? null : new BusquedaDeArticulos.Termino(nombre, dicho.cantidad());
    }

    /** ¿Lo que escribió dice con todas sus letras el nombre de este artículo? «bolsa guess» → BOLSA GUESS sí; «bolsa» → BOLSO DE MANO no. */
    public static boolean loDiceTalCual(String texto, String nombreDelArticulo) {
        String nombre = soloElNombre(BusquedaDeArticulos.extraer(texto == null ? "" : texto).texto());
        return nombre.length() >= 3 && nombraAlgo(nombre) && BusquedaDeArticulos.puntaje(nombre, nombreDelArticulo) >= 1.0;
    }

    /** ¿Queda alguna palabra que pueda ser el nombre de un artículo? */
    private static boolean nombraAlgo(String texto) {
        for (String w : soloElNombre(BusquedaDeArticulos.extraer(texto).texto()).split(" ")) {
            if (w.length() >= 3 && !SOLO_ACOMPANAN.contains(w) && !LecturaDeCompra.noEsNombreDeArticulo(w)) {
                return true;
            }
        }
        return false;
    }
}
