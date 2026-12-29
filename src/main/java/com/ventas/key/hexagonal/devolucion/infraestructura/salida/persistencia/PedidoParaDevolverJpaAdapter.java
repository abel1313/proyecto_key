package com.ventas.key.hexagonal.devolucion.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.devolucion.dominio.excepcion.DevolucionException;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.LineaDevolvible;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.PedidoADevolver;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.PedidoParaDevolverPort;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.puerto.salida.RepreciarPorCantidadPort;
import com.ventas.key.mis.productos.entity.DetallePedido;
import com.ventas.key.mis.productos.entity.DetalleVentaVariante;
import com.ventas.key.mis.productos.entity.Pedido;
import com.ventas.key.mis.productos.entity.Producto;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.repository.IColorFlorRepository;
import com.ventas.key.mis.productos.repository.IDetallePedidoRepository;
import com.ventas.key.mis.productos.repository.IPedidoRepository;
import com.ventas.key.mis.productos.repository.IProductosRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import com.ventas.key.mis.productos.repository.IVentaRepository;
import com.ventas.key.mis.productos.service.BloqueoStock;
import com.ventas.key.mis.productos.service.api.IAbonoService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * [Hexagonal: Driven Adapter] El pedido, su stock y su venta con las entidades de siempre. Todo pasa en la transacción que abre el
 * controlador: el pedido se lee con candado y las líneas se cambian sobre la misma entidad, así el total que se relee las ve.
 */
@Component
public class PedidoParaDevolverJpaAdapter implements PedidoParaDevolverPort {

    private static final Set<String> TIPOS_CREDITO = Set.of("APARTADO", "FIADO");

    private final IPedidoRepository pedidoRepository;
    private final IDetallePedidoRepository detalleRepository;
    private final IVarianteRepository varianteRepository;
    private final IProductosRepository productoRepository;
    private final IColorFlorRepository colorFlorRepository;
    private final IVentaRepository ventaRepository;
    private final BloqueoStock bloqueoStock;
    private final RepreciarPorCantidadPort repreciarPorCantidad;
    private final IAbonoService abonos;

    public PedidoParaDevolverJpaAdapter(IPedidoRepository pedidoRepository, IDetallePedidoRepository detalleRepository,
                                        IVarianteRepository varianteRepository, IProductosRepository productoRepository,
                                        IColorFlorRepository colorFlorRepository, IVentaRepository ventaRepository,
                                        BloqueoStock bloqueoStock, RepreciarPorCantidadPort repreciarPorCantidad, IAbonoService abonos) {
        this.pedidoRepository = pedidoRepository;
        this.detalleRepository = detalleRepository;
        this.varianteRepository = varianteRepository;
        this.productoRepository = productoRepository;
        this.colorFlorRepository = colorFlorRepository;
        this.ventaRepository = ventaRepository;
        this.bloqueoStock = bloqueoStock;
        this.repreciarPorCantidad = repreciarPorCantidad;
        this.abonos = abonos;
    }

    @Override
    public Optional<PedidoADevolver> leerConCandado(int pedidoId) {
        return pedidoRepository.findByIdWithLock(pedidoId).map(pedido -> {
            Map<Integer, Double> costoAlVender = costoConElQueSeVendio(pedidoId);
            List<LineaDevolvible> lineas = pedido.getDetalles().stream()
                    .filter(detalle -> detalle.getVariante() != null)
                    .map(detalle -> lineaDevolvible(detalle, costoAlVender))
                    .toList();
            return new PedidoADevolver(pedido.getId(), pedido.getTipoPedido(), pedido.getEstadoPedido(), dinero(pedido.getTotalPedido()), lineas);
        });
    }

    @Override
    public void quitarPiezas(int pedidoId, int detalleId, int cantidad) {
        Pedido pedido = pedidoDe(pedidoId);
        DetallePedido detalle = lineaDe(pedido, pedidoId, detalleId);
        if (cantidad >= detalle.getCantidad()) {
            detalleRepository.delete(detalle);
            pedido.getDetalles().remove(detalle);
            return;
        }
        detalle.setCantidad(detalle.getCantidad() - cantidad);
        detalle.setSubTotal(detalle.getPrecioUnitario() * detalle.getCantidad());
        detalleRepository.save(detalle);
    }

    @Override
    public void regresarAlStock(int varianteId, int productoId, int cantidad) {
        Variantes articulo = bloqueoStock.bloquear(varianteRepository.findById(varianteId)
                .orElseThrow(() -> new DevolucionException("Artículo no encontrado al regresarlo al stock: " + varianteId)));
        Producto producto = bloqueoStock.bloquear(productoRepository.findById(productoId)
                .orElseThrow(() -> new DevolucionException("Producto no encontrado al regresarlo al stock: " + productoId)));
        producto.setStock((producto.getStock() == null ? 0 : producto.getStock()) + cantidad);
        productoRepository.save(producto);
        articulo.setStock(articulo.getStock() + cantidad);
        varianteRepository.save(articulo);
        colorFlorRepository.findByVarianteId(articulo.getId()).ifPresent(colorDeFlor -> {
            colorDeFlor.setStock(articulo.getStock());
            colorFlorRepository.save(colorDeFlor);
        });
    }

