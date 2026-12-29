package com.ventas.key.hexagonal.reglasnegocio.infraestructura.dto;

import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaConValor;
import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaDelNegocio;

import java.time.LocalDateTime;

/**
 * [Hexagonal: DTO] Una regla como la pinta la pantalla «Reglas del negocio».
 */
public record ReglaResponse(String clave, String grupo, String tituloGrupo, String tipo, String etiqueta, String ayuda,
                            String valor, String valorDeFabrica, boolean esDeFabrica, int minimo, int maximo,
                            LocalDateTime actualizado, String actualizadoPor) {

    public static ReglaResponse de(ReglaConValor reglaConValor) {
        ReglaDelNegocio regla = reglaConValor.regla();
        return new ReglaResponse(regla.name(), regla.grupo().name(), regla.grupo().titulo(), regla.tipo().name(),
                regla.etiqueta(), regla.ayuda(), reglaConValor.valor(), regla.valorDeFabrica(),
                reglaConValor.esDeFabrica(), regla.minimo(), regla.maximo(), reglaConValor.actualizado(),
                reglaConValor.actualizadoPor());
    }
}
