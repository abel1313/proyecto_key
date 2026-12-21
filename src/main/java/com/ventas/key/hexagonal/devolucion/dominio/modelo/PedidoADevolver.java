package com.ventas.key.hexagonal.devolucion.dominio.modelo;

import com.ventas.key.hexagonal.devolucion.dominio.excepcion.DevolucionException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Un pedido ya cobrado al que el cliente le regresa piezas (R-G2 y sección 9 de la doc 162). Solo se puede devolver de un pedido de
 * contado cobrado (estado «Entregado») o de un Apartado / Ir pagando liquidado (estado «PAGADO»): uno que se sigue pagando se edita
 * con el − de siempre.
 */
public record PedidoADevolver(int pedidoId, String tipoPedido, String estadoPedido, BigDecimal totalPedido,
                              List<LineaDevolvible> lineas) {

    private static final Set<String> TIPOS_CREDITO = Set.of("APARTADO", "FIADO");

    public boolean esDeCredito() {
        return TIPOS_CREDITO.contains(tipoPedido);
    }

    /** Contado cobrado o crédito liquidado. */
    public boolean yaEstaCobrado() {
        return esDeCredito() ? "PAGADO".equals(estadoPedido) : "Entregado".equals(estadoPedido);
    }

    /**
     * Revisa lo que se quiere devolver contra las reglas y lo regresa listo para aplicar, una entrada por línea tocada.
     * Reglas: el pedido ya está cobrado; cada línea existe y sale una sola vez; buenas y dañadas no son negativas y suman al menos 1;
     * no se devuelven más piezas de las que tiene la línea; una promoción se devuelve completa (todas sus líneas, todas sus piezas);
     * y no se devuelve todo el pedido (para eso se cancela).
     */
    public List<PiezasDeLinea> revisar(List<PiezasADevolver> piezas) {
        if (!yaEstaCobrado()) {
            throw new DevolucionException(esDeCredito()
                    ? "El pedido #" + pedidoId + " todavía no está liquidado: para quitarle piezas usa el − del detalle"
                    : "El pedido #" + pedidoId + " todavía no está cobrado: para quitarle piezas usa el − del detalle");
        }
        if (piezas == null || piezas.isEmpty()) {
            throw new DevolucionException("Elige al menos una pieza para devolver");
        }
        Map<Integer, LineaDevolvible> lineasPorId = new HashMap<>();
        lineas.forEach(linea -> lineasPorId.put(linea.detalleId(), linea));

        List<PiezasDeLinea> aplicar = new ArrayList<>();
        Set<Integer> lineasVistas = new HashSet<>();
        for (PiezasADevolver pedidoDeLinea : piezas) {
            LineaDevolvible linea = lineasPorId.get(pedidoDeLinea.detalleId());
            if (linea == null) {
                throw new DevolucionException("La línea " + pedidoDeLinea.detalleId() + " no es del pedido #" + pedidoId);
            }
            if (!lineasVistas.add(linea.detalleId())) {
                throw new DevolucionException("«" + linea.nombre() + "» viene dos veces en la devolución");
            }
            if (pedidoDeLinea.buenas() < 0 || pedidoDeLinea.danadas() < 0) {
                throw new DevolucionException("Las piezas de «" + linea.nombre() + "» no pueden ser negativas");
            }
            if (pedidoDeLinea.total() == 0) {
                continue;
            }
            if (pedidoDeLinea.total() > linea.cantidad()) {
                throw new DevolucionException(String.format("De «%s» solo hay %d en el pedido y se quieren devolver %d",
                        linea.nombre(), linea.cantidad(), pedidoDeLinea.total()));
            }
            aplicar.add(new PiezasDeLinea(linea, pedidoDeLinea.buenas(), pedidoDeLinea.danadas()));
        }
        if (aplicar.isEmpty()) {
            throw new DevolucionException("Elige al menos una pieza para devolver");
        }
        exigirPromocionesCompletas(aplicar);
        exigirQueQuedeAlgo(aplicar);
        return aplicar;
    }

    /** Un combo existe porque se llevan todas sus piezas juntas: o regresa completo, o no regresa. */
    private void exigirPromocionesCompletas(List<PiezasDeLinea> aplicar) {
        Map<Integer, Integer> devueltasPorLinea = new HashMap<>();
        aplicar.forEach(piezasDeLinea -> devueltasPorLinea.put(piezasDeLinea.linea().detalleId(), piezasDeLinea.total()));
        Set<Integer> promocionesTocadas = new HashSet<>();
        aplicar.stream().filter(piezasDeLinea -> piezasDeLinea.linea().esDePromocion())
                .forEach(piezasDeLinea -> promocionesTocadas.add(piezasDeLinea.linea().promocionId()));
        for (LineaDevolvible linea : lineas) {
            if (linea.esDePromocion() && promocionesTocadas.contains(linea.promocionId())
                    && devueltasPorLinea.getOrDefault(linea.detalleId(), 0) != linea.cantidad()) {
                throw new DevolucionException("«" + linea.nombre() + "» es de una promoción: la promoción se devuelve completa, "
                        + "con todas sus piezas");
            }
        }
    }

    private void exigirQueQuedeAlgo(List<PiezasDeLinea> aplicar) {
        int piezasDelPedido = lineas.stream().mapToInt(LineaDevolvible::cantidad).sum();
        int piezasDevueltas = aplicar.stream().mapToInt(PiezasDeLinea::total).sum();
        if (piezasDevueltas >= piezasDelPedido) {
            throw new DevolucionException("Se devolvería todo el pedido #" + pedidoId + ": para eso cancélalo");
        }
    }
}
