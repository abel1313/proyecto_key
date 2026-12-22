package com.ventas.key.hexagonal.reglasnegocio.dominio.modelo;

import java.time.LocalDateTime;

/**
 * [Hexagonal: Domain] [Clean: Entity] Lo que hay en la base para una regla: el valor, cuándo y quién lo cambió.
 */
public record ValorGuardado(String valor, LocalDateTime actualizado, String actualizadoPor) {
}
