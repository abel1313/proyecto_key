package com.ventas.key.hexagonal.correoenviado.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.correoenviado.dominio.excepcion.FiltroDeCorreosNoValeException;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.FiltroDeCorreos;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.PaginaDeCorreos;
import com.ventas.key.hexagonal.correoenviado.dominio.puerto.entrada.HistorialDeCorreosCasoUso;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Historial de correos: solo ROLE_ADMIN, en SecurityConfig. */
@RestController
@RequestMapping("/v1/correos-enviados")
@RequiredArgsConstructor
public class CorreoEnviadoController {

    private final HistorialDeCorreosCasoUso casoUso;

    @GetMapping
    public ResponseGeneric<PaginaDeCorreos> consultar(
            @RequestParam(required = false) String buscar,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String resultado,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return new ResponseGeneric<>(casoUso.consultar(
                FiltroDeCorreos.de(buscar, desde, hasta, resultado, pagina, tamano)));
    }

    @ExceptionHandler(FiltroDeCorreosNoValeException.class)
    public ResponseEntity<ResponseGeneric<Object>> noVale(FiltroDeCorreosNoValeException e) {
        ResponseGeneric<Object> error = new ResponseGeneric<>((Object) null);
        error.setCode(HttpStatus.BAD_REQUEST.value());
        error.setMensaje(e.getMessage());
        return ResponseEntity.badRequest().body(error);
    }
}
