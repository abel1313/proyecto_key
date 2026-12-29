package com.ventas.key.hexagonal.devolucion.infraestructura.config;

import com.ventas.key.hexagonal.devolucion.aplicacion.servicio.CorregirPrecioService;
import com.ventas.key.hexagonal.devolucion.aplicacion.servicio.DevolverArticulosService;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.entrada.CorregirPrecioCasoUso;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.entrada.DevolverArticulosCasoUso;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.DineroSobranteEnDevolucionPort;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.PedidoParaDevolverPort;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.PiezasDanadasPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class DevolucionBeans {

    /** El día de una pieza dañada es el de la tienda, no el del servidor. */
    private static final Clock RELOJ_DE_LA_TIENDA = Clock.system(ZoneId.of("America/Mexico_City"));

    @Bean
    public DevolverArticulosCasoUso devolverArticulosCasoUso(PedidoParaDevolverPort pedidos, PiezasDanadasPort piezasDanadas,
                                                             DineroSobranteEnDevolucionPort dinero) {
        return new DevolverArticulosService(pedidos, piezasDanadas, dinero, RELOJ_DE_LA_TIENDA);
    }

    @Bean
    public CorregirPrecioCasoUso corregirPrecioCasoUso(PedidoParaDevolverPort pedidos, DineroSobranteEnDevolucionPort dinero) {
        return new CorregirPrecioService(pedidos, dinero, RELOJ_DE_LA_TIENDA);
    }
}
