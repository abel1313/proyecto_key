package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * R71 — «Me interesan los jeans» y «¿tienes juguetes para un niño de 5 años?»: qué TIPO de artículo quiere ver, con sus propias palabras. Java
 * puro: sin Spring ni base. Solo lee lo que dijo; si ese tipo existe y qué artículos tiene lo dice siempre el sistema con el catálogo real.
 */
public final class LecturaParaVer {

    private LecturaParaVer() {
    }

    private static final Pattern ME_INTERESAN = Pattern.compile(
            "(?:(?:hola|holi|buenas|buenos dias|buen dia|buenas tardes|buenas noches|oye|oiga|disculpa|disculpe|si|ok|bueno|y|pues) ){0,22}"
                    + "(?:a mi )?(?:me|nos) (?:interesan|interesarian|interesa ver|interesaria ver|gustaria ver|gustarian)(?: ver)?(?: (?:mas|mucho|tambien))?"
                    + "(?: (?:los|las|unos|unas|sus))? ([a-z0-9]+(?: [a-z0-9]+){0,2}?)(?: (?:por favor|porfa|gracias|que tienes|que tienen|que tengas|que vendes|que venden|que manejan)){0,22}");
    /** Con más palabras ya dice otra cosa: ni se compara, así un mensaje enorme no atora nada (R75). */
    private static final int MAXIMO_DE_PALABRAS = 22;
    /** «Me interesan los dos», «me interesan los de la campaña», «me interesan esos»: señalan algo que ya vio u otra cosa, no un tipo de artículo. */
    private static final Set<String> NO_ES_UN_TIPO = Set.of(
            "campana", "descuento", "descuentos", "promocion", "promociones", "oferta", "ofertas", "precio", "precios", "rifa", "rifas", "boleto", "boletos",
            "apartado", "apartados", "envio", "envios", "pago", "pagos", "meses", "de", "del", "que", "ese", "esa", "esos", "esas", "este", "esta", "estos",
            "estas", "eso", "todos", "todas", "ambos", "ambas", "dos", "tres", "cuatro", "cinco", "uno", "una", "primero", "primera", "segundo", "segunda",
            "tercero", "tercera", "ultimo", "ultima", "otro", "otra", "otros", "otras", "articulos", "articulo", "productos", "producto", "cosas",
            "detalles", "informes", "catalogo", "opciones", "modelos", "saber", "comprar", "y", "o", "no", "pero", "si", "con", "para", "a", "ver");

    /** «Me interesan los jeans» → «jeans»; «me interesan las bolsas guess» → «bolsas guess». Vacío si no es eso o no nombra un tipo de artículo. */
    public static Optional<String> meInteresan(String texto) {
        String t = BusquedaDeArticulos.normalizar(texto);
        Matcher m = ME_INTERESAN.matcher(t);
        if (t.split(" ").length > MAXIMO_DE_PALABRAS || !m.matches()) {
            return Optional.empty();
        }
        String nombre = m.group(1).trim();
        String[] palabras = nombre.split(" ");
        for (String w : palabras) {
            if (NO_ES_UN_TIPO.contains(w) || w.matches("\\d+")) {
                return Optional.empty();
            }
        }
        return nombre.length() < 3 ? Optional.empty() : Optional.of(nombre);
    }

    /** Un tipo de artículo y para quién lo quiere: («juguetes», «niño»). */
    public record TipoParaAlguien(String tipo, String paraQuien) {
    }

    private static final Set<String> PARA_QUIEN = Set.of("nino", "ninos", "nina", "ninas", "nene", "nenes", "nena", "nenas", "bebe", "bebes");
    /** Lo que acompaña a «para mi sobrino de 5 años» y no dice qué artículo quiere. */
    private static final Set<String> RELLENO = Set.of(
            "ano", "anos", "anitos", "mes", "meses", "chiquito", "chiquita", "pequeno", "pequena", "pequenos", "pequenas", "edad", "tiene", "cumple", "cumplio",
            "ver", "mas", "tipo", "tipos", "clase", "algo", "cosas", "opciones", "modelos", "oye", "disculpa", "disculpe", "bonito", "bonitos", "regalo", "regalar",
            "regalarle", "como", "cuales", "tenga", "muestrame", "ensename", "ensenas", "muestras", "mostrar", "mostrarme", "saber", "sabes", "dime", "entonces",
            "bueno", "su", "sus", "sera", "seria", "son", "es", "e", "o", "sobrino", "sobrina", "hijo", "hija", "nieto", "nieta", "ahijado", "ahijada");

    private static final Set<String> SOLO_ACOMPANAN = Set.of("para", "de", "un", "una", "y", "o", "mi", "su", "el", "la", "los", "las");

    /**
     * El cliente habló de juguetes y la IA pidió la lista solo con «niño»: así salían los termos «de niño». Devuelve para quién era, o vacío si la
     * palabra de la IA dice algo más («pelota», «carros niño») o el cliente no habló de juguetes.
     */
    public static Optional<String> juguetesConSoloParaQuien(String textoDelCliente, String palabraDeLaIa) {
        if (palabraDeLaIa == null) {
            return Optional.empty();
        }
        String palabra = BusquedaDeArticulos.normalizar(palabraDeLaIa);
        boolean soloParaQuien = !palabra.isEmpty() && Arrays.stream(palabra.split(" ")).allMatch(w -> PARA_QUIEN.contains(w) || SOLO_ACOMPANAN.contains(w))
                && Arrays.stream(palabra.split(" ")).anyMatch(PARA_QUIEN::contains);
        return soloParaQuien && Arrays.stream(BusquedaDeArticulos.normalizar(textoDelCliente).split(" ")).anyMatch(CategoriasDeLaTienda::esDeJuguetes)
                ? Optional.of(palabraDeLaIa.trim()) : Optional.empty();
    }

    /**
     * «¿Tienes juguetes para un niño de 5 años?» → («juguetes», «niño»): dijo UN tipo de artículo y para quién, nada más. «Carros para niño»
     * también lo lee; quien llama decide con las categorías reales. Vacío si no dijo para quién, o si dijo más cosas («juguete lancha para niño»).
     */
    public static Optional<TipoParaAlguien> tipoParaAlguien(String texto) {
        String t = BusquedaDeArticulos.normalizar(texto);
        if (t.isEmpty() || t.split(" ").length > 18) {
            return Optional.empty();
        }
        boolean deEl = false;
        boolean deElla = false;
        boolean bebe = false;
        List<String> tipo = new ArrayList<>();
        for (String w : BusquedaDeArticulos.extraer(texto).texto().split(" ")) {
            if (w.startsWith("bebe") && PARA_QUIEN.contains(w)) {
                bebe = true;
            } else if (PARA_QUIEN.contains(w)) {
                deEl |= w.startsWith("nino") || w.startsWith("nene");
                deElla |= w.startsWith("nina") || w.startsWith("nena");
            } else if (!w.isEmpty() && !RELLENO.contains(w)) {
                tipo.add(w);
            }
        }
        if (tipo.size() != 1 || !(deEl || deElla || bebe)) {
            return Optional.empty();
        }
        String quien = deEl && deElla ? "niño y niña" : deEl ? "niño" : deElla ? "niña" : "bebé";
        return Optional.of(new TipoParaAlguien(tipo.get(0), quien));
    }
}
