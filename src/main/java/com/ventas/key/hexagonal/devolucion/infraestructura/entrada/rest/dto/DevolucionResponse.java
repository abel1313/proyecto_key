package com.ventas.key.hexagonal.devolucion.infraestructura.entrada.rest.dto;

import com.ventas.key.hexagonal.devolucion.dominio.modelo.ResultadoDevolucion;

import java.math.BigDecimal;

/** Cómo quedó el pedido después de devolver. {@code destinoDinero} es null si no sobró dinero. */
public record DevolucionResponse(int pedidoId, int piezasAlStock, int piezasDanadas, BigDecimal perdida, BigDecimal totalAntes,
                                 BigDecimal totalNuevo, BigDecimal dineroDeMas, String destinoDinero, String mensaje) {

    public static DevolucionResponse de(ResultadoDevolucion resultado) {
        StringBuilder mensaje = new StringBuilder(String.format("El pedido #%d bajó de $%.2f a $%.2f. ", resultado.pedidoId(),
                resultado.totalAntes(), resultado.totalNuevo()));
        mensaje.append(String.format("%d pieza(s) regresaron al stock", resultado.piezasAlStock()));
        if (resultado.piezasDanadas() > 0) {
            mensaje.append(String.format(" y %d dañada(s) quedaron como pérdida de $%.2f", resultado.piezasDanadas(), resultado.perdida()));
        }
        mensaje.append('.');
        if (resultado.dinero().monto().signum() > 0) {
            mensaje.append(' ').append(resultado.dinero().frase());
        }
        return new DevolucionResponse(resultado.pedidoId(), resultado.piezasAlStock(), resultado.piezasDanadas(), resultado.perdida(),
                resultado.totalAntes(), resultado.totalNuevo(), resultado.dinero().monto(), resultado.dinero().destino(),
                mensaje.toString());
    }
}
