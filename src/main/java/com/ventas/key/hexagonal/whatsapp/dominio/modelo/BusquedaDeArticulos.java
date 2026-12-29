package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Fase E — Encontrar un artículo por NOMBRE con tolerancia a errores de dedo («hotweels» = «hot wheels», «tote bagg», «carito»). Java puro:
 * sin Spring ni base. Quita lo que no es del artículo («quiero», «dame», cantidades), compara por palabras, por palabras pegadas
 * («hotwheels») y por parecido (distancia de edición pequeña). Si el parecido no es claro, el puntaje es 0: nunca se adivina.
 */
public final class BusquedaDeArticulos {

    /** Puntaje mínimo para considerar que un nombre coincide. */
    public static final double MINIMO = 0.8;

    private static final Set<String> SIN_VALOR = Set.of(
            "quiero", "quisiera", "queria", "quiera", "dame", "deme", "me", "das", "da", "pasas", "agrega", "agregame", "anota", "anotame", "llevo",
            "llevar", "necesito", "ocupo", "pido", "compro", "apartame", "aparto", "apartar", "interesa", "un", "una", "unos", "unas", "uno",
            "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce", "trece", "catorce", "quince", "veinte", "treinta", "cuarenta", "cincuenta", "cien", "ciento", "mil", "de", "del", "la", "el", "los", "las", "lo", "por",
            "favor", "porfa", "porfavor", "y", "para", "mi", "mis", "pieza", "piezas", "unidad", "unidades", "gracias", "tienes", "tienen",
            // A1 (2026-12-10): «cuánto cuesta la bolsa guess» → solo queda «bolsa guess»
            "cuanto", "cuesta", "cuestan", "vale", "valen", "cobran", "precio", "precios", "costo", "cual", "tiene", "estan", "a",
            "hay", "manejas", "manejan", "venden", "vendes", "trabajas", "trabajan", "tendras", "tendran", "algun", "alguna", "ese", "esa", "este", "esta", "que", "con", "en", "al", "si", "ahorita", "ya", "pues", "ok", "okay",
            "busco", "buscando", "buscar", "busca", "hola", "buenas", "tardes", "dias", "noches", "necesitaria", "podrias", "puedes", "tambien", "ademas", "otro", "otra", "otros", "otras",
            // cantidades que no sirven («un montón de…», «todas las que tengas»): no son parte del nombre
            "cero", "monton", "montones", "chorro", "chorros", "muchas", "muchos", "varias", "varios", "bastantes", "cuantas", "cuantos", "todas",
            "todos", "tengas", "tengan", "haya", "docena", "docenas",
            // F3/F4 (2026-12-10): «solo quiero 2», «me gusta, me la podrías apartar»: relleno de petición, no el nombre de un artículo
            "solo", "solamente", "nomas", "unicamente", "gusta", "gustan", "gustaria", "encanta", "encantan", "late", "podria", "pudieras", "pudiera",
            "quisieras", "pasame", "mandame", "ponme", "regalas", "llevaria");

    private BusquedaDeArticulos() {
    }

    /** Lo que el cliente quiere: el término de búsqueda (sin «quiero…» ni la cantidad) y las piezas si las dijo con número o con palabra. */
    public record Termino(String texto, Integer cantidad) {
    }

    public static Termino extraer(String mensaje) {
        // Ronda 2 (R2-A, 2026-12-10): las piezas se leen con LA lectura de «N <artículo>» que usan todas las ramas
        // (LecturaDeCompra.piezasConElArticulo): número o palabra («una bolsa» = 1, «once», «cien», «mil»), sin el precio, sin «talla 7»,
        // sin «3 años», sin el número de una opción («el 2»); null si la cantidad no sirve («quiero 0», «-3», «1.5», «un montón»: se le
        // pregunta). Antes se leían aquí con reglas propias y «once», «mil», «1000» se quedaban en el nombre (la búsqueda no encontraba nada).
        Integer cantidad = LecturaDeCompra.piezasConElArticulo(mensaje, null);
        List<String> palabras = new ArrayList<>();
        // «dame la moto caja a $10»: el precio se borra antes de leer (ni es la cantidad ni es parte del nombre)
        boolean enMedida = false;   // venimos de «talla»/«número»: los números que siguen son la medida del artículo, NO la cantidad
        for (String w : normalizar(LecturaDeCompra.sinPrecios(mensaje)).split(" ")) {
            if (w.isEmpty()) {
                continue;
            }
            if (w.matches("\\d{1,3}") && enMedida) {
                // «pantalon cargo talla 7», «jeans talla 9/29»: ronda QA 2026-12-09, la medida se tiraba como cantidad y el nombre quedaba
                // «pantalon cargo talla» (muchas coincidencias → la IA). Va al nombre.
                palabras.add(w);
                continue;
            }
            enMedida = w.equals("talla") || w.equals("tallas") || w.equals("numero") || w.equals("medida") || w.equals("tamano");
            // Los números sueltos no son del nombre (uno de ellos es la cantidad); «1000» tampoco, si es la cantidad que dijo. Las palabras
            // de número («una», «dos», «once», «cien», «mil») están en SIN_VALOR.
            if (w.matches("\\d{1,3}") || (cantidad != null && w.matches("\\d{4,6}") && Long.parseLong(w) == cantidad)) {
                continue;
            }
            // F14f: «jaja quiero la bolsa guess»: la risa no es parte del nombre del artículo.
            if (!SIN_VALOR.contains(w) && !LecturaDeCompra.esPalabraDeRisa(w)) {
                palabras.add(w);
            }
        }
        return new Termino(String.join(" ", palabras), cantidad == null || cantidad < 1 ? null : cantidad);
    }

