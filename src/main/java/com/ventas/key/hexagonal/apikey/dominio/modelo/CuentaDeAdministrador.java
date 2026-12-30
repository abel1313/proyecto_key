package com.ventas.key.hexagonal.apikey.dominio.modelo;

/** La cuenta que generó una clave: si deja de poder, la clave deja de servir (R7). */
public record CuentaDeAdministrador(int id, String usuario, boolean habilitada, boolean administrador) {

    public boolean puedeSostenerClaves() {
        return habilitada && administrador;
    }
}
