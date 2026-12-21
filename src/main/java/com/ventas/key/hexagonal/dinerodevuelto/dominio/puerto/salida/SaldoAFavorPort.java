package com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DuenoDelSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.MovimientoDeSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.TipoDeMovimiento;

import java.math.BigDecimal;
import java.util.List;

/** [Hexagonal: Outbound Port] Los renglones del saldo a favor (tabla {@code saldo_a_favor_movimiento}). */
public interface SaldoAFavorPort {

    boolean disponible();

    void guardar(MovimientoDeSaldo movimiento);

    BigDecimal saldoDe(DuenoDelSaldo dueno);

    /** Igual que {@link #saldoDe}, pero bloquea los renglones del cliente hasta el fin de la transacción (dos cobros a la vez). */
    BigDecimal saldoBloqueadoDe(DuenoDelSaldo dueno);

    boolean hayCancelacionDelPedido(int pedidoId);

    /** Suma, sin signo, de los movimientos de ese pedido con ese tipo; cero si no hay. */
    BigDecimal montoDelPedido(int pedidoId, TipoDeMovimiento tipo);

    /** Lo que ya se transfirió desde ese pedido cancelado (renglones TRANSFERENCIA con ese pedido). */
    BigDecimal transferidoDesde(int pedidoOrigenId);

    /** Del más nuevo al más viejo, hasta 200. */
    List<MovimientoDeSaldo> movimientosDe(DuenoDelSaldo dueno);
}
