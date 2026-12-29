package com.ventas.key.mis.productos.service.api;

import com.ventas.key.mis.productos.entity.Pedido;
import com.ventas.key.mis.productos.models.ICrud;
import com.ventas.key.mis.productos.models.PageableDto;
import com.ventas.key.mis.productos.models.PginaDto;
import com.ventas.key.mis.productos.models.pedidos.EditarEntregaPedidoRequest;
import com.ventas.key.mis.productos.models.pedidos.NotificarPedidoRequest;
import com.ventas.key.mis.productos.models.pedidos.PedidoDetalleResponse;
import com.ventas.key.mis.productos.models.pedidos.PedidoGenerico;
import com.ventas.key.mis.productos.models.pedidos.PedidoQuery;
import com.ventas.key.mis.productos.models.pedidos.PedidosDTOPedido;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.Optional;

public interface IPedidoService extends ICrud<
        Pedido,
        List<Pedido>,
        Optional<Pedido>,
        Integer,
        PginaDto<List<Pedido>>> {


    Pedido savePedido(@RequestBody PedidosDTOPedido requestG, BindingResult result) throws Exception;
    PedidoGenerico updatePedido(int id, PedidoGenerico requestG) throws Exception;
    PageableDto<List<PedidoGenerico>> obtenerPedido(int id, int size, int pageSize);
    PageableDto<List<PedidoGenerico>> obtenerPedidoPorId(int id, int idCliente, int size, int pageSize);
    PageableDto<List<PedidoGenerico>> buscarClientePorPedido(String buscar, Integer lugarEntregaId, List<String> tipoPedido, List<String> estadoPedido, int size, int pageSize);
    /**
     * Cancela sin elegir qué pasa con el dinero: si hay, se queda a favor del cliente (R-D1, regla R4 de dinerodevuelto).
     * No es {@code default}: el de la interfaz llamaba al de 3 parámetros desde dentro del mismo objeto y Spring no abría
     * la transacción, así que el bloqueo del pedido fallaba (cancelador automático, ramo del cliente y reinicio de pruebas).
     */
    void deletePedidoById(int id, String motivo);

    /**
     * Cancela el pedido. {@code destinoDinero} (REGRESARLO o DEJARLO_A_FAVOR) dice qué pasa con lo que ya pagó el cliente;
     * nulo = a su favor. Devuelve la frase del dinero para el mensaje (vacía si no había dinero).
     */
    String deletePedidoById(int id, String motivo, String destinoDinero);
    void eliminarDetallePedido(int pedidoId, int productoId, int cantidad, Integer detalleId);

    /** Cambia la forma de cobro de un pedido ya creado, cobrando lo que falte en el mismo paso. */
    com.ventas.key.mis.productos.models.pedidos.PedidoDetalleResponse cambiarTipoPedido(
            int pedidoId, com.ventas.key.mis.productos.models.pedidos.CambiarTipoPedidoRequest request);

    /**
     * Regresa a «Falta pagar» y «Falta entregar» un pedido de contado que se marcó cobrado por error: borra su venta y lo deja como
     * un pedido de contado sin cobrar (Pendiente), con las mismas opciones. Solo el administrador.
     */
    com.ventas.key.mis.productos.models.pedidos.PedidoDetalleResponse regresarContadoAFaltaPagar(int pedidoId, String motivo);
    /**
     * El mismo cambio, para un pedido que esta en un grupo: lo llama el grupo cuando cambia la
     * forma de cobro de todos sus pedidos (grupopedido R20). Sin cobro: el dinero entra como abono
     * del grupo.
     */
    void cambiarTipoDentroDeGrupo(int pedidoId, String tipoNuevo, String nota);
    PedidoDetalleResponse getDetallePedido(int id);
    boolean notificarPedido(int id, NotificarPedidoRequest requestG);
    PedidoDetalleResponse editarDatosEntrega(int id, EditarEntregaPedidoRequest requestG);

}
