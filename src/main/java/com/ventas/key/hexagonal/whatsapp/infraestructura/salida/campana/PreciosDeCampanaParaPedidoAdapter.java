package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.campana;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.AvanceDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.InfoDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PreciosDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CampanaParaElBotPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.ClientesWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.PreciosDeCampanaParaPedidoPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Arma los precios de campaña de un cliente con los mismos datos que usa el bot al hablar de la campaña. Si algo falla, vacío (se cobra el precio de venta). */
public class PreciosDeCampanaParaPedidoAdapter implements PreciosDeCampanaParaPedidoPort {

    private static final Logger log = LoggerFactory.getLogger(PreciosDeCampanaParaPedidoAdapter.class);

    private final CampanaParaElBotPort campana;
    private final ClientesWhatsappPort clientes;

    public PreciosDeCampanaParaPedidoAdapter(CampanaParaElBotPort campana, ClientesWhatsappPort clientes) {
        this.campana = campana;
        this.clientes = clientes;
    }

    @Override
    public Optional<PreciosDeCampana> para(long clienteId) {
        try {
            Optional<InfoDeCampana> info = campana.vigente();
            if (info.isEmpty()) {
                return Optional.empty();
            }
            Map<String, Double> precios = new HashMap<>();
            for (InfoDeCampana.JugueteDeCampana j : info.get().juguetes()) {
                if (j.codigoBarras() != null && j.precioCampana() != null) {
                    precios.put(PreciosDeCampana.normalizar(j.codigoBarras()), j.precioCampana().doubleValue());
                }
            }
            Optional<AvanceDeCampana> avance = clientes.porId(clienteId).flatMap(c -> campana.avanceDe(c.telefono()));
            BigDecimal meta = info.get().meta() == null ? BigDecimal.ZERO : info.get().meta();
            // «cumplio» aquí es solo con lo ya pagado; el bot lo vuelve a calcular con lo que lleva en el carrito (PreciosDeCampana.cumplioCon).
            return Optional.of(new PreciosDeCampana(avance.map(AvanceDeCampana::cumplio).orElse(false), meta, precios,
                    avance.map(AvanceDeCampana::acumulado).orElse(BigDecimal.ZERO)));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudieron leer los precios de campaña ({}); se muestra el precio de venta", clienteId, e.toString());
            return Optional.empty();
        }
    }
}
