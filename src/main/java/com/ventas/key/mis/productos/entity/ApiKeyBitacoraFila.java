package com.ventas.key.mis.productos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Bitácora de una API key (tabla {@code api_key_bitacora}). Sin cuerpo ni parámetros. */
@Entity
@Table(name = "api_key_bitacora")
@Getter
@Setter
@NoArgsConstructor
public class ApiKeyBitacoraFila {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "api_key_id", nullable = false)
    private Integer apiKeyId;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    @Column(name = "movimiento", nullable = false, length = 20)
    private String movimiento;

    @Column(name = "usuario_id")
    private Integer usuarioId;

    @Column(name = "metodo", length = 10)
    private String metodo;

    @Column(name = "ruta", length = 200)
    private String ruta;

    @Column(name = "codigo_http")
    private Integer codigoHttp;
}
