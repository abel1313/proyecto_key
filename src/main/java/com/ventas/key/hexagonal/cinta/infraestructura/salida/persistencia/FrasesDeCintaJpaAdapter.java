package com.ventas.key.hexagonal.cinta.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.cinta.dominio.modelo.FraseDeCinta;
import com.ventas.key.hexagonal.cinta.dominio.modelo.LigaDeFrase;
import com.ventas.key.hexagonal.cinta.dominio.puerto.salida.FrasesDeCintaPort;
import com.ventas.key.mis.productos.entity.CintaPromocion;
import com.ventas.key.mis.productos.service.CintaPromocionServiceImpl;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * [Hexagonal: Driven Adapter] Las frases encendidas salen del servicio de siempre ({@code CintaPromocionServiceImpl.obtenerActivos()}),
 * que ya está en caché y se limpia al guardar o borrar una frase. Así la cinta no le pega a la base en cada visita.
 */
@Component
public class FrasesDeCintaJpaAdapter implements FrasesDeCintaPort {

    private final CintaPromocionServiceImpl frasesGuardadas;

    public FrasesDeCintaJpaAdapter(@Lazy CintaPromocionServiceImpl frasesGuardadas) {
        this.frasesGuardadas = frasesGuardadas;
    }

    @Override
    public List<FraseDeCinta> encendidas() {
        return frasesGuardadas.obtenerActivos().stream().map(FrasesDeCintaJpaAdapter::aDominio).toList();
    }

    /** Para guardar: aquí una fila con las dos ligas SÍ es error (lo lanza {@link LigaDeFrase#desdeColumnas}). */
    public static FraseDeCinta aDominioParaGuardar(CintaPromocion fila) {
        LigaDeFrase liga = LigaDeFrase.desdeColumnas(fila.getCampanaId(), fila.getDescuentoPorCantidadId());
        return new FraseDeCinta(fila.getId(), fila.getTexto(), Boolean.TRUE.equals(fila.getActivo()),
                fila.getOrden() == null ? 0 : fila.getOrden(), fila.getExplicacion(), liga);
    }

    /** Una fila vieja con las dos ligas (no debería haber) se trata como sin liga en vez de tumbar la cinta. */
    public static FraseDeCinta aDominio(CintaPromocion fila) {
        LigaDeFrase liga;
        try {
            liga = LigaDeFrase.desdeColumnas(fila.getCampanaId(), fila.getDescuentoPorCantidadId());
        } catch (RuntimeException e) {
            liga = LigaDeFrase.NINGUNA;
        }
        return new FraseDeCinta(fila.getId(), fila.getTexto(), Boolean.TRUE.equals(fila.getActivo()),
                fila.getOrden() == null ? 0 : fila.getOrden(), fila.getExplicacion(), liga);
    }
}
