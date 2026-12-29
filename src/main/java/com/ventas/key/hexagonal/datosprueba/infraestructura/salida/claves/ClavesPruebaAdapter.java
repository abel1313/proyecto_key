package com.ventas.key.hexagonal.datosprueba.infraestructura.salida.claves;

import com.ventas.key.hexagonal.apikey.dominio.modelo.ApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ClaveSecreta;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ModoDeApiKey;
import com.ventas.key.hexagonal.apikey.dominio.puerto.salida.ApiKeysPort;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.NombresDePrueba;
import com.ventas.key.hexagonal.datosprueba.dominio.puerto.salida.ClavesPruebaPort;
import com.ventas.key.mis.productos.repository.IRolRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

/** [Hexagonal: Driven Adapter] Las claves de la prueba 35, con sus fechas ya puestas en el pasado o cerca. */
@Component
@RequiredArgsConstructor
public class ClavesPruebaAdapter implements ClavesPruebaPort {

    private static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");
    private static final LocalTime FIN_DEL_DIA = LocalTime.of(23, 59, 59);

    private final ApiKeysPort apiKeys;
    private final IRolRepository roles;

    @Override
    public void clavesEnCadaEstado(String prueba, String nombreDelPerfil, int usuarioId) {
        int rolId = roles.findByNombreRol(nombreDelPerfil).orElseThrow().getId();
        LocalDateTime ahora = LocalDateTime.now(MEXICO).withNano(0);
        crear(prueba, "Vencida", rolId, usuarioId, finDelDia(ahora.minusDays(1)), ahora);
        crear(prueba, "Por vencer", rolId, usuarioId, finDelDia(ahora.plusDays(5)), ahora);
        ApiKey porRevocar = crear(prueba, "Revocada", rolId, usuarioId, finDelDia(ahora.plusDays(90)), ahora);
        apiKeys.guardar(porRevocar.revocadaPor(usuarioId, ahora));
    }

    @Override
    public int quitarClavesDeLaPrueba(String prueba) {
        String prefijo = NombresDePrueba.cliente(prueba, "");
        LocalDateTime ahora = LocalDateTime.now(MEXICO).withNano(0);
        List<ApiKey> deLaPrueba = apiKeys.todas().stream()
                .filter(apiKey -> !apiKey.estaRevocada() && apiKey.nombre().startsWith(prefijo))
                .toList();
        deLaPrueba.forEach(apiKey -> apiKeys.guardar(apiKey.revocadaPor(apiKey.creadaPor(), ahora)));
        return deLaPrueba.size();
    }

    private ApiKey crear(String prueba, String clave, int rolId, int usuarioId, LocalDateTime vence,
                         LocalDateTime ahora) {
        return apiKeys.guardar(ApiKey.nueva(NombresDePrueba.cliente(prueba, clave), ClaveSecreta.generar(), rolId,
                ModoDeApiKey.SOLO_LECTURA, Set.of(), vence, usuarioId, ahora));
    }

    private static LocalDateTime finDelDia(LocalDateTime dia) {
        return dia.toLocalDate().atTime(FIN_DEL_DIA);
    }
}
