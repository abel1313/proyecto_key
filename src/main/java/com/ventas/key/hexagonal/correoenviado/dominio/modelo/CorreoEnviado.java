package com.ventas.key.hexagonal.correoenviado.dominio.modelo;

import java.time.LocalDateTime;

/** Un correo que se intentó mandar. Nunca lleva el contenido. */
public record CorreoEnviado(LocalDateTime fecha, String destinatario, String asunto,
                            ResultadoDeCorreo resultado, String error) {

    private static final int LARGO_MAXIMO = 255;

    public CorreoEnviado {
        destinatario = recortado(destinatario == null ? "" : destinatario.trim());
        asunto = recortado(asunto == null ? "" : asunto);
        error = recortado(error);
    }

    private static String recortado(String texto) {
        return texto == null || texto.length() <= LARGO_MAXIMO ? texto : texto.substring(0, LARGO_MAXIMO);
    }
}
