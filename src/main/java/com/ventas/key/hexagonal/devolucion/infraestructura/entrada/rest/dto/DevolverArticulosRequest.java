package com.ventas.key.hexagonal.devolucion.infraestructura.entrada.rest.dto;

import java.util.List;

/**
 * Lo que manda el diálogo «Devolver artículos». {@code destinoDinero}: REGRESARLO, DEJARLO_A_FAVOR o vacío (= a favor).
 * Cada línea: {@code detalleId} de la línea del pedido, piezas {@code buenas} (vuelven al stock) y {@code danadas} (pérdida).
 */
public record DevolverArticulosRequest(List<Linea> lineas, String nota, String destinoDinero) {

    public record Linea(Integer detalleId, Integer buenas, Integer danadas) {
    }
}
