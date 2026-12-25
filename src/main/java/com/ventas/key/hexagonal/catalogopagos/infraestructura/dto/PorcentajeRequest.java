package com.ventas.key.hexagonal.catalogopagos.infraestructura.dto;

/** [Hexagonal: DTO] Tarifa o IVA: el porcentaje (ej. 3.5) y su descripción. */
public record PorcentajeRequest(Double valor, String descripcion) {
}
