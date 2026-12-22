package com.ventas.key.hexagonal.carritoguardado.infraestructura.entrada.rest;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ventas.key.hexagonal.carritoguardado.dominio.excepcion.CarritoGuardadoInvalidoException;
import com.ventas.key.hexagonal.carritoguardado.dominio.excepcion.CarritoGuardadoNoEncontradoException;
import com.ventas.key.hexagonal.carritoguardado.dominio.excepcion.CarritoYaCerradoException;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.CarritoGuardado;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.CarritoRetomado;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.LineaGuardada;
import com.ventas.key.hexagonal.carritoguardado.dominio.puerto.entrada.CarritosGuardadosCasoUso;
import com.ventas.key.hexagonal.carritoguardado.infraestructura.dto.CarritoGuardadoResponse;
import com.ventas.key.hexagonal.carritoguardado.infraestructura.dto.GuardarCarritoRequest;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * [Hexagonal: Driving Adapter] [Clean: Interface Adapters — Controllers]
 *
 * <p>Carritos que el admin guarda sin cliente para venderlos después (2026-12-22). Permiso: solo
 * ROLE_ADMIN, en SecurityConfig.
 */
@Slf4j
@RestController
@RequestMapping("/v1/carritos-guardados")
@RequiredArgsConstructor
public class CarritoGuardadoController {

    private static final TypeReference<Map<String, Object>> MAPA = new TypeReference<>() { };

    private final CarritosGuardadosCasoUso casoUso;
    private final ObjectMapper objectMapper;

    @GetMapping
    public List<CarritoGuardadoResponse> listar() {
        return casoUso.listarGuardados().stream().map(carrito -> aRespuesta(carrito, Map.of())).toList();
    }

    @PostMapping
    public ResponseEntity<CarritoGuardadoResponse> guardar(@RequestBody GuardarCarritoRequest request) {
        List<LineaGuardada> lineas = request.lineas() == null ? List.of() : request.lineas().stream()
                .map(this::aLinea)
                .toList();
        CarritoGuardado guardado = casoUso.guardar(request.nombre(), request.nota(), lineas);
        return ResponseEntity.status(HttpStatus.CREATED).body(aRespuesta(guardado, Map.of()));
    }

    /** Devuelve el stock apartado y regresa las líneas para cargarlas en el carrito. */
    @PostMapping("/{carritoId}/retomar")
    public CarritoGuardadoResponse retomar(@PathVariable int carritoId) {
        CarritoRetomado retomado = casoUso.retomar(carritoId);
        return aRespuesta(retomado.carrito(), retomado.stockLibrePorArticulo());
    }

    /** Devuelve el stock apartado; la fila se queda como DESCARTADO (baja lógica). */
    @DeleteMapping("/{carritoId}")
    public ResponseEntity<Void> descartar(@PathVariable int carritoId) {
        casoUso.descartar(carritoId);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(CarritoGuardadoInvalidoException.class)
    public ResponseEntity<ResponseGeneric<Object>> invalido(CarritoGuardadoInvalidoException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(CarritoGuardadoNoEncontradoException.class)
    public ResponseEntity<ResponseGeneric<Object>> noEncontrado(CarritoGuardadoNoEncontradoException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(CarritoYaCerradoException.class)
    public ResponseEntity<ResponseGeneric<Object>> yaCerrado(CarritoYaCerradoException e) {
        return error(HttpStatus.CONFLICT, e.getMessage());
    }

    private LineaGuardada aLinea(GuardarCarritoRequest.Linea linea) {
        int articuloId = linea.varianteId() == null ? 0 : linea.varianteId();
        int piezas = linea.cantidad() == null ? 0 : linea.cantidad();
        return new LineaGuardada(articuloId, piezas, aJson(articuloId, linea.detalle()));
    }

    private String aJson(int articuloId, Map<String, Object> detalle) {
        try {
            return objectMapper.writeValueAsString(detalle == null ? Map.of() : detalle);
        } catch (JsonProcessingException e) {
            throw CarritoGuardadoInvalidoException.detalleNoEsObjeto(articuloId);
        }
    }

    private CarritoGuardadoResponse aRespuesta(CarritoGuardado carrito, Map<Integer, Integer> stockLibrePorArticulo) {
        List<CarritoGuardadoResponse.Linea> lineas = carrito.lineas().stream()
                .map(linea -> new CarritoGuardadoResponse.Linea(linea.articuloId(), linea.piezas(),
                        aMapa(carrito.id(), linea), stockLibrePorArticulo.get(linea.articuloId())))
                .toList();
        return new CarritoGuardadoResponse(carrito.id(), carrito.nombre(), carrito.nota(), carrito.estado().name(),
                carrito.usuarioId(), carrito.creado(), carrito.totalDePiezas(), lineas);
    }

    /** Un detalle que alguien editó a mano y ya no se lee no rompe la lista: la línea sale sin detalle. */
    private Map<String, Object> aMapa(Integer carritoId, LineaGuardada linea) {
        try {
            return objectMapper.readValue(linea.detalleJson(), MAPA);
        } catch (JsonProcessingException e) {
            log.warn("Detalle ilegible en el carrito guardado {} (artículo {}): {}", carritoId, linea.articuloId(),
                    e.getMessage());
            return Map.of();
        }
    }

    private static ResponseEntity<ResponseGeneric<Object>> error(HttpStatus status, String mensaje) {
        ResponseGeneric<Object> error = new ResponseGeneric<>((Object) null);
        error.setCode(status.value());
        error.setMensaje(mensaje);
        return ResponseEntity.status(status).body(error);
    }
}
