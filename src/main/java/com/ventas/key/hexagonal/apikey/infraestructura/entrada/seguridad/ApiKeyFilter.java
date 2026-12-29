package com.ventas.key.hexagonal.apikey.infraestructura.entrada.seguridad;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ventas.key.hexagonal.apikey.dominio.excepcion.AccesoConApiKeyRechazadoException;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ClaveAceptada;
import com.ventas.key.hexagonal.apikey.dominio.puerto.entrada.ValidarApiKeyCasoUso;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Si la petición trae {@code X-API-Key}, solo cuenta la clave. Sin ese header no hace nada: el login
 * y el JWT siguen igual. Sin {@code @Component} a propósito: se arma en SecurityConfig, para que
 * Spring no lo registre dos veces.
 */
@Slf4j
public class ApiKeyFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-API-Key";

    private final ValidarApiKeyCasoUso validar;
    private final IdentidadDeApiKey identidad;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ApiKeyFilter(ValidarApiKeyCasoUso validar, IdentidadDeApiKey identidad) {
        this.validar = validar;
        this.identidad = identidad;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain cadena)
            throws ServletException, IOException {
        String clave = request.getHeader(HEADER);
        if (clave == null || "OPTIONS".equals(request.getMethod())) {
            cadena.doFilter(request, response);
            return;
        }
        String metodo = request.getMethod();
        String ruta = rutaSinContexto(request);
        ClaveAceptada aceptada;
        Authentication autenticacion;
        try {
            aceptada = validar.validar(clave.trim(), metodo, ruta);
            autenticacion = identidad.de(aceptada);
        } catch (AccesoConApiKeyRechazadoException e) {
            responder(response, e.codigoHttp(), e.getMessage());
            return;
        } catch (RuntimeException e) {
            log.error("No se pudo revisar una API key en {} {}", metodo, ruta, e);
            responder(response, 401, AccesoConApiKeyRechazadoException.claveNoValida().getMessage());
            return;
        }
        SecurityContextHolder.getContext().setAuthentication(autenticacion);
        try {
            cadena.doFilter(request, response);
        } finally {
            validar.anotarResultado(aceptada, metodo, ruta, response.getStatus());
        }
    }

    /**
     * La ruta ya decodificada por el servidor, igual que la ve quien reparte la petición. Con la URL
     * cruda, «/v1/%61pi-keys» se colaría por las rutas prohibidas.
     */
    private static String rutaSinContexto(HttpServletRequest request) {
        String resto = request.getPathInfo();
        return request.getServletPath() + (resto == null ? "" : resto);
    }

    private void responder(HttpServletResponse response, int codigo, String mensaje) throws IOException {
        response.setStatus(codigo);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        ResponseGeneric<Void> cuerpo = new ResponseGeneric<>();
        cuerpo.setCode(codigo);
        cuerpo.setMensaje(mensaje);
        response.getWriter().write(objectMapper.writeValueAsString(cuerpo));
    }
}
