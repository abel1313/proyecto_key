package com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada;

import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaConValor;
import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaDelNegocio;

import java.util.List;
import java.util.Map;

/**
 * [Hexagonal: Driving Port] [Clean: Use Case Input Boundary]
 *
 * <p>Lo que usa el resto de la app para leer una regla. Nunca falla: si la tabla no existe todavía o la base no
 * contesta, devuelve el valor de fábrica (RN5), así un scheduler o una venta no se caen por esto.
 */
public interface ConsultarReglasCasoUso {

    int entero(ReglaDelNegocio regla);

    boolean siNo(ReglaDelNegocio regla);

    String texto(ReglaDelNegocio regla);

    /** Todas, en el orden en que se muestran en la pantalla. */
    List<ReglaConValor> todas();

    /** RN6: solo las públicas, clave → valor, para el front sin sesión. */
    Map<String, String> publicas();
}
