package com.ventas.key.hexagonal.catalogopagos.dominio.puerto.entrada;

import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.CatalogoDePagos;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.PlanDePago;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.Porcentaje;

/**
 * [Hexagonal: Driving Port] [Clean: Use Case Input Boundary] La sección «Comisiones, IVA y meses» de «⚙️ Reglas del
 * negocio». No se borra nada: las ventas viejas apuntan a estas filas.
 */
public interface CatalogoDePagosCasoUso {

    CatalogoDePagos ver();

    Porcentaje cambiarTarifa(int tarifaId, Double valor, String descripcion);

    Porcentaje agregarTarifa(Double valor, String descripcion);

    Porcentaje cambiarIva(int ivaId, Double valor, String descripcion);

    Porcentaje agregarIva(Double valor, String descripcion);

    PlanDePago cambiarPlan(int planId, Integer pagos, String descripcion, Integer tarifaId, Integer ivaId);

    /** Crea el plan y lo enlaza a la forma de pago (queda como opción para cobrar). */
    PlanDePago agregarPlan(int formaDePagoId, Integer pagos, String descripcion, Integer tarifaId, Integer ivaId);
}
