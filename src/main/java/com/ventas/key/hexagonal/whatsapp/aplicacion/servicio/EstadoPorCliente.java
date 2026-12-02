package com.ventas.key.hexagonal.whatsapp.aplicacion.servicio;

import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.EstadoDeCompraPort;

import java.time.Clock;

/**
 * Un dato del estado de la compra de cada cliente (una clave del {@link EstadoDeCompraPort}) con forma de mapa: antes cada uno
 * era un {@code ConcurrentHashMap} en memoria y un reinicio del servidor a media compra los perdía; ahora sobreviven.
 */
final class EstadoPorCliente<V> {

    private final EstadoDeCompraPort puerto;
    private final String clave;
    private final Class<V> tipo;
    private final Clock reloj;

    EstadoPorCliente(EstadoDeCompraPort puerto, String clave, Class<V> tipo, Clock reloj) {
        this.puerto = puerto;
        this.clave = clave;
        this.tipo = tipo;
        this.reloj = reloj;
    }

    V get(long clienteId) {
        return puerto.leer(clienteId, clave, tipo).orElse(null);
    }

    void put(long clienteId, V valor) {
        puerto.guardar(clienteId, clave, valor, reloj.instant());
    }

    /** Quita el dato y devuelve el que tenía (o null). */
    V remove(long clienteId) {
        V antes = get(clienteId);
        if (antes != null) {
            puerto.borrar(clienteId, clave);
        }
        return antes;
    }

    boolean containsKey(long clienteId) {
        return get(clienteId) != null;
    }
}
