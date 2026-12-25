package com.ventas.key.hexagonal.catalogopagos.dominio.modelo;

import java.util.List;

/**
 * [Hexagonal: Domain] [Clean: Entity] Todo el catálogo como lo muestra la pantalla.
 */
public record CatalogoDePagos(List<Porcentaje> tarifas, List<Porcentaje> ivas, List<FormaDePago> formas) {
}
