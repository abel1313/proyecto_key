package com.ventas.key.hexagonal.whatsapp.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.VentasEnCursoPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/**
 * R24. Una vez al día (4:15 a.m. de México) borra las ventas en curso del bot que llevan {@code whatsapp.bot.venta-en-curso-dias}
 * días sin moverse (por defecto 7; 0 = nunca caducan). Una venta en curso NO aparta stock, así que borrarla no libera nada: solo
 * evita que un cliente que no volvió siga viendo «¿sigues con lo que tenías?» semanas después. Es solo un barrido de limpieza.
 *
 * <p>[Hexagonal: Driving Adapter] [Clean: Controller]</p>
 */
@Component
class VentasEnCursoCaducidadJob {

    private static final Logger log = LoggerFactory.getLogger(VentasEnCursoCaducidadJob.class);

    private final VentasEnCursoPort ventas;
    private final long dias;
    private final Clock reloj = Clock.systemUTC();

    VentasEnCursoCaducidadJob(VentasEnCursoPort ventas, @Value("${whatsapp.bot.venta-en-curso-dias:7}") long dias) {
        this.ventas = ventas;
        this.dias = dias;
    }

    @Scheduled(cron = "0 15 4 * * *", zone = "America/Mexico_City")
    void barrer() {
        if (dias <= 0) {
            return;
        }
        try {
            int quitadas = ventas.borrarSinMovimientoDesde(reloj.instant().minus(Duration.ofDays(dias)));
            if (quitadas > 0) {
                log.info("WhatsApp: se borraron {} artículos de ventas en curso abandonadas (más de {} días sin moverse)", quitadas, dias);
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo limpiar las ventas en curso abandonadas ({})", e.toString());
        }
    }
}
