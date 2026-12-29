package com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MotivoDeEscalada;

/**
 * Avisa al administrador, fuera de la pantalla, que una conversación lo necesita (regla R13). Nunca debe
 * lanzar excepción: si el aviso falla, la conversación sigue igual (el correo es un extra, no parte de la respuesta).
 * [Hexagonal: Driven Port]
 */
public interface AvisoAlAdministradorPort {

    void conversacionNecesitaPersona(String telefono, String nombre, String ultimoMensaje, MotivoDeEscalada motivo);

    /** Un cliente escribió después de gastar sus mensajes del día: el bot ya no le contesta hasta mañana (R11). Uno por número y por día. */
    void clienteLlegoAlLimiteDelDia(String telefono, String nombre, String ultimoMensaje, int limiteDiario);

    /** Igual, pero dice si el cliente venía en medio de una compra (para que el administrador la retome y no crea que es spam). Por omisión no lo dice. */
    default void clienteLlegoAlLimiteDelDia(String telefono, String nombre, String ultimoMensaje, int limiteDiario, boolean conVentaEnCurso) {
        clienteLlegoAlLimiteDelDia(telefono, nombre, ultimoMensaje, limiteDiario);
    }

    /** Modo de prueba (R31): escribió un número que NO es de prueba. El bot solo lo saludó; el administrador le contesta a mano. */
    void mensajeDeNumeroNoDePrueba(String telefono, String nombre, String mensaje);
}
