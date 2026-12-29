package com.ventas.key.mis.productos.models.pedidos;

import lombok.Data;

/**
 * Regresar a «Falta pagar» un pedido que se marcó cobrado de contado por error (2026-12-22, pedido del dueño).
 *
 * @param motivo por qué se regresa, obligatorio: queda escrito en las observaciones del pedido
 */
@Data
public class RegresarAFaltaPagarRequest {

    private String motivo;
}
