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
     * artículos con su número y a veces se confunde de renglón): basta con que compartan una palabra de 3 letras o más. Sin nombre, se acepta.
     */
    public boolean coincideCon(String nombreReal) {
        java.util.Set<String> dichas = palabras(nombre);
        if (dichas.isEmpty()) {
            return true;
        }
        java.util.Set<String> reales = palabras(nombreReal);
        for (String d : dichas) {
            for (String r : reales) {
                if (d.equals(r) || d.contains(r) || r.contains(d)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static java.util.Set<String> palabras(String t) {
        java.util.Set<String> p = new java.util.HashSet<>();
        if (t == null) {
            return p;
        }
        String n = java.text.Normalizer.normalize(t.toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", " ").trim();
        for (String w : n.split(" ")) {
            if (w.length() >= 3) {
                p.add(w);
            }
        }
        return p;
    }
}
