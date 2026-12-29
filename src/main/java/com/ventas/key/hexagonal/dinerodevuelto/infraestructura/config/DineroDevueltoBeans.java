package com.ventas.key.hexagonal.dinerodevuelto.infraestructura.config;

import com.ventas.key.hexagonal.dinerodevuelto.aplicacion.servicio.DineroDeMasService;
import com.ventas.key.hexagonal.dinerodevuelto.aplicacion.servicio.RegistrarDineroDeCancelacionService;
import com.ventas.key.hexagonal.dinerodevuelto.aplicacion.servicio.SaldoAFavorService;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.DineroDeMasCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.RegistrarDineroDeCancelacionCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.SaldoAFavorCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SaldoAFavorPort;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SalidasDeDineroPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Arma los casos de uso del dinero que se le regresa al cliente. Los servicios son Java puro. */
@Configuration
public class DineroDevueltoBeans {

    /** La fecha de una salida es el día de la tienda, no el del servidor. */
    private static final Clock RELOJ_DE_LA_TIENDA = Clock.system(ZoneId.of("America/Mexico_City"));

    @Bean
    public RegistrarDineroDeCancelacionCasoUso registrarDineroDeCancelacionCasoUso(SalidasDeDineroPort salidas, SaldoAFavorPort saldos) {
        return new RegistrarDineroDeCancelacionService(salidas, saldos, RELOJ_DE_LA_TIENDA);
    }

    @Bean
    public DineroDeMasCasoUso dineroDeMasCasoUso(SalidasDeDineroPort salidas, SaldoAFavorPort saldos) {
        return new DineroDeMasService(salidas, saldos, RELOJ_DE_LA_TIENDA);
    }

    @Bean
    public SaldoAFavorCasoUso saldoAFavorCasoUso(SaldoAFavorPort saldos, SalidasDeDineroPort salidas) {
        return new SaldoAFavorService(saldos, salidas, RELOJ_DE_LA_TIENDA);
    }
}
