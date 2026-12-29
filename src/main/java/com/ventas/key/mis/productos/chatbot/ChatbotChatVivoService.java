package com.ventas.key.mis.productos.chatbot;

import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada.ConsultarReglasCasoUso;
import com.ventas.key.mis.productos.entity.ChatMensaje;
import com.ventas.key.mis.productos.repository.IPalabraClaveRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Canal: chat en vivo (el de "Chat directo", donde antes SOLO contestaba el admin a mano).
//
// Es un canal aparte del widget publico (ChatbotSitioWebService) a proposito: aqui si hay una
// persona del otro lado a la cual escalar, asi que el prompt lleva una regla extra -- marcar
// ##HUMANO## cuando el cliente pide hablar con alguien de verdad. El widget publico se queda
// exactamente como estaba; ningun cambio de aqui lo toca.
//
// Revisión de prompts del dueño (2026-12-23): apartar o ir pagando se le pasa a una persona; cómo comprar y el pago
// con tarjeta salen de «⚙️ Reglas del negocio» (lo mismo que dice el chat del sitio); aquí nunca se despide al cliente
// con ##FAREWELL##; no se ofrecen fotos que nadie puede mandar; los ejemplos ya no traen productos ni precios
// inventados; el precio lo pone la aplicación; y el aviso al pasarle la conversación al dueño es el de Reglas
// (ese lo pone ChatVivoBotService, el modelo solo marca ##HUMANO##).
@Service
@Slf4j
public class ChatbotChatVivoService extends ChatbotBase {

    // Lo escribe el modelo cuando el cliente pide hablar con una persona. El orquestador lo
    // detecta, manda el correo al dueno y pasa la conversacion a modo HUMANO.
    public static final String MARCA_HUMANO = "##HUMANO##";

    // Cuantos mensajes del historial se le pasan al modelo. Suficiente para que entienda el hilo
    // sin mandar conversaciones enteras a OpenAI en cada mensaje.
    private static final int MAX_HISTORIAL = 12;

    public ChatbotChatVivoService(IVarianteRepository varianteRepository,
                                 IPalabraClaveRepository palabraClaveRepository) {
        super(varianteRepository, palabraClaveRepository);
    }

    /** «⚙️ Reglas del negocio»: pago con tarjeta y días para recoger. Sin él (pruebas), sin tarjeta y 3 días. */
    @Autowired(required = false)
    ConsultarReglasCasoUso reglas;

    /** Ancla en promptBase(): lo propio de este chat va justo antes del catálogo. */
    static final String ANCLA_CATALOGO = "CATÁLOGO ACTUAL (artículos disponibles con stock):";

    /** Inicio del bloque de ##FAREWELL## de la base; en este chat se cambia completo por MENSAJES_RAROS. */
    static final String INICIO_FAREWELL_DE_LA_BASE = "MANEJO DE MENSAJES NO COMPRENSIBLES O FUERA DE CONTEXTO:";

    /**
     * Punto 3 de la revisión del 2026-12-23: la base despide al cliente y lo manda a Facebook o WhatsApp. Aquí tiene su
     * sesión iniciada y el dueño lo puede atender, así que no se le despide: se le pide que repita o se le regresa a la tienda.
     */
    static final String MENSAJES_RAROS = """
            MENSAJES QUE NO SE ENTIENDEN O NO SON DE LA TIENDA:
            - En este chat NUNCA uses ##FAREWELL## ni te despidas del cliente, ni lo mandes a otro lado (Facebook,
              WhatsApp): aquí tiene su sesión iniciada y una persona del negocio lo puede atender.
            - Si no se entiende ("asdjklasdjl"), dile con amabilidad que no le entendiste y pídele que lo escriba otra vez.
            - Si no tiene que ver con la tienda ("¿qué hora es?", "¿cómo está el clima?"), dile con amabilidad que aquí le
              ayudas con productos, pedidos, entregas y pagos, y pregúntale qué busca.
            - Si escribe groserías, contesta con calma y respeto, sin regañar, y ofrécele ayuda con la tienda.

            """;

