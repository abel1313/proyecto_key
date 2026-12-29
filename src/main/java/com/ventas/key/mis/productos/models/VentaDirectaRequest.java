package com.ventas.key.mis.productos.models;

import com.ventas.key.mis.productos.dto.ClienteSinRegistroDto;
import com.ventas.key.mis.productos.models.NotificacionRequest;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class VentaDirectaRequest {
    private int usuarioId;
    private int clienteId;
    private Integer pagosYMesesId; // null cuando tipoPedido = APARTADO | FIADO
    private ClienteSinRegistroDto clienteSinRegistroDto; // fallback: crea uno nuevo si no viene clienteSinRegistroId
    private Integer clienteSinRegistroId; // flujo nuevo: registro ya creado/verificado via /v1/clientes-sin-registro
    private List<DetalleVentaDto> detalles;
    private String tipoPedido; // null/"NORMAL" = venta inmediata; "APARTADO"|"FIADO" = crédito
    private String observaciones;
    private NotificacionRequest notificacion;
    private Double montoDado; // cuánto entregó el cliente (EFECTIVO) — para calcular cambio en el ticket
    /**
     * Contado: lo que el cliente paga con su saldo a favor (R12 de dinerodevuelto). Solo con un cliente sin registro elegido; el
     * resto se cobra en efectivo o transferencia. Null o 0 = no se usa.
     */
    @jakarta.validation.constraints.PositiveOrZero(message = "Lo que se usa del saldo a favor no puede ser negativo")
    private Double montoConSaldo;

    // Datos de entrega — todos opcionales; si se dejan vacios aqui, se pueden completar despues
    // via PUT /v1/pedidos/{id}/entrega.
    private String nombreReceptor;
    private String direccionEntrega;
    private Double latitud;
    private Double longitud;
    private String referencias;
    private Integer lugarEntregaId;
    private String urlFacebook;
    private LocalDate fechaEntrega;

    /**
     * "¿Ya se lo llevó?" (dominio entrega, 2026-10-06). null = como siempre: contado e Ir pagando se
     * lo llevan en ese momento, un Apartado no. Un Apartado nunca nace entregado.
     */
    private Boolean entregado;

    /** Campaña vigente: código del cliente, check «Cliente recurrente» y aviso de privacidad. null = sin campaña. */
    private CampanaVentaRequest campana;
}