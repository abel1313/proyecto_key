package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.AvanceDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.InfoDeCampana;

import java.util.Optional;

/**
 * Lo que el bot necesita saber de las campañas (regla R25): cuál está vigente y cuánto lleva el número que escribe.
 * Solo lee; nunca debe lanzar excepción (sin campaña, o sin las tablas, devuelve vacío y el bot sigue como siempre).
 * [Hexagonal: Driven Port]
 */
public interface CampanaParaElBotPort {

    /** La campaña encendida y dentro de sus fechas, si hay. */
    Optional<InfoDeCampana> vigente();

    /** Cuánto lleva ESTE número de WhatsApp en la campaña vigente. Vacío si no hay campaña. */
    Optional<AvanceDeCampana> avanceDe(String telefonoWhatsapp);
}
