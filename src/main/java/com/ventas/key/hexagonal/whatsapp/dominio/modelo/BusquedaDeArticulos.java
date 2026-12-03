package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
            "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "de", "del", "la", "el", "los", "las", "lo", "por",
            "favor", "porfa", "porfavor", "y", "para", "mi", "mis", "pieza", "piezas", "unidad", "unidades", "gracias", "tienes", "tienen",
            "hay", "manejas", "manejan", "venden", "vendes", "trabajas", "trabajan", "tendras", "tendran", "algun", "alguna", "ese", "esa", "este", "esta", "que", "con", "en", "al", "si", "ahorita", "ya", "pues", "ok", "okay",
            "busco", "buscando", "buscar", "busca", "hola", "buenas", "tardes", "dias", "noches", "necesitaria", "podrias", "puedes", "tambien", "ademas", "otro", "otra", "otros", "otras");
    private static final Map<String, Integer> NUMEROS = Map.ofEntries(
            Map.entry("dos", 2), Map.entry("tres", 3), Map.entry("cuatro", 4), Map.entry("cinco", 5), Map.entry("seis", 6),
            Map.entry("siete", 7), Map.entry("ocho", 8), Map.entry("nueve", 9), Map.entry("diez", 10));

    private BusquedaDeArticulos() {
    }

    /** Lo que el cliente quiere: el término de búsqueda (sin «quiero…») y las piezas si las dijo con número o con palabra (≥ 2). */
    public record Termino(String texto, Integer cantidad) {
    }

    public static Termino extraer(String mensaje) {
        Integer cantidad = null;
        boolean dijoUn = false;   // «una bolsa» = 1 pieza (si no dijo otro número): así no se le vuelve a preguntar cuántas
        List<String> palabras = new ArrayList<>();
        for (String w : normalizar(mensaje).split(" ")) {
            if (w.isEmpty()) {
                continue;
            }
            if (w.equals("un") || w.equals("una") || w.equals("uno")) {
                dijoUn = true;
                continue;
            }
            if (w.matches("\\d{1,3}")) {
                if (cantidad == null) {
                    cantidad = Integer.parseInt(w);
                }
                continue;
            }
            if (NUMEROS.containsKey(w) && cantidad == null) {
                cantidad = NUMEROS.get(w);
                continue;
            }
            if (!SIN_VALOR.contains(w)) {
                palabras.add(w);
            }
        }
        if (cantidad == null && dijoUn) {
            cantidad = 1;
        }
        return new Termino(String.join(" ", palabras), cantidad == null || cantidad < 1 ? null : cantidad);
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
        for (String tramo : mensaje.split("(?i)\\s*[,;]\\s*|\\s+(?:y|e)\\s+")) {
            Termino t = extraer(tramo);
            if (t.texto().length() >= 3) {
                r.add(t);
            }
        }
        return r.size() >= 2 ? r : new ArrayList<>();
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
        String nc = String.join("", n);
        if (qc.length() >= 4 && nc.contains(qc)) {
            return 0.95;
        }
        if (qc.length() >= 5) {
            int tol = qc.length() <= 7 ? 1 : 2;
            for (int i = 0; i < n.size(); i++) {
                StringBuilder ventana = new StringBuilder();
                for (int w = 0; w < 4 && i + w < n.size(); w++) {
                    ventana.append(n.get(i + w));
                    if (Math.abs(ventana.length() - qc.length()) <= tol && distancia(ventana.toString(), qc, tol) <= tol) {
                        return 0.85;
                    }
                }
            }
        }
        boolean todas = q.stream().allMatch(w -> n.stream().anyMatch(x -> mismaPalabra(w, x)
                || (w.length() >= 4 && distancia(w, x, w.length() >= 8 ? 2 : 1) <= (w.length() >= 8 ? 2 : 1))));
        return todas ? 0.8 : 0;
    }

    private static boolean mismaPalabra(String a, String b) {
        return a.equals(b) || a.equals(b + "s") || b.equals(a + "s") || a.equals(b + "es") || b.equals(a + "es");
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
