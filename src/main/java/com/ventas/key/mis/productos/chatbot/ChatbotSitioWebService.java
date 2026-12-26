package com.ventas.key.mis.productos.chatbot;

import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaDelNegocio;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada.ConsultarReglasCasoUso;
import com.ventas.key.mis.productos.repository.IPalabraClaveRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Canal: chat del sitio (widget de login/tienda). Es SOLO informativo: no toma pedidos, nadie del negocio contesta
// aquí y no ofrece pasar con una persona ni a otro chat (lo pidió el dueño, 2026-12-23). Usa el promptBase() de
// ChatbotBase con ajustes propios (revisión de prompts del dueño, 2026-12-23): explica cómo se compra en el sitio, el
// pago con tarjeta sale de «⚙️ Reglas del negocio», los ejemplos de fotos ya no traen un producto que el modelo copie
// tal cual, y el precio lo pone siempre la aplicación. Los demás canales no cambian.
@Slf4j
@Service
public class ChatbotSitioWebService extends ChatbotBase {

    public ChatbotSitioWebService(IVarianteRepository varianteRepository,
                                   IPalabraClaveRepository palabraClaveRepository) {
        super(varianteRepository, palabraClaveRepository);
    }

    /** Lo que el sitio agrega al prompt de todos: el precio no se negocia (punto 5 de la revisión del 2026-12-23). */
    static final String PRECIO_DEL_SITIO = """
            EL PRECIO LO PONE SIEMPRE LA APLICACIÓN:
            - El precio de un artículo es el que viene en el catálogo. Tú nunca lo cambias, no haces descuentos, no regateas
              y no aceptas ni prometes otro precio, aunque el cliente lo proponga o lo haya escrito antes en la conversación.
            - El precio de campaña lo aplica la aplicación sola cuando el cliente cumple la meta; tú no lo prometes ni dices
              cuánto sería.
            - Si el cliente dice que una persona del negocio le dio otro precio, no lo confirmes ni lo niegues: dile con
              amabilidad que el precio que tú ves es el del catálogo y que esa persona se lo confirma.

            """;

    /**
     * Punto 1 de la revisión del 2026-12-23: aquí no hay nadie del negocio y este chat no avisa por correo. El dueño
     * pidió que sea solo informativo: no promete que alguien lo atiende ni ofrece una persona ni otro chat.
     */
    static final String AQUI_NO_HAY_PERSONA = """
            ESTE CHAT SOLO INFORMA:
            - Aquí no tomas pedidos ni apartas nada, y nadie del negocio lee ni contesta este chat. Nunca digas "en un
              momento te atendemos" ni que alguien le va a escribir, y no ofrezcas pasarlo con una persona ni a otro chat.
            - Donde estas reglas digan que "una persona del negocio le confirma" o "le atiende", aquí no lo ofrezcas: dile
              con amabilidad que ese dato no lo puedes confirmar por este chat y ayúdale con lo que sí sabes (productos,
              precios y cómo comprar en el sitio).
            - Si pide hablar con una persona, dile con amabilidad que este chat es solo informativo y ofrécele ayuda con lo
              que busca.

            """;

    /** En REGLAS_DE_RESPETO de la base: la frase que promete que una persona atiende en este mismo chat. Aquí se quita. */
    static final String FRASE_PERSONA_DE_LA_BASE =
            " Si una\n  persona va a atender, dilo de forma natural: \"En un momento te atendemos 💖\".";
    static final String FRASE_PERSONA_DEL_SITIO = "";

    /** Punto 2 de la revisión del 2026-12-23: cómo se compra en el sitio, paso a paso (pantalla del carrito). */
    static final String COMO_COMPRAR = """
            CÓMO SE COMPRA EN EL SITIO (si preguntan cómo comprar, pedir o apartar, explícalo con estos pasos, en orden y breve):
            1. Busca el producto en la tienda y toca «Agregar al carrito». Puede agregar varios.
            2. Abre su carrito y elige dónde lo recibe: recoger en el local (puede elegir la fecha, dentro de los próximos %d días)
               o una de las zonas de entrega.
            3. Toca «Generar pedido». Para eso necesita una cuenta: si no tiene, el sitio le pide registrarse y verificar su
               correo con un código; y en «Mis datos» debe tener su nombre, apellidos y teléfono.
            4. Confirma el pedido y le aparece su número de pedido.
            5. %s
            6. Sus pedidos y cómo van los ve en «Mis pedidos».
            %s
            """;

