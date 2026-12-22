package com.ventas.key.mis.productos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Valor que el dueño le cambió a una regla del negocio (tabla {@code regla_negocio}). Una fila por regla que se cambió;
 * sin fila vale el de fábrica. Reglas en el dominio hexagonal {@code reglasnegocio}; vive aquí solo porque Spring
 * escanea las entidades desde este paquete.
 */
@Entity
@Table(name = "regla_negocio")
@Getter
@Setter
@NoArgsConstructor
public class ReglaNegocioFila {

    /** Nombre de la regla en {@code ReglaDelNegocio} (ej. DIAS_PARA_RECOGER). */
    @Id
    @Column(name = "clave", length = 60)
    private String clave;

    @Column(name = "valor", nullable = false, length = 500)
    private String valor;

    @Column(name = "actualizado", nullable = false)
    private LocalDateTime actualizado;

    @Column(name = "actualizado_por", length = 100)
    private String actualizadoPor;
}
