package com.ventas.key.hexagonal.reglasnegocio.dominio.modelo;

import java.time.LocalDateTime;

/**
 * [Hexagonal: Domain] [Clean: Entity] Una regla con el valor que vale hoy y si es el de fábrica.
 */
public record ReglaConValor(ReglaDelNegocio regla, String valor, boolean esDeFabrica, LocalDateTime actualizado,
                            String actualizadoPor) {

    /** RN5: sin nada guardado, o con algo que ya no cumple la regla, vale el de fábrica. */
    public static ReglaConValor de(ReglaDelNegocio regla, ValorGuardado guardado) {
        if (guardado == null) {
            return new ReglaConValor(regla, regla.valorDeFabrica(), true, null, null);
        }
        String valor = regla.valorQueVale(guardado.valor());
        return new ReglaConValor(regla, valor, valor.equals(regla.valorDeFabrica()), guardado.actualizado(),
                guardado.actualizadoPor());
    }
}
