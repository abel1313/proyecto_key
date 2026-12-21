package com.ventas.key.mis.productos.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Excepción de ✏️ Editar por usuario individual, encima de lo que ya da su rol vía
// rol_submenu_escritura (falla 1.3.4 de QA, 2026-12-14: a una persona solo se le podía dar Ver).
// concedido=true  -> puede editar esa pantalla aunque su rol no lo dé.
// concedido=false -> no puede editarla aunque su rol sí lo dé.
// Fórmula: editables = ((editables_del_rol U {concedido=true}) - {concedido=false}) ∩ pantallas_que_ve
// Editar sin Ver no sirve: si la persona no ve la pantalla, esta fila no le da nada.
@Entity
@Table(name = "usuario_submenu_escritura",
        uniqueConstraints = @UniqueConstraint(columnNames = {"usuario_id", "submenu_id"}))
@Getter @Setter @AllArgsConstructor @NoArgsConstructor
public class UsuarioSubmenuEscritura extends BaseId {

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "submenu_id", nullable = false)
    private Submenu submenu;

    @Column(nullable = false)
    private Boolean concedido;
}
