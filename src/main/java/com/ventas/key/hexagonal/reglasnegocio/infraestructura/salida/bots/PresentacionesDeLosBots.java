package com.ventas.key.hexagonal.reglasnegocio.infraestructura.salida.bots;

import com.ventas.key.hexagonal.botredes.dominio.modelo.PoliticaDeRespuesta;
import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaDelNegocio;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada.ConsultarReglasCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PoliticaDeRespuestaWhatsapp;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * [Hexagonal: Driven Adapter] Les pasa a los bots de WhatsApp y de Facebook/Instagram la presentación que eligió el
 * dueño. Sus reglas de respuesta son estáticas y no leen la base, así que se la pone aquí: al arrancar, cada minuto
 * (por si hay más de una instancia) y en cuanto se cambia desde la pantalla.
 */
@Component
@RequiredArgsConstructor
public class PresentacionesDeLosBots {

    private final ConsultarReglasCasoUso reglas;

    @Scheduled(initialDelay = 5_000, fixedDelay = 60_000)
    public void aplicar() {
        PoliticaDeRespuestaWhatsapp.usarPresentacion(reglas.texto(ReglaDelNegocio.PRESENTACION_WHATSAPP));
        PoliticaDeRespuesta.usarPresentacion(reglas.texto(ReglaDelNegocio.PRESENTACION_REDES));
    }
}
