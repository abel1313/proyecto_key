package com.ventas.key.mis.productos.controller;

import com.ventas.key.mis.productos.entity.CintaPromocion;
import com.ventas.key.mis.productos.models.PginaDto;
import com.ventas.key.mis.productos.service.CintaPromocionServiceImpl;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/v1/cinta")
public class CintaPromocionController extends AbstractController<
        CintaPromocion,
        Optional<CintaPromocion>,
        List<CintaPromocion>,
        Integer,
        PginaDto<List<CintaPromocion>>,
        CintaPromocionServiceImpl> {

    public CintaPromocionController(CintaPromocionServiceImpl sGenerico) {
        super(sGenerico);
    }

    // GET /activos (publico) y GET /promociones-para-ligar viven en hexagonal/cinta (CintaVisibleController) desde 2026-12-16:
    // la cinta ya decide que frase se ve segun la campana o el descuento por cantidad ligado.
}
