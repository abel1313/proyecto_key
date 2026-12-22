package com.ventas.key.hexagonal.carritoguardado.dominio.puerto.entrada;

import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.CarritoGuardado;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.CarritoRetomado;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.LineaGuardada;

import java.util.List;

/**
 * [Hexagonal: Driving Port] [Clean: Use Case Input Boundary]
 */
public interface CarritosGuardadosCasoUso {

    /** R2: aparta el stock de cada línea; si a una no le alcanza, no se guarda nada. */
    CarritoGuardado guardar(String nombre, String nota, List<LineaGuardada> lineas);

    /** Solo los que siguen guardados, el más nuevo primero. */
    List<CarritoGuardado> listarGuardados();

    /** R3: devuelve el stock apartado y entrega las líneas para cargarlas en el carrito. */
    CarritoRetomado retomar(int carritoId);

    /** R4: devuelve el stock apartado y el carrito sale de la lista. */
    void descartar(int carritoId);
}
