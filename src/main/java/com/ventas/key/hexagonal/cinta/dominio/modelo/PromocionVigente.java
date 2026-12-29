package com.ventas.key.hexagonal.cinta.dominio.modelo;

import java.time.LocalDate;
import java.util.List;

/**
 * [Hexagonal: Domain] Java puro. Una promoción que vale HOY (encendida y dentro de sus fechas), con lo que el cliente necesita saber al
 * darle clic a su frase. {@code piezasMinimas} y {@code articulos} solo aplican al descuento por cantidad; {@code hasta} es {@code null}
 * cuando no tiene fecha de fin.
 */
public record PromocionVigente(TipoDePromocion tipo, int id, LocalDate hasta, Integer piezasMinimas, List<ArticuloEnPromocion> articulos) {

    public PromocionVigente {
        articulos = articulos == null ? List.of() : List.copyOf(articulos);
    }
}
