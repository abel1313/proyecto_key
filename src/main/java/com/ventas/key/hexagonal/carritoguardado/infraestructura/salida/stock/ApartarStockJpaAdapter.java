package com.ventas.key.hexagonal.carritoguardado.infraestructura.salida.stock;

import com.ventas.key.mis.productos.exeption.ExceptionDataNotFound;
import com.ventas.key.hexagonal.articulo.dominio.modelo.ArticuloAVender;
import com.ventas.key.hexagonal.carritoguardado.dominio.puerto.salida.ApartarStockPort;
import com.ventas.key.hexagonal.stock.dominio.puerto.salida.AvisarCambioStockPort;
import com.ventas.key.mis.productos.entity.Producto;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.repository.IProductosRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import com.ventas.key.mis.productos.service.BloqueoStock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * [Hexagonal: Driven Adapter] [Clean: Frameworks & Drivers — la BD]
 *
 * <p>Igual que la venta (VentaServiceImpl) y su cancelación (PedidoServiceImpl): se bloquea el
 * artículo y después su producto, y se mueven los dos stocks juntos. Para apartar se valida con
 * {@link ArticuloAVender}, así el mensaje cuando no alcanza es el mismo que al vender.
 */
@Component
@RequiredArgsConstructor
public class ApartarStockJpaAdapter implements ApartarStockPort {

    private final IVarianteRepository articulos;
    private final IProductosRepository productos;
    private final BloqueoStock bloqueoStock;
    private final AvisarCambioStockPort avisarCambioStock;

    @Override
    public void apartar(int articuloId, int piezas) {
        Variantes articulo = articuloBloqueado(articuloId);
        Producto producto = bloqueoStock.bloquear(articulo.getProducto());
        int stockDelProducto = producto.getStock() != null ? producto.getStock() : 0;
        ArticuloAVender.deArticulo(
                ArticuloAVender.nombreVisible(producto.getNombre(), articulo.getTalla(), articulo.getColor()),
                producto.getHabilitado() == '1', stockDelProducto,
                articulo.getHabilitado() == '1', articulo.getStock())
                .exigirQueSePuedaVender(piezas);
        articulo.setStock(articulo.getStock() - piezas);
        articulos.save(articulo);
        producto.setStock(stockDelProducto - piezas);
        productos.save(producto);
    }

    @Override
    public int devolver(int articuloId, int piezas) {
        Variantes articulo = articuloBloqueado(articuloId);
        Producto producto = bloqueoStock.bloquear(articulo.getProducto());
        articulo.setStock(articulo.getStock() + piezas);
        articulos.save(articulo);
        if (producto != null) {
            producto.setStock((producto.getStock() != null ? producto.getStock() : 0) + piezas);
            productos.save(producto);
        }
        return articulo.getStock();
    }

    @Override
    public void avisarQueCambioElStock() {
        avisarCambioStock.stockCambio(null);
    }

    private Variantes articuloBloqueado(int articuloId) {
        return articulos.findByIdWithLock(articuloId)
                .orElseThrow(() -> new ExceptionDataNotFound("Artículo no encontrado: " + articuloId));
    }
}
