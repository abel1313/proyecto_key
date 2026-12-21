package com.ventas.key.hexagonal.dineroporfecha.dominio.puerto.entrada;

import com.ventas.key.hexagonal.dineroporfecha.dominio.modelo.DineroDelPeriodo;

import java.time.LocalDate;

/** El dinero que entró y salió entre dos días incluidos. */
public interface ConsultarDineroPorFechaCasoUso {

    DineroDelPeriodo delPeriodo(LocalDate desde, LocalDate hasta);
}
