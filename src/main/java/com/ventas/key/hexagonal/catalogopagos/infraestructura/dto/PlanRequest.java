package com.ventas.key.hexagonal.catalogopagos.infraestructura.dto;

/** [Hexagonal: DTO] Un plan: en cuántos pagos, cómo se llama y su tarifa e IVA (los dos o ninguno). */
public record PlanRequest(Integer pagos, String descripcion, Integer tarifaId, Integer ivaId) {
}
