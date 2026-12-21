package com.ventas.key.hexagonal.dineroporfecha.infraestructura.config;

import com.ventas.key.hexagonal.dineroporfecha.aplicacion.servicio.ConsultarDineroPorFechaService;
import com.ventas.key.hexagonal.dineroporfecha.dominio.puerto.entrada.ConsultarDineroPorFechaCasoUso;
import com.ventas.key.hexagonal.dineroporfecha.dominio.puerto.salida.MovimientosDeDineroPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Arma el caso de uso del dinero por fecha con su adaptador. El servicio es Java puro. */
@Configuration
public class DineroPorFechaBeans {

    @Bean
    public ConsultarDineroPorFechaCasoUso consultarDineroPorFechaCasoUso(MovimientosDeDineroPort movimientos) {
        return new ConsultarDineroPorFechaService(movimientos);
    }
}
