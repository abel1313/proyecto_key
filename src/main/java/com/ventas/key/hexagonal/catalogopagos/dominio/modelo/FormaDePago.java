package com.ventas.key.hexagonal.catalogopagos.dominio.modelo;

import java.util.List;

/**
 * [Hexagonal: Domain] [Clean: Entity] Una forma de pago (efectivo, tarjeta…) con sus planes. {@code planes} trae, para
 * cada plan, el id con que la venta lo guarda ({@code pagos_y_meses.id}).
 */
public record FormaDePago(int id, String nombre, List<PlanDeLaForma> planes) {

    public record PlanDeLaForma(int opcionId, PlanDePago plan) {
    }
}
