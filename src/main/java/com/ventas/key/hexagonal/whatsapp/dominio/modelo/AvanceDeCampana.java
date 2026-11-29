package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.math.BigDecimal;

/**
 * Cuánto lleva en la campaña el número de WhatsApp que escribe (regla R25). Se reconoce por ESE número, nunca por un nombre:
 * el bot no da el avance de otra persona.
 *
 * @param reconocido false = ese número todavía no tiene compras ni QR en la campaña
 * @param cumplio    ya llegó a la meta: solo entonces se le muestra el precio de campaña
 */
public record AvanceDeCampana(boolean reconocido, BigDecimal acumulado, BigDecimal meta, boolean cumplio) {

    public BigDecimal falta() {
        if (!reconocido || meta == null || meta.signum() <= 0) {
            return meta == null ? BigDecimal.ZERO : meta;
        }
        BigDecimal f = meta.subtract(acumulado);
        return f.signum() < 0 ? BigDecimal.ZERO : f;
    }
}
