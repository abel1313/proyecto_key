package com.ventas.key.hexagonal.preciocantidad.infraestructura.entrada.rest.dto;

import com.ventas.key.hexagonal.preciocantidad.dominio.excepcion.GrupoDePrecioInvalidoException;
import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.GrupoPrecioCantidad;
import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.MiembroDeGrupo;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * El JSON que manda el front para crear o cambiar un grupo. {@code minimoPiezas} llega como número con decimales a propósito: si fuera
 * {@code Integer}, Jackson convertía 2.5 en 2 sin avisar (QA 2026-12-15).
 */
public record GrupoPrecioCantidadRequest(String nombre, BigDecimal minimoPiezas,
                                         @JsonFormat(pattern = "yyyy-MM-dd") LocalDate fechaInicio,
                                         @JsonFormat(pattern = "yyyy-MM-dd") LocalDate fechaFin,
                                         Boolean activo, List<Producto> productos) {

    public record Producto(Integer productoId, BigDecimal precioPromocion) {
    }

    public GrupoPrecioCantidad aDominio() {
        List<MiembroDeGrupo> miembros = productos == null ? List.of() : productos.stream()
                .map(p -> new MiembroDeGrupo(p.productoId() == null ? 0 : p.productoId(), null, p.precioPromocion()))
                .toList();
        return new GrupoPrecioCantidad(null, nombre, minimoPiezasEntero(), fechaInicio, fechaFin,
                activo == null || activo, miembros);
    }

    /** Las piezas se cuentan enteras: 2.5 no es un mínimo. Vacío cuenta como 0 y lo rechaza el dominio («debe ser 2 o más»). */
    private int minimoPiezasEntero() {
        if (minimoPiezas == null) {
            return 0;
        }
        try {
            return minimoPiezas.intValueExact();
        } catch (ArithmeticException noEsEnteroOEsDemasiadoGrande) {
            throw new GrupoDePrecioInvalidoException("El mínimo de piezas debe ser un número entero (sin decimales).");
        }
    }
}
