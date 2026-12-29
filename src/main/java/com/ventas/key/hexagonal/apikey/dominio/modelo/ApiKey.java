package com.ventas.key.hexagonal.apikey.dominio.modelo;

import com.ventas.key.hexagonal.apikey.dominio.excepcion.ApiKeyNoValeException;
import com.ventas.key.hexagonal.apikey.dominio.excepcion.ApiKeyRevocadaException;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;

/**
 * Una API key. La clave completa nunca vive aquí: solo su SHA-256 y sus últimos 4 caracteres (R1).
 * {@code id} es {@code null} mientras no se guarda; {@code vence} {@code null} = nunca.
 */
public record ApiKey(Integer id, String nombre, String claveSha256, String ultimos4, int rolId,
                     ModoDeApiKey modo, Set<PermisoExtra> permisosExtra, LocalDateTime vence,
                     LocalDateTime ultimoUso, LocalDateTime creada, int creadaPor,
                     LocalDateTime revocada, Integer revocadaPor) {

    private static final int DIAS_PARA_AVISAR = 7;

    public ApiKey {
        nombre = nombreValido(nombre);
        permisosExtra = permisosExtra == null ? Set.of() : Set.copyOf(permisosExtra);
    }

    public static ApiKey nueva(String nombre, ClaveSecreta clave, int rolId, ModoDeApiKey modo,
                               Set<PermisoExtra> permisosExtra, LocalDateTime vence, int creadaPor,
                               LocalDateTime ahora) {
        return new ApiKey(null, nombre, clave.sha256(), clave.ultimos4(), rolId, modo, permisosExtra, vence,
                null, ahora, creadaPor, null, null);
    }

    public boolean estaRevocada() {
        return revocada != null;
    }

    public boolean estaVencida(LocalDateTime ahora) {
        return vence != null && ahora.isAfter(vence);
    }

    public boolean sirve(LocalDateTime ahora) {
        return !estaRevocada() && !estaVencida(ahora);
    }

    public EstadoDeApiKey estado(LocalDateTime ahora) {
        if (estaRevocada()) {
            return EstadoDeApiKey.REVOCADA;
        }
        if (estaVencida(ahora)) {
            return EstadoDeApiKey.VENCIDA;
        }
        boolean yaCasi = vence != null
                && ChronoUnit.DAYS.between(ahora.toLocalDate(), vence.toLocalDate()) <= DIAS_PARA_AVISAR;
        return yaCasi ? EstadoDeApiKey.POR_VENCER : EstadoDeApiKey.ACTIVA;
    }

    public ApiKey editada(String nuevoNombre, int nuevoRolId, ModoDeApiKey nuevoModo,
                          Set<PermisoExtra> nuevosPermisos) {
        exigirSinRevocar();
        return new ApiKey(id, nuevoNombre, claveSha256, ultimos4, nuevoRolId, nuevoModo, nuevosPermisos, vence,
                ultimoUso, creada, creadaPor, revocada, revocadaPor);
    }

    public ApiKey conVencimiento(LocalDateTime nuevoVencimiento) {
        exigirSinRevocar();
        return new ApiKey(id, nombre, claveSha256, ultimos4, rolId, modo, permisosExtra, nuevoVencimiento,
                ultimoUso, creada, creadaPor, revocada, revocadaPor);
    }

    public ApiKey conOtraClave(ClaveSecreta otra) {
        exigirSinRevocar();
        return new ApiKey(id, nombre, otra.sha256(), otra.ultimos4(), rolId, modo, permisosExtra, vence,
                null, creada, creadaPor, revocada, revocadaPor);
    }

    public ApiKey revocadaPor(int usuarioId, LocalDateTime ahora) {
        exigirSinRevocar();
        return new ApiKey(id, nombre, claveSha256, ultimos4, rolId, modo, permisosExtra, vence,
                ultimoUso, creada, creadaPor, ahora, usuarioId);
    }

    private void exigirSinRevocar() {
        if (estaRevocada()) {
            throw new ApiKeyRevocadaException();
        }
    }

    private static String nombreValido(String nombre) {
        String limpio = nombre == null ? "" : nombre.trim();
        if (limpio.length() < 3 || limpio.length() > 60) {
            throw new ApiKeyNoValeException("El nombre tiene que llevar de 3 a 60 letras");
        }
        return limpio;
    }
}
