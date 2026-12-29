package com.ventas.key.hexagonal.reglasnegocio.infraestructura.dto;

/**
 * [Hexagonal: DTO] El valor nuevo, siempre como texto: «7», «true» o la frase.
 */
public record CambiarReglaRequest(String valor) {
}
