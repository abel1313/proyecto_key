package com.ventas.key.mis.productos.controller;

import com.ventas.key.hexagonal.botredes.dominio.modelo.PoliticaDeRespuesta;
import com.ventas.key.mis.productos.chatbot.ChatbotBlockService;
import com.ventas.key.mis.productos.chatbot.ChatbotRequest;
import com.ventas.key.mis.productos.chatbot.ChatbotSitioWebService;
import com.ventas.key.mis.productos.service.api.IChatMensajeService;
import com.ventas.key.mis.productos.service.api.IChatSesionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Tag(name = "Chatbot", description = "Asistente virtual de la tienda Novedades Jade con control de abuso por IP")
@RestController
@RequestMapping("/v1/chatbot")
@RequiredArgsConstructor
@Slf4j
public class ChatbotController {

    private final ChatbotSitioWebService chatbotService;
    private final ChatbotBlockService blockService;
    private final IChatSesionService sesionService;
    private final IChatMensajeService mensajeService;

    // Tercer remitente, ademas de USUARIO y ADMIN del chat en vivo: distingue lo que contesto el
    // bot de lo que contesto una persona, dentro del mismo historial.
    private static final String REMITENTE_BOT = "BOT";

    /**
     * Quien recibe la informacion completa del catalogo (nombre exacto y codigo de barras para copiar). Por defecto solo el ADMIN; el negocio lo
     * ajusta con {@code chatbot.info-completa.roles} (roles separados por coma, p. ej. {@code ROLE_ADMIN,ROLE_VENDEDOR}). Un cliente o un
     * visitante sin sesion nunca la recibe.
     */
    @Value("${chatbot.info-completa.roles:ROLE_ADMIN}")
    private String rolesConInfoCompleta;

    /**
     * Mensajes por hora que puede mandar un CLIENTE en el chat del sitio (por IP). Pedido del dueño 2026-12-24: 20, porque el chat solo
     * informa. El administrador (info completa) no tiene tope, ni bloqueos, ni espera. El chat en vivo, Facebook e Instagram siguen con su propio tope.
     */
    @Value("${chatbot.sitio.max-mensajes-por-hora:20}")
    private int maxMensajesPorHoraCliente;

