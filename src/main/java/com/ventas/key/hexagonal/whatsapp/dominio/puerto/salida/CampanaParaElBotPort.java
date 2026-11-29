package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.AvanceDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.InfoDeCampana;

import java.util.Optional;

/**
 * Lo que el bot necesita saber de las campañas (regla R25): cuál está vigente y cuánto lleva el número que escribe.
 * Solo lee.
 * [Hexagonal: Driven Port]
 */
public interface CampanaParaElBotPort {

    /**
     * La campaña encendida y dentro de sus fechas; vacío = de verdad no hay ninguna. Si NO se pudo consultar (la base falló, o el dominio de
     * campañas no está disponible) lanza una excepción: «no hay campaña» y «no sé» no son lo mismo, y el bot no debe decir lo primero cuando
     * es lo segundo.
     */
    Optional<InfoDeCampana> vigente();

    /** Cuánto lleva ESTE número de WhatsApp en la campaña vigente. Vacío si no hay campaña. */
    Optional<AvanceDeCampana> avanceDe(String telefonoWhatsapp);
}
