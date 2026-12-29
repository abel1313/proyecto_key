package com.ventas.key.hexagonal.catalogopagos.dominio.puerto.salida;

/**
 * [Hexagonal: Driven Port] El catálogo de pagos vive en caché varias horas: al cambiarlo hay que olvidarlo.
 */
public interface AvisarCambioDeCatalogoPort {

    void catalogoCambio();
}
