package com.ventas.key.hexagonal.whatsapp.aplicacion.servicio;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LecturaDeCompra;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.TrazaDeTurno;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.CantidadSuelta;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ClienteWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.DireccionMensaje;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.EstadoDeEntrega;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.EstadoMensaje;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.Confirmacion;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.InfoDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.AvanceDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ContextoDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PreguntasDeDatos;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PromesaDeFoto;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PreguntasDeIdentidad;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.FotoDeArticulo;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.HorarioDeAtencion;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.TextosDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.InterpreteDeMarcas;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LineaSolicitada;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MarcaDePedidoInvalidaException;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.RespuestaDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.SolicitudDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MotivoDeEscalada;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.TextoDeAtencion;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MensajeEntrante;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MensajeWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.OrigenMensaje;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PoliticaDeRespuestaWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PreguntaPorUnDia;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PreguntasDelNegocio;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.RespuestaDelBot;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.TurnoDeConversacion;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada.PedidoPorWhatsappCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada.RecibirMensajeWhatsappCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.AvisoAlAdministradorPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CampanaParaElBotPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.FotosDeArticuloPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CerebroWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.ClientesWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.ControlDeAbusoWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.HorarioDeAtencionPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.MensajesWhatsappPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Atiende lo que Meta manda por el webhook (reglas R1 a R11 de {@code whatsapp/README.md}):
 * guarda el mensaje una sola vez, abre la ventana de 24 h con su hora y, si ninguna persona atiende,
 * le contesta el bot.
 *
 * <p>Quien lo llama (el procesador del webhook) ya respondió 200 a Meta y serializa los mensajes de
 * un mismo número, así que aquí no hay que preocuparse por dos hilos con el mismo cliente.</p>
 *
 * <p>[Hexagonal: Application Service] [Clean: Use Case Interactor]</p>
 */
public class RecibirMensajeWhatsappService implements RecibirMensajeWhatsappCasoUso {

    private static final Logger log = LoggerFactory.getLogger(RecibirMensajeWhatsappService.class);

    /** Cuántos mensajes del hilo se le pasan al chatbot. */
    private static final int MAX_HISTORIAL = 12;
    /** E05: la IA solo ve la conversación de las últimas 12 h (igual que la vigencia de la identidad y los datos del pedido). */
    static final Duration HISTORIAL_VIGENTE = com.ventas.key.hexagonal.whatsapp.dominio.modelo.IdentidadDelPedido.VIGENCIA;

    static final String MOTIVO_PENDIENTE =
            "Respuesta pendiente: ya pasaron 24 h desde el último mensaje del cliente. Hace falta una plantilla aprobada o atención de una persona";

    private final ClientesWhatsappPort clientes;
    private final MensajesWhatsappPort mensajes;
    private final CerebroWhatsappPort cerebro;
    private final ControlDeAbusoWhatsappPort abuso;
    private final EnvioConVentanaService envio;
    private final Clock reloj;
    private final Duration pausaDelBot;
    private final HorarioDeAtencionPort horario;
    private final AvisoAlAdministradorPort aviso;
    /** null = el bot NO toma pedidos (interruptor {@code whatsapp.bot.pedidos-habilitado}, regla R16). */
    private final PedidoPorWhatsappCasoUso pedidos;
    /** La campaña vigente para mencionarla (R25); puede ser null. */
    private final CampanaParaElBotPort campana;
    private final boolean tomaPedidos;
    /** Las fotos de los artículos (R27); puede ser null. */
    private final FotosDeArticuloPort fotos;
    /** Cuánto dura «ya se le mencionó la campaña»: 6 horas en producción, 2 minutos en QA para poder probarlo (whatsapp.bot.campana-ventana-minutos). */
    private final Duration ventanaDeCampana;
    /** Modo de prueba (R31): números (10 dígitos) que el bot atiende. Vacío = todos (producción). */
    private final java.util.Set<String> numerosDePrueba;
    /** Simulador de QA: números ficticios que el bot siempre atiende, aunque no estén en la lista de prueba. Nunca en producción. */
    private java.util.function.Predicate<String> siempreAtiende = t -> false;
    /** Ahorro de tokens (O2): un saludo puro lo contesta el sistema con texto fijo, sin llamar a la IA (whatsapp.bot.ahorro.saludo-fijo). */
    private boolean saludoFijo = false;

    /** Ahorro de tokens (O4): el cliente repite el mismo mensaje y se le reenvía lo que se le contestó hace un momento (whatsapp.bot.ahorro.repetido-fijo). */
    private boolean repetidoFijo = false;
    private Duration ventanaDeRepetido = Duration.ofMinutes(10);

    public RecibirMensajeWhatsappService conRepetidoFijo(boolean activo, Duration ventana) {
        this.repetidoFijo = activo;
        if (ventana != null && !ventana.isNegative() && !ventana.isZero()) {
            this.ventanaDeRepetido = ventana;
        }
        return this;
    }

    /** Ahorro de tokens (O3): tecleo sin sentido («asdfgh») lo contesta el sistema, sin IA (whatsapp.bot.ahorro.sin-sentido-fijo). */
    private boolean sinSentidoFijo = false;

    public RecibirMensajeWhatsappService conSinSentidoFijo(boolean activo) {
        this.sinSentidoFijo = activo;
        return this;
    }

    public RecibirMensajeWhatsappService conSaludoFijo(boolean activo) {
        this.saludoFijo = activo;
        return this;
    }

    public RecibirMensajeWhatsappService conNumerosSiempreAtendidos(java.util.function.Predicate<String> atiende) {
        this.siempreAtiende = atiende == null ? t -> false : atiende;
        return this;
    }

    public RecibirMensajeWhatsappService(ClientesWhatsappPort clientes, MensajesWhatsappPort mensajes,
                                         CerebroWhatsappPort cerebro, ControlDeAbusoWhatsappPort abuso,
                                         EnvioConVentanaService envio, Clock reloj, Duration pausaDelBot,
                                         HorarioDeAtencionPort horario, AvisoAlAdministradorPort aviso,
                                         PedidoPorWhatsappCasoUso pedidos, CampanaParaElBotPort campana,
                                         boolean tomaPedidos, FotosDeArticuloPort fotos, Duration ventanaDeCampana,
                                         java.util.Set<String> numerosDePrueba) {
        this.clientes = clientes;
        this.mensajes = mensajes;
        this.cerebro = cerebro;
        this.abuso = abuso;
        this.envio = envio;
        this.reloj = reloj;
        this.pausaDelBot = pausaDelBot;
        this.horario = horario;
        this.aviso = aviso;
        this.pedidos = pedidos;
        this.campana = campana;
        this.tomaPedidos = tomaPedidos;
        this.fotos = fotos;
        this.ventanaDeCampana = ventanaDeCampana == null ? HORAS_PARA_VISITA_NUEVA : ventanaDeCampana;
        this.numerosDePrueba = numerosDePrueba == null ? java.util.Set.of() : java.util.Set.copyOf(numerosDePrueba);
    }

    @Override
    public void recibir(MensajeEntrante mensaje) {
        if (mensaje == null || vacio(mensaje.waMessageId()) || vacio(mensaje.telefono())) {
            log.info("WhatsApp: mensaje sin id o sin número, se ignora");
            return;
        }
        Instant ahora = reloj.instant();
        ClienteWhatsapp cliente = clientes.buscarOCrear(mensaje.telefono(), mensaje.nombrePerfil(), ahora);

        // R7: Meta reenvía. El id es único en la base, así que solo el primero sigue adelante.
        if (!mensajes.guardarEntrante(cliente.id(), mensaje)) {
            log.info("WhatsApp: mensaje {} ya fue procesado, se ignora el reenvío", mensaje.waMessageId());
            TrazaDeTurno.marcar("SIN_RESPUESTA:mensaje_repetido");
            return;
        }

        // R1: la marca del último mensaje entrante es la que manda Meta, no la hora en que lo procesamos.
        Instant enviadoEn = mensaje.enviadoEn() != null ? mensaje.enviadoEn() : ahora;
        clientes.registrarEntrante(cliente.id(), enviadoEn, ahora, EnvioConVentanaService.resumen(textoParaLista(mensaje)));

        ClienteWhatsapp actual = clientes.porId(cliente.id()).orElse(cliente);
        if (actual.pausaBotDesde() != null && !actual.botPausado(ahora, pausaDelBot)) {
            // R23: la pausa ya venció y este mensaje lo contesta el bot de inmediato: se apaga la marca para que el job
            // de retomado no la tome después y conteste algo que ya se contestó.
            clientes.limpiarPausaVencida(actual.id(), ahora.minus(pausaDelBot));
        }
        boolean volvioConElBot = false;
        if (actual.botPausado(ahora, pausaDelBot)) {
            if (salirDeLaPausaSiLoPide(actual, mensaje, ahora)) {
                // Hallazgo #4 (2026-12-03): pidió una persona y se arrepintió antes de que alguien le contestara: el bot vuelve.
                actual = clientes.porId(actual.id()).orElse(actual);
                volvioConElBot = true;
            } else {
                // I5: con una persona atendiendo no puede quedar un resumen vivo que luego cree un segundo Apartado.
                descartarBorrador(actual.id());
                clientes.marcarAtencion(actual.id(), true);
                String porQue = motivoDeLaPausa(actual, ahora);
                TrazaDeTurno.marcar("SIN_RESPUESTA:" + porQue);
                log.info("WhatsApp cliente {}: SIN_RESPUESTA motivo={} (una persona atiende esta conversación, el bot no contesta)", actual.id(), porQue);
                return;
            }
        }
        if (!volvioConElBot && quitarMarcaSiYaNoQuierePersona(actual, mensaje)) {
            actual = clientes.porId(actual.id()).orElse(actual);
        }
        if (!atiendeElBot(actual.telefono())) {
            soloSaludarYAvisar(actual, mensaje);
            return;
        }
        try {
            atenderConElBot(actual, mensaje, volvioConElBot);
        } catch (RuntimeException e) {
            // Red de seguridad: una excepción nunca deja al cliente en silencio. Se registra con su motivo y, si la ventana está abierta, se le pide repetirlo.
            log.error("WhatsApp cliente {}: SIN_RESPUESTA motivo=EXCEPCION ({})", actual.id(), e.toString(), e);
            try {
                if (actual.ventanaAbierta(reloj.instant())) {
                    TrazaDeTurno.marcar("SISTEMA:pedir_que_lo_repita(excepcion)");
                    envio.enviarTexto(actual.id(), OrigenMensaje.BOT, TEXTO_PEDIR_QUE_LO_REPITA);
                } else {
                    TrazaDeTurno.marcar("SIN_RESPUESTA:excepcion_y_ventana_cerrada");
                }
            } catch (RuntimeException e2) {
                log.warn("WhatsApp cliente {}: tampoco se pudo avisar del tropiezo ({})", actual.id(), e2.toString());
            }
        }
    }

    /** Al apagar la pausa para que el bot vuelva, el límite va un poco adelante: {@code pausa_bot_desde} (DATETIME) se guarda redondeado al segundo. */
    private static final Duration MARGEN_AL_SALIR_DE_LA_PAUSA = Duration.ofSeconds(5);

    /**
     * Hallazgo #4 (2026-12-03): el cliente pidió una persona y, ANTES de que alguien le conteste, se arrepiente («mejor no», «sigo contigo»,
     * «ya no», «contigo está bien», «no gracias, sigo con el bot»). Se le devuelve el bot: se quitan la pausa y la marca, y {@code true}.
     * No se le devuelve (false: el bot sigue callado como antes) si la conversación se tomó a mano («Tomar»), si una persona ya le contestó
     * (su respuesta borra el motivo), si la pausa es por otra cosa (foto, falla del asistente), si en el mismo mensaje vuelve a pedir una
     * persona, o si el anti-abuso o el límite del día lo tienen frenado.
     */
    private boolean salirDeLaPausaSiLoPide(ClienteWhatsapp actual, MensajeEntrante mensaje, Instant ahora) {
        if (actual.botFijoHumano() || !actual.requiereAtencion()
                || !MotivoDeEscalada.PIDIO_UNA_PERSONA.name().equals(actual.atencionMotivo())
                || !mensaje.esTexto() || !LecturaDeCompra.quiereSeguirConElBot(mensaje.texto())
                || !atiendeElBot(actual.telefono())) {
            return false;
        }
        String clave = "whatsapp:" + actual.telefono();
        if (abuso.bloqueado(clave) || abuso.limiteExcedido(clave)) {
            return false;
        }
        // Atómico, y la consulta vuelve a revisar que no esté tomada a mano.
        if (!clientes.limpiarPausaVencida(actual.id(), ahora.plus(MARGEN_AL_SALIR_DE_LA_PAUSA))) {
            return false;
        }
        clientes.marcarAtencion(actual.id(), false);
        log.info("WhatsApp cliente {}: pidió una persona y ya no la quiere; se quitan la pausa y la marca, el bot vuelve", actual.id());
        return true;
    }

    /**
     * Ronda QA 2026-12-09: fuera de horario «quiero hablar con una persona» deja la conversación marcada «necesita atención» SIN pausar al bot.
     * Si el cliente se arrepiente («mejor no, sigo contigo») el bot ya le contesta, pero la marca se quedaba y el equipo veía una conversación
     * pendiente que ya no lo está. Aquí se quita solo esa marca (nunca si se tomó a mano ni por otro motivo).
     */
    private boolean quitarMarcaSiYaNoQuierePersona(ClienteWhatsapp actual, MensajeEntrante mensaje) {
        if (actual.botFijoHumano() || !actual.requiereAtencion()
                || !MotivoDeEscalada.PIDIO_UNA_PERSONA.name().equals(actual.atencionMotivo())
                || !mensaje.esTexto() || !LecturaDeCompra.quiereSeguirConElBot(mensaje.texto())) {
            return false;
        }
        clientes.marcarAtencion(actual.id(), false);
        log.info("WhatsApp cliente {}: pidió una persona y ya no la quiere (sin pausa activa); se quita la marca de atención", actual.id());
        return true;
    }

    /**
     * R78: el bot le enseñó UN artículo con su código y le preguntó cuántas quiere (o si se lo aparta) y el cliente contesta «5»: son las piezas de
     * ese artículo. Se le pregunta «¿Es este?» con las 5, o el sistema dice cuántas tiene (R45). Devuelve true si ya contestó.
     */
    private boolean tomarLaCantidadDelArticuloMostrado(ClienteWhatsapp cliente, String texto) {
        Optional<Integer> piezas = CantidadSuelta.leer(texto);
        if (piezas.isEmpty()) {
            return false;
        }
        try {
            Optional<RespuestaDePedido> r = CantidadSuelta.codigoDelQuePreguntaCuantas(ultimoTextoDelBot(cliente.id()))
                    .flatMap(codigo -> pedidos.alRecibirCodigoDeBarras(cliente.id(), "quiero " + piezas.get() + " del codigo " + codigo));
            if (r.isEmpty()) {
                return false;
            }
            TrazaDeTurno.marcar("SISTEMA:cantidad_del_articulo_mostrado");
            enviarRespuestaDePedido(cliente, r.get());
            return true;
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo tomar la cantidad del artículo mostrado ({}); sigue la IA", cliente.id(), e.toString());
            return false;
        }
    }

    private final java.util.Map<String, Instant> avisoDeEspera = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Ronda QA 2026-12-09: el cliente contesta «¿Cuántas piezas?» con un número solo («500», «mil») y la IA lo rechaza con «la cantidad debe ser un
     * número entero de 1 o más» (lo toma por un precio) sin escribir la marca del artículo. Si el cliente escribió SOLO una cantidad válida y la IA
     * no puso ninguna marca, el SISTEMA toma el último código de barras que él vio y lo agrega con esa cantidad (el stock lo valida el sistema).
     * Devuelve true si ya contestó.
     */
    private boolean corregirCantidadRechazadaPorLaIa(ClienteWhatsapp cliente, String cruda, String textoDelCliente) {
        if (cruda == null || cruda.contains("##") || textoDelCliente == null
                || !(cruda.toLowerCase(java.util.Locale.ROOT).contains("n\u00famero entero") || cruda.toLowerCase(java.util.Locale.ROOT).contains("la cantidad debe ser"))) {
            return false;
        }
        Integer cantidad = CantidadSuelta.leer(textoDelCliente).orElse(null);
        if (cantidad == null) {
            return false;
        }
        try {
            List<MensajeWhatsapp> ultimos = mensajes.ultimos(cliente.id(), 12);
            String codigo = null;
            for (int i = ultimos.size() - 1; i >= 0 && codigo == null; i--) {
                MensajeWhatsapp m = ultimos.get(i);
                if (m.direccion() != DireccionMensaje.SALIENTE || m.contenido() == null) {
                    continue;
                }
                codigo = CantidadSuelta.codigoEscrito(m.contenido()).orElse(null);
            }
            Optional<RespuestaDePedido> r;
            if (codigo != null) {
                r = pedidos.alRecibirCodigoDeBarras(cliente.id(), "quiero " + cantidad + " del codigo " + codigo);
            } else {
                // Sin código a la vista: se usa lo que el cliente escribió antes para nombrar el artículo («quiero la Great Jeans talla 9»).
                String nombre = null;
                for (int i = ultimos.size() - 1; i >= 0 && nombre == null; i--) {
                    MensajeWhatsapp m = ultimos.get(i);
                    if (m.direccion() == DireccionMensaje.ENTRANTE && m.contenido() != null && m.contenido().trim().length() >= 6
                            && CantidadSuelta.leer(m.contenido()).isEmpty() && LecturaDeCompra.quiereComprar(m.contenido())) {
                        nombre = m.contenido().trim().replaceFirst("(?iu)^(quiero|me das|dame|necesito|busco|quisiera)\\s+(la|el|las|los|una|un|unas|unos)?\\s*", "");
                    }
                }
                if (nombre == null || nombre.length() < 3) {
                    return false;
                }
                r = pedidos.alBuscarArticuloPorNombre(cliente.id(), "quiero " + cantidad + " de " + nombre);
            }
            if (r.isEmpty()) {
                return false;
            }
            TrazaDeTurno.marcar("SISTEMA:cantidad_sola_rechazada_por_la_ia");
            log.info("WhatsApp cliente {}: la IA rechazó la cantidad «{}» como inválida; la toma el sistema con el último código que vio ({})", cliente.id(), cantidad, codigo);
            enviarRespuestaDePedido(cliente, r.get());
            return true;
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo corregir la cantidad rechazada por la IA ({})", cliente.id(), e.toString());
            return false;
        }
    }

