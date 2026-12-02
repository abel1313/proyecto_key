package com.ventas.key.hexagonal.whatsapp.infraestructura.simulador;

import com.ventas.key.mis.productos.filter.JwtAuthenticationFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Deja entrar al simulador del bot con una CLAVE propia (header {@code X-Simulador-Key}) en vez de un token de administrador,
 * que caduca a los 15 minutos. La clave vive en la variable de entorno {@code WHATSAPP_SIMULADOR_CLAVE} (nunca en el repositorio).
 *
 * <p>Alcance mínimo a propósito: solo rutas {@code /v1/whatsapp/simulador/**}, y solo concede las dos autoridades de la pantalla
 * {@code admin/whatsapp} (ver y escribir) — NO es ROLE_ADMIN. Con la clave no se puede tocar nada más del sistema. Sin clave
 * configurada (vacía) o con el simulador apagado, el filtro no hace nada. No es un {@code @Component}: lo arma {@code SecurityConfig}
 * dentro de la cadena de seguridad, para que no se registre también como filtro global del servlet.</p>
 */
public class SimuladorClaveFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Simulador-Key";
    private static final String PREFIJO_RUTA = "/v1/whatsapp/simulador/";
    private static final String PANTALLA = "admin/whatsapp";

    private final byte[] clave;

    public SimuladorClaveFilter(boolean simuladorHabilitado, String clave) {
        this.clave = (simuladorHabilitado && clave != null && !clave.isBlank())
                ? clave.getBytes(StandardCharsets.UTF_8) : null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (clave != null && enRutaDelSimulador(request) && SecurityContextHolder.getContext().getAuthentication() == null) {
            String recibida = request.getHeader(HEADER);
            if (recibida != null && MessageDigest.isEqual(clave, recibida.getBytes(StandardCharsets.UTF_8))) {
                var autoridades = List.of(
                        new SimpleGrantedAuthority(JwtAuthenticationFilter.PREFIJO_AUTORIDAD_PANTALLA + PANTALLA),
                        new SimpleGrantedAuthority(JwtAuthenticationFilter.PREFIJO_AUTORIDAD_PANTALLA + PANTALLA
                                + JwtAuthenticationFilter.SUFIJO_AUTORIDAD_ESCRITURA));
                SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken("simulador-qa", null, autoridades));
            }
        }
        chain.doFilter(request, response);
    }

    private static boolean enRutaDelSimulador(HttpServletRequest request) {
        String ruta = request.getRequestURI();
        String contexto = request.getContextPath();
        if (contexto != null && !contexto.isEmpty() && ruta.startsWith(contexto)) {
            ruta = ruta.substring(contexto.length());
        }
        return ruta.startsWith(PREFIJO_RUTA);
    }
}
