package com.ventas.key.hexagonal.apikey.dominio.modelo;

import com.ventas.key.hexagonal.apikey.dominio.excepcion.ApiKeyNoValeException;

/** Qué puede hacer una clave (R3). Si no se dice, queda en solo lectura. */
public enum ModoDeApiKey {
    SOLO_LECTURA, LECTURA_Y_ESCRITURA;

    public static ModoDeApiKey de(String texto) {
        if (texto == null || texto.isBlank()) {
            return SOLO_LECTURA;
        }
        for (ModoDeApiKey modo : values()) {
            if (modo.name().equals(texto.trim())) {
                return modo;
            }
        }
        throw new ApiKeyNoValeException("El modo tiene que ser SOLO_LECTURA o LECTURA_Y_ESCRITURA");
    }
}
