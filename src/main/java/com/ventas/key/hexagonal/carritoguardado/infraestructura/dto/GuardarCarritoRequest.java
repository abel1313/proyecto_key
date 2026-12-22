package com.ventas.key.hexagonal.carritoguardado.infraestructura.dto;

import java.util.List;
import java.util.Map;

/**
 * Lo que manda el carrito del navegador. {@code detalle} es la línea tal como la tiene el carrito
 * (sin la foto en base64): se devuelve igual al retomar.
 */
public record GuardarCarritoRequest(String nombre, String nota, List<Linea> lineas) {

    public record Linea(Integer varianteId, Integer cantidad, Map<String, Object> detalle) {
    }
}
