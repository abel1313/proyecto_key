package com.ventas.key.hexagonal.cinta.aplicacion.servicio;

import com.ventas.key.hexagonal.cinta.dominio.excepcion.FraseDeCintaInvalidaException;
import com.ventas.key.hexagonal.cinta.dominio.modelo.FraseDeCinta;
import com.ventas.key.hexagonal.cinta.dominio.modelo.LigaDeFrase;
import com.ventas.key.hexagonal.cinta.dominio.modelo.PromocionParaLigar;
import com.ventas.key.hexagonal.cinta.dominio.modelo.ReglasDeLaCinta;
import com.ventas.key.hexagonal.cinta.dominio.modelo.TipoDePromocion;
import com.ventas.key.hexagonal.cinta.dominio.puerto.entrada.AdministrarFrasesDeCintaCasoUso;
import com.ventas.key.hexagonal.cinta.dominio.puerto.salida.PromocionesPort;

import java.util.List;

/** [Hexagonal: Application] Java puro. Revisa una frase antes de guardarla y ofrece las promociones que se le pueden ligar. */
public class AdministrarFrasesDeCintaService implements AdministrarFrasesDeCintaCasoUso {

    private final PromocionesPort promociones;

    public AdministrarFrasesDeCintaService(PromocionesPort promociones) {
        this.promociones = promociones;
    }

    @Override
    public void exigirQueSePuedaGuardar(FraseDeCinta frase) {
        ReglasDeLaCinta.exigirFraseValida(frase);
        LigaDeFrase liga = frase.liga();
        if (!liga.estaLigada()) {
            return;
        }
        boolean existe = liga.tipo() == TipoDePromocion.CAMPANA
                ? promociones.existeCampana(liga.promocionId())
                : promociones.existeDescuento(liga.promocionId());
        if (!existe) {
            throw new FraseDeCintaInvalidaException(liga.tipo() == TipoDePromocion.CAMPANA
                    ? "La campaña elegida ya no existe. Elige otra o quita la liga."
                    : "El descuento por cantidad elegido ya no existe. Elige otro o quita la liga.");
        }
    }

    @Override
    public List<PromocionParaLigar> promocionesParaLigar() {
        return promociones.paraLigar();
    }
}
