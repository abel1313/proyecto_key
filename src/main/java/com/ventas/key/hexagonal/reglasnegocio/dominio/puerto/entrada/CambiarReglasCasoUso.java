package com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada;

import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaConValor;

/**
 * [Hexagonal: Driving Port] [Clean: Use Case Input Boundary] Lo que hace la pantalla «Reglas del negocio».
 */
public interface CambiarReglasCasoUso {

    /** Guarda el valor nuevo de la regla (RN1 a RN4). */
    ReglaConValor cambiar(String clave, String valorNuevo);

    /** Borra lo guardado: la regla vuelve a su valor de fábrica. */
    ReglaConValor volverAlValorDeFabrica(String clave);
}
