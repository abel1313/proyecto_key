package com.ventas.key.hexagonal.cinta.dominio.modelo;

/**
 * [Hexagonal: Domain] Java puro. Una frase de la cinta de anuncios, con su explicación opcional (la que ve el cliente al darle clic) y la
 * promoción de la que depende, si depende de alguna.
 */
public record FraseDeCinta(Integer id, String texto, boolean encendida, int orden, String explicacion, LigaDeFrase liga) {

    public FraseDeCinta {
        texto = texto == null ? null : texto.trim();
        explicacion = explicacion == null || explicacion.isBlank() ? null : explicacion.strip();
        liga = liga == null ? LigaDeFrase.NINGUNA : liga;
    }
}
