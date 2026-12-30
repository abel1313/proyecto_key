package com.ventas.key.hexagonal.apikey.infraestructura.salida.cuentas;

import com.ventas.key.hexagonal.apikey.dominio.modelo.CuentaDeAdministrador;
import com.ventas.key.hexagonal.apikey.dominio.modelo.PerfilDeApiKey;
import com.ventas.key.hexagonal.apikey.dominio.puerto.salida.PerfilesYCuentasPort;
import com.ventas.key.mis.productos.entity.Roles;
import com.ventas.key.mis.productos.entity.Usuario;
import com.ventas.key.mis.productos.repository.IRolRepository;
import com.ventas.key.mis.productos.repository.IUsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class PerfilesYCuentasAdapter implements PerfilesYCuentasPort {

    private final IRolRepository roles;
    private final IUsuarioRepository usuarios;

    @Override
    public Optional<PerfilDeApiKey> perfilPorNombre(String nombre) {
        return roles.findByNombreRol(nombre).map(PerfilesYCuentasAdapter::aPerfil);
    }

    @Override
    public Optional<PerfilDeApiKey> perfilPorId(int rolId) {
        return roles.findById(rolId).map(PerfilesYCuentasAdapter::aPerfil);
    }

    @Override
    public Optional<CuentaDeAdministrador> cuenta(int usuarioId) {
        return usuarios.findById(usuarioId).map(PerfilesYCuentasAdapter::aCuenta);
    }

    private static PerfilDeApiKey aPerfil(Roles rol) {
        return new PerfilDeApiKey(rol.getId(), rol.getNombreRol());
    }

    private static CuentaDeAdministrador aCuenta(Usuario usuario) {
        return new CuentaDeAdministrador(usuario.getId(), usuario.getUsername(), usuario.isEnabled(),
                usuario.esAdmin());
    }
}
