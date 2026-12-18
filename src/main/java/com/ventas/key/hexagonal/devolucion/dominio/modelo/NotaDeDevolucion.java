package com.ventas.key.hexagonal.devolucion.dominio.modelo;

import com.ventas.key.hexagonal.devolucion.dominio.excepcion.DevolucionException;

import java.util.regex.Pattern;

/** Por qué regresa el cliente las piezas (opcional, hasta 200 letras, sin código: regla del 2026-12-16). */
public record NotaDeDevolucion(String texto) {

    public static final int MAXIMO = 200;

    /** Una etiqueta HTML o un enlace {@code javascript:}: la misma regla que el resto del back. */
    private static final Pattern ETIQUETA_O_SCRIPT = Pattern.compile("<\\s*[a-zA-Z!/?]|javascript\\s*:", Pattern.CASE_INSENSITIVE);
    /** Caracteres de control, menos salto de línea y tabulador. */
    private static final Pattern CARACTER_DE_CONTROL = Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]");

    public static NotaDeDevolucion de(String escrita) {
        String limpia = escrita == null ? "" : escrita.trim();
        if (limpia.length() > MAXIMO) {
            throw new DevolucionException("La nota de la devolución es de hasta " + MAXIMO + " letras");
        }
        if (ETIQUETA_O_SCRIPT.matcher(limpia).find() || CARACTER_DE_CONTROL.matcher(limpia).find()) {
            throw new DevolucionException("La nota no puede llevar código. Escribe solo el texto.");
        }
        return new NotaDeDevolucion(limpia.isEmpty() ? null : limpia);
    }
}