    private static final String VARIOS = "varios";
    /** «Varios modelos», «varios de esos»: ahí sí son varios artículos y no el color de uno. */
    private static final Set<String> VARIOS_DE_ALGO = Set.of("modelo", "modelos", "articulo", "articulos", "producto", "productos", "color", "colores", "estilo",
            "estilos", "tipo", "tipos", "diseno", "disenos", "tamano", "tamanos", "talla", "tallas", "de", "y");

    /** Lo que dijo de un artículo de color VARIOS: su nombre sin el color («bolsa cartera») y el mensaje sin esa palabra. */
    public record DeColorVarios(String nombre, String mensaje) {

        /** El nombre completo, para buscarlo en la tienda. */
        public String conSuColor() {
            return nombre + " " + VARIOS;
        }
    }

    /**
     * R78: hay artículos dados de alta con el color VARIOS («BOLSA CARTERA VARIOS»). En «5 bolsas cartera varios» esa palabra cierra el nombre;
     * en «quiero varios carros» o «de varios colores» es una cantidad. Aquí solo se lee; que ese artículo exista lo revisa quien llama.
     *
     * @param nombre lo que se leyó como nombre del artículo (sin «varios»)
     * @return null si «varios» no va justo después del nombre
     */
    public static DeColorVarios deColorVarios(String mensaje, String nombre) {
        String limpio = normalizar(nombre).replaceAll("(?: de)? color$", "");
        if (mensaje == null || limpio.length() < 3) {
            return null;
        }
        String ultima = " " + limpio.substring(limpio.lastIndexOf(' ') + 1);
        String[] dichas = mensaje.trim().split("\\s+");
        for (int i = 1; i < dichas.length; i++) {
            if (!VARIOS.equals(normalizar(dichas[i])) || (i + 1 < dichas.length && VARIOS_DE_ALGO.contains(normalizar(dichas[i + 1])))) {
                continue;
            }
            int fin = i;   // hasta dónde llega el nombre: «cartera varios», «cartera color varios», «cartera de color varios»
            if ("color".equals(normalizar(dichas[fin - 1]))) {
                fin--;
                fin -= fin > 0 && Set.of("de", "en").contains(normalizar(dichas[fin - 1])) ? 1 : 0;
            }
            if (fin > 0 && (" " + normalizar(dichas[fin - 1])).endsWith(ultima)) {
                String signos = dichas[i].replaceAll("[\\p{L}\\p{M}]", "");
                String antes = String.join(" ", java.util.Arrays.copyOfRange(dichas, 0, fin));
                String despues = String.join(" ", java.util.Arrays.copyOfRange(dichas, i + 1, dichas.length));
                return new DeColorVarios(limpio, (antes + signos + " " + despues).trim());
            }
        }
        return null;
    }

    /** ¿El artículo se llama así, con el color VARIOS? */
    public static boolean esDeColorVarios(String nombreDelArticulo) {
        return (" " + normalizar(nombreDelArticulo) + " ").contains(" " + VARIOS + " ");
    }

    /**
     * «2 de la bolsa cerezas blanca y 1 de la cartera café» → dos términos, cada uno con su cantidad. Parte por «y», «e», coma o punto y coma.
     * Solo devuelve algo si salen DOS O MÁS términos de al menos 3 letras; si no, lista vacía (es una sola petición).
     */
    public static List<Termino> variosTerminos(String mensaje) {
        List<Termino> r = new ArrayList<>();
        if (mensaje == null) {
            return r;
        }
        // Sin los precios antes de partir: la coma de «$1,500» no separa artículos
        for (String tramo : LecturaDeCompra.sinPrecios(mensaje).split("(?i)\\s*[,;]\\s*|\\s+(?:y|e)\\s+")) {
            Termino t = extraer(tramo);
            if (t.texto().length() >= 3) {
                r.add(t);
            }
        }
        return r.size() >= 2 ? r : new ArrayList<>();
    }

