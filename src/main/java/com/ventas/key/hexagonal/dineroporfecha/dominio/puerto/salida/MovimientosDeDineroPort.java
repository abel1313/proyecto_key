package com.ventas.key.hexagonal.dineroporfecha.dominio.puerto.salida;

import com.ventas.key.hexagonal.dineroporfecha.dominio.modelo.EntradaDeDinero;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Lee el dinero que entra (ventas de contado y abonos) y el que sale (dinero regresado), entre dos días incluidos. */
public interface MovimientosDeDineroPort {

    /** Lo que entró, sumado por día y forma de pago (reglas D1 a D4). */
    List<EntradaDeDinero> entradas(LocalDate desde, LocalDate hasta);

    /** Lo que salió por día (regla D5). Vacío si el ambiente todavía no tiene la tabla de salidas. */
    Map<LocalDate, BigDecimal> salidas(LocalDate desde, LocalDate hasta);
}
