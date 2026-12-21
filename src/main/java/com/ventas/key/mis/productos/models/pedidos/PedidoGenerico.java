package com.ventas.key.mis.productos.models.pedidos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PedidoGenerico {

    private ClienteQuery cliente;
    private PedidoQuery pedido;
    private Integer pagosYMesesId;
    /**
     * Lo que el cliente paga con su saldo a favor al cobrar este pedido de contado (R12 de dinerodevuelto). Null o 0 = no se
     * usa; con saldo, el resto se cobra en efectivo o transferencia.
     */
    @jakarta.validation.constraints.PositiveOrZero(message = "Lo que se usa del saldo a favor no puede ser negativo")
    private Double montoConSaldo;

    public PedidoGenerico(ClienteQuery cliente, PedidoQuery pedido, Integer pagosYMesesId) {
        this(cliente, pedido, pagosYMesesId, null);
    }
}
