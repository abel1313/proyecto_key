package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

/**
 * [Hexagonal: Domain] Java puro. Por qué sube o baja el saldo a favor de un cliente.
 * El signo del monto lo pone el tipo, no quien lo guarda.
 */
public enum TipoDeMovimiento {
    /** Entra: el dinero de un pedido cancelado que se dejó a favor. */
    CANCELACION(1),
    /** Sale: se usó para pagar (abono) otro pedido. */
    PAGO(-1),
    /** Entra: se anuló un pago que se había hecho con el saldo. */
    PAGO_ANULADO(1),
    /** Sale: se pasó a un artículo nuevo con «Transferir» desde el Apartado cancelado. */
    TRANSFERENCIA(-1);

    private final int signo;

    TipoDeMovimiento(int signo) {
        this.signo = signo;
    }

    public int signo() {
        return signo;
    }
}
