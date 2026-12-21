package com.ventas.key.hexagonal.cinta.dominio.puerto.salida;

import com.ventas.key.hexagonal.cinta.dominio.modelo.PromocionParaLigar;
import com.ventas.key.hexagonal.cinta.dominio.modelo.PromocionVigente;

import java.util.List;
import java.util.Optional;

/** Lo que la cinta necesita saber de las campañas y de los descuentos por cantidad, sin conocer sus tablas. */
public interface PromocionesPort {

    /** La campaña que vale hoy, si hay. */
    Optional<PromocionVigente> campanaVigente();

    /** Los descuentos por cantidad que valen hoy (encendidos y dentro de sus fechas). */
    List<PromocionVigente> descuentosVigentes();

    /** Todas las campañas y descuentos, para elegir al ligar una frase (pantalla del administrador). */
    List<PromocionParaLigar> paraLigar();

    boolean existeCampana(int id);

    boolean existeDescuento(int id);
}
