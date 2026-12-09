package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

/**
 * Cuántas conversaciones esperan a una persona (marcadas «requiere atención») y si ahora es horario de atención. Es lo que mira
 * el icono de sobre de la aplicación (regla R26): solo se muestra DENTRO del horario configurado del negocio; fuera de horario
 * llega únicamente el correo. El botón Abrir/Cerrar negocio no cuenta, manda el horario.
 */
public record PendientesDeAtencion(long cantidad, boolean dentroDeHorario) {

    public boolean mostrarIcono() {
        return cantidad > 0 && dentroDeHorario;
    }
}
