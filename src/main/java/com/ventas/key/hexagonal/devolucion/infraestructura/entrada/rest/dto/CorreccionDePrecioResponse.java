package com.ventas.key.hexagonal.devolucion.infraestructura.entrada.rest.dto;

import com.ventas.key.hexagonal.devolucion.dominio.modelo.ResultadoCorreccionDePrecio;

import java.math.BigDecimal;

/** Cómo quedó el pedido después de corregir un precio. {@code destinoDinero} es null si no sobró dinero. */
public record CorreccionDePrecioResponse(int pedidoId, BigDecimal precioAntes, BigDecimal precioNuevo, BigDecimal totalAntes,
                                         BigDecimal totalNuevo, BigDecimal diferencia, String destinoDinero, String mensaje) {

    public static CorreccionDePrecioResponse de(ResultadoCorreccionDePrecio resultado) {
        StringBuilder mensaje = new StringBuilder(String.format("«%s» quedó en $%.2f y el pedido #%d bajó de $%.2f a $%.2f.",
                resultado.nombreDelArticulo(), resultado.precioNuevo(), resultado.pedidoId(), resultado.totalAntes(), resultado.totalNuevo()));
        if (resultado.dinero().monto().signum() > 0) {
            mensaje.append(' ').append(resultado.dinero().frase());
        }
        return new CorreccionDePrecioResponse(resultado.pedidoId(), resultado.precioAntes(), resultado.precioNuevo(), resultado.totalAntes(),
                resultado.totalNuevo(), resultado.dinero().monto(), resultado.dinero().destino(), mensaje.toString());
    }
}
