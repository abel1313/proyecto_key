package com.ventas.key.hexagonal.carritoguardado.infraestructura.salida.seguridad;

import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.QuienUsaCarritos;
import com.ventas.key.hexagonal.carritoguardado.dominio.puerto.salida.QuienUsaCarritosPort;
import com.ventas.key.mis.productos.Utils.AuthenticationUtils;
import org.springframework.stereotype.Component;

/**
 * [Hexagonal: Driven Adapter] [Clean: Frameworks & Drivers — Spring Security]
 */
@Component
public class QuienUsaCarritosTokenAdapter implements QuienUsaCarritosPort {

    @Override
    public QuienUsaCarritos actual() {
        return new QuienUsaCarritos(AuthenticationUtils.currentUsuario().getId());
    }
}
