package com.ventas.key.hexagonal.cinta.dominio.modelo;

/** Una campaña o un descuento por cantidad que el administrador puede elegir al ligar una frase. {@code activaHoy}: si hoy se vería. */
public record PromocionParaLigar(TipoDePromocion tipo, int id, String nombre, boolean activaHoy) {
}
