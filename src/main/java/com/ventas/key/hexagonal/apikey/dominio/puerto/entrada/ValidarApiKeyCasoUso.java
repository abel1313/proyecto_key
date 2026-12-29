package com.ventas.key.hexagonal.apikey.dominio.puerto.entrada;

import com.ventas.key.hexagonal.apikey.dominio.modelo.ClaveAceptada;

public interface ValidarApiKeyCasoUso {
    /** Revisa la clave para esta petición o lanza {@code AccesoConApiKeyRechazadoException}. */
    ClaveAceptada validar(String claveEnClaro, String metodo, String ruta);

    /** Anota en la bitácora lo que la clave modificó o intentó sin permiso (R10). */
    void anotarResultado(ClaveAceptada clave, String metodo, String ruta, int codigoHttp);
}
