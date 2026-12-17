package com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.SalidaDeDinero;

import java.time.LocalDate;
import java.util.List;

/** [Hexagonal: Outbound Port] Las salidas de dinero (tabla {@code salida_dinero}). */
public interface SalidasDeDineroPort {

    boolean disponible();

    void guardar(SalidaDeDinero salida);

    boolean hayDelPedido(int pedidoId);

    /** De la más nueva a la más vieja, con las dos fechas incluidas. */
    List<SalidaDeDinero> entre(LocalDate desde, LocalDate hasta);
}
