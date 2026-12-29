package com.ventas.key.mis.productos.models;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegistroRequest {

    @NotBlank(message = "El nombre de usuario es obligatorio")
    @Size(min = 3, max = 100, message = "El nombre de usuario debe tener entre 3 y 100 caracteres")
    // Sin signos de HTML: el nombre de usuario se muestra al administrador (avisos, tablas) y un <img onerror=…> ejecutaba script en su sesion.
    @Pattern(regexp = "^[^<>\"'&`]*$", message = "El nombre de usuario no puede llevar los signos < > \" ' & `")
    private String userName;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, max = 200, message = "La contraseña debe tener entre 8 y 200 caracteres")
    private String password;

    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email debe tener un formato valido")
    // B2.4 (QA 2026-12-12): @Email acepta "usuario@dominio" sin punto; ese correo nunca recibe el
    // codigo y la cuenta queda sin poder verificarse.
    @Pattern(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "El email debe tener un formato valido")
    @Size(max = 150, message = "El email no puede superar los 150 caracteres")
    private String email;

    @AssertTrue(message = "Debes aceptar el aviso de privacidad para registrarte")
    private boolean aceptoPrivacidad;

    /**
     * Aceptación de los Términos y condiciones (2026-10-07). Nullable a propósito: un front de
     * antes no lo manda y se sigue registrando igual; {@code false} explícito sí se rechaza.
     */
    private Boolean aceptoTerminos;
}
