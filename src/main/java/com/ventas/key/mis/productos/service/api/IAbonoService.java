package com.ventas.key.mis.productos.service.api;

import com.ventas.key.mis.productos.models.abonos.*;

import java.util.List;

public interface IAbonoService {

    AbonoResponse registrarAbono(int pedidoId, AbonoRequest request);

    List<AbonoResponse> obtenerAbonos(int pedidoId);

    /**
     * Anula un pago dado por error. El motivo es obligatorio. El pedido se recalcula con lo que
     * queda: si ya no cubre el total vuelve a "Falta pagar" (y su venta se borra); un Apartado que
     * ya no esta pagado regresa tambien a "Falta entregar". Un pago al grupo se anula completo.
     */
    AnularAbonoResponse anularAbono(int abonoId, AnularAbonoRequest request);

    /** Los pagos que se anularon en este pedido, con su motivo (el mas reciente primero). */
    List<AbonoAnuladoResponse> obtenerAbonosAnulados(int pedidoId);

    List<EstadoCuentaDto> reporteEstadoCuenta();

    List<ReportePagadosDto> reportePagados();

    List<ReporteCanceladosDto> reporteCancelados();

    CancelarAbonoResponse cancelarPedido(int pedidoId, CancelarAbonoRequest request);

    TransferirAbonoResponse transferirAbono(int pedidoIdOrigen, TransferirAbonoRequest request);

    /**
     * Deja un pedido a credito como dicen sus abonos: si cubren el total queda PAGADO con su venta;
     * si ya no (se movio dinero a otro pedido) vuelve a Apartado / Ir pagando y se borra la venta.
     */
    void ajustarEstadoALosAbonos(int pedidoId, Integer usuarioId);

    /**
     * Despues de editar los articulos de un pedido a credito (R-E1): si estaba PAGADO y lo pagado
     * sigue cubriendo el total, su MISMA venta se queda con su fecha de pago y solo cambian sus
     * lineas, total y ganancia. Si ya no cubre, la venta se borra y vuelve a Apartado / Ir pagando.
     * Si el total quedo abajo de lo pagado, la diferencia queda pendiente hasta que se elija con
     * {@link #resolverDineroDeMas}.
     */
    void ajustarTrasEditarArticulos(int pedidoId, Integer usuarioId);

    /**
     * El dinero de mas de un pedido a credito al que se le bajo el total despues de pagarlo (R-E1):
     * se le regresa al cliente (salida de dinero de hoy) o se le deja a favor. Sin elegir = a favor.
     *
     * @param destinoTexto REGRESARLO, DEJARLO_A_FAVOR o vacio
     */
    DineroDeMasResponse resolverDineroDeMas(int pedidoId, String destinoTexto);

    /**
     * R-G2: la venta del pedido (contado o crédito) se queda con su id y su fecha; sus líneas pasan a ser las del pedido de ahora,
     * con el costo con el que se vendió cada artículo. Si el pedido no tiene venta, no hace nada.
     */
    void rehacerVentaDelPedido(int pedidoId);
}
