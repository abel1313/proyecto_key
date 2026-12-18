package com.ventas.key.hexagonal.devolucion.dominio.modelo;

/** Lo que el cliente regresa de una línea: cuántas piezas vienen bien (vuelven al stock) y cuántas dañadas (no vuelven). */
public record PiezasADevolver(int detalleId, int buenas, int danadas) {

    public int total() {
        return buenas + danadas;
    }
}
