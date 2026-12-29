package com.ventas.key.hexagonal.correoenviado.aplicacion.servicio;

import com.ventas.key.hexagonal.correoenviado.dominio.modelo.CorreoEnviado;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.FiltroDeCorreos;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.PaginaDeCorreos;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.ResultadoDeCorreo;
import com.ventas.key.hexagonal.correoenviado.dominio.puerto.entrada.HistorialDeCorreosCasoUso;
import com.ventas.key.hexagonal.correoenviado.dominio.puerto.salida.CorreosEnviadosPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;

@Slf4j
@Service
@RequiredArgsConstructor
public class HistorialDeCorreosService implements HistorialDeCorreosCasoUso {

    private static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");

    private final CorreosEnviadosPort correos;

    @Override
    public void registrar(String destinatario, String asunto, ResultadoDeCorreo resultado, String error) {
        try {
            correos.guardar(new CorreoEnviado(LocalDateTime.now(MEXICO).withNano(0), destinatario, asunto,
                    resultado, error));
        } catch (RuntimeException e) {
            log.error("No se pudo anotar el correo «{}» en el historial: {}", asunto, e.getMessage());
        }
    }

    @Override
    public PaginaDeCorreos consultar(FiltroDeCorreos filtro) {
        return correos.buscar(filtro);
    }
}
