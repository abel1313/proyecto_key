package com.ventas.key.hexagonal.catalogopagos.dominio.modelo;

import com.ventas.key.hexagonal.catalogopagos.dominio.excepcion.CatalogoDePagosInvalidoException;

/**
 * [Hexagonal: Domain] Java puro. CP2: descripción sin espacios en las orillas, de 1 a {@value Porcentaje#MAX_DESCRIPCION}
 * letras.
 */
final class Descripcion {

    private Descripcion() {
    }

    static String validada(String descripcion) {
        if (descripcion == null || descripcion.isBlank()) {
            throw new CatalogoDePagosInvalidoException("La descripción no puede quedar vacía");
        }
        String limpia = descripcion.trim();
        if (limpia.length() > Porcentaje.MAX_DESCRIPCION) {
            throw new CatalogoDePagosInvalidoException(String.format(
                    "La descripción mide %d letras y el máximo es %d", limpia.length(), Porcentaje.MAX_DESCRIPCION));
        }
        return limpia;
    }
}
