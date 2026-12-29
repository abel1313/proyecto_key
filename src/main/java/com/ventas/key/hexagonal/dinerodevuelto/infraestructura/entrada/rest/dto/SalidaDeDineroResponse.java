package com.ventas.key.hexagonal.dinerodevuelto.infraestructura.entrada.rest.dto;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.SalidaDeDinero;

import java.math.BigDecimal;

/** Una salida de dinero para la lista. */
public record SalidaDeDineroResponse(BigDecimal monto, int pedidoId, String motivo, String fechaHora, Integer usuarioId) {

    public static SalidaDeDineroResponse de(SalidaDeDinero salida) {
        return new SalidaDeDineroResponse(salida.monto(), salida.pedidoId(), salida.motivo(), salida.fechaHora().toString(), salida.usuarioId());
    }
}