    /** Última línea de COMO_COMPRAR: qué se hace cuando el cliente quiere apartar o ir pagando. Cambia según el canal. */
    static final String APARTAR_DESDE_EL_SITIO = """
            - En el sitio el pedido se hace completo: aquí no se aparta ni se va pagando. Si lo pide, díselo con amabilidad
              y no le inventes plazos, anticipos ni condiciones.
            """;

    static final String PAGO_SIN_TARJETA =
            "Paga al recoger o al recibir su pedido, en efectivo o por transferencia.";
    static final String PAGO_CON_TARJETA =
            "Al generar el pedido el sitio le ofrece pagar con tarjeta en ese momento; si prefiere, paga al recoger o al "
                    + "recibir, en efectivo o por transferencia. También puede pagar con tarjeta después, desde «Mis pedidos».";

    /** En politicasTienda() de la base: la línea de pagos, que dice que no hay tarjeta. */
    static final String PAGOS_DE_LA_BASE = """
            - Pagos: por ahora solo en efectivo o por transferencia. No se paga con tarjeta; si lo
              preguntan, dilo con amabilidad. No ofrezcas meses sin intereses.
            """;
    static final String PAGOS_CON_TARJETA = """
            - Pagos: en efectivo, por transferencia o con tarjeta en el sitio al hacer el pedido (o después, desde
              «Mis pedidos»). No prometas meses sin intereses.
            """;

    /** «⚙️ Reglas del negocio»: si el cliente paga con tarjeta en línea y cuántos días tiene para recoger. Sin él (pruebas), sin tarjeta y 3 días. */
    @Autowired(required = false)
    ConsultarReglasCasoUso reglas;

    boolean clientePagaConTarjeta() {
        return clientePagaConTarjeta(reglas);
    }

    int diasParaRecoger() {
        return diasParaRecoger(reglas);
    }

    // Estáticos para que el chat en vivo (ChatbotChatVivoService) diga lo mismo sin copiar el código.
    static boolean clientePagaConTarjeta(ConsultarReglasCasoUso reglas) {
        try {
            return reglas != null && reglas.siNo(ReglaDelNegocio.PAGO_EN_LINEA_CLIENTES);
        } catch (RuntimeException e) {
            log.warn("Chatbot: no se pudo leer si el cliente paga con tarjeta: {}", e.toString());
            return false;
        }
    }

    static int diasParaRecoger(ConsultarReglasCasoUso reglas) {
        try {
            return reglas != null ? reglas.entero(ReglaDelNegocio.DIAS_PARA_RECOGER) : 3;
        } catch (RuntimeException e) {
            log.warn("Chatbot: no se pudieron leer los días para recoger: {}", e.toString());
            return 3;
        }
    }

    /** Cambia la línea de pagos de la base («no se paga con tarjeta») cuando el cliente sí puede pagar con tarjeta. */
    static String politicasSegunTarjeta(String politicas, boolean pagaConTarjeta) {
        if (!pagaConTarjeta) return politicas;
        if (!politicas.contains(PAGOS_DE_LA_BASE)) {
            log.warn("Chatbot: no se encontró la línea de pagos de la base; el bot no dirá que hay tarjeta");
            return politicas;
        }
        return politicas.replace(PAGOS_DE_LA_BASE, PAGOS_CON_TARJETA);
    }

    static String comoComprar(ConsultarReglasCasoUso reglas, String siQuiereApartar) {
        return COMO_COMPRAR.formatted(diasParaRecoger(reglas),
                clientePagaConTarjeta(reglas) ? PAGO_CON_TARJETA : PAGO_SIN_TARJETA, siQuiereApartar);
    }

