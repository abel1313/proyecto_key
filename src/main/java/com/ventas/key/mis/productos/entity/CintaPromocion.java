package com.ventas.key.mis.productos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "cinta_promocion")
@Getter @Setter @AllArgsConstructor @NoArgsConstructor
public class CintaPromocion extends BaseId {

    @NotBlank(message = "El texto es requerido")
    @Size(max = 120, message = "El texto no puede superar 120 caracteres")
    @Column(nullable = false, length = 120)
    private String texto;

    @Column(nullable = false)
    private Boolean activo = true;

    @Column(nullable = false)
    private Integer orden = 0;

    /** Lo que ve el cliente al darle clic a la frase (opcional). Columna de migration_cinta_promocion_ligas.sql (2026-12-16). */
    @Size(max = 300, message = "La explicacion no puede superar 300 caracteres")
    @Column(length = 300)
    private String explicacion;

    /** Si trae valor, la frase solo se ve mientras ESA campana este activa y dentro de sus fechas. */
    @Column(name = "campana_id")
    private Integer campanaId;

    /** Si trae valor, la frase solo se ve mientras ESE descuento por cantidad (tabla grupo_precio_cantidad) este activo y en fechas. */
    @Column(name = "grupo_precio_id")
    private Integer descuentoPorCantidadId;
}
