package com.ventas.key.hexagonal.dinerodevuelto.aplicacion.servicio;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.excepcion.DineroDevueltoException;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DuenoDelSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.MovimientoDeSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PagoDeContadoConSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoACancelar;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.SaldoAFavor;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.TipoDeMovimiento;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.SaldoAFavorCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SaldoAFavorPort;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SalidasDeDineroPort;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** [Hexagonal: Use Case] Java puro, sin Spring. Corre dentro de la transacción de quien lo llama (el abono o la transferencia). */
public class SaldoAFavorService implements SaldoAFavorCasoUso {

    private final SaldoAFavorPort saldos;
    private final SalidasDeDineroPort salidas;
    private final Clock reloj;

    public SaldoAFavorService(SaldoAFavorPort saldos, SalidasDeDineroPort salidas, Clock reloj) {
        this.saldos = saldos;
        this.salidas = salidas;
        this.reloj = reloj;
    }

    @Override
    public boolean disponible() {
        return saldos.disponible();
    }

    @Override
    public SaldoAFavor consultar(DuenoDelSaldo dueno) {
        return new SaldoAFavor(dueno, disponible() ? saldos.saldoDe(dueno) : BigDecimal.ZERO);
    }

    @Override
    public List<MovimientoDeSaldo> historial(DuenoDelSaldo dueno) {
        return disponible() ? saldos.movimientosDe(dueno) : List.of();
    }

    @Override
    public void pagarCon(DuenoDelSaldo dueno, BigDecimal monto, int pedidoId, Integer usuarioId) {
        pagarDelSaldo(dueno, monto, pedidoId, usuarioId, "Abono al pedido #" + pedidoId);
    }

    @Override
    public void pagarContadoCon(DuenoDelSaldo dueno, BigDecimal delSaldo, BigDecimal totalDelPedido, boolean restoSinTerminal,
                                int pedidoId, Integer usuarioId) {
        if (delSaldo == null || delSaldo.signum() == 0) {
            return;
        }
        PagoDeContadoConSaldo.de(totalDelPedido, delSaldo, restoSinTerminal);
        pagarDelSaldo(dueno, delSaldo, pedidoId, usuarioId, "Pago de contado del pedido #" + pedidoId);
    }

    /** Saca {@code monto} del saldo del dueño (R6: nunca más de lo que tiene). */
    private void pagarDelSaldo(DuenoDelSaldo dueno, BigDecimal monto, int pedidoId, Integer usuarioId, String nota) {
        exigirDisponible();
        if (dueno == null) {
            throw new DineroDevueltoException("El pedido #" + pedidoId + " no tiene datos del cliente, así que no tiene saldo a favor que usar");
        }
        new SaldoAFavor(dueno, saldos.saldoBloqueadoDe(dueno)).exigirQueAlcance(monto);
        saldos.guardar(new MovimientoDeSaldo(dueno, TipoDeMovimiento.PAGO, monto, pedidoId, LocalDateTime.now(reloj), usuarioId, nota));
    }

    @Override
    public void regresarPagoAnulado(DuenoDelSaldo dueno, BigDecimal monto, int pedidoId, Integer usuarioId) {
        exigirDisponible();
        saldos.guardar(new MovimientoDeSaldo(dueno, TipoDeMovimiento.PAGO_ANULADO, monto, pedidoId, LocalDateTime.now(reloj), usuarioId,
                "Se anuló un abono del pedido #" + pedidoId));
    }

    @Override
    public BigDecimal disponibleParaTransferir(PedidoACancelar origen, Integer usuarioId) {
        BigDecimal dineroDelPedido = origen.dineroDelCliente();
        if (dineroDelPedido.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        if (salidas.disponible() && salidas.hayDelPedido(origen.pedidoId())) {
            return BigDecimal.ZERO;   // ese dinero se le regresó al cliente
        }
        if (!disponible() || origen.dueno() == null) {
            // Sin tablas, o pedido viejo sin datos del cliente: como antes, sin registro.
            return dineroDelPedido;
        }
        if (!saldos.hayCancelacionDelPedido(origen.pedidoId())) {
            // Cancelado antes de que existiera el saldo a favor: se anota ahora con lo que pagó.
            saldos.guardar(new MovimientoDeSaldo(origen.dueno(), TipoDeMovimiento.CANCELACION, dineroDelPedido, origen.pedidoId(),
                    LocalDateTime.now(reloj), usuarioId, "Pedido #" + origen.pedidoId() + " cancelado (anotado al transferir)"));
        }
        BigDecimal quedaDelPedido = dineroDelPedido.subtract(saldos.transferidoDesde(origen.pedidoId()));
        BigDecimal saldoDelCliente = saldos.saldoBloqueadoDe(origen.dueno());
        return quedaDelPedido.min(saldoDelCliente).max(BigDecimal.ZERO);
    }

    @Override
    public void transferir(DuenoDelSaldo dueno, BigDecimal monto, int pedidoOrigenId, int pedidoNuevoId, Integer usuarioId) {
        if (!disponible() || dueno == null) {
            return;
        }
        saldos.guardar(new MovimientoDeSaldo(dueno, TipoDeMovimiento.TRANSFERENCIA, monto, pedidoOrigenId, LocalDateTime.now(reloj), usuarioId,
                "Pasado al pedido #" + pedidoNuevoId));
    }

    private void exigirDisponible() {
        if (!disponible()) {
            throw new DineroDevueltoException("El saldo a favor todavía no está listo en este ambiente (falta correr su migración)");
        }
    }
}
