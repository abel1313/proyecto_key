package com.ventas.key.hexagonal.catalogopagos.dominio.modelo;

import com.ventas.key.hexagonal.catalogopagos.dominio.excepcion.CatalogoDePagosInvalidoException;

/**
 * [Hexagonal: Domain] [Clean: Entity] Java puro. Un plan de una forma de pago: en cuántos pagos se cobra y con qué
 * tarifa e IVA de la terminal (tabla {@code meses_intereses}).
 *
 * <ul>
 *   <li><b>CP3</b> — Los pagos van de 1 a {@value #MAX_PAGOS}.</li>
 *   <li><b>CP2</b> — La descripción (lo que ve quien cobra, ej. «3 meses sin intereses») no va vacía.</li>
 *   <li><b>CP4</b> — Tarifa e IVA van los dos o ninguno: sin tarifa la terminal no cobra comisión (efectivo,
 *   transferencia).</li>
 * </ul>
 */
public record PlanDePago(Integer id, int pagos, String descripcion, Integer tarifaId, Integer ivaId) {

    public static final int MAX_PAGOS = 48;

    public static PlanDePago validado(Integer id, Integer pagos, String descripcion, Integer tarifaId, Integer ivaId) {
        if (pagos == null || pagos < 1 || pagos > MAX_PAGOS) {
            throw new CatalogoDePagosInvalidoException("Los pagos van de 1 a " + MAX_PAGOS);
        }
        if ((tarifaId == null) != (ivaId == null)) {
            throw new CatalogoDePagosInvalidoException(
                    "Pon tarifa e IVA juntos, o deja los dos vacíos si la terminal no cobra comisión");
        }
        return new PlanDePago(id, pagos, Descripcion.validada(descripcion), tarifaId, ivaId);
    }
}
