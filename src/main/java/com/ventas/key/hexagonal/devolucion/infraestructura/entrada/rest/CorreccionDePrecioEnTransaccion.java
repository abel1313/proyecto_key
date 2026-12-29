package com.ventas.key.hexagonal.devolucion.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.devolucion.dominio.modelo.ResultadoCorreccionDePrecio;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.entrada.CorregirPrecioCasoUso;
import com.ventas.key.mis.productos.service.CacheService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * [Hexagonal: Driving Adapter] Toda la corrección de precio en una sola transacción: si el dinero no se puede resolver (sin datos del
 * cliente, por ejemplo), el precio y la venta no quedan cambiados a medias.
 */
@Component
public class CorreccionDePrecioEnTransaccion {

    private final CorregirPrecioCasoUso corregirPrecio;
    private final CacheService cacheService;

    public CorreccionDePrecioEnTransaccion(CorregirPrecioCasoUso corregirPrecio, CacheService cacheService) {
        this.corregirPrecio = corregirPrecio;
        this.cacheService = cacheService;
    }

    @Transactional
    public ResultadoCorreccionDePrecio corregir(int pedidoId, int detalleId, BigDecimal precioNuevo, String destinoDinero, String nota,
                                                Integer usuarioId) {
        ResultadoCorreccionDePrecio resultado = corregirPrecio.corregir(pedidoId, detalleId, precioNuevo, destinoDinero, nota, usuarioId);
        cacheService.evictAll();   // el total del pedido cambió en Mis pedidos
        return resultado;
    }
}
