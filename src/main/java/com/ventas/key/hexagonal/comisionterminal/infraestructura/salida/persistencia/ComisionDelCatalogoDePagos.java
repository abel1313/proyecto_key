package com.ventas.key.hexagonal.comisionterminal.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.comisionterminal.dominio.modelo.ComisionDeTerminal;
import com.ventas.key.mis.productos.entity.MesesIntereses;
import com.ventas.key.mis.productos.entity.PagosYMeses;

/**
 * [Hexagonal: Driven Adapter] Lee del catálogo de pagos (forma de pago, tarifa e IVA de la terminal) el porcentaje que se
 * queda la terminal, con la regla de {@link ComisionDeTerminal}. También trae esa misma regla escrita en SQL para los
 * reportes que la calculan en la consulta.
 */
public final class ComisionDelCatalogoDePagos {

    /**
     * Pesos que se queda la terminal de una venta, en SQL. Pide los alias de siempre: {@code v} = ventas, {@code tp} =
     * tipo_pago, {@code tt} = tarifa_terminal, {@code it} = iva_terminal. Las comparaciones de MySQL no distinguen
     * mayúsculas ni acentos.
     */
    public static final String PESOS_DE_LA_VENTA_SQL =
            "(CASE WHEN LOWER(TRIM(COALESCE(tp.forma_pago, ''))) = 'efectivo' "
                    + "OR LOWER(TRIM(COALESCE(tp.forma_pago, ''))) LIKE 'transferencia%' "
                    + "OR LOWER(TRIM(COALESCE(tp.forma_pago, ''))) LIKE 'trasferencia%' THEN 0 "
                    + "ELSE v.total_venta * COALESCE(tt.tarifa, 0) / 100.0 * (1 + COALESCE(it.iva, 0) / 100.0) END)";

    private ComisionDelCatalogoDePagos() {
    }

    /** Porcentaje del precio que se queda la terminal con esta forma de pago; 0 si no hay forma de pago. */
    public static double porcentajeDe(PagosYMeses formaDePago) {
        if (formaDePago == null) {
            return 0.0;
        }
        String nombre = formaDePago.getTipoPago() != null ? formaDePago.getTipoPago().getFormaPago() : null;
        MesesIntereses plan = formaDePago.getMesesIntereses();
        Double tarifa = plan != null && plan.getTarifaTerminal() != null ? plan.getTarifaTerminal().getTarifa() : null;
        Double iva = plan != null && plan.getIvaTerminal() != null ? plan.getIvaTerminal().getIva() : null;
        return ComisionDeTerminal.porcentajeDelPrecio(nombre, tarifa, iva);
    }
}
