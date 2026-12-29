package com.ventas.key.hexagonal.apikey.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.apikey.dominio.modelo.ApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ModoDeApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.PermisoExtra;
import com.ventas.key.hexagonal.apikey.dominio.puerto.salida.ApiKeysPort;
import com.ventas.key.mis.productos.entity.ApiKeyFila;
import com.ventas.key.mis.productos.repository.IApiKeyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class ApiKeysJpaAdapter implements ApiKeysPort {

    private final IApiKeyRepository repository;

    @Override
    public ApiKey guardar(ApiKey apiKey) {
        ApiKeyFila fila = apiKey.id() == null
                ? new ApiKeyFila()
                : repository.findById(apiKey.id()).orElseThrow();
        fila.setNombre(apiKey.nombre());
        fila.setClaveSha256(apiKey.claveSha256());
        fila.setUltimos4(apiKey.ultimos4());
        fila.setRolId(apiKey.rolId());
        fila.setModo(apiKey.modo().name());
        fila.setPermisosExtra(apiKey.permisosExtra().stream().map(Enum::name).sorted()
                .collect(Collectors.joining(",")));
        fila.setVence(apiKey.vence());
        fila.setUltimoUso(apiKey.ultimoUso());
        fila.setCreada(apiKey.creada());
        fila.setCreadaPor(apiKey.creadaPor());
        fila.setRevocada(apiKey.revocada());
        fila.setRevocadaPor(apiKey.revocadaPor());
        return aDominio(repository.save(fila));
    }

    @Override
    public List<ApiKey> todas() {
        return repository.findAllByOrderByIdDesc().stream().map(ApiKeysJpaAdapter::aDominio).toList();
    }

    @Override
    public Optional<ApiKey> porId(int id) {
        return repository.findById(id).map(ApiKeysJpaAdapter::aDominio);
    }

    @Override
    public Optional<ApiKey> porSha256(String claveSha256) {
        return repository.findByClaveSha256(claveSha256).map(ApiKeysJpaAdapter::aDominio);
    }

    @Override
    public boolean hayOtraConEseNombre(String nombre, Integer exceptoId) {
        return repository.findByNombreIgnoreCaseAndRevocadaIsNull(nombre).stream()
                .anyMatch(fila -> !fila.getId().equals(exceptoId));
    }

    @Override
    public void anotarUso(int id, LocalDateTime momento) {
        repository.anotarUso(id, momento);
    }

    private static ApiKey aDominio(ApiKeyFila fila) {
        List<String> permisos = Arrays.stream(fila.getPermisosExtra().split(","))
                .filter(texto -> !texto.isBlank())
                .toList();
        return new ApiKey(fila.getId(), fila.getNombre(), fila.getClaveSha256(), fila.getUltimos4(),
                fila.getRolId(), ModoDeApiKey.de(fila.getModo()), PermisoExtra.de(permisos), fila.getVence(),
                fila.getUltimoUso(), fila.getCreada(), fila.getCreadaPor(), fila.getRevocada(),
                fila.getRevocadaPor());
    }
}
