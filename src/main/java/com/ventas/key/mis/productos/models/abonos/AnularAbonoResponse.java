package com.ventas.key.mis.productos.models.abonos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AnularAbonoResponse {
    /** Cuánto dinero se anuló en total (un pago al grupo suma todas sus partes). */
    private Double montoAnulado;
    private String mensaje;
    private List<PedidoTrasAnular> pedidos;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PedidoTrasAnular {
        private Integer pedidoId;
        private String tipoPedido;
        private String estadoPedido;
        private Double totalPagado;
        private Double saldo;
        private Boolean entregado;
    }
}
