package com.ventas.key.hexagonal.cortecaja.dominio.modelo;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Set;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro.
 *
 * <p>R7 (2026-12-20): cuánto se toma como ya pagado de un pedido en el corte.
 * <ul>
 *   <li>Apartado e Ir pagando se pagan con abonos: cuenta lo que dice el pedido ({@code total_pagado}).</li>
 *   <li>Un pedido de contado que ya se cobró (estado {@code Entregado}) está pagado completo, aunque su {@code total_pagado}
 *       diga 0: el cobro desde Mis pedidos (💵 Cobrar) y el de tarjeta crean la venta y dejan {@code total_pagado} en 0.
 *       Sin esta regla esos pedidos salían en el corte como «por cobrar» el total completo.</li>
 *   <li>Un contado que todavía no se cobra debe todo lo que no se haya pagado.</li>
 * </ul>
 */
public final class LoPagadoDelPedido {

    private static final Set<String> TIPOS_QUE_SE_PAGAN_CON_ABONOS = Set.of("APARTADO", "FIADO");

    private LoPagadoDelPedido() {
    }

    /**
     * @param tipoDelPedido  {@code APARTADO}, {@code FIADO} o el de contado (puede venir vacío)
     * @param estadoDelPedido el estado guardado en el pedido
     * @param totalDelPedido  lo que vale el pedido
     * @param pagadoGuardado  el {@code total_pagado} del pedido
     * @return lo que se toma como pagado para el corte
     */
    public static BigDecimal segun(String tipoDelPedido, String estadoDelPedido, BigDecimal totalDelPedido, BigDecimal pagadoGuardado) {
        BigDecimal pagado = pagadoGuardado == null ? BigDecimal.ZERO : pagadoGuardado;
        if (esDeContadoYaCobrado(tipoDelPedido, estadoDelPedido) && totalDelPedido != null && totalDelPedido.compareTo(pagado) > 0) {
            return totalDelPedido;
        }
        return pagado;
    }

    private static boolean esDeContadoYaCobrado(String tipoDelPedido, String estadoDelPedido) {
        boolean seCobraConAbonos = tipoDelPedido != null
                && TIPOS_QUE_SE_PAGAN_CON_ABONOS.contains(tipoDelPedido.trim().toUpperCase(Locale.ROOT));
        return !seCobraConAbonos && "entregado".equalsIgnoreCase(estadoDelPedido == null ? "" : estadoDelPedido.trim());
    }
}
