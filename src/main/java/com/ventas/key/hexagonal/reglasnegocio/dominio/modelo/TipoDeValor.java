package com.ventas.key.hexagonal.reglasnegocio.dominio.modelo;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro. Cómo se escribe y se revisa el valor de una regla.
 */
public enum TipoDeValor {
    /** Número entero entre el mínimo y el máximo de la regla. */
    ENTERO,
    /** «true» o «false». */
    SI_NO,
    /** Texto de 1 hasta el máximo de letras de la regla. */
    TEXTO
}
