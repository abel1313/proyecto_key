package com.ventas.key.hexagonal.dinerodevuelto.infraestructura.entrada.rest.dto;

import java.math.BigDecimal;

/**
 * Lo que tiene a favor un cliente sin registro, para «Usar el saldo a favor» en la venta directa de contado (R12).
 *
 * @param disponible falso si en este ambiente falta la migración del saldo a favor
 */
public record SaldoDelClienteResponse(int clienteSinRegistroId, String nombre, BigDecimal saldoAFavor, boolean disponible) {
}
