package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Lo que la IA entendió que el cliente quiere VER: una categoría real del catálogo (o null) y una palabra opcional para buscar en el nombre
 * o la descripción. La IA solo traduce lo que dijo el cliente; la lista la arma el sistema con la base.
 */
public record BusquedaPedida(String categoria, String palabra) {
}
