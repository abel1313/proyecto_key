package com.ventas.key.hexagonal.carritoguardado.dominio.puerto.salida;

import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.QuienUsaCarritos;

/**
 * [Hexagonal: Driven Port] [Clean: Interface Adapter]
 */
public interface QuienUsaCarritosPort {

    QuienUsaCarritos actual();
}
