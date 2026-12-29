package com.ventas.key.mis.productos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * API key (tabla {@code api_key}). Reglas en el dominio hexagonal {@code apikey}; vive aquí solo
 * porque Spring escanea las entidades desde este paquete. Nunca guarda la clave, solo su SHA-256.
 */
@Entity
@Table(name = "api_key")
@Getter
@Setter
@NoArgsConstructor
public class ApiKeyFila extends BaseId {

    @Column(name = "nombre", nullable = false, length = 60)
    private String nombre;

    @Column(name = "clave_sha256", nullable = false, unique = true, length = 64, columnDefinition = "char(64)")
    private String claveSha256;

    @Column(name = "ultimos4", nullable = false, length = 4, columnDefinition = "char(4)")
    private String ultimos4;

    @Column(name = "rol_id", nullable = false)
    private Integer rolId;

    @Column(name = "modo", nullable = false, length = 25)
    private String modo;

    /** Separados por coma; vacío = ninguno. */
    @Column(name = "permisos_extra", nullable = false, length = 100)
    private String permisosExtra;

    @Column(name = "vence")
    private LocalDateTime vence;

    @Column(name = "ultimo_uso")
    private LocalDateTime ultimoUso;

    @Column(name = "creada", nullable = false)
    private LocalDateTime creada;

    @Column(name = "creada_por", nullable = false)
    private Integer creadaPor;

    @Column(name = "revocada")
    private LocalDateTime revocada;

    @Column(name = "revocada_por")
    private Integer revocadaPor;
}
