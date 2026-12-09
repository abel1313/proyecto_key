package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.time.Duration;
import java.time.Instant;

/**
 * Fase C — Lo que el SISTEMA ya preguntó del pedido después de la identidad (R35): lugar, forma de pago, teléfono, correo, nota y
 * aviso de privacidad. Es inmutable; cada respuesta del cliente produce uno nuevo ({@link PreguntasDeDatos}). Se guarda en
 * {@code whatsapp_estado_compra}, así que sobrevive a un reinicio.
 *
 * <p>Un campo en {@code null} = todavía no se ha preguntado. La nota usa {@code tieneNota} (false = dijo que no quiere nota).</p>
 *
 * @param lugar              nombre del lugar elegido del catálogo (null si recoge en el local o aún no elige)
 * @param recogerEnLocal     eligió recoger en el local
 * @param irPagando          true = Ir pagando, false = Apartado
 * @param usarTelefonoDeWhatsapp lo contactan al mismo número desde el que escribe
 * @param telefono           10 dígitos cuando dio otro número
 * @param correoPorConfirmar el correo que acaba de escribir y espera su «sí, está bien»
 * @param esperando          el paso que se le acaba de preguntar; null = en pausa (se fue a otra cosa) o ya terminó
 * @param volverAlResumen    el cliente pidió cambiar un dato: al terminar ese paso se arma el resumen de nuevo
 */
