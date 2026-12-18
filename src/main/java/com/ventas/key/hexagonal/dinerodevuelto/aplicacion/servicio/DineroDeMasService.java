package com.ventas.key.hexagonal.dinerodevuelto.aplicacion.servicio;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.excepcion.DineroDevueltoException;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DecisionDelDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DestinoDelDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DineroDeCancelacion;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.MovimientoDeSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoConDineroDeMas;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.SalidaDeDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.TipoDeMovimiento;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.DineroDeMasCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SaldoAFavorPort;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SalidasDeDineroPort;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * [Hexagonal: Use Case] Java puro, sin Spring. Corre dentro de la transacción de quien lo llama, que bloquea el pedido y
 * después vuelve a calcular lo pagado (lo pagado = abonos menos {@link #yaSacadoDe}).
 */
public class DineroDeMasService implements DineroDeMasCasoUso {

    private final SalidasDeDineroPort salidas;
    private final SaldoAFavorPort saldos;
    private final Clock reloj;

    public DineroDeMasService(SalidasDeDineroPort salidas, SaldoAFavorPort saldos, Clock reloj) {
        this.salidas = salidas;
        this.saldos = saldos;
        this.reloj = reloj;
    }

    @Override
    public BigDecimal yaSacadoDe(int pedidoId) {
        BigDecimal regresado = salidas.disponible()
                ? salidas.montoDelPedido(pedidoId, SalidaDeDinero.MOTIVO_DINERO_DE_MAS) : BigDecimal.ZERO;
        BigDecimal dejadoAFavor = saldos.disponible()
                ? saldos.montoDelPedido(pedidoId, TipoDeMovimiento.DINERO_DE_MAS) : BigDecimal.ZERO;
        return regresado.add(dejadoAFavor);
    }

    @Override
    public DineroDeCancelacion resolver(PedidoConDineroDeMas pedido, DestinoDelDinero elegido, Integer usuarioId) {
        return resolver(pedido, elegido, usuarioId, "al editarlo");
    }

    @Override
    public DineroDeCancelacion resolver(PedidoConDineroDeMas pedido, DestinoDelDinero elegido, Integer usuarioId, String porQue) {
        BigDecimal dineroDeMas = pedido.exigirDineroDeMas();
        if (elegido == null && pedido.dueno() == null) {
            throw new DineroDevueltoException(String.format(
                    "El pedido #%d no tiene datos del cliente, así que los $%.2f de más solo se le pueden regresar. "
                            + "Elige regresárselos", pedido.pedidoId(), dineroDeMas));
        }
        DecisionDelDinero decision = DecisionDelDinero.decidir(pedido.pedidoId(), dineroDeMas, pedido.dueno(), elegido);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (decision.seRegresa()) {
            exigirTabla(salidas.disponible());
            salidas.guardar(new SalidaDeDinero(decision.monto(), pedido.pedidoId(), SalidaDeDinero.MOTIVO_DINERO_DE_MAS, ahora, usuarioId));
            return new DineroDeCancelacion(decision, true, null);
        }
        exigirTabla(saldos.disponible());
        saldos.guardar(new MovimientoDeSaldo(decision.dueno(), TipoDeMovimiento.DINERO_DE_MAS, decision.monto(), pedido.pedidoId(),
                ahora, usuarioId, "Le sobró dinero al pedido #" + pedido.pedidoId() + " " + porQue));
        return new DineroDeCancelacion(decision, true, saldos.saldoDe(decision.dueno()));
    }

    /** A diferencia de la cancelación, aquí no hay nada más que hacer: sin la tabla no se puede anotar nada. */
    private static void exigirTabla(boolean disponible) {
        if (!disponible) {
            throw new DineroDevueltoException("Falta correr la migración del dinero al cancelar: todavía no se puede anotar el dinero de más");
        }
    }
}
