package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.math.BigDecimal;

/**
 * Fase D — Lo que el pedido debe llevar de la campaña: lo que el cliente ya tenía PAGADO, la meta y si con ESTE pedido ya la cumple.
 * Va solo en el correo/ticket y en las observaciones del pedido (nunca en el chat: son datos sensibles).
 *
 * @param acumulado           lo ya pagado en la campaña antes de este pedido
 * @param cumpleConEstePedido lo ya pagado + este pedido (sin los juguetes de la campaña) llega a la meta
 */
public record AvanceEnCampana(BigDecimal acumulado, BigDecimal meta, boolean cumpleConEstePedido) {

    public AvanceEnCampana {
        acumulado = acumulado == null ? BigDecimal.ZERO : acumulado;
        meta = meta == null ? BigDecimal.ZERO : meta;
    }

    /** Lo que le falta de la meta contando solo lo ya pagado. */
    public BigDecimal falta() {
        BigDecimal f = meta.subtract(acumulado);
        return f.signum() < 0 ? BigDecimal.ZERO : f;
    }

    public boolean hayMeta() {
        return meta.signum() > 0;
    }

    /** «Campaña: lleva $200 pagado de la meta de $1,000 (le faltan $800); con este pedido todavía no la cumple.» */
    public String texto() {
        return "Campaña: lleva " + TextosDePedido.dinero(acumulado.doubleValue()) + " pagado de la meta de "
                + TextosDePedido.dinero(meta.doubleValue()) + " (le faltan " + TextosDePedido.dinero(falta().doubleValue()) + "); con este pedido "
                + (cumpleConEstePedido ? "ya cumple la meta" : "todavía no la cumple");
    }
}
