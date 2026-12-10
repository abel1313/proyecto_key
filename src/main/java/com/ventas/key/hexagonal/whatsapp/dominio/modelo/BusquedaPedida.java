package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Lo que la IA entendió que el cliente quiere VER: una categoría real del catálogo (o null) y una palabra opcional para buscar en el nombre
 * o la descripción. La IA solo traduce lo que dijo el cliente; la lista la arma el sistema con la base.
 * A2 (2026-12-10): {@code palabras} = otras palabras relacionadas (máx. 8) para cuando el cliente describe una NECESIDAD («algo que guarde el agua
 * caliente» → termo, botella, vaso térmico): el sistema las busca todas (cualquiera sirve) en nombre y descripción reales. La IA no escribe artículos.
 */
public record BusquedaPedida(String categoria, String palabra, java.util.List<String> palabras) {

    public BusquedaPedida {
        palabras = palabras == null ? java.util.List.of() : java.util.List.copyOf(palabras);
    }

    public BusquedaPedida(String categoria, String palabra) {
        this(categoria, palabra, java.util.List.of());
    }
}
