package com.ventas.key.hexagonal.pedidoatrasado.dominio.modelo;

import java.time.LocalDate;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro.
 *
 * <p>Cuándo un pedido Pendiente está atrasado y cuándo se cancela solo (decisión del dueño, 2026-12-17; regla P-A1 de
 * {@code docs/162_VENTAS_Y_PEDIDOS_COMO_FUNCIONA.md}):
 * <ul>
 *   <li><b>A1 — Atrasado con fecha:</b> su fecha de recogida ya pasó (antes de hoy).</li>
 *   <li><b>A2 — Atrasado sin fecha:</b> no tiene fecha de recogida y se hizo hace {@value #DIAS_PARA_ATRASAR_SIN_FECHA} días o más.</li>
 *   <li><b>A3 — Solo aviso:</b> un pedido atrasado no se cancela; el dueño lo ve en el aviso y lo revisa.</li>
 *   <li><b>A4 — Cancelación de respaldo:</b> se cancela solo {@value #MESES_PARA_CANCELAR} mes después de su fecha de
 *   recogida, o de la fecha en que se hizo si no tiene fecha de recogida.</li>
 * </ul>
 * «Hoy» lo da quien llama, en hora de México.
 */
public final class PlazosDePedidoPendiente {

    public static final int DIAS_PARA_ATRASAR_SIN_FECHA = 2;
    public static final int MESES_PARA_CANCELAR = 1;

    private PlazosDePedidoPendiente() {
    }

    /** A1: la fecha de recogida más reciente que ya cuenta como atrasada (ayer). */
    public static LocalDate ultimaRecogidaAtrasada(LocalDate hoy) {
        return hoy.minusDays(1);
    }

    /** A2: el día de registro más reciente con el que un pedido sin fecha ya cuenta como atrasado. */
    public static LocalDate ultimoRegistroAtrasadoSinFecha(LocalDate hoy) {
        return hoy.minusDays(DIAS_PARA_ATRASAR_SIN_FECHA);
    }

    /** A4: la fecha base (recogida, o registro si no tiene) más reciente con la que el pedido ya se cancela. */
    public static LocalDate ultimaFechaQueSeCancela(LocalDate hoy) {
        return hoy.minusMonths(MESES_PARA_CANCELAR);
    }

    /** A1 y A2 para un pedido Pendiente. */
    public static boolean estaAtrasado(LocalDate fechaRecogida, LocalDate fechaRegistro, LocalDate hoy) {
        if (fechaRecogida != null) {
            return !fechaRecogida.isAfter(ultimaRecogidaAtrasada(hoy));
        }
        return fechaRegistro != null && !fechaRegistro.isAfter(ultimoRegistroAtrasadoSinFecha(hoy));
    }

    /** A4 para un pedido Pendiente. */
    public static boolean debeCancelarse(LocalDate fechaRecogida, LocalDate fechaRegistro, LocalDate hoy) {
        LocalDate fechaBase = fechaRecogida != null ? fechaRecogida : fechaRegistro;
        return fechaBase != null && !fechaBase.isAfter(ultimaFechaQueSeCancela(hoy));
    }
}
