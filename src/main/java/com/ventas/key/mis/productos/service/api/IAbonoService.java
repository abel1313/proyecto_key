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
     * Despues de editar los articulos de un pedido a credito: si ya estaba PAGADO su venta se
     * rehace con los articulos nuevos, y el estado queda como corresponde a los abonos. La cuenta
     * es solo de ese pedido; lo que sobre es saldo a favor de su cliente.
     */
    void ajustarTrasEditarArticulos(int pedidoId, Integer usuarioId);
}
