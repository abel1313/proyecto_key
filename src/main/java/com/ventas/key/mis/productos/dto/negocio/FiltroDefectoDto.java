package com.ventas.key.mis.productos.dto.negocio;

import lombok.*;

/** Un filtro puesto por defecto: su valor (texto, número o true) y en cuál de las dos pantallas aplica. */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class FiltroDefectoDto {
    private Object valor;
    /** Aplica en tienda/buscar (solo al personal con sesión). */
    private boolean tienda;
    /** Aplica en productos/buscar. */
    private boolean productos;
}
