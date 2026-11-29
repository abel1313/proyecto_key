package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.FotoDeArticulo;

import java.util.Optional;

/**
 * La foto de un artículo para mandarla por WhatsApp (regla R27). Vacío si el artículo no existe, no se ofrece (sin stock, deshabilitado, sin
 * imagen) o no se puede armar la liga pública. Solo lee. [Hexagonal: Driven Port]
 */
public interface FotosDeArticuloPort {

    Optional<FotoDeArticulo> foto(int articuloId);
}
