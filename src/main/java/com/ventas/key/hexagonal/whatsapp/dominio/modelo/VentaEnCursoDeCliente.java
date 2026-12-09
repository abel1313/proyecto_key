package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.time.Instant;
import java.util.List;

/**
 * Fase F — Lo que un cliente lleva en su venta en curso del bot (aún sin pedido), para la pantalla del administrador. Solo lectura.
 *
 * @param actualizadoEn la última vez que se movió (UTC)
 */
public record VentaEnCursoDeCliente(long clienteId, String telefono, String nombre, List<Linea> lineas, Instant actualizadoEn) {

    public VentaEnCursoDeCliente {
        lineas = lineas == null ? List.of() : List.copyOf(lineas);
    }

    /** Un artículo de la venta en curso: el nombre tal como lo ve el cliente y las piezas. */
    public record Linea(int articuloId, String nombre, int cantidad) {
    }

    public int piezas() {
        return lineas.stream().mapToInt(Linea::cantidad).sum();
    }
}
