package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PreciosDeCampana;

import java.util.Optional;

/** Los precios de campaña que le tocan a este cliente al armar su carrito. Vacío si no hay campaña o no se pudo consultar. [Hexagonal: Driven Port] */
public interface PreciosDeCampanaParaPedidoPort {

    Optional<PreciosDeCampana> para(long clienteId);
}
