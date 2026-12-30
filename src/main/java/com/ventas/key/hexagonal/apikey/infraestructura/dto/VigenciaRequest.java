package com.ventas.key.hexagonal.apikey.infraestructura.dto;

import java.time.LocalDate;

public record VigenciaRequest(String vigencia, LocalDate fecha) {
}
