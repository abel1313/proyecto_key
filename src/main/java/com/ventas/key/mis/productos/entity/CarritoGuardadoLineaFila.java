package com.ventas.key.mis.productos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Una línea de un carrito guardado (tabla {@code carrito_guardado_linea}): el artículo, las piezas
 * que aparta y cómo la tenía el carrito del navegador, en JSON.
 */
@Entity
@Table(name = "carrito_guardado_linea")
@Getter
@Setter
@NoArgsConstructor
public class CarritoGuardadoLineaFila extends BaseId {

    @Column(name = "variante_id", nullable = false)
    private Integer varianteId;

    @Column(name = "cantidad", nullable = false)
    private Integer cantidad;

    @Column(name = "detalle", nullable = false, columnDefinition = "TEXT")
    private String detalle;
}
