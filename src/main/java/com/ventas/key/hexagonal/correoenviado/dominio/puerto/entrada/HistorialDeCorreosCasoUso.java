package com.ventas.key.hexagonal.correoenviado.dominio.puerto.entrada;

import com.ventas.key.hexagonal.correoenviado.dominio.modelo.FiltroDeCorreos;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.PaginaDeCorreos;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.ResultadoDeCorreo;

public interface HistorialDeCorreosCasoUso {
    /** Nunca lanza: que falle el registro no puede impedir un correo. */
    void registrar(String destinatario, String asunto, ResultadoDeCorreo resultado, String error);
    PaginaDeCorreos consultar(FiltroDeCorreos filtro);
}
