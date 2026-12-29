package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

/**
 * [Hexagonal: Domain] Java puro. De quién es un saldo a favor: un cliente con cuenta o un cliente sin registro,
 * nunca los dos ni ninguno. El nombre solo es para mostrarlo.
 */
public record DuenoDelSaldo(Integer clienteId, Integer clienteSinRegistroId, String nombre) {

    public DuenoDelSaldo {
        if ((clienteId == null) == (clienteSinRegistroId == null)) {
            throw new IllegalArgumentException("Un saldo a favor es de un cliente con cuenta o de un cliente sin registro, no de los dos");
        }
    }

    public static DuenoDelSaldo conCuenta(int clienteId, String nombre) {
        return new DuenoDelSaldo(clienteId, null, nombre);
    }

    public static DuenoDelSaldo sinRegistro(int clienteSinRegistroId, String nombre) {
        return new DuenoDelSaldo(null, clienteSinRegistroId, nombre);
    }

    /** Mismo dueño aunque el nombre cambie. */
    public boolean esElMismoQue(DuenoDelSaldo otro) {
        return otro != null && java.util.Objects.equals(clienteId, otro.clienteId)
                && java.util.Objects.equals(clienteSinRegistroId, otro.clienteSinRegistroId);
    }
}
