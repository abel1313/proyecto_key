package com.ventas.key.mis.productos.models.abonos;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CancelarAbonoResponse {
    private Integer pedidoId;
    private String tipoPedido;
    private String estadoPedido;
    private Double totalPagado;
    private Double totalPendiente;
    private boolean stockDevuelto;
    private String mensaje;
    private Boolean correoEnviado;
    private Boolean whatsappEnviado;
    private List<String> erroresEnvio;
    /** REGRESARLO o DEJARLO_A_FAVOR; no viene si no había dinero en juego. */
    private String destinoDinero;
    /** El dinero que se regresó o quedó a favor. */
    private Double montoDelCliente;
    /** Lo que el cliente tiene a favor después de cancelar (solo con DEJARLO_A_FAVOR). */
    private Double saldoAFavor;

    public CancelarAbonoResponse(Integer pedidoId, String tipoPedido, String estadoPedido, Double totalPagado, Double totalPendiente,
                                 boolean stockDevuelto, String mensaje, Boolean correoEnviado, Boolean whatsappEnviado,
                                 List<String> erroresEnvio) {
        this.pedidoId = pedidoId;
        this.tipoPedido = tipoPedido;
        this.estadoPedido = estadoPedido;
        this.totalPagado = totalPagado;
        this.totalPendiente = totalPendiente;
        this.stockDevuelto = stockDevuelto;
        this.mensaje = mensaje;
        this.correoEnviado = correoEnviado;
        this.whatsappEnviado = whatsappEnviado;
        this.erroresEnvio = erroresEnvio;
    }
}
