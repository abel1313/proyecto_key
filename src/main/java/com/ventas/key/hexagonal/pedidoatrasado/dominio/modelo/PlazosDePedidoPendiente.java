package com.ventas.key.hexagonal.pedidoatrasado.dominio.modelo;

import java.time.LocalDate;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro.
 *
 * <p>Cuándo un pedido Pendiente está atrasado y cuándo se cancela solo (decisión del dueño, 2026-12-17; regla P-A1 de
 * {@code docs/162_VENTAS_Y_PEDIDOS_COMO_FUNCIONA.md}):
 * <ul>
 *   <li><b>A1 — Atrasado con fecha:</b> su fecha de recogida ya pasó (antes de hoy).</li>
 *   <li><b>A2 — Atrasado sin fecha:</b> no tiene fecha de recogida y se hizo hace N días o más (de fábrica
 *   {@value #DIAS_PARA_ATRASAR_SIN_FECHA_DE_FABRICA}).</li>
 *   <li><b>A3 — Solo aviso:</b> un pedido atrasado no se cancela; el dueño lo ve en el aviso y lo revisa.</li>
 *   <li><b>A4 — Cancelación de respaldo:</b> se cancela solo M meses después de su fecha de recogida, o de la fecha
 *   en que se hizo si no tiene fecha de recogida (de fábrica {@value #MESES_PARA_CANCELAR_DE_FABRICA}).</li>
 * </ul>
 * «Hoy» lo da quien llama, en hora de México. N y M los cambia el dueño en «⚙️ Reglas del negocio» (2026-12-22): quien
 * llama los lee de ahí y los pasa.
 */
public final class PlazosDePedidoPendiente {

    public static final int DIAS_PARA_ATRASAR_SIN_FECHA_DE_FABRICA = 2;
    public static final int MESES_PARA_CANCELAR_DE_FABRICA = 1;

    private PlazosDePedidoPendiente() {
    }

    /** A1: la fecha de recogida más reciente que ya cuenta como atrasada (ayer). */
    public static LocalDate ultimaRecogidaAtrasada(LocalDate hoy) {
        return hoy.minusDays(1);
    }

    /** A2: el día de registro más reciente con el que un pedido sin fecha ya cuenta como atrasado. */
    public static LocalDate ultimoRegistroAtrasadoSinFecha(LocalDate hoy, int diasParaAtrasarSinFecha) {
        return hoy.minusDays(diasParaAtrasarSinFecha);
    }

    /** A4: la fecha base (recogida, o registro si no tiene) más reciente con la que el pedido ya se cancela. */
    public static LocalDate ultimaFechaQueSeCancela(LocalDate hoy, int mesesParaCancelar) {
        return hoy.minusMonths(mesesParaCancelar);
    }

    /** A1 y A2 para un pedido Pendiente. */
    public static boolean estaAtrasado(LocalDate fechaRecogida, LocalDate fechaRegistro, LocalDate hoy,
                                       int diasParaAtrasarSinFecha) {
        if (fechaRecogida != null) {
            return !fechaRecogida.isAfter(ultimaRecogidaAtrasada(hoy));
        }
        return fechaRegistro != null && !fechaRegistro.isAfter(ultimoRegistroAtrasadoSinFecha(hoy, diasParaAtrasarSinFecha));
    }

    /** A4 para un pedido Pendiente. */
    public static boolean debeCancelarse(LocalDate fechaRecogida, LocalDate fechaRegistro, LocalDate hoy,
                                         int mesesParaCancelar) {
        LocalDate fechaBase = fechaRecogida != null ? fechaRecogida : fechaRegistro;
        return fechaBase != null && !fechaBase.isAfter(ultimaFechaQueSeCancela(hoy, mesesParaCancelar));
    }
}