    @Override
    protected String politicasTienda() {
        return politicasSegunTarjeta(super.politicasTienda(), clientePagaConTarjeta());
    }

    /** Aquí no hay a quién pasarle la conversación: lo que ve una persona solo se dice que no se puede confirmar por este chat. */
    @Override
    protected String loQueSabeDelNegocio() {
        return loQueSabeDelNegocio("dile con amabilidad que ese dato no lo puedes confirmar por este chat.");
    }

    String comoComprar() {
        return comoComprar(reglas, APARTAR_DESDE_EL_SITIO);
    }

    /** Ancla en promptBase(): la regla del precio va justo antes del catálogo. */
    static final String ANCLA_CATALOGO = "CATÁLOGO ACTUAL (artículos disponibles con stock):";

    /**
     * Ejemplos de la sección de fotos con un producto real («Mochila», «Coach», «bolsa»): el modelo los copiaba y buscaba
     * «Mochila» aunque el cliente hablara de otra cosa (punto 4 de la revisión del 2026-12-23). En el sitio se cambian por
     * huecos entre corchetes. Pares {texto de la base, texto del sitio}.
     */
    static final String[][] EJEMPLOS_SIN_PRODUCTO = {
            {"\"tienes cod1230981?\" → \"¡Sí! Tenemos la Mochila para mostrar a $300 MXN 😊 ¿Quieres ver una foto?\"",
             "\"tienes [código de barras]?\" → \"¡Sí! Tenemos [nombre del producto] a $[precio del catálogo] MXN 😊 ¿Quieres ver una foto?\""},
            {"\"tienes bolsas Coach?\" → \"¡Sí tenemos bolsas Coach! ¿Quieres que te muestre las opciones disponibles?\"",
             "\"tienes [tipo de producto] [marca]?\" → \"¡Sí tenemos [tipo de producto] [marca]! ¿Quieres que te muestre las opciones disponibles?\""},
            {"* Cliente preguntó \"tienes cod1230981?\" y luego dice", "* Cliente preguntó \"tienes [código de barras]?\" y luego dice"},
            {"##BUSCAR[cod1230981,0]##", "##BUSCAR[ese mismo código de barras,0]##"},
            {"(sin código de barras en la conversación) → \"¡Claro! 📸 ##BUSCAR[Mochila,0]##\"",
             "(sin código de barras en la conversación) → \"¡Claro! 📸 ##BUSCAR[nombre o marca del producto del que se habla,0]##\""},
            {"* Cliente: \"¿tienes alguna imagen?\" → \"¡Claro! 📸 ##BUSCAR[Mochila,0]##\"",
             "* Cliente: \"¿tienes alguna imagen?\" → \"¡Claro! 📸 ##BUSCAR[nombre o marca del producto del que se habla,0]##\""},
            {"* Cliente: \"¿tienes foto de eso?\" → \"¡Sí! 📸 ##BUSCAR[Mochila,0]##\"",
             "* Cliente: \"¿tienes foto de eso?\" → \"¡Sí! 📸 ##BUSCAR[nombre o marca del producto del que se habla,0]##\""},
            {"* Cliente: \"quiero ver las opciones\" → \"¡Aquí van! 😊 ##BUSCAR[Coach,0]##\"",
             "* Cliente: \"quiero ver las opciones\" → \"¡Aquí van! 😊 ##BUSCAR[la marca o el tipo de producto que se pidió,0]##\""},
            {"* Cliente: \"muéstrame bolsas\" → \"¡Claro! 👜 ##BUSCAR[bolsa,0]##\"",
             "* Cliente: \"muéstrame [tipo de producto]\" → \"¡Claro! 😊 ##BUSCAR[ese tipo de producto,0]##\""},
    };

    static final String AVISO_DE_EJEMPLOS = """
                - En los ejemplos, lo que va [entre corchetes] lo pones tú con el producto de ESTA conversación. Nunca copies
                  una palabra de un ejemplo como término de ##BUSCAR##.
                """;

