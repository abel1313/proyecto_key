package com.ventas.key.mis.productos.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Un abono que se dio por error y se anuló, con el motivo. Sale de {@code abono_pedido} (así nada
 * que sume abonos lo cuenta) y queda aquí como historial. Ids simples, sin relación JPA: es un registro.
 */
@Entity
@Table(name = "abono_pedido_anulado")
@Getter
@Setter
@NoArgsConstructor
public class AbonoPedidoAnulado extends BaseId {

    @Column(name = "abono_id_original")
    private Integer abonoIdOriginal;

    @Column(name = "pedido_id", nullable = false)
    private Integer pedidoId;

    @Column(nullable = false)
    private Double monto;

    @Column(name = "fecha_pago", nullable = false)
    private LocalDate fechaPago;

    @Column(name = "metodo_pago", nullable = false, length = 15)
    private String metodoPago;

    @Column(length = 200)
    private String nota;

    @Column(name = "monto_dado")
    private Double montoDado;

    @Column(name = "pago_ref", length = 36)
    private String pagoRef;

    @Column(name = "motivo_anulacion", nullable = false, length = 200)
    private String motivoAnulacion;

    @Column(name = "fecha_anulacion", nullable = false)
    private LocalDateTime fechaAnulacion;

    @Column(name = "anulado_por_usuario")
    private Integer anuladoPorUsuario;
}
