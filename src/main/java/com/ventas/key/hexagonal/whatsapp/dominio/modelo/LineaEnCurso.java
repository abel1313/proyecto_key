package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Un artículo que el cliente ya confirmó («¿es este?» → «sí») dentro de la venta en curso del bot (regla R24). Es solo una
 * referencia: el nombre y el precio se leen de la base cada vez, y el stock NO se descuenta hasta que se crea el Apartado.
 *
 * @param cantidad el total de piezas de ese artículo en la venta (no lo que se agregó esta vez)
 */
public record LineaEnCurso(int articuloId, int cantidad) {
}