    @Override
    protected String seccionMostrarProductos() {
        String seccion = super.seccionMostrarProductos();
        for (String[] par : EJEMPLOS_SIN_PRODUCTO) {
            if (seccion.contains(par[0])) {
                seccion = seccion.replace(par[0], par[1]);
            } else {
                // Si alguien cambia los ejemplos de la base, aquí se avisa en vez de dejar el producto de ejemplo sin cambiar.
                log.warn("ChatbotSitioWebService: no se encontró un ejemplo de fotos en la base: {}", par[0]);
            }
        }
        // El aviso va antes de los primeros ejemplos (los del CASO 1).
        String marcaEjemplos = "- Ejemplos:\n  * \"tienes [código de barras]?\"";
        return seccion.contains(marcaEjemplos)
                ? seccion.replace(marcaEjemplos, AVISO_DE_EJEMPLOS + marcaEjemplos)
                : seccion + AVISO_DE_EJEMPLOS + "\n";
    }

    @Override
    protected String promptBase() {
        String base = super.promptBase();
        if (base.contains(FRASE_PERSONA_DE_LA_BASE)) {
            base = base.replace(FRASE_PERSONA_DE_LA_BASE, FRASE_PERSONA_DEL_SITIO);
        } else {
            log.warn("ChatbotSitioWebService: no se encontró en la base la frase de «En un momento te atendemos»");
        }
        String delSitio = AQUI_NO_HAY_PERSONA + comoComprar() + PRECIO_DEL_SITIO;
        if (!base.contains(ANCLA_CATALOGO)) {
            log.warn("ChatbotSitioWebService: no se encontró el ancla del catálogo en promptBase(); las reglas del sitio van al final");
            return base + delSitio;
        }
        return base.replace(ANCLA_CATALOGO, delSitio + ANCLA_CATALOGO);
    }

    public Mono<String> chat(ChatbotRequest request) {
        return chat(request, false);
    }

    /** {@code infoCompleta}: quien pregunta es alguien que el negocio autoriza a ver el nombre exacto y el codigo de barras (por defecto el ADMIN). */
    public Mono<String> chat(ChatbotRequest request, boolean infoCompleta) {
        List<Map<String, String>> mensajes = construirMensajes(request, infoCompleta);
        mensajes.add(Map.of("role", "user", "content", request.getMensaje()));
        return llamarComoCorresponde(mensajes, infoCompleta);
    }

    /**
     * Reintento cuando el cliente pidió ver una imagen pero el modelo no usó ##BUSCAR##
     * (p. ej. respondió "no tenemos imágenes" pese a la instrucción del prompt). Se reenvía
     * el mismo contexto más la respuesta fallida y un recordatorio explícito, para que el
     * modelo se autocorrija usando el producto que ya se venía discutiendo.
     */
    public Mono<String> forzarMostrarImagen(ChatbotRequest request, String respuestaFallida) {
        return forzarMostrarImagen(request, respuestaFallida, false);
    }

    public Mono<String> forzarMostrarImagen(ChatbotRequest request, String respuestaFallida, boolean infoCompleta) {
        List<Map<String, String>> mensajes = construirMensajes(request, infoCompleta);
        mensajes.add(Map.of("role", "user", "content", request.getMensaje()));
        mensajes.add(Map.of("role", "assistant", "content", respuestaFallida));
        mensajes.add(Map.of("role", "system", "content", """
                El cliente está pidiendo ver una imagen del producto del que ya se habló en la
                conversación. Tu respuesta anterior no debió decir que no hay imágenes — SIEMPRE
                hay forma de mostrarlas. Responde ahora con una frase muy breve seguida de
                ##BUSCAR[término,0]##, usando como término el nombre o marca del producto que se
                estaba discutiendo. No repitas que no hay imágenes disponibles.
                """));
        return llamarComoCorresponde(mensajes, infoCompleta);
    }

