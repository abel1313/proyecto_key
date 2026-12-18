package com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DestinoDelDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DineroDeCancelacion;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoConDineroDeMas;

import java.math.BigDecimal;

/**
 * [Hexagonal: Inbound Port] El dinero de más de un pedido de crédito al que se le bajó el total después de pagarlo (R-E1):
 * se le regresa al cliente o se le deja a favor.
 */
public interface DineroDeMasCasoUso {

    /** Lo que ya salió de ese pedido como dinero de más (regresado más lo dejado a favor). Cero si faltan las tablas. */
    BigDecimal yaSacadoDe(int pedidoId);

    /**
     * Anota qué se hizo con el dinero de más. Si nadie eligió, se queda a favor del cliente (igual que al cancelar). Si nadie
     * eligió y el pedido no tiene datos del cliente, falla pidiendo que se elija regresarlo.
     */
    DineroDeCancelacion resolver(PedidoConDineroDeMas pedido, DestinoDelDinero elegido, Integer usuarioId);

    /** Igual que {@link #resolver(PedidoConDineroDeMas, DestinoDelDinero, Integer)}; {@code porQue} completa la nota del saldo a favor (ej. «al devolver artículos»). */
    DineroDeCancelacion resolver(PedidoConDineroDeMas pedido, DestinoDelDinero elegido, Integer usuarioId, String porQue);
}
