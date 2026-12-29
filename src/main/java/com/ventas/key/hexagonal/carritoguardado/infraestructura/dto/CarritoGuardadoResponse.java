package com.ventas.key.hexagonal.carritoguardado.infraestructura.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * @param lineas con {@code stockLibre} solo al retomar: el stock del artículo ya con las piezas devueltas
 */
public record CarritoGuardadoResponse(Integer id, String nombre, String nota, String estado, Integer usuarioId,
                                      LocalDateTime creado, int piezas, List<Linea> lineas) {

    public record Linea(int varianteId, int cantidad, Map<String, Object> detalle, Integer stockLibre) {
    }
}
