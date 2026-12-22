package com.ventas.key.mis.productos.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Carrito que el admin guardó para venderlo después (tabla {@code carrito_guardado}). Reglas en el
 * dominio hexagonal {@code carritoguardado}; vive aquí solo porque Spring escanea las entidades
 * desde este paquete.
 */
@Entity
@Table(name = "carrito_guardado")
@Getter
@Setter
@NoArgsConstructor
public class CarritoGuardadoFila extends BaseId {

    @Column(name = "nombre", nullable = false, length = 80)
    private String nombre;

    @Column(name = "nota", length = 255)
    private String nota;

    /** GUARDADO, RETOMADO o DESCARTADO. Nunca se borra la fila. */
    @Column(name = "estado", nullable = false, length = 12)
    private String estado;

    @Column(name = "usuario_id", nullable = false)
    private Integer usuarioId;

    @Column(name = "creado", nullable = false)
    private LocalDateTime creado;

    @Column(name = "cerrado")
    private LocalDateTime cerrado;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "carrito_guardado_id", nullable = false)
    @OrderBy("id ASC")
    private List<CarritoGuardadoLineaFila> lineas = new ArrayList<>();
}
