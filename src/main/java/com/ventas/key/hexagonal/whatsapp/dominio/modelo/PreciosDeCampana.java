package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Los precios de campaña que aplican a UN cliente en el carrito (opción A del dueño, 2026-12-01): si ya cumplió la meta se le cobra (y se le
 * muestra tachado + precio de campaña); si no, se le cobra el precio de venta y solo se le avisa cuánto le saldría al cumplirla. Java puro.
 *
 * @param cumplio       ya llegó a la meta de la campaña: solo entonces se cobra el precio de campaña
 * @param meta          la meta (para el aviso «al cumplir tu meta de $…»); 0 = sin meta
 * @param porCodigoDeBarras código de barras (sin «#», en mayúsculas) → precio de campaña
 * @param acumulado     lo que ya pagó en la campaña (sin contar el carrito de ahora)
 */
public record PreciosDeCampana(boolean cumplio, BigDecimal meta, Map<String, Double> porCodigoDeBarras, BigDecimal acumulado,
                               Map<Integer, Double> precioDeGrupoPorArticulo) {

    public PreciosDeCampana {
        porCodigoDeBarras = porCodigoDeBarras == null ? Map.of() : Map.copyOf(porCodigoDeBarras);
        acumulado = acumulado == null ? BigDecimal.ZERO : acumulado;
        precioDeGrupoPorArticulo = precioDeGrupoPorArticulo == null ? Map.of() : Map.copyOf(precioDeGrupoPorArticulo);
    }

    /** Sin precios de grupo. */
    public PreciosDeCampana(boolean cumplio, BigDecimal meta, Map<String, Double> porCodigoDeBarras, BigDecimal acumulado) {
        this(cumplio, meta, porCodigoDeBarras, acumulado, Map.of());
    }

    /** Con los precios de grupo (por cantidad) que ya le tocan en su carrito: artículo → precio por pieza. No dependen de la meta. */
    public PreciosDeCampana conPreciosDeGrupo(Map<Integer, Double> grupos) {
        return new PreciosDeCampana(cumplio, meta, porCodigoDeBarras, acumulado, grupos);
    }

    /** El precio de grupo de ese artículo SOLO si es más bajo que el que lleva; si no, null. */
    public Double grupoMenorQue(int articuloId, double precioActual) {
        Double p = precioDeGrupoPorArticulo.get(articuloId);
        return p != null && p > 0 && p < precioActual ? p : null;
    }

    /** Sin el acumulado (ya pagado en la campaña). */
    public PreciosDeCampana(boolean cumplio, BigDecimal meta, Map<String, Double> porCodigoDeBarras) {
        this(cumplio, meta, porCodigoDeBarras, BigDecimal.ZERO);
    }

    /**
     * La misma regla del servicio de ventas: llega a la meta si lo ya pagado MÁS lo que lleva en este pedido sin juguetes de la campaña
     * suma la meta o más (meta 0 = sin meta). El carrito cuenta aunque lo que lo haga pasar la meta no sea un producto de campaña.
     */
    public boolean cumplioCon(double ticketSinJuguetes) {
        if (meta == null || meta.signum() <= 0) {
            return false;
        }
        return acumulado.add(BigDecimal.valueOf(ticketSinJuguetes)).compareTo(meta) >= 0;
    }

    public PreciosDeCampana conCumplio(boolean cumplio) {
        return new PreciosDeCampana(cumplio, meta, porCodigoDeBarras, acumulado, precioDeGrupoPorArticulo);
    }

    public static String normalizar(String codigo) {
        return codigo == null ? "" : codigo.trim().replaceAll("#+$", "").toUpperCase(java.util.Locale.ROOT);
    }

    /** ¿Ese artículo está en la campaña vigente (tenga o no precio más bajo para este cliente)? */
    public boolean esDeLaCampana(String codigoBarras) {
        return porCodigoDeBarras.containsKey(normalizar(codigoBarras));
    }

    /** El precio de campaña de ese artículo SOLO si es más bajo que el que lleva; si no, null. */
    public Double menorQue(String codigoBarras, double precioActual) {
        Double p = porCodigoDeBarras.get(normalizar(codigoBarras));
        return p != null && p > 0 && p < precioActual ? p : null;
    }
}
