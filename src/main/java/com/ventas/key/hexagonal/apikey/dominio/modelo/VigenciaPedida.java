package com.ventas.key.hexagonal.apikey.dominio.modelo;

import com.ventas.key.hexagonal.apikey.dominio.excepcion.ApiKeyNoValeException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Cuánto tiempo se pide para una clave (R7). Una clave sirve hasta las 23:59:59 del día en que
 * vence; {@code null} = nunca vence.
 */
public record VigenciaPedida(Plazo plazo, LocalDate fecha) {

    public enum Plazo { DIAS_30, DIAS_90, ANIO_1, FECHA, NUNCA }

    private static final LocalTime FIN_DEL_DIA = LocalTime.of(23, 59, 59);

    /** Al generar, sin decir nada, son 90 días. */
    public static VigenciaPedida alGenerar(String plazo, LocalDate fecha) {
        return plazo == null || plazo.isBlank() ? new VigenciaPedida(Plazo.DIAS_90, null) : de(plazo, fecha);
    }

    public static VigenciaPedida de(String plazo, LocalDate fecha) {
        for (Plazo posible : Plazo.values()) {
            if (posible.name().equals(plazo == null ? "" : plazo.trim())) {
                return new VigenciaPedida(posible, fecha);
            }
        }
        throw new ApiKeyNoValeException("La vigencia tiene que ser DIAS_30, DIAS_90, ANIO_1, FECHA o NUNCA");
    }

    /** Vencimiento de una clave nueva. */
    public LocalDateTime venceDesde(LocalDateTime ahora) {
        return venceContandoDesde(ahora.toLocalDate(), ahora.toLocalDate());
    }

    /**
     * Dar más tiempo: si sigue vigente se suma a su vencimiento; si ya venció o nunca vencía, se
     * cuenta desde hoy.
     */
    public LocalDateTime venceAlDarMasTiempo(LocalDateTime venceActual, LocalDateTime ahora) {
        boolean sigueVigente = venceActual != null && venceActual.isAfter(ahora);
        LocalDate desde = sigueVigente ? venceActual.toLocalDate() : ahora.toLocalDate();
        return venceContandoDesde(desde, ahora.toLocalDate());
    }

    private LocalDateTime venceContandoDesde(LocalDate desde, LocalDate hoy) {
        return switch (plazo) {
            case DIAS_30 -> desde.plusDays(30).atTime(FIN_DEL_DIA);
            case DIAS_90 -> desde.plusDays(90).atTime(FIN_DEL_DIA);
            case ANIO_1 -> desde.plusYears(1).atTime(FIN_DEL_DIA);
            case FECHA -> fechaElegida(hoy).atTime(FIN_DEL_DIA);
            case NUNCA -> null;
        };
    }

    private LocalDate fechaElegida(LocalDate hoy) {
        if (fecha == null) {
            throw new ApiKeyNoValeException("Falta la fecha de vencimiento");
        }
        if (!fecha.isAfter(hoy)) {
            throw new ApiKeyNoValeException("La fecha de vencimiento tiene que ser futura");
        }
        return fecha;
    }
}
