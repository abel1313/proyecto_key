package com.ventas.key.hexagonal.cinta.aplicacion.servicio;

import com.ventas.key.hexagonal.cinta.dominio.modelo.FraseDeCinta;
import com.ventas.key.hexagonal.cinta.dominio.modelo.FraseVisible;
import com.ventas.key.hexagonal.cinta.dominio.modelo.PromocionVigente;
import com.ventas.key.hexagonal.cinta.dominio.modelo.ReglasDeLaCinta;
import com.ventas.key.hexagonal.cinta.dominio.modelo.TipoDePromocion;
import com.ventas.key.hexagonal.cinta.dominio.puerto.entrada.ConsultarCintaVisibleCasoUso;
import com.ventas.key.hexagonal.cinta.dominio.puerto.salida.FrasesDeCintaPort;
import com.ventas.key.hexagonal.cinta.dominio.puerto.salida.PromocionesPort;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * [Hexagonal: Application] Java puro. Arma la cinta del día. Solo consulta la campaña o los descuentos si alguna frase está ligada a ellos:
 * con frases sueltas (lo normal) no cuesta ni una consulta de más.
 */
public class ConsultarCintaVisibleService implements ConsultarCintaVisibleCasoUso {

    private final FrasesDeCintaPort frases;
    private final PromocionesPort promociones;

    public ConsultarCintaVisibleService(FrasesDeCintaPort frases, PromocionesPort promociones) {
        this.frases = frases;
        this.promociones = promociones;
    }

    @Override
    public List<FraseVisible> visibles() {
        List<FraseDeCinta> encendidas = frases.encendidas();
        boolean hayLigadasACampana = encendidas.stream().anyMatch(f -> f.liga().tipo() == TipoDePromocion.CAMPANA);
        boolean hayLigadasADescuento = encendidas.stream().anyMatch(f -> f.liga().esDescuentoPorCantidad());
        Optional<PromocionVigente> campana = hayLigadasACampana ? promociones.campanaVigente() : Optional.empty();
        Map<Integer, PromocionVigente> descuentos = new LinkedHashMap<>();
        if (hayLigadasADescuento) {
            promociones.descuentosVigentes().forEach(d -> descuentos.put(d.id(), d));
        }
        return ReglasDeLaCinta.visibles(encendidas, campana, descuentos);
    }
}
