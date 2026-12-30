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

/** Un correo que se intentó mandar (tabla {@code correo_enviado}). Nunca el contenido. */
@Entity
@Table(name = "correo_enviado")
@Getter
@Setter
@NoArgsConstructor
public class CorreoEnviadoFila {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    @Column(name = "destinatario", nullable = false)
    private String destinatario;

    @Column(name = "asunto", nullable = false)
    private String asunto;

    @Column(name = "resultado", nullable = false, length = 10)
    private String resultado;

    @Column(name = "error")
    private String error;
}
