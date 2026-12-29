package com.ventas.key.mis.productos.models.abonos;

import com.ventas.key.mis.productos.models.NotificacionRequest;
import lombok.Data;

@Data
public class CancelarAbonoRequest {
    private String motivo;
    private NotificacionRequest notificacion;
    /**
     * Qué pasa con el dinero que ya pagó el cliente (R-D1): REGRESARLO o DEJARLO_A_FAVOR. Vacío = se queda a favor del
     * cliente (si el pedido tiene datos del cliente; si no, hay que elegir regresarlo).
     */
    private String destinoDinero;
}