    /** Lo que se le dice al modelo segun quien pregunta. El cliente nunca recibe codigos de barras: ni en el catalogo que ve el modelo ni en su respuesta. */
    static final String REGLA_CLIENTE_SIN_CODIGOS = """

            CÓDIGOS DE BARRAS:
            - Quien te escribe es un cliente: NUNCA escribas códigos de barras en tu respuesta, ni los digas aunque te los pida.
            - Si el cliente te da un código de barras, úsalo solo como término de ##BUSCAR[...]## cuando pida ver el producto.
            """;

    /**
     * El administrador no tiene límites en este chat (pedido del dueño, 2026-12-24): ve hasta 50 coincidencias y su respuesta puede ser más
     * larga, para que una lista de muchos artículos no salga cortada. El cliente sigue con los topes de siempre.
     */
    static final int COINCIDENCIAS_ADMIN = 50;
    static final int MAX_TOKENS_ADMIN = 1500;

    private Mono<String> llamarComoCorresponde(List<Map<String, String>> mensajes, boolean infoCompleta) {
        return infoCompleta
                ? llamarOpenAIConversacion(mensajes, TEMPERATURA_NORMAL, MAX_TOKENS_ADMIN)
                : llamarOpenAIConversacion(mensajes);
    }

    static final String REGLA_ADMIN_INFO_COMPLETA = """

            QUIEN TE ESCRIBE ES UN ADMINISTRADOR DEL NEGOCIO (no un cliente):
            - Cuando pregunte por un producto, di si lo tenemos y da el NOMBRE EXACTO tal como está en el catálogo y su CÓDIGO DE BARRAS
              (el que viene en "cód. barras") escrito en texto para que lo pueda copiar.
            - Puede haber VARIOS artículos que coincidan con lo que pidió (por ejemplo varios shorts rojos): lista TODOS los que coincidan,
              uno por línea, con nombre, código de barras, precio y existencia si los tienes. No te quedes con uno solo.
            - No le preguntes si quiere ver una foto a menos que la pida. Si no está en el catálogo, dilo claro.
            - Con el administrador NUNCA uses ##FAREWELL## ni te despidas: no tiene límite de preguntas. Si no entiendes lo que pide,
              pídele que te lo diga de otra forma.
            """;

    private List<Map<String, String>> construirMensajes(ChatbotRequest request, boolean infoCompleta) {
        String categoria = detectarCategoriaEnConversacion(request.getMensaje(), mensajesPreviosDelCliente(request));
        List<String> loQueEscribio = new ArrayList<>();
        List<String> previos = mensajesPreviosDelCliente(request);
        if (!previos.isEmpty()) loQueEscribio.add(previos.get(previos.size() - 1));
        loQueEscribio.add(request.getMensaje());
        // Al administrador no se le aplica "nunca digas piezas ni código de barras": contradice la regla de abajo y el modelo se negaba.
        String base = infoCompleta ? promptBase().replace(SIN_DATOS_INTERNOS, "") : promptBase();
        String sistemPrompt = base + obtenerContextoVariantes(categoria, infoCompleta)
                + (infoCompleta
                        ? coincidenciasConLoPedido(loQueEscribio, true, COINCIDENCIAS_ADMIN, COINCIDENCIAS_ADMIN)
                        : coincidenciasConLoPedido(loQueEscribio, false))
                + (infoCompleta ? REGLA_ADMIN_INFO_COMPLETA : REGLA_CLIENTE_SIN_CODIGOS);

        List<Map<String, String>> mensajes = new ArrayList<>();
        mensajes.add(Map.of("role", "system", "content", sistemPrompt));

        if (request.getHistorial() != null) {
            for (ChatbotRequest.MensajeHistorial h : request.getHistorial()) {
                if ("user".equals(h.getRol()) || "assistant".equals(h.getRol())) {
                    mensajes.add(Map.of("role", h.getRol(), "content", h.getContenido()));
                }
            }
        }

        return mensajes;
    }

    private List<String> mensajesPreviosDelCliente(ChatbotRequest request) {
        if (request.getHistorial() == null) return List.of();
        return request.getHistorial().stream()
                .filter(h -> "user".equals(h.getRol()))
                .map(ChatbotRequest.MensajeHistorial::getContenido)
                .toList();
    }
}
