package com.ventas.key.hexagonal.apikey.dominio.puerto.entrada;

import com.ventas.key.hexagonal.apikey.dominio.modelo.ApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ClaveSecreta;
import com.ventas.key.hexagonal.apikey.dominio.modelo.PaginaDeBitacora;

import java.time.LocalDate;
import java.util.List;

/** Lo que hace un administrador con las claves (R6, R7, R10). */
public interface AdministrarApiKeysCasoUso {

    /** Una clave tal como se muestra. {@code claveEnClaro} solo viene al generar o cambiarla (R1). */
    record ApiKeyVista(ApiKey apiKey, String perfil, String creadaPor, ClaveSecreta claveEnClaro) {
    }

    record Datos(String nombre, String perfil, String modo, List<String> permisosExtra) {
    }

    List<ApiKeyVista> listar();
    ApiKeyVista generar(Datos datos, String vigencia, LocalDate fecha, int administradorId);
    ApiKeyVista editar(int id, Datos datos, int administradorId);
    ApiKeyVista darMasTiempo(int id, String vigencia, LocalDate fecha, int administradorId);
    ApiKeyVista cambiarClave(int id, int administradorId);
    ApiKeyVista revocar(int id, int administradorId);
    PaginaDeBitacora bitacora(int id, int pagina, int tamano);
    String nombreDeUsuario(int usuarioId);
}
