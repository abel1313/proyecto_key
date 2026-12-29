package com.ventas.key.hexagonal.correoenviado.dominio.puerto.salida;

import com.ventas.key.hexagonal.correoenviado.dominio.modelo.CorreoEnviado;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.FiltroDeCorreos;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.PaginaDeCorreos;

public interface CorreosEnviadosPort {
    /** En su propia transacción: si falla, no arrastra a quien mandó el correo. */
    void guardar(CorreoEnviado correo);
    /** Lo más nuevo primero. */
    PaginaDeCorreos buscar(FiltroDeCorreos filtro);
}
