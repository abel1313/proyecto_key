package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.repository.IColorFlorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Copia el stock de un artículo a su color de flor. {@code ColorFlor.stock} es lo que ve el cliente en «Arma tu ramo» y es una
 * copia aparte: cada vez que se mueve el stock del artículo hay que copiarle el mismo número, o el configurador ofrece flores
 * que ya no hay (o esconde las que regresaron). Es la misma regla que ya usa {@code PedidoServiceImpl} en sus pedidos.
 */
@Component
@RequiredArgsConstructor
public class StockDelColorDeFlor {

    private final IColorFlorRepository coloresDeFlor;

    /** Si el artículo no es el de un color de flor, no hace nada. */
    public void copiarDe(Variantes articulo) {
        coloresDeFlor.findByVarianteId(articulo.getId()).ifPresent(color -> {
            color.setStock(articulo.getStock());
            coloresDeFlor.save(color);
        });
    }
}
