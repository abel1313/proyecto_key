package com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DuenoDelSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.MovimientoDeSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoACancelar;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.SaldoAFavor;

import java.math.BigDecimal;
import java.util.List;

/** [Hexagonal: Inbound Port] Consultar y usar el saldo a favor de un cliente. */
public interface SaldoAFavorCasoUso {

    /** Falso si falta la migración de las tablas. */
    boolean disponible();

    SaldoAFavor consultar(DuenoDelSaldo dueno);

    List<MovimientoDeSaldo> historial(DuenoDelSaldo dueno);

    /** Paga (abona) otro pedido con el saldo. Falla si no alcanza (R6). */
    void pagarCon(DuenoDelSaldo dueno, BigDecimal monto, int pedidoId, Integer usuarioId);

    /**
     * Paga con el saldo una parte o todo un pedido de contado (R12): {@code delSaldo} no pasa de {@code totalDelPedido} ni de lo
     * que tiene el cliente, y con saldo el resto solo se cobra en efectivo o transferencia ({@code restoSinTerminal}).
     * Con {@code delSaldo} en cero no hace nada.
     */
    void pagarContadoCon(DuenoDelSaldo dueno, BigDecimal delSaldo, BigDecimal totalDelPedido, boolean restoSinTerminal,
                         int pedidoId, Integer usuarioId);

    /** Se anuló un pago hecho con el saldo: el dinero vuelve al saldo. */
    void regresarPagoAnulado(DuenoDelSaldo dueno, BigDecimal monto, int pedidoId, Integer usuarioId);

    /**
     * Cuánto se puede pasar del Apartado cancelado a un artículo nuevo (R7): lo que pagó ese pedido, sin pasar de lo que el
     * cliente tiene a favor. Cero si ese dinero se le regresó o ya se usó. Un pedido cancelado antes de que existiera el saldo
     * a favor se anota primero, para que no se pueda transferir dos veces.
     */
    BigDecimal disponibleParaTransferir(PedidoACancelar origen, Integer usuarioId);

    /** Anota que el saldo de {@code pedidoOrigenId} pasó al pedido nuevo. */
    void transferir(DuenoDelSaldo dueno, BigDecimal monto, int pedidoOrigenId, int pedidoNuevoId, Integer usuarioId);
}
