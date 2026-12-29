package com.ventas.key.hexagonal.correoenviado.dominio.modelo;

/** ENVIADO = el servidor de correo lo aceptó, no que el cliente lo haya leído. */
public enum ResultadoDeCorreo {
    ENVIADO, FALLO
}
