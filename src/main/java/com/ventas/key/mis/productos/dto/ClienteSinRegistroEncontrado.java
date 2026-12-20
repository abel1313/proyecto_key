package com.ventas.key.mis.productos.dto;

import com.ventas.key.mis.productos.entity.ClienteSinRegistro;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Un cliente sin registro que ya compró, como lo muestra la búsqueda de Venta directa. Sin el código de verificación ni la
 * fecha de nacimiento: solo lo que la cajera necesita para reconocerlo.
 */
public record ClienteSinRegistroEncontrado(Integer id, String nombrePersona, String apeidoPaterno, String nombreCompleto,
                                           String numeroTelefonico, String correoElectronico, boolean correoVerificado) {

    public static ClienteSinRegistroEncontrado de(ClienteSinRegistro cliente) {
        String nombreCompleto = Stream.of(cliente.getNombrePersona(), cliente.getSegundoNombre(), cliente.getApeidoPaterno(),
                        cliente.getApeidoMaterno())
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(parte -> !parte.isEmpty())
                .collect(Collectors.joining(" "));
        return new ClienteSinRegistroEncontrado(cliente.getId(), cliente.getNombrePersona(), cliente.getApeidoPaterno(), nombreCompleto,
                cliente.getNumeroTelefonico(), cliente.getCorreoElectronico(), Boolean.TRUE.equals(cliente.getCorreoVerificado()));
    }
}
