package com.ventas.key.mis.productos.repository;

import com.ventas.key.mis.productos.entity.EstadoCargaImagen;
import com.ventas.key.mis.productos.entity.Producto;
import com.ventas.key.mis.productos.models.ProductoResumen;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IProductosRepository extends BaseRepository<Producto, Integer> {

    // --- listado general ---
    Page<Producto> findDistinctByStockGreaterThanAndHabilitado(int stock, char habilitado, Pageable pageable);

    // --- búsqueda paso 1: código de barras exacto (uso interno: guardado/validaciones, no buscador) ---
    Optional<Producto> findByCodigoBarras_CodigoBarrasIgnoreCase(String codigoBarras);
    Optional<Producto> findByStockGreaterThanAndHabilitadoAndCodigoBarras_CodigoBarrasIgnoreCase(int stock, char habilitado, String codigoBarras);

    Page<Producto> findByPalabraClave_NombreIgnoreCaseAndStockGreaterThanAndHabilitado(String nombre, int stock, char habilitado, Pageable pageable);
    Page<Producto> findByNombreContainingAndHabilitado(String nombre, char habilitado, Pageable pageable);

    // --- listado público: stock + habilitado + con imagen (cliente normal) ---
    // JOIN FETCH del codigo de barras: el mapper del listado lo lee en cada fila y la relacion es
    // @OneToOne EAGER, asi que sin el fetch cada producto de la pagina costaba un SELECT extra.
    // countQuery explicito obligatorio al usar fetch join con Page.
    @Query(value = "SELECT p FROM Producto p LEFT JOIN FETCH p.codigoBarras " +
           "WHERE p.stock > 0 AND p.habilitado = '1' AND p.esCatalogoInterno = false " +
           "AND EXISTS (SELECT 1 FROM ProductoImagen pi WHERE pi.producto = p)",
           countQuery = "SELECT COUNT(p) FROM Producto p WHERE p.stock > 0 AND p.habilitado = '1' " +
           "AND p.esCatalogoInterno = false " +
           "AND EXISTS (SELECT 1 FROM ProductoImagen pi WHERE pi.producto = p)")
    Page<Producto> findConStockYImagenPublico(Pageable pageable);

    // Listado general de admin (getAll) sin ningun filtro de negocio -- ve todo salvo las
    // variantes/productos "sombra" de flores eternas, que nunca deben aparecer como si fueran
    // un producto navegable mas (ver ProductoSombraServiceImpl).
    // Ademas de las "sombra", excluye los BORRADORES de la carga rapida de imagenes: mientras el
    // producto no se publique (aunque ya tenga su codigo real, QA 2026-12-17), solo debe verse en la pantalla de Carga rapida
    // (ver findBorradores). Si se filtran aqui, no se propagan a productos/buscar ni a tienda.
    @Query(value = "SELECT p FROM Producto p LEFT JOIN p.codigoBarras cb " +
           "WHERE p.esCatalogoInterno = false " +
           "AND (p.codigoBarrasGenerado IS NULL OR p.codigoBarrasGenerado = FALSE) " +
           "AND (cb.codigoBarras IS NULL OR UPPER(cb.codigoBarras) NOT LIKE 'BRD-%')",
           countQuery = "SELECT COUNT(p) FROM Producto p LEFT JOIN p.codigoBarras cb " +
           "WHERE p.esCatalogoInterno = false " +
           "AND (p.codigoBarrasGenerado IS NULL OR p.codigoBarrasGenerado = FALSE) " +
           "AND (cb.codigoBarras IS NULL OR UPPER(cb.codigoBarras) NOT LIKE 'BRD-%')")
    Page<Producto> findVisibleParaAdmin(Pageable pageable);

    // Fuente unica de verdad de "es borrador de carga rapida": el flag codigo_barras_generado O
    // un codigo que sigue siendo el placeholder BRD-XXXXXXXXXXXX. Se usan los DOS con OR a
    // proposito -- antes la pantalla de Carga rapida listaba por el flag y el front bloqueaba la
    // edicion por el prefijo del codigo; en cuanto los dos criterios se separaban (flag en false
    // con el codigo todavia BRD-), el borrador desaparecia de Carga rapida pero seguia saliendo
    // en productos/buscar, sin forma de completarlo desde ningun lado. NO filtra por habilitado:
    // un borrador es borrador aunque alguien lo haya habilitado por error.
    @Query("SELECT p FROM Producto p LEFT JOIN p.codigoBarras cb " +
           "WHERE p.esCatalogoInterno = false " +
           "AND (p.codigoBarrasGenerado = TRUE " +
           "     OR (cb.codigoBarras IS NOT NULL AND UPPER(cb.codigoBarras) LIKE 'BRD-%')) " +
           "ORDER BY p.id DESC")
    List<Producto> findBorradores();

    @Query("SELECT p FROM Producto p WHERE p.stock > 0 AND p.habilitado = '1' " +
           "AND LOWER(p.codigoBarras.codigoBarras) = LOWER(:codigoBarras) " +
           "AND EXISTS (SELECT 1 FROM ProductoImagen pi WHERE pi.producto = p)")
    Optional<Producto> findByCodigoBarrasPublico(@Param("codigoBarras") String codigoBarras);

    // --- filtros de admin (ve todo, sin restriccion de stock/habilitado salvo el filtro elegido) ---
    Page<Producto> findByStockGreaterThan(int stock, Pageable pageable);

    @Query("SELECT p FROM Producto p WHERE EXISTS (SELECT 1 FROM ProductoImagen pi WHERE pi.producto = p)")
    Page<Producto> findConImagen(Pageable pageable);

    @Query("SELECT p FROM Producto p WHERE p.stock > 0 " +
           "AND EXISTS (SELECT 1 FROM ProductoImagen pi WHERE pi.producto = p)")
    Page<Producto> findConStockYImagenAdmin(Pageable pageable);

    // Filtro combinado de admin: nombreOCodigo/conStock/conImagenes/habilitado son todos
    // opcionales (Boolean nullable = tri-estado: null = cualquiera). Se combinan con AND.
    // nombreOCodigo matchea nombre, codigo de barras O palabra clave (OR, una sola pasada) --
    // tambien usado por el buscador publico/admin findNombreOrCodigoBarra (con tri-state fijo
    // en TRUE para el publico) en vez de la cascada vieja de 3 queries secuenciales, ver
    // ProductosServiceImpl.findNombreOrCodigoBarra.
    // countQuery explicito obligatorio: con EXISTS + Page, sin countQuery propio Spring genera
    // uno automatico que puede devolver vacio aunque si haya datos.
    @Query(value = """
        SELECT p FROM Producto p
        LEFT JOIN FETCH p.codigoBarras cb
        LEFT JOIN p.palabraClave pk
        WHERE (:nombreOCodigo IS NULL
               OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%'))
               OR (cb IS NOT NULL AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%')))
               OR (pk IS NOT NULL AND LOWER(pk.nombre) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%'))))
          AND (:conStock IS NULL OR (:conStock = TRUE AND p.stock > 0) OR (:conStock = FALSE AND p.stock = 0))
          AND (:conImagenes IS NULL
               OR (:conImagenes = TRUE AND EXISTS (SELECT 1 FROM ProductoImagen pi WHERE pi.producto = p))
               OR (:conImagenes = FALSE AND NOT EXISTS (SELECT 1 FROM ProductoImagen pi WHERE pi.producto = p)))
          AND (:habilitado IS NULL OR (:habilitado = TRUE AND p.habilitado = '1') OR (:habilitado = FALSE AND p.habilitado <> '1'))
          AND (:todosLosCodigos = TRUE OR ((:codigoGenerado = TRUE
                AND (p.codigoBarrasGenerado = TRUE
                     OR (cb.codigoBarras IS NOT NULL AND UPPER(cb.codigoBarras) LIKE 'BRD-%')))
               OR ((:codigoGenerado IS NULL OR :codigoGenerado = FALSE)
                   AND (p.codigoBarrasGenerado IS NULL OR p.codigoBarrasGenerado = FALSE)
                   AND (cb.codigoBarras IS NULL OR UPPER(cb.codigoBarras) NOT LIKE 'BRD-%'))))
          AND (:fechaDesde IS NULL OR p.fechaCreacion >= :fechaDesde)
          AND (:fechaHasta IS NULL OR p.fechaCreacion <= :fechaHasta)
          AND ((:sinCategoria = TRUE AND pk IS NULL)
               OR ((:sinCategoria IS NULL OR :sinCategoria = FALSE)
                   AND (:categoria IS NULL OR (pk IS NOT NULL AND UPPER(pk.nombre) = UPPER(:categoria)))))
          AND p.esCatalogoInterno = false
        ORDER BY
          CASE WHEN :stockPrimero = TRUE AND p.stock <= 0 THEN 1 ELSE 0 END,
          CASE
            WHEN :nombreOCodigo IS NULL THEN 5
            WHEN cb IS NOT NULL AND LOWER(cb.codigoBarras) = LOWER(:nombreOCodigo) THEN 0
            WHEN LOWER(p.nombre) = LOWER(:nombreOCodigo) THEN 1
            WHEN cb IS NOT NULL AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT(:nombreOCodigo, '%')) THEN 2
            WHEN LOWER(p.nombre) LIKE LOWER(CONCAT(:nombreOCodigo, '%')) THEN 3
            ELSE 4
          END,
          p.id DESC
        """,
        countQuery = """
        SELECT COUNT(p) FROM Producto p
        LEFT JOIN p.codigoBarras cb
        LEFT JOIN p.palabraClave pk
        WHERE (:nombreOCodigo IS NULL
               OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%'))
               OR (cb IS NOT NULL AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%')))
               OR (pk IS NOT NULL AND LOWER(pk.nombre) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%'))))
          AND (:conStock IS NULL OR (:conStock = TRUE AND p.stock > 0) OR (:conStock = FALSE AND p.stock = 0))
          AND (:conImagenes IS NULL
               OR (:conImagenes = TRUE AND EXISTS (SELECT 1 FROM ProductoImagen pi WHERE pi.producto = p))
               OR (:conImagenes = FALSE AND NOT EXISTS (SELECT 1 FROM ProductoImagen pi WHERE pi.producto = p)))
          AND (:habilitado IS NULL OR (:habilitado = TRUE AND p.habilitado = '1') OR (:habilitado = FALSE AND p.habilitado <> '1'))
          AND (:todosLosCodigos = TRUE OR ((:codigoGenerado = TRUE
                AND (p.codigoBarrasGenerado = TRUE
                     OR (cb.codigoBarras IS NOT NULL AND UPPER(cb.codigoBarras) LIKE 'BRD-%')))
               OR ((:codigoGenerado IS NULL OR :codigoGenerado = FALSE)
                   AND (p.codigoBarrasGenerado IS NULL OR p.codigoBarrasGenerado = FALSE)
                   AND (cb.codigoBarras IS NULL OR UPPER(cb.codigoBarras) NOT LIKE 'BRD-%'))))
          AND (:fechaDesde IS NULL OR p.fechaCreacion >= :fechaDesde)
          AND (:fechaHasta IS NULL OR p.fechaCreacion <= :fechaHasta)
          AND ((:sinCategoria = TRUE AND pk IS NULL)
               OR ((:sinCategoria IS NULL OR :sinCategoria = FALSE)
                   AND (:categoria IS NULL OR (pk IS NOT NULL AND UPPER(pk.nombre) = UPPER(:categoria)))))
          AND p.esCatalogoInterno = false
        """)
    Page<Producto> buscarProductosAdminOrdenado(@Param("nombreOCodigo") String nombreOCodigo,
                                         @Param("conStock") Boolean conStock,
                                         @Param("conImagenes") Boolean conImagenes,
                                         @Param("habilitado") Boolean habilitado,
                                         @Param("codigoGenerado") Boolean codigoGenerado,
                                         @Param("todosLosCodigos") Boolean todosLosCodigos,
                                         @Param("fechaDesde") java.time.LocalDateTime fechaDesde,
                                         @Param("fechaHasta") java.time.LocalDateTime fechaHasta,
                                         @Param("categoria") String categoria,
                                         @Param("sinCategoria") Boolean sinCategoria,
                                         @Param("stockPrimero") Boolean stockPrimero,
                                         Pageable pageable);

    /** Mismo filtro de admin sin cambiar el orden (stockPrimero = null). Los llamadores de siempre no se tocan. */
    default Page<Producto> buscarProductosAdmin(String nombreOCodigo, Boolean conStock, Boolean conImagenes, Boolean habilitado,
                                                Boolean codigoGenerado, java.time.LocalDateTime fechaDesde, java.time.LocalDateTime fechaHasta,
                                                String categoria, Boolean sinCategoria, Pageable pageable) {
        return buscarProductosAdminOrdenado(nombreOCodigo, conStock, conImagenes, habilitado, codigoGenerado, null, fechaDesde, fechaHasta,
                categoria, sinCategoria, null, pageable);
    }

    // --- guardado ---
    Optional<Producto> findByCodigoBarras_CodigoBarrasAndNombre(String codigoBarras, String nombre);

    // --- detalle y admin ---
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Producto p WHERE p.id = :id")
    Optional<Producto> findByIdWithLock(@Param("id") Integer id);

    @Query("""
        SELECT new com.ventas.key.mis.productos.models.ProductoResumen(
            p.id, p.nombre, p.descripcion, p.stock, p.precioVenta, cb.codigoBarras,
            p.marca, p.contenido, p.habilitado, pk.id, pk.nombre
        )
        FROM Producto p
        LEFT JOIN p.codigoBarras cb
        LEFT JOIN p.palabraClave pk
        WHERE p.id = :id
    """)
    ProductoResumen findProductoConImagenes(@Param("id") int id);

    @Query("SELECT p FROM Producto p WHERE p.habilitado <> '1'")
    Page<Producto> findProductosNoHabilitados(Pageable pageable);

    Page<Producto> findByStock(int stock, Pageable pageable);

    @Query("SELECT p FROM Producto p WHERE NOT EXISTS (SELECT v FROM Variantes v WHERE v.producto.id = p.id)")
    List<Producto> findProductosSinVariantes();

    // --- carga rapida de imagenes: estado directo en producto, ver /v1/carga-imagenes/* ---
    List<Producto> findByEstadoImagenOrderByIdDesc(EstadoCargaImagen estadoImagen);

    /**
     * Nombres de las categorías (palabra clave) asignadas a productos que NO son internos, sin importar si tienen artículos o están
     * deshabilitados: para el filtro «Categoría» de Productos → Buscar. Quien llama normaliza (mayúsculas, sin repetidos, ordenado).
     */
    @Query("SELECT DISTINCT pc.nombre FROM Producto p JOIN p.palabraClave pc "
            + "WHERE (p.esCatalogoInterno = false OR p.esCatalogoInterno IS NULL) AND pc.nombre IS NOT NULL")
    List<String> nombresDeCategoriasAsignadas();
}