    /** Para la traza y el log: por qué el bot no contesta con la conversación en pausa. */
    private String motivoDeLaPausa(ClienteWhatsapp c, Instant ahora) {
        if (c.botFijoHumano()) {
            return "conversacion_tomada_a_mano";
        }
        long faltan = c.pausaBotDesde() == null ? 0
                : Math.max(0, Duration.between(ahora, c.pausaBotDesde().plus(pausaDelBot)).getSeconds());
        // Sin motivo: una persona contestó hace poco (su respuesta borra el motivo y renueva la pausa, R10).
        String porQue = c.atencionMotivo() != null ? c.atencionMotivo() : "persona_atendiendo";
        return "bot_pausado(" + porQue + ", faltan " + faltan + " s)";
    }

    /** Texto único que recibe un número que no es de prueba (R31). */
    static final String SALUDO_MODO_PRUEBA =
            "¡Hola! 💖 Gracias por escribirnos a Novedades Jade. En un momento una persona te atiende.";

    /** R31: con lista de números de prueba, el bot solo atiende a esos; lista vacía = a todos (producción). */
    boolean atiendeElBot(String telefono) {
        if (siempreAtiende.test(telefono)) {
            return true;
        }
        if (numerosDePrueba.isEmpty()) {
            return true;
        }
        String diez = com.ventas.key.hexagonal.whatsapp.dominio.modelo.Telefonos.diezDigitos(telefono);
        return diez != null && numerosDePrueba.contains(diez);
    }