    /** Punto 1: si quiere apartar o ir pagando, en este chat se le pasa a una persona (solo ella arma esos pedidos). */
    static final String APARTAR_DESDE_EL_CHAT_EN_VIVO = """
            - En el sitio el pedido se hace completo. Si quiere apartar o ir pagando, eso lo arregla una persona del negocio:
              pásale la conversación con ##HUMANO##.
            """;

    @Override
    protected String politicasTienda() {
        return ChatbotSitioWebService.politicasSegunTarjeta(super.politicasTienda(),
                ChatbotSitioWebService.clientePagaConTarjeta(reglas));
    }

    /** Lo que ve una persona se le pasa a ella, igual que cuando el cliente la pide. */
    @Override
    protected String loQueSabeDelNegocio() {
        return loQueSabeDelNegocio("contesta SOLO ##HUMANO## (sin nada más).");
    }

    @Override
    protected String promptBase() {
        String base = super.promptBase();
        int inicio = base.indexOf(INICIO_FAREWELL_DE_LA_BASE);
        int ancla = base.indexOf(ANCLA_CATALOGO);
        if (ancla < 0) {
            log.warn("ChatbotChatVivoService: no se encontró el ancla del catálogo en promptBase(); las reglas del chat en vivo van al final");
            return base + propioDeEsteChat();
        }
        if (inicio < 0 || inicio > ancla) {
            log.warn("ChatbotChatVivoService: no se encontró el bloque de ##FAREWELL## de la base; se deja como está");
            inicio = ancla;
        }
        return base.substring(0, inicio) + MENSAJES_RAROS + propioDeEsteChat() + base.substring(ancla);
    }

    private String propioDeEsteChat() {
        return ChatbotSitioWebService.comoComprar(reglas, APARTAR_DESDE_EL_CHAT_EN_VIVO)
                + ChatbotSitioWebService.PRECIO_DEL_SITIO
                + PERSONAS;
    }

    private static final String PERSONAS = """
                        CUANDO EL CLIENTE QUIERE HABLAR CON UNA PERSONA:
                        - Este chat lo atiendes tú, pero SIEMPRE hay una persona del negocio que puede tomar
                          la conversación. Si el cliente la pide, se le pasa — nunca le digas que no se puede.
                        - Detecta la intención, no palabras exactas. Ejemplos de cuándo SÍ aplica:
                          * "quiero hablar con una persona", "me puedes comunicar con alguien"
                          * "hay alguien real?", "quiero hablar con el dueño", "necesito atención humana"
                          * "no me estás entendiendo, quiero hablar con alguien más"
                          * Un reclamo o problema serio con un pedido que tú no puedes resolver.
                          * Quiere apartar algo o ir pagándolo en partes: eso solo lo arregla una persona del
                            negocio. No le inventes plazos, anticipos ni condiciones.
                        - Cuando aplique, contesta SOLO esto, sin nada más: ##HUMANO##
                          La tienda le manda al cliente el aviso de que en un momento lo atienden.
                        - NO uses ##HUMANO## solo porque no supiste un dato. Primero intenta contestar; úsalo
                          cuando el cliente pida a una persona o el asunto claramente necesite una.

                        SI YA HAY UNA PERSONA EN LA CONVERSACIÓN:
                        - En el historial, los mensajes marcados como (persona del negocio) los escribió un
                          humano, no tú. Respeta lo que ya contestó: no lo contradigas ni repitas su mensaje.

                        """;

