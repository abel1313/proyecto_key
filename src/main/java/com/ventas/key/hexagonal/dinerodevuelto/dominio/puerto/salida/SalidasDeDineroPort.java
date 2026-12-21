package com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.SalidaDeDinero;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** [Hexagonal: Outbound Port] Las salidas de dinero (tabla {@code salida_dinero}). */
public interface SalidasDeDineroPort {

    boolean disponible();

    void guardar(SalidaDeDinero salida);

    /** Si al cliente se le regresó el dinero de la cancelación de ese pedido (motivo {@code CANCELACION}). */
    boolean hayDelPedido(int pedidoId);

    /** Suma de las salidas de ese pedido con ese motivo; cero si no hay. */
    BigDecimal montoDelPedido(int pedidoId, String motivo);

    /** De la más nueva a la más vieja, con las dos fechas incluidas. */
    List<SalidaDeDinero> entre(LocalDate desde, LocalDate hasta);
}
