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

    /** Un «sí», «ok», «dale»… solo (sin más). */
    public static boolean esAfirmacion(String texto) {
        if (texto == null) {
            return false;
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

    private static String sinAcentos(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
