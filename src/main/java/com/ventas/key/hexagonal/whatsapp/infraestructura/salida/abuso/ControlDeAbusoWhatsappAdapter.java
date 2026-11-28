package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.abuso;

import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.ControlDeAbusoWhatsappPort;
import com.ventas.key.mis.productos.chatbot.ChatbotBlockService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bloqueos y cooldown del chat del sitio y los bots de redes (con la clave "whatsapp:" + número), más un tope de
 * mensajes PROPIO de WhatsApp: {@code whatsapp.bot.max-mensajes-por-dia} (20) por número y por DÍA de México. El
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
    private final Clock reloj;
    private final Map<String, DiaDeUnNumero> hoy = new ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public ControlDeAbusoWhatsappAdapter(ChatbotBlockService bloqueos,
                                         @Value("${whatsapp.bot.max-mensajes-por-dia:20}") int maxMensajesPorDia) {
        this(bloqueos, maxMensajesPorDia, Clock.system(MEXICO));
    }

    ControlDeAbusoWhatsappAdapter(ChatbotBlockService bloqueos, int maxMensajesPorDia, Clock reloj) {
        this.bloqueos = bloqueos;
        this.maxMensajesPorDia = maxMensajesPorDia;
        this.reloj = reloj;
    }

    @Override
    public boolean bloqueado(String clave) {
        return bloqueos.estaBloqueado(clave) || bloqueos.estaCooldown(clave);
    }

    @Override
    public boolean limiteExcedido(String clave) {
        DiaDeUnNumero d = hoy.get(clave);
        return d != null && d.dia.equals(hoy()) && d.mensajes >= maxMensajesPorDia;
    }

    @Override
    public int limiteDiario() {
        return maxMensajesPorDia;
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

    private LocalDate hoy() {
        return LocalDate.now(reloj);
    }

    private void reiniciarSiEsOtroDia(String clave, DiaDeUnNumero d) {
        if (!d.dia.equals(hoy())) {
            hoy.put(clave, new DiaDeUnNumero(hoy()));
        }
    }

    private static final class DiaDeUnNumero {
        final LocalDate dia;
        int mensajes;
        boolean avisado;

        DiaDeUnNumero(LocalDate dia) {
            this.dia = dia;
        }
    }
}
