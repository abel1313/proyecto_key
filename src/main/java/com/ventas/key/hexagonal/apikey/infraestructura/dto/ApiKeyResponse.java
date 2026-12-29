package com.ventas.key.hexagonal.apikey.infraestructura.dto;

import java.time.LocalDateTime;
import java.util.List;

/** {@code clave} solo viene al generar y al cambiarla; en lo demás es {@code null}. */
public record ApiKeyResponse(int id, String nombre, String clave, String ultimos4, String perfil, String modo,
                             List<String> permisosExtra, String estado, LocalDateTime vence,
                             LocalDateTime ultimoUso, LocalDateTime creada, String creadaPor) {
}
