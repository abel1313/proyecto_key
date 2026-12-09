package com.ventas.key.hexagonal.whatsapp.infraestructura.simulador;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.Telefonos;

/** Los números ficticios del simulador: 10 dígitos que empiezan con 5500000 (ej. 5215500000101). Ningún cliente real los tiene. */
public final class NumerosSimulados {

    private static final String PREFIJO = "5500000";

    private NumerosSimulados() {
    }

    public static boolean esSimulado(String telefono) {
        String diez = Telefonos.diezDigitos(telefono);
        return diez != null && diez.startsWith(PREFIJO);
    }
}
