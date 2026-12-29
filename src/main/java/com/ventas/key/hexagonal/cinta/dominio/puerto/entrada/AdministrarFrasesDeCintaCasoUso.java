package com.ventas.key.hexagonal.cinta.dominio.puerto.entrada;

import com.ventas.key.hexagonal.cinta.dominio.modelo.FraseDeCinta;
import com.ventas.key.hexagonal.cinta.dominio.modelo.PromocionParaLigar;

import java.util.List;

public interface AdministrarFrasesDeCintaCasoUso {

    /** Revisa una frase antes de guardarla: textos sin código, sin «grupo» en un descuento, y que la promoción ligada exista. */
    void exigirQueSePuedaGuardar(FraseDeCinta frase);

    /** Las campañas y descuentos que se pueden ligar a una frase. */
    List<PromocionParaLigar> promocionesParaLigar();
}
