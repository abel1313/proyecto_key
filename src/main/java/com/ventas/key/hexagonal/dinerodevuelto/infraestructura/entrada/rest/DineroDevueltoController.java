package com.ventas.key.hexagonal.dinerodevuelto.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DuenoDelSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoACancelar;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.SaldoAFavorCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SalidasDeDineroPort;
import com.ventas.key.hexagonal.dinerodevuelto.infraestructura.entrada.rest.dto.DineroDelPedidoResponse;
import com.ventas.key.hexagonal.dinerodevuelto.infraestructura.entrada.rest.dto.SalidaDeDineroResponse;
import com.ventas.key.hexagonal.dinerodevuelto.infraestructura.salida.persistencia.PedidoACancelarDesdeEntidad;
import com.ventas.key.mis.productos.entity.Pedido;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import com.ventas.key.mis.productos.models.abonos.DineroDeMasResponse;
import com.ventas.key.mis.productos.repository.IPedidoRepository;
import com.ventas.key.mis.productos.service.api.IAbonoService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import com.ventas.key.hexagonal.dinerodevuelto.infraestructura.entrada.rest.dto.SaldoDelClienteResponse;
import com.ventas.key.mis.productos.entity.ClienteSinRegistro;
import com.ventas.key.mis.productos.repository.IClienteSinRegistroRepository;

/**
 * [Hexagonal: Driving Adapter] Consultas del dinero que se le regresa al cliente (R-D1) y el dinero de más al editar (R-E1). Sin lógica: traduce HTTP a los
 * casos de uso. Permisos en {@code SecurityConfig} ({@code /v1/dinero-devuelto/**}).
 */
@RestController
@RequestMapping("/v1/dinero-devuelto")
@RequiredArgsConstructor
public class DineroDevueltoController {

    private static final int MAXIMO_DE_DIAS = 366;

    private final SaldoAFavorCasoUso saldos;
    private final SalidasDeDineroPort salidas;
    private final IPedidoRepository pedidos;
    private final IAbonoService abonos;
    private final IClienteSinRegistroRepository clientesSinRegistro;

    /** Para los diálogos de Cancelar y Abonar: cuánto dinero hay en juego, a nombre de quién y cuánto tiene a favor. */
    @GetMapping("/pedido/{pedidoId}")
    @Transactional(readOnly = true)
    public ResponseEntity<ResponseGeneric<DineroDelPedidoResponse>> delPedido(@PathVariable int pedidoId) {
        Optional<Pedido> encontrado = pedidos.findById(pedidoId);
        if (encontrado.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Pedido no encontrado: " + pedidoId);
        }
        Pedido pedido = encontrado.get();
        PedidoACancelar aCancelar = PedidoACancelarDesdeEntidad.de(pedido);
        BigDecimal dineroAlCancelar = "cancelado".equals(pedido.getEstadoPedido()) ? BigDecimal.ZERO : aCancelar.dineroDelCliente();
        DuenoDelSaldo dueno = aCancelar.dueno();
        BigDecimal saldo = dueno == null ? BigDecimal.ZERO : saldos.consultar(dueno).saldo();
        List<DineroDelPedidoResponse.MovimientoResponse> movimientos = dueno == null ? List.of()
                : saldos.historial(dueno).stream()
                        .map(m -> new DineroDelPedidoResponse.MovimientoResponse(m.tipo().name(), m.montoConSigno(), m.pedidoId(),
                                m.fechaHora().toString(), m.nota()))
                        .toList();
        BigDecimal dineroDeMas = PedidoACancelarDesdeEntidad.conDineroDeMas(pedido).dineroDeMas();
        return ResponseEntity.ok(new ResponseGeneric<>(new DineroDelPedidoResponse(pedidoId, dineroAlCancelar,
                dueno == null ? null : dueno.nombre(), dueno != null, saldo, saldos.disponible(), movimientos, dineroDeMas)));
    }

    /** Venta directa de contado (R12): cuánto tiene a favor el cliente sin registro que se eligió. */
    @GetMapping("/cliente-sin-registro/{clienteSinRegistroId}")
    @Transactional(readOnly = true)
    public ResponseEntity<ResponseGeneric<SaldoDelClienteResponse>> delClienteSinRegistro(@PathVariable int clienteSinRegistroId) {
        Optional<ClienteSinRegistro> encontrado = clientesSinRegistro.findById(clienteSinRegistroId);
        if (encontrado.isEmpty()) {
            return error(HttpStatus.NOT_FOUND, "Cliente no encontrado: " + clienteSinRegistroId);
        }
        String nombre = encontrado.get().getNombrePersona();
        BigDecimal saldo = saldos.consultar(DuenoDelSaldo.sinRegistro(clienteSinRegistroId, nombre)).saldo();
        return ResponseEntity.ok(new ResponseGeneric<>(new SaldoDelClienteResponse(clienteSinRegistroId, nombre, saldo, saldos.disponible())));
    }

    /**
     * R-E1: qué se hace con el dinero que le sobró a un pedido de crédito al editarlo. {@code destinoDinero}: REGRESARLO,
     * DEJARLO_A_FAVOR o vacío (= a favor). Los errores de regla regresan 400 con su mensaje.
     */
    @PostMapping("/pedido/{pedidoId}/dinero-de-mas")
    public ResponseEntity<ResponseGeneric<DineroDeMasResponse>> resolverDineroDeMas(@PathVariable int pedidoId,
            @RequestParam(required = false) String destinoDinero) {
        try {
            return ResponseEntity.ok(new ResponseGeneric<>(abonos.resolverDineroDeMas(pedidoId, destinoDinero)));
        } catch (RuntimeException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /** Salidas de dinero entre dos fechas (incluidas), de la más nueva a la más vieja, hasta 500. Máximo un año. */
    @GetMapping("/salidas")
    public ResponseEntity<ResponseGeneric<SalidaDeDineroResponse>> salidas(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        if (hasta.isBefore(desde)) {
            return error(HttpStatus.BAD_REQUEST, "La fecha final no puede ser antes de la inicial");
        }
        if (desde.plusDays(MAXIMO_DE_DIAS).isBefore(hasta)) {
            return error(HttpStatus.BAD_REQUEST, "Elige un rango de máximo un año");
        }
        if (!salidas.disponible()) {
            return ResponseEntity.ok(new ResponseGeneric<>(List.of()));
        }
        return ResponseEntity.ok(new ResponseGeneric<>(salidas.entre(desde, hasta).stream().map(SalidaDeDineroResponse::de).toList()));
    }

    private static <T> ResponseEntity<ResponseGeneric<T>> error(HttpStatus estado, String mensaje) {
        ResponseGeneric<T> respuesta = new ResponseGeneric<>((T) null);
        respuesta.setMensaje(mensaje);
        return ResponseEntity.status(estado).body(respuesta);
    }
}
