package com.ventas.key.mis.productos.controller;

import com.ventas.key.mis.productos.entity.Pedido;
import com.ventas.key.mis.productos.models.PageableDto;
import com.ventas.key.mis.productos.models.PginaDto;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import com.ventas.key.mis.productos.models.pedidos.CambiarTipoPedidoRequest;
import com.ventas.key.mis.productos.models.pedidos.DatosClientePedidoRequest;
import com.ventas.key.mis.productos.models.pedidos.EditarEntregaPedidoRequest;
import com.ventas.key.mis.productos.models.pedidos.NotificarPedidoRequest;
import com.ventas.key.mis.productos.models.pedidos.PedidoDetalleResponse;
import com.ventas.key.mis.productos.models.pedidos.PedidoGenerico;
import com.ventas.key.mis.productos.models.pedidos.PedidosDTOPedido;
import jakarta.validation.Valid;
import com.ventas.key.mis.productos.service.PedidoServiceImpl;
import com.ventas.key.mis.productos.service.api.IPedidoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/v1/pedidos")
@Slf4j
public class PedidoController extends AbstractController<
                                        Pedido,
                                        Optional<Pedido>,
                                        List<Pedido>,
                                        Integer,
                                        PginaDto<List<Pedido>>,
                                        PedidoServiceImpl>{

    private final IPedidoService iPedidoService;


    public PedidoController(PedidoServiceImpl sGenerico,
                            final IPedidoService iPedidoService) {
        super(sGenerico);
        this.iPedidoService =iPedidoService;
    }

    @PostMapping("/savePedido")
    public ResponseEntity<ResponseGeneric<Pedido>> savePedido(@Validated @RequestBody PedidosDTOPedido requestG, BindingResult result) throws Exception {
        if( result.hasErrors()){
            String errores = result.getAllErrors().stream().map(DefaultMessageSourceResolvable::getDefaultMessage).collect(Collectors.joining(", "));
            ResponseGeneric<Pedido> erroResponse = new ResponseGeneric<>((Pedido) null);
            erroResponse.setMensaje(errores);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(erroResponse);
        }
        Pedido response = iPedidoService.savePedido(requestG,result);

        return ResponseEntity.status(HttpStatus.OK).body(new ResponseGeneric<>(response));
    }

    @PutMapping("/confirmar/{id}")
    public ResponseEntity<ResponseGeneric<PedidoGenerico>> updatePedido(@PathVariable int id, @Validated @RequestBody PedidoGenerico requestG) throws Exception {
        PedidoGenerico response = iPedidoService.updatePedido(id, requestG);
        return ResponseEntity.status(HttpStatus.OK).body(new ResponseGeneric<>(response));
    }

    @GetMapping("/findPedido/{id}")
    public ResponseEntity<ResponseGeneric<PageableDto<List<PedidoGenerico>>>> findPedidoById(@PathVariable int id, @RequestParam int size, @RequestParam int page) {
        try {
            PageableDto<List<PedidoGenerico>> response = iPedidoService.obtenerPedido(id, size,  page);
            return ResponseEntity.status(HttpStatus.OK).body(new ResponseGeneric<>(response));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ResponseGeneric<>(null));
        }
    }
    @GetMapping("/findPedido/{idPedido}/{idCliente}")
    public ResponseEntity<ResponseGeneric<PageableDto<List<PedidoGenerico>>>> findPedioById(@PathVariable int idPedido, @PathVariable int idCliente, @RequestParam int size, @RequestParam int page) {
        try {
            PageableDto<List<PedidoGenerico>> response = iPedidoService.obtenerPedidoPorId(idPedido, idCliente, size,  page);
            return ResponseEntity.status(HttpStatus.OK).body(new ResponseGeneric<>(response));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ResponseGeneric<>(null));
        }
    }
    @GetMapping("/buscarClientePedido")
    public ResponseEntity<ResponseGeneric<PageableDto<List<PedidoGenerico>>>> buscarClienteNombre(
            @RequestParam(required = false, defaultValue = "") String buscar,
            @RequestParam(required = false) Integer lugarEntregaId,
            @RequestParam(required = false) List<String> tipoPedido,
            @RequestParam(required = false) List<String> estadoPedido,
            @RequestParam int size, @RequestParam int page) {
        try {
            PageableDto<List<PedidoGenerico>> response = iPedidoService.buscarClientePorPedido(buscar, lugarEntregaId, tipoPedido, estadoPedido, size,  page);
            return ResponseEntity.status(HttpStatus.OK).body(new ResponseGeneric<>(response));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ResponseGeneric<>(null));
        }
    }

    @GetMapping("/{id}/detalle")
    public ResponseEntity<ResponseGeneric<PedidoDetalleResponse>> getDetalle(@PathVariable int id) {
        PedidoDetalleResponse response = iPedidoService.getDetallePedido(id);
        return ResponseEntity.ok(new ResponseGeneric<>(response));
    }

    @PutMapping("/{id}/entrega")
    public ResponseEntity<ResponseGeneric<PedidoDetalleResponse>> editarEntrega(
            @PathVariable int id, @RequestBody EditarEntregaPedidoRequest requestG) {
        PedidoDetalleResponse response = iPedidoService.editarDatosEntrega(id, requestG);
        return ResponseEntity.ok(new ResponseGeneric<>(response));
    }

    /**
     * Cambiar la forma de cobro de un pedido ya creado, cobrando lo que falte en el mismo paso.
     *
     * <p>Requiere el permiso "cambiar-tipo" de la pantalla de pedidos (ver SecurityConfig y
     * migration_accion_pedido_cambiar_tipo.sql): mueve dinero y cambia como se registro una
     * venta, no es una edicion cualquiera.
     */
    @PutMapping("/{id}/tipo")
    public ResponseEntity<ResponseGeneric<PedidoDetalleResponse>> cambiarTipo(
            @PathVariable int id, @RequestBody CambiarTipoPedidoRequest requestG) {
        PedidoDetalleResponse response = iPedidoService.cambiarTipoPedido(id, requestG);
        return ResponseEntity.ok(new ResponseGeneric<>(response));
    }

    /**
     * Regresa a «Falta pagar» y «Falta entregar» un pedido de contado que se marcó cobrado por error (2026-12-22). Borra su venta y lo
     * deja como un pedido de contado sin cobrar. Permiso "anular-abono" de Mis pedidos, el mismo que regresa a «Falta pagar» un
     * Apartado o Ir pagando; además el servicio exige administrador.
     */
    @PutMapping("/{id}/regresar-a-falta-pagar")
    public ResponseEntity<ResponseGeneric<PedidoDetalleResponse>> regresarAFaltaPagar(
            @PathVariable int id, @RequestBody com.ventas.key.mis.productos.models.pedidos.RegresarAFaltaPagarRequest requestG) {
        PedidoDetalleResponse response = iPedidoService.regresarContadoAFaltaPagar(id, requestG.getMotivo());
        return ResponseEntity.ok(new ResponseGeneric<>(response));
    }

    @PostMapping("/{id}/notificar")
    public ResponseEntity<ResponseGeneric<String>> notificar(
            @PathVariable int id, @Valid @RequestBody NotificarPedidoRequest requestG) {
        boolean ok = iPedidoService.notificarPedido(id, requestG);
        if (!ok) {
            ResponseGeneric<String> error = new ResponseGeneric<>((String) null);
            error.setMensaje("No se pudo enviar el correo. Verifica la dirección.");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
        }
        return ResponseEntity.ok(new ResponseGeneric<>(
                "Comprobante enviado correctamente a " + requestG.getCorreo()));
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<ResponseGeneric<String>> deleteById(
            @PathVariable int id,
            @RequestParam(defaultValue = "NO_SE_PRESENTO") String motivo,
            @RequestParam(required = false) String destinoDinero) {
        // destinoDinero (R-D1): REGRESARLO o DEJARLO_A_FAVOR; sin él, lo pagado queda a favor del cliente.
        String fraseDelDinero = this.iPedidoService.deletePedidoById(id, motivo, destinoDinero);
        String mensaje = fraseDelDinero == null || fraseDelDinero.isBlank()
                ? "Pedido cancelado correctamente" : "Pedido cancelado correctamente. " + fraseDelDinero;
        return ResponseEntity.status(HttpStatus.OK).body(new ResponseGeneric<>(mensaje));
    }

    @DeleteMapping("/{pedidoId}/detalle/{productoId}")
    public ResponseEntity<ResponseGeneric<String>> eliminarDetalle(
            @PathVariable int pedidoId,
            @PathVariable int productoId,
            @RequestParam(defaultValue = "1") int cantidad,
            @RequestParam(required = false) Integer detalleId) {
        iPedidoService.eliminarDetallePedido(pedidoId, productoId, cantidad, detalleId);
        return ResponseEntity.ok(new ResponseGeneric<>("Detalle actualizado correctamente"));
    }
}
