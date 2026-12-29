package com.ventas.key.hexagonal.catalogopagos.aplicacion.servicio;

import com.ventas.key.hexagonal.catalogopagos.dominio.excepcion.NoExisteEnElCatalogoException;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.CatalogoDePagos;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.PlanDePago;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.Porcentaje;
import com.ventas.key.hexagonal.catalogopagos.dominio.puerto.entrada.CatalogoDePagosCasoUso;
import com.ventas.key.hexagonal.catalogopagos.dominio.puerto.salida.AvisarCambioDeCatalogoPort;
import com.ventas.key.hexagonal.catalogopagos.dominio.puerto.salida.CatalogoDePagosPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * [Hexagonal: Application Service] [Clean: Use Case Interactor]
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogoDePagosService implements CatalogoDePagosCasoUso {

    private final CatalogoDePagosPort catalogo;
    private final AvisarCambioDeCatalogoPort avisar;

    @Override
    @Transactional(readOnly = true)
    public CatalogoDePagos ver() {
        return catalogo.leer();
    }

    @Override
    @Transactional
    public Porcentaje cambiarTarifa(int tarifaId, Double valor, String descripcion) {
        exigir(catalogo.existeTarifa(tarifaId), "la tarifa", tarifaId);
        return guardado(catalogo.guardarTarifa(Porcentaje.tarifa(tarifaId, valor, descripcion)), "tarifa");
    }

    @Override
    @Transactional
    public Porcentaje agregarTarifa(Double valor, String descripcion) {
        return guardado(catalogo.guardarTarifa(Porcentaje.tarifa(null, valor, descripcion)), "tarifa nueva");
    }

    @Override
    @Transactional
    public Porcentaje cambiarIva(int ivaId, Double valor, String descripcion) {
        exigir(catalogo.existeIva(ivaId), "el IVA", ivaId);
        return guardado(catalogo.guardarIva(Porcentaje.iva(ivaId, valor, descripcion)), "IVA");
    }

    @Override
    @Transactional
    public Porcentaje agregarIva(Double valor, String descripcion) {
        return guardado(catalogo.guardarIva(Porcentaje.iva(null, valor, descripcion)), "IVA nuevo");
    }

    @Override
    @Transactional
    public PlanDePago cambiarPlan(int planId, Integer pagos, String descripcion, Integer tarifaId, Integer ivaId) {
        exigir(catalogo.existePlan(planId), "el plan", planId);
        PlanDePago plan = PlanDePago.validado(planId, pagos, descripcion, tarifaId, ivaId);
        exigirTarifaEIva(plan);
        PlanDePago guardado = catalogo.guardarPlan(plan);
        avisar.catalogoCambio();
        log.info("Catálogo de pagos: plan {} cambiado ({} pagos, tarifa {}, IVA {})", planId, pagos, tarifaId, ivaId);
        return guardado;
    }

    @Override
    @Transactional
    public PlanDePago agregarPlan(int formaDePagoId, Integer pagos, String descripcion, Integer tarifaId,
                                  Integer ivaId) {
        exigir(catalogo.existeFormaDePago(formaDePagoId), "la forma de pago", formaDePagoId);
        PlanDePago plan = PlanDePago.validado(null, pagos, descripcion, tarifaId, ivaId);
        exigirTarifaEIva(plan);
        PlanDePago guardado = catalogo.guardarPlan(plan);
        catalogo.enlazar(formaDePagoId, guardado);
        avisar.catalogoCambio();
        log.info("Catálogo de pagos: plan nuevo {} en la forma de pago {}", guardado.id(), formaDePagoId);
        return guardado;
    }

    private void exigirTarifaEIva(PlanDePago plan) {
        if (plan.tarifaId() != null) {
            exigir(catalogo.existeTarifa(plan.tarifaId()), "la tarifa", plan.tarifaId());
            exigir(catalogo.existeIva(plan.ivaId()), "el IVA", plan.ivaId());
        }
    }

    private Porcentaje guardado(Porcentaje porcentaje, String que) {
        avisar.catalogoCambio();
        log.info("Catálogo de pagos: {} {} = {} % ({})", que, porcentaje.id(), porcentaje.valor(), porcentaje.descripcion());
        return porcentaje;
    }

    private static void exigir(boolean existe, String que, int id) {
        if (!existe) {
            throw new NoExisteEnElCatalogoException(que, id);
        }
    }
}
