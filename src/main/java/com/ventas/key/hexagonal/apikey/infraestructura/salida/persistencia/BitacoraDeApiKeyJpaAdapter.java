package com.ventas.key.hexagonal.apikey.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.apikey.dominio.modelo.MovimientoDeApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.PaginaDeBitacora;
import com.ventas.key.hexagonal.apikey.dominio.modelo.RegistroDeBitacora;
import com.ventas.key.hexagonal.apikey.dominio.puerto.salida.BitacoraDeApiKeyPort;
import com.ventas.key.mis.productos.entity.ApiKeyBitacoraFila;
import com.ventas.key.mis.productos.repository.IApiKeyBitacoraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BitacoraDeApiKeyJpaAdapter implements BitacoraDeApiKeyPort {

    private final IApiKeyBitacoraRepository repository;

    @Override
    public void registrar(RegistroDeBitacora registro) {
        ApiKeyBitacoraFila fila = new ApiKeyBitacoraFila();
        fila.setApiKeyId(registro.apiKeyId());
        fila.setFecha(registro.fecha());
        fila.setMovimiento(registro.movimiento().name());
        fila.setUsuarioId(registro.usuarioId());
        fila.setMetodo(registro.metodo());
        fila.setRuta(registro.ruta());
        fila.setCodigoHttp(registro.codigoHttp());
        repository.save(fila);
    }

    @Override
    public PaginaDeBitacora deLaClave(int apiKeyId, int pagina, int tamano) {
        Page<ApiKeyBitacoraFila> filas = repository.findByApiKeyIdOrderByIdDesc(apiKeyId, PageRequest.of(pagina, tamano));
        return new PaginaDeBitacora(filas.getContent().stream().map(BitacoraDeApiKeyJpaAdapter::aDominio).toList(),
                pagina, tamano, filas.getTotalElements(), filas.getTotalPages());
    }

    private static RegistroDeBitacora aDominio(ApiKeyBitacoraFila fila) {
        return new RegistroDeBitacora(fila.getApiKeyId(), fila.getFecha(),
                MovimientoDeApiKey.valueOf(fila.getMovimiento()), fila.getUsuarioId(), fila.getMetodo(),
                fila.getRuta(), fila.getCodigoHttp());
    }
}
