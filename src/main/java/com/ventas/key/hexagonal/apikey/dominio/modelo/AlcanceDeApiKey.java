package com.ventas.key.hexagonal.apikey.dominio.modelo;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Hasta dónde llega una clave, antes de mirar los permisos de su perfil (R3, R4, R5). La ruta llega
 * sin el contexto {@code /mis-productos}.
 */
public final class AlcanceDeApiKey {

    /** A estas no entra ninguna clave, ni para consultar. */
    private static final Set<String> PROHIBIDAS = Set.of("/v1/api-keys", "/v1/auth");

    /** Estas se pueden consultar, pero ninguna clave las cambia: así no se da más permisos. */
    private static final Set<String> SIN_CAMBIOS = Set.of("/v1/usuarios", "/v1/roles", "/v1/menu", "/v1/submenu");

    /** {@code GET} que sí modifican algo (R4). Al agregar uno nuevo, se apunta aquí. */
    private static final Pattern CONSULTAS_QUE_MODIFICAN = Pattern.compile(
            "/v1/imagenes/(v3/)?cache/.*|/v1/pagos-tarjeta/\\d+|/v1/mp/estado/.*");

    private static final Pattern CHAT_TIENDA = Pattern.compile("/v1/chatbot/mensaje");
    private static final Pattern CONTESTAR_WHATSAPP = Pattern.compile("/v1/whatsapp/conversaciones/\\d+/responder");

    private AlcanceDeApiKey() {
    }

    public static boolean esConsulta(String metodo, String ruta) {
        boolean deLeer = "GET".equals(metodo) || "HEAD".equals(metodo);
        return deLeer && !CONSULTAS_QUE_MODIFICAN.matcher(sinDiagonalFinal(ruta)).matches();
    }

    public static boolean prohibidaParaTodaClave(String metodo, String ruta) {
        String limpia = sinDiagonalFinal(ruta);
        if (PROHIBIDAS.stream().anyMatch(base -> esDe(limpia, base))) {
            return true;
        }
        boolean cambia = !"GET".equals(metodo) && !"HEAD".equals(metodo) && !"OPTIONS".equals(metodo);
        return cambia && SIN_CAMBIOS.stream().anyMatch(base -> esDe(limpia, base));
    }

    public static boolean soloLecturaLoPermite(String metodo, String ruta, Set<PermisoExtra> extras) {
        if (esConsulta(metodo, ruta)) {
            return true;
        }
        if (!"POST".equals(metodo)) {
            return false;
        }
        String limpia = sinDiagonalFinal(ruta);
        return extras.contains(PermisoExtra.CHAT_TIENDA) && CHAT_TIENDA.matcher(limpia).matches()
                || extras.contains(PermisoExtra.CONTESTAR_WHATSAPP) && CONTESTAR_WHATSAPP.matcher(limpia).matches();
    }

    private static boolean esDe(String ruta, String base) {
        return ruta.equals(base) || ruta.startsWith(base + "/");
    }

    private static String sinDiagonalFinal(String ruta) {
        String limpia = ruta == null ? "" : ruta;
        while (limpia.length() > 1 && limpia.endsWith("/")) {
            limpia = limpia.substring(0, limpia.length() - 1);
        }
        return limpia;
    }
}
