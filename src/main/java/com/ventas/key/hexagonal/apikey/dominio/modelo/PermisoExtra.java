package com.ventas.key.hexagonal.apikey.dominio.modelo;

import com.ventas.key.hexagonal.apikey.dominio.excepcion.ApiKeyNoValeException;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

/** Lo único que una clave de solo lectura puede hacer además de consultar (R3). */
public enum PermisoExtra {
    CHAT_TIENDA, CONTESTAR_WHATSAPP;

    public static Set<PermisoExtra> de(Collection<String> textos) {
        Set<PermisoExtra> permisos = EnumSet.noneOf(PermisoExtra.class);
        if (textos == null) {
            return permisos;
        }
        for (String texto : textos) {
            permisos.add(deUno(texto));
        }
        return permisos;
    }

    private static PermisoExtra deUno(String texto) {
        for (PermisoExtra permiso : values()) {
            if (permiso.name().equals(texto == null ? "" : texto.trim())) {
                return permiso;
            }
        }
        throw new ApiKeyNoValeException("Los permisos extra son CHAT_TIENDA y CONTESTAR_WHATSAPP");
    }
}
