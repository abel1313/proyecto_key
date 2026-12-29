package com.ventas.key.hexagonal.cinta.dominio.puerto.entrada;

import com.ventas.key.hexagonal.cinta.dominio.modelo.FraseVisible;

import java.util.List;

public interface ConsultarCintaVisibleCasoUso {

    /** Lo que corre hoy en la cinta de la tienda (público). */
    List<FraseVisible> visibles();
}
