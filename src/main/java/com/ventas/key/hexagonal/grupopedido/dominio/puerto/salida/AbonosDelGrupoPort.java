package com.ventas.key.hexagonal.grupopedido.dominio.puerto.salida;

import com.ventas.key.hexagonal.grupopedido.dominio.modelo.AbonoRegistrado;
import com.ventas.key.hexagonal.grupopedido.dominio.modelo.Movimiento;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Los abonos de los pedidos del grupo, para repartirlos al separar.
 *
 * <p>[Hexagonal: Driven Port] [Clean: Interface Adapter]
 */
public interface AbonosDelGrupoPort {

    List<AbonoRegistrado> abonosDe(Collection<Integer> pedidoIds);

    /**
     * Dinero de más que ya salió de cada pedido (se le regresó al cliente o quedó a su favor): sus abonos siguen registrados, pero ese
     * dinero ya no se reparte. Solo trae los pedidos que tienen algo.
     */
    default Map<Integer, Long> centavosYaSacadosDe(Collection<Integer> pedidoIds) {
        return Map.of();
    }

    /** Pasa el abono (o una parte, partiendolo) al otro pedido, con la misma fecha y forma de pago. */
    void mover(Movimiento movimiento, String nota);
}
