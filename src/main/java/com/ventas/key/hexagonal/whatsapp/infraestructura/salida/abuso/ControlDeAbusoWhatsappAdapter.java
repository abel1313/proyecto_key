package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.abuso;

import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.ControlDeAbusoWhatsappPort;
import com.ventas.key.mis.productos.chatbot.ChatbotBlockService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bloqueos y cooldown del chat del sitio y los bots de redes (con la clave "whatsapp:" + número), más un tope de
 * mensajes PROPIO de WhatsApp: {@code whatsapp.bot.max-mensajes-por-dia} (20) por número y por ventana de 12 h; si el
 * cliente tuvo una venta en curso, aplica {@code whatsapp.bot.max-mensajes-con-venta} (40). El
 * contador se reinicia solo a las 00:00 y no bloquea a nadie: cuando se acaba, el bot deja de contestar hasta el día
 * siguiente y se avisa al administrador una vez. El límite por hora (200) del sitio y de Facebook/Instagram no se toca.
 *
 * <p>Los contadores viven en memoria: si el servidor se reinicia, el día vuelve a empezar (mismo criterio que el resto
 * de los bloqueos).</p>
 *
 * <p>[Hexagonal: Driven Adapter] [Clean: Gateway]</p>
 */
@Component
public class ControlDeAbusoWhatsappAdapter implements ControlDeAbusoWhatsappPort {

    static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");

    private final ChatbotBlockService bloqueos;
    private final int maxMensajesPorDia;
    private final int maxMensajesConVenta;
    private final Clock reloj;
    private final Map<String, DiaDeUnNumero> hoy = new ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public ControlDeAbusoWhatsappAdapter(ChatbotBlockService bloqueos,
                                         @Value("${whatsapp.bot.max-mensajes-por-dia:20}") int maxMensajesPorDia,
                                         @Value("${whatsapp.bot.max-mensajes-con-venta:40}") int maxMensajesConVenta) {
        this(bloqueos, maxMensajesPorDia, maxMensajesConVenta, Clock.system(MEXICO));
    }

    ControlDeAbusoWhatsappAdapter(ChatbotBlockService bloqueos, int maxMensajesPorDia, int maxMensajesConVenta, Clock reloj) {
        this.bloqueos = bloqueos;
        this.maxMensajesPorDia = maxMensajesPorDia;
        // Con venta nunca es MENOS que sin venta (si alguien configura al revés, se respeta el tope sin venta).
        this.maxMensajesConVenta = Math.max(maxMensajesPorDia, maxMensajesConVenta);
        this.reloj = reloj;
    }

    @Override
    public boolean bloqueado(String clave) {
        return bloqueos.estaBloqueado(clave) || bloqueos.estaCooldown(clave);
    }

    @Override
    public String motivoDelBloqueo(String clave) {
        // Primero cuál de los dos: estaBloqueado() limpia un bloqueo vencido y segundosRestantes() le da prioridad al bloqueo.
        if (bloqueos.estaBloqueado(clave)) {
            long faltan = bloqueos.segundosRestantes(clave);
            return "bloqueo_30h(faltan " + (faltan / 3600) + " h " + (faltan % 3600 / 60) + " min)";
        }
        if (bloqueos.estaCooldown(clave)) {
            return "cooldown_45s(faltan " + bloqueos.segundosRestantes(clave) + " s)";
        }
        return "sin_bloqueo";
    }

    @Override
    public boolean limiteExcedido(String clave) {
        DiaDeUnNumero d = hoy.get(clave);
        return d != null && vigente(d) && d.mensajes >= topeDe(d);
    }

    @Override
    public boolean limiteExcedido(String clave, boolean conVentaEnCurso) {
        if (conVentaEnCurso) {
            DiaDeUnNumero d = hoy.computeIfAbsent(clave, k -> new DiaDeUnNumero(hoy()));
            synchronized (d) {
                reiniciarSiEsOtroDia(clave, d);
                hoy.get(clave).tuvoVenta = true;
            }
        }
        return limiteExcedido(clave);
    }

    @Override
    public int limiteDiario() {
        return maxMensajesPorDia;
    }

    @Override
    public int limiteDiario(String clave) {
        DiaDeUnNumero d = hoy.get(clave);
        return d == null || !vigente(d) ? maxMensajesPorDia : topeDe(d);
    }

    @Override
    public boolean tuvoVentaEnCurso(String clave) {
        DiaDeUnNumero d = hoy.get(clave);
        return d != null && vigente(d) && d.tuvoVenta;
    }

    private int topeDe(DiaDeUnNumero d) {
        return d.tuvoVenta ? maxMensajesConVenta : maxMensajesPorDia;
    }

    @Override
    public boolean primerAvisoDeLimiteDelDia(String clave) {
        DiaDeUnNumero d = hoy.computeIfAbsent(clave, k -> new DiaDeUnNumero(hoy()));
        synchronized (d) {
            reiniciarSiEsOtroDia(clave, d);
            DiaDeUnNumero actual = hoy.get(clave);
            if (actual.avisado) {
                return false;
            }
            actual.avisado = true;
            return true;
        }
    }

    @Override
    public void registrarMensaje(String clave) {
        DiaDeUnNumero d = hoy.computeIfAbsent(clave, k -> new DiaDeUnNumero(hoy()));
        synchronized (d) {
            reiniciarSiEsOtroDia(clave, d);
            hoy.get(clave).mensajes++;
        }
    }

    @Override
    public void registrarNoEntendido(String clave) {
        bloqueos.registrarFarewell(clave);
    }

    @Override
    public void registrarEntendido(String clave) {
        bloqueos.registrarMensajeNormal(clave);
    }

    /** La ventana del tope es de 12 horas desde el primer mensaje (ya no el día calendario de México). */
    static final Duration VENTANA = Duration.ofHours(12);

    private Instant hoy() {
        return reloj.instant();
    }

    private boolean vigente(DiaDeUnNumero d) {
        return hoy().isBefore(d.dia.plus(VENTANA));
    }

    private void reiniciarSiEsOtroDia(String clave, DiaDeUnNumero d) {
        if (!vigente(d)) {
            hoy.put(clave, new DiaDeUnNumero(hoy()));
        }
    }

    private static final class DiaDeUnNumero {
        final Instant dia;
        int mensajes;
        boolean avisado;
        /** Tuvo una venta en curso en esta ventana de 12 h: aplica el tope más alto. */
        boolean tuvoVenta;

        DiaDeUnNumero(Instant dia) {
            this.dia = dia;
        }
    }
}
