package com.ventas.key.hexagonal.apikey.dominio.puerto.salida;

import com.ventas.key.hexagonal.apikey.dominio.modelo.CuentaDeAdministrador;
import com.ventas.key.hexagonal.apikey.dominio.modelo.PerfilDeApiKey;

import java.util.Optional;

public interface PerfilesYCuentasPort {
    Optional<PerfilDeApiKey> perfilPorNombre(String nombre);
    Optional<PerfilDeApiKey> perfilPorId(int rolId);
    Optional<CuentaDeAdministrador> cuenta(int usuarioId);
}
