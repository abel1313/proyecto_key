package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Un artículo que el modelo propuso en la marca {@code ##PEDIDO{...}##}. Es solo una PROPUESTA: el id (la «ref» del
 * catálogo que vio el modelo) y la cantidad no se creen hasta que el sistema los valida contra la base (regla R16).
 */
public record LineaSolicitada(Integer articuloId, Integer cantidad, String nombre) {

    /** Sin el nombre que dijo el modelo (marcas viejas o del resumen): no hay con qué comparar. */
    public LineaSolicitada(Integer articuloId, Integer cantidad) {
        this(articuloId, cantidad, null);
    }

    /**
     * ¿El nombre que dijo el modelo corresponde al artículo de esa «ref»? Candado contra una «ref» equivocada (el modelo ve muchos
     * artículos con su número y a veces se confunde de renglón). Antes bastaba compartir UNA palabra, y «Bolsa cereza mano» pasaba por
     * «Bolsa cereza crossbody»: ahora TODAS las palabras con valor que dijo el modelo tienen que estar en el nombre real (el real puede
     * traer más: medidas, talla…). Sin nombre no hay con qué comparar y se acepta: ese caso ya pasa por «¿Es este?» o lo puso el sistema.
     */
    public boolean coincideCon(String nombreReal) {
        java.util.Set<String> dichas = palabras(nombre);
        if (dichas.isEmpty()) {
            return true;
        }
        java.util.Set<String> reales = palabras(nombreReal);
        for (String d : dichas) {
            if (!reales.contains(d)) {
                return false;
            }
        }
        return true;
    }

    private static final java.util.Set<String> RELLENO = java.util.Set.of("con", "los", "las", "una", "uno", "del", "por", "tipo", "para");

    /** Palabras con valor, sin acentos ni plural ni género («bolsas»/«bolsa», «negra»/«negro»), para comparar nombres. */
    private static String raiz(String w) {
        if (w.length() > 4 && w.endsWith("s")) {
            w = w.substring(0, w.length() - 1);
        }
        if (w.length() > 3 && (w.endsWith("a") || w.endsWith("o"))) {
            w = w.substring(0, w.length() - 1);
        }
        return w;
    }

    private static java.util.Set<String> palabras(String t) {
        java.util.Set<String> p = new java.util.HashSet<>();
        if (t == null) {
            return p;
        }
        String n = java.text.Normalizer.normalize(t.toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", " ").trim();
        for (String w : n.split(" ")) {
            if (w.length() >= 3 && !RELLENO.contains(w)) {
                p.add(raiz(w));
            }
        }
        return p;
    }
}
