package com.ventas.key.hexagonal.devolucion.aplicacion.servicio;

import com.ventas.key.hexagonal.devolucion.dominio.excepcion.DevolucionException;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.DineroDeLaDevolucion;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.NotaDeDevolucion;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.PedidoADevolver;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.PiezaDanada;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.PiezasADevolver;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.PiezasDeLinea;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.ResultadoDevolucion;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.entrada.DevolverArticulosCasoUso;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.DineroSobranteEnDevolucionPort;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.PedidoParaDevolverPort;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.PiezasDanadasPort;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * [Hexagonal: Application Service] Orquesta la devolución: revisa las reglas (en el modelo), regresa las piezas buenas al stock,
 * anota las dañadas, baja el pedido y su venta y resuelve el dinero que sobra. La transacción la abre quien lo llama (el controlador).
 */
public class DevolverArticulosService implements DevolverArticulosCasoUso {

    private final PedidoParaDevolverPort pedidos;
    private final PiezasDanadasPort piezasDanadas;
    private final DineroSobranteEnDevolucionPort dinero;
    private final Clock reloj;

    public DevolverArticulosService(PedidoParaDevolverPort pedidos, PiezasDanadasPort piezasDanadas,
                                    DineroSobranteEnDevolucionPort dinero, Clock reloj) {
        this.pedidos = pedidos;
        this.piezasDanadas = piezasDanadas;
        this.dinero = dinero;
        this.reloj = reloj;
    }

    @Override
    public ResultadoDevolucion devolver(int pedidoId, List<PiezasADevolver> piezas, String nota, String destinoDinero, Integer usuarioId) {
        NotaDeDevolucion notaRevisada = NotaDeDevolucion.de(nota);
        PedidoADevolver pedido = pedidos.leerConCandado(pedidoId)
                .orElseThrow(() -> new DevolucionException("Pedido no encontrado: " + pedidoId));
        List<PiezasDeLinea> aplicar = pedido.revisar(piezas);
        boolean hayDanadas = aplicar.stream().anyMatch(piezasDeLinea -> piezasDeLinea.danadas() > 0);
        if (hayDanadas && !piezasDanadas.disponible()) {
            throw new DevolucionException("Falta correr la migración de las devoluciones: todavía no se pueden anotar piezas dañadas");
        }

        LocalDateTime ahora = LocalDateTime.now(reloj);
        for (PiezasDeLinea piezasDeLinea : aplicar) {
            regresarPiezasDeLaLinea(pedidoId, piezasDeLinea, notaRevisada, ahora, usuarioId);
        }
        BigDecimal totalNuevo = pedidos.recalcularTotal(pedidoId);
        pedidos.rehacerVenta(pedidoId, usuarioId);
        DineroDeLaDevolucion dineroQueSobro = dinero.resolver(pedidoId, pedido.totalPedido(), destinoDinero, usuarioId);

        int piezasAlStock = aplicar.stream().mapToInt(PiezasDeLinea::buenas).sum();
        int piezasRotas = aplicar.stream().mapToInt(PiezasDeLinea::danadas).sum();
        BigDecimal perdida = aplicar.stream().map(PiezasDeLinea::perdida).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        pedidos.anotar(pedidoId, renglonDeObservaciones(ahora.toLocalDate(), piezasAlStock, piezasRotas, perdida, notaRevisada,
                dineroQueSobro));
        return new ResultadoDevolucion(pedidoId, piezasAlStock, piezasRotas, perdida, pedido.totalPedido(), totalNuevo, dineroQueSobro);
    }

    @Override
    public Map<LocalDate, BigDecimal> perdidaPorDia(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || desde.isAfter(hasta) || !piezasDanadas.disponible()) {
            return Map.of();
        }
        return piezasDanadas.perdidaPorDia(desde, hasta);
    }

    /** Las piezas salen de la línea; las buenas vuelven al stock y las dañadas se anotan como pérdida. */
    private void regresarPiezasDeLaLinea(int pedidoId, PiezasDeLinea piezasDeLinea, NotaDeDevolucion nota, LocalDateTime ahora,
                                         Integer usuarioId) {
        var linea = piezasDeLinea.linea();
        pedidos.quitarPiezas(pedidoId, linea.detalleId(), piezasDeLinea.total());
        if (piezasDeLinea.buenas() > 0) {
            pedidos.regresarAlStock(linea.varianteId(), linea.productoId(), piezasDeLinea.buenas());
        }
        if (piezasDeLinea.danadas() > 0) {
            piezasDanadas.guardar(new PiezaDanada(pedidoId, linea.varianteId(), linea.productoId(), piezasDeLinea.danadas(),
                    linea.costoUnitario(), nota.texto(), ahora, usuarioId));
        }
    }

    private static String renglonDeObservaciones(LocalDate dia, int piezasAlStock, int piezasRotas, BigDecimal perdida,
                                                 NotaDeDevolucion nota, DineroDeLaDevolucion dineroQueSobro) {
        StringBuilder renglon = new StringBuilder(String.format("[%s] Devolución: %d pieza(s) regresaron al stock", dia, piezasAlStock));
        if (piezasRotas > 0) {
            renglon.append(String.format(", %d dañada(s) (pérdida de $%.2f)", piezasRotas, perdida));
        }
        renglon.append('.');
        if (dineroQueSobro.monto().signum() > 0) {
            renglon.append(' ').append(dineroQueSobro.frase());
        }
        if (nota.texto() != null) {
            renglon.append(" Nota: ").append(nota.texto());
        }
        return renglon.toString();
    }
}
