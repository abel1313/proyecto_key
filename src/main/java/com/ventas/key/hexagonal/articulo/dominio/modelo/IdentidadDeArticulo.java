package com.ventas.key.hexagonal.articulo.dominio.modelo;

import java.util.Locale;

/**
 * Lo que hace que un articulo sea "ese" articulo dentro de su producto (R6).
 *
 * <p>[Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>Dos articulos del mismo producto son el mismo cuando coinciden en todos sus datos propios:
 * talla, color, marca, presentacion, contenido neto y descripcion. Se comparan sin importar
 * mayusculas ni espacios de sobra, porque «Azul» y «AZUL » son el mismo color para quien compra.
 *
 * <p>La descripcion entra a proposito: hay bolsas que solo se distinguen por el diseño escrito en
 * la descripcion, y bloquearlas seria perder un alta real (mismo criterio conservador que R1).
 */
public record IdentidadDeArticulo(
        String talla,
        String color,
        String marca,
        String presentacion,
        String contenidoNeto,
        String descripcion) {

    public IdentidadDeArticulo {
        talla = normalizar(talla);
        color = normalizar(color);
        marca = normalizar(marca);
        presentacion = normalizar(presentacion);
        contenidoNeto = normalizar(contenidoNeto);
        descripcion = normalizar(descripcion);
    }

    /** Como se le muestra a una persona: los datos que tiene, separados por « · ». */
    public String paraMostrar() {
        StringBuilder textoVisible = new StringBuilder();
        for (String datoPropio : new String[] {color, talla, marca, presentacion, contenidoNeto}) {
            if (!datoPropio.isEmpty()) {
                if (textoVisible.length() > 0) textoVisible.append(" · ");
                textoVisible.append(datoPropio.toUpperCase(Locale.ROOT));
            }
        }
        return textoVisible.length() > 0 ? textoVisible.toString() : "sin talla ni color";
    }

    private static String normalizar(String valor) {
        return valor == null ? "" : valor.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
