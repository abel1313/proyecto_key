package com.ventas.key.hexagonal.reglasnegocio.infraestructura.salida.seguridad;

import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.salida.QuienCambiaReglasPort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * [Hexagonal: Driven Adapter] [Clean: Frameworks & Drivers — Spring Security]
 */
@Component
public class QuienCambiaReglasTokenAdapter implements QuienCambiaReglasPort {

    @Override
    public String usuario() {
        Authentication sesion = SecurityContextHolder.getContext().getAuthentication();
        return sesion == null ? "sistema" : sesion.getName();
    }
}
