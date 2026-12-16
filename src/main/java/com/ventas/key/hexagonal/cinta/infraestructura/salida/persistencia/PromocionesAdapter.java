package com.ventas.key.hexagonal.cinta.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.campana.dominio.modelo.Campana;
import com.ventas.key.hexagonal.campana.dominio.puerto.entrada.ConsultarCampanaActivaCasoUso;
import com.ventas.key.hexagonal.campana.dominio.puerto.salida.CampanasPort;
import com.ventas.key.hexagonal.cinta.dominio.modelo.ArticuloEnPromocion;
import com.ventas.key.hexagonal.cinta.dominio.modelo.PromocionParaLigar;
import com.ventas.key.hexagonal.cinta.dominio.modelo.PromocionVigente;
import com.ventas.key.hexagonal.cinta.dominio.modelo.TipoDePromocion;
import com.ventas.key.hexagonal.cinta.dominio.puerto.salida.PromocionesPort;
import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.GrupoPrecioCantidad;
import com.ventas.key.hexagonal.preciocantidad.dominio.puerto.salida.GruposDePrecioPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * [Hexagonal: Driven Adapter] Lee la campaña y los descuentos por cantidad con los puertos de sus propios módulos (no con sus tablas).
 * Si una de las dos partes falla (por ejemplo, la tabla aún no existe en un ambiente), la cinta sigue con las frases sueltas: una falla de
 * una promoción nunca tumba la cinta.
 */
@Slf4j
@Component
public class PromocionesAdapter implements PromocionesPort {

    private final ObjectProvider<ConsultarCampanaActivaCasoUso> campanaActiva;
    private final ObjectProvider<CampanasPort> campanas;
    private final ObjectProvider<GruposDePrecioPort> descuentos;
    private final Clock reloj = Clock.systemDefaultZone();

    public PromocionesAdapter(ObjectProvider<ConsultarCampanaActivaCasoUso> campanaActiva, ObjectProvider<CampanasPort> campanas,
                              ObjectProvider<GruposDePrecioPort> descuentos) {
        this.campanaActiva = campanaActiva;
        this.campanas = campanas;
        this.descuentos = descuentos;
    }

    @Override
    public Optional<PromocionVigente> campanaVigente() {
        ConsultarCampanaActivaCasoUso consulta = campanaActiva.getIfAvailable();
        if (consulta == null) {
            return Optional.empty();
        }
        try {
            return consulta.vigente().map(c -> new PromocionVigente(TipoDePromocion.CAMPANA, c.id(), c.fechaFin(), null, List.of()));
        } catch (RuntimeException e) {
            log.warn("La cinta no pudo leer la campaña activa; sigue sin ella: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public List<PromocionVigente> descuentosVigentes() {
        GruposDePrecioPort puerto = descuentos.getIfAvailable();
        if (puerto == null) {
            return List.of();
        }
        try {
            LocalDate hoy = LocalDate.now(reloj);
            return puerto.listar().stream()
                    .filter(g -> g.vigenteEn(hoy))
                    .map(PromocionesAdapter::comoPromocion)
                    .toList();
        } catch (RuntimeException e) {
            log.warn("La cinta no pudo leer los descuentos por cantidad; sigue sin ellos: {}", e.getMessage());
            return List.of();
        }
    }

    private static PromocionVigente comoPromocion(GrupoPrecioCantidad descuento) {
        List<ArticuloEnPromocion> articulos = descuento.miembros().stream()
                .map(m -> new ArticuloEnPromocion(m.nombre(), m.precioPromocion()))
                .sorted(Comparator.comparing(a -> a.nombre() == null ? "" : a.nombre(), String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new PromocionVigente(TipoDePromocion.DESCUENTO_POR_CANTIDAD, descuento.id(), descuento.fechaFin(), descuento.minimoPiezas(), articulos);
    }

    @Override
    public List<PromocionParaLigar> paraLigar() {
        LocalDate hoy = LocalDate.now(reloj);
        List<PromocionParaLigar> salida = new ArrayList<>();
        CampanasPort puertoDeCampanas = campanas.getIfAvailable();
        if (puertoDeCampanas != null) {
            Optional<Integer> idVigente = campanaVigente().map(PromocionVigente::id);
            for (Campana c : puertoDeCampanas.listar()) {
                salida.add(new PromocionParaLigar(TipoDePromocion.CAMPANA, c.id(), c.nombre(), idVigente.filter(id -> id.equals(c.id())).isPresent()));
            }
        }
        GruposDePrecioPort puertoDeDescuentos = descuentos.getIfAvailable();
        if (puertoDeDescuentos != null) {
            for (GrupoPrecioCantidad g : puertoDeDescuentos.listar()) {
                salida.add(new PromocionParaLigar(TipoDePromocion.DESCUENTO_POR_CANTIDAD, g.id(), g.nombre(), g.vigenteEn(hoy)));
            }
        }
        return salida;
    }

    @Override
    public boolean existeCampana(int id) {
        CampanasPort puerto = campanas.getIfAvailable();
        return puerto != null && puerto.buscar(id).isPresent();
    }

    @Override
    public boolean existeDescuento(int id) {
        GruposDePrecioPort puerto = descuentos.getIfAvailable();
        return puerto != null && puerto.buscar(id).isPresent();
    }
}
