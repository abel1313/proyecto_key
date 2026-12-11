package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.util.List;

/**
 * Lo que dice la base de un artículo sobre cómo es (color, talla, presentación, marca y descripción). Sirve para que el sistema compruebe
 * si el artículo que mostró cumple lo que el cliente pide («pero en azul») en vez de preguntarlo a ciegas.
 */
public record DetalleDelArticulo(String color, String talla, String presentacion, String marca, String descripcion) {

    /** Todo lo que dice el artículo de sí mismo, en un solo texto, para buscar palabras dentro. */
    public String textoParaComparar() {
        StringBuilder texto = new StringBuilder();
        for (String parte : new String[]{color, talla, presentacion, marca, descripcion}) {
            if (parte != null && !parte.isBlank()) {
                texto.append(parte).append(' ');
            }
        }
        return texto.toString();
    }

    /** ¿Aparecen TODAS esas palabras (sin acentos ni mayúsculas) en el color, la talla, la presentación, la marca o la descripción? */
    public boolean mencionaTodas(List<String> palabras) {
        return LecturaDeCompra.tieneTodasLasPalabras(palabras, textoParaComparar());
    }
}
