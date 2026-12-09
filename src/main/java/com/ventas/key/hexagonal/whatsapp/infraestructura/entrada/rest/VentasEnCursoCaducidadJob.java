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
 * R24. Cada hora (minuto 10) borra las ventas en curso y el estado de compra del bot que llevan {@code whatsapp.bot.venta-en-curso-horas}
 * horas sin moverse (por defecto 12; 0 = nunca caducan la venta en curso). Una venta en curso NO aparta stock, así que borrarla no libera nada: solo
 * evita que un cliente que no volvió siga viendo «¿sigues con lo que tenías?» semanas después. Es solo un barrido de limpieza.
 *
 * <p>[Hexagonal: Driving Adapter] [Clean: Controller]</p>
 */
@Component
class VentasEnCursoCaducidadJob {

    private static final Logger log = LoggerFactory.getLogger(VentasEnCursoCaducidadJob.class);

    private final VentasEnCursoPort ventas;
    private final com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.EstadoDeCompraPort estado;
    private final long horas;
    private final Clock reloj = Clock.systemUTC();

    VentasEnCursoCaducidadJob(VentasEnCursoPort ventas, com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.EstadoDeCompraPort estado, @Value("${whatsapp.bot.venta-en-curso-horas:12}") long horas) {
        this.ventas = ventas;
        this.estado = estado;
        this.horas = horas;
    }

    @Scheduled(cron = "0 10 * * * *", zone = "America/Mexico_City")
    void barrer() {
        try {
            // El estado de la compra (identidad, carrito mostrado, borrador, preguntas pendientes…) vale 12 h (decisión del dueño 2026-12-02).
            int e = estado.borrarSinMovimientoDesde(reloj.instant().minus(Duration.ofHours(Math.max(1, horas == 0 ? 12 : horas))));
            if (e > 0) {
                log.info("WhatsApp: se borraron {} filas de estado de compra abandonadas", e);
            }
        } catch (RuntimeException ex) {
            log.warn("WhatsApp: no se pudo limpiar el estado de compra abandonado ({})", ex.toString());
        }
        if (horas <= 0) {
            return;
        }
        try {
            int quitadas = ventas.borrarSinMovimientoDesde(reloj.instant().minus(Duration.ofHours(horas)));
            if (quitadas > 0) {
                log.info("WhatsApp: se borraron {} artículos de ventas en curso abandonadas (más de {} horas sin moverse)", quitadas, horas);
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo limpiar las ventas en curso abandonadas ({})", e.toString());
        }
    }
}
