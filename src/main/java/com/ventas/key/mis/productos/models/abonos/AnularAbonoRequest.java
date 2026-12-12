package com.ventas.key.mis.productos.models.abonos;

import lombok.Data;

@Data
public class AnularAbonoRequest {
    /** Obligatorio: sin motivo no se anula (queda en el historial de pagos anulados). Máximo 200 caracteres. */
    private String motivo;
}
