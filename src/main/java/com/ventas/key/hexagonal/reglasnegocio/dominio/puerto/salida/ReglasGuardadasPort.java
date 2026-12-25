package com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.salida;

import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaDelNegocio;
import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ValorGuardado;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * [Hexagonal: Driven Port] [Clean: Interface Adapter — Gateway] Dónde viven los valores que cambió el dueño.
 */
public interface ReglasGuardadasPort {

    /** Lo guardado por regla. Las que no tienen nada guardado no vienen. Vacío si la tabla no existe. */
    Map<ReglaDelNegocio, ValorGuardado> todas();

    void guardar(ReglaDelNegocio regla, String valor, String quien, LocalDateTime cuando);

    void borrar(ReglaDelNegocio regla);
}
