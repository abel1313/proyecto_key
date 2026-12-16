package com.ventas.key.hexagonal.cinta.infraestructura.config;

import com.ventas.key.hexagonal.cinta.aplicacion.servicio.AdministrarFrasesDeCintaService;
import com.ventas.key.hexagonal.cinta.aplicacion.servicio.ConsultarCintaVisibleService;
import com.ventas.key.hexagonal.cinta.dominio.puerto.entrada.AdministrarFrasesDeCintaCasoUso;
import com.ventas.key.hexagonal.cinta.dominio.puerto.entrada.ConsultarCintaVisibleCasoUso;
import com.ventas.key.hexagonal.cinta.dominio.puerto.salida.FrasesDeCintaPort;
import com.ventas.key.hexagonal.cinta.dominio.puerto.salida.PromocionesPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Arma los casos de uso de la cinta con sus adaptadores. Los servicios son Java puro. */
@Configuration
public class CintaBeans {

    @Bean
    public ConsultarCintaVisibleCasoUso consultarCintaVisibleCasoUso(FrasesDeCintaPort frases, PromocionesPort promociones) {
        return new ConsultarCintaVisibleService(frases, promociones);
    }

    @Bean
    public AdministrarFrasesDeCintaCasoUso administrarFrasesDeCintaCasoUso(PromocionesPort promociones) {
        return new AdministrarFrasesDeCintaService(promociones);
    }
}
