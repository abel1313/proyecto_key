package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.campana;

import com.ventas.key.hexagonal.campana.dominio.modelo.Campana;
import com.ventas.key.hexagonal.campana.dominio.modelo.ContactoCliente;
import com.ventas.key.hexagonal.campana.dominio.modelo.ReglasCampana;
import com.ventas.key.hexagonal.campana.dominio.modelo.VerificacionDeCodigo;
import com.ventas.key.hexagonal.campana.dominio.puerto.entrada.ConsultarCampanaActivaCasoUso;
import com.ventas.key.hexagonal.campana.dominio.puerto.entrada.ParticiparEnCampanaCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.AvanceDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.InfoDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CampanaParaElBotPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Lee del dominio {@code hexagonal/campana} (por sus casos de uso, sin tocar sus tablas) la campaña vigente y el avance del número
 * que escribe. Si el dominio de campañas no está disponible (sin migración) o algo falla, responde vacío: el bot sigue sin campaña.
 *
 * <p>[Hexagonal: Driven Adapter] [Clean: Gateway]</p>
 */
@Component
public class CampanaParaElBotAdapter implements CampanaParaElBotPort {

    private static final Logger log = LoggerFactory.getLogger(CampanaParaElBotAdapter.class);

    private final ObjectProvider<ConsultarCampanaActivaCasoUso> activa;
    private final ObjectProvider<ParticiparEnCampanaCasoUso> participar;

    public CampanaParaElBotAdapter(ObjectProvider<ConsultarCampanaActivaCasoUso> activa,
                                   ObjectProvider<ParticiparEnCampanaCasoUso> participar) {
        this.activa = activa;
        this.participar = participar;
    }

    @Override
    public Optional<InfoDeCampana> vigente() {
        ConsultarCampanaActivaCasoUso c = activa.getIfAvailable();
        if (c == null) {
            // No es «no hay campaña»: el dominio de campañas no está disponible (sin migración o desarmado). Quien llama lo distingue.
            throw new IllegalStateException("El dominio de campañas no está disponible");
        }
        return c.vigente().map(CampanaParaElBotAdapter::aInfo);
    }

    @Override
    public Optional<AvanceDeCampana> avanceDe(String telefonoWhatsapp) {
        try {
            ParticiparEnCampanaCasoUso p = participar.getIfAvailable();
            ConsultarCampanaActivaCasoUso c = activa.getIfAvailable();
            if (p == null || c == null) {
                return Optional.empty();
            }
            Optional<Campana> vigente = c.vigente();
            if (vigente.isEmpty()) {
                return Optional.empty();
            }
            // El número del propio cliente (Meta lo garantiza) es la validación. Sin nombre ni correo: no se pide nada más.
            ContactoCliente contacto = new ContactoCliente("", null, telefonoWhatsapp);
            if (!contacto.tieneDatos()) {
                return Optional.of(new AvanceDeCampana(false, BigDecimal.ZERO, vigente.get().metaMonto(), false));
            }
            VerificacionDeCodigo v = p.acumuladoDelCliente("whatsapp:" + contacto.telefono(), contacto);
            boolean reconocido = v.estado() == VerificacionDeCodigo.Estado.OK;
            BigDecimal acumulado = reconocido && v.acumulado() != null ? v.acumulado() : BigDecimal.ZERO;
            boolean cumplio = reconocido && ReglasCampana.califica(acumulado, BigDecimal.ZERO, v.meta(), false);
            return Optional.of(new AvanceDeCampana(reconocido, acumulado, v.meta(), cumplio));
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo leer el avance de campaña ({})", e.toString());
            return Optional.empty();
        }
    }

    private static InfoDeCampana aInfo(Campana c) {
        return new InfoDeCampana(c.nombre(), c.fechaInicio(), c.fechaFin(), c.metaMonto(),
                c.precios().stream().map(p -> new InfoDeCampana.JugueteDeCampana(p.nombre(), p.precioVenta(), p.precio(), p.codigoBarras())).toList(),
                c.descripcion());
    }
}
