package com.ventas.key.hexagonal.revisionventas.infraestructura.config;

import com.ventas.key.hexagonal.revisionventas.aplicacion.servicio.RevisarVentasService;
import com.ventas.key.hexagonal.revisionventas.dominio.puerto.entrada.RevisarVentasCasoUso;
import com.ventas.key.hexagonal.revisionventas.dominio.puerto.salida.HallazgosPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Arma el caso de uso de la Revisión de ventas con su adaptador. El servicio es Java puro. */
@Configuration
public class RevisionVentasBeans {

    @Bean
    public RevisarVentasCasoUso revisarVentasCasoUso(HallazgosPort hallazgos) {
        // Su propio reloj: producción no tiene un bean Clock en el resto de la aplicación (ver EscanerCodigoBeans).
        return new RevisarVentasService(hallazgos, Clock.systemUTC());
    }
}
