package com.ventas.key.hexagonal.carritoguardado.dominio.puerto.salida;

import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.CarritoGuardado;

import java.util.List;
import java.util.Optional;

/**
 * [Hexagonal: Driven Port] [Clean: Interface Adapter]
 */
public interface CarritosGuardadosPort {

    /** Crea el carrito o le cambia el estado; nunca borra la fila (baja lógica). */
    CarritoGuardado guardar(CarritoGuardado carrito);

    List<CarritoGuardado> buscarGuardados();

    /** Bloquea la fila: dos pestañas que retoman el mismo carrito no devuelven el stock dos veces. */
    Optional<CarritoGuardado> buscarParaCerrar(int carritoId);
}
