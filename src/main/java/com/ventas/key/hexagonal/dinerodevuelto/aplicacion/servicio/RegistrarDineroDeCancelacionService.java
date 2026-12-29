package com.ventas.key.hexagonal.dinerodevuelto.aplicacion.servicio;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DecisionDelDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DestinoDelDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DineroDeCancelacion;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.MovimientoDeSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoACancelar;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.SalidaDeDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.TipoDeMovimiento;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.RegistrarDineroDeCancelacionCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SaldoAFavorPort;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SalidasDeDineroPort;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * [Hexagonal: Use Case] Java puro, sin Spring. Corre dentro de la transacción de la cancelación (la abre quien llama),
 * así que si algo falla después, tampoco queda la salida ni el saldo.
 */
public class RegistrarDineroDeCancelacionService implements RegistrarDineroDeCancelacionCasoUso {

    private final SalidasDeDineroPort salidas;
    private final SaldoAFavorPort saldos;
    private final Clock reloj;

    public RegistrarDineroDeCancelacionService(SalidasDeDineroPort salidas, SaldoAFavorPort saldos, Clock reloj) {
        this.salidas = salidas;
        this.saldos = saldos;
        this.reloj = reloj;
    }

    @Override
    public void revisar(PedidoACancelar pedido, DestinoDelDinero elegido) {
        DecisionDelDinero.decidir(pedido, elegido);
    }

    @Override
    public DineroDeCancelacion registrar(PedidoACancelar pedido, DestinoDelDinero elegido, Integer usuarioId) {
        DecisionDelDinero decision = DecisionDelDinero.decidir(pedido, elegido);
        if (!decision.hayDinero()) {
            return new DineroDeCancelacion(decision, true, null);
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (decision.seRegresa()) {
            if (!salidas.disponible()) {
                return new DineroDeCancelacion(decision, false, null);
            }
            salidas.guardar(new SalidaDeDinero(decision.monto(), pedido.pedidoId(), SalidaDeDinero.MOTIVO_CANCELACION, ahora, usuarioId));
            return new DineroDeCancelacion(decision, true, null);
        }
        if (!saldos.disponible()) {
            return new DineroDeCancelacion(decision, false, null);
        }
        saldos.guardar(new MovimientoDeSaldo(decision.dueno(), TipoDeMovimiento.CANCELACION, decision.monto(), pedido.pedidoId(),
                ahora, usuarioId, "Pedido #" + pedido.pedidoId() + " cancelado"));
        return new DineroDeCancelacion(decision, true, saldos.saldoDe(decision.dueno()));
    }
}
