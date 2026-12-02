package com.ventas.key.mis.productos.dto.negocio;

import lombok.*;

import java.util.LinkedHashMap;
import java.util.Map;

/** Filtros por defecto de tienda/buscar y productos/buscar. Clave = nombre del filtro (p. ej. {@code filtroCategoria}). Sin filtros = mapa vacío. */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class FiltrosPorDefectoDto {
    private Map<String, FiltroDefectoDto> filtros = new LinkedHashMap<>();
}
