package com.ventas.key.hexagonal.cinta.infraestructura.entrada.rest.dto;

import com.ventas.key.hexagonal.cinta.dominio.modelo.PromocionParaLigar;

/** Una opción de {@code GET /v1/cinta/promociones-para-ligar} (solo quien administra la cinta). */
public record PromocionParaLigarResponse(String tipo, int id, String nombre, boolean activaHoy) {

    public static PromocionParaLigarResponse de(PromocionParaLigar promocion) {
        return new PromocionParaLigarResponse(promocion.tipo().name(), promocion.id(), promocion.nombre(), promocion.activaHoy());
    }
}
