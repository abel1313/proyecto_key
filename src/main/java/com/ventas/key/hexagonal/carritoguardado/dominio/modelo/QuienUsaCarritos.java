package com.ventas.key.hexagonal.carritoguardado.dominio.modelo;

/**
 * [Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>El usuario de la petición (sale del token). Que sea administrador lo cuida SecurityConfig.
 */
public record QuienUsaCarritos(int usuarioId) {
}