    @Override
    public void fijarPrecio(int pedidoId, int detalleId, BigDecimal precioNuevo) {
        DetallePedido detalle = lineaDe(pedidoDe(pedidoId), pedidoId, detalleId);
        double precioDeAntes = detalle.getPrecioUnitario() == null ? 0.0 : detalle.getPrecioUnitario();
        detalle.setPrecioUnitario(precioNuevo.doubleValue());
        detalle.setSubTotal(precioNuevo.doubleValue() * detalle.getCantidad());
        detalleRepository.save(detalle);
        repreciarPorCantidad.fijarPrecioManual(detalleId, precioDeAntes);   // el recálculo por cantidad ya no la toca
    }

    @Override
    public void bajarLoCobradoAlTotal(int pedidoId) {
        Pedido pedido = pedidoDe(pedidoId);
        if (pedido.getTotalPagado() != null && pedido.getTotalPagado() > pedido.getTotalPedido()) {
            pedido.setTotalPagado(pedido.getTotalPedido());   // el de mostrador guarda lo cobrado; el confirmado o con tarjeta deja 0
            pedidoRepository.save(pedido);
        }
    }

    @Override
    public BigDecimal recalcularTotal(int pedidoId) {
        repreciarPorCantidad.repreciar(pedidoId);
        Pedido pedido = pedidoDe(pedidoId);
        double totalNuevo = pedido.getDetalles().stream().mapToDouble(DetallePedido::getSubTotal).sum();
        pedido.setTotalPedido(totalNuevo);
        pedidoRepository.save(pedido);
        return dinero(totalNuevo);
    }

    @Override
    public void rehacerVenta(int pedidoId, Integer usuarioId) {
        Pedido pedido = pedidoDe(pedidoId);
        if (TIPOS_CREDITO.contains(pedido.getTipoPedido())) {
            // Liquidado: la misma venta con sus líneas nuevas y lo pagado al día (R-E1). Sigue PAGADO porque el total bajó.
            abonos.ajustarTrasEditarArticulos(pedidoId, usuarioId);
            return;
        }
        abonos.rehacerVentaDelPedido(pedidoId);
    }

    @Override
    public void anotar(int pedidoId, String renglon) {
        Pedido pedido = pedidoDe(pedidoId);
        String previas = pedido.getObservaciones();
        pedido.setObservaciones(previas == null || previas.isBlank() ? renglon : previas + "\n" + renglon);
        pedidoRepository.save(pedido);
    }

    private static DetallePedido lineaDe(Pedido pedido, int pedidoId, int detalleId) {
        return pedido.getDetalles().stream()
                .filter(linea -> Objects.equals(linea.getId(), detalleId))
                .findFirst()
                .orElseThrow(() -> new DevolucionException("La línea " + detalleId + " no es del pedido #" + pedidoId));
    }

    private Pedido pedidoDe(int pedidoId) {
        return pedidoRepository.findById(pedidoId).orElseThrow(() -> new DevolucionException("Pedido no encontrado: " + pedidoId));
    }

    /** El costo unitario de cada artículo en la venta del pedido; vacío si no tiene venta. */
    private Map<Integer, Double> costoConElQueSeVendio(int pedidoId) {
        Map<Integer, Double> costoPorArticulo = new HashMap<>();
        ventaRepository.findByPedidoId(pedidoId).ifPresent(venta -> {
            if (venta.getDetalles() == null) {
                return;
            }
            for (DetalleVentaVariante linea : venta.getDetalles()) {
                if (linea.getVariante() != null && linea.getPrecioCosto() != null) {
                    costoPorArticulo.putIfAbsent(linea.getVariante().getId(), linea.getPrecioCosto());
                }
            }
        });
        return costoPorArticulo;
    }

    private static LineaDevolvible lineaDevolvible(DetallePedido detalle, Map<Integer, Double> costoAlVender) {
        Variantes articulo = detalle.getVariante();
        Producto producto = detalle.getProducto() != null ? detalle.getProducto() : articulo.getProducto();
        Double costo = costoAlVender.get(articulo.getId());
        if (costo == null) {
            costo = producto == null ? null : producto.getPrecioCosto();
        }
        return new LineaDevolvible(detalle.getId(), articulo.getId(), producto == null ? 0 : producto.getId(),
                producto == null ? "Artículo " + articulo.getId() : producto.getNombre(), detalle.getCantidad(),
                detalle.getPromocion() == null ? null : detalle.getPromocion().getId(), dinero(costo), dinero(detalle.getPrecioUnitario()));
    }

    private static BigDecimal dinero(Double monto) {
        return BigDecimal.valueOf(monto == null ? 0.0 : monto).setScale(2, RoundingMode.HALF_UP);
    }
}
