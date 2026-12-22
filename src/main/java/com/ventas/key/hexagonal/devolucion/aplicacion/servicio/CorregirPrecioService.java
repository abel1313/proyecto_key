package com.ventas.key.hexagonal.devolucion.aplicacion.servicio;

import com.ventas.key.hexagonal.devolucion.dominio.excepcion.DevolucionException;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.DineroDeLaDevolucion;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.LineaDevolvible;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.NotaDeDevolucion;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.PedidoADevolver;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.ResultadoCorreccionDePrecio;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.entrada.CorregirPrecioCasoUso;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.DineroSobranteEnDevolucionPort;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.PedidoParaDevolverPort;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;

/**
 * [Hexagonal: Application Service] Orquesta la corrección del precio de un pedido cobrado: revisa las reglas (en el modelo), fija el precio,
 * baja el pedido y su venta y resuelve la diferencia. La transacción la abre quien lo llama.
 */
public class CorregirPrecioService implements CorregirPrecioCasoUso {

    private final PedidoParaDevolverPort pedidos;
    private final DineroSobranteEnDevolucionPort dinero;
    private final Clock reloj;

    public CorregirPrecioService(PedidoParaDevolverPort pedidos, DineroSobranteEnDevolucionPort dinero, Clock reloj) {
        this.pedidos = pedidos;
        this.dinero = dinero;
        this.reloj = reloj;
    }

    @Override
    public ResultadoCorreccionDePrecio corregir(int pedidoId, int detalleId, BigDecimal precioNuevo, String destinoDinero, String nota,
                                                Integer usuarioId) {
        NotaDeDevolucion notaRevisada = NotaDeDevolucion.de(nota);
        PedidoADevolver pedido = pedidos.leerConCandado(pedidoId)
                .orElseThrow(() -> new DevolucionException("Pedido no encontrado: " + pedidoId));
        LineaDevolvible linea = pedido.lineaParaCorregirPrecio(detalleId, precioNuevo);
        boolean laDiferenciaNoSeCobro = DineroDeLaDevolucion.NO_SE_COBRO.equalsIgnoreCase(
                destinoDinero == null ? "" : destinoDinero.trim());
        if (laDiferenciaNoSeCobro) {
            pedido.exigirQueLaDiferenciaPuedaQuedarSinCobrar();
        }

        BigDecimal precioCorregido = precioNuevo.setScale(2, RoundingMode.HALF_UP);
        pedidos.fijarPrecio(pedidoId, detalleId, precioCorregido);
        BigDecimal totalNuevo = pedidos.recalcularTotal(pedidoId);
        pedidos.rehacerVenta(pedidoId, usuarioId);
        DineroDeLaDevolucion queSePasoConLaDiferencia = laDiferenciaNoSeCobro
                ? diferenciaQueNoSeCobro(pedidoId, pedido.totalPedido(), totalNuevo)
                : dinero.resolver(pedidoId, pedido.totalPedido(), destinoDinero, usuarioId);

        pedidos.anotar(pedidoId, renglonDeObservaciones(LocalDate.now(reloj), linea, precioCorregido, pedido.totalPedido(), totalNuevo,
                queSePasoConLaDiferencia, notaRevisada));
        return new ResultadoCorreccionDePrecio(pedidoId, linea.nombre(), linea.precioUnitario(), precioCorregido, pedido.totalPedido(),
                totalNuevo, queSePasoConLaDiferencia);
    }

    private DineroDeLaDevolucion diferenciaQueNoSeCobro(int pedidoId, BigDecimal totalAntes, BigDecimal totalNuevo) {
        pedidos.bajarLoCobradoAlTotal(pedidoId);
        return DineroDeLaDevolucion.noSeCobro(totalAntes.subtract(totalNuevo).setScale(2, RoundingMode.HALF_UP));
    }

    private static String renglonDeObservaciones(LocalDate dia, LineaDevolvible linea, BigDecimal precioNuevo, BigDecimal totalAntes,
                                                 BigDecimal totalNuevo, DineroDeLaDevolucion queSePasoConLaDiferencia,
                                                 NotaDeDevolucion nota) {
        StringBuilder renglon = new StringBuilder(String.format("[%s] Precio corregido: «%s» de $%.2f a $%.2f (total $%.2f a $%.2f).",
                dia, linea.nombre(), linea.precioUnitario(), precioNuevo, totalAntes, totalNuevo));
        if (queSePasoConLaDiferencia.monto().signum() > 0) {
            renglon.append(' ').append(queSePasoConLaDiferencia.frase());
        }
        if (nota.texto() != null) {
            renglon.append(" Nota: ").append(nota.texto());
        }
        return renglon.toString();
    }
}
