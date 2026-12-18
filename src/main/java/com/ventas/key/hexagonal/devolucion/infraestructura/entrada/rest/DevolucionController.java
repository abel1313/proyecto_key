package com.ventas.key.hexagonal.devolucion.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.devolucion.dominio.excepcion.DevolucionException;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.PiezasADevolver;
import com.ventas.key.hexagonal.devolucion.infraestructura.entrada.rest.dto.DevolucionResponse;
import com.ventas.key.hexagonal.devolucion.infraestructura.entrada.rest.dto.DevolverArticulosRequest;
import com.ventas.key.mis.productos.Utils.AuthenticationUtils;
import com.ventas.key.mis.productos.entity.Usuario;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * [Hexagonal: Driving Adapter] Devolver piezas de un pedido ya cobrado (R-G2). Sin lógica: traduce HTTP al caso de uso.
 * Permiso: acción {@code devolver-articulos} de Mis pedidos ({@code SecurityConfig}). Las reglas que no se cumplen regresan 400 con su mensaje.
 */
@Slf4j
@RestController
@RequestMapping("/v1/devoluciones")
public class DevolucionController {

    private final DevolucionEnTransaccion devolucion;

    public DevolucionController(DevolucionEnTransaccion devolucion) {
        this.devolucion = devolucion;
    }

    @PostMapping("/pedido/{pedidoId}")
    public ResponseEntity<ResponseGeneric<DevolucionResponse>> devolver(@PathVariable int pedidoId,
                                                                       @RequestBody DevolverArticulosRequest peticion) {
        if (peticion == null || peticion.lineas() == null) {
            return error("Elige al menos una pieza para devolver");
        }
        List<PiezasADevolver> piezas = peticion.lineas().stream()
                .filter(linea -> linea != null && linea.detalleId() != null)
                .map(linea -> new PiezasADevolver(linea.detalleId(), cero(linea.buenas()), cero(linea.danadas())))
                .toList();
        Integer usuarioId = AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId).orElse(null);
        try {
            DevolucionResponse respuesta = DevolucionResponse.de(
                    devolucion.devolver(pedidoId, piezas, peticion.nota(), peticion.destinoDinero(), usuarioId));
            log.info("Devolución en el pedido {}: {} al stock, {} dañadas, total {} -> {} (usuario {})", pedidoId, respuesta.piezasAlStock(),
                    respuesta.piezasDanadas(), respuesta.totalAntes(), respuesta.totalNuevo(), usuarioId);
            return ResponseEntity.ok(new ResponseGeneric<>(respuesta));
        } catch (DevolucionException reglaQueNoSeCumple) {
            return error(reglaQueNoSeCumple.getMessage());
        }
    }

    private static int cero(Integer piezas) {
        return piezas == null ? 0 : piezas;
    }

    private static <T> ResponseEntity<ResponseGeneric<T>> error(String mensaje) {
        ResponseGeneric<T> respuesta = new ResponseGeneric<>((T) null);
        respuesta.setMensaje(mensaje);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(respuesta);
    }
}
