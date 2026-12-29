package com.ventas.key.hexagonal.catalogopagos.dominio.puerto.salida;

import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.CatalogoDePagos;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.PlanDePago;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.Porcentaje;

/**
 * [Hexagonal: Driven Port] [Clean: Interface Adapter — Gateway] Tablas tipo_pago, tarifa_terminal, iva_terminal,
 * meses_intereses y pagos_y_meses.
 */
public interface CatalogoDePagosPort {

    CatalogoDePagos leer();

    boolean existeTarifa(int tarifaId);

    boolean existeIva(int ivaId);

    boolean existePlan(int planId);

    boolean existeFormaDePago(int formaDePagoId);

    /** Con id: cambia esa fila. Sin id: crea una. Devuelve como quedó. */
    Porcentaje guardarTarifa(Porcentaje tarifa);

    Porcentaje guardarIva(Porcentaje iva);

    PlanDePago guardarPlan(PlanDePago plan);

    /** Enlaza el plan con la forma de pago (y la combinación forma-tarifa-IVA que usa la venta, si falta). */
    void enlazar(int formaDePagoId, PlanDePago plan);
}
