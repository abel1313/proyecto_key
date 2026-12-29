package com.ventas.key.hexagonal.catalogopagos.infraestructura.salida.cache;

import com.ventas.key.hexagonal.catalogopagos.dominio.puerto.salida.AvisarCambioDeCatalogoPort;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

/**
 * [Hexagonal: Driven Adapter] [Clean: Frameworks & Drivers — Redis] Olvida las cachés del catálogo de pagos
 * ({@code PagosCatalogoService}, 6 horas) después de guardar, para que la venta vea el cambio al momento.
 */
@Component
@RequiredArgsConstructor
public class CatalogoDePagosCacheAdapter implements AvisarCambioDeCatalogoPort {

    static final List<String> CACHES_DEL_CATALOGO = List.of(
            "tiposPagoCache", "tarifasTerminalCache", "ivaCache", "opcionesPagoCache", "opcionesPorTipoCache");

    private final CacheManager cacheManager;

    @Override
    public void catalogoCambio() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    olvidar();
                }
            });
        } else {
            olvidar();
        }
    }

    private void olvidar() {
        CACHES_DEL_CATALOGO.forEach(nombre -> {
            Cache cache = cacheManager.getCache(nombre);
            if (cache != null) {
                cache.clear();
            }
        });
    }
}
