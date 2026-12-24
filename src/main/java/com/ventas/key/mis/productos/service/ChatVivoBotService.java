package com.ventas.key.mis.productos.service;

import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaDelNegocio;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada.ConsultarReglasCasoUso;
import com.ventas.key.hexagonal.botredes.dominio.modelo.PoliticaDeRespuesta;
import com.ventas.key.mis.productos.chatbot.ChatbotBlockService;
import com.ventas.key.mis.productos.chatbot.ChatbotChatVivoService;
import com.ventas.key.mis.productos.entity.ChatMensaje;
import com.ventas.key.mis.productos.entity.ChatSesion;
import com.ventas.key.mis.productos.models.chat.ChatEventoAdmin;
import com.ventas.key.mis.productos.models.chat.ChatEventoUsuario;
import com.ventas.key.mis.productos.service.api.IChatMensajeService;
import com.ventas.key.mis.productos.service.api.IChatNotificacionService;
import com.ventas.key.mis.productos.service.api.IChatSesionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Quien decide si un mensaje del chat en vivo lo contesta el bot o se le deja al dueño.
 *
 * Antes el chat en vivo NO tenía bot: el cliente escribía y se quedaba esperando a que una persona
 * entrara al panel. Ahora contesta el prompt del chatbot y sólo se escala a una persona cuando hace
 * falta de verdad — el cliente la pide, se agotó el límite del bot, o el bot falló.
 *
 * Los dos tiempos de espera son lo que evita que el bot y el dueño se pisen:
 *  - en modo BOT espera unos segundos, por si el dueño está en el panel y contesta él primero;
 *  - en modo HUMANO el turno es del dueño, y el bot sólo entra si no contestó en un minuto.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChatVivoBotService {

    private final ChatbotChatVivoService bot;
    private final ChatbotBlockService blockService;

    /**
     * Mensajes por hora que contesta el bot en una conversación del chat en vivo. Pedido del dueño 2026-12-24: bajó de 200 a 20 para gastar
     * menos crédito de OpenAI. Al pasarlo no se bloquea al cliente: la conversación pasa a una persona con correo. Facebook e Instagram siguen en 200.
     */
    static final int MAX_MENSAJES_POR_HORA_DEL_BOT = 20;
    private final IChatSesionService sesionService;
    private final IChatMensajeService mensajeService;
    private final IChatNotificacionService notificacionService;
    private final SimpMessagingTemplate messagingTemplate;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    public static final String REMITENTE_BOT = "BOT";
    private static final String REMITENTE_USUARIO = "USUARIO";
    private static final String REMITENTE_ADMIN = "ADMIN";

    // Margen para que el dueño alcance a contestar él mismo antes que el bot.
    private static final Duration ESPERA_MODO_BOT = Duration.ofSeconds(6);

    // En modo HUMANO el primer turno es del dueño. Si no contesta, el bot cubre para que el
    // cliente no se quede esperando sin respuesta. Era 1 minuto: demasiado — el cliente veía un
    // minuto entero de silencio y daba por muerto el chat (reportado 2026-09-16: "ya va más de
    // 1 min y no contesta"). 25s de fábrica; desde el 2026-12-22 los elige el dueño en «⚙️ Reglas del
    // negocio» (SEGUNDOS_ESPERA_CHAT_HUMANO), igual que el aviso de cuando el bot le pasa la
    // conversación (AVISO_CHAT_EN_VIVO, P5 de la revisión de prompts del 2026-10-14).
    private final ConsultarReglasCasoUso reglasDelNegocio;

    private Duration esperaModoHumano() {
        return Duration.ofSeconds(reglasDelNegocio.entero(ReglaDelNegocio.SEGUNDOS_ESPERA_CHAT_HUMANO));
    }

    private String avisoAlPasarAUnaPersona() {
        return reglasDelNegocio.texto(ReglaDelNegocio.AVISO_CHAT_EN_VIVO);
    }

    private static final String AVISO_FALLA = "¡Gracias por tu paciencia! En un momento te atendemos por aquí mismo 💖";

    /**
     * Se llama justo después de guardar el mensaje del cliente. No bloquea: programa la respuesta
     * y regresa, para no dejar esperando al WebSocket.
     */
    public void atender(String sesionId, Integer usuarioId, String nombreUsuario, Long mensajeId, String contenido) {
        // Leer el modo y el estado del dueño ya toca la base: si truena aquí, la excepción subía al
        // hilo del WebSocket y el temporizador NUNCA se programaba — el cliente se quedaba sin
        // respuesta y sin aviso. Es el mismo agujero que se tapó dentro de responder(), pero esta
        // mitad había quedado fuera. Ante la duda se sigue con los valores por defecto (modo BOT,
        // espera corta) en vez de no atender al cliente.
        String modo = IChatSesionService.MODO_BOT;
        boolean duenoEnElPanel = false;
        try {
            modo = sesionService.modoDe(sesionId);
            // Guardarle el turno al dueño sólo tiene sentido si el dueño está de verdad en el panel.
            // Si no está conectado, esperarlo es dejar al cliente en silencio por nada.
            duenoEnElPanel = notificacionService.isAdminConectado();
        } catch (Exception e) {
            log.error("Chat en vivo: no se pudo leer el estado de la sesión {}, se atiende como modo "
                    + "BOT para no dejar al cliente esperando", sesionId, e);
        }

        boolean sesionEnModoHumano = IChatSesionService.MODO_HUMANO.equals(modo);
        // Dos cosas distintas que antes estaban pegadas en una sola bandera:
        //  - cuánto se espera  -> sólo se espera al dueño si está en el panel;
        //  - si al contestar hay que devolverle el turno al bot -> pasa SIEMPRE que la sesión venía
        //    en HUMANO, esté el dueño o no.
        // Pegarlas dejaba la sesión clavada en HUMANO cuando el dueño no estaba conectado: el bot
        // contestaba, pero el modo nunca volvía a BOT, y a partir de ahí cada mensaje siguiente
        // esperaba el turno largo del dueño otra vez.
        boolean esperaDelDueno = sesionEnModoHumano && duenoEnElPanel;
        Duration espera = esperaDelDueno ? esperaModoHumano() : ESPERA_MODO_BOT;
        log.info("Chat en vivo: sesión {} en modo {} (dueño en el panel: {}) — el bot contesta en {}s "
                + "si nadie más lo hace", sesionId, modo, duenoEnElPanel, espera.toSeconds());

        // publishOn y no subscribeOn: lo de adentro lee y escribe en la base y manda correo, o sea
        // que bloquea. Tiene que correr en boundedElastic y no en el hilo del temporizador ni en el
        // de Netty, que son pocos y se usan para todo lo demas.
        Mono.delay(espera)
                .publishOn(Schedulers.boundedElastic())
                .flatMap(tick -> responder(sesionId, usuarioId, nombreUsuario, mensajeId, contenido,
                        sesionEnModoHumano))
                .subscribe(
                    ignorado -> { },
                    // Red de seguridad final: si algo se escapó de todos los try/catch de adentro,
                    // el cliente igual recibe aviso en vez de quedarse mirando la pantalla.
                    error -> rescatar(sesionId, nombreUsuario, contenido, error)
                );
    }

    /**
     * Para el botón de diagnóstico del panel: dice por qué el bot contestó o no en una conversación,
     * y prueba la llamada a OpenAI en vivo. Es de sólo lectura — no cambia el modo ni gasta el límite
     * de la conversación (la prueba de OpenAI sí consume un mensaje de la cuota de la llave).
     */
    public Map<String, Object> diagnostico(String sesionId) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("sesionId", sesionId);

        Optional<ChatSesion> sesionOpt = sesionService.buscarSesion(sesionId);
        d.put("existeSesion", sesionOpt.isPresent());
        d.put("estado", sesionOpt.map(ChatSesion::getEstado).orElse(null));

        String modo = sesionService.modoDe(sesionId);
        // El turno largo del dueño sólo aplica si además está conectado al panel — igual que en
        // atender(). Sin la segunda condición el diagnóstico reportaba 25s donde la espera real
        // eran 6s, que es justo lo que se quiere dejar de adivinar.
        boolean duenoEnElPanel = notificacionService.isAdminConectado();
        boolean esperaDelDueno = IChatSesionService.MODO_HUMANO.equals(modo) && duenoEnElPanel;
        d.put("modo", modo);
        d.put("duenoEnElPanel", duenoEnElPanel);
        d.put("esperaAntesDeContestarSegundos",
                (esperaDelDueno ? esperaModoHumano() : ESPERA_MODO_BOT).toSeconds());

        Optional<ChatMensaje> ultimo = mensajeService.ultimoMensaje(sesionId);
        if (ultimo.isEmpty()) {
            d.put("ultimoMensaje", null);
            d.put("elBotDebeContestar", false);
            d.put("porQue", "la conversación no tiene mensajes todavía");
        } else {
            ChatMensaje u = ultimo.get();
            Map<String, Object> detalle = new LinkedHashMap<>();
            detalle.put("id", u.getId());
            detalle.put("remitente", u.getRemitente());
            detalle.put("timestamp", u.getTimestamp() != null ? u.getTimestamp().format(FMT) : null);
            d.put("ultimoMensaje", detalle);

            boolean esDelCliente = REMITENTE_USUARIO.equals(u.getRemitente());
            d.put("elBotDebeContestar", esDelCliente);
            if (esDelCliente) {
                d.put("porQue", "el último mensaje es del cliente: el bot lo contesta en "
                        + (esperaDelDueno ? esperaModoHumano() : ESPERA_MODO_BOT).toSeconds() + "s"
                        + (esperaDelDueno
                            ? " si el dueño no entra antes (la conversación está en modo HUMANO y el dueño está en el panel)"
                            : ""));
            } else if (REMITENTE_ADMIN.equals(u.getRemitente())) {
                d.put("porQue", "contestó el dueño de último: el bot se queda callado hasta que el cliente escriba otra vez");
            } else {
                d.put("porQue", "el bot ya contestó de último, no contesta dos veces seguidas");
            }
        }

        String clave = claveLimite(sesionId, sesionOpt.map(ChatSesion::getUsuarioId).orElse(null));
        d.put("limiteDeMensajesExcedido", blockService.limiteMensajesExcedido(clave, MAX_MENSAJES_POR_HORA_DEL_BOT));
        d.put("segundosParaQueSeReinicieElLimite", blockService.segundosRestantesLimite(clave));

        // Lo que antes no se podía ver: si OpenAI contesta o con qué error truena.
        try {
            String respuesta = bot.responder("prueba de diagnóstico, contesta solo: ok", List.of())
                    .block(Duration.ofSeconds(25));
            d.put("pruebaOpenAi", (respuesta == null || respuesta.isBlank())
                    ? "OpenAI contestó vacío"
                    : "ok — OpenAI contestó");
        } catch (Exception e) {
            d.put("pruebaOpenAi", "FALLA: " + e);
        }
        return d;
    }

    private Mono<Void> responder(String sesionId, Integer usuarioId, String nombreUsuario, Long mensajeId,
                                String contenido, boolean sesionVeniaEnModoHumano) {
        // Todo el cuerpo va en try/catch a proposito. Antes solo se atrapaban los errores DENTRO del
        // Mono de OpenAI; cualquier falla ANTES de armarlo (leer el historial, las palabras clave, el
        // catalogo, construir el prompt) salia por el handler de error del subscribe y el cliente se
        // quedaba SIN NADA: ni respuesta del bot, ni aviso, ni escalado -- solo una linea en el log
        // que nadie ve. Es lo que hacia que el chat pareciera "muerto" sin explicacion.
        // Cubierto por ChatVivoBotServiceTest.
        try {
            if (!sigueEsperandoRespuesta(sesionId, mensajeId)) return Mono.empty();

            // El límite protege el crédito de OpenAI. A diferencia del widget público, aquí NO se
            // bloquea al cliente: se escala para que lo atienda una persona.
            String claveLimite = claveLimite(sesionId, usuarioId);
            if (blockService.limiteMensajesExcedido(claveLimite, MAX_MENSAJES_POR_HORA_DEL_BOT)) {
                log.info("Chat en vivo: sesión {} pasó el límite de mensajes por hora del bot, se escala", sesionId);
                escalar(sesionId, nombreUsuario, "se agotó el límite del asistente", contenido, avisoAlPasarAUnaPersona());
                return Mono.empty();
            }
            blockService.registrarMensaje(claveLimite);

            List<ChatMensaje> historial = mensajeService.obtenerHistorial(sesionId);
            log.info("Chat en vivo: sesión {} — el bot va a contestar (historial de {} mensajes)",
                    sesionId, historial.size());

            return bot.responder(contenido, historial)
                    // La respuesta de OpenAI llega en un hilo de Netty; guardar en la base y mandar
                    // correo desde ahi lo bloquearia.
                    .publishOn(Schedulers.boundedElastic())
                    .doOnNext(respuesta -> procesarRespuesta(sesionId, nombreUsuario, contenido, respuesta,
                            sesionVeniaEnModoHumano))
                    // Un Mono VACIO no es un error: no entra a doOnNext ni a onErrorResume, el flujo se
                    // completa como si todo hubiera salido bien y el cliente se queda sin respuesta, sin
                    // aviso y sin UNA SOLA linea en el log. Es el ultimo agujero por el que el chat se
                    // veia "muerto" sin explicacion (QA 2026-09-16: el log llegaba hasta el catalogo y
                    // ahi se cortaba, sin insert en chat_mensaje y sin error). Pasa cuando OpenAI
                    // contesta con cuerpo vacio: bodyToMono no emite nada. Se trata como falla.
                    .switchIfEmpty(Mono.<String>fromRunnable(() -> rescatar(sesionId, nombreUsuario, contenido,
                            new IllegalStateException("OpenAI no devolvio contenido (respuesta vacia)"))))
                    .onErrorResume(error -> {
                        rescatar(sesionId, nombreUsuario, contenido, error);
                        return Mono.empty();
                    })
                    .then();
        } catch (Exception e) {
            rescatar(sesionId, nombreUsuario, contenido, e);
            return Mono.empty();
        }
    }

    /**
     * Ultimo recurso: el bot no pudo contestar por lo que sea. Lo importante es que el cliente NUNCA
     * se quede mirando la pantalla sin respuesta — se le avisa y la conversación pasa a una persona.
     * El correo al dueño va aparte porque si el correo truena, el aviso al cliente tiene que salir
     * igual.
     */
    private void rescatar(String sesionId, String nombreUsuario, String contenido, Throwable error) {
        log.error("Chat en vivo: el bot no pudo contestar en la sesión {} — se escala a una persona", sesionId, error);
        try {
            notificacionService.notificarFallaDelBot(sesionId, nombreUsuario, String.valueOf(error));
        } catch (Exception e) {
            log.error("Chat en vivo: tampoco se pudo avisar por correo de la sesión {}: {}", sesionId, e.getMessage());
        }
        escalar(sesionId, nombreUsuario, "el asistente no pudo responder", contenido, AVISO_FALLA);
    }

    private void procesarRespuesta(String sesionId, String nombreUsuario, String pregunta, String cruda,
                                   boolean sesionVeniaEnModoHumano) {
        // El camino feliz no dejaba rastro en el log: un chat que SI contestó y uno que se murió
        // callado se veían idénticos (los dos terminaban en las consultas del catálogo). Sin esta
        // línea no se puede saber si OpenAI contestó sin ir a buscar el insert en la base.
        log.info("Chat en vivo: OpenAI contestó en la sesión {} ({} caracteres), publicando la respuesta",
                sesionId, cruda == null ? 0 : cruda.length());

        boolean pideHumano = cruda != null && cruda.contains(ChatbotChatVivoService.MARCA_HUMANO);
        String texto = limpiarMarcadores(cruda);
        String motivoEscalado = "el cliente pidió una persona";

        // P1 (2026-10-20): mismo filtro de seguridad que Facebook e Instagram. Si la IA delata algo
        // interno, el cliente no lo lee: se le dice que en un momento lo atienden y pasa a una persona.
        Optional<String> frase = PoliticaDeRespuesta.queMenciona(texto);
        if (frase.isPresent()) {
            log.warn("Chat en vivo: respuesta del asistente detenida por el filtro de seguridad en la sesión {} (frase: '{}')",
                    sesionId, frase.get());
            texto = avisoAlPasarAUnaPersona();
            pideHumano = true;
            motivoEscalado = "el filtro de seguridad detuvo la respuesta del asistente";
        }

        if (pideHumano) {
            // Punto 6 de la revisión de prompts del 2026-12-23: al pasarle la conversación al dueño, el cliente lee
            // el «Aviso del chat en vivo» que el dueño eligió en Reglas, no una frase que el modelo arma por su cuenta.
            texto = avisoAlPasarAUnaPersona();
        } else if (texto == null || texto.isBlank()) {
            // El modelo contestó sólo con marcadores. Mejor un texto propio que un globo vacío.
            texto = "¿Me lo puedes repetir? No te entendí bien 🙏";
        }

        publicarDelBot(sesionId, nombreUsuario, texto);

        if (pideHumano) {
            sesionService.cambiarModo(sesionId, IChatSesionService.MODO_HUMANO);
            notificacionService.notificarEscalado(sesionId, nombreUsuario, motivoEscalado, pregunta);
            log.info("Chat en vivo: sesión {} escalada ({})", sesionId, motivoEscalado);
            return;
        }

        if (sesionVeniaEnModoHumano) {
            // El turno del dueño se paga UNA vez. Si al final contestó el bot, la conversación vuelve
            // a ser suya: sin esto la sesión se quedaba clavada en HUMANO y cada mensaje siguiente
            // volvía a esperar el turno largo del dueño antes de que el bot contestara.
            sesionService.cambiarModo(sesionId, IChatSesionService.MODO_BOT);
            log.info("Chat en vivo: contestó el bot en la sesión {} (venía en modo HUMANO), "
                    + "la conversación vuelve a modo BOT", sesionId);
        }
    }

    // Escala y le avisa al cliente con un texto propio (sin pasar por el modelo: se usa cuando el
    // modelo no está disponible o ya no se le quiere llamar).
    private void escalar(String sesionId, String nombreUsuario, String motivo, String ultimoMensaje, String avisoAlCliente) {
        // El aviso al cliente va PRIMERO: es lo único que el cliente ve. Si el cambio de modo o el
        // correo truenan, el cliente ya no se queda esperando en blanco.
        publicarDelBot(sesionId, nombreUsuario, avisoAlCliente);
        try {
            sesionService.cambiarModo(sesionId, IChatSesionService.MODO_HUMANO);
        } catch (Exception e) {
            log.error("Chat en vivo: no se pudo pasar la sesión {} a modo HUMANO: {}", sesionId, e.getMessage());
        }
        try {
            notificacionService.notificarEscalado(sesionId, nombreUsuario, motivo, ultimoMensaje);
        } catch (Exception e) {
            log.error("Chat en vivo: no se pudo avisar del escalado de la sesión {}: {}", sesionId, e.getMessage());
        }
    }

    private void publicarDelBot(String sesionId, String nombreUsuario, String texto) {
        // Guardar el mensaje y mandárselo al cliente son dos cosas distintas, y la que el cliente
        // ve es la segunda. Cuando la base rechazaba el remitente 'BOT' (chk_remitente sin 'BOT',
        // 2026-09-16) esta línea tronaba y se llevaba todo: el cliente no veía la respuesta, y el
        // rescate que debía avisarle tampoco podía — guarda por aquí mismo. Que no se pueda
        // guardar es un problema del historial, no razón para dejar al cliente en blanco.
        LocalDateTime momento = LocalDateTime.now();
        try {
            momento = mensajeService.guardar(sesionId, REMITENTE_BOT, texto).getTimestamp();
        } catch (Exception e) {
            log.error("Chat en vivo: no se pudo guardar la respuesta del bot en la sesión {} ({}). "
                    + "Se le manda al cliente igual, pero no va a quedar en el historial",
                    sesionId, e.getMessage());
        }
        String timestamp = momento.format(FMT);

        messagingTemplate.convertAndSend("/topic/chat.usuario." + sesionId,
            ChatEventoUsuario.builder()
                .tipo("MENSAJE")
                .remitente(REMITENTE_BOT)
                .contenido(texto)
                .timestamp(timestamp)
                .build()
        );

        // También al panel del dueño: así ve en vivo lo que contestó el asistente y puede entrar
        // a corregir si hace falta.
        messagingTemplate.convertAndSend("/topic/chat.admin",
            ChatEventoAdmin.builder()
                .tipo("MENSAJE")
                .sesionId(sesionId)
                .nombreUsuario(nombreUsuario)
                .remitente(REMITENTE_BOT)
                .contenido(texto)
                .timestamp(timestamp)
                .build()
        );
    }

    /**
     * El bot sólo contesta si ese mensaje sigue siendo el último de la conversación. Si el dueño ya
     * respondió, se calla y la conversación queda marcada como suya. Si el cliente mandó otro
     * mensaje después, lo atiende la llamada de ese mensaje y no se contesta dos veces.
     */
    private boolean sigueEsperandoRespuesta(String sesionId, Long mensajeId) {
        Optional<ChatMensaje> ultimo = mensajeService.ultimoMensaje(sesionId);
        if (ultimo.isEmpty()) {
            log.warn("Chat en vivo: la sesión {} no tiene mensajes, no hay qué contestar", sesionId);
            return false;
        }
        ChatMensaje u = ultimo.get();

        if (REMITENTE_ADMIN.equals(u.getRemitente())) {
            sesionService.cambiarModo(sesionId, IChatSesionService.MODO_HUMANO);
            log.info("Chat en vivo: el dueño contestó primero en la sesión {}, el bot se queda callado", sesionId);
            return false;
        }
        if (!REMITENTE_USUARIO.equals(u.getRemitente())) {
            log.info("Chat en vivo: en la sesión {} el último mensaje ya es del {}, el bot no contesta de nuevo",
                    sesionId, u.getRemitente());
            return false;
        }
        boolean sigueSiendoElUltimo = u.getId() != null && u.getId().equals(mensajeId);
        if (!sigueSiendoElUltimo) {
            // Normal cuando el cliente escribió otra vez: lo atiende la llamada de ESE mensaje.
            log.info("Chat en vivo: en la sesión {} el cliente ya escribió otro mensaje ({} en vez de {}), "
                    + "lo contesta esa llamada", sesionId, u.getId(), mensajeId);
        }
        return sigueSiendoElUltimo;
    }

    /**
     * El tope de mensajes se cuenta por USUARIO, no por sesión: la sesión se cierra a los 5 minutos
     * de silencio y el navegador abre otra, así que contar por sesión regalaba 20 mensajes nuevos
     * cada 5 minutos y el tope no servía de nada. Sólo se cae a la sesión si no hay usuario.
     */
    private String claveLimite(String sesionId, Integer usuarioId) {
        return usuarioId != null ? "chat-vivo-usuario-" + usuarioId : "chat-vivo-sesion-" + sesionId;
    }

    private String limpiarMarcadores(String texto) {
        if (texto == null) return "";
        return texto
                .replace(ChatbotChatVivoService.MARCA_HUMANO, "")
                .replace("##FAREWELL##", "")
                .replaceAll("##BUSCAR\\[[^\\]]*\\]##", "")
                .trim();
    }
}
