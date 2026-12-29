package com.ventas.key.hexagonal.devolucion.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.devolucion.dominio.modelo.PiezasADevolver;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.ResultadoDevolucion;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.entrada.DevolverArticulosCasoUso;
import com.ventas.key.mis.productos.service.CacheService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * [Hexagonal: Driving Adapter] Toda la devolución en una sola transacción: si una regla falla a la mitad (el dinero sin dueño, por
 * ejemplo), no queda nada a medias. El caso de uso no sabe de transacciones; esto es infraestructura.
 */
@Component
public class DevolucionEnTransaccion {

    private final DevolverArticulosCasoUso devolver;
    private final CacheService cacheService;

    public DevolucionEnTransaccion(DevolverArticulosCasoUso devolver, CacheService cacheService) {
        this.devolver = devolver;
        this.cacheService = cacheService;
    }

    @Transactional
    public ResultadoDevolucion devolver(int pedidoId, List<PiezasADevolver> piezas, String nota, String destinoDinero, Integer usuarioId) {
        ResultadoDevolucion resultado = devolver.devolver(pedidoId, piezas, nota, destinoDinero, usuarioId);
        cacheService.evictAll();   // el stock y la lista de Mis pedidos cambiaron
        return resultado;
    }
}
