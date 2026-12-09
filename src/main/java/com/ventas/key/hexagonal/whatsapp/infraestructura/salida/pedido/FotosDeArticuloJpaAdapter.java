package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.pedido;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ArticuloParaPedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.FotoDeArticulo;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CatalogoParaPedidoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.FotosDeArticuloPort;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.repository.IVarianteImagenRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Arma la foto de un artículo: precio y si se ofrece salen de {@link CatalogoParaPedidoPort} (las mismas reglas que el pedido), el código
 * de barras del producto, y la primera imagen del artículo como liga pública {@code <app.public-base-url>/v1/imagenes/file/<id>} (ese GET es
 * público; Meta la descarga). Sin {@code app.public-base-url} no hay liga y no se manda foto.
 *
 * <p>[Hexagonal: Driven Adapter] [Clean: Gateway]</p>
 */
@Component
public class FotosDeArticuloJpaAdapter implements FotosDeArticuloPort {

    private static final Logger log = LoggerFactory.getLogger(FotosDeArticuloJpaAdapter.class);

    private final CatalogoParaPedidoPort catalogo;
    private final IVarianteRepository variantes;
    private final IVarianteImagenRepository imagenes;
    private final String baseBack;

    public FotosDeArticuloJpaAdapter(CatalogoParaPedidoPort catalogo, IVarianteRepository variantes,
                                     IVarianteImagenRepository imagenes, @Value("${app.public-base-url:}") String baseBack,
                                     @Value("${whatsapp.bot.imagenes-base-url:}") String baseMicroImagenes) {
        this.catalogo = catalogo;
        this.variantes = variantes;
        this.imagenes = imagenes;
        // Las fotos del bot se piden al MICRO de imágenes (declara image/jpeg y cachea); si no está configurado, al back (que ahora también declara el tipo).
        String micro = baseMicroImagenes == null ? "" : baseMicroImagenes.trim().replaceAll("/+$", "");
        this.baseBack = !micro.isEmpty() ? micro : (baseBack == null ? "" : baseBack.trim().replaceAll("/+$", ""));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FotoDeArticulo> foto(int articuloId) {
        if (!baseBack.startsWith("https://")) {
            log.warn("WhatsApp: la base de las imágenes (whatsapp.bot.imagenes-base-url o app.public-base-url) no es una liga HTTPS ('{}'), no se pueden mandar fotos", baseBack);
            return Optional.empty();
        }
        Optional<ArticuloParaPedido> articulo = catalogo.articulo(articuloId);
        if (articulo.isEmpty() || !articulo.get().seOfrece()) {
            return Optional.empty();
        }
        List<Object[]> primera = imagenes.findIdsPrimeraImagenByVarianteIdIn(List.of(articuloId));
        if (primera == null || primera.isEmpty() || primera.get(0).length < 2 || !(primera.get(0)[1] instanceof Number imagenId)) {
            return Optional.empty();
        }
        String codigo = null;
        Optional<Variantes> v = variantes.findById(articuloId);
        if (v.isPresent() && v.get().getProducto() != null && v.get().getProducto().getCodigoBarras() != null) {
            codigo = v.get().getProducto().getCodigoBarras().getCodigoBarras();
        }
        ArticuloParaPedido a = articulo.get();
        return Optional.of(new FotoDeArticulo(a.nombre(), a.precioBase(), codigo,
                baseBack + "/v1/imagenes/file/" + imagenId.longValue(), a.conDescuento() ? a.precioACobrar() : null));
    }
}
