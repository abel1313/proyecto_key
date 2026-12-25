package com.ventas.key.hexagonal.catalogopagos.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.catalogopagos.dominio.excepcion.CatalogoDePagosInvalidoException;
import com.ventas.key.hexagonal.catalogopagos.dominio.excepcion.NoExisteEnElCatalogoException;
import com.ventas.key.hexagonal.catalogopagos.dominio.puerto.entrada.CatalogoDePagosCasoUso;
import com.ventas.key.hexagonal.catalogopagos.infraestructura.dto.CatalogoDePagosResponse;
import com.ventas.key.hexagonal.catalogopagos.infraestructura.dto.PlanRequest;
import com.ventas.key.hexagonal.catalogopagos.infraestructura.dto.PorcentajeRequest;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * [Hexagonal: Driving Adapter] [Clean: Interface Adapters — Controllers]
 *
 * <p>Sección «Comisiones, IVA y meses» de «⚙️ Reglas del negocio» (2026-12-22). Antes estas tablas solo se cambiaban en
 * la base. Permisos en SecurityConfig: ver con la pantalla {@code admin/reglas-negocio}, cambiar con su escritura. Cada
 * respuesta devuelve el catálogo completo, para que la pantalla se pinte con lo que quedó.
 */
@RestController
@RequestMapping("/v1/catalogo-pagos")
@RequiredArgsConstructor
public class CatalogoDePagosController {

    private final CatalogoDePagosCasoUso casoUso;

    @GetMapping
    public CatalogoDePagosResponse ver() {
        return CatalogoDePagosResponse.de(casoUso.ver());
    }

    @PutMapping("/tarifas/{tarifaId}")
    public CatalogoDePagosResponse cambiarTarifa(@PathVariable int tarifaId, @RequestBody PorcentajeRequest request) {
        casoUso.cambiarTarifa(tarifaId, request.valor(), request.descripcion());
        return ver();
    }

    @PostMapping("/tarifas")
    public CatalogoDePagosResponse agregarTarifa(@RequestBody PorcentajeRequest request) {
        casoUso.agregarTarifa(request.valor(), request.descripcion());
        return ver();
    }

    @PutMapping("/ivas/{ivaId}")
    public CatalogoDePagosResponse cambiarIva(@PathVariable int ivaId, @RequestBody PorcentajeRequest request) {
        casoUso.cambiarIva(ivaId, request.valor(), request.descripcion());
        return ver();
    }

    @PostMapping("/ivas")
    public CatalogoDePagosResponse agregarIva(@RequestBody PorcentajeRequest request) {
        casoUso.agregarIva(request.valor(), request.descripcion());
        return ver();
    }

    @PutMapping("/planes/{planId}")
    public CatalogoDePagosResponse cambiarPlan(@PathVariable int planId, @RequestBody PlanRequest request) {
        casoUso.cambiarPlan(planId, request.pagos(), request.descripcion(), request.tarifaId(), request.ivaId());
        return ver();
    }

    @PostMapping("/formas/{formaDePagoId}/planes")
    public CatalogoDePagosResponse agregarPlan(@PathVariable int formaDePagoId, @RequestBody PlanRequest request) {
        casoUso.agregarPlan(formaDePagoId, request.pagos(), request.descripcion(), request.tarifaId(), request.ivaId());
        return ver();
    }

    @ExceptionHandler(CatalogoDePagosInvalidoException.class)
    public ResponseEntity<ResponseGeneric<Object>> invalido(CatalogoDePagosInvalidoException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(NoExisteEnElCatalogoException.class)
    public ResponseEntity<ResponseGeneric<Object>> noExiste(NoExisteEnElCatalogoException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    private static ResponseEntity<ResponseGeneric<Object>> error(HttpStatus estado, String mensaje) {
        ResponseGeneric<Object> cuerpo = new ResponseGeneric<>((Object) null);
        cuerpo.setCode(estado.value());
        cuerpo.setMensaje(mensaje);
        return ResponseEntity.status(estado).body(cuerpo);
    }
}
