package com.ventas.key.hexagonal.apikey.infraestructura.entrada.seguridad;

import com.ventas.key.hexagonal.apikey.dominio.modelo.ClaveAceptada;
import com.ventas.key.mis.productos.entity.Roles;
import com.ventas.key.mis.productos.entity.Usuario;
import com.ventas.key.mis.productos.filter.JwtAuthenticationFilter;
import com.ventas.key.mis.productos.jwt.JwtUtil;
import com.ventas.key.mis.productos.repository.IRolRepository;
import com.ventas.key.mis.productos.repository.IUsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Con qué identidad y permisos corre una petición con API key: una <b>copia en memoria</b> de quien
 * creó la clave, con el perfil de la clave. La copia nunca se guarda. Los permisos salen solo del
 * perfil, sin las excepciones personales del creador. Las credenciales son un JWT corto, porque el
 * micro de imágenes recibe eso: la API key nunca sale hacia otro servicio.
 */
@Component
@RequiredArgsConstructor
public class IdentidadDeApiKey {

    private final IUsuarioRepository usuarios;
    private final IRolRepository roles;
    private final JwtUtil jwtUtil;

    public Authentication de(ClaveAceptada clave) {
        Usuario creador = usuarios.findById(clave.apiKey().creadaPor()).orElseThrow();
        Roles perfil = roles.findById(clave.apiKey().rolId()).orElseThrow();
        Usuario copia = copiaConPerfil(creador, perfil);
        return new UsernamePasswordAuthenticationToken(copia, jwtUtil.generateToken(copia, copia.getId()),
                JwtAuthenticationFilter.autoridadesDelPerfil(copia));
    }

    private static Usuario copiaConPerfil(Usuario creador, Roles perfil) {
        Usuario copia = new Usuario();
        copia.setId(creador.getId());
        copia.setUsername(creador.getUsername());
        copia.setEmail(creador.getEmail());
        copia.setCliente(creador.getCliente());
        copia.setCorreoVerificado(creador.getCorreoVerificado());
        copia.setEnabled(true);
        copia.setRoles(perfil);
        return copia;
    }
}
