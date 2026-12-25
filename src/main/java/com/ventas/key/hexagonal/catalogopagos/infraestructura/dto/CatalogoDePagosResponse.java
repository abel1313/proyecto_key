package com.ventas.key.hexagonal.catalogopagos.infraestructura.dto;

import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.CatalogoDePagos;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.FormaDePago;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.PlanDePago;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.Porcentaje;

import java.util.List;
import java.util.Objects;

/**
 * [Hexagonal: DTO] El catálogo como lo pinta la pantalla. {@code usadaEnPlanes}: cuántos planes cambian si se cambia esa
 * tarifa o ese IVA.
 */
public record CatalogoDePagosResponse(List<PorcentajeResponse> tarifas, List<PorcentajeResponse> ivas,
                                      List<FormaResponse> formas) {

    public record PorcentajeResponse(Integer id, double valor, String descripcion, long usadaEnPlanes) {
    }

    public record PlanResponse(Integer id, int pagos, String descripcion, Integer tarifaId, Integer ivaId) {

        public static PlanResponse de(PlanDePago plan) {
            return new PlanResponse(plan.id(), plan.pagos(), plan.descripcion(), plan.tarifaId(), plan.ivaId());
        }
    }

    public record OpcionResponse(int opcionId, PlanResponse plan) {
    }

    public record FormaResponse(int id, String nombre, List<OpcionResponse> planes) {
    }

    public static CatalogoDePagosResponse de(CatalogoDePagos catalogo) {
        List<PlanDePago> planesDistintos = catalogo.formas().stream()
                .flatMap(forma -> forma.planes().stream().map(FormaDePago.PlanDeLaForma::plan))
                .filter(plan -> plan.id() != null)
                .collect(java.util.stream.Collectors.toMap(PlanDePago::id, plan -> plan, (uno, otro) -> uno))
                .values().stream().toList();
        List<PorcentajeResponse> tarifas = catalogo.tarifas().stream()
                .map(tarifa -> respuesta(tarifa, planesDistintos.stream()
                        .filter(plan -> Objects.equals(plan.tarifaId(), tarifa.id())).count()))
                .toList();
        List<PorcentajeResponse> ivas = catalogo.ivas().stream()
                .map(iva -> respuesta(iva, planesDistintos.stream()
                        .filter(plan -> Objects.equals(plan.ivaId(), iva.id())).count()))
                .toList();
        List<FormaResponse> formas = catalogo.formas().stream()
                .map(forma -> new FormaResponse(forma.id(), forma.nombre(), forma.planes().stream()
                        .map(opcion -> new OpcionResponse(opcion.opcionId(), PlanResponse.de(opcion.plan())))
                        .toList()))
                .toList();
        return new CatalogoDePagosResponse(tarifas, ivas, formas);
    }

    public static PorcentajeResponse respuesta(Porcentaje porcentaje, long usadaEnPlanes) {
        return new PorcentajeResponse(porcentaje.id(), porcentaje.valor(), porcentaje.descripcion(), usadaEnPlanes);
    }
}
