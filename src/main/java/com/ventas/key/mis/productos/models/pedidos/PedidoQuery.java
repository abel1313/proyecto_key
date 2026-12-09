package com.ventas.key.mis.productos.models.pedidos;

import com.ventas.key.hexagonal.grupopedido.infraestructura.dto.GrupoEnListaResponse;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PedidoQuery {
    private int id;
    private String fecha_pedido;
    private String estado_pedido;
    private String tipoPedido;
    private Double totalPagado;
    private String nombreReceptor;
    /** CLIENTE o RECEPTOR: cual dato se muestra del pedido (null = los dos). */
    private String datosVisibles;
    private Integer lugarEntregaId;
    private String lugarEntregaNombre;
    private String urlFacebook;
    /** El pedido lo hizo el bot de WhatsApp (observaciones «Pedido hecho por WhatsApp +número»): la card muestra la etiqueta y «Ver conversación». */
    private Boolean origenWhatsapp;
    /** Día en que se entrega o pasa por él (yyyy-MM-dd), si ya se sabe. */
    private String fechaEntrega;
    private String horaEntrega;
    /** Sin lugar de entrega o con un lugar marcado como "recoger en tienda". */
    private Boolean recogeEnLocal;
    /** Ya se lo llevo (aparte del pago, dominio entrega 2026-10-06). */
    private Boolean entregado;
    private List<DetalleQuery> detalles;
    /** El grupo activo en el que esta, o null. No viene del SQL: se agrega despues de leer la pagina. */
    private GrupoEnListaResponse grupo;
}
