package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Cuándo dos categorías son LA MISMA aunque estén escritas distinto (R71). En la tienda hay «BOLSA» y «BOLSAS», «PERFUME» y «PERFUMES», y una
 * con error de dedo, «JUGETES», junto a «JUGUETES»: al cliente se le enseña lo de las dos. Java puro: sin Spring ni base.
 */
public final class CategoriasDeLaTienda {

    private CategoriasDeLaTienda() {
    }

    /** ¿Son la misma? Palabra por palabra: singular o plural, y con las faltas que no cambian la palabra («JUGETES», «CHAMARA», «ACESORIOS»). */
    public static boolean esLaMisma(String una, String otra) {
        String[] a = TextosDePedido.clave(una).split(" ");
        String[] b = TextosDePedido.clave(otra).split(" ");
        if (a.length != b.length || a[0].isEmpty() || b[0].isEmpty()) {
            return false;
        }
        for (int i = 0; i < a.length; i++) {
            Set<String> formas = singulares(a[i]);
            formas.retainAll(singulares(b[i]));
            if (formas.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** «bolsas» → bolsas, bolsa; «pantalones» → pantalones, pantalone, pantalon. Dos palabras son la misma si comparten una de estas formas. */
    private static Set<String> singulares(String palabra) {
        String w = sinFaltas(palabra);
        Set<String> formas = new LinkedHashSet<>(Set.of(w));
        if (w.length() > 3 && w.endsWith("s")) {
            formas.add(w.substring(0, w.length() - 1));
        }
        if (w.length() > 5 && w.endsWith("es")) {
            formas.add(w.substring(0, w.length() - 2));
        }
        return formas;
    }

    /**
     * Solo letras que no suenan o que van dobles: la «u» de «gue/gui/que/qui», la «h» que no es de «ch» y las dobles. Quitar o cambiar cualquier
     * otra letra sí hace otra palabra: «CARTERA» y «CARRERA», «CAMIONES» y «CAMISONES». En palabras cortas no se toca nada («carro» y «caro»).
     */
    private static String sinFaltas(String w) {
        return w.length() < 7 ? w : w.replaceAll("([gq])u(?=[ei])", "$1").replaceAll("(?<!c)h", "").replaceAll("([a-z])\\1", "$1");
    }

    /** La categoría de juguetes, como esté escrita. */
    public static boolean esDeJuguetes(String categoria) {
        return esLaMisma(categoria, "juguetes");
    }
}
