package com.ventas.key.hexagonal.whatsapp.infraestructura.entrada.rest.dto;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.VentaEnCursoDeCliente;

import java.time.Instant;
import java.util.List;

/** Una venta en curso del bot para la pantalla del administrador. Fechas en ISO-8601 UTC («Z»). */
public record VentaEnCursoResponse(long clienteId, String telefono, String nombre, int piezas, Instant actualizadoEn, List<Linea> lineas) {

    public record Linea(int articuloId, String nombre, int cantidad) {
    }

    public static VentaEnCursoResponse de(VentaEnCursoDeCliente v) {
        return new VentaEnCursoResponse(v.clienteId(), v.telefono(), v.nombre(), v.piezas(), v.actualizadoEn(),
                v.lineas().stream().map(l -> new Linea(l.articuloId(), l.nombre(), l.cantidad())).toList());
    }
}
