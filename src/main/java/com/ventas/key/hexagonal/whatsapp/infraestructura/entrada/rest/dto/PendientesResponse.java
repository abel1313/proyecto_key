package com.ventas.key.hexagonal.whatsapp.infraestructura.entrada.rest.dto;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PendientesDeAtencion;

/** Lo que consulta el icono de sobre de la aplicación: cuántas conversaciones esperan a una persona y si se debe mostrar. */
public record PendientesResponse(long cantidad, boolean dentroDeHorario, boolean mostrarIcono) {

    public static PendientesResponse de(PendientesDeAtencion p) {
        return new PendientesResponse(p.cantidad(), p.dentroDeHorario(), p.mostrarIcono());
    }
}
