package com.ventas.key.hexagonal.apikey.dominio.modelo;

import java.time.LocalDateTime;

/**
 * Un renglón de la bitácora (R10). {@code usuarioId} es {@code null} cuando lo hizo la propia clave.
 * Nunca lleva cuerpo ni parámetros.
 */
public record RegistroDeBitacora(int apiKeyId, LocalDateTime fecha, MovimientoDeApiKey movimiento,
                                 Integer usuarioId, String metodo, String ruta, Integer codigoHttp) {

    private static final int LARGO_DE_RUTA = 200;

    public RegistroDeBitacora {
        if (ruta != null && ruta.length() > LARGO_DE_RUTA) {
            ruta = ruta.substring(0, LARGO_DE_RUTA);
        }
    }

    public static RegistroDeBitacora delAdministrador(int apiKeyId, MovimientoDeApiKey movimiento, int usuarioId,
                                                      LocalDateTime ahora) {
        return new RegistroDeBitacora(apiKeyId, ahora, movimiento, usuarioId, null, null, null);
    }

    public static RegistroDeBitacora deLaClave(int apiKeyId, MovimientoDeApiKey movimiento, String metodo,
                                               String ruta, int codigoHttp, LocalDateTime ahora) {
        return new RegistroDeBitacora(apiKeyId, ahora, movimiento, null, metodo, ruta, codigoHttp);
    }
}
