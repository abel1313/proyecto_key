package com.ventas.key.hexagonal.catalogopagos.dominio.modelo;

import com.ventas.key.hexagonal.catalogopagos.dominio.excepcion.CatalogoDePagosInvalidoException;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro. Una tarifa o un IVA de la terminal: el porcentaje y su descripción.
 *
 * <ul>
 *   <li><b>CP1</b> — El porcentaje va de 0 al máximo de su tipo (tarifa 50, IVA 30) y se guarda con 2 decimales.</li>
 *   <li><b>CP2</b> — La descripción no va vacía ni pasa de {@value #MAX_DESCRIPCION} letras.</li>
 * </ul>
 */
public record Porcentaje(Integer id, double valor, String descripcion) {

    public static final int MAX_DESCRIPCION = 100;
    public static final double MAXIMO_TARIFA = 50;
    public static final double MAXIMO_IVA = 30;

    public static Porcentaje tarifa(Integer id, Double valor, String descripcion) {
        return validado(id, valor, descripcion, MAXIMO_TARIFA, "La tarifa");
    }

    public static Porcentaje iva(Integer id, Double valor, String descripcion) {
        return validado(id, valor, descripcion, MAXIMO_IVA, "El IVA");
    }

    private static Porcentaje validado(Integer id, Double valor, String descripcion, double maximo, String nombre) {
        if (valor == null || valor.isNaN() || valor < 0 || valor > maximo) {
            throw new CatalogoDePagosInvalidoException(String.format("%s va de 0 a %.0f %%", nombre, maximo));
        }
        return new Porcentaje(id, Math.round(valor * 100) / 100.0, Descripcion.validada(descripcion));
    }
}
