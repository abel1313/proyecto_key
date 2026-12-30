package com.ventas.key.hexagonal.apikey.dominio.modelo;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** La clave en claro (R1, R2): {@code nj_} + 32 bytes al azar. Solo existe mientras se entrega. */
public record ClaveSecreta(String enClaro) {

    private static final String PREFIJO = "nj_";
    private static final SecureRandom AZAR = new SecureRandom();

    public static ClaveSecreta generar() {
        byte[] bytes = new byte[32];
        AZAR.nextBytes(bytes);
        return new ClaveSecreta(PREFIJO + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }

    public String sha256() {
        try {
            byte[] huella = MessageDigest.getInstance("SHA-256").digest(enClaro.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(huella);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Java sin SHA-256", e);
        }
    }

    public String ultimos4() {
        return enClaro.substring(enClaro.length() - 4);
    }

    /** Para que nunca termine en un log por accidente. */
    @Override
    public String toString() {
        return "ClaveSecreta[oculta]";
    }
}
