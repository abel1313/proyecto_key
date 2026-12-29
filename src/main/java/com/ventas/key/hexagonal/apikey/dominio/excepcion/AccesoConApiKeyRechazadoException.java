package com.ventas.key.hexagonal.apikey.dominio.excepcion;

/** Una petición con clave que no pasa (401, 403 o 429). */
public class AccesoConApiKeyRechazadoException extends RuntimeException {

    private final int codigoHttp;

    private AccesoConApiKeyRechazadoException(int codigoHttp, String mensaje) {
        super(mensaje);
        this.codigoHttp = codigoHttp;
    }

    public int codigoHttp() {
        return codigoHttp;
    }

    /** R8: el mismo mensaje para inventada, vencida o revocada. */
    public static AccesoConApiKeyRechazadoException claveNoValida() {
        return new AccesoConApiKeyRechazadoException(401, "Clave de API no válida");
    }

    public static AccesoConApiKeyRechazadoException soloLectura() {
        return new AccesoConApiKeyRechazadoException(403, "Esta clave es de solo lectura");
    }

    public static AccesoConApiKeyRechazadoException rutaProhibida() {
        return new AccesoConApiKeyRechazadoException(403, "Una API key no puede entrar aquí");
    }

    public static AccesoConApiKeyRechazadoException demasiadasPeticiones() {
        return new AccesoConApiKeyRechazadoException(429, "Demasiadas peticiones. Espera un minuto.");
    }
}
