package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.PalabraClave;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface IPalabraClaveRepository extends BaseRepository<PalabraClave, Integer> {

    Page<PalabraClave> findByNombreContainingIgnoreCase(String nombre, Pageable pageable);

    /** Antes de borrar una categoría: los productos que la usan se quedan sin categoría. */
    @Modifying
    @Query("UPDATE Producto p SET p.palabraClave = null WHERE p.palabraClave.id = :idCategoria")
    int quitarCategoriaDeProductos(@Param("idCategoria") Integer idCategoria);

    /** Antes de borrar una categoría: los artículos que la usan se quedan sin categoría. */
    @Modifying
    @Query("UPDATE Variantes v SET v.palabraClave = null WHERE v.palabraClave.id = :idCategoria")
    int quitarCategoriaDeArticulos(@Param("idCategoria") Integer idCategoria);
}