    /** R31: un número ajeno al modo de prueba. Un saludo (solo la primera vez), la conversación queda marcada y llega un correo para contestarle a mano. */
    private void soloSaludarYAvisar(ClienteWhatsapp cliente, MensajeEntrante mensaje) {
        log.info("WhatsApp cliente {}: modo de prueba, el bot no atiende este número; se avisa al administrador", cliente.id());
        boolean primeraVez = !mensajes.yaLeHabiamosEscrito(cliente.id());
        TrazaDeTurno.marcar(primeraVez ? "SISTEMA:modo_de_prueba" : "SIN_RESPUESTA:modo_de_prueba");
        clientes.marcarAtencion(cliente.id(), TextoDeAtencion.MODO_DE_PRUEBA, reloj.instant());
        if (primeraVez) {
            try {
                envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, SALUDO_MODO_PRUEBA);
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: no se pudo mandar el saludo del modo de prueba ({})", cliente.id(), e.toString());
            }
        }
        try {
            aviso.mensajeDeNumeroNoDePrueba(cliente.telefono(), cliente.nombre(), textoParaLista(mensaje));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo avisar al administrador del modo de prueba ({})", cliente.id(), e.toString());
        }
    }

    @Override
    public void registrarEstadoDeEntrega(EstadoDeEntrega estado) {
        if (estado == null || vacio(estado.waMessageId())) {
            return;
        }
        mensajes.actualizarEstadoPorWaId(estado).ifPresent(clienteId -> {
            if (estado.estado() == EstadoMensaje.FALLIDO) {
                // R6: un fallo asíncrono (ej. 131047) se registra y se avisa a una persona. Jamás se reintenta.
                clientes.marcarAtencion(clienteId, TextoDeAtencion.ENVIO_FALLIDO, reloj.instant());
                log.warn("WhatsApp cliente {}: Meta avisó que el mensaje {} falló (código {}), sin reintento",
                        clienteId, estado.waMessageId(), estado.codigoError());
            }
        });
    }

    @Override
    public List<ClienteWhatsapp> conversacionesConPausaVencida() {
        return clientes.conPausaVencida(reloj.instant().minus(pausaDelBot));
    }

    /**
     * R23. Pasada la ventana de pausa el bot RETOMA. Primero se apaga la marca de pausa de forma atómica (quien la apaga es
     * el único que sigue: dos corridas del job, o dos pods, nunca contestan dos veces). Si el cliente dejó mensajes sin
     * respuesta y la ventana de 24 h sigue abierta, el bot contesta el ÚLTIMO por el mismo camino de un mensaje nuevo
     * ({@link #atenderConElBot}: control de abuso, horario, pedidos…), con el historial completo (los mensajes de personas
     * ya van marcados al modelo). Si no hay nada sin responder (por ejemplo la persona ya había contestado todo, o el bot
     * escaló y el cliente no escribió más) solo se apaga la pausa: no se manda nada ni se vuelve a escalar.
     */
    @Override
    public void retomarConversacion(long clienteId) {
        Instant ahora = reloj.instant();
        if (!clientes.limpiarPausaVencida(clienteId, ahora.minus(pausaDelBot))) {
            return; // ya la retomó otro, la renovó una persona, o la tomaron a mano
        }
        ClienteWhatsapp cliente = clientes.porId(clienteId).orElse(null);
        if (cliente == null) {
            return;
        }
        Optional<MensajeWhatsapp> pendiente = mensajes.ultimoEntranteSinResponder(clienteId);
        if (pendiente.isEmpty()) {
            log.info("WhatsApp cliente {}: venció la pausa del bot y no hay nada sin responder, solo se reanuda", clienteId);
            return;
        }
        if (!cliente.ventanaAbierta(ahora)) {
            // R2: pasaron 24 h desde su último mensaje: no hay mensaje libre posible. Queda como estaba para una persona.
            log.info("WhatsApp cliente {}: venció la pausa pero la ventana de 24 h ya cerró, el bot no contesta", clienteId);
            return;
        }
        MensajeWhatsapp m = pendiente.get();
        List<MensajeWhatsapp> recientes = mensajes.ultimos(clienteId, 30);
        for (MensajeWhatsapp x : recientes) {
            if (x.id() > m.id() && x.direccion() == DireccionMensaje.SALIENTE && x.origen() == OrigenMensaje.BOT) {
                // Ya hay un mensaje del bot DESPUÉS del pendiente (aunque no haya salido): contestar de nuevo repetiría
                // el escalado o el fallo cada 5 min. Solo se apaga la pausa; la marca de atención no se toca.
                log.info("WhatsApp cliente {}: el bot ya intentó contestar ese mensaje, no se repite", clienteId);
                return;
            }
        }
        long ultimoAntes = recientes.isEmpty() ? 0 : recientes.get(recientes.size() - 1).id();
        log.info("WhatsApp cliente {}: venció la pausa del bot, retoma y contesta el último mensaje sin responder", clienteId);
        boolean estabaMarcada = cliente.requiereAtencion();
        clientes.marcarAtencion(clienteId, false);
        atenderConElBot(cliente, new MensajeEntrante(m.waMessageId(), cliente.telefono(), cliente.nombre(), m.tipo(),
                m.contenido(), m.enviadoEn()), false);
        List<MensajeWhatsapp> despues = mensajes.ultimos(clienteId, 1);
        boolean algoNuevo = !despues.isEmpty() && despues.get(despues.size() - 1).id() > ultimoAntes;
        if (!algoNuevo && estabaMarcada) {
            // El bot no contestó (espera, bloqueo, límite por hora): la marca sigue para una persona.
            clientes.marcarAtencion(clienteId, true);
        }
    }

    /** R11: el bot ya no contesta hoy a este número. Queda marcada en la pantalla y se avisa por correo una vez al día. */
    private void limiteDelDia(ClienteWhatsapp cliente, MensajeEntrante mensaje, String clave) {
        clientes.marcarAtencion(cliente.id(), TextoDeAtencion.LIMITE_DEL_DIA, reloj.instant());
        int limiteQueAplica = abuso.limiteDiario(clave);
        boolean teniaVenta = abuso.tuvoVentaEnCurso(clave);
        log.info("WhatsApp cliente {}: SIN_RESPUESTA motivo=LIMITE_DEL_DIA (llegó a {} mensajes en 12 h{}), el bot no contesta hasta que pase la ventana",
                cliente.id(), limiteQueAplica, teniaVenta ? ", con venta en curso" : "");
        if (!abuso.primerAvisoDeLimiteDelDia(clave)) {
            TrazaDeTurno.marcar("SIN_RESPUESTA:limite_del_dia(" + limiteQueAplica + " mensajes en 12 h, ya se le avisó)");
            return;
        }
        TrazaDeTurno.marcar("SISTEMA:limite_del_dia");
        // Una sola vez al día: se le avisa al cliente que un administrador seguirá (así no se queda en silencio) y se avisa por correo.
        try {
            envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, PoliticaDeRespuestaWhatsapp.LIMITE_DEL_DIA);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo avisar al cliente del límite del día ({})", cliente.id(), e.toString());
        }
        try {
            aviso.clienteLlegoAlLimiteDelDia(cliente.telefono(), cliente.nombre(), textoParaLista(mensaje), limiteQueAplica, teniaVenta);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo avisar al administrador del límite diario ({})", cliente.id(), e.toString());
        }
    }

    /**
     * @param volvioConElBot el cliente pidió una persona y en ESTE mensaje dijo que mejor sigue con el bot (ya se quitaron la pausa y la
     *                       marca): si no dijo nada más se le contesta {@link PoliticaDeRespuestaWhatsapp#SEGUIMOS_CONTIGO}; si trae algo más
     *                       («sigo contigo, ¿tienes moto caja?») sigue el camino normal.
     */
    private void atenderConElBot(ClienteWhatsapp cliente, MensajeEntrante mensaje, boolean volvioConElBot) {
        String clave = "whatsapp:" + cliente.telefono();
        if (abuso.bloqueado(clave)) {
            // Decisión del dueño (2026-12-02): el anti-abuso se queda. Aquí no se cuenta el mensaje ni se llama a la IA; queda el motivo.
            String porQue = abuso.motivoDelBloqueo(clave);
            TrazaDeTurno.marcar("SIN_RESPUESTA:" + porQue);
            log.info("WhatsApp cliente {}: SIN_RESPUESTA motivo={} (anti-abuso, el bot no contesta)", cliente.id(), porQue);
            // Ronda QA 2026-12-09: en la espera corta (45 s) se avisa UNA vez por espera para que el cliente no crea que el bot se rompió.
            // El bloqueo largo (30 h) sigue en silencio, como decidió el dueño.
            if (porQue != null && porQue.startsWith("cooldown")) {
                Instant antes = avisoDeEspera.get(clave);
                Instant ahoraAviso = Instant.now();
                if (antes == null || Duration.between(antes, ahoraAviso).getSeconds() > 120) {
                    avisoDeEspera.put(clave, ahoraAviso);
                    TrazaDeTurno.marcar("SISTEMA:aviso_de_espera");
                    envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, "Dame unos segundos ⏳ y vuelve a escribirme, por favor 😊");
                }
            }
            return;
        }
        // R11 (cambiado 2026-12-11): ya no hay exención total en medio de una venta (se podía platicar sin fin con algo en el
        // carrito). Con venta en curso el número pasa a un tope más alto (whatsapp.bot.max-mensajes-con-venta, 40) y se queda
        // con él toda la ventana de 12 h, así después de crear o cancelar el pedido todavía puede preguntar por él.
        // Al llegar al tope el bot se detiene, la conversación queda marcada y el administrador recibe UN correo por número y por día.
        boolean conVentaEnCurso = pedidos != null && pedidos.hayVentaEnProgreso(cliente.id());
        if (abuso.limiteExcedido(clave, conVentaEnCurso)) {
            limiteDelDia(cliente, mensaje, clave);
            return;
        }
        abuso.registrarMensaje(clave);

        Instant ahora = reloj.instant();
        if (!cliente.ventanaAbierta(ahora)) {
            // R5: el mensaje ya cumplió 24 h (llegó tarde): nada de mensaje libre.
            dejarPendiente(cliente, ahora);
            return;
        }

        boolean esPrimeraVez = !mensajes.yaLeHabiamosEscrito(cliente.id());
        if (!mensaje.esTexto()) {
            escalar(cliente, MotivoDeEscalada.MANDO_UN_ADJUNTO, esPrimeraVez, textoParaLista(mensaje),
                    PoliticaDeRespuestaWhatsapp.saludoAdjunto(esPrimeraVez));
            return;
        }

        if (volvioConElBot && LecturaDeCompra.soloQuiereSeguirConElBot(mensaje.texto())) {
            TrazaDeTurno.marcar("SISTEMA:salida_de_la_pausa");
            envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, PoliticaDeRespuestaWhatsapp.SEGUIMOS_CONTIGO);
            return;
        }

        // Fase E: pedir una persona («quiero hablar con un administrador») lo decide el SISTEMA, en cualquier momento de la conversación.
        // También cuenta un «sí» a «¿quieres que te atienda una persona?». Solo así el bot se aparta (R10, hallazgo #3 del 2026-12-03).
        boolean pidio = LecturaDeCompra.pidePersona(mensaje.texto());
        if (pidio || aceptoQueLoAtiendaUnaPersona(cliente.id(), mensaje.texto())) {
            TrazaDeTurno.marcar(pidio ? "SISTEMA:pidio_una_persona" : "SISTEMA:acepto_una_persona");
            escalar(cliente, MotivoDeEscalada.PIDIO_UNA_PERSONA, esPrimeraVez, textoParaLista(mensaje),
                    PoliticaDeRespuestaWhatsapp.saludoEscalado(esPrimeraVez));
            return;
        }

        // 2026-12-11 (pedido del dueño): el bot no sabe nada de un pedido ya hecho. Si pregunta por él («cuánto debo», «dónde está mi pedido»,
        // «quiero cancelar mi pedido»), texto cordial fijo y se avisa al administrador (pantalla y correo); la IA no contesta (0 tokens).
        // R78: «¿me facturan mi pedido?» no es para el administrador: no se factura, y eso lo contesta el sistema abajo.
        boolean preguntaPorFactura = PreguntasDelNegocio.leer(mensaje.texto()).filter(PreguntasDelNegocio.Tema.FACTURA::equals).isPresent();
        if (pedidos != null && !preguntaPorFactura && pedidos.preguntaPorUnPedidoYaHecho(cliente.id(), cliente.telefono(), mensaje.texto())) {
            abuso.registrarEntendido(clave);
            fallosSeguidos.remove(cliente.id());
            avisarQueUnAdministradorVeSuPedido(cliente, esPrimeraVez, textoParaLista(mensaje));
            return;
        }

        // R67 a R70, R72, R73 y R78 (2026-12-26): «¿están abiertos ahorita?», «¿abren el 1 de enero?», «¿cuánto tiempo me guardan el apartado?», «¿dan garantía?»,
        // «¿me haces un descuento?», «¿cuánto cobran por llevarlo a Tejupilco?», «¿hacen factura?», «ya tengo mi QR, ¿cómo lo uso?», «explícame la campaña»:
        // el sistema ya sabe la respuesta y la da siempre igual, sin la IA (unas veces daba el dato y otras lo pasaba a una persona).
        if (contestarPreguntaDelNegocio(cliente, mensaje, esPrimeraVez, clave)) {
            return;
        }

        if (pedidos != null) {
            // Retomar: la compra caduca a las 12 h; si el cliente regresa con artículos guardados, primero se revalida el stock y la campaña de hoy.
            try {
                Optional<RespuestaDePedido> alRetomar = pedidos.alRetomar(cliente.id());
                if (alRetomar.isPresent()) {
                    enviarRespuestaDePedido(cliente, alRetomar.get());
                    return;
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: falló la revisión al retomar ({}); sigue el flujo normal", cliente.id(), e.toString());
            }
            // O2 (#9): «cancela todo» / «ya no quiero comprar» lo decide el SISTEMA: vacía la compra en curso (también un resumen esperando) y
            // lo confirma, sin pedir un número de pedido que no existe. Si habla de un pedido ya hecho y sí tiene uno, sigue la IA.
            try {
                Optional<RespuestaDePedido> cancelo = pedidos.alCancelarLaCompra(cliente.id(), cliente.telefono(), mensaje.texto());
                if (cancelo.isPresent()) {
                    TrazaDeTurno.marcar("SISTEMA:cancelo_la_compra");
                    enviarRespuestaDePedido(cliente, cancelo.get());
                    return;
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: falló la revisión de «cancela todo» ({}); sigue el flujo normal", cliente.id(), e.toString());
            }
            // R16: si hay un resumen esperando el «sí» del cliente, eso se resuelve aquí con reglas fijas, sin la IA.
            Optional<RespuestaDePedido> alConfirmar = pedidoAlResponder(cliente, mensaje);
            if (alConfirmar.isPresent()) {
                enviarRespuestaDePedido(cliente, alConfirmar.get());
                return;
            }
            // F15: datos, pedidos o avance de OTRA persona: no se dan y se ofrece pasar con una persona (0 tokens, sin IA).
            if (LecturaDeCompra.pideDatosDeOtraPersona(mensaje.texto())) {
                log.info("WhatsApp cliente {}: guardian=DATOS_DE_OTRA_PERSONA pidió datos de otra persona; no se dan y se le ofrece una persona", cliente.id());
                envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, TextosDePedido.noDoyDatosDeOtraPersona());
                return;
            }
            // «Quiero ver las fotos de mis productos»: el sistema manda las fotos de lo que lleva (no depende de que la IA conozca los [ref]).
            if (LecturaDeCompra.pideFotosDeLoQueLleva(mensaje.texto())) {
                List<Integer> suyos = pedidos.articulosEnLaVenta(cliente.id());
                if (!suyos.isEmpty()) {
                    envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, "¡Claro! Te mando las fotos de lo que llevas 📸");
                    enviarFotos(cliente, suyos, "te mando 📸");
                    return;
                }
            }
            // «¿Me muestras una foto de este artículo?»: el sistema resuelve cuál es y la manda; si no sabe cuál, pregunta (nunca pasa a una persona).
            if (LecturaDeCompra.pideFoto(mensaje.texto())) {
                List<Integer> cual = pedidos.articulosParaFoto(cliente.id(), mensaje.texto(), textosQueVioElCliente(cliente.id()));
                if (cual.isEmpty()) {
                    envio.enviarTexto(cliente.id(), OrigenMensaje.BOT,
                            "¡Claro! 📸 ¿De cuál artículo quieres la foto? Dime su nombre o su código de barras 💖");
                } else {
                    envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, cual.size() == 1 ? "¡Claro! Te la mando 📸" : "¡Claro! Te las mando 📸");
                    enviarFotos(cliente, cual, "te mando 📸");
                }
                return;
            }
            // Quitar un artículo del carrito desde cualquier paso: lo hace el sistema si sabe cuál es.
            try {
                Optional<RespuestaDePedido> suMeta = pedidos.alPreguntarPorSuMeta(cliente.id(), mensaje.texto());
                if (suMeta.isPresent()) {
                    enviarRespuestaDePedido(cliente, suMeta.get());
                    return;
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: falló la respuesta sobre su meta ({}); sigue el flujo normal", cliente.id(), e.toString());
            }
            try {
                // O3 (caso 3): con un «sí», lo último que dijo el bot dice si fue «¿Quitamos 2 de…?» (se quitan esas piezas, no el artículo).
                String delBot = LecturaDeCompra.esConfirmacion(mensaje.texto()) ? ultimoTextoDelBot(cliente.id()) : null;
                Optional<RespuestaDePedido> quitado = pedidos.alQuitarArticulo(cliente.id(), mensaje.texto(), delBot);
                if (quitado.isPresent()) {
                    enviarRespuestaDePedido(cliente, quitado.get());
                    return;
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: falló el quitar un artículo ({}); sigue el flujo normal", cliente.id(), e.toString());
            }
            // R35: quién hace el pedido y quién lo recibe lo pregunta el SISTEMA con pasos fijos (después del «sí» al carrito), no la IA.
            Optional<RespuestaDePedido> identidad = alDarSuIdentidad(cliente, mensaje);
            if (identidad.isPresent()) {
                enviarRespuestaDePedido(cliente, identidad.get());
                return;
            }
            // Los datos para transferir SOLO se dan cuando el cliente los pide (anticipo, abono, «cómo pago»); no van en el mensaje del pedido.
            // O2 (#10): y solo si ya tiene un pedido hecho por aquí; sin pedido se le explica cómo es el pago, sin datos bancarios.
            Optional<RespuestaDePedido> datosParaPagar = pedidos.alPedirDatosParaPagar(cliente.id(), cliente.telefono(), mensaje.texto());
            if (datosParaPagar.isPresent()) {
                enviarRespuestaDePedido(cliente, datosParaPagar.get());
                return;
            }
            // Fase C: lugar, forma de pago, teléfono, correo, nota y privacidad también los pregunta el sistema; cambiar uno regresa al resumen.
            Optional<RespuestaDePedido> datosDelPedido = alDarSusDatos(cliente, mensaje);
            if (datosDelPedido.isPresent()) {
                enviarRespuestaDePedido(cliente, datosDelPedido.get());
                return;
            }
            // «Ver más» después de una lista que armó el sistema: la página siguiente, sin pasar por la IA.
            try {
                Optional<RespuestaDePedido> verMas = pedidos.alPedirVerMas(cliente.id(), mensaje.texto());
                if (verMas.isPresent()) {
                    enviarRespuestaDePedido(cliente, verMas.get());
                    return;
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: falló «ver más» ({}); sigue la IA", cliente.id(), e.toString());
            }
            // Ronda QA 2026-12-09 (pedido del dueño, A): la respuesta a «¿Estás buscando *X*?» y a «¿Quieres que te los muestre?» la resuelve el
            // SISTEMA (antes ese «sí» se quedaba sin salida): busca X, le ofrece ver otros artículos o le pregunta qué busca entonces.
            String corto = mensaje.texto();
            if (corto != null && corto.length() <= 80 && (LecturaDeCompra.esConfirmacion(corto) || LecturaDeCompra.quiereQueSeLosMuestre(corto)
                    || LecturaDeCompra.diceQueNo(corto))) {
                try {
                    Optional<RespuestaDePedido> buscaEso = pedidos.alResponderSiBuscaEso(cliente.id(), corto, ultimoTextoDelBot(cliente.id()));
                    if (buscaEso.isPresent()) {
                        TrazaDeTurno.marcar("SISTEMA:estas_buscando");
                        enviarRespuestaDePedido(cliente, buscaEso.get());
                        return;
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: falló la respuesta a «¿Estás buscando…?» ({}); sigue el flujo normal", cliente.id(), e.toString());
                }
            }
            // R2-B (ajuste): «el 2» justo después de «¿qué otro te gustaría?» (dijo «no» a toda la lista que se le enseñó de uno en uno).
            if (corto != null && corto.length() <= 40) {
                try {
                    Optional<RespuestaDePedido> deLaRonda = pedidos.alElegirDeLaRondaTerminada(cliente.id(), corto, ultimoTextoDelBot(cliente.id()));
                    if (deLaRonda.isPresent()) {
                        TrazaDeTurno.marcar("SISTEMA:uno_por_uno_ronda");
                        enviarRespuestaDePedido(cliente, deLaRonda.get());
                        return;
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: falló la elección tras la ronda ({}); sigue el flujo normal", cliente.id(), e.toString());
                }
            }
            // R2-B (ajuste 3): sin ronda guardada, «el 2» tras «¿qué otro te gustaría?» elige de la última lista numerada que mandó el sistema.
            if (corto != null && corto.length() <= 40 && LecturaDeCompra.numeroEnLaLista(corto) != null) {
                try {
                    String ultimoBot = ultimoTextoDelBot(cliente.id());
                    String lista = ultimoBot == null ? null : ultimaListaNumeradaDelSistema(cliente.id());
                    if (lista != null) {
                        Optional<RespuestaDePedido> deLaLista = pedidos.alElegirDeLaListaNumerada(cliente.id(), corto, ultimoBot, lista);
                        if (deLaLista.isPresent()) {
                            TrazaDeTurno.marcar("SISTEMA:lista_numerada");
                            enviarRespuestaDePedido(cliente, deLaLista.get());
                            return;
                        }
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: falló la elección de la lista numerada ({}); sigue el flujo normal", cliente.id(), e.toString());
                }
            }
            // QA 2026-12-10: «el 3» justo después de la lista de la campaña (viñetas) elige el 3.º renglón de ESA lista, sin pasar por la IA.
            if (corto != null && corto.length() <= 40 && LecturaDeCompra.numeroEnLaLista(corto) != null) {
                try {
                    String ultimoBot = ultimoTextoDelBot(cliente.id());
                    if (ultimoBot != null && ultimoBot.contains(ContextoDeCampana.ENCABEZADO_LISTA)) {
                        Optional<RespuestaDePedido> deCampana = pedidos.alElegirDeLaListaDeCampana(cliente.id(), corto, ultimoBot);
                        if (deCampana.isPresent()) {
                            TrazaDeTurno.marcar("SISTEMA:lista_campana");
                            enviarRespuestaDePedido(cliente, deCampana.get());
                            return;
                        }
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: falló la elección de la lista de la campaña ({}); sigue el flujo normal", cliente.id(), e.toString());
                }
            }
            // Un código de barras (y, si falta, su cantidad) lo resuelve el sistema con reglas fijas: no depende de que la IA escriba la marca.
            // «Quiero la bolsa guess azul»: el sistema comprueba el color del artículo antes de seguir (si no lo tiene, se lo dice).
            Optional<RespuestaDePedido> paraAlguien = pedidos.alBuscarParaAlguien(cliente.id(), mensaje.texto());
        if (paraAlguien.isPresent()) {
            enviarRespuestaDePedido(cliente, paraAlguien.get());
            return;
        }
        Optional<RespuestaDePedido> cambioDePiezas = pedidos.alCambiarLaCantidad(cliente.id(), mensaje.texto());
        if (cambioDePiezas.isPresent()) {
            enviarRespuestaDePedido(cliente, cambioDePiezas.get());
            return;
        }
        Optional<RespuestaDePedido> delColor = pedidos.alPreguntarElColor(cliente.id(), mensaje.texto());
        if (delColor.isPresent()) {
            enviarRespuestaDePedido(cliente, delColor.get());
            return;
        }
        // R71 (2026-12-26): «me interesan los jeans», «¿tienes juguetes para un niño de 5 años?»: la lista la arma el sistema, sin la IA.
        Optional<RespuestaDePedido> unTipo = pedidos.alQuererVerUnTipo(cliente.id(), mensaje.texto());
        if (unTipo.isPresent()) {
            abuso.registrarEntendido(clave);
            fallosSeguidos.remove(cliente.id());
            enviarListaConCampana(cliente, mensaje, esPrimeraVez, unTipo.get(), false);
            return;
        }
        Optional<RespuestaDePedido> porCodigo = pedidos.alPedirConUnColor(cliente.id(), mensaje.texto());
            if (porCodigo.isEmpty()) {
                porCodigo = alRecibirCodigoDeBarras(cliente, mensaje);
            }
            if (porCodigo.isEmpty() && (LecturaDeCompra.quiereComprar(mensaje.texto()) || LecturaDeCompra.pideConVerbo(mensaje.texto()))) {
                // Pidió por NOMBRE un artículo que el bot acaba de mostrar («quiero 1 bolsa tote bag»): se resuelve con su código de barras.
                porCodigo = alNombrarUnArticuloMostrado(cliente, mensaje, List.of());
            }
            if (porCodigo.isEmpty() && (LecturaDeCompra.quiereComprar(mensaje.texto()) || LecturaDeCompra.preguntaSiHay(mensaje.texto())
                    || LecturaDeCompra.preguntaElPrecioDe(mensaje.texto()) || LecturaDeCompra.pideConVerbo(mensaje.texto()))) {
                // Fase E: pidió un artículo por NOMBRE (aunque lo escriba mal: «hotweels») sin que se le haya mostrado: el sistema lo busca.
                try {
                    porCodigo = pedidos.alBuscarArticuloPorNombre(cliente.id(), mensaje.texto());
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: falló la búsqueda por nombre ({}); sigue la IA", cliente.id(), e.toString());
                }
            } else if (porCodigo.isEmpty()) {
                // R77: ya había dicho cuántas («si compro 12 piezas…») y ahora solo dice de cuál («de la bolsa guess»): se revisa si alcanzan.
                porCodigo = pedidos.alDecirDeCualArticulo(cliente.id(), mensaje.texto());
            }
            if (porCodigo.isPresent()) {
                enviarRespuestaDePedido(cliente, porCodigo.get());
                return;
            }
            // O2 (#7): «sí» a «¿Quieres agregar algo más?» quiere decir que sigue comprando (antes la IA lo tomaba como «es todo»).
            try {
                Optional<RespuestaDePedido> algoMas = pedidos.alQuererAlgoMas(cliente.id(), mensaje.texto(), seLePreguntoAlgoMas(cliente.id()));
                if (algoMas.isPresent()) {
                    TrazaDeTurno.marcar("SISTEMA:que_mas_quieres");
                    enviarRespuestaDePedido(cliente, algoMas.get());
                    return;
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: falló la revisión del «sí» a «¿algo más?» ({}); sigue la IA", cliente.id(), e.toString());
            }
            try {
                Optional<RespuestaDePedido> cambiarConfirmado = pedidos.alQuererCambiarUnPedidoConfirmado(cliente.id(), cliente.telefono(), mensaje.texto());
                if (cambiarConfirmado.isPresent()) {
                    enviarRespuestaDePedido(cliente, cambiarConfirmado.get());
                    return;
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: falló la revisión de «cambiar un pedido confirmado» ({})", cliente.id(), e.toString());
            }
            // Ronda QA 2026-12-09 (pedido del dueño, A): «quiero cien cecy» y nada de la tienda se llama ni se describe así: el SISTEMA pregunta
            // «¿Estás buscando *cecy*?» (antes la IA a veces no preguntaba y la conversación se quedaba sin salida). Sin una palabra clara, sigue la IA.
            if (LecturaDeCompra.quiereComprar(mensaje.texto())) {
                try {
                    Optional<RespuestaDePedido> dudosa = pedidos.alNoEncontrarloPorNombre(cliente.id(), mensaje.texto());
                    if (dudosa.isPresent()) {
                        TrazaDeTurno.marcar("SISTEMA:estas_buscando");
                        enviarRespuestaDePedido(cliente, dudosa.get());
                        return;
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: falló el «¿Estás buscando…?» ({}); sigue la IA", cliente.id(), e.toString());
                }
            }
            // E04 (2026-12-08): «sí» suelto sin nada pendiente (ni pregunta de sí/no del bot): texto fijo, sin la IA (inventaba piezas).
            try {
                Optional<RespuestaDePedido> siSuelto = LecturaDeCompra.esAfirmacion(mensaje.texto())
                        ? pedidos.alAfirmarSinNadaPendiente(cliente.id(), mensaje.texto(), ultimoTextoDelBot(cliente.id()))
                        : Optional.empty();
                if (siSuelto.isPresent()) {
                    TrazaDeTurno.marcar("SISTEMA:si_sin_nada_pendiente");
                    enviarRespuestaDePedido(cliente, siSuelto.get());
                    return;
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: falló la revisión del «sí» sin nada pendiente ({}); sigue la IA", cliente.id(), e.toString());
            }
            // E04 t6-t10, t16 (2026-12-08): «no», «nel», «mmm», «ajá»… suelto sin nada pendiente: texto fijo, sin la IA (se despedía).
            try {
                Optional<RespuestaDePedido> noSuelto = LecturaDeCompra.esNoOMuletillaSuelta(mensaje.texto())
                        ? pedidos.alNegarSinNadaPendiente(cliente.id(), mensaje.texto(), ultimoTextoDelBot(cliente.id()))
                        : Optional.empty();
                if (noSuelto.isPresent()) {
                    TrazaDeTurno.marcar("SISTEMA:no_sin_nada_pendiente");
                    enviarRespuestaDePedido(cliente, noSuelto.get());
                    return;
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: falló la revisión del «no» sin nada pendiente ({}); sigue la IA", cliente.id(), e.toString());
            }
        }

        // Lista de juguetes de la campaña: la arma el SISTEMA con todos (la IA mostraba solo unos cuantos) y de 10 en 10.
        if (campana != null && (ContextoDeCampana.pideVerLosDescuentos(mensaje.texto())
                || (paginaDeCampana.containsKey(cliente.id()) && ContextoDeCampana.pideVerMas(mensaje.texto())))) {
            Optional<String> lista = listaDeCampana(cliente, mensaje.texto());
            if (lista.isPresent()) {
                envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, lista.get());
                return;
            }
        }

        // Ahorro de tokens (O2): «Hola», «buenas tardes»… solos (sin pregunta) y sin compra en curso: texto fijo del sistema, 0 tokens.
        // «Hola, ¿tienes bolsas?» NO es saludo puro y sigue a la IA. El resto de candados (abuso, tope, horario, 24 h) ya corrieron arriba.
        if (saludoFijo && (ContextoDeCampana.esSaludoPuro(mensaje.texto()) || (esPrimeraVez && LecturaDeCompra.esSoloCortesia(mensaje.texto()))) && (pedidos == null || !pedidos.hayVentaEnProgreso(cliente.id()))) {
            String saludo = esPrimeraVez
                    ? "¡Hola! " + PoliticaDeRespuestaWhatsapp.presentacion() + " ¿En qué te puedo ayudar? 😊"
                    : TEXTO_SALUDO_SIN_PREGUNTAS;
            String anuncio = anuncioDeCampana(cliente, mensaje, esPrimeraVez, saludo, true);
            abuso.registrarEntendido(clave);
            fallosSeguidos.remove(cliente.id());
            TrazaDeTurno.marcar("SISTEMA:saludo_fijo");
            if (!anuncio.isEmpty()) {
                TrazaDeTurno.marcar("SISTEMA_ANEXO:campana");
            }
            envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, saludo + anuncio);
            return;
        }

        // Ahorro de tokens (F14, 2026-12-11): «gracias», «ok gracias», «jaja»… SOLOS: texto fijo, 0 tokens (antes la IA: 13 a 21 mil). Se activa con la
        // misma bandera del saludo fijo. Con «¿Es este?», cantidad o lista esperando, esas compuertas ya contestaron arriba. Un primer mensaje
        // («jaja» de alguien nuevo) se trata como saludo (arriba): lleva la presentación y la campaña.
        if (saludoFijo && !esPrimeraVez && LecturaDeCompra.esSoloCortesia(mensaje.texto())) {
            boolean conPedido = pedidos != null && pedidos.hayVentaEnProgreso(cliente.id());
            if (pedidos != null && !LecturaDeCompra.esSoloRisa(mensaje.texto())) {
                pedidos.olvidarPiezasSinArticulo(cliente.id());   // R77: «gracias» cierra lo que preguntaba
            }
            abuso.registrarEntendido(clave);
            fallosSeguidos.remove(cliente.id());
            TrazaDeTurno.marcar("SISTEMA:cortesia_fija");
            envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, TextosDePedido.alAgradecerOReir(!LecturaDeCompra.esSoloRisa(mensaje.texto()), conPedido));
            return;
        }

        // Ahorro de tokens (O3): tecleo sin sentido («asdfgh») y sin compra en curso: texto fijo, 0 tokens. Se conserva el contador anti-abuso
        // (cooldown de 45 s y, a la tercera, 30 h; decisión del dueño 2026-12-02). Groserías, mensajes largos, emojis y números siguen a la IA.
        if (sinSentidoFijo && LecturaDeCompra.esTextoSinSentido(mensaje.texto()) && (pedidos == null || !pedidos.hayVentaEnProgreso(cliente.id()))) {
            abuso.registrarNoEntendido(clave);
            fallosSeguidos.remove(cliente.id());
            TrazaDeTurno.marcar("SISTEMA:sin_sentido_fijo");
            envio.enviarTexto(cliente.id(), OrigenMensaje.BOT,
                    (esPrimeraVez ? "¡Hola! " + PoliticaDeRespuestaWhatsapp.presentacion() + " " : "") + TEXTO_PEDIR_QUE_LO_REPITA);
            return;
        }

        // Ahorro de tokens (O4): el cliente manda lo MISMO que acaba de mandar (hace menos de unos minutos), sin compra en curso, y lo que se le
        // contestó fue un solo texto del bot que sigue valiendo (los mismos artículos, con los mismos precios y todos a la venta): se le reenvía
        // igual, sin IA. Si algo cambió (artículo agotado, precio nuevo) o hay la menor duda, sigue la IA como siempre.
        if (repetidoFijo && (pedidos == null || !pedidos.hayVentaEnProgreso(cliente.id()))) {
            Optional<String> igual = respuestaAnteriorSiElClienteRepite(cliente, mensaje);
            if (igual.isPresent()) {
                abuso.registrarEntendido(clave);
                fallosSeguidos.remove(cliente.id());
                TrazaDeTurno.marcar("SISTEMA:repetido_fijo");
                envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, igual.get());
                return;
            }
        }

        if (pedidos != null && tomarLaCantidadDelArticuloMostrado(cliente, mensaje.texto())) {
            abuso.registrarEntendido(clave);
            fallosSeguidos.remove(cliente.id());
            return;
        }

        String cruda;
        try {
            if (pedidos != null) {
                // R77: «si compro 12 piezas, ¿me das mayoreo?»: la IA contesta lo del mayoreo y el sistema guarda las 12 para cuando diga de cuál.
                pedidos.recordarPiezasSinArticulo(cliente.id(), mensaje.texto());
            }
            String contextoDePedido = pedidos == null ? null : contextoDePedido(cliente);
            TrazaDeTurno.marcar("IA");
            cruda = cerebro.responder(mensaje.texto(), historialPara(cliente.id(), mensaje), esPrimeraVez, contextoDePedido,
                    contextoDeCampana(cliente, mensaje, esPrimeraVez));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: el chatbot falló ({}), se pasa a una persona", cliente.id(), e.getMessage());
            escalar(cliente, MotivoDeEscalada.FALLO_EL_ASISTENTE, esPrimeraVez, textoParaLista(mensaje),
                    PoliticaDeRespuestaWhatsapp.saludoEscalado(esPrimeraVez));
            return;
        }
        // Decisión del dueño (2026-12-02): el bloqueo por mensajes que el bot no entiende SE QUEDA como estaba (cooldown de 45 s y, a la
        // tercera, 30 h): protege contra quien manda cosas sin sentido.
        // E04 (2026-12-08): la IA se despide (##FAREWELL## o «¡Que tengas un buen día!», «aquí estaré») y el cliente NO se despidió ni hay
        // señal de abuso real (groserías, letras sin sentido, mensaje largo): no se despide; texto fijo y NO cuenta como «no entendido».
        if (!esPrimeraVez && LecturaDeCompra.esDespedidaDelBot(cruda) && !LecturaDeCompra.clienteSeDespide(mensaje.texto())
                && !LecturaDeCompra.pareceAbuso(mensaje.texto()) && !traeOtraMarca(cruda) && !cruda.contains("$")) {
            abuso.registrarEntendido(clave);
            fallosSeguidos.remove(cliente.id());
            TrazaDeTurno.marcar("IA_DESCARTADA:despedida_sin_que_el_cliente_se_despidiera");
            envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, TextosDePedido.estaBienDimeQueBuscas());
            return;
        }
        if (cruda != null && cruda.contains("##FAREWELL##")) {
            abuso.registrarNoEntendido(clave);
        } else {
            abuso.registrarEntendido(clave);
        }

        if (pedidos != null && corregirCantidadRechazadaPorLaIa(cliente, cruda, mensaje.texto())) {
            return;
        }
        // Ronda QA 2026-12-09: la IA no debe soltar «la cantidad debe ser un número entero» (mensaje técnico) cuando el sistema no lo corrigió.
        if (pedidos != null && cruda != null && !cruda.contains("##") && cruda.toLowerCase(java.util.Locale.ROOT).contains("n\u00famero entero")) {
            TrazaDeTurno.marcar("IA_DESCARTADA:cantidad_tecnica");
            envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, TextosDePedido.cantidadInvalida() + " " + TextosDePedido.cuantasPiezasSinArticulo());
            return;
        }
        if (pedidos != null) {
            // C1-03 (2026-12-10): «Hola, ¿tienes bolsas?» se contesta con la lista del sistema (##LISTAR##), que no pasa por el anexo de abajo:
            // la línea de la campaña se pone aquí para que el primer mensaje no la pierda.
            if (cruda != null && InterpreteDeMarcas.contieneMarcaDeListar(cruda)) {
                String anuncioLista = anuncioDeCampana(cliente, mensaje, esPrimeraVez, "", cruda.contains(MARCA_SALUDO));
                ANUNCIO_PARA_LA_LISTA.set(anuncioLista.isEmpty() ? null : anuncioLista);
            }
            try {
                if (atenderMarcasDePedido(cliente, cruda, mensaje.texto())) {
                    return;
                }
            } finally {
                ANUNCIO_PARA_LA_LISTA.remove();
            }
        }

        // R78: habló de su QR y la IA le dijo que lo valida una persona sin escribir ##HUMANO##: cuenta como el aviso.
        boolean faltaElAvisoDelQr = PreguntasDelNegocio.hablaDeSuQr(mensaje.texto()) && PoliticaDeRespuestaWhatsapp.diceQueUnaPersonaVeElQr(cruda);
        RespuestaDelBot respuesta = PoliticaDeRespuestaWhatsapp.interpretar(faltaElAvisoDelQr ? "##HUMANO## " + cruda : cruda, esPrimeraVez);
        if (respuesta instanceof RespuestaDelBot.Escalar escalar) {
            if (escalar.motivo() == MotivoDeEscalada.FALLO_EL_ASISTENTE && !yaFalloSeguido(cliente.id(), cruda)) {
                // Decisión del dueño (2026-12-01): un tropiezo suelto del bot (su respuesta salió vacía o el filtro la frenó) NO pasa la
                // conversación a una persona: se le pide al cliente que lo repita. Solo si falla seguido se pasa a una persona.
                TrazaDeTurno.marcar("IA_DESCARTADA:tropiezo_pedir_que_lo_repita");
                envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, TEXTO_PEDIR_QUE_LO_REPITA);
                return;
            }
            fallosSeguidos.remove(cliente.id());
            if (escalar.motivo() == MotivoDeEscalada.PIDIO_UNA_PERSONA) {
                // La IA escribió ##HUMANO## (o ##ESCALAR##) y el sistema NO vio que el cliente pidiera una persona (eso ya regresó arriba).
                if (LecturaDeCompra.mencionaUnaPersona(mensaje.texto())) {
                    // «Un asesor, por favor», «con alguien»…: la IA confirma que la quiere y el cliente la nombró: cuenta como pedirla.
                    TrazaDeTurno.marcar("IA_DESCARTADA:pidio_una_persona");
                    escalar(cliente, MotivoDeEscalada.PIDIO_UNA_PERSONA, esPrimeraVez, textoParaLista(mensaje),
                            PoliticaDeRespuestaWhatsapp.saludoEscalado(esPrimeraVez));
                } else if (PreguntasDelNegocio.soloLeFaltaSaberDeLaFactura(mensaje.texto())) {
                    // R78: «si compro 12 piezas, ¿dan factura?»: no se factura; eso ya es la respuesta y nadie más la tiene que ver.
                    TrazaDeTurno.marcar("IA_DESCARTADA:no_facturamos");
                    envio.enviarTexto(cliente.id(), OrigenMensaje.BOT,
                            (esPrimeraVez ? "¡Hola! " + PoliticaDeRespuestaWhatsapp.presentacion() + " " : "") + PreguntasDelNegocio.noFacturamos());
                } else {
                    // Hallazgo #3: una pregunta que la IA no sabe («¿cuánto cuesta el envío?») ya NO aparta al bot.
                    avisarQueLoRevisaUnaPersona(cliente, esPrimeraVez, textoParaLista(mensaje), cruda);
                }
                return;
            }
            escalar(cliente, escalar.motivo(), esPrimeraVez, textoParaLista(mensaje), escalar.texto());
        } else if (respuesta instanceof RespuestaDelBot.Contestar contestar) {
            fallosSeguidos.remove(cliente.id());
            // R2 y R5: aquí se vuelve a validar la ventana con la hora de AHORA, por si el bot tardó.
            String textoBot = contestar.texto();
            if (pedidos != null) {
                // R34: con la venta en curso vacía la IA no puede pedir datos de entrega ni de contacto.
                Optional<RespuestaDePedido> enLugarDeLaIa = candadoDeDatosSinArticulos(cliente, mensaje, textoBot);
                if (enLugarDeLaIa.isPresent()) {
                    TrazaDeTurno.marcar("IA_DESCARTADA:candado_datos_sin_articulos");
                    enviarRespuestaDePedido(cliente, enLugarDeLaIa.get());
                    return;
                }
                // F13 (2026-12-10): la IA no escribe listas de artículos (mezclaba nombres con códigos de otros): si lo hizo sin usar la marca, el
                // sistema busca los códigos que escribió y manda su lista con los datos reales.
                try {
                    if (cruda != null && !cruda.contains("##")) {
                        Optional<RespuestaDePedido> listaReal = pedidos.listaDelSistemaEnLugarDeLaDeLaIa(cliente.id(), textoBot);
                        if (listaReal.isPresent()) {
                            TrazaDeTurno.marcar("IA_DESCARTADA:lista_escrita_por_la_ia");
                            enviarListaConCampana(cliente, mensaje, esPrimeraVez, listaReal.get(), false);
                            return;
                        }
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: falló el guardián de listas ({}); sigue el resto de filtros", cliente.id(), e.toString());
                }
                // Guardián: la IA no afirma que agregó algo ni habla de meta/campaña: eso lo dice solo el sistema.
                try {
                    if (GuardianDeRespuestaIa.afirmaUnaAccionSobreElCarrito(textoBot)) {
                        log.info("WhatsApp cliente {}: guardian=AFIRMA_ACCION la IA dijo que agregó algo; contesta el sistema con su carrito real", cliente.id());
                        TrazaDeTurno.marcar("IA_DESCARTADA:guardian_afirma_accion");
                        Optional<RespuestaDePedido> real = pedidos.preguntarSiQuiereAlgoMas(cliente.id());
                        enviarRespuestaDePedido(cliente, real.orElseGet(() -> new RespuestaDePedido(
                                "Todavía no agregué nada 😊 Dime el código de barras o el nombre del artículo que quieres y te confirmo cuál es.", false)));
                        return;
                    }
                    String sinMeta = GuardianDeRespuestaIa.sinAfirmacionesDeMeta(textoBot);
                    if (sinMeta != null && !sinMeta.equals(textoBot)) {
                        log.info("WhatsApp cliente {}: guardian=META_DE_LA_IA se quitó lo que la IA dijo de meta/campaña", cliente.id());
                        textoBot = sinMeta.isBlank() ? TEXTO_PEDIR_QUE_LO_REPITA : sinMeta;
                        TrazaDeTurno.marcar("IA_RETOCADA:sin_meta_ni_campana");
                    }
                    // R76: «te aparto 12 piezas de cualquier artículo»: no de todos hay 12. Primero se pregunta de cuál y el sistema revisa si alcanza.
                    // R77: tampoco «puedes llevar 12 piezas» cuando pidió 12 y todavía no se revisan.
                    String sinPrometerPiezas = GuardianDeRespuestaIa.sinPiezasDeCualquierArticulo(textoBot, pedidos.piezasPorRevisar(cliente.id()));
                    if (!java.util.Objects.equals(sinPrometerPiezas, textoBot)) {
                        log.info("WhatsApp cliente {}: guardian=PIEZAS_DE_CUALQUIERA la IA ofreció piezas sin saber de cuál artículo; se le pregunta", cliente.id());
                        textoBot = sinPrometerPiezas;
                        TrazaDeTurno.marcar("IA_RETOCADA:sin_piezas_de_cualquier_articulo");
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: falló el guardián de la IA ({}); sigue el resto de filtros", cliente.id(), e.toString());
                }
                try {
                    // E10 t8-t9 (2026-12-08): con un «¿Es este?» de N piezas esperando, la IA no ofrece otra cantidad («¿te aparto 5?»):
                    // el «sí» siguiente agrega N (lo resuelve el sistema). Se quita su oferta y se recuerda la cantidad pendiente.
                    String antesDeCantidad = textoBot;
                    textoBot = pedidos.sinCantidadesOfrecidasPorLaIa(cliente.id(), textoBot);
                    if (!java.util.Objects.equals(antesDeCantidad, textoBot)) {
                        TrazaDeTurno.marcar("IA_RETOCADA:sin_cantidad_ofrecida_por_la_ia");
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: no se pudo revisar si la IA ofrecía otra cantidad ({})", cliente.id(), e.toString());
                }
                try {
                    String antesDeAnotar = textoBot;
                    textoBot = pedidos.sinAnotacionesFalsasDeLaIa(cliente.id(), textoBot);
                    if (!java.util.Objects.equals(antesDeAnotar, textoBot)) {
                        TrazaDeTurno.marcar("IA_RETOCADA:sin_anotacion_falsa");
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: no se pudo revisar si la IA decía que anotó un dato ({})", cliente.id(), e.toString());
                }
                try {
                    // R35: la IA no vuelve a pedir nombre, apellidos ni quién recibe: esas preguntas se quitan.
                    String antesDeIdentidad = textoBot;
                    textoBot = pedidos.sinPreguntasDeIdentidad(cliente.id(), textoBot);
                    textoBot = pedidos.sinPreguntasDeDatos(cliente.id(), textoBot);
                    if (ContextoDeCampana.esSaludoPuro(mensaje.texto())) {
                        // E05: a un saludo puro la IA nunca le pregunta nombre, apellidos ni datos (si hubiera captura vigente ya contestó el
                        // sistema arriba retomando la pregunta); si solo quedaba esa pregunta, se contesta con un saludo normal.
                        String sinNada = PreguntasDeDatos.sinPreguntasDeDatos(PreguntasDeIdentidad.sinPreguntasDeIdentidad(textoBot));
                        if (!java.util.Objects.equals(sinNada, textoBot == null ? null : textoBot.trim())) {
                            textoBot = sinNada == null || sinNada.isBlank() ? TEXTO_SALUDO_SIN_PREGUNTAS : sinNada;
                        }
                    }
                    if (!java.util.Objects.equals(antesDeIdentidad, textoBot)) {
                        TrazaDeTurno.marcar("IA_RETOCADA:sin_preguntas_de_identidad_o_datos");
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: no se pudo revisar si la IA repetía la identidad ({})", cliente.id(), e.toString());
                }
                try {
                    // El resumen del carrito siempre lo pone el sistema (piezas, precio de venta, descuento y total reales).
                    String antesDelCarrito = textoBot;
                    textoBot = pedidos.reemplazarCarritoDeLaIa(cliente.id(), textoBot);
                    if (!java.util.Objects.equals(antesDelCarrito, textoBot)) {
                        TrazaDeTurno.marcar("IA_RETOCADA:carrito_puesto_por_el_sistema");
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: no se pudo revisar el resumen del carrito de la IA ({})", cliente.id(), e.toString());
                }
                try {
                    // QA 2026-12-10: la IA copió tal cual la nota interna del historial y el cliente la recibió. Esa nota nunca sale: se quita
                    // y, si era todo lo que decía, se le pide que lo repita.
                    if (textoBot != null && textoBot.contains(NOTA_INTERNA_DE_LISTA.substring(0, 22))) {
                        String sinNota = textoBot.replaceAll("(?is)\\(\\s*el sistema le mostr[^)]*\\)", "").trim();
                        textoBot = sinNota.isBlank() ? TEXTO_PEDIR_QUE_LO_REPITA : sinNota;
                        TrazaDeTurno.marcar("IA_RETOCADA:sin_nota_interna");
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: no se pudo quitar la nota interna de la respuesta de la IA ({})", cliente.id(), e.toString());
                }
                try {
                    String antesDelCatalogo = textoBot;
                    String sinLoQueNoSeOfrece = pedidos.quitarLoQueNoSeOfrece(textoBot);
                    textoBot = sinLoQueNoSeOfrece == null || sinLoQueNoSeOfrece.isBlank() ? TEXTO_PEDIR_QUE_LO_REPITA
                            : pedidos.unificarPrecios(cliente.id(),
                                    LecturaDeCompra.limitarArticulos(sinLoQueNoSeOfrece, MAX_ARTICULOS_POR_RESPUESTA, java.util.concurrent.ThreadLocalRandom.current()));
                    if (!java.util.Objects.equals(antesDelCatalogo, textoBot)) {
                        TrazaDeTurno.marcar("IA_RETOCADA:catalogo_precios_o_lista_recortada");
                    }
                } catch (RuntimeException e) {
                    log.warn("WhatsApp cliente {}: no se pudo revisar lo que ofrece el bot ({}); se manda tal cual", cliente.id(), e.toString());
                }
            }
            String anuncio = anuncioDeCampana(cliente, mensaje, esPrimeraVez, contestar.texto(), cruda != null && cruda.contains(MARCA_SALUDO));
            if (!anuncio.isEmpty()) {
                TrazaDeTurno.marcar("SISTEMA_ANEXO:campana");
            }
            envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, textoBot + anuncio);
            enviarFotos(cliente, InterpreteDeMarcas.leerFotos(cruda), textoBot);
        }
    }

    /**
     * R25: cuando toca anunciar la campaña (primer mensaje, o saludo sin haberla mencionado en la ventana) la línea la pone el SISTEMA,
     * no la IA: el modelo a veces ignoraba la instrucción y el cliente nunca se enteraba. Solo dice nombre y fechas (nada inventado);
     * si la respuesta del bot ya habla de la campaña, no se repite. Vacío si no toca o si no se pudo consultar.
     */
    /** Línea de campaña que acompaña a la lista del sistema (##LISTAR##) en este turno; solo vive durante atenderMarcasDePedido. */
    private static final ThreadLocal<String> ANUNCIO_PARA_LA_LISTA = new ThreadLocal<>();

    /** Manda una lista del sistema con la línea de la campaña si toca (primer mensaje o saludo). */
    private void enviarListaConCampana(ClienteWhatsapp cliente, MensajeEntrante mensaje, boolean esPrimeraVez, RespuestaDePedido lista, boolean saludoMarcado) {
        String anuncioLista = anuncioDeCampana(cliente, mensaje, esPrimeraVez, "", saludoMarcado);
        ANUNCIO_PARA_LA_LISTA.set(anuncioLista.isEmpty() ? null : anuncioLista);
        try {
            enviarRespuestaDePedido(cliente, lista);
        } finally {
            ANUNCIO_PARA_LA_LISTA.remove();
        }
    }

    /**
     * R67 a R70, R72 y R73: las preguntas del negocio que el sistema contesta siempre igual. No toca lo que esté esperando (lista, resumen, carrito). Devuelve
     * false si no es una de esas o si falta el dato (sin horario configurado, sin campaña vigente, bot que no toma pedidos): entonces sigue la IA.
     */
    private boolean contestarPreguntaDelNegocio(ClienteWhatsapp cliente, MensajeEntrante mensaje, boolean esPrimeraVez, String clave) {
        Optional<PreguntasDelNegocio.Tema> tema = PreguntasDelNegocio.leer(mensaje.texto());
        String texto;
        try {
            texto = tema.isPresent() ? respuestaDelNegocio(tema.get(), mensaje.texto()) : explicacionDeLaCampana(cliente, mensaje);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la respuesta fija del negocio ({}); sigue la IA", cliente.id(), e.toString());
            return false;
        }
        boolean loVeUnaPersona = tema.isPresent() && tema.get().loVeUnaPersona();
        if (tema.isPresent() && tema.get() == PreguntasDelNegocio.Tema.COSTO_DE_ENTREGA && !seLlevaA(PreguntasDelNegocio.lugarDeLaEntrega(mensaje.texto()))) {
            return false;   // «¿cuánto cobran por llevarlo a Toluca?»: ahí no se entrega (o no se sabe qué lugar es); eso lo dice la IA con las zonas
        }
        if (texto == null && !loVeUnaPersona) {
            return false;
        }
        abuso.registrarEntendido(clave);
        fallosSeguidos.remove(cliente.id());
        TrazaDeTurno.marcar("SISTEMA:" + tema.map(t -> t.name().toLowerCase(java.util.Locale.ROOT)).orElse("explica_la_campana"));
        if (loVeUnaPersona) {
            mandarElAvisoDeQueLoRevisaUnaPersona(cliente, esPrimeraVez, textoParaLista(mensaje));
            return true;
        }
        String completo = (esPrimeraVez ? "¡Hola! " + PoliticaDeRespuestaWhatsapp.presentacion() + " " : "") + texto;
        String anuncio = anuncioDeCampana(cliente, mensaje, esPrimeraVez, completo, false);
        if (!anuncio.isEmpty()) {
            TrazaDeTurno.marcar("SISTEMA_ANEXO:campana");
        }
        envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, completo + anuncio);
        return true;
    }

    /** R73: sin lugar, o con uno que sí es de las zonas de entrega. */
    private boolean seLlevaA(Optional<String> lugar) {
        return lugar.isEmpty() || (pedidos != null && pedidos.esZonaDeEntrega(lugar.get()));
    }

    /** null si falta el dato, o si lo ve una persona (R69 garantía y cambios, R73 descuento y costo de la entrega, R78 usar su QR: siempre sale el mismo aviso y a una persona le llega). */
    private String respuestaDelNegocio(PreguntasDelNegocio.Tema tema, String loQueDijo) {
        boolean conPedidos = pedidos != null && tomaPedidos;
        return switch (tema) {
            case ABIERTO_AHORA -> consultarHorario().map(h -> PreguntasDelNegocio.siEstaAbierto(h, reloj.instant())).orElse(null);
            case ABIERTO_UN_DIA -> consultarHorario().flatMap(h -> PreguntaPorUnDia.respuesta(loQueDijo, h, reloj.instant())).orElse(null);
            case CUANTO_SE_GUARDA_EL_APARTADO -> conPedidos ? PreguntasDelNegocio.cuantoSeGuardaElApartado() : null;
            case CUANTO_SE_ABONA -> conPedidos ? PreguntasDelNegocio.cuantoSeAbona() : null;
            case CADA_CUANDO_SE_ABONA -> conPedidos ? PreguntasDelNegocio.cadaCuandoSeAbona() : null;
            case FACTURA -> PreguntasDelNegocio.noFacturamos();
            case GARANTIA_O_CAMBIOS, DESCUENTO, COSTO_DE_ENTREGA, USAR_EL_QR -> null;
        };
    }

    /** R70: pidió que le expliquen la campaña de hoy, o dijo que sí a «¿Quieres que te la explique?»; null si no. */
    private String explicacionDeLaCampana(ClienteWhatsapp cliente, MensajeEntrante mensaje) {
        Optional<InfoDeCampana> info = campana == null ? Optional.empty() : campana.vigente();
        return info.isPresent() && (PreguntasDelNegocio.pideExplicarLaCampana(mensaje.texto(), info.get().nombre())
                || PreguntasDelNegocio.aceptaQueSeLaExpliquen(mensaje.texto(), ultimoTextoDelBot(cliente.id())))
                ? ContextoDeCampana.explicacionParaCliente(info.get(), tomaPedidos) : null;
    }

    /** La IA la escribe cuando el cliente saluda (aunque lo escriba mal); el sistema la quita y con ella anuncia la campaña. */
    static final String MARCA_SALUDO = "##SALUDO##";
    /** E05: saludo normal cuando la IA solo había preguntado un dato de identidad o del pedido. */
    static final String TEXTO_SALUDO_SIN_PREGUNTAS = "¡Hola! 😊 ¿En qué te puedo ayudar?";

    private String anuncioDeCampana(ClienteWhatsapp cliente, MensajeEntrante mensaje, boolean esPrimeraVez, String respuesta, boolean saludoMarcado) {
        if (campana == null) {
            return "";
        }
        try {
            Optional<InfoDeCampana> info = campana.vigente();
            if (info.isEmpty()) {
                return "";
            }
            // F1: la IA decide cuándo es un saludo (##SALUDO##); la lista de palabras queda solo como respaldo si la IA no la escribió.
            boolean toca = esPrimeraVez || ((saludoMarcado || ContextoDeCampana.esSaludo(mensaje.texto()))
                    && noSeLeHaMencionadoLaCampana(cliente.id(), info.get().nombre(), reloj.instant()));
            String yaDicho = respuesta == null ? "" : respuesta.toLowerCase();
            String nombre = info.get().nombre() == null ? "" : info.get().nombre().trim().toLowerCase();
            if (!toca || yaDicho.contains("campaña") || (!nombre.isEmpty() && yaDicho.contains(nombre))) {
                return "";
            }
            // Si la respuesta ya deja una pregunta abierta sobre lo que busca («¿Estás buscando X?», «no entendí»), no se le encima la oferta de
            // la campaña: el siguiente «sí» del cliente contestaría la campaña y no esa pregunta.
            if (yaDicho.contains("estás buscando") || yaDicho.contains("no entendí") || yaDicho.contains("de otra forma")) {
                return "";
            }
            java.time.format.DateTimeFormatter dd = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
            return "\n\n🎁 Por cierto, tenemos la campaña «" + info.get().nombre().trim() + "» (del " + info.get().inicio().format(dd)
                    + " al " + info.get().fin().format(dd) + ") con juguetes a precio especial. ¿Quieres que te la explique?";
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo armar el anuncio de la campaña ({})", cliente.id(), e.toString());
            return "";
        }
    }

    /** Cuántas veces SEGUIDAS puede tropezar el bot con un cliente antes de pasarlo a una persona. */
    static final int MAX_FALLOS_SEGUIDOS = 2;
    /** La respuesta de la IA trae alguna marca que no sea ##FAREWELL## ni ##SALUDO## (pedido, carrito, buscar…): ahí no se sustituye nada. */
    private static boolean traeOtraMarca(String cruda) {
        return cruda != null && cruda.replace("##FAREWELL##", "").replace("##SALUDO##", "").matches("(?s).*##[A-Z]+.*");
    }

    static final String TEXTO_PEDIR_QUE_LO_REPITA = "Perdón, no te entendí bien 🙈 ¿Me lo puedes decir de otra forma? 💖";
    private final java.util.concurrent.ConcurrentHashMap<Long, Integer> fallosSeguidos = new java.util.concurrent.ConcurrentHashMap<>();

    /** Cuenta un tropiezo más; true si ya fue el segundo seguido (ahí sí se pasa a una persona). */
    private boolean yaFalloSeguido(long clienteId, String cruda) {
        int n = fallosSeguidos.merge(clienteId, 1, Integer::sum);
        log.warn("WhatsApp cliente {}: la respuesta del bot no se pudo usar (tropiezo {} de {}); respuesta cruda del modelo: {}",
                clienteId, n, MAX_FALLOS_SEGUIDOS, recortarParaLog(cruda));
        return n >= MAX_FALLOS_SEGUIDOS;
    }

    /** R27: máximo de fotos por respuesta (el cliente no recibe una avalancha y Meta cobra cada mensaje). */
    static final int MAX_FOTOS_POR_RESPUESTA = 3;

    /**
     * Manda la foto de cada artículo que el modelo pidió (con nombre, precio y código de barras de la base). Se valida cada uno contra la base:
     * un artículo que no existe, que no se ofrece o sin imagen simplemente no se manda. Nada de esto debe tirar la respuesta de texto.
     */
    private void enviarFotos(ClienteWhatsapp cliente, List<Integer> refs, String textoQueSalio) {
        int mandadas = enviarFotos(cliente, refs);
        // Si el bot prometió una foto («te la mando 📸») y no salió ninguna (no hay foto, el enlace falló…), se le avisa en vez de dejarlo esperando.
        // R61: preguntar u ofrecer («¿te mando la foto?») no es prometer.
        if (mandadas == 0 && PromesaDeFoto.esPromesa(textoQueSalio)) {
            log.warn("WhatsApp cliente {}: el bot prometió foto pero no salió ninguna (refs={})", cliente.id(), refs);
            envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, TEXTO_NO_SE_PUDO_LA_FOTO);
        }
    }

    private static final String TEXTO_NO_SE_PUDO_LA_FOTO =
            "De momento no pude mandarte la foto 😕 Dime el nombre o el código de barras y te doy sus datos, o dime si prefieres que te atienda una persona 💖";

    private int enviarFotos(ClienteWhatsapp cliente, List<Integer> refs) {
        if (fotos == null || refs.isEmpty()) {
            return 0;
        }
        int enviadas = 0;
        for (Integer ref : refs) {
            if (enviadas >= MAX_FOTOS_POR_RESPUESTA) {
                break;
            }
            try {
                Optional<FotoDeArticulo> foto = fotos.foto(ref);
                if (foto.isEmpty()) {
                    log.info("WhatsApp cliente {}: no hay foto que mandar del artículo {}", cliente.id(), ref);
                    continue;
                }
                FotoDeArticulo laFoto = foto.get();
                if (pedidos != null) {
                    // el precio de la foto es el mismo que ve en el carrito: con campaña tachada si ya cumplió la meta
                    Double deCampana = pedidos.precioDeCampanaVisible(cliente.id(), ref);
                    if (deCampana != null) {
                        laFoto = laFoto.conPrecioDeCampana(deCampana);
                    }
                }
                MensajeWhatsapp m = envio.enviarImagen(cliente.id(), OrigenMensaje.BOT, laFoto.urlImagen(), laFoto.pie());
                if (m != null && m.estado() != null && m.estado().salioAlCliente()) {
                    enviadas++;
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: no se pudo mandar la foto del artículo {} ({})", cliente.id(), ref, e.toString());
            }
        }
        return enviadas;
    }

    /** Si en estas horas no se le ha mencionado la campaña, se le vuelve a anunciar (visita nueva). */
    static final Duration HORAS_PARA_VISITA_NUEVA = Duration.ofHours(6);

    /**
     * R25: el contexto de la campaña vigente, o null si no hay campaña. Se manda siempre (con o sin pedidos); lo que cambia es si toca
     * ANUNCIARLA: en el primer mensaje, o cuando el cliente vuelve después de varias horas sin escribir.
     */
    private String contextoDeCampana(ClienteWhatsapp cliente, MensajeEntrante mensaje, boolean esPrimeraVez) {
        if (campana == null) {
            return null;
        }
        try {
            Optional<InfoDeCampana> info = campana.vigente();
            if (info.isEmpty()) {
                return ContextoDeCampana.SIN_CAMPANA;
            }
            // Se anuncia en el primer mensaje, o cuando el cliente SALUDA y en la ventana el bot todavía no le ha hablado de la campaña.
            // Con una pregunta cualquiera no se anuncia (decisión del dueño 2026-11-29): solo si la pide o pregunta por ella.
            boolean anunciar = esPrimeraVez || (ContextoDeCampana.esSaludo(mensaje.texto())
                    && noSeLeHaMencionadoLaCampana(cliente.id(), info.get().nombre(), reloj.instant()));
            // Fase D: la IA ya no recibe el avance del cliente (sensible; además cada consulta gastaba el límite de intentos de la campaña).
            return ContextoDeCampana.bloque(info.get(), Optional.empty(), tomaPedidos, anunciar);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo consultar la campaña ({})", cliente.id(), e.toString());
            return ContextoDeCampana.NO_SE_PUDO_CONSULTAR;
        }
    }

    /**
     * ¿Ya se le habló de la campaña dentro de la ventana ({@code ventanaDeCampana}: 6 h, o 2 min en QA)? Se busca en lo que el bot le MANDÓ (con el nombre de la
     * campaña o la palabra «campaña»). Si no, toca anunciarla: así se ofrece al saludar aunque haya escrito hace unos minutos sobre otra cosa
     * (antes se medía el tiempo desde su mensaje anterior y un cliente que ya había escrito esa tarde nunca se enteraba).
     */
    private boolean noSeLeHaMencionadoLaCampana(long clienteId, String nombreCampana, Instant ahora) {
        String nombre = nombreCampana == null ? "" : nombreCampana.trim().toLowerCase();
        List<MensajeWhatsapp> recientes = mensajes.ultimos(clienteId, 30);
        for (int i = recientes.size() - 1; i >= 0; i--) {
            MensajeWhatsapp m = recientes.get(i);
            if (m.direccion() != DireccionMensaje.SALIENTE || m.contenido() == null || m.enviadoEn() == null) {
                continue;
            }
            if (Duration.between(m.enviadoEn(), ahora).compareTo(ventanaDeCampana) > 0) {
                break;   // más viejo que la ventana: lo anterior ya no cuenta
            }
            String texto = m.contenido().toLowerCase();
            if ((!nombre.isEmpty() && texto.contains(nombre)) || texto.contains("campaña")) {
                return false;
            }
        }
        return true;
    }

    /** Lo que el bot (o una persona) le escribió al cliente en los últimos mensajes y sí le llegó: ahí están los artículos que vio. */
    private List<String> textosQueVioElCliente(long clienteId) {
        List<String> delBot = new ArrayList<>();
        for (MensajeWhatsapp m : mensajes.ultimos(clienteId, MAX_HISTORIAL + 1)) {
            if (m.direccion() == DireccionMensaje.SALIENTE && m.contenido() != null && m.estado() != null && m.estado().salioAlCliente()) {
                delBot.add(m.contenido());
            }
        }
        return delBot;
    }

    /**
     * R34-2: pidió por NOMBRE un artículo que ya se le mostró («quiero 1 bolsa tote bag de favor»): el sistema saca su código de barras de lo
     * que vio y sigue por el mismo camino que si hubiera escrito el código (cantidad, varias opciones, «¿algo más?»). {@code ademas}: textos
     * extra donde buscar (la respuesta que acaba de redactar la IA, en el candado).
     */
    private static final int JUGUETES_POR_PAGINA = 10;
    /** Tope de artículos que el bot muestra por respuesta, elegidos al azar para que no salgan siempre los mismos (pedido del dueño). */
    static final int MAX_ARTICULOS_POR_RESPUESTA = 10;
    /** Próxima página de la lista de campaña que se le va a mostrar a cada cliente. */
    private final java.util.concurrent.ConcurrentHashMap<Long, Integer> paginaDeCampana = new java.util.concurrent.ConcurrentHashMap<>();

    private Optional<String> listaDeCampana(ClienteWhatsapp cliente, String texto) {
        try {
            Optional<InfoDeCampana> info = campana.vigente();
            if (info.isEmpty()) {
                return Optional.empty();
            }
            // Solo se enseña el precio de campaña si la meta ya se calculó con su carrito (aceptó «es todo») y la cumplió; antes, precio de venta.
            boolean cumplio = pedidos != null && pedidos.cumplioLaMetaConSuCarrito(cliente.id());
            int pagina = ContextoDeCampana.pideVerMas(texto) ? paginaDeCampana.getOrDefault(cliente.id(), 0) : 0;
            String lista = ContextoDeCampana.listaParaCliente(info.get(), cumplio, pagina, JUGUETES_POR_PAGINA);
            boolean hayMas = (pagina + 1) * JUGUETES_POR_PAGINA < info.get().juguetes().size();
            if (hayMas) {
                paginaDeCampana.put(cliente.id(), pagina + 1);
            } else {
                paginaDeCampana.remove(cliente.id());
            }
            return Optional.of(lista);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo armar la lista de la campaña ({}); sigue la IA", cliente.id(), e.toString());
            return Optional.empty();
        }
    }

    private Optional<RespuestaDePedido> alNombrarUnArticuloMostrado(ClienteWhatsapp cliente, MensajeEntrante mensaje, List<String> ademas) {
        try {
            // Ronda 2 (R2-B, QA 2026-12-10): «quiero ese carro» y la última lista que vio se le presentó COMO carros (él la pidió así justo
            // antes, o lo dice el texto de arriba de la lista): son todos los de esa lista, en su orden, aunque el nombre de alguno no diga
            // «carro». Va ANTES de buscar por el nombre: así ya no gana el único cuyo nombre sí lo dice (LANCHA CARROS directo, sin siguiente).
            // Solo con lo que el cliente sí vio (no con la respuesta que la IA acaba de redactar y no salió: {@code ademas}).
            if (ademas.isEmpty()) {
                // QA 2026-12-10: las piezas que dijo («quiero 1 carro de niño») se guardan aquí también: este camino no pasa por la búsqueda por
                // nombre, y sin ellas un «el 3» después de sus «no» volvía a preguntar «¿Cuántas piezas quieres?».
                pedidos.recordarPiezasQueDijo(cliente.id(), mensaje.texto());
            }
            if (ademas.isEmpty()) {
                Optional<RespuestaDePedido> deLaLista = alSenalarLaUltimaLista(cliente, mensaje);
                if (deLaLista.isPresent()) {
                    return deLaLista;
                }
            }
            List<String> vistos = new ArrayList<>(textosQueVioElCliente(cliente.id()));
            vistos.addAll(ademas);
            String codigo = LecturaDeCompra.codigoDeLoMostrado(mensaje.texto(), vistos);
            if (codigo == null) {
                // Ronda QA 2026-12-09 (pedido del dueño, D): «quiero ese carro» y en lo último que vio hay 2 o 3 carros: el sistema no escoge uno;
                // se los propone de uno en uno («¿Es este?»; con su «no», el siguiente).
                List<String> varios = LecturaDeCompra.codigosQueNombra(mensaje.texto(), vistos);
                if (varios.size() >= 2 && varios.size() <= 3) {
                    Optional<RespuestaDePedido> unoPorUno = pedidos.ofrecerUnoPorUno(cliente.id(), mensaje.texto(), varios);
                    if (unoPorUno.isPresent()) {
                        TrazaDeTurno.marcar("SISTEMA:uno_por_uno");
                        return unoPorUno;
                    }
                }
                log.info("WhatsApp cliente {}: pidió un artículo por nombre pero no coincide (o coincide con varios) con lo que se le mostró: {}",
                        cliente.id(), LecturaDeCompra.articulosMostrados(vistos).stream().map(LecturaDeCompra.Mostrado::nombre).distinct().limit(20).toList());
                return Optional.empty();
            }
            Optional<RespuestaDePedido> r = pedidos.alRecibirCodigoDeBarras(cliente.id(), mensaje.texto() + " " + codigo);
            if (r.isEmpty()) {
                log.info("WhatsApp cliente {}: el artículo que nombró tiene el código {} pero ya no está en el catálogo", cliente.id(), codigo);
            }
            return r;
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la lectura del artículo por nombre ({}); sigue la IA", cliente.id(), e.toString());
            return Optional.empty();
        }
    }

    /** R2-B (ajuste 3): el texto de la última lista NUMERADA que el sistema le mandó («Dime el número del que te guste») y le llegó; null si no hay. */
    private String ultimaListaNumeradaDelSistema(long clienteId) {
        List<MensajeWhatsapp> recientes = mensajes.ultimos(clienteId, MAX_HISTORIAL + 1);
        for (int i = recientes.size() - 1; i >= 0; i--) {
            MensajeWhatsapp m = recientes.get(i);
            if (m.direccion() == DireccionMensaje.SALIENTE && m.contenido() != null && m.estado() != null && m.estado().salioAlCliente()
                    && m.contenido().contains("Dime el número del que te guste")) {
                return m.contenido();
            }
        }
        return null;
    }

    /** R2-B: el texto del bot con la última lista de artículos que vio el cliente (y le llegó) y lo que él escribió justo antes de esa lista. */
    private record UltimaLista(String texto, String pedidoAntes) {
    }

    /** R2-B: ver {@link UltimaLista}. null si en lo reciente no vio ninguna lista. */
    private UltimaLista ultimaListaQueVio(long clienteId) {
        List<MensajeWhatsapp> recientes = mensajes.ultimos(clienteId, MAX_HISTORIAL + 1);
        for (int i = recientes.size() - 1; i >= 0; i--) {
            MensajeWhatsapp m = recientes.get(i);
            if (m.direccion() != DireccionMensaje.SALIENTE || m.contenido() == null || m.estado() == null || !m.estado().salioAlCliente()
                    || LecturaDeCompra.articulosDeLaLista(m.contenido()).isEmpty()) {
                continue;
            }
            String antes = null;
            for (int j = i - 1; j >= 0 && antes == null; j--) {
                MensajeWhatsapp p = recientes.get(j);
                if (p.direccion() == DireccionMensaje.ENTRANTE) {
                    antes = p.contenido() == null ? "" : p.contenido();
                }
            }
            return new UltimaLista(m.contenido(), antes);
        }
        return null;
    }

    /**
     * R2-B: «quiero ese carro» con la última lista a la vista presentada como carros: el sistema se los propone ({@code ofrecerDeLaLista}: 1 →
     * «¿Es este?»; 2 o 3 → de uno en uno, en el orden en que los vio). Vacío si no aplica: sigue lo de siempre.
     */
    private Optional<RespuestaDePedido> alSenalarLaUltimaLista(ClienteWhatsapp cliente, MensajeEntrante mensaje) {
        try {
            if (!LecturaDeCompra.senalaAlgoQueVio(mensaje.texto())) {
                return Optional.empty();   // sin «ese/esa/esos…» no señala ninguna lista: ni se lee el historial
            }
            UltimaLista ultima = ultimaListaQueVio(cliente.id());
            if (ultima == null) {
                return Optional.empty();
            }
            List<LecturaDeCompra.EnLaLista> senalados = LecturaDeCompra.listaQueSenala(mensaje.texto(), ultima.texto(), ultima.pedidoAntes());
            if (senalados.isEmpty()) {
                return Optional.empty();
            }
            Optional<RespuestaDePedido> r = pedidos.ofrecerDeLaLista(cliente.id(), mensaje.texto(), senalados);
            if (r.isPresent()) {
                TrazaDeTurno.marcar("SISTEMA:uno_por_uno_lista");
                log.info("WhatsApp cliente {}: «{}» señala la última lista que vio ({} artículos: {})", cliente.id(), recortarParaLog(mensaje.texto()),
                        senalados.size(), senalados.stream().map(LecturaDeCompra.EnLaLista::nombre).limit(5).toList());
            }
            return r;
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la lectura de la última lista ({}); sigue lo de siempre", cliente.id(), e.toString());
            return Optional.empty();
        }
    }

    /**
     * R34, candado de respaldo: la IA quiere pedir datos del pedido (quién recibe, lugar, nombre, correo…) y la venta en curso está VACÍA (sin
     * artículos guardados ni resumen esperando). Esa respuesta NO sale. Si el cliente dijo que quiere algo y se puede saber cuál (lo que ya se
     * le mostró, o el ÚNICO artículo que la IA nombró en esa respuesta), el sistema lo agrega por el camino normal; si no, se le pide el
     * artículo. Vacío = la respuesta de la IA puede salir.
     */
    private Optional<RespuestaDePedido> candadoDeDatosSinArticulos(ClienteWhatsapp cliente, MensajeEntrante mensaje, String respuestaIa) {
        try {
            if (!LecturaDeCompra.pideDatosDelPedido(respuestaIa) || pedidos.puedePedirDatos(cliente.id())) {
                return Optional.empty();
            }
            log.warn("WhatsApp cliente {}: la IA pidió datos del pedido con la venta en curso vacía; se descarta su respuesta: {}", cliente.id(),
                    recortarParaLog(respuestaIa));
            if (LecturaDeCompra.quiereComprar(mensaje.texto())) {
                Optional<RespuestaDePedido> r = alNombrarUnArticuloMostrado(cliente, mensaje, List.of(respuestaIa));
                if (r.isEmpty()) {
                    List<String> nombrados = LecturaDeCompra.articulosMostrados(List.of(respuestaIa)).stream()
                            .map(m -> m.codigo().toUpperCase(java.util.Locale.ROOT)).distinct().toList();
                    if (nombrados.size() == 1) {
                        r = pedidos.alRecibirCodigoDeBarras(cliente.id(), mensaje.texto() + " " + nombrados.get(0));
                    }
                }
                if (r.isPresent()) {
                    return r;
                }
            }
            // Ya lleva artículos pero aún no dijo «es todo»: se le pregunta si quiere algo más (nunca se da por hecho que no quiere más).
            Optional<RespuestaDePedido> algoMas = pedidos.preguntarSiQuiereAlgoMas(cliente.id());
            return Optional.of(algoMas.orElseGet(() -> new RespuestaDePedido(TextosDePedido.primeroElArticulo(), false)));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo revisar si la IA pedía datos antes de tiempo ({})", cliente.id(), e.toString());
            return Optional.of(new RespuestaDePedido(TextosDePedido.primeroElArticulo(), false));
        }
    }

    private Optional<RespuestaDePedido> alDarSuIdentidad(ClienteWhatsapp cliente, MensajeEntrante mensaje) {
        try {
            return pedidos.alDarSuIdentidad(cliente.id(), cliente.telefono(), mensaje.texto());
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la pregunta de identidad ({}); sigue el flujo normal", cliente.id(), e.toString());
            return Optional.empty();
        }
    }

    private Optional<RespuestaDePedido> alDarSusDatos(ClienteWhatsapp cliente, MensajeEntrante mensaje) {
        try {
            return pedidos.alDarSusDatos(cliente.id(), cliente.telefono(), mensaje.texto());
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la pregunta de datos ({}); sigue el flujo normal", cliente.id(), e.toString());
            return Optional.empty();
        }
    }

    private Optional<RespuestaDePedido> alRecibirCodigoDeBarras(ClienteWhatsapp cliente, MensajeEntrante mensaje) {
        try {
            return pedidos.alRecibirCodigoDeBarras(cliente.id(), mensaje.texto());
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la lectura del código de barras ({}); sigue la IA", cliente.id(), e.toString());
            return Optional.empty();
        }
    }

    private Optional<RespuestaDePedido> pedidoAlResponder(ClienteWhatsapp cliente, MensajeEntrante mensaje) {
        try {
            // El «sí» solo vale si lo ÚLTIMO que le dijo el bot fue el resumen (o su «responde solo SÍ»). Si el bot ya le preguntó otra cosa,
            // el resumen que hubiera guardado quedó atrás: se descarta y el «sí» se atiende en el flujo normal.
            if (pedidos.hayResumenEsperando(cliente.id()) && !ultimoMensajeDelBotEsElResumen(cliente.id())) {
                log.info("WhatsApp cliente {}: guardian=RESUMEN_VIEJO el bot ya dijo otra cosa después del resumen; se descarta", cliente.id());
                pedidos.descartar(cliente.id());
            }
            Optional<RespuestaDePedido> r = pedidos.alResponder(cliente.id(), cliente.telefono(), cliente.nombre(),
                    mensaje.texto(), mensaje.enviadoEn());
            if (r.isPresent()) {
                return r;
            }
            // I3: un «sí» al resumen cuando ya no hay resumen (venció o el servidor se reinició) NO se deja al modelo: podría
            // decir que el pedido «quedó hecho». Se contesta con un texto fijo.
            if (Confirmacion.esAfirmativa(mensaje.texto()) && ultimoMensajeDelBotEsElResumen(cliente.id())) {
                return Optional.of(pedidos.resumenVencido());
            }
            return Optional.empty();
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló el manejo del pedido ({}), sigue el bot normal", cliente.id(), e.toString());
            return Optional.empty();
        }
    }

    private boolean ultimoMensajeDelBotEsElResumen(long clienteId) {
        try {
            List<MensajeWhatsapp> recientes = mensajes.ultimos(clienteId, 6);
            for (int i = recientes.size() - 1; i >= 0; i--) {
                MensajeWhatsapp m = recientes.get(i);
                if (m.direccion() == DireccionMensaje.SALIENTE) {
                    return m.estado() != null && m.estado().salioAlCliente() && m.contenido() != null
                            && (m.contenido().contains(TextosDePedido.PREGUNTA_CONFIRMAR)
                            || m.contenido().contains("responde solo *SÍ*") || m.contenido().contains("¿Qué quieres cambiar?"));
                }
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo leer el hilo para revisar el resumen ({})", clienteId, e.toString());
        }
        return false;
    }

    private void descartarBorrador(long clienteId) {
        if (pedidos == null) {
            return;
        }
        try {
            pedidos.descartar(clienteId);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo descartar el resumen del pedido ({})", clienteId, e.toString());
        }
    }

    /** Para diagnosticar marcas rotas: lo que escribió el modelo (no lo que escribió el cliente), recortado y en una línea. */
    private static String recortarParaLog(String cruda) {
        if (cruda == null) {
            return "(vacía)";
        }
        String una = cruda.replaceAll("\\s+", " ").trim();
        return una.length() > 500 ? una.substring(0, 500) + "…" : una;
    }

    private static final java.util.regex.Pattern PEDIDO_CREADO = java.util.regex.Pattern.compile("Tu pedido \\*#(\\d+)\\* quedó apartado");

    /** El último mensaje del bot que dijo «Tu pedido #N quedó apartado» (el pedido ya se hizo); null si no hay en los mensajes recientes. */
    private MensajeWhatsapp ultimoPedidoCreado(long clienteId) {
        try {
            List<MensajeWhatsapp> recientes = mensajes.ultimos(clienteId, 40);
            for (int i = recientes.size() - 1; i >= 0; i--) {
                MensajeWhatsapp m = recientes.get(i);
                if (m.direccion() == DireccionMensaje.SALIENTE && m.contenido() != null && m.estado() != null
                        && m.estado().salioAlCliente() && PEDIDO_CREADO.matcher(m.contenido()).find()) {
                    return m;
                }
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo buscar su último pedido en el hilo ({})", clienteId, e.toString());
        }
        return null;
    }

    private String contextoDePedido(ClienteWhatsapp cliente) {
        try {
            String base = pedidos.contextoParaElModelo(cliente.id(), cliente.telefono());
            MensajeWhatsapp hecho = ultimoPedidoCreado(cliente.id());
            if (hecho != null) {
                java.util.regex.Matcher n = PEDIDO_CREADO.matcher(hecho.contenido());
                String numero = n.find() ? "#" + n.group(1) : "";
                base = (base == null ? "" : base) + "- PEDIDO ANTERIOR: este cliente YA hizo su pedido " + numero + " y ya quedó cerrado; "
                        + "su ticket con el número de pedido y el detalle se mandó a su correo. NO lo menciones, NO repitas sus artículos ni su total. "
                        + "Si pregunta si ya compró: dile que sí y que revise su correo, ahí viene el número de pedido y el detalle. "
                        + "Si quiere cambiar o revisar algo de ese pedido: ofrécele pasarlo con un administrador (una persona). "
                        + "Si quiere algo más, es un pedido NUEVO desde cero: pregúntale qué artículo quiere; el carrito empieza vacío.\n";
            }
            return base;
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo armar el contexto del pedido ({})", cliente.id(), e.toString());
            return null;
        }
    }

    /**
     * R16. Si el modelo dejó una marca de pedido o de cancelación, el sistema la atiende y el texto del modelo NO se
     * manda (el resumen y los precios los arma el sistema). Devuelve true si ya contestó. O2: {@code textoDelCliente} es lo que escribió el
     * cliente: la cantidad que la IA puso en ##ARTICULO## se revisa contra él (un precio no es la cantidad).
     */
    private boolean atenderMarcasDePedido(ClienteWhatsapp cliente, String cruda, String textoDelCliente) {
        if (cruda != null && (cruda.contains("##HUMANO##") || cruda.contains("##ESCALAR##"))) {
            // M5: si el modelo pide una persona, gana la persona: el pedido que haya escrito junto se descarta.
            return false;
        }
        boolean pidePedido = InterpreteDeMarcas.contieneMarcaDePedido(cruda);
        boolean pideCancelar = InterpreteDeMarcas.contieneMarcaDeCancelacion(cruda);
        boolean confirmaArticulo = InterpreteDeMarcas.contieneMarcaDeArticulo(cruda);
        boolean pideVaciar = InterpreteDeMarcas.contieneMarcaDeVaciar(cruda);
        boolean pideQuitar = InterpreteDeMarcas.contieneMarcaDeQuitar(cruda);
        boolean pideCarrito = InterpreteDeMarcas.contieneMarcaDeCarrito(cruda);
        boolean pideListar = InterpreteDeMarcas.contieneMarcaDeListar(cruda);
        if (!pidePedido && !pideCancelar && !confirmaArticulo && !pideVaciar && !pideQuitar && !pideCarrito && !pideListar) {
            return false;
        }
        RespuestaDePedido respuesta;
        try {
            if (pideVaciar) {
                // R24: empezar de nuevo.
                respuesta = pedidos.vaciarVenta(cliente.id());
            } else if (pideListar && !pidePedido && !confirmaArticulo && !pideQuitar && !pideCarrito && !pideCancelar) {
                // El cliente quiere VER artículos de un tipo: la IA solo tradujo lo que pidió (categoría y palabra); la lista la arma el sistema con la
                // base (nombre, precio y código reales). El texto que escribió la IA no se manda.
                var busqueda = InterpreteDeMarcas.leerBusqueda(cruda);
                respuesta = busqueda.isPresent() ? pedidos.alQuererVer(cliente.id(), busqueda.get(), textoDelCliente) : null;
                if (respuesta == null) {
                    log.warn("WhatsApp cliente {}: la marca ##LISTAR## no se pudo leer; respuesta cruda del modelo: {}", cliente.id(), recortarParaLog(cruda));
                    respuesta = pedidos.marcaIlegible();
                } else if (!respuesta.esIgnorar() && mismoTexto(respuesta.texto(), ultimoTextoDelBot(cliente.id()))) {
                    // O6c (2026-12-08): pidió lo mismo otra vez («carritos» ×2) y la respuesta iba a salir idéntica: se varía el texto y se le
                    // ofrece una persona SIN pausar el bot. La lista de arriba sigue viva (su número y «ver más» siguen valiendo).
                    log.info("WhatsApp cliente {}: guardian=LISTA_REPETIDA la lista saldría igual a la anterior; se varía y se ofrece una persona", cliente.id());
                    respuesta = new RespuestaDePedido(TextosDePedido.respuestaRepetida(respuesta.texto().contains("«ver más»")),
                            respuesta.requiereAtencion(), respuesta.borradorPendiente());
                }
            } else if ((pideQuitar || pideCarrito) && !pidePedido) {
                // El cliente quitó un artículo o dijo «es todo»: primero se guarda lo que confirmó en este mismo mensaje, luego se quita, y el
                // sistema contesta una sola vez con cómo queda su pedido.
                respuesta = null;
                if (confirmaArticulo) {
                    log.warn("WhatsApp cliente {}: guardian=ARTICULO_IA_IGNORADO la IA mezcló un artículo con quitar/«es todo»; no se agrega sin confirmación", cliente.id());
                }
                if (pideQuitar) {
                    // O3 (caso 3): si el cliente pidió quitar SOLO unas piezas («quita 2») o dijo «sí» a «¿Quitamos 2 de…?», se quitan esas
                    // piezas; ##QUITAR## de la IA ya no se lleva el artículo completo.
                    Integer piezas = LecturaDeCompra.piezasAQuitar(textoDelCliente);
                    if (piezas == null && LecturaDeCompra.esConfirmacion(textoDelCliente)) {
                        piezas = LecturaDeCompra.piezasEnPreguntaDeQuitar(ultimoTextoDelBot(cliente.id()));
                    }
                    for (Integer ref : InterpreteDeMarcas.leerQuitar(cruda)) {
                        respuesta = piezas != null ? pedidos.quitarPiezas(cliente.id(), ref, piezas) : pedidos.quitarArticulo(cliente.id(), ref);
                    }
                }
                if (pideCarrito || respuesta == null) {
                    respuesta = pedidos.resumenDelCarrito(cliente.id());
                }
            } else if (confirmaArticulo && !pidePedido) {
                // R24: el cliente confirmó artículos: se guardan en su venta en curso (sin descontar stock). Si el modelo escribió
                // varias marcas, el sistema contesta una sola vez con lo que lleva.
                // Decisión del dueño: ningún artículo entra al carrito sin el «¿Es este?» del sistema. Se propone uno a la vez (el primero).
                respuesta = null;
                List<LineaSolicitada> lineas = InterpreteDeMarcas.leerArticulos(cruda);
                if (!lineas.isEmpty() && articuloYaEsperando(cliente.id(), lineas.get(0), cruda, textoDelCliente)) {
                    // O3 (caso 2): el cliente preguntó OTRA cosa con el «¿Es este?» (o «¿cuántas piezas?») de ESE artículo esperando: se manda la
                    // respuesta de la IA sin la marca y lo que espera el sistema sigue vivo (no se le vuelve a proponer el mismo artículo).
                    log.info("WhatsApp cliente {}: guardian=ARTICULO_YA_ESPERANDO la IA volvió a proponer el artículo {} que el sistema ya está esperando; "
                            + "se manda su respuesta sin la marca", cliente.id(), lineas.get(0).articuloId());
                    return false;
                }
                for (LineaSolicitada linea : lineas) {
                    respuesta = pedidos.confirmarArticuloDeLaIa(cliente.id(), linea, textoDelCliente);
                    break;
                }
                if (respuesta == null) {
                    log.warn("WhatsApp cliente {}: la marca ##ARTICULO## no se pudo leer; respuesta cruda del modelo: {}", cliente.id(), recortarParaLog(cruda));
                    respuesta = pedidos.marcaIlegible();
                }
            } else if (pidePedido) {
                if (confirmaArticulo) {
                    log.warn("WhatsApp cliente {}: guardian=ARTICULO_IA_IGNORADO la IA mezcló un artículo con el pedido; no se agrega sin confirmación", cliente.id());
                }
                SolicitudDePedido solicitud;
                try {
                    solicitud = InterpreteDeMarcas.leerPedido(cruda);
                } catch (MarcaDePedidoInvalidaException e) {
                    log.warn("WhatsApp cliente {}: la marca del pedido vino mal escrita ({}); respuesta cruda del modelo: {}", cliente.id(),
                            e.getMessage(), recortarParaLog(cruda));
                    respuesta = pedidos.marcaIlegible();
                    enviarRespuestaDePedido(cliente, respuesta);
                    return true;
                }
                respuesta = pedidos.proponer(cliente.id(), cliente.telefono(), solicitud);
            } else {
                var numero = InterpreteDeMarcas.numeroDeCancelacion(cruda);
                // O2 (#9): sin número y sin ningún pedido hecho, no se pide un número que no existe (se vacía la compra en curso).
                respuesta = pedidos.solicitarCancelacion(cliente.id(), cliente.telefono(), cliente.nombre(),
                        numero.isPresent() ? numero.getAsInt() : null);
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló el pedido ({}), se pasa a una persona", cliente.id(), e.toString());
            descartarBorrador(cliente.id());
            escalar(cliente, MotivoDeEscalada.FALLO_EL_ASISTENTE, false, "[pedido]",
                    PoliticaDeRespuestaWhatsapp.saludoEscalado(false));
            return true;
        }
        enviarRespuestaDePedido(cliente, respuesta);
        return true;
    }

    /**
     * C1: el resumen solo vale (se guarda su borrador) si de verdad SALIÓ hacia el cliente (estado ENVIADO), y se guarda con la
     * hora de envío: un «sí» escrito antes no cuenta. Si Meta lo rechazó o la ventana se cerró, no queda ningún borrador vivo
     * y la conversación queda marcada para una persona.
     */
    private void enviarRespuestaDePedido(ClienteWhatsapp cliente, RespuestaDePedido respuesta) {
        if (respuesta.esIgnorar()) {
            TrazaDeTurno.marcar("SIN_RESPUESTA:pedido_sin_texto");
            return;
        }
        TrazaDeTurno.marcar("SISTEMA:pedido");
        String anexo = ANUNCIO_PARA_LA_LISTA.get();
        if (anexo != null) {
            TrazaDeTurno.marcar("SISTEMA_ANEXO:campana");
        }
        MensajeWhatsapp enviado = envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, respuesta.texto() + (anexo == null ? "" : anexo));
        boolean salio = enviado != null && enviado.estado() == EstadoMensaje.ENVIADO;
        if (respuesta.borradorPendiente() != null) {
            if (salio) {
                pedidos.resumenEnviado(cliente.id(), respuesta.borradorPendiente(),
                        enviado.enviadoEn() != null ? enviado.enviadoEn() : reloj.instant());
            } else {
                pedidos.descartar(cliente.id());
                clientes.marcarAtencion(cliente.id(), true);
                log.warn("WhatsApp cliente {}: el resumen del pedido no salió, no se guarda el borrador", cliente.id());
            }
        }
        if (respuesta.requiereAtencion()) {
            clientes.marcarAtencion(cliente.id(), TextoDeAtencion.ATENCION_DEL_BOT, reloj.instant());
        }
    }

    /**
     * R12 y R13. Dentro del horario de atención: el bot saluda, avisa que lo atenderá una persona, se aparta (R10),
     * la conversación queda marcada y se le avisa al administrador por correo. FUERA del horario: no hay nadie, así
     * que no se promete que "en un momento" lo atienden: se le dice el horario y se le ofrece seguir con el bot; el bot
     * NO se aparta (sigue contestando) y la conversación queda marcada para verla al abrir, sin correo.
     * Sin horario configurado se trata como abierto y el bot no da ninguna hora.
     */
    private void escalar(ClienteWhatsapp cliente, MotivoDeEscalada motivo, boolean esPrimeraVez,
                         String ultimoMensaje, String textoEnHorario) {
        TrazaDeTurno.marcar("SISTEMA:escalado(" + motivo.name() + ")");
        Optional<HorarioDeAtencion> h = consultarHorario();
        if (h.isPresent() && !h.get().abiertoEn(reloj.instant())) {
            envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, textoFueraDeHorario(cliente, motivo, esPrimeraVez, h.get()));
            // 2026-11-28: el administrador no está todo el día en la pantalla, así que el correo sale SIEMPRE que alguien pide una
            // persona, también fuera de horario. Para no mandar uno por cada insistencia, solo se manda si la conversación todavía
            // no estaba marcada (la primera vez que lo pide).
            boolean yaEstabaMarcada = cliente.requiereAtencion();
            clientes.marcarAtencion(cliente.id(), motivo.name(), reloj.instant());
            log.info("WhatsApp cliente {}: necesita una persona fuera del horario ({}), el bot sigue", cliente.id(), h.get().aTexto());
            if (!yaEstabaMarcada) {
                avisarPorCorreo(cliente, motivo, ultimoMensaje, true);
            }
            return;
        }
        MensajeWhatsapp aviso1 = envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, textoEnHorario);
        if (aviso1 == null || aviso1.estado() == null || !aviso1.estado().salioAlCliente()) {
            // R23: si el aviso de escalado NO salió (Meta lo rechazó, ventana…), el bot no se aparta ni se manda correo: la
            // conversación solo queda marcada. Apartarlo dejaría un mensaje sin responder que se reescalaría cada 5 min.
            boolean yaEstabaMarcada = cliente.requiereAtencion();
            clientes.marcarAtencion(cliente.id(), motivo.name(), reloj.instant());
            log.warn("WhatsApp cliente {}: el aviso de escalado no salió al cliente, el bot no se aparta", cliente.id());
            // El correo NO depende de que el mensaje al cliente haya salido: la persona pidió a alguien y alguien tiene que enterarse.
            if (!yaEstabaMarcada) {
                avisarPorCorreo(cliente, motivo, ultimoMensaje, false);
            }
            return;
        }
        descartarBorrador(cliente.id());
        clientes.pausarBot(cliente.id(), reloj.instant());
        clientes.marcarAtencion(cliente.id(), motivo.name(), reloj.instant());
        avisarPorCorreo(cliente, motivo, ultimoMensaje, false);
    }

    /**
     * Hallazgo #3 (2026-12-03): la IA escribió ##HUMANO## porque no sabe algo (el costo del envío, una política, su clave de rastreo…) y el
     * cliente NO pidió una persona. Antes eso apartaba al bot 5 min y lo que el cliente preguntaba después se quedaba sin respuesta. Ahora:
     * se le avisa con un texto fijo que una persona se lo confirma, la conversación queda marcada (motivo PREGUNTA_PARA_UNA_PERSONA, o se
     * conserva el que ya tenía) y llega el correo solo si no estaba marcada (para no mandar uno por cada pregunta). El bot NO se aparta y no
     * se descarta el resumen: sigue contestando lo demás.
     */
    private void avisarQueLoRevisaUnaPersona(ClienteWhatsapp cliente, boolean esPrimeraVez, String ultimoMensaje, String cruda) {
        TrazaDeTurno.marcar("IA_DESCARTADA:lo_revisa_una_persona_sin_pausa");
        log.info("WhatsApp cliente {}: la IA pidió una persona sin que el cliente la pidiera; se le avisa y el bot sigue. Respuesta cruda: {}",
                cliente.id(), recortarParaLog(cruda));
        mandarElAvisoDeQueLoRevisaUnaPersona(cliente, esPrimeraVez, ultimoMensaje);
    }

    /** El aviso, la marca y el correo de arriba, sin decir quién lo decidió: también lo usa el sistema con la garantía y los cambios (R69), el descuento y el costo de la entrega (R73) y el QR (R78). */
    private void mandarElAvisoDeQueLoRevisaUnaPersona(ClienteWhatsapp cliente, boolean esPrimeraVez, String ultimoMensaje) {
        Optional<HorarioDeAtencion> h = consultarHorario();
        boolean fueraDeHorario = h.isPresent() && !h.get().abiertoEn(reloj.instant());
        String texto = fueraDeHorario
                ? PoliticaDeRespuestaWhatsapp.loRevisaUnaPersonaFueraDeHorario(esPrimeraVez, h.get(), yaSeLeDijoElHorario(cliente.id()))
                : PoliticaDeRespuestaWhatsapp.loRevisaUnaPersona(esPrimeraVez,
                        ultimoSalienteContiene(cliente.id(), PoliticaDeRespuestaWhatsapp.MARCA_LO_REVISA_UNA_PERSONA));
        boolean yaEstabaMarcada = cliente.requiereAtencion();
        envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, texto);
        // Como en el escalado: la marca y el correo NO dependen de que el aviso haya salido al cliente.
        clientes.marcarAtencion(cliente.id(), MotivoDeEscalada.PREGUNTA_PARA_UNA_PERSONA.name(), reloj.instant());
        if (!yaEstabaMarcada) {
            avisarPorCorreo(cliente, MotivoDeEscalada.PREGUNTA_PARA_UNA_PERSONA, ultimoMensaje, fueraDeHorario);
        }
    }

    /**
     * Preguntó por un pedido que ya hizo: texto fijo cordial (o el de fuera de horario), la conversación queda marcada con su motivo y sale el
     * correo (una vez mientras siga marcada). El bot NO se aparta: sigue con lo demás.
     */
    private void avisarQueUnAdministradorVeSuPedido(ClienteWhatsapp cliente, boolean esPrimeraVez, String ultimoMensaje) {
        TrazaDeTurno.marcar("SISTEMA:pregunta_de_pedido_hecho");
        Optional<HorarioDeAtencion> h = consultarHorario();
        boolean fueraDeHorario = h.isPresent() && !h.get().abiertoEn(reloj.instant());
        String texto = fueraDeHorario
                ? PoliticaDeRespuestaWhatsapp.suPedidoLoVeUnAdministradorFueraDeHorario(esPrimeraVez, h.get(), yaSeLeDijoElHorario(cliente.id()))
                : PoliticaDeRespuestaWhatsapp.suPedidoLoVeUnAdministrador(esPrimeraVez,
                        ultimoSalienteContiene(cliente.id(), PoliticaDeRespuestaWhatsapp.MARCA_PEDIDO_A_UN_ADMINISTRADOR,
                                PoliticaDeRespuestaWhatsapp.MARCA_PEDIDO_YA_AVISADO));
        boolean yaEstabaMarcada = cliente.requiereAtencion();
        envio.enviarTexto(cliente.id(), OrigenMensaje.BOT, texto);
        // Como en el escalado: la marca y el correo NO dependen de que el texto haya salido al cliente.
        clientes.marcarAtencion(cliente.id(), MotivoDeEscalada.PREGUNTO_POR_SU_PEDIDO.name(), reloj.instant());
        if (!yaEstabaMarcada) {
            avisarPorCorreo(cliente, MotivoDeEscalada.PREGUNTO_POR_SU_PEDIDO, ultimoMensaje, fueraDeHorario);
        }
    }

    /**
     * Un «sí» solo («sí», «claro», «sí, por favor») cuando lo ÚLTIMO que le escribió el bot fue una pregunta que le ofrece una persona
     * («¿Te gustaría que te atienda una persona?»): es pedirla. Estricto a propósito, porque aparta al bot (ver {@link LecturaDeCompra#ofreceUnaPersona}).
     */
    private boolean aceptoQueLoAtiendaUnaPersona(long clienteId, String texto) {
        if (!Confirmacion.esAfirmativa(texto)) {
            return false;
        }
        try {
            List<MensajeWhatsapp> recientes = mensajes.ultimos(clienteId, 6);
            for (int i = recientes.size() - 1; i >= 0; i--) {
                MensajeWhatsapp m = recientes.get(i);
                if (m.direccion() == DireccionMensaje.SALIENTE) {
                    return m.origen() == OrigenMensaje.BOT && m.estado() != null && m.estado().salioAlCliente()
                            && LecturaDeCompra.ofreceUnaPersona(m.contenido());
                }
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo leer el hilo para ver si se le ofreció una persona ({})", clienteId, e.toString());
        }
        return false;
    }

    /**
     * O2 (#7): ¿lo ÚLTIMO que le escribió el bot (y sí le llegó) termina con «¿Quieres agregar algo más?»? Estricto a propósito (ver
     * {@link LecturaDeCompra#preguntaSiQuiereAlgoMas}): una pregunta con opciones («… o es todo?») no cuenta.
     */
    private boolean seLePreguntoAlgoMas(long clienteId) {
        try {
            List<MensajeWhatsapp> recientes = mensajes.ultimos(clienteId, 6);
            for (int i = recientes.size() - 1; i >= 0; i--) {
                MensajeWhatsapp m = recientes.get(i);
                if (m.direccion() == DireccionMensaje.SALIENTE) {
                    return m.origen() == OrigenMensaje.BOT && m.estado() != null && m.estado().salioAlCliente()
                            && LecturaDeCompra.preguntaSiQuiereAlgoMas(m.contenido());
                }
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo leer el hilo para ver si se le preguntó «¿algo más?» ({})", clienteId, e.toString());
        }
        return false;
    }

    /**
     * O3 (caso 3): lo ÚLTIMO que le escribió el bot, si sí le llegó (para saber si su «sí» contesta «¿Quitamos 2 de…?»). Null si lo último que
     * salió no fue del bot o no se pudo leer.
     */
    /** O6c: dos textos del bot son el mismo (sin importar espacios ni saltos de línea). False si alguno es null. */
    static boolean mismoTexto(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return a.trim().replaceAll("\\s+", " ").equals(b.trim().replaceAll("\\s+", " "));
    }

    /**
     * O4. Si el cliente repite el mismo mensaje que mandó justo antes y el bot le contestó con UN solo texto (nada de fotos ni varios mensajes)
     * dentro de la ventana, devuelve ese texto para reenviarlo. Vacío si hay cualquier duda: otro mensaje, otra forma de contestar, algo que
     * dependía del momento (aviso de fuera de horario), o un artículo del texto que ya no se ofrece o cambió de precio.
     */
    private Optional<String> respuestaAnteriorSiElClienteRepite(ClienteWhatsapp cliente, MensajeEntrante mensaje) {
        if (!mensaje.esTexto() || !LecturaDeCompra.esMensajeRepetible(mensaje.texto())) {
            return Optional.empty();
        }
        try {
            List<MensajeWhatsapp> recientes = mensajes.ultimos(cliente.id(), 10);
            int actual = -1;
            for (int i = recientes.size() - 1; i >= 0; i--) {
                MensajeWhatsapp m = recientes.get(i);
                if (m.direccion() == DireccionMensaje.ENTRANTE) {
                    actual = mensaje.waMessageId() != null && mensaje.waMessageId().equals(m.waMessageId()) ? i : -1;
                    break;
                }
            }
            if (actual < 0) {
                return Optional.empty();
            }
            List<MensajeWhatsapp> respuestas = new java.util.ArrayList<>();
            MensajeWhatsapp anterior = null;
            for (int i = actual - 1; i >= 0; i--) {
                MensajeWhatsapp m = recientes.get(i);
                if (m.direccion() == DireccionMensaje.ENTRANTE) {
                    anterior = m;
                    break;
                }
                respuestas.add(m);
            }
            if (anterior == null || !"text".equals(anterior.tipo()) || !LecturaDeCompra.mismoMensaje(anterior.contenido(), mensaje.texto())
                    || respuestas.size() != 1) {
                return Optional.empty();
            }
            MensajeWhatsapp r = respuestas.get(0);
            if (r.origen() != OrigenMensaje.BOT || !"text".equals(r.tipo()) || r.estado() == null || !r.estado().salioAlCliente()
                    || r.contenido() == null || r.contenido().isBlank() || r.enviadoEn() == null
                    || reloj.instant().isAfter(r.enviadoEn().plus(ventanaDeRepetido))) {
                return Optional.empty();
            }
            String texto = r.contenido();
            if (texto.contains("##") || texto.contains(PoliticaDeRespuestaWhatsapp.INICIO_AVISO_FUERA_DE_HORARIO)) {
                return Optional.empty();
            }
            if (pedidos == null) {
                return texto.contains("$") ? Optional.empty() : Optional.of(texto);
            }
            // Los artículos y precios del texto se vuelven a revisar con el catálogo de AHORA: si cualquier renglón cambia, ya no es «lo mismo».
            boolean sigueIgual = java.util.Objects.equals(pedidos.quitarLoQueNoSeOfrece(texto), texto)
                    && java.util.Objects.equals(pedidos.unificarPrecios(cliente.id(), texto), texto);
            return sigueIgual ? Optional.of(texto) : Optional.empty();
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo revisar si el mensaje se repitió ({}); sigue la IA", cliente.id(), e.toString());
            return Optional.empty();
        }
    }

    private String ultimoTextoDelBot(long clienteId) {
        try {
            List<MensajeWhatsapp> recientes = mensajes.ultimos(clienteId, 6);
            for (int i = recientes.size() - 1; i >= 0; i--) {
                MensajeWhatsapp m = recientes.get(i);
                if (m.direccion() == DireccionMensaje.SALIENTE) {
                    return m.origen() == OrigenMensaje.BOT && m.estado() != null && m.estado().salioAlCliente() ? m.contenido() : null;
                }
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo leer lo último que le dijo el bot ({})", clienteId, e.toString());
        }
        return null;
    }

    private static final java.util.regex.Pattern MARCAS_SUELTAS = java.util.regex.Pattern.compile("##[A-Z]+(\\[[^\\]]*\\])?##");

    /**
     * O3 (caso 2): la IA volvió a escribir ##ARTICULO## del MISMO artículo cuyo «¿Es este?» (o «¿cuántas piezas?») el sistema ya está esperando,
     * y el cliente no dijo otra cantidad sino que preguntó otra cosa («dime cuántas hay», «¿hacen envíos?»): no se vuelve a proponer (la
     * confirmación sigue viva y no se duplica); se manda solo la respuesta de la IA. False si la IA no escribió nada más que la marca (entonces
     * sigue el camino de siempre, para no mandar un mensaje vacío).
     */
    private boolean articuloYaEsperando(long clienteId, LineaSolicitada primera, String cruda, String textoDelCliente) {
        try {
            if (primera == null || primera.articuloId() == null || textoDelCliente == null
                    || LecturaDeCompra.cantidad(textoDelCliente, null) != null) {
                return false;
            }
            boolean pregunta = textoDelCliente.indexOf('?') >= 0 || textoDelCliente.indexOf('¿') >= 0;
            if (!pregunta && !LecturaDeCompra.hablaDeOtraCosa(textoDelCliente)) {
                return false;
            }
            if (!pedidos.yaEsperaRespuestaDe(clienteId, primera.articuloId())) {
                return false;
            }
            return !MARCAS_SUELTAS.matcher(InterpreteDeMarcas.limpiar(cruda)).replaceAll("").isBlank();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Un solo lugar para el correo de «necesita una persona»; si falla, la conversación ya quedó marcada en la pantalla. */
    private void avisarPorCorreo(ClienteWhatsapp cliente, MotivoDeEscalada motivo, String ultimoMensaje, boolean fueraDeHorario) {
        log.info("WhatsApp cliente {}: se manda el correo de «necesita una persona» ({}{})", cliente.id(), motivo,
                fueraDeHorario ? ", fuera de horario" : "");
        try {
            aviso.conversacionNecesitaPersona(cliente.telefono(), cliente.nombre(), ultimoMensaje, motivo);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo avisar al administrador ({})", cliente.id(), e.toString());
        }
    }

    /** El texto según el motivo; si ya se le dijo el horario y insiste, no se repite el mismo aviso (R12). */
    private String textoFueraDeHorario(ClienteWhatsapp cliente, MotivoDeEscalada motivo, boolean esPrimeraVez,
                                       HorarioDeAtencion h) {
        return switch (motivo) {
            case MANDO_UN_ADJUNTO -> PoliticaDeRespuestaWhatsapp.adjuntoFueraDeHorario(esPrimeraVez, h);
            case FALLO_EL_ASISTENTE -> PoliticaDeRespuestaWhatsapp.fallaFueraDeHorario(esPrimeraVez, h);
            case PIDIO_UNA_PERSONA -> yaSeLeDijoElHorario(cliente.id())
                    ? PoliticaDeRespuestaWhatsapp.fueraDeHorarioRepetido(h)
                    : PoliticaDeRespuestaWhatsapp.fueraDeHorario(esPrimeraVez, h);
            // Hoy no llega por aquí (lo atiende avisarQueLoRevisaUnaPersona, que no aparta al bot); se deja por si algún día se escala con él.
            case PREGUNTA_PARA_UNA_PERSONA -> PoliticaDeRespuestaWhatsapp.loRevisaUnaPersonaFueraDeHorario(esPrimeraVez, h,
                    yaSeLeDijoElHorario(cliente.id()));
            case PREGUNTO_POR_SU_PEDIDO -> PoliticaDeRespuestaWhatsapp.suPedidoLoVeUnAdministradorFueraDeHorario(esPrimeraVez, h,
                    yaSeLeDijoElHorario(cliente.id()));
        };
    }

    /** ¿Lo último que le mandamos al cliente fue el aviso de que no hay nadie? */
    private boolean yaSeLeDijoElHorario(long clienteId) {
        // El aviso largo o el corto: así el tercer intento también recibe el corto (hallazgo M6).
        return ultimoSalienteContiene(clienteId, PoliticaDeRespuestaWhatsapp.INICIO_AVISO_FUERA_DE_HORARIO,
                PoliticaDeRespuestaWhatsapp.INICIO_AVISO_REPETIDO);
    }

    /** ¿El último mensaje que le mandamos al cliente trae alguno de estos textos? */
    private boolean ultimoSalienteContiene(long clienteId, String... marcas) {
        try {
            List<MensajeWhatsapp> recientes = mensajes.ultimos(clienteId, 6);
            for (int i = recientes.size() - 1; i >= 0; i--) {
                MensajeWhatsapp m = recientes.get(i);
                if (m.direccion() == DireccionMensaje.SALIENTE) {
                    if (m.contenido() == null) {
                        return false;
                    }
                    for (String marca : marcas) {
                        if (m.contenido().contains(marca)) {
                            return true;
                        }
                    }
                    return false;
                }
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo leer el hilo para no repetir el aviso ({})", clienteId, e.toString());
        }
        return false;
    }

    private Optional<HorarioDeAtencion> consultarHorario() {
        try {
            return horario.actual();
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo leer el horario del negocio, se trata como abierto ({})", e.toString());
            return Optional.empty();
        }
    }

    private void dejarPendiente(ClienteWhatsapp cliente, Instant ahora) {
        TrazaDeTurno.marcar("SIN_RESPUESTA:ventana_24h_cerrada");
        mensajes.guardarSaliente(cliente.id(), OrigenMensaje.SISTEMA, "text", MOTIVO_PENDIENTE,
                EstadoMensaje.PENDIENTE_PLANTILLA, null, MOTIVO_PENDIENTE, null, null, ahora);
        clientes.marcarAtencion(cliente.id(), TextoDeAtencion.FUERA_DE_VENTANA, ahora);
        log.info("WhatsApp cliente {}: ventana cerrada al llegar el mensaje, respuesta pendiente", cliente.id());
    }

    /** El hilo reciente, sin el mensaje que se está contestando y sin lo que nunca salió al cliente. */
    private List<TurnoDeConversacion> historialPara(long clienteId, MensajeEntrante actual) {
        List<MensajeWhatsapp> recientes = new ArrayList<>(mensajes.ultimos(clienteId, MAX_HISTORIAL + 1));
        recientes.removeIf(r -> actual.waMessageId() != null && actual.waMessageId().equals(r.waMessageId()));
        List<TurnoDeConversacion> turnos = new ArrayList<>();
        // Lo de antes del pedido ya hecho no se le da a la IA: la siguiente vez es una conversación nueva (no ve ni repite sus artículos).
        MensajeWhatsapp hecho = ultimoPedidoCreado(clienteId);
        if (hecho != null) {
            long corte = hecho.id();
            recientes.removeIf(r -> r.id() <= corte);
        }
        // E05 (2026-12-08): lo de una conversación vieja (más de 12 h, lo mismo que dura la captura de nombre y datos) no se le da a la IA:
        // si no, arrastraba la última pregunta de entonces («¿Cuál es tu segundo nombre?») y la repetía al primer «Hola» de días después.
        Instant desde = reloj.instant().minus(HISTORIAL_VIGENTE);
        recientes.removeIf(r -> r.enviadoEn() != null && r.enviadoEn().isBefore(desde));
        for (MensajeWhatsapp m : recientes) {
            if (m.contenido() == null || m.contenido().isBlank() || !"text".equals(m.tipo())) {
                continue;
            }
            if (m.direccion() == DireccionMensaje.ENTRANTE) {
                turnos.add(new TurnoDeConversacion(TurnoDeConversacion.Rol.CLIENTE, m.contenido()));
            } else if (m.estado().salioAlCliente()) {
                String contenido = m.contenido();
                if (m.origen() != OrigenMensaje.PERSONA && tieneRenglonesDeArticulo(contenido)) {
                    // Los carritos, resúmenes y listas con precios los arma el sistema: la IA no los ve (los copiaba y los repetía).
                    contenido = NOTA_INTERNA_DE_LISTA;
                }
                turnos.add(new TurnoDeConversacion(m.origen() == OrigenMensaje.PERSONA
                        ? TurnoDeConversacion.Rol.PERSONA : TurnoDeConversacion.Rol.BOT, contenido));
            }
        }
        return turnos;
    }

    /** Lo que ve la IA en lugar de las listas y carritos que armó el sistema; si lo copia en su respuesta, se quita antes de enviarla. */
    private static final String NOTA_INTERNA_DE_LISTA = "(el sistema le mostró artículos o su carrito con precios; no los repitas)";

    private static boolean tieneRenglonesDeArticulo(String texto) {
        return texto != null && java.util.Arrays.stream(texto.split("\\n")).anyMatch(l -> l.contains("$")
                && (l.toLowerCase().contains("barras") || l.contains("×") || l.trim().startsWith("•") || l.trim().startsWith("-")
                || l.trim().startsWith("*")));
    }

    private static String textoParaLista(MensajeEntrante m) {
        if (m.texto() != null && !m.texto().isBlank()) {
            return m.texto();
        }
        return "[" + (m.tipo() == null ? "mensaje" : m.tipo()) + "]";
    }

    private static boolean vacio(String s) {
        return s == null || s.isBlank();
    }
}
