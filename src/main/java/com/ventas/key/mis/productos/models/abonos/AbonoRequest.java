package com.ventas.key.mis.productos.models.abonos;

import com.ventas.key.mis.productos.models.NotificacionRequest;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AbonoRequest {

    @NotNull(message = "El monto es obligatorio")
    @Positive(message = "El monto debe ser mayor a 0")
    private Double monto;

    private LocalDate fechaPago;

    // EFECTIVO | TRANSFERENCIA  (TARJETA no aplica en crédito — tiene comisión)
    private String metodoPago = "EFECTIVO";

    // Para TRANSFERENCIA: número de referencia
    private String nota;

    /**
     * Parte de {@code monto} que sale del saldo a favor del cliente (R-D1, R8). El resto se cobra con {@code metodoPago}.
     * Null o 0 = no se usa. Con {@code metodoPago = SALDO_A_FAVOR} todo sale del saldo y esto no se lee.
     */
    @jakarta.validation.constraints.PositiveOrZero(message = "Lo que se usa del saldo a favor no puede ser negativo")
    private Double montoConSaldo;

    // Solo EFECTIVO: monto entregado por el cliente para calcular cambio
    private Double montoDado;

    @NotNull(message = "El usuarioId es obligatorio")
    private Integer usuarioId;

    private NotificacionRequest notificacion;

    /** Interno: lo pone el abono al grupo para que sus partes se puedan anular juntas. No viene del cliente. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String pagoRef;
}
