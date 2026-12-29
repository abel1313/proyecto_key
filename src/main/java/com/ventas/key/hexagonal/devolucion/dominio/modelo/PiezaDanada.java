package com.ventas.key.hexagonal.devolucion.dominio.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** Piezas que el cliente regresó dañadas: no vuelven al stock y lo que costaron cuenta como pérdida el día de la devolución. */
public record PiezaDanada(int pedidoId, int varianteId, int productoId, int cantidad, BigDecimal costoUnitario, String nota,
                          LocalDateTime fechaHora, Integer usuarioId) {

    public BigDecimal perdida() {
        BigDecimal costo = costoUnitario == null ? BigDecimal.ZERO : costoUnitario;
        return costo.multiply(BigDecimal.valueOf(cantidad)).setScale(2, RoundingMode.HALF_UP);
    }
}
