package com.ventas.key.hexagonal.cinta.dominio.puerto.salida;

import com.ventas.key.hexagonal.cinta.dominio.modelo.FraseDeCinta;

import java.util.List;

public interface FrasesDeCintaPort {

    /** Las frases encendidas, en su orden (las apagadas no salen nunca en la cinta). */
    List<FraseDeCinta> encendidas();
}