    /**
     * Palabras que solo ACOTAN (para quién, tamaño) o nombran un tipo genérico: no dicen qué artículo es. «carro de niño» → el ancla es «carro»
     * (además, para este buscador niño = niña: nunca sirven para distinguir).
     */
    private static final Set<String> NO_SON_ANCLA = Set.of(
            "nino", "ninos", "nina", "ninas", "nene", "nenes", "nena", "nenas", "bebe", "bebes", "hombre", "hombres", "mujer", "mujeres", "dama",
            "damas", "caballero", "caballeros", "chico", "chicos", "chica", "chicas", "grande", "grandes", "mediano", "mediana", "pequeno",
            "pequena", "chiquito", "chiquita", "algo", "cosa", "cosas", "articulo", "articulos", "producto", "productos", "juguete", "juguetes",
            "regalo", "regalos", "modelo", "modelos", "opcion", "opciones", "mas", "ver", "esos", "esas", "estos", "estas");

    /** Lo que identifica al artículo dentro de lo que pidió («carro nino» → «carro»; «juguete nino» → vacío). Ya normalizado. */
    public static String ancla(String termino) {
        StringBuilder sb = new StringBuilder();
        for (String w : normalizar(termino).split(" ")) {
            if (w.length() >= 3 && !w.matches("\\d+") && !NO_SON_ANCLA.contains(w)) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(w);
            }
        }
        return sb.toString();
    }

    /**
     * Ronda QA 2026-12-09: ¿este artículo es de lo que pidió? Sirve para no pegarle a OTRO artículo la cantidad que dijo («quiero 1 carro de
     * niño» → LANCHA CARROS sí; MUÑECA no). Coincide con todo lo que pidió o con su {@link #ancla}.
     */
    public static boolean esDeLoQuePidio(String loQuePidio, String nombre) {
        if (loQuePidio == null || nombre == null || loQuePidio.isBlank()) {
            return false;
        }
        if (puntaje(loQuePidio, nombre) >= MINIMO) {
            return true;
        }
        String a = ancla(loQuePidio);
        return !a.isBlank() && puntaje(a, nombre) >= MINIMO;
    }

    /** ¿Dos peticiones hablan de lo mismo? («carros» y «carro rojo» sí; «carros» y «muñeca» no; sin ancla, no.) */
    public static boolean mismaCosa(String a, String b) {
        String x = ancla(a);
        String y = ancla(b);
        if (x.isBlank() || y.isBlank()) {
            return false;
        }
        return puntaje(x, y) >= MINIMO || puntaje(y, x) >= MINIMO;
    }

    /**
     * «shorts» → «short», «pantalones» → «pantalon»: para buscar en la descripción o presentación cuando en plural no salió nada. Solo una
     * palabra; lista vacía si no es un plural.
     */
    public static List<String> sinPlural(String palabra) {
        String limpia = palabra == null ? "" : palabra.trim();
        List<String> singulares = new java.util.ArrayList<>();
        if (limpia.contains(" ")) {
            return singulares;
        }
        String terminacion = limpia.toLowerCase(java.util.Locale.ROOT);
        if (terminacion.endsWith("es") && limpia.length() > 4) {
            singulares.add(limpia.substring(0, limpia.length() - 2));
        }
        if (terminacion.endsWith("s") && limpia.length() > 3) {
            singulares.add(limpia.substring(0, limpia.length() - 1));
        }
        return singulares;
    }

    /** Puntaje de 0 a 1 de qué tanto el nombre coincide con lo que escribió (0 = no coincide; ≥ {@link #MINIMO} = sí). */
    public static double puntaje(String termino, String nombre) {
        List<String> q = palabras(normalizar(termino));
        List<String> n = palabras(normalizar(nombre));
        if (q.isEmpty() || n.isEmpty()) {
            return 0;
        }
        if (q.stream().allMatch(w -> n.stream().anyMatch(x -> mismaPalabra(w, x)))) {
            return 1.0;
        }
        String qc = String.join("", q);
        // Pegado («hotwheels» = «hot wheels»): solo si empieza donde empieza una palabra del nombre y acaba donde acaba una
        // (o le sobra solo una «s»/«es» de plural). Así «lancha» ya NO coincide dentro de «miniplancha» (O6b, 2026-12-08).
        if (qc.length() >= 4 && pegadoEnLimites(qc, n)) {
            return 0.95;
        }
        if (qc.length() >= 5) {
            int tol = qc.length() <= 7 ? 1 : 2;
            for (int i = 0; i < n.size(); i++) {
                StringBuilder ventana = new StringBuilder();
                for (int w = 0; w < 4 && i + w < n.size(); w++) {
                    ventana.append(n.get(i + w));
                    // misma primera letra: un error de dedo casi nunca cae en la primera («lancha» ≠ «plancha»)
                    if (ventana.charAt(0) == qc.charAt(0) && Math.abs(ventana.length() - qc.length()) <= tol
                            && distancia(ventana.toString(), qc, tol) <= tol) {
                        return 0.85;
                    }
                }
            }
        }
        boolean todas = q.stream().allMatch(w -> n.stream().anyMatch(x -> mismaPalabra(w, x) || errorDeDedo(w, x)));
        return todas ? 0.8 : 0;
    }

    /**
     * Error de dedo en UNA palabra: solo en palabras de 6+ letras (1 letra; 2 si tiene 8+) y con la misma primera letra.
     * «carito» = «carrito» sí; «lancha» = «plancha» no (palabras distintas que solo comparten el final).
     */
    private static boolean errorDeDedo(String w, String x) {
        if (w.length() < 6 || x.isEmpty() || w.charAt(0) != x.charAt(0)) {
            return false;
        }
        int tol = w.length() >= 8 ? 2 : 1;
        return distancia(w, x, tol) <= tol;
    }

    /** {@code qc} (palabras pegadas) aparece en el nombre empezando en el inicio de una palabra y acabando al final de una (± plural). */
    private static boolean pegadoEnLimites(String qc, List<String> n) {
        for (int i = 0; i < n.size(); i++) {
            StringBuilder ventana = new StringBuilder();
            for (int w = i; w < n.size() && ventana.length() < qc.length() + 2; w++) {
                ventana.append(n.get(w));
                if (ventana.length() >= qc.length() && ventana.indexOf(qc) == 0) {
                    String sobra = ventana.substring(qc.length());
                    if (sobra.isEmpty() || sobra.equals("s") || sobra.equals("es")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Misma palabra: igual, plural/singular, o la misma raíz (carro = carros = carrito = carritos; bolsa = bolsita; niño = niña). */
    private static boolean mismaPalabra(String a, String b) {
        if (a.equals(b) || a.equals(b + "s") || b.equals(a + "s") || a.equals(b + "es") || b.equals(a + "es")) {
            return true;
        }
        if (a.matches("\\d+") || b.matches("\\d+")) {
            return false;
        }
        Set<String> ra = raices(a);
        for (String r : raices(b)) {
            if (ra.contains(r)) {
                return true;
            }
        }
        return false;
    }

    private static final String[] DIMINUTIVOS = {"citos", "citas", "cito", "cita", "itos", "itas", "ito", "ita", "illos", "illas", "illo", "illa"};

    /** Raíces posibles de una palabra (sin plural, sin diminutivo, sin la vocal final). Solo raíces de 2+ letras (oso = osito). */
    private static Set<String> raices(String w) {
        Set<String> r = new java.util.HashSet<>();
        List<String> bases = new ArrayList<>();
        bases.add(w);
        if (w.endsWith("es") && w.length() > 4) {
            bases.add(w.substring(0, w.length() - 2));
        }
        if (w.endsWith("s") && w.length() > 3) {
            bases.add(w.substring(0, w.length() - 1));
        }
        for (String d : DIMINUTIVOS) {
            if (w.endsWith(d) && w.length() - d.length() >= 2) {
                bases.add(w.substring(0, w.length() - d.length()));
            }
        }
        for (String b : bases) {
            String sinVocal = b.replaceAll("[aeiou]$", "");
            if (sinVocal.length() >= 2) {
                r.add(sinVocal);
            }
        }
        return r;
    }

    private static List<String> palabras(String normalizado) {
        List<String> r = new ArrayList<>();
        for (String w : normalizado.split(" ")) {
            if (!w.isEmpty() && !(w.length() <= 2 && !w.matches("\\d+")) || w.equals("4x4")) {
                r.add(w);
            }
        }
        return r;
    }

    /** Distancia de edición (Levenshtein); si pasa de {@code tope} devuelve tope + 1. */
    static int distancia(String a, String b, int tope) {
        if (Math.abs(a.length() - b.length()) > tope) {
            return tope + 1;
        }
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            int minFila = cur[0];
            for (int j = 1; j <= b.length(); j++) {
                int costo = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + costo);
                minFila = Math.min(minFila, cur[j]);
            }
            if (minFila > tope) {
                return tope + 1;
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[b.length()];
    }

    /** Minúsculas, sin acentos, solo letras y números separados por un espacio. */
    public static String normalizar(String s) {
        if (s == null) {
            return "";
        }
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replaceAll("[^a-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
    }
}
