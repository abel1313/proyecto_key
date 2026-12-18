package com.ventas.key.hexagonal.devolucion.dominio.puerto.salida;

import com.ventas.key.hexagonal.devolucion.dominio.modelo.PiezaDanada;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/** Tabla {@code pieza_danada} (migración #30). */
public interface PiezasDanadasPort {

    boolean disponible();

    void guardar(PiezaDanada pieza);

    Map<LocalDate, BigDecimal> perdidaPorDia(LocalDate desde, LocalDate hasta);
}
