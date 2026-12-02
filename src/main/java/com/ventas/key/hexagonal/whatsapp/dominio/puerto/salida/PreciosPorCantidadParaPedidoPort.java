package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

import java.util.List;
import java.util.Map;

/**
 * El precio por cantidad (grupos) que YA está configurado para lo que lleva el cliente en su carrito. Solo lee: el bot no calcula ni inventa
 * ningún precio, muestra el que el sistema ya tiene (el mismo que cobra el servicio de ventas). Sin grupos configurados, o si algo falla, vacío.
 * [Hexagonal: Driven Port]
 */
public interface PreciosPorCantidadParaPedidoPort {

    /** Una línea del carrito: qué artículo y cuántas piezas. */
    record LineaDeCarrito(int articuloId, int cantidad) {
    }

    /** El precio de grupo que le toca a un artículo (por pieza) y de qué grupo viene. */
    record PrecioDeGrupoDeArticulo(int articuloId, double precio, String grupo) {
    }

    /** Por artículo; lo que no aparece se cobra a su precio normal (no juntó el mínimo de piezas del grupo, o no pertenece a ningún grupo). */
    Map<Integer, PrecioDeGrupoDeArticulo> para(List<LineaDeCarrito> lineas);
}
