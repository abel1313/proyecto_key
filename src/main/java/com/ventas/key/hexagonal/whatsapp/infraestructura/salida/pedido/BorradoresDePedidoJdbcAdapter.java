package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.pedido;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.BorradorDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.BorradoresDePedidoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.EstadoDeCompraPort;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Optional;

/**
 * El resumen que espera el «sí» del cliente, guardado en {@code whatsapp_estado_compra} (clave {@code borrador}) para que un
 * reinicio del servidor no lo pierda (antes vivía en memoria y el cliente recibía «tu resumen ya venció»).
 *
 * <p>[Hexagonal: Driven Adapter] [Clean: Gateway]</p>
 */
@Component
public class BorradoresDePedidoJdbcAdapter implements BorradoresDePedidoPort {

    static final String CLAVE = "borrador";

    private final EstadoDeCompraPort estado;
    private final Clock reloj = Clock.systemUTC();

    public BorradoresDePedidoJdbcAdapter(EstadoDeCompraPort estado) {
        this.estado = estado;
    }

    @Override
    public void guardar(long clienteId, BorradorDePedido borrador) {
        estado.guardar(clienteId, CLAVE, borrador, reloj.instant());
    }

    @Override
    public Optional<BorradorDePedido> porCliente(long clienteId) {
        return estado.leer(clienteId, CLAVE, BorradorDePedido.class);
    }

    @Override
    public void descartar(long clienteId) {
        estado.borrar(clienteId, CLAVE);
    }
}
