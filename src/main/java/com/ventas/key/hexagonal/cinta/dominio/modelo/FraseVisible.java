package com.ventas.key.hexagonal.cinta.dominio.modelo;

/** Lo que ve el cliente corriendo en la cinta. {@code promocion} es {@code null} en una frase sin liga. */
public record FraseVisible(Integer id, String texto, int orden, String explicacion, PromocionVigente promocion) {
}
