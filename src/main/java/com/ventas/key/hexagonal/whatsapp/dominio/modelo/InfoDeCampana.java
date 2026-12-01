package com.ventas.key.hexagonal.whatsapp.dominio.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * La campaña vigente tal como la necesita explicar el bot (regla R25). Solo lectura: el precio de campaña y la meta salen de la base.
 *
 * @param meta 0 = la campaña no tiene meta
 */
public record InfoDeCampana(String nombre, LocalDate inicio, LocalDate fin, BigDecimal meta, List<JugueteDeCampana> juguetes,
                            String descripcion) {

    /** Sin descripción del dueño. */
    public InfoDeCampana(String nombre, LocalDate inicio, LocalDate fin, BigDecimal meta, List<JugueteDeCampana> juguetes) {
        this(nombre, inicio, fin, meta, juguetes, null);
    }

    public InfoDeCampana {
        juguetes = juguetes == null ? List.of() : List.copyOf(juguetes);
    }

    /** @param precioVenta el precio normal (null si no se pudo leer); {@code codigoBarras} puede ser null */
    public record JugueteDeCampana(String nombre, Double precioVenta, BigDecimal precioCampana, String codigoBarras) {

        public JugueteDeCampana(String nombre, Double precioVenta, BigDecimal precioCampana) {
            this(nombre, precioVenta, precioCampana, null);
        }
    }
}
