package com.ventas.key.hexagonal.correoenviado.dominio.modelo;

import com.ventas.key.hexagonal.correoenviado.dominio.excepcion.FiltroDeCorreosNoValeException;

import java.time.LocalDate;

/** Qué correos se piden. Todo es opcional; {@code buscar} pide 3 letras o más. */
public record FiltroDeCorreos(String buscar, LocalDate desde, LocalDate hasta, ResultadoDeCorreo resultado,
                              int pagina, int tamano) {

    private static final int LETRAS_MINIMAS = 3;
    private static final int TAMANO_DE_SIEMPRE = 20;
    private static final int TAMANO_MAXIMO = 50;

    public static FiltroDeCorreos de(String buscar, LocalDate desde, LocalDate hasta, String resultado,
                                     Integer pagina, Integer tamano) {
        String texto = buscar == null || buscar.isBlank() ? null : buscar.trim();
        if (texto != null && texto.length() < LETRAS_MINIMAS) {
            throw new FiltroDeCorreosNoValeException("Escribe al menos 3 letras para buscar");
        }
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new FiltroDeCorreosNoValeException("La fecha «desde» no puede ser después de «hasta»");
        }
        int cuantos = tamano == null ? TAMANO_DE_SIEMPRE : Math.min(Math.max(1, tamano), TAMANO_MAXIMO);
        return new FiltroDeCorreos(texto, desde, hasta, resultadoDe(resultado),
                pagina == null ? 0 : Math.max(0, pagina), cuantos);
    }

    private static ResultadoDeCorreo resultadoDe(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        for (ResultadoDeCorreo posible : ResultadoDeCorreo.values()) {
            if (posible.name().equals(texto.trim())) {
                return posible;
            }
        }
        throw new FiltroDeCorreosNoValeException("El resultado tiene que ser ENVIADO o FALLO");
    }
}