public record DatosDelPedido(String lugar, Boolean recogerEnLocal, Boolean irPagando, Boolean usarTelefonoDeWhatsapp, String telefono,
                             String correo, String correoPorConfirmar, Boolean tieneNota, String nota, Boolean aceptaPrivacidad,
                             PasoDeDatos esperando, boolean volverAlResumen, Instant actualizadoEn) {

    /** Lo que dura sin moverse; pasado este tiempo se olvida y se le pregunta de nuevo. */
    public static final Duration VIGENCIA = Duration.ofHours(12);

    public static DatosDelPedido nuevo(Instant ahora) {
        return new DatosDelPedido(null, null, null, null, null, null, null, null, null, null, null, false, ahora);
    }

    public boolean vigente(Instant ahora) {
        return actualizadoEn != null && ahora.isBefore(actualizadoEn.plus(VIGENCIA));
    }

    public boolean tieneLugar() {
        return recogerEnLocal != null && (recogerEnLocal || (lugar != null && !lugar.isBlank()));
    }

    /** El siguiente dato que falta, en el orden acordado; null = ya están todos. */
    public PasoDeDatos siguientePaso() {
        if (!tieneLugar()) {
            return PasoDeDatos.LUGAR;
        }
        if (irPagando == null) {
            return PasoDeDatos.FORMA_DE_PAGO;
        }
        if (usarTelefonoDeWhatsapp == null || (!usarTelefonoDeWhatsapp && (telefono == null || telefono.isBlank()))) {
            return PasoDeDatos.TELEFONO;
        }
        if (correo == null || correo.isBlank()) {
            return correoPorConfirmar == null ? PasoDeDatos.CORREO : PasoDeDatos.CONFIRMAR_CORREO;
        }
        if (tieneNota == null) {
            return PasoDeDatos.NOTA;
        }
        if (!Boolean.TRUE.equals(aceptaPrivacidad)) {
            return PasoDeDatos.PRIVACIDAD;
        }
        return null;
    }

    public boolean completos() {
        return siguientePaso() == null;
    }

    /** Fase F: el correo del pedido anterior (el cliente confirmó que usa los mismos datos): ya no se le pregunta. */
    public DatosDelPedido conCorreoDeAntes(String correoAnterior, Instant ahora) {
        return new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, correoAnterior, null,
                tieneNota, nota, aceptaPrivacidad, esperando, volverAlResumen, ahora);
    }

    // ---- «withers» ----------------------------------------------------------------------------------------------------

    public DatosDelPedido esperandoA(PasoDeDatos paso, Instant ahora) {
        return new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, correo, correoPorConfirmar,
                tieneNota, nota, aceptaPrivacidad, paso, volverAlResumen, ahora);
    }

    public DatosDelPedido enPausa(Instant ahora) {
        return esperandoA(null, ahora);
    }

    DatosDelPedido conVolverAlResumen(boolean v, Instant ahora) {
        return new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, correo, correoPorConfirmar,
                tieneNota, nota, aceptaPrivacidad, esperando, v, ahora);
    }

    DatosDelPedido conLugar(String nombre, boolean recoger, Instant ahora) {
        return new DatosDelPedido(recoger ? null : nombre, recoger, irPagando, usarTelefonoDeWhatsapp, telefono, correo, correoPorConfirmar,
                tieneNota, nota, aceptaPrivacidad, esperando, volverAlResumen, ahora);
    }

    DatosDelPedido conFormaDePago(boolean irPagando, Instant ahora) {
        return new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, correo, correoPorConfirmar,
                tieneNota, nota, aceptaPrivacidad, esperando, volverAlResumen, ahora);
    }

    DatosDelPedido conTelefono(boolean usarWhatsapp, String diezDigitos, Instant ahora) {
        return new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarWhatsapp, usarWhatsapp ? null : diezDigitos, correo,
                correoPorConfirmar, tieneNota, nota, aceptaPrivacidad, esperando, volverAlResumen, ahora);
    }

    /** Escribió un correo: queda por confirmar (el anterior, si lo había, se borra para que se vuelva a confirmar). */
    DatosDelPedido conCorreoPorConfirmar(String v, Instant ahora) {
        return new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, null, v,
                tieneNota, nota, aceptaPrivacidad, esperando, volverAlResumen, ahora);
    }

    DatosDelPedido conCorreoConfirmado(Instant ahora) {
        return new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, correoPorConfirmar, null,
                tieneNota, nota, aceptaPrivacidad, esperando, volverAlResumen, ahora);
    }

    DatosDelPedido sinCorreo(Instant ahora) {
        return new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, null, null,
                tieneNota, nota, aceptaPrivacidad, esperando, volverAlResumen, ahora);
    }

    DatosDelPedido conNota(boolean tiene, String texto, Instant ahora) {
        return new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, correo, correoPorConfirmar,
                tiene, tiene ? texto : "", aceptaPrivacidad, esperando, volverAlResumen, ahora);
    }

    DatosDelPedido conPrivacidad(boolean acepta, Instant ahora) {
        return new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, correo, correoPorConfirmar,
                tieneNota, nota, acepta, esperando, volverAlResumen, ahora);
    }

    /** Borra un dato para volver a preguntarlo (el cliente pidió cambiarlo). */
    DatosDelPedido sinElDatoDe(PasoDeDatos paso, Instant ahora) {
        return switch (paso) {
            case LUGAR -> new DatosDelPedido(null, null, irPagando, usarTelefonoDeWhatsapp, telefono, correo, correoPorConfirmar,
                    tieneNota, nota, aceptaPrivacidad, esperando, volverAlResumen, ahora);
            case FORMA_DE_PAGO -> new DatosDelPedido(lugar, recogerEnLocal, null, usarTelefonoDeWhatsapp, telefono, correo, correoPorConfirmar,
                    tieneNota, nota, aceptaPrivacidad, esperando, volverAlResumen, ahora);
            case TELEFONO -> new DatosDelPedido(lugar, recogerEnLocal, irPagando, null, null, correo, correoPorConfirmar,
                    tieneNota, nota, aceptaPrivacidad, esperando, volverAlResumen, ahora);
            case CORREO, CONFIRMAR_CORREO -> sinCorreo(ahora);
            case NOTA -> new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, correo, correoPorConfirmar,
                    null, null, aceptaPrivacidad, esperando, volverAlResumen, ahora);
            case PRIVACIDAD -> new DatosDelPedido(lugar, recogerEnLocal, irPagando, usarTelefonoDeWhatsapp, telefono, correo, correoPorConfirmar,
                    tieneNota, nota, null, esperando, volverAlResumen, ahora);
        };
    }
}
