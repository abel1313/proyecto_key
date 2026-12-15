package com.ventas.key.hexagonal.preciocantidad.dominio.modelo;

import java.math.BigDecimal;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro. Lo que el grupo necesita saber de un producto del catálogo para revisar su precio de
 * promoción: su nombre (para el mensaje) y su precio normal de venta.
 *
 * @param precioNormal {@code null} si el producto no tiene precio de venta capturado
 */
public record ProductoDelCatalogo(int productoId, String nombre, BigDecimal precioNormal) {
}
