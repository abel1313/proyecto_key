package com.ventas.key.hexagonal.busqueda.dominio.modelo;

import com.ventas.key.hexagonal.busqueda.dominio.excepcion.BusquedaNoValidaException;

import java.util.regex.Pattern;

/**
 * Lo que alguien escribió en un buscador, ya revisado. Las reglas están en el README de
 * {@code hexagonal/busqueda}. Se crea con {@link #de(String)}, que rechaza lo que no cumple.
 */
public final class TextoDeBusqueda {

    public static final int LARGO_MAXIMO = 100;

    static final String MENSAJE_MUY_LARGO = "La búsqueda no puede pasar de " + LARGO_MAXIMO + " caracteres.";
    static final String MENSAJE_CARACTERES_DE_CONTROL = "La búsqueda tiene caracteres no permitidos. Escribe solo el nombre o el código.";
    static final String MENSAJE_CON_CODIGO = "La búsqueda no puede llevar código. Escribe solo el nombre o el código.";

    private static final Pattern CARACTER_DE_CONTROL = Pattern.compile("\\p{Cntrl}");
    private static final Pattern ETIQUETA_O_SCRIPT = Pattern.compile("<\\s*[a-zA-Z!/?]|javascript\\s*:", Pattern.CASE_INSENSITIVE);

    private final String textoSinEspaciosEnLosExtremos;

    private TextoDeBusqueda(String textoSinEspaciosEnLosExtremos) {
        this.textoSinEspaciosEnLosExtremos = textoSinEspaciosEnLosExtremos;
    }

    public static TextoDeBusqueda de(String textoEscrito) {
        String textoRecortado = textoEscrito == null ? "" : textoEscrito.strip();
        if (textoRecortado.length() > LARGO_MAXIMO) {
            throw new BusquedaNoValidaException(MENSAJE_MUY_LARGO);
        }
        if (CARACTER_DE_CONTROL.matcher(textoRecortado).find()) {
            throw new BusquedaNoValidaException(MENSAJE_CARACTERES_DE_CONTROL);
        }
        if (ETIQUETA_O_SCRIPT.matcher(textoRecortado).find()) {
            throw new BusquedaNoValidaException(MENSAJE_CON_CODIGO);
        }
        return new TextoDeBusqueda(textoRecortado);
    }

    public boolean estaVacio() {
        return textoSinEspaciosEnLosExtremos.isEmpty();
    }

    /** El texto sin espacios en los extremos; "" si no se escribió nada. */
    public String valor() {
        return textoSinEspaciosEnLosExtremos;
    }

    /** El texto o {@code null} si no se escribió nada: así las consultas con "IS NULL" no filtran. */
    public String valorONulo() {
        return estaVacio() ? null : textoSinEspaciosEnLosExtremos;
    }

    /**
     * El texto con "\", "%" y "_" escapados para que un LIKE de MySQL los tome como letras y no como
     * comodines (MySQL usa "\" como escape del LIKE por omisión). {@code null} si no se escribió nada.
     */
    public String paraLike() {
        if (estaVacio()) {
            return null;
        }
        return textoSinEspaciosEnLosExtremos.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
