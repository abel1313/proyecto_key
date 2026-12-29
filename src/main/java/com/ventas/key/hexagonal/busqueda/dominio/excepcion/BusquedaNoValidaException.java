package com.ventas.key.hexagonal.busqueda.dominio.excepcion;

/** Lo escrito en un buscador rompe una regla de {@code TextoDeBusqueda}. Contesta 400 con su mensaje. */
public class BusquedaNoValidaException extends RuntimeException {

    public BusquedaNoValidaException(String mensajeParaElUsuario) {
        super(mensajeParaElUsuario);
    }
}
