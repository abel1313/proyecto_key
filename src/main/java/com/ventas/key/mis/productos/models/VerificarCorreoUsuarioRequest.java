package com.ventas.key.mis.productos.models;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class VerificarCorreoUsuarioRequest {

    @NotBlank(message = "El nombre de usuario o correo es obligatorio")
    private String userName;

    /**
     * R-02 (QA 2026-12-12): el codigo siempre son 6 digitos. Validarlo aqui hace que "abcdef" o
     * "12345" respondan 400 sin llegar al servicio, asi un error de dedo no gasta uno de los 5
     * intentos.
     */
    @NotBlank(message = "El codigo es obligatorio")
    @Pattern(regexp = "\\d{6}", message = "El codigo debe tener 6 digitos")
    private String codigo;
}
