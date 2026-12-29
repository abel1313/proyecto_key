package com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DestinoDelDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DineroDeCancelacion;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoACancelar;

/** [Hexagonal: Inbound Port] Al cancelar un pedido, decide qué pasa con su dinero (R-D1) y lo guarda. */
public interface RegistrarDineroDeCancelacionCasoUso {

    /** Revisa las reglas sin guardar nada: se llama antes de tocar el stock para que un rechazo no deje nada a medias. */
    void revisar(PedidoACancelar pedido, DestinoDelDinero elegido);

    DineroDeCancelacion registrar(PedidoACancelar pedido, DestinoDelDinero elegido, Integer usuarioId);
}
