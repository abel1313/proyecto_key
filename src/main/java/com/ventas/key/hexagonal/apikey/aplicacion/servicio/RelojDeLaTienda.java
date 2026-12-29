package com.ventas.key.hexagonal.apikey.aplicacion.servicio;

import java.time.LocalDateTime;
import java.time.ZoneId;

/** Los vencimientos se cuentan en hora de México, sin importar la del servidor. */
final class RelojDeLaTienda {

    private static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");

    private RelojDeLaTienda() {
    }

    static LocalDateTime ahora() {
        return LocalDateTime.now(MEXICO).withNano(0);
    }
}
