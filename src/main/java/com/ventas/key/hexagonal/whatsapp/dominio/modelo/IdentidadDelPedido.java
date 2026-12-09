package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * R35 — Quién hace el pedido y quién lo recibe, preguntado por el SISTEMA con pasos fijos (no por la IA). Es inmutable: cada
 * respuesta del cliente produce una identidad nueva ({@link PreguntasDeIdentidad}).
 *
 * <p>Un campo en {@code null} = todavía no se ha preguntado. Un texto vacío ({@code ""}) = se preguntó y el cliente dijo que no
 * tiene o que no lo quiere dar: no se vuelve a preguntar nunca.</p>
 *
 * <p>Los nombres de los campos son los del formulario «Cliente sin registro» de Venta directa: {@code nombre} →
 * {@code nombrePersona}, {@code segundoNombre}, {@code apellidoPaterno} → {@code apeidoPaterno}, {@code apellidoMaterno} →
 * {@code apeidoMaterno}; y {@code recibe} → «Nombre de quien recibe» ({@code nombreReceptor}), un solo texto libre.</p>
 *
 * @param mismoQueRecibe      ¿quien hace el pedido es quien lo recibe? (null = no ha contestado)
 * @param recibe              nombre de quien recibe cuando es OTRA persona (texto libre, no se parte)
 * @param nombre              lo que el cliente escribió como su nombre (si escribió varias palabras, se guarda tal cual)
 * @param nombreTraeApellidos solo cuando el nombre trae varias palabras: ¿ya incluye sus apellidos? (null = no se ha preguntado)
 * @param tieneSegundoNombre  ¿tiene segundo nombre? (null = no se ha preguntado)
 * @param quiereApellidos     ¿quiere dar sus apellidos? (null = no se ha preguntado)
 * @param esperando           el paso que se le acaba de preguntar; null = la máquina está en pausa (el cliente se fue a otra cosa)
 *                            o ya terminó
 * @param actualizadoEn       última vez que cambió: pasada {@link #VIGENCIA} se olvida
 */
public record IdentidadDelPedido(Boolean mismoQueRecibe, String recibe, String nombre, Boolean nombreTraeApellidos,
                                 Boolean tieneSegundoNombre, String segundoNombre, Boolean quiereApellidos,
                                 String apellidoPaterno, String apellidoMaterno, PasoDeIdentidad esperando,
                                 Instant actualizadoEn) {

    /** Lo que dura en memoria sin moverse. Después se olvida y, si vuelve, se le pregunta de nuevo. */
    public static final Duration VIGENCIA = Duration.ofHours(12);

    public static IdentidadDelPedido nueva(Instant ahora) {
        return new IdentidadDelPedido(null, null, null, null, null, null, null, null, null, null, ahora);
    }

    public boolean vigente(Instant ahora) {
        return actualizadoEn != null && ahora.isBefore(actualizadoEn.plus(VIGENCIA));
    }

    /** El siguiente dato que falta, en el orden acordado con el dueño; null = ya está completa. */
    public PasoDeIdentidad siguientePaso() {
        if (mismoQueRecibe == null) {
            return PasoDeIdentidad.MISMO_QUE_RECIBE;
        }
        if (!mismoQueRecibe && recibe == null) {
            return PasoDeIdentidad.NOMBRE_DE_QUIEN_RECIBE;
        }
        if (nombre == null) {
            return PasoDeIdentidad.NOMBRE;
        }
        if (variasPalabras(nombre)) {
            if (nombreTraeApellidos == null) {
                return PasoDeIdentidad.NOMBRE_TRAE_APELLIDOS;
            }
            if (nombreTraeApellidos) {
                return null;   // ya dio nombre y apellidos juntos: no se le pregunta nada más
            }
        } else {
            if (tieneSegundoNombre == null) {
                return PasoDeIdentidad.TIENE_SEGUNDO_NOMBRE;
            }
            if (tieneSegundoNombre && segundoNombre == null) {
                return PasoDeIdentidad.SEGUNDO_NOMBRE;
            }
        }
        if (quiereApellidos == null) {
            return PasoDeIdentidad.QUIERE_APELLIDOS;
        }
        if (quiereApellidos && apellidoPaterno == null) {
            return PasoDeIdentidad.APELLIDO_PATERNO;
        }
        if (quiereApellidos && apellidoMaterno == null) {
            return PasoDeIdentidad.APELLIDO_MATERNO;
        }
        return null;
    }

    public boolean completa() {
        return siguientePaso() == null;
    }

    /** «Abel Tiburcio Felipe»: nombre, segundo nombre y apellidos que haya dado, en ese orden. */
    public String nombreCompleto() {
        List<String> partes = new ArrayList<>();
        for (String p : new String[]{nombre, segundoNombre, apellidoPaterno, apellidoMaterno}) {
            if (p != null && !p.isBlank()) {
                partes.add(p.trim());
            }
        }
        return String.join(" ", partes);
    }

    /** Quien recibe: el nombre completo de quien pide si es la misma persona; si no, el que dio para la otra persona. */
    public String quienRecibe() {
        return Boolean.TRUE.equals(mismoQueRecibe) ? nombreCompleto() : (recibe == null ? "" : recibe);
    }

    /** Segundo nombre / apellidos para guardar: vacío si no los dio. */
    public String segundoNombreONada() {
        return segundoNombre == null ? "" : segundoNombre;
    }

    public String apellidoPaternoONada() {
        return apellidoPaterno == null ? "" : apellidoPaterno;
    }

    public String apellidoMaternoONada() {
        return apellidoMaterno == null ? "" : apellidoMaterno;
    }

    static boolean variasPalabras(String t) {
        return t != null && t.trim().contains(" ");
    }

    /**
     * Fase F: la identidad ya completa con los nombres de un pedido anterior desde este mismo número (el cliente confirmó que son los mismos).
     * Conserva lo que ya contestó de quién recibe.
     */
    public static IdentidadDelPedido desdeDatosPrevios(IdentidadDelPedido base, DatosConocidos prev, Instant ahora) {
        String nombre = prev.nombre() == null ? "" : prev.nombre().trim();
        boolean tieneSegundo = prev.segundoNombre() != null && !prev.segundoNombre().isBlank();
        String paterno = prev.apellidoPaterno() == null ? "" : prev.apellidoPaterno().trim();
        String materno = prev.apellidoMaterno() == null ? "" : prev.apellidoMaterno().trim();
        return new IdentidadDelPedido(base.mismoQueRecibe, base.recibe, nombre, variasPalabras(nombre) ? Boolean.FALSE : base.nombreTraeApellidos,
                tieneSegundo, tieneSegundo ? prev.segundoNombre().trim() : null, !paterno.isEmpty() || !materno.isEmpty(), paterno, materno,
                null, ahora);
    }

    // ---- «withers»: cada uno devuelve una identidad nueva -------------------------------------------------------------

    IdentidadDelPedido conMismoQueRecibe(boolean v, String recibeSiOtro, Instant ahora) {
        return new IdentidadDelPedido(v, v ? null : recibeSiOtro, nombre, nombreTraeApellidos, tieneSegundoNombre, segundoNombre,
                quiereApellidos, apellidoPaterno, apellidoMaterno, esperando, ahora);
    }

    IdentidadDelPedido conRecibe(String v, Instant ahora) {
        return new IdentidadDelPedido(mismoQueRecibe, v, nombre, nombreTraeApellidos, tieneSegundoNombre, segundoNombre,
                quiereApellidos, apellidoPaterno, apellidoMaterno, esperando, ahora);
    }

    IdentidadDelPedido conNombre(String v, Instant ahora) {
        return new IdentidadDelPedido(mismoQueRecibe, recibe, v, null, tieneSegundoNombre, segundoNombre,
                quiereApellidos, apellidoPaterno, apellidoMaterno, esperando, ahora);
    }

    IdentidadDelPedido conNombreTraeApellidos(boolean v, Instant ahora) {
        // si NO trae apellidos, lo que escribió son sus nombres: el segundo nombre ya va ahí y no se pregunta
        return new IdentidadDelPedido(mismoQueRecibe, recibe, nombre, v, v ? tieneSegundoNombre : Boolean.FALSE, segundoNombre,
                quiereApellidos, apellidoPaterno, apellidoMaterno, esperando, ahora);
    }

    IdentidadDelPedido conSegundoNombre(Boolean tiene, String v, Instant ahora) {
        return new IdentidadDelPedido(mismoQueRecibe, recibe, nombre, nombreTraeApellidos, tiene, v,
                quiereApellidos, apellidoPaterno, apellidoMaterno, esperando, ahora);
    }

    IdentidadDelPedido conApellidos(Boolean quiere, String paterno, String materno, Instant ahora) {
        return new IdentidadDelPedido(mismoQueRecibe, recibe, nombre, nombreTraeApellidos, tieneSegundoNombre, segundoNombre,
                quiere, paterno, materno, esperando, ahora);
    }

    public IdentidadDelPedido esperandoA(PasoDeIdentidad paso, Instant ahora) {
        return new IdentidadDelPedido(mismoQueRecibe, recibe, nombre, nombreTraeApellidos, tieneSegundoNombre, segundoNombre,
                quiereApellidos, apellidoPaterno, apellidoMaterno, paso, ahora);
    }

    /** La máquina queda en pausa (el cliente se fue a otra cosa): conserva lo que ya dio, no pregunta nada. */
    public IdentidadDelPedido enPausa(Instant ahora) {
        return esperandoA(null, ahora);
    }
}
