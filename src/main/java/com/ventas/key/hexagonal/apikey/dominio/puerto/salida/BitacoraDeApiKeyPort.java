package com.ventas.key.hexagonal.apikey.dominio.puerto.salida;

import com.ventas.key.hexagonal.apikey.dominio.modelo.PaginaDeBitacora;
import com.ventas.key.hexagonal.apikey.dominio.modelo.RegistroDeBitacora;

public interface BitacoraDeApiKeyPort {
    void registrar(RegistroDeBitacora registro);
    /** Lo más nuevo primero. */
    PaginaDeBitacora deLaClave(int apiKeyId, int pagina, int tamano);
}
