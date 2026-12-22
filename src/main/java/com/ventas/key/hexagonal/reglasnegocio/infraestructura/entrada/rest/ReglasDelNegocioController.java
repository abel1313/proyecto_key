package com.ventas.key.hexagonal.reglasnegocio.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.reglasnegocio.dominio.excepcion.ReglaInvalidaException;
import com.ventas.key.hexagonal.reglasnegocio.dominio.excepcion.ReglaNoExisteException;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada.CambiarReglasCasoUso;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada.ConsultarReglasCasoUso;
import com.ventas.key.hexagonal.reglasnegocio.infraestructura.dto.CambiarReglaRequest;
import com.ventas.key.hexagonal.reglasnegocio.infraestructura.dto.ReglaResponse;
import com.ventas.key.hexagonal.reglasnegocio.infraestructura.salida.bots.PresentacionesDeLosBots;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * [Hexagonal: Driving Adapter] [Clean: Interface Adapters — Controllers]
 *
 * <p>Pantalla «⚙️ Reglas del negocio» (2026-12-22). Permisos en SecurityConfig: {@code /publicas} sin sesión; ver con
 * la pantalla {@code admin/reglas-negocio}; cambiar con su escritura.
 */
@RestController
@RequestMapping("/v1/reglas-negocio")
@RequiredArgsConstructor
public class ReglasDelNegocioController {

    private final ConsultarReglasCasoUso consultar;
    private final CambiarReglasCasoUso cambiar;
    private final PresentacionesDeLosBots presentacionesDeLosBots;

    /** Las que el front necesita sin sesión: días para recoger, pago en línea y textos del ticket. */
    @GetMapping("/publicas")
    public Map<String, String> publicas() {
        return consultar.publicas();
    }

    @GetMapping
    public List<ReglaResponse> todas() {
        return consultar.todas().stream().map(ReglaResponse::de).toList();
    }

    @PutMapping("/{clave}")
    public ReglaResponse cambiar(@PathVariable String clave, @RequestBody CambiarReglaRequest request) {
        ReglaResponse cambiada = ReglaResponse.de(cambiar.cambiar(clave, request == null ? null : request.valor()));
        presentacionesDeLosBots.aplicar();
        return cambiada;
    }

    /** La regla vuelve a su valor de fábrica. */
    @DeleteMapping("/{clave}")
    public ReglaResponse volverAlValorDeFabrica(@PathVariable String clave) {
        ReglaResponse deFabrica = ReglaResponse.de(cambiar.volverAlValorDeFabrica(clave));
        presentacionesDeLosBots.aplicar();
        return deFabrica;
    }

    @ExceptionHandler(ReglaInvalidaException.class)
    public ResponseEntity<ResponseGeneric<Object>> invalida(ReglaInvalidaException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(ReglaNoExisteException.class)
    public ResponseEntity<ResponseGeneric<Object>> noExiste(ReglaNoExisteException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    private static ResponseEntity<ResponseGeneric<Object>> error(HttpStatus estado, String mensaje) {
        ResponseGeneric<Object> cuerpo = new ResponseGeneric<>((Object) null);
        cuerpo.setCode(estado.value());
        cuerpo.setMensaje(mensaje);
        return ResponseEntity.status(estado).body(cuerpo);
    }
}
