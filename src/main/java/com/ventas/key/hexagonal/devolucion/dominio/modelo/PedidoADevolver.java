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

    /** Techo de cordura para un precio escrito a mano (evita un cero de más). */
    private static final BigDecimal PRECIO_MAXIMO = new BigDecimal("1000000");

    /**
     * Revisa la corrección del precio de una línea de un pedido ya cobrado (pedido del dueño, 2026-12-22: cobró $275 y eran $270) y regresa
     * esa línea. Reglas: el pedido ya está cobrado; la línea existe y no es de una promoción; el precio nuevo es mayor a 0, no pasa del techo
     * y es menor que el de ahora (solo se baja: subirlo dejaría al pedido cobrado con saldo por pagar).
     */
    public LineaDevolvible lineaParaCorregirPrecio(int detalleId, BigDecimal precioNuevo) {
        if (!yaEstaCobrado()) {
            throw new DevolucionException(esDeCredito()
                    ? "El pedido #" + pedidoId + " todavía no está liquidado: su precio se cambia con «Cambiar precio» del detalle"
                    : "El pedido #" + pedidoId + " todavía no está cobrado: el precio se corrige al cobrarlo");
        }
        LineaDevolvible linea = lineas.stream().filter(candidata -> candidata.detalleId() == detalleId).findFirst()
                .orElseThrow(() -> new DevolucionException("La línea " + detalleId + " no es del pedido #" + pedidoId));
        if (linea.esDePromocion()) {
            throw new DevolucionException("«" + linea.nombre() + "» es de una promoción: su precio lo da el combo");
        }
        if (precioNuevo == null || precioNuevo.signum() <= 0) {
            throw new DevolucionException("El precio tiene que ser mayor a 0");
        }
        if (precioNuevo.compareTo(PRECIO_MAXIMO) > 0) {
            throw new DevolucionException("Ese precio es demasiado grande: revisa que no tenga un cero de más");
        }
        BigDecimal precioRedondeado = precioNuevo.setScale(2, java.math.RoundingMode.HALF_UP);
        if (precioRedondeado.compareTo(linea.precioUnitario()) == 0) {
            throw new DevolucionException("«" + linea.nombre() + "» ya tiene ese precio");
        }
        if (precioRedondeado.compareTo(linea.precioUnitario()) > 0) {
            throw new DevolucionException(String.format("En un pedido ya cobrado el precio solo se puede bajar: «%s» está en $%.2f",
                    linea.nombre(), linea.precioUnitario()));
        }
        return linea;
    }

    /** «No se cobró» la diferencia solo cabe en un contado: en un Apartado / Ir pagando lo cobrado son sus pagos registrados. */
    public void exigirQueLaDiferenciaPuedaQuedarSinCobrar() {
        if (esDeCredito()) {
            throw new DevolucionException("En un Apartado o Ir pagando lo cobrado son sus pagos: si un pago se registró de más, "
                    + "anúlalo en «Pagos registrados» y registra el correcto. Aquí elige regresar la diferencia o dejarla a favor");
        }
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
