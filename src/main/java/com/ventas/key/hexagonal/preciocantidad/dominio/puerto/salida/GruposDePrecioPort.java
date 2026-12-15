package com.ventas.key.hexagonal.preciocantidad.dominio.puerto.salida;

import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.GrupoPrecioCantidad;
import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.ProductoDelCatalogo;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/** [Hexagonal: Driven Port] [Clean: Interface Adapter] Lo que el dominio necesita para guardar y leer grupos. */
public interface GruposDePrecioPort {

    List<GrupoPrecioCantidad> listar();

    Optional<GrupoPrecioCantidad> buscar(int id);

    /** Los grupos activos que incluyen alguno de estos productos (las fechas las revisa el dominio). */
    List<GrupoPrecioCantidad> activosConProductos(Set<Integer> productoIds);

    /** El grupo en el que ya está el producto, si está en alguno. */
    Optional<GrupoPrecioCantidad> grupoDelProducto(int productoId);

    /** Crea (id {@code null}) o actualiza. Rechaza con {@code GrupoDePrecioInvalidoException} un producto que ya está en otro grupo o que no existe. */
    GrupoPrecioCantidad guardar(GrupoPrecioCantidad grupo);

    /**
     * El nombre y el precio normal del producto en el catálogo, para revisar que su precio de promoción no sea más caro. Vacío = el
     * producto no existe, y el grupo no se guarda (QA 2026-12-15). Los dobles de prueba que no lo implementan responden vacío.
     */
    default Optional<ProductoDelCatalogo> productoDelCatalogo(int productoId) {
        return Optional.empty();
    }

    void eliminar(int id);

    void cambiarActivo(int id, boolean activo);
}
