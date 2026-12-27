package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.correo;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.HorarioDeAtencion;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MotivoDeEscalada;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.AvisoAlAdministradorPort;
import com.ventas.key.mis.productos.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Manda el aviso al correo del administrador ({@code chat.admin-email}, variable {@code CHAT_ADMIN_EMAIL}, el mismo
 * que usa el chat en vivo). Lo que escribió el cliente va escapado: es texto de un tercero dentro de un HTML.
 *
 * <p>[Hexagonal: Driven Adapter] [Clean: Gateway]</p>
 */
@Component
public class AvisoAdministradorCorreoAdapter implements AvisoAlAdministradorPort {

    private static final Logger log = LoggerFactory.getLogger(AvisoAdministradorCorreoAdapter.class);
    private static final int MAX_MENSAJE = 300;

    private final EmailService correo;
    private final String destinatario;
    /**
     * El correo NO se manda en el hilo que procesa el mensaje: un SMTP lento no debe retener el candado del número
     * ni llenar la cola del webhook (hallazgo del revisor, 2026-11-27). Un solo hilo y una cola corta: si se llena,
     * se descarta el aviso (la conversación ya quedó marcada en la pantalla).
     */
    private final ThreadPoolExecutor ejecutor = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(50), r -> {
                Thread t = new Thread(r, "whatsapp-aviso-correo");
                t.setDaemon(true);
                return t;
            });

    public AvisoAdministradorCorreoAdapter(EmailService correo, @Value("${whatsapp.aviso-email:${chat.admin-email:}}") String destinatario) {
        this.correo = correo;
        this.destinatario = destinatario;
    }

    @Override
    public void conversacionNecesitaPersona(String telefono, String nombre, String ultimoMensaje, MotivoDeEscalada motivo) {
        if (destinatario == null || destinatario.isBlank()) {
            log.warn("WhatsApp: no hay correo de administrador configurado (chat.admin-email), no se manda el aviso");
            return;
        }
        String quien = nombre == null || nombre.isBlank() ? "Un cliente" : nombre;
        String html = "<p><strong>" + esc(quien) + "</strong> (+" + esc(telefono) + ") necesita a una persona por WhatsApp.</p>"
                + "<p><strong>Cuándo:</strong> " + cuando() + ".</p>"
                + "<p><strong>Motivo:</strong> " + esc(motivo.descripcion()) + ".</p>"
                + "<p><strong>Su último mensaje:</strong><br>" + esc(recortar(ultimoMensaje)) + "</p>"
                + "<p>Contéstale desde <strong>Mensajes de clientes → WhatsApp</strong>.</p>";
        String asunto = "WhatsApp: " + paraAsunto(quien) + " necesita a una persona";
        try {
            ejecutor.execute(() -> enviar(asunto, html));
        } catch (RejectedExecutionException e) {
            log.warn("WhatsApp: la cola de avisos por correo está llena, no se manda este aviso (la conversación sí quedó marcada)");
        }
    }

    @Override
    public void clienteLlegoAlLimiteDelDia(String telefono, String nombre, String ultimoMensaje, int limiteDiario) {
        clienteLlegoAlLimiteDelDia(telefono, nombre, ultimoMensaje, limiteDiario, false);
    }

    @Override
    public void clienteLlegoAlLimiteDelDia(String telefono, String nombre, String ultimoMensaje, int limiteDiario, boolean conVentaEnCurso) {
        if (destinatario == null || destinatario.isBlank()) {
            log.warn("WhatsApp: no hay correo de administrador configurado (chat.admin-email), no se manda el aviso del límite diario");
            return;
        }
        String quien = nombre == null || nombre.isBlank() ? "Un cliente" : nombre;
        String html = "<p><strong>" + esc(quien) + "</strong> (+" + esc(telefono) + ") ya usó sus " + limiteDiario
                + " mensajes de hoy con el asistente de WhatsApp y volvió a escribir.</p>"
                + "<p><strong>Cuándo:</strong> " + cuando() + ".</p>"
                + (conVentaEnCurso
                        ? "<p><strong>Venía en medio de una compra</strong> (tenía artículos en su pedido o iba dando sus datos): retómala tú para no perder la venta.</p>"
                        : "")
                + "<p>El asistente <strong>ya no le contesta</strong> hasta mañana. Si no es spam, atiéndelo tú.</p>"
                + "<p><strong>Su último mensaje:</strong><br>" + esc(recortar(ultimoMensaje)) + "</p>"
                + "<p>Contéstale desde <strong>Mensajes de clientes → WhatsApp</strong>.</p>";
        String asunto = "WhatsApp: " + paraAsunto(quien) + " llegó al límite de mensajes de hoy";
        try {
            ejecutor.execute(() -> enviar(asunto, html));
        } catch (RejectedExecutionException e) {
            log.warn("WhatsApp: la cola de avisos por correo está llena, no se manda el aviso del límite diario (la conversación sí quedó marcada)");
        }
    }

    @Override
    public void mensajeDeNumeroNoDePrueba(String telefono, String nombre, String mensaje) {
        if (destinatario == null || destinatario.isBlank()) {
            log.warn("WhatsApp: no hay correo de administrador configurado, no se manda el aviso de número ajeno al modo de prueba");
            return;
        }
        String quien = nombre == null || nombre.isBlank() ? "Alguien" : nombre;
        String html = "<p><strong>" + esc(quien) + "</strong> (+" + esc(telefono) + ") escribió por WhatsApp.</p>"
                + "<p><strong>Cuándo:</strong> " + cuando() + ".</p>"
                + "<p>El asistente está en <strong>modo de prueba</strong>: solo lo saludó y no le contesta más. Atiéndelo tú.</p>"
                + "<p><strong>Su mensaje:</strong><br>" + esc(recortar(mensaje)) + "</p>"
                + "<p>Contéstale desde <strong>Mensajes de clientes → WhatsApp</strong>.</p>";
        String asunto = "WhatsApp: " + paraAsunto(quien) + " escribió (modo de prueba)";
        try {
            ejecutor.execute(() -> enviar(asunto, html));
        } catch (RejectedExecutionException e) {
            log.warn("WhatsApp: la cola de avisos por correo está llena, no se manda el aviso (la conversación sí quedó marcada)");
        }
    }

    private static final DateTimeFormatter CUANDO = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy, HH:mm", new Locale("es", "MX"));

    /** La fecha y hora del aviso en la hora del local (Ciudad de México), no en UTC. */
    static String cuando() {
        return CUANDO.format(Instant.now().atZone(HorarioDeAtencion.ZONA_DEL_NEGOCIO)) + " (hora del local)";
    }

    private void enviar(String asunto, String html) {
        try {
            if (correo.enviarTicket(destinatario, asunto, html)) {
                log.info("WhatsApp: correo de aviso al administrador enviado a {}", enmascarar(destinatario));
            } else {
                log.error("WhatsApp: el correo de aviso al administrador NO salió hacia {} (la conversación sí quedó marcada)", enmascarar(destinatario));
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp: falló el correo de aviso al administrador ({})", e.toString());
        }
    }

    private static String enmascarar(String correo) {
        int arroba = correo == null ? -1 : correo.indexOf('@');
        return arroba <= 1 ? "***" : correo.charAt(0) + "***" + correo.substring(arroba);
    }

    /** El nombre lo escribe el propio cliente en su perfil de WhatsApp: sin saltos de línea ni caracteres raros, y corto. */
    static String paraAsunto(String nombre) {
        String limpio = nombre.replaceAll("[\\p{Cntrl}\\r\\n]+", " ").trim();
        return limpio.length() > 60 ? limpio.substring(0, 60) + "…" : limpio;
    }

    private static String recortar(String t) {
        if (t == null) {
            return "(sin texto)";
        }
        String limpio = t.replaceAll("\\s+", " ").trim();
        return limpio.length() > MAX_MENSAJE ? limpio.substring(0, MAX_MENSAJE) + "…" : limpio;
    }

    private static String esc(String t) {
        return HtmlUtils.htmlEscape(t == null ? "" : t);
    }
}
