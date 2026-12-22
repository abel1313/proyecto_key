package com.ventas.key.hexagonal.catalogopagos.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.CatalogoDePagos;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.FormaDePago;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.PlanDePago;
import com.ventas.key.hexagonal.catalogopagos.dominio.modelo.Porcentaje;
import com.ventas.key.hexagonal.catalogopagos.dominio.puerto.salida.CatalogoDePagosPort;
import com.ventas.key.mis.productos.entity.DetallePago;
import com.ventas.key.mis.productos.entity.DetallePagoId;
import com.ventas.key.mis.productos.entity.IvaTerminal;
import com.ventas.key.mis.productos.entity.MesesIntereses;
import com.ventas.key.mis.productos.entity.PagosYMeses;
import com.ventas.key.mis.productos.entity.TarifaTerminal;
import com.ventas.key.mis.productos.entity.TipoPago;
import com.ventas.key.mis.productos.repository.IDetallePagoRepository;
import com.ventas.key.mis.productos.repository.IIvaTerminalRepository;
import com.ventas.key.mis.productos.repository.IMesesInteresesRepository;
import com.ventas.key.mis.productos.repository.IPagosYMesesRepository;
import com.ventas.key.mis.productos.repository.ITarifaTerminalRepository;
import com.ventas.key.mis.productos.repository.ITipoPagoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * [Hexagonal: Driven Adapter] [Clean: Frameworks & Drivers — JPA]
 */
@Component
@RequiredArgsConstructor
public class CatalogoDePagosJpaAdapter implements CatalogoDePagosPort {

    private final ITipoPagoRepository tiposDePago;
    private final ITarifaTerminalRepository tarifas;
    private final IIvaTerminalRepository ivas;
    private final IMesesInteresesRepository planes;
    private final IPagosYMesesRepository opciones;
    private final IDetallePagoRepository combinaciones;

    @Override
    public CatalogoDePagos leer() {
        List<Porcentaje> listaDeTarifas = tarifas.findAll().stream()
                .sorted(Comparator.comparing(TarifaTerminal::getId))
                .map(tarifa -> new Porcentaje(tarifa.getId(), tarifa.getTarifa(), tarifa.getDescripcion()))
                .toList();
        List<Porcentaje> listaDeIvas = ivas.findAll().stream()
                .sorted(Comparator.comparing(IvaTerminal::getId))
                .map(iva -> new Porcentaje(iva.getId(), iva.getIva(), iva.getDescripcion()))
                .toList();
        List<PagosYMeses> todasLasOpciones = opciones.findAll();
        List<FormaDePago> formas = tiposDePago.findAll().stream()
                .sorted(Comparator.comparing(TipoPago::getId))
                .map(tipo -> new FormaDePago(tipo.getId(), tipo.getFormaPago(), todasLasOpciones.stream()
                        .filter(opcion -> opcion.getTipoPago() != null && tipo.getId().equals(opcion.getTipoPago().getId()))
                        .filter(opcion -> opcion.getMesesIntereses() != null)
                        .sorted(Comparator.comparing(PagosYMeses::getId))
                        .map(opcion -> new FormaDePago.PlanDeLaForma(opcion.getId(), aPlan(opcion.getMesesIntereses())))
                        .toList()))
                .toList();
        return new CatalogoDePagos(listaDeTarifas, listaDeIvas, formas);
    }

    @Override
    public boolean existeTarifa(int tarifaId) {
        return tarifas.existsById(tarifaId);
    }

    @Override
    public boolean existeIva(int ivaId) {
        return ivas.existsById(ivaId);
    }

    @Override
    public boolean existePlan(int planId) {
        return planes.existsById(planId);
    }

    @Override
    public boolean existeFormaDePago(int formaDePagoId) {
        return tiposDePago.existsById(formaDePagoId);
    }

    @Override
    public Porcentaje guardarTarifa(Porcentaje tarifa) {
        TarifaTerminal fila = tarifa.id() == null ? new TarifaTerminal() : tarifas.getReferenceById(tarifa.id());
        fila.setTarifa(tarifa.valor());
        fila.setDescripcion(tarifa.descripcion());
        TarifaTerminal guardada = tarifas.save(fila);
        return new Porcentaje(guardada.getId(), guardada.getTarifa(), guardada.getDescripcion());
    }

    @Override
    public Porcentaje guardarIva(Porcentaje iva) {
        IvaTerminal fila = iva.id() == null ? new IvaTerminal() : ivas.getReferenceById(iva.id());
        fila.setIva(iva.valor());
        fila.setDescripcion(iva.descripcion());
        IvaTerminal guardado = ivas.save(fila);
        return new Porcentaje(guardado.getId(), guardado.getIva(), guardado.getDescripcion());
    }

    @Override
    public PlanDePago guardarPlan(PlanDePago plan) {
        MesesIntereses fila = plan.id() == null ? new MesesIntereses() : planes.getReferenceById(plan.id());
        fila.setMeses(Integer.toString(plan.pagos()));
        fila.setDescripcion(plan.descripcion());
        fila.setTarifaTerminal(plan.tarifaId() == null ? null : tarifas.getReferenceById(plan.tarifaId()));
        fila.setIvaTerminal(plan.ivaId() == null ? null : ivas.getReferenceById(plan.ivaId()));
        MesesIntereses guardado = planes.save(fila);
        // Si cambió la tarifa o el IVA, la venta busca la combinación forma-tarifa-IVA de cada forma que usa el plan.
        opciones.findAll().stream()
                .filter(opcion -> opcion.getMesesIntereses() != null
                        && guardado.getId().equals(opcion.getMesesIntereses().getId())
                        && opcion.getTipoPago() != null)
                .forEach(opcion -> asegurarCombinacion(opcion.getTipoPago().getId(), plan.tarifaId(), plan.ivaId()));
        return aPlan(guardado);
    }

    @Override
    public void enlazar(int formaDePagoId, PlanDePago plan) {
        PagosYMeses opcion = new PagosYMeses();
        opcion.setTipoPago(tiposDePago.getReferenceById(formaDePagoId));
        opcion.setMesesIntereses(planes.getReferenceById(plan.id()));
        opciones.save(opcion);
        asegurarCombinacion(formaDePagoId, plan.tarifaId(), plan.ivaId());
    }

    private void asegurarCombinacion(int formaDePagoId, Integer tarifaId, Integer ivaId) {
        if (tarifaId == null || ivaId == null) {
            return;
        }
        DetallePagoId id = new DetallePagoId(formaDePagoId, tarifaId, ivaId);
        if (!combinaciones.existsById(id)) {
            combinaciones.save(new DetallePago(id, tiposDePago.getReferenceById(formaDePagoId),
                    tarifas.getReferenceById(tarifaId), ivas.getReferenceById(ivaId)));
        }
    }

    /** {@code meses} se guarda como texto: uno que no es número cuenta como 1 pago (igual que PagosCatalogoService). */
    private static PlanDePago aPlan(MesesIntereses fila) {
        int pagos;
        try {
            pagos = Integer.parseInt(fila.getMeses() == null ? "1" : fila.getMeses().trim());
        } catch (NumberFormatException e) {
            pagos = 1;
        }
        return new PlanDePago(fila.getId(), pagos, fila.getDescripcion(),
                fila.getTarifaTerminal() == null ? null : fila.getTarifaTerminal().getId(),
                fila.getIvaTerminal() == null ? null : fila.getIvaTerminal().getId());
    }
}
