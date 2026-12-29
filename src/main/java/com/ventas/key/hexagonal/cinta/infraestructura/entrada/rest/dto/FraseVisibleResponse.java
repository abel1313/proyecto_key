package com.ventas.key.hexagonal.cinta.infraestructura.entrada.rest.dto;

import com.ventas.key.hexagonal.cinta.dominio.modelo.ArticuloEnPromocion;
import com.ventas.key.hexagonal.cinta.dominio.modelo.FraseVisible;
import com.ventas.key.hexagonal.cinta.dominio.modelo.PromocionVigente;
import com.ventas.key.hexagonal.cinta.dominio.modelo.ReglasDeLaCinta;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Una frase de {@code GET /v1/cinta/activos} (público). Conserva {@code id}, {@code texto}, {@code activo} y {@code orden} de antes; agrega
 * {@code explicacion} y {@code promocion} (esta última solo en frases ligadas). No lleva el nombre interno de la campaña ni del descuento.
 */
public record FraseVisibleResponse(Integer id, String texto, boolean activo, int orden, String explicacion, PromocionResponse promocion) {

    /** {@code tipo}: CAMPANA o DESCUENTO_POR_CANTIDAD. {@code articulosDeMas}: cuántos productos no se listan por ser muchos. */
    public record PromocionResponse(String tipo, LocalDate hasta, Integer piezasMinimas, List<ArticuloResponse> articulos, int articulosDeMas) {
    }

    public record ArticuloResponse(String nombre, BigDecimal precio) {
    }

    public static FraseVisibleResponse de(FraseVisible frase) {
        return new FraseVisibleResponse(frase.id(), frase.texto(), true, frase.orden(), frase.explicacion(), promocionDe(frase.promocion()));
    }

    private static PromocionResponse promocionDe(PromocionVigente promocion) {
        if (promocion == null) {
            return null;
        }
        List<ArticuloEnPromocion> todos = promocion.articulos();
        List<ArticuloResponse> mostrados = todos.stream()
                .limit(ReglasDeLaCinta.MAXIMO_DE_ARTICULOS_A_MOSTRAR)
                .map(a -> new ArticuloResponse(a.nombre(), a.precio()))
                .toList();
        return new PromocionResponse(promocion.tipo().name(), promocion.hasta(), promocion.piezasMinimas(), mostrados,
                todos.size() - mostrados.size());
    }
}
