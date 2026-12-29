package com.ventas.key.hexagonal.apikey.infraestructura.dto;

import java.time.LocalDate;
import java.util.List;

/** Generar ({@code vigencia} y {@code fecha} solo cuentan al generar) y editar. */
public record GuardarApiKeyRequest(String nombre, String perfil, String modo, List<String> permisosExtra,
                                   String vigencia, LocalDate fecha) {
}
