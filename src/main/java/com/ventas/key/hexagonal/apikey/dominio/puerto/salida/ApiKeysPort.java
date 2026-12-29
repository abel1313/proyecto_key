package com.ventas.key.hexagonal.apikey.dominio.puerto.salida;

import com.ventas.key.hexagonal.apikey.dominio.modelo.ApiKey;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ApiKeysPort {
    ApiKey guardar(ApiKey apiKey);
    /** La más nueva primero. */
    List<ApiKey> todas();
    Optional<ApiKey> porId(int id);
    Optional<ApiKey> porSha256(String claveSha256);
    /** Entre las no revocadas; {@code exceptoId} puede ser {@code null}. */
    boolean hayOtraConEseNombre(String nombre, Integer exceptoId);
    /** Solo toca esa columna: no puede deshacer una revocación hecha al mismo tiempo. */
    void anotarUso(int id, LocalDateTime momento);
}
