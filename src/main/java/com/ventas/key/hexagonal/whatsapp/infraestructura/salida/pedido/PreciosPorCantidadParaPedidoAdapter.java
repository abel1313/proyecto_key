package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.pedido;

import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.LineaPorCantidad;
import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.PrecioDeGrupo;
import com.ventas.key.hexagonal.preciocantidad.dominio.puerto.entrada.CalcularPreciosPorCantidadCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.PreciosPorCantidadParaPedidoPort;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pregunta al dominio de precio por cantidad (solo lectura) qué precio de grupo le toca a cada artículo del carrito. Las piezas se suman por
 * producto (talla y color no importan) y solo dentro del mismo grupo, igual que en el servicio de ventas. Si algo falla, vacío (precio de venta).
 *
 * <p>[Hexagonal: Driven Adapter] [Clean: Gateway]</p>
 */
public class PreciosPorCantidadParaPedidoAdapter implements PreciosPorCantidadParaPedidoPort {

    private static final Logger log = LoggerFactory.getLogger(PreciosPorCantidadParaPedidoAdapter.class);

    private final CalcularPreciosPorCantidadCasoUso calculo;
    private final IVarianteRepository variantes;

    public PreciosPorCantidadParaPedidoAdapter(CalcularPreciosPorCantidadCasoUso calculo, IVarianteRepository variantes) {
        this.calculo = calculo;
        this.variantes = variantes;
    }

    @Override
    public Map<Integer, PrecioDeGrupoDeArticulo> para(List<LineaDeCarrito> lineas) {
        if (lineas == null || lineas.isEmpty()) {
            return Map.of();
        }
        try {
            List<LineaPorCantidad> porProducto = new ArrayList<>();
            Map<Integer, Integer> productoDe = new HashMap<>();
            for (LineaDeCarrito l : lineas) {
                if (l.cantidad() <= 0) {
                    continue;
                }
                variantes.findById(l.articuloId()).filter(v -> v.getProducto() != null).ifPresent(v -> {
                    int productoId = v.getProducto().getId();
                    productoDe.put(l.articuloId(), productoId);
                    porProducto.add(new LineaPorCantidad(productoId, l.cantidad()));
                });
            }
            Map<Integer, PrecioDeGrupo> grupos = calculo.calcular(porProducto);
            Map<Integer, PrecioDeGrupoDeArticulo> salida = new HashMap<>();
            for (Map.Entry<Integer, Integer> e : productoDe.entrySet()) {
                PrecioDeGrupo g = grupos.get(e.getValue());
                if (g != null && g.precio() != null) {
                    salida.put(e.getKey(), new PrecioDeGrupoDeArticulo(e.getKey(), g.precio().doubleValue(), g.grupo()));
                }
            }
            return salida;
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo consultar el precio por cantidad ({}); se muestra el precio de venta", e.toString());
            return Map.of();
        }
    }
}
