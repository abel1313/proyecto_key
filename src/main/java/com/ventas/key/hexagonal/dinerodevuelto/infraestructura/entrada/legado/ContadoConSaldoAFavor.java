package com.ventas.key.hexagonal.dinerodevuelto.infraestructura.entrada.legado;

import com.ventas.key.hexagonal.comisionterminal.dominio.modelo.ComisionDeTerminal;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.SaldoAFavorCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.infraestructura.salida.persistencia.PedidoACancelarDesdeEntidad;
import com.ventas.key.mis.productos.entity.PagosYMeses;
import com.ventas.key.mis.productos.entity.Pedido;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * [Hexagonal: Driving Adapter] Lo que usan las ventas de contado de siempre (venta directa y 💵 Cobrar de Mis pedidos) para
 * pagar con el saldo a favor (R12). Traduce el pedido y la forma de pago a lo que pide el caso de uso; corre dentro de la
 * transacción de la venta, así que si algo falla no queda ni la venta ni el pago con saldo.
 */
@Component
public class ContadoConSaldoAFavor {

    private final SaldoAFavorCasoUso saldoAFavor;

    public ContadoConSaldoAFavor(SaldoAFavorCasoUso saldoAFavor) {
        this.saldoAFavor = saldoAFavor;
    }

    /**
     * @param pedido         ya guardado (hace falta su número y su cliente)
     * @param totalDelPedido lo que vale la venta
     * @param formaDelResto  con la que se cobra lo que no sale del saldo
     * @param montoConSaldo  lo que paga con su saldo; null o 0 = no se usa
     */
    public void pagar(Pedido pedido, double totalDelPedido, PagosYMeses formaDelResto, Double montoConSaldo, Integer usuarioId) {
        if (montoConSaldo == null || montoConSaldo <= 0) {
            return;
        }
        saldoAFavor.pagarContadoCon(PedidoACancelarDesdeEntidad.duenoDelSaldo(pedido), centavos(montoConSaldo), centavos(totalDelPedido),
                seCobraSinTerminal(formaDelResto), pedido.getId(), usuarioId);
    }

    private static boolean seCobraSinTerminal(PagosYMeses formaDelResto) {
        return formaDelResto != null && formaDelResto.getTipoPago() != null
                && ComisionDeTerminal.formaDePagoSinTerminal(formaDelResto.getTipoPago().getFormaPago());
    }

    private static BigDecimal centavos(double monto) {
        return BigDecimal.valueOf(monto).setScale(2, RoundingMode.HALF_UP);
    }
}
