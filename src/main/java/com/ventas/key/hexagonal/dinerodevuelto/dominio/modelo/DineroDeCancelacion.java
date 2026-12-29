package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

import java.math.BigDecimal;

/**
 * [Hexagonal: Domain] Java puro. Lo que quedó guardado del dinero de una cancelación.
 *
 * @param guardado falso si falta la migración de las tablas: la cancelación sigue, pero no quedó registro
 * @param saldoDelCliente lo que el cliente tiene a favor después de cancelar (nulo si no aplica)
 */
public record DineroDeCancelacion(DecisionDelDinero decision, boolean guardado, BigDecimal saldoDelCliente) {
}
