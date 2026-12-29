package com.ventas.key.hexagonal.comisionterminal.dominio.modelo;

import java.text.Normalizer;
import java.util.Locale;

/**
 * [Clean: Entity] Lo que se queda la terminal de tarjeta de una venta (2026-12-19, pedido del dueño).
 *
 * <ul>
 *   <li>Efectivo y transferencia (también escrita «trasferencia») no pasan por la terminal: comisión 0, aunque su fila del
 *       catálogo tenga una tarifa enlazada (en QA el efectivo traía tarifa y una venta de $450 en efectivo perdía $87.75).</li>
 *   <li>Con tarjeta la terminal cobra su tarifa y, encima, el IVA de esa tarifa: 3.5 % de tarifa con 16 % de IVA son
 *       3.5 × 1.16 = 4.06 % del precio. Antes se sumaba 3.5 + 16 = 19.5 % del precio.</li>
 * </ul>
 * Sin Spring ni JPA: recibe el nombre de la forma de pago y los porcentajes tal como vienen del catálogo.
 */
public final class ComisionDeTerminal {

    private ComisionDeTerminal() {
    }

    /** Efectivo y transferencia no pasan por la terminal (sin importar mayúsculas, espacios ni acentos). */
    public static boolean formaDePagoSinTerminal(String formaDePago) {
        if (formaDePago == null) {
            return false;
        }
        String formaSinAcentos = Normalizer.normalize(formaDePago.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        // «Trasferencia» (sin la n) es como está dada de alta en la base: se aceptan las dos escrituras.
        return formaSinAcentos.equals("efectivo") || formaSinAcentos.startsWith("transferencia")
                || formaSinAcentos.startsWith("trasferencia");
    }

    /**
     * Porcentaje del precio que se queda la terminal: la tarifa más el IVA de esa tarifa. 0 para efectivo y transferencia,
     * y 0 si no hay tarifa. Una tarifa sin IVA cuenta el IVA como 0.
     */
    public static double porcentajeDelPrecio(String formaDePago, Double tarifaPct, Double ivaDeLaTarifaPct) {
        if (formaDePagoSinTerminal(formaDePago) || tarifaPct == null || tarifaPct <= 0) {
            return 0.0;
        }
        double iva = ivaDeLaTarifaPct == null ? 0.0 : ivaDeLaTarifaPct;
        return tarifaPct * (1 + iva / 100.0);
    }

    /** Pesos que se queda la terminal de lo cobrado, con el porcentaje de {@link #porcentajeDelPrecio}. */
    public static double pesosDe(double cobrado, double porcentajeDelPrecio) {
        return cobrado * porcentajeDelPrecio / 100.0;
    }
}
