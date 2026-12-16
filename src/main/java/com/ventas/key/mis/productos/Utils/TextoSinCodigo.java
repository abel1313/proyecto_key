package com.ventas.key.mis.productos.Utils;

import java.util.regex.Pattern;

import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;

/**
 * Regla de los textos que se escriben a mano en el catálogo (producto y artículo): no llevan
 * código. Una etiqueta HTML ({@code <b>}, {@code <script>}, {@code </x>}, {@code <!--}) o un
 * enlace {@code javascript:} se rechaza; un {@code <3} o un {@code 2 < 3} sí pasan. Es la misma
 * regla que el buscador, las campañas y los grupos de precio.
 *
 * <p>QA 2026-12-16: nació en el alta de producto y se movió aquí cuando la segunda vuelta de
 * Agregar artículo encontró que la presentación, la marca, el contenido y la descripción del
 * artículo guardaban {@code <script>}. El front los muestra como texto, pero el catálogo, el
 * chatbot y las publicaciones en redes también leen estos campos.
 */
public final class TextoSinCodigo {

    private static final Pattern ETIQUETA_O_SCRIPT =
            Pattern.compile("<\\s*[a-zA-Z!/?]|javascript\\s*:", Pattern.CASE_INSENSITIVE);
    /** Caracteres de control que no se escriben con el teclado; los saltos de línea y el tabulador sí se dejan (la descripción puede llevarlos). */
    private static final Pattern CARACTER_DE_CONTROL_SIN_SALTOS =
            Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]");

    private TextoSinCodigo() {}

    /**
     * Lanza {@link ExceptionErrorInesperado} (400) si el texto lleva código o caracteres de control.
     * Vacío o null pasa.
     *
     * @param queCampo    cómo se llama el campo al inicio del mensaje, ej. «La marca»
     * @param queEscribir qué sí se puede escribir, ej. «la marca»
     */
    public static void rechazarSiLlevaCodigo(String texto, String queCampo, String queEscribir) {
        if (texto == null || texto.isEmpty()) {
            return;
        }
        if (CARACTER_DE_CONTROL_SIN_SALTOS.matcher(texto).find()) {
            throw new ExceptionErrorInesperado(queCampo + " tiene caracteres no permitidos.");
        }
        if (ETIQUETA_O_SCRIPT.matcher(texto).find()) {
            throw new ExceptionErrorInesperado(queCampo + " no puede llevar código. Escribe solo " + queEscribir + ".");
        }
    }
}
