package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Fase C — La máquina de estados de los datos del pedido que siguen a la identidad: lugar (lista numerada), forma de pago (1 / 2),
 * teléfono, correo (se confirma), nota (opcional) y aviso de privacidad. Java puro, igual que {@link PreguntasDeIdentidad}: recibe lo
 * que ya se sabe y lo que escribió el cliente, y devuelve qué hacer. La IA no interviene en estos pasos.
 *
 * <p>Cambiar un dato en cualquier momento: «cambiar la forma de pago» → {@link #paraCambiar} borra ese dato y lo vuelve a preguntar con
 * {@code volverAlResumen}; al terminar ese paso el servicio arma el resumen de nuevo.</p>
 */
public final class PreguntasDeDatos {

    private static final String CORREO = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";
    private static final int MAX_NOTA = 300;

    private PreguntasDeDatos() {
    }

    public sealed interface Resultado permits Preguntar, Completa, Soltar {
        DatosDelPedido datos();
    }

    /** Se le manda {@code texto} (siempre termina con la pregunta del paso que sigue o del mismo paso). */
    public record Preguntar(DatosDelPedido datos, String texto) implements Resultado {
    }

    /** Ya están todos los datos: el servicio arma el resumen. {@code aviso} = una frase para anteponer al resumen (puede ser null). */
    public record Completa(DatosDelPedido datos, String aviso) implements Resultado {
    }

    /** El cliente se fue a otra cosa (quitar, agregar, vaciar, una persona…): queda en pausa y lo atiende el flujo normal. */
    public record Soltar(DatosDelPedido datos) implements Resultado {
    }

    // ---- cambiar un dato en cualquier momento ------------------------------------------------------------------------------

    private static final Pattern VERBO_DE_CAMBIO = Pattern.compile("\\b(cambi\\w*|corrig\\w*|modific\\w*|equivo\\w*|confundi\\w*|mejor|esta mal|estan mal)\\b");
    private static final Pattern VERBO_DE_NOTA = Pattern.compile("\\b(agreg\\w*|anad\\w*|deja\\w*|dejar|pon\\w*|poner|escrib\\w*)\\b");
    private static final Pattern DE_FORMA_DE_PAGO = Pattern.compile("(forma de pago|forma de apartado|como pago|ir pagando|apartado|abonos|abonar|pago)");
    private static final Pattern DE_LUGAR = Pattern.compile("(lugar|entrega|zona|donde|direccion|recoger|recojo)");
    private static final Pattern DE_TELEFONO = Pattern.compile("(telefono|numero|celular|whatsapp|contacto)");
    private static final Pattern DE_CORREO = Pattern.compile("(correo|email|e mail|mail|gmail|hotmail|outlook)");
    private static final Pattern DE_NOTA = Pattern.compile("(nota|comentario|observacion|observaciones)");

    /** «Quiero cambiar la forma de pago», «me equivoqué en el correo», «mejor ir pagando»: qué dato quiere cambiar (vacío si no es eso). */
    public static Optional<PasoDeDatos> quiereCambiar(String texto) {
        if (texto == null || texto.isBlank()) {
            return Optional.empty();
        }
        String n = PreguntasDeIdentidad.normalizar(texto);
        if (DE_NOTA.matcher(n).find() && VERBO_DE_NOTA.matcher(n).find()) {
            return Optional.of(PasoDeDatos.NOTA);   // «quiero agregar una nota», «déjales una nota»
        }
        if (!VERBO_DE_CAMBIO.matcher(n).find()) {
            return Optional.empty();
        }
        // «mejor» solo cuenta junto a la forma de pago («mejor ir pagando»); lo demás necesita decir qué dato.
        if (DE_CORREO.matcher(n).find()) {
            return Optional.of(PasoDeDatos.CORREO);
        }
        if (DE_NOTA.matcher(n).find()) {
            return Optional.of(PasoDeDatos.NOTA);
        }
        if (DE_FORMA_DE_PAGO.matcher(n).find()) {
            return Optional.of(PasoDeDatos.FORMA_DE_PAGO);
        }
        if (DE_TELEFONO.matcher(n).find()) {
            return Optional.of(PasoDeDatos.TELEFONO);
        }
        if (DE_LUGAR.matcher(n).find()) {
            return Optional.of(PasoDeDatos.LUGAR);
        }
        return Optional.empty();
    }

    /** ¿Dijo «no» (o «no está bien», «nel»…)? Lo usa el servicio con el resumen enviado para preguntar qué quiere cambiar. */
    public static boolean esNegativa(String texto) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        String n = PreguntasDeIdentidad.normalizar(texto);
        // «no» corto («no», «no está bien», «nel») o un «no» que dice que quiere cambiar algo aunque sea más largo
        // («no, quiero cambiar otra cosa», «no, me equivoqué»): el sistema pregunta qué quiere cambiar, no la IA.
        return PreguntasDeIdentidad.esNo(n) && (n.split("\\s+").length <= 4 || QUIERE_CAMBIAR_ALGO.matcher(n).find());
    }

    private static final Pattern QUIERE_CAMBIAR_ALGO = Pattern.compile(
            "\\b(?:cambiar|cambiarlo|cambiarla|cambio|modificar|corregir|me equivoque|otra cosa|algo mas|algo diferente|otro dato)\\b");

    /** Pregunta de nuevo un dato que el cliente quiere cambiar; al terminar ese paso se arma el resumen otra vez. */
    public static Preguntar paraCambiar(DatosDelPedido d, PasoDeDatos paso, Instant ahora, List<LugarDeEntrega> lugares) {
        PasoDeDatos real = paso == PasoDeDatos.CONFIRMAR_CORREO ? PasoDeDatos.CORREO : paso;
        DatosDelPedido nuevo = d.sinElDatoDe(real, ahora).conVolverAlResumen(true, ahora).esperandoA(real, ahora);
        return new Preguntar(nuevo, TextosDePedido.datosCambiar() + pregunta(real, nuevo, lugares));
    }

    // ---- arrancar y responder ----------------------------------------------------------------------------------------------

    private static final java.util.regex.Pattern CORREO_EN_TEXTO = java.util.regex.Pattern.compile("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}");

    /**
     * Ronda QA 2026-12-09: «cambia el correo por marta@x.com» / «mi teléfono es 5512345678» traen el dato nuevo en el mismo mensaje: se cambia el
     * paso y se toma ese dato (en vez de volver a preguntarlo). Sin dato en el texto es igual que {@link #paraCambiar}.
     */
    public static Resultado paraCambiarConDato(DatosDelPedido d, PasoDeDatos paso, String texto, Instant ahora, List<LugarDeEntrega> lugares) {
        Preguntar p = paraCambiar(d, paso, ahora, lugares);
        PasoDeDatos real = paso == PasoDeDatos.CONFIRMAR_CORREO ? PasoDeDatos.CORREO : paso;
        if (texto == null) {
            return p;
        }
        if (real == PasoDeDatos.CORREO) {
            java.util.regex.Matcher m = CORREO_EN_TEXTO.matcher(texto);
            if (m.find()) {
                return responder(p.datos(), m.group(), ahora, lugares);
            }
        } else if (real == PasoDeDatos.TELEFONO) {
            String diez = Telefonos.diezDigitos(texto);
            if (diez != null) {
                return responder(p.datos(), diez, ahora, lugares);
            }
        }
        return p;
    }

    /** Arranca (o retoma) en el primer dato que falte. */
    public static Resultado empezar(DatosDelPedido actual, Instant ahora, List<LugarDeEntrega> lugares, String intro) {
        DatosDelPedido d = actual == null ? DatosDelPedido.nuevo(ahora) : actual;
        PasoDeDatos paso = d.siguientePaso();
        if (paso == null) {
            return new Completa(d.enPausa(ahora), null);
        }
        return new Preguntar(d.esperandoA(paso, ahora), (intro == null ? "" : intro) + pregunta(paso, d, lugares));
    }

    /** «No tengo», «no tengo correo», «no uso email», «sin correo», «ninguno» (ya sin acentos ni mayúsculas). */
    private static final Pattern NO_TIENE_CORREO = Pattern.compile(
            "(?:no|nop|nel|ahorita no)\\s+(?:tengo|uso|cuento con|hay)(?:\\s+(?:un\\s+|ningun\\s+|ninguna\\s+)?(?:correo|email|mail|gmail)(?:\\s+electronico)?|\\s+ninguno)?"
                    + "|sin\\s+(?:correo|email|mail)|ninguno|no\\s+(?:se|me acuerdo)\\s+(?:cual es\\s+)?(?:mi\\s+)?(?:correo|email)");
    /** «No acepto», «no quiero», «no estoy de acuerdo»: rechaza el aviso de privacidad (ya sin acentos ni mayúsculas). */
    private static final Pattern NO_ACEPTA_LA_PRIVACIDAD = Pattern.compile(
            "(?:no|nel)\\s+(?:lo\\s+)?(?:acepto|quiero|estoy de acuerdo)(?:\\s+el aviso(?:\\s+de privacidad)?)?|no gracias");

    /** El cliente contestó mientras la máquina esperaba {@code d.esperando()}. */
    public static Resultado responder(DatosDelPedido d, String texto, Instant ahora, List<LugarDeEntrega> lugares) {
        PasoDeDatos paso = d.esperando();
        if (paso == null) {
            return empezar(d, ahora, lugares, null);
        }
        String t = texto == null ? "" : texto.trim();
        String n = PreguntasDeIdentidad.normalizar(t);
        Optional<PasoDeDatos> otroCambio = quiereCambiar(t);
        if (otroCambio.isPresent()) {
            return paraCambiarConDato(d, otroCambio.get(), t, ahora, lugares);
        }
        if (ContextoDeCampana.esSaludoPuro(t)) {
            // E05: un saludo no es la respuesta del dato: se saluda y se repite la misma pregunta (no cuenta como intento).
            return new Preguntar(d.esperandoA(paso, ahora), TextosDePedido.saludoYSeguimos() + pregunta(paso, d, lugares));
        }
        if (paso == PasoDeDatos.TELEFONO && Telefonos.diezDigitos(t) == null && !n.matches(".*[a-z].*")) {
            // Un número de 8 a 11 dígitos en el paso del teléfono es un teléfono mal escrito, no un código de barras: se corrige aquí
            // y NO se suelta la máquina (si se soltara, el siguiente teléfono o correo caería en la IA y se perdería).
            int digitos = t.replaceAll("\\D", "").length();
            if (digitos >= 8 && digitos <= 11) {
                return new Preguntar(d.esperandoA(paso, ahora), TextosDePedido.telefonoConOtraCantidadDeDigitos(digitos) + pregunta(paso, d, lugares));
            }
        }
        if (esOtraCosa(t, n, paso)) {
            return new Soltar(d.enPausa(ahora));
        }
        if (PreguntasDeIdentidad.esEspera(n)) {
            return new Preguntar(d.esperandoA(paso, ahora), TextosDePedido.identidadTeEspero() + pregunta(paso, d, lugares));
        }
        if (paso == PasoDeDatos.CORREO && NO_TIENE_CORREO.matcher(n).matches()) {
            // «No tengo correo»: es obligatorio (ahí llega el ticket). Se explica y se ofrece una salida; la pregunta sigue esperando.
            return new Preguntar(d.esperandoA(paso, ahora), TextosDePedido.sinCorreoQueHacer());
        }
        if (paso == PasoDeDatos.PRIVACIDAD && (PreguntasDeIdentidad.esNo(n) || NO_ACEPTA_LA_PRIVACIDAD.matcher(n).matches())) {
            return new Preguntar(d.esperandoA(paso, ahora), TextosDePedido.noAceptaLaPrivacidad());
        }
        DatosDelPedido nuevo = aplicar(d, paso, t, n, ahora, lugares);
        if (nuevo == null) {
            // primero se intenta leer como respuesta («¿Luvianos?» es un lugar); solo si no sirve y es una pregunta, se le dice que luego se la contestamos
            if (esPreguntaFueraDeLugar(t, n, paso)) {
                return new Preguntar(d.esperandoA(paso, ahora), TextosDePedido.datosPreguntaFueraDeLugar() + pregunta(paso, d, lugares));
            }
            return new Preguntar(d.esperandoA(paso, ahora), TextosDePedido.datosNoEntendi(paso) + pregunta(paso, d, lugares));
        }
        PasoDeDatos siguiente = nuevo.siguientePaso();
        if (siguiente == null) {
            return new Completa(nuevo.enPausa(ahora).conVolverAlResumen(false, ahora), null);
        }
        // Un cambio de un solo dato regresa al resumen aunque haya otros datos pendientes? No: lo que falta se sigue preguntando en orden.
        return new Preguntar(nuevo.esperandoA(siguiente, ahora), pregunta(siguiente, nuevo, lugares));
    }

    /** Aplica la respuesta al paso; null si no se pudo usar (se repite la pregunta). */
    private static DatosDelPedido aplicar(DatosDelPedido d, PasoDeDatos paso, String t, String n, Instant ahora, List<LugarDeEntrega> lugares) {
        switch (paso) {
            case LUGAR: {
                LugarDeEntrega elegido = elegirLugar(n, lugares);
                return elegido == null ? null : d.conLugar(elegido.nombre(), elegido.recogerEnLocal(), ahora);
            }
            case FORMA_DE_PAGO: {
                Boolean ir = formaDePago(n);
                return ir == null ? null : d.conFormaDePago(ir, ahora);
            }
            case TELEFONO: {
                String diez = Telefonos.diezDigitos(t);
                if (diez != null) {
                    return d.conTelefono(false, diez, ahora);   // escribió un número: ese manda
                }
                if (PreguntasDeIdentidad.esSi(n) || n.contains("este mismo") || n.contains("este numero") || n.contains("mismo numero")
                        || n.contains("el mismo") || n.equals("este")) {
                    return d.conTelefono(true, null, ahora);
                }
                return null;
            }
            case CORREO: {
                String correo = t.replaceAll("^(?iu)(mi correo es|es|correo:?|email:?)\\s+", "").trim().toLowerCase();
                if (correo.contains("*") || !correo.matches(CORREO) || correo.length() > 120) {
                    return null;
                }
                return d.conCorreoPorConfirmar(correo, ahora);
            }
            case CONFIRMAR_CORREO: {
                if (PreguntasDeIdentidad.esSi(n)) {
                    return d.conCorreoConfirmado(ahora);
                }
                if (PreguntasDeIdentidad.esNo(n)) {
                    return d.sinCorreo(ahora);   // vuelve a preguntar el correo
                }
                // escribió otro correo directo
                String otro = t.trim().toLowerCase();
                return otro.matches(CORREO) && !otro.contains("*") && otro.length() <= 120 ? d.conCorreoPorConfirmar(otro, ahora) : null;
            }
            case NOTA: {
                // «no», «nada», «sin nota»: sin nota. Una nota que empieza con «no» («no toquen el timbre») SÍ es una nota.
                if (n.matches("(no|nop|nel|ninguna|ninguno|nada|sin nota|no gracias|no quiero|no tengo|no quiero nota|no hay)( gracias)?")) {
                    return d.conNota(false, "", ahora);
                }
                if (n.isBlank()) {
                    return null;
                }
                String nota = t.replaceAll("[\\p{Cntrl}]+", " ").trim();
                return d.conNota(true, nota.length() > MAX_NOTA ? nota.substring(0, MAX_NOTA) : nota, ahora);
            }
            case PRIVACIDAD: {
                if (PreguntasDeIdentidad.esSi(n) || n.contains("acepto")) {
                    return d.conPrivacidad(true, ahora);
                }
                return null;
            }
            default:
                return null;
        }
    }

    /** «1», «la 2», «Luvianos», «recoger en el local»: el lugar del catálogo que eligió. */
    static LugarDeEntrega elegirLugar(String n, List<LugarDeEntrega> lugares) {
        if (n == null || n.isBlank() || lugares == null || lugares.isEmpty()) {
            return null;
        }
        java.util.regex.Matcher num = Pattern.compile("^(?:la |el |opcion |numero |no )?(\\d{1,2})$").matcher(n.trim());
        if (num.matches()) {
            int i = Integer.parseInt(num.group(1)) - 1;
            return i >= 0 && i < lugares.size() ? lugares.get(i) : null;
        }
        String clave = TextosDePedido.clave(n);
        LugarDeEntrega exacto = null;
        int coincidencias = 0;
        for (LugarDeEntrega l : lugares) {
            String c = TextosDePedido.clave(l.nombre());
            if (c.isEmpty()) {
                continue;
            }
            if (c.equals(clave)) {
                return l;
            }
            if (clave.contains(c) || (clave.length() >= 3 && c.contains(clave))) {
                exacto = l;
                coincidencias++;
            }
        }
        if (coincidencias == 1) {
            return exacto;
        }
        // «recoger», «paso por él»: el local, si existe
        if (n.contains("recog") || n.contains("local") || n.contains("paso por")) {
            return lugares.stream().filter(LugarDeEntrega::recogerEnLocal).findFirst().orElse(null);
        }
        return null;
    }

    /** «1» / «apartado» → false; «2» / «ir pagando» → true; null si no se entiende. */
    static Boolean formaDePago(String n) {
        if (n == null || n.isBlank()) {
            return null;
        }
        String t = n.trim();
        boolean ir = t.matches("^(la |opcion |numero )?(2|dos)$") || t.contains("ir pagando") || t.contains("irpagando") || t.contains("voy pagando")
                || t.contains("abonos") || t.contains("abonando") || t.contains("poco a poco");
        boolean apartado = t.matches("^(la |opcion |numero )?(1|uno)$") || t.contains("apartado") || t.contains("apartar") || t.contains("total")
                || t.contains("completo");
        if (ir == apartado) {
            return null;   // ninguna o las dos: no se adivina
        }
        return ir;
    }

    private static boolean esOtraCosa(String t, String n, PasoDeDatos paso) {
        // Un paso con números (teléfono, número de lugar) no debe soltarse por traer dígitos; cualquier otro «quitar/agregar/persona»
        // sí. La nota es texto libre: solo se suelta con una orden clara.
        boolean dijoOrden = n.matches(".*\\b(quita|quitar|quitale|quitalo|quitala|elimina|eliminar|borra|borrar|vacia|vaciar|cancela|cancelar|cambiar|cambia|"
                + "empezar de nuevo|empezamos de nuevo|agrega|agregar|agregame|tambien quiero|una persona|asesor|asesora|humano|alguien real|hablar con)\\b.*");
        if (dijoOrden) {
            return true;
        }
        // un código de barras (8 o más dígitos) es otro artículo; un número de 10 dígitos (un teléfono) NUNCA es otro artículo: en el paso del
        // teléfono es la respuesta y en cualquier otro paso se le repite la pregunta con texto fijo. Antes caía en la IA, que lo contaba mal
        // («tiene 11 dígitos»). Ronda QA 2026-12-09, fallo 1.
        return paso != PasoDeDatos.NOTA && t.matches(".*\\d{8,}.*") && Telefonos.diezDigitos(t) == null;
    }

    private static boolean esPreguntaFueraDeLugar(String t, String n, PasoDeDatos paso) {
        if (paso == PasoDeDatos.NOTA) {
            return false;   // una nota puede traer signos de pregunta
        }
        return PreguntasDeIdentidad.esPregunta(t, n);
    }

    // ---- las preguntas (texto fijo en TextosDePedido) -----------------------------------------------------------------------

    public static String pregunta(PasoDeDatos paso, DatosDelPedido d, List<LugarDeEntrega> lugares) {
        return switch (paso) {
            case LUGAR -> TextosDePedido.preguntaLugar(lugares == null ? List.of() : lugares);
            case FORMA_DE_PAGO -> TextosDePedido.preguntaFormaDePago();
            case TELEFONO -> TextosDePedido.preguntaTelefono();
            case CORREO -> TextosDePedido.preguntaCorreo();
            case CONFIRMAR_CORREO -> TextosDePedido.preguntaConfirmarCorreo(d.correoPorConfirmar());
            case NOTA -> TextosDePedido.preguntaNota();
            case PRIVACIDAD -> TextosDePedido.preguntaPrivacidad();
        };
    }

    /** La IA preguntó un dato que el sistema ya lleva (lugar, forma de pago, teléfono, correo, nota, privacidad). */
    private static final Pattern PREGUNTA_DE_DATOS = Pattern.compile(
            "(lugar de entrega|donde te lo entregamos|en que lugar|en cual de estos lugares|forma de pago|forma de apartado|apartado o ir pagando|"
                    + "ir pagando o|telefono|numero de contacto|numero para contactarte|correo|email|nota|comentario|aviso de privacidad|privacidad|"
                    + "recoger en el local|recoges en el local)");

    /** Quita de lo que redactó la IA las preguntas de datos que ya lleva el sistema (solo las que llevan «?»). Puede quedar vacío. */
    public static String sinPreguntasDeDatos(String texto) {
        if (texto == null || texto.isBlank()) {
            return texto;
        }
        StringBuilder sb = new StringBuilder();
        for (String linea : texto.split("\n", -1)) {
            StringBuilder l = new StringBuilder();
            for (String oracion : linea.split("(?<=[.!?])\\s+")) {
                boolean esPreguntaDeDatos = oracion.indexOf('?') >= 0 && PREGUNTA_DE_DATOS.matcher(PreguntasDeIdentidad.normalizar(oracion)).find();
                if (!esPreguntaDeDatos) {
                    if (l.length() > 0) {
                        l.append(' ');
                    }
                    l.append(oracion);
                }
            }
            sb.append(l).append('\n');
        }
        return sb.toString().replaceAll("\\n{3,}", "\n\n").trim();
    }

    /** «Anoté tu correo», «ya está registrado»: la IA no guarda nada; lo que guarda lo dice el sistema. */
    private static final Pattern ANOTACION_FALSA = Pattern.compile(
            "\\b(anote|anotado|anotada|anotados|registre|registrado|registrada|guarde|guardado|guardada|ya tengo)\\b.*\\b(numero|telefono|correo|email|nombre|apellidos?|direccion|lugar|nota|contacto|dato|datos)\\b"
                    + "|\\b(numero|telefono|correo|email)\\b.*\\b(ya esta|ya se encuentra) (registrad|en uso)");

    /** Quita de lo que redactó la IA las oraciones que dicen que anotó o registró un dato de contacto (no guardó nada). Puede quedar vacío. */
    public static String sinAnotacionesFalsas(String texto) {
        if (texto == null || texto.isBlank()) {
            return texto;
        }
        StringBuilder sb = new StringBuilder();
        for (String linea : texto.split("\n", -1)) {
            StringBuilder l = new StringBuilder();
            for (String oracion : linea.split("(?<=[.!?])\\s+")) {
                if (!ANOTACION_FALSA.matcher(PreguntasDeIdentidad.normalizar(oracion)).find()) {
                    if (l.length() > 0) {
                        l.append(' ');
                    }
                    l.append(oracion);
                }
            }
            sb.append(l).append('\n');
        }
        return sb.toString().replaceAll("\\n{3,}", "\n\n").trim();
    }
}
