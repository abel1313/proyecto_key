package com.ventas.key.hexagonal.devolucion.dominio.puerto.entrada;

import com.ventas.key.hexagonal.devolucion.dominio.modelo.PiezasADevolver;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.ResultadoDevolucion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Devolver piezas de un pedido ya cobrado (R-G2). */
public interface DevolverArticulosCasoUso {

    /**
     * Las piezas buenas vuelven al stock, las dañadas se anotan como pérdida a lo que costaron; el pedido y su venta bajan,
     * el precio por cantidad se recalcula y el dinero que sobra se regresa o queda a favor ({@code destinoDinero}: REGRESARLO,
     * DEJARLO_A_FAVOR o vacío = a favor).
     */
    ResultadoDevolucion devolver(int pedidoId, List<PiezasADevolver> piezas, String nota, String destinoDinero, Integer usuarioId);

    /** Lo que se perdió por piezas dañadas, por día de la devolución. Vacío si el ambiente no tiene la tabla. */
    Map<LocalDate, BigDecimal> perdidaPorDia(LocalDate desde, LocalDate hasta);
}