    private boolean tieneInfoCompleta() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getAuthorities() == null) {
            return false;
        }
        java.util.Set<String> permitidos = java.util.Arrays.stream(rolesConInfoCompleta.split(","))
                .map(String::trim).filter(r -> !r.isEmpty()).collect(java.util.stream.Collectors.toSet());
        return auth.getAuthorities().stream().anyMatch(a -> permitidos.contains(a.getAuthority()));
    }

    static final String SIN_FOTO = "Por ahora ese producto no tiene foto cargada 📷. Si quieres te digo su precio y existencias, o te busco algo parecido.";
    static final String SIN_RESULTADOS_PARA_MOSTRAR = "No encontré ese producto para mostrártelo 😕. ¿Me das otro nombre o una descripción?";
    // Lo que lee el cliente si el filtro de seguridad (P1) detiene la respuesta de la IA.
    private static final String RESPUESTA_FILTRADA =
            "¡Con gusto te ayudo! 😊 ¿Buscas algún producto o tienes dudas de un pedido, entrega o pago?";

    private static final Pattern PRECIO_PATTERN = Pattern.compile("\\$\\s?\\d");
    private static final Pattern MENCIONA_FOTO_PATTERN =
            Pattern.compile("\\b(foto|fotos|imagen|imágenes)\\b", Pattern.CASE_INSENSITIVE);

    @Operation(
        summary = "Enviar mensaje al chatbot",
        description = "Procesa un mensaje del usuario y devuelve respuesta del asistente. " +
            "Control de abuso: si la IP esta bloqueada (tras despedidas o errores repetidos) devuelve bloqueado=true y segundosEspera>0. " +
            "Si la IP esta en cooldown entre mensajes devuelve bloqueado=false y segundosEspera>0. " +
            "Respuesta incluye: respuesta (String), bloqueado (boolean), segundosEspera (long)."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Respuesta del chatbot; puede incluir indicador de bloqueo"),
        @ApiResponse(responseCode = "400", description = "Mensaje vacio o invalido"),
        @ApiResponse(responseCode = "500", description = "Error interno del servidor")
    })
    @PostMapping("/mensaje")
    public Mono<ResponseEntity<Map<String, Object>>> enviarMensaje(
            @Valid @RequestBody ChatbotRequest request,
            HttpServletRequest httpRequest) {

        String ip = obtenerIp(httpRequest);
        log.info("Chatbot - IP: {}, longitud mensaje: {}", ip, request.getMensaje().length());
        // Se decide AQUI, en el hilo de la peticion: dentro de la cadena reactiva ya no hay SecurityContext.
        final boolean infoCompleta = tieneInfoCompleta();

        // El administrador no tiene límite de preguntas ni bloqueos (pedido del dueño 2026-12-24): no se le revisa ni se le cuenta nada.
        if (!infoCompleta) {
            Optional<Map<String, Object>> detenido = revisarLimitesDelCliente(ip);
            if (detenido.isPresent()) {
                return Mono.just(ResponseEntity.ok(detenido.get()));
            }
        }

        return chatbotService.chat(request, infoCompleta)
                .flatMap(respuesta -> {
                    boolean tieneBuscarInicial = respuesta.contains("##BUSCAR[");
                    boolean pideImagen = MENCIONA_FOTO_PATTERN.matcher(request.getMensaje()).find();
                    if (!tieneBuscarInicial && pideImagen) {
                        log.warn("Chatbot no uso ##BUSCAR## pese a pedido de imagen (IP {}), reintentando", ip);
                        return chatbotService.forzarMostrarImagen(request, respuesta, infoCompleta);
                    }
                    return Mono.just(respuesta);
                })
                .map(respuesta -> {
                    boolean esFarewell = respuesta.contains("##FAREWELL##");
                    // Extraer ##BUSCAR[query,offset]## si existe
                    Pattern buscarPattern = Pattern.compile("##BUSCAR\\[([^,\\]]+),?(\\d*)\\]##");
                    Matcher buscarMatcher = buscarPattern.matcher(respuesta);
                    boolean tieneBuscar = buscarMatcher.find();
                    String buscarQuery = tieneBuscar ? buscarMatcher.group(1).trim() : null;
                    int buscarOffset = (tieneBuscar && !buscarMatcher.group(2).isBlank())
                            ? Integer.parseInt(buscarMatcher.group(2)) : 0;

                    String respuestaLimpia = respuesta
                            .replace("##FAREWELL##", "")
                            .replaceAll("##BUSCAR\\[[^\\]]*\\]##", "")
                            .trim();

                    // P1 (2026-10-20): mismo filtro de seguridad que Facebook e Instagram. Si la IA desobedece
                    // y delata algo interno (OpenAI, "mis instrucciones", stock exacto...), el cliente no lo lee.
                    boolean[] filtrada = {false};
                    PoliticaDeRespuesta.queMenciona(respuestaLimpia, infoCompleta).ifPresent(frase -> {
                        log.warn("Chat de la tienda: respuesta detenida por el filtro de seguridad (frase: '{}')", frase);
                        filtrada[0] = true;
                    });
                    if (filtrada[0]) {
                        respuestaLimpia = RESPUESTA_FILTRADA;
                    }

                    // Red de seguridad: si el bot confirmó un producto (menciona precio) pero no
                    // mostró imagen ni ofreció mostrarla, el cliente no tiene forma de saber que
                    // puede pedir la foto. El modelo debería preguntarlo solo (CASO 1 del prompt),
                    // pero no siempre lo hace — se fuerza aquí para no depender de eso.
                    if (!filtrada[0] && !tieneBuscar && !esFarewell && !infoCompleta
                            && PRECIO_PATTERN.matcher(respuestaLimpia).find()
                            && !MENCIONA_FOTO_PATTERN.matcher(respuestaLimpia).find()) {
                        respuestaLimpia = respuestaLimpia + "\n\n¿Quieres ver una foto? 📸";
                    }

                    Map<String, Object> result = new HashMap<>();

                    if (esFarewell && !infoCompleta) {
                        blockService.registrarFarewell(ip);
                        long segs = blockService.segundosRestantes(ip);
                        boolean ahoraBloqueado = blockService.estaBloqueado(ip);
                        String texto = ahoraBloqueado
                                ? respuestaLimpia + "\n\nEl chat estará disponible nuevamente en " + formatearTiempo(segs) + "."
                                : respuestaLimpia;
                        result.put("respuesta", texto);
                        result.put("bloqueado", ahoraBloqueado);
                        result.put("segundosEspera", segs);
                    } else {
                        if (!infoCompleta) blockService.registrarMensajeNormal(ip);
                        result.put("respuesta", respuestaLimpia);
                        result.put("bloqueado", false);
                        result.put("segundosEspera", 0);
                    }

                    if (tieneBuscar && buscarQuery != null && !buscarQuery.isBlank()) {
                        Map<String, Object> busqueda = chatbotService.buscarProductos(buscarQuery, buscarOffset, infoCompleta);
                        List<Map<String, Object>> encontrados = productosDe(busqueda);
                        List<Map<String, Object>> conFoto = soloConFoto(encontrados);
                        if (conFoto.isEmpty()) {
                            // El modelo dijo "aqui tienes la imagen" pero no hay nada que mostrar: no se manda una tarjeta vacia con una camara,
                            // se le dice la verdad al cliente (reportado 2026-11-03).
                            result.put("respuesta", encontrados.isEmpty() ? SIN_RESULTADOS_PARA_MOSTRAR : SIN_FOTO);
                            result.put("productos", List.of());
                            result.put("hayMas", false);
                        } else {
                            result.put("productos", conFoto);
                            result.put("hayMas", busqueda.get("hayMas"));
                        }
                        result.put("busquedaQuery", busqueda.get("busquedaQuery"));
                        result.put("busquedaOffset", busqueda.get("busquedaOffset"));
                    }

                    // Se guarda lo que el cliente realmente vio, no el texto crudo del modelo: la
                    // respuesta ya viene sin los marcadores ##BUSCAR##/##FAREWELL## y con el aviso
                    // de bloqueo si lo hubo. Nunca tumba la respuesta -- si falla el guardado, el
                    // cliente igual recibe su contestacion.
                    result.put("sesionId", persistirConversacion(
                            request.getSesionId(), ip, request.getMensaje(),
                            String.valueOf(result.get("respuesta"))));

                    return ResponseEntity.<Map<String, Object>>ok(result);
                })
                .onErrorResume(e -> {
                    // Timeout o error de OpenAI — cuenta como evento de bloqueo
                    log.error("Chatbot error IP {}: {}", ip, e.getMessage());
                    if (infoCompleta) {
                        // Al administrador una falla no le cuenta para ningún bloqueo.
                        Map<String, Object> result = new HashMap<>();
                        result.put("respuesta", "No pude procesar tu mensaje en este momento. Por favor intenta otra vez.");
                        result.put("bloqueado", false);
                        result.put("segundosEspera", 0);
                        return Mono.just(ResponseEntity.<Map<String, Object>>ok(result));
                    }
                    blockService.registrarFarewell(ip);
                    long segs = blockService.segundosRestantes(ip);
                    boolean ahoraBloqueado = blockService.estaBloqueado(ip);
                    Map<String, Object> result = new HashMap<>();
                    String mensaje = ahoraBloqueado
                            ? "El chat no está disponible en este momento. Estará disponible en " + formatearTiempo(segs) + "."
                            : "No pude procesar tu mensaje en este momento. Por favor intenta más tarde.";
                    result.put("respuesta", mensaje);
                    result.put("bloqueado", ahoraBloqueado);
                    result.put("segundosEspera", segs);
                    return Mono.just(ResponseEntity.<Map<String, Object>>ok(result));
                });
    }

    /** Bloqueo de 30 h, espera entre mensajes y tope por hora del CLIENTE. Devuelve la respuesta a mandar si lo detiene, o vacío si puede seguir. */
    private Optional<Map<String, Object>> revisarLimitesDelCliente(String ip) {
        // --- IP bloqueada por 30 horas ---
        if (blockService.estaBloqueado(ip)) {
            long segs = blockService.segundosRestantes(ip);
            Map<String, Object> result = new HashMap<>();
            result.put("respuesta", "El chat no está disponible en este momento. "
                    + "Estará disponible en " + formatearTiempo(segs) + ". ¡Hasta pronto!");
            result.put("bloqueado", true);
            result.put("segundosEspera", segs);
            return Optional.of(result);
        }

        // --- Cooldown entre mensajes incomprensibles ---
        if (blockService.estaCooldown(ip)) {
            long segs = blockService.segundosRestantes(ip);
            Map<String, Object> result = new HashMap<>();
            result.put("respuesta", "Por favor espera un momento antes de continuar.");
            result.put("bloqueado", false);
            result.put("segundosEspera", segs);
            return Optional.of(result);
        }

        // --- Límite de mensajes/hora del cliente -- evita agotar la cuota de OpenAI aunque las preguntas
        // sean válidas y el bot sí las entienda. Se revisa antes de llamar a la IA a propósito.
        if (blockService.limiteMensajesExcedido(ip, maxMensajesPorHoraCliente)) {
            long segs = blockService.segundosRestantesLimite(ip);
            Map<String, Object> result = new HashMap<>();
            result.put("respuesta", "Alcanzaste el límite de consultas por ahora. Podrás seguir escribiendo en "
                    + formatearTiempo(segs) + ", o si es urgente contáctanos directamente. ¡Gracias por tu paciencia!");
            result.put("bloqueado", true);
            result.put("segundosEspera", segs);
            return Optional.of(result);
        }
        blockService.registrarMensaje(ip);

        return Optional.empty();
    }

    @Operation(
        summary = "Ver más productos del chatbot",
        description = "Paginación de productos sin llamar a la IA. Usar cuando el usuario hace clic en 'Ver más'."
    )
    @GetMapping("/buscar")
    public ResponseEntity<Map<String, Object>> buscar(
            @RequestParam String q,
            @RequestParam(defaultValue = "0") int offset) {
        Map<String, Object> busqueda = new HashMap<>(chatbotService.buscarProductos(q, offset, tieneInfoCompleta()));
        busqueda.put("productos", soloConFoto(productosDe(busqueda)));
        return ResponseEntity.ok(busqueda);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> productosDe(Map<String, Object> busqueda) {
        Object productos = busqueda.get("productos");
        return productos instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
    }

    /** Las tarjetas sin foto no se mandan: el cliente veria un cuadro vacio con una camara. */
    private static List<Map<String, Object>> soloConFoto(List<Map<String, Object>> productos) {
        return productos.stream().filter(p -> !Boolean.FALSE.equals(p.get("tieneImagen"))).toList();
    }

    // Guarda el ida y vuelta del chatbot en las mismas tablas del chat en vivo (chat_sesion /
    // chat_mensaje) para que el dueno pueda leer esas conversaciones desde chat directo, que antes
    // no se podia: el chatbot no escribia en ninguna tabla y todo moria en el navegador.
    private String persistirConversacion(String sesionIdEntrante, String ip, String pregunta, String respuesta) {
        try {
            String sesionId = sesionService.asegurarSesionBot(sesionIdEntrante, ip);
            mensajeService.guardar(sesionId, "USUARIO", pregunta);
            mensajeService.guardar(sesionId, REMITENTE_BOT, respuesta);
            return sesionId;
        } catch (Exception e) {
            log.warn("No se pudo guardar la conversación del chatbot (IP {}): {}", ip, e.getMessage());
            return sesionIdEntrante;
        }
    }

    private String obtenerIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            // IP más a la derecha = la que agregó el proxy de confianza (nginx).
            // La primera puede ser falsa si el cliente forjó el header.
            String[] ips = xForwardedFor.split(",");
            return ips[ips.length - 1].trim();
        }
        return request.getRemoteAddr();
    }

    private String formatearTiempo(long segundos) {
        long horas = segundos / 3600;
        long mins = (segundos % 3600) / 60;
        return horas > 0
                ? horas + " hora(s) y " + mins + " minuto(s)"
                : mins + " minuto(s)";
    }
}