    /**
     * Esta pantalla no dibuja tarjetas: el mensaje del bot se pinta como texto y nada más. Por eso
     * se reemplaza COMPLETA la sección de tarjetas de la base -- ejemplos y REGLA CRÍTICA
     * incluidos. Desactivarla a medias no funcionó: mientras abajo quedara el ejemplo "... 😊
     * ¿Quieres ver una foto?", el modelo lo copiaba tal cual y prometía una foto que nunca llega
     * (el cliente contestaba "sí" y se quedaba esperando). Los ejemplos de aquí empujan al lado
     * contrario, que es lo que el modelo sí sigue.
     */
    @Override
    protected String seccionMostrarProductos() {
        return """
                CÓMO HABLAR DE PRODUCTOS EN ESTE CHAT — SOLO TEXTO, NUNCA FOTOS:
                - Esta pantalla NO dibuja tarjetas ni imágenes. NUNCA uses ##BUSCAR##.
                - NUNCA ofrezcas mandar ni mostrar fotos o imágenes, ni le preguntes si las quiere
                  ver: aquí no se pueden dibujar y el cliente se queda esperando una que no llega.
                - Cuando encuentres el producto, dilo por texto: nombre, presentación y precio.
                  Si hay varios que le sirven, menciónale varios, no sólo uno.
                - Ejemplos (lo que va [entre corchetes] lo pones tú con lo que dice el catálogo; nunca
                  nombres un producto ni un precio que no esté en el catálogo):
                  * "tienes [tipo de producto]?" → "¡Sí! Tenemos [nombre del producto] ([presentación]) a
                    $[precio del catálogo] MXN y [otro producto] a $[su precio] MXN 😊 ¿Te digo qué tallas hay?"
                  * "tienes [tipo de producto] [marca]?" → "¡Sí! [nombre del producto] a $[precio del catálogo] MXN.
                    ¿Te digo los colores?"
                - Si el cliente pide fotos o imágenes, NO se las prometas. Dile que por aquí no se
                  pueden ver e invítalo a verlas en la tienda en línea. No le ofrezcas que una persona se
                  las mande: en este chat nadie puede mandar fotos.
                - Ejemplos:
                  * "me mandas foto?" → "Por aquí no puedo mandar fotos, pero en la tienda en línea lo
                    ves con todas sus fotos 😊 ¿Te ayudo con algo más de ese producto?"
                  * "quiero ver imágenes" → "Por este chat no se ven las fotos; en la tienda en línea
                    están todas 😊"

                """;
    }

    /**
     * Contesta un mensaje del chat en vivo. El historial son los mensajes ya guardados de esa
     * conversación (chat_mensaje), no lo que traiga el navegador: así el bot ve también lo que
     * contestó el admin y no se pisa con él.
     */
    public Mono<String> responder(String mensaje, List<ChatMensaje> historial) {
        String categoria = detectarCategoriaEnConversacion(mensaje, textosDelCliente(historial));

        List<Map<String, String>> mensajes = new ArrayList<>();
        mensajes.add(Map.of("role", "system", "content", promptBase() + obtenerContextoVariantes(categoria)));
        mensajes.addAll(historialParaModelo(historial));
        mensajes.add(Map.of("role", "user", "content", mensaje));

        // Entre "el bot va a contestar" y la respuesta no había ninguna marca, y en medio va lo más
        // lento y lo más frágil: armar el catálogo (varias consultas) y salir a internet. Sin esta
        // línea el log no distingue "se atoró armando el prompt" de "OpenAI no contestó".
        log.info("Chat en vivo: prompt armado (categoría={}, {} mensajes al modelo), llamando a OpenAI",
                categoria, mensajes.size());
        return llamarOpenAIConversacion(mensajes);
    }

    private List<Map<String, String>> historialParaModelo(List<ChatMensaje> historial) {
        if (historial == null || historial.isEmpty()) return List.of();
        List<ChatMensaje> recientes = historial.size() > MAX_HISTORIAL
                ? historial.subList(historial.size() - MAX_HISTORIAL, historial.size())
                : historial;

        List<Map<String, String>> resultado = new ArrayList<>();
        for (ChatMensaje m : recientes) {
            if (m.getContenido() == null || m.getContenido().isBlank()) continue;
            if ("USUARIO".equals(m.getRemitente())) {
                resultado.add(Map.of("role", "user", "content", m.getContenido()));
            } else if ("ADMIN".equals(m.getRemitente())) {
                // Se marca para que el modelo sepa que eso lo contestó una persona y no lo repita
                // ni lo contradiga cuando retome la conversación.
                resultado.add(Map.of("role", "assistant",
                        "content", "(persona del negocio) " + m.getContenido()));
            } else {
                resultado.add(Map.of("role", "assistant", "content", m.getContenido()));
            }
        }
        return resultado;
    }

    private List<String> textosDelCliente(List<ChatMensaje> historial) {
        if (historial == null) return List.of();
        return historial.stream()
                .filter(m -> "USUARIO".equals(m.getRemitente()))
                .map(ChatMensaje::getContenido)
                .filter(c -> c != null && !c.isBlank())
                .toList();
    }
}
