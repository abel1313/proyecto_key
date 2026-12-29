package com.ventas.key.hexagonal.datosprueba.dominio.puerto.salida;

/**
 * [Hexagonal: Driven Port] Las API keys ya hechas que pide la prueba 35 (R23). Sus claves completas
 * no se muestran ni se guardan: sirven para ver cada estado en la pantalla, no para entrar.
 */
public interface ClavesPruebaPort {

    /** Crea «Prueba {prueba} Vencida», «… Por vencer» y «… Revocada» con ese perfil. */
    void clavesEnCadaEstado(String prueba, String nombreDelPerfil, int usuarioId);

    /** Revoca las claves cuyo nombre empieza con «Prueba {prueba} » (no se borran). Regresa cuántas. */
    int quitarClavesDeLaPrueba(String prueba);
}
