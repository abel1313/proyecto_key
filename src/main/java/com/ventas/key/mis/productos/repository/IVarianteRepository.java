package com.ventas.key.mis.productos.repository;


import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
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
public interface IVarianteRepository extends BaseRepository<Variantes, Integer> {

    /**
     * El precio al que se vende el articulo, el mismo que muestra la tarjeta
     * (Variantes.precioACobrar): el descuento si el admin lo activo y es menor al normal, si no el
     * normal (el del articulo si tiene precio propio, si no el del modelo). Los filtros de precio lo
     * usan para que "min 100 / max 100" encuentre lo que en pantalla dice $100 (QA 2026-10-08).
     */
    String PRECIO_A_COBRAR = "(CASE WHEN v.usarDescuento = TRUE"
            + " AND (CASE WHEN v.precioVenta IS NOT NULL THEN v.precioRebaja ELSE p.precioRebaja END) > 0"
            + " AND (CASE WHEN v.precioVenta IS NOT NULL THEN v.precioRebaja ELSE p.precioRebaja END) < COALESCE(v.precioVenta, p.precioVenta)"
            + " THEN (CASE WHEN v.precioVenta IS NOT NULL THEN v.precioRebaja ELSE p.precioRebaja END)"
            + " ELSE COALESCE(v.precioVenta, p.precioVenta) END)";


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Variantes v WHERE v.id = :id")
    Optional<Variantes> findByIdWithLock(@Param("id") Integer id);

    List<Variantes> findByProductoId(Integer productoId);

    // Listado general de admin (getAll/findAllNew) sin ningun filtro de negocio -- ve todo
    // (deshabilitados, sin stock, sin imagen) salvo las variantes "sombra" de flores eternas,
    // que nunca deben aparecer como si fueran un producto navegable mas.
    // Excluye tambien las variantes de un BORRADOR de la carga rapida de imagenes: hasta que el
    // producto no tenga su codigo de barras real, solo debe verse en esa pantalla (ver
    // IProductosRepository.findBorradores).
    @Query(value = "SELECT v FROM Variantes v JOIN v.producto p LEFT JOIN p.codigoBarras cb " +
           "WHERE p.esCatalogoInterno = false " +
           "AND (p.codigoBarrasGenerado IS NULL OR p.codigoBarrasGenerado = FALSE) " +
           "AND (cb.codigoBarras IS NULL OR UPPER(cb.codigoBarras) NOT LIKE 'BRD-%')",
           countQuery = "SELECT COUNT(v) FROM Variantes v JOIN v.producto p LEFT JOIN p.codigoBarras cb " +
           "WHERE p.esCatalogoInterno = false " +
           "AND (p.codigoBarrasGenerado IS NULL OR p.codigoBarrasGenerado = FALSE) " +
           "AND (cb.codigoBarras IS NULL OR UPPER(cb.codigoBarras) NOT LIKE 'BRD-%')")
    Page<Variantes> findVisibleParaAdmin(Pageable pageable);

    // Resolver minimo para la ficha de producto publica: cuando el cliente entra por un link
    // directo/marcador a /tienda/detalle/{varianteId} sin haber pasado por el catalogo, el front
    // no tiene el productoId a mano (antes lo sacaba de GET /tienda/v1/getOne/{id}, que ahora es
    // solo ADMIN). Proyeccion directa al id en vez de la entidad completa -- no hay razon para
    // traer el resto de la variante solo para leer un campo.
    @Query("SELECT v.producto.id FROM Variantes v WHERE v.id = :varianteId")
    Optional<Integer> findProductoIdByVarianteId(@Param("varianteId") Integer varianteId);

    List<Variantes> findByProductoIdIn(List<Integer> productoIds);

    Page<Variantes> findByProductoId(Integer productoId, Pageable pageable);

    List<Variantes> findByProductoNombreContainingIgnoreCase(String nombre);
    Page<Variantes> findByProductoNombreContainingIgnoreCase(String nombre, Pageable pageable);
    Page<Variantes> findByStockGreaterThanAndProducto_HabilitadoAndProducto_NombreContainingIgnoreCase(int stock, char habilitado, String nombre, Pageable pageable);

    List<Variantes> findByProductoCodigoBarrasCodigoBarras(String codigoBarras);
    Page<Variantes> findByProductoCodigoBarrasCodigoBarras(String codigoBarras, Pageable pageable);
    /** Códigos que EMPIEZAN con lo escrito (WhatsApp: «Z11-01» para el código «Z11-01-#»). Solo se usa si el exacto no existe. */
    List<Variantes> findByProductoCodigoBarrasCodigoBarrasStartingWith(String inicioDeCodigo);

    // BUG 2026-07-13: el buscador admin (buscarPorCodigoBarrasPaginado) usaba el metodo exacto de
    // arriba, asi que "glpd" nunca encontraba "GLPD-066" -- mismo bug que en IProductosRepository
    // (findByCodigoBarrasContainingAdmin). Esta version parcial es la que ahora se usa ahi.
    Page<Variantes> findByProductoCodigoBarrasCodigoBarrasContainingIgnoreCase(String codigoBarras, Pageable pageable);
    Page<Variantes> findByStockGreaterThanAndProducto_Habilitado(int stock, char habilitado, Pageable pageable);
    Page<Variantes> findByStockGreaterThanAndProducto_HabilitadoAndProducto_CodigoBarras_CodigoBarrasContaining(int stock, char habilitado, String codigoBarras, Pageable pageable);

    // Para el digest diario de StockBajoScheduler -- excluye deshabilitadas y el catalogo interno
    // (variantes "sombra" de flores eternas, que nunca son vendibles por si solas).
    @Query("SELECT v FROM Variantes v JOIN FETCH v.producto p " +
           "WHERE v.stock <= :umbral AND v.habilitado = '1' AND p.esCatalogoInterno = false " +
           "ORDER BY v.stock ASC")
    List<Variantes> findConStockBajo(@Param("umbral") int umbral);

    // Antes era un metodo derivado y metia al catalogo del chatbot articulos DADOS DE BAJA y los productos
    // "sombra" de uso interno (flores eternas): el bot los ofrecia a los clientes (auditoria 2026-11-04).
    @Query(value = "SELECT v FROM Variantes v JOIN v.producto p " +
                   "WHERE v.stock > :stock AND p.habilitado = :habilitado AND v.habilitado = '1' " +
                   "AND p.esCatalogoInterno = false",
           countQuery = "SELECT COUNT(v) FROM Variantes v JOIN v.producto p " +
                        "WHERE v.stock > :stock AND p.habilitado = :habilitado AND v.habilitado = '1' " +
                        "AND p.esCatalogoInterno = false")
    Page<Variantes> findByStockGreaterThanAndProductoHabilitado(@Param("stock") int stock,
                                                                @Param("habilitado") char habilitado,
                                                                Pageable pageable);

    /**
     * Articulos a la venta que coinciden con una palabra que escribio el cliente (nombre del modelo, marca, presentacion, color, descripcion o codigo de barras).
     * El catalogo general que ve el chatbot se corta en 1000 articulos sin orden, asi que uno recien creado podia quedar fuera ("no encontre
     * producto1" teniendolo con stock, reportado 2026-11-03): estas coincidencias se agregan siempre, sin depender de ese corte.
     */
    @Query("""
            SELECT v FROM Variantes v
              JOIN v.producto p
              LEFT JOIN p.codigoBarras cb
            WHERE v.stock > 0
              AND v.habilitado = '1'
              AND p.habilitado = '1'
              AND p.esCatalogoInterno = false
              AND ( LOWER(p.nombre) LIKE LOWER(CONCAT('%', :t, '%'))
                 OR LOWER(v.marca) LIKE LOWER(CONCAT('%', :t, '%'))
                 OR LOWER(v.presentacion) LIKE LOWER(CONCAT('%', :t, '%'))
                 OR LOWER(v.color) LIKE LOWER(CONCAT('%', :t, '%'))
                 OR LOWER(v.descripcion) LIKE LOWER(CONCAT('%', :t, '%'))
                 OR LOWER(p.descripcion) LIKE LOWER(CONCAT('%', :t, '%'))
                 OR cb.codigoBarras = :t
                 OR (:parcial = TRUE AND cb.codigoBarras LIKE CONCAT('%', :t, '%')) )
            ORDER BY v.id DESC
            """)
    List<Variantes> buscarCoincidenciasParaChatbot(@Param("t") String termino,
                                                   @Param("parcial") boolean codigoParcial,
                                                   Pageable pageable);

    @Query("SELECT v FROM Variantes v WHERE v.stock = 0 AND v.producto.habilitado <> '1'")
    Page<Variantes> findVariantesSinStockDeshabilitadas(Pageable pageable);

    /** Fase E (bot de WhatsApp): los artículos que la tienda ofrece hoy, con su producto, para buscarlos por nombre con tolerancia a errores de dedo. */
    @Query("""
        SELECT v FROM Variantes v JOIN FETCH v.producto p
        WHERE v.stock > 0 AND p.habilitado = '1' AND v.habilitado = '1' AND p.esCatalogoInterno = false
          AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)
        """)
    List<Variantes> ofrecidasParaBuscarPorNombre();

    /**
     * C2-02 (2026-12-10): los artículos que existen y están habilitados pero HOY no se ofrecen (sin stock o sin foto). Solo sirve para poder decirle al
     * cliente «de momento no contamos con este producto» cuando lo nombra; nunca se le muestran ni se agregan.
     */
    @Query("""
        SELECT v FROM Variantes v JOIN FETCH v.producto p
        WHERE p.habilitado = '1' AND v.habilitado = '1' AND p.esCatalogoInterno = false
          AND (v.stock <= 0 OR NOT EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v))
        """)
    List<Variantes> existentesQueNoSeOfrecen();

    List<Variantes> findByProductoIdAndHabilitado(Integer productoId, char habilitado);
    List<Variantes> findByProductoIdAndHabilitadoOrderByIdDesc(Integer productoId, char habilitado);

    // Stock bajo = todavía se puede vender (stock > 0) pero se está agotando.
    // No incluye stock = 0 — eso ya se cubre en findVariantesSinStockDeshabilitadas.
    @Query("SELECT COUNT(v) FROM Variantes v WHERE v.stock > 0 AND v.stock < :umbral AND v.producto.habilitado = '1'")
    long countStockBajo(@Param("umbral") int umbral);

    // --- búsqueda por palabra clave ---
    Page<Variantes> findByPalabraClave_NombreIgnoreCase(String nombre, Pageable pageable);
    Page<Variantes> findByStockGreaterThanAndProducto_HabilitadoAndPalabraClave_NombreIgnoreCase(int stock, char habilitado, String nombre, Pageable pageable);

    // Igual que el de arriba, pero la categoria tambien cuenta cuando esta puesta en el MODELO
    // (Producto.palabraClave) y no en la variante. La pantalla "Agregar modelo" captura la
    // categoria del producto y "Agregar producto" la de la variante: con el filtro que solo miraba
    // la variante, un producto categorizado unicamente en el modelo quedaba fuera del catalogo que
    // se le manda al chatbot -- el bot contestaba que no habia nada de esa categoria teniendolo en
    // stock. La categoria de la variante sigue mandando cuando existe; la del modelo solo entra
    // como respaldo (vpc IS NULL).
    @Query("""
            SELECT v FROM Variantes v
              JOIN v.producto p
              LEFT JOIN v.palabraClave vpc
              LEFT JOIN p.palabraClave ppc
            WHERE v.stock > :stock
              AND p.habilitado = :habilitado
              AND v.habilitado = '1'
              AND p.esCatalogoInterno = false
              AND ( LOWER(vpc.nombre) = LOWER(:nombre)
                 OR (vpc IS NULL AND LOWER(ppc.nombre) = LOWER(:nombre)) )
            """)
    List<Variantes> buscarParaChatbotPorCategoria(@Param("stock") int stock,
                                                  @Param("habilitado") char habilitado,
                                                  @Param("nombre") String nombre,
                                                  Pageable pageable);

    // --- listado público: stock + habilitado (producto Y variante) + con imagen (cliente normal) ---
    // JOIN FETCH del grafo que el DTO de resumen siempre lee (producto, su codigo de barras y la
    // palabra clave): sin el, cada variante de la pagina disparaba un SELECT extra por asociacion
    // porque las tres son EAGER. countQuery explicito obligatorio al usar fetch join con Page.
    @Query(value = "SELECT v FROM Variantes v " +
           "JOIN FETCH v.producto p " +
           "LEFT JOIN FETCH p.codigoBarras " +
           "LEFT JOIN FETCH v.palabraClave " +
           "WHERE v.stock > 0 AND p.habilitado = '1' AND v.habilitado = '1' AND p.esCatalogoInterno = false " +
           "AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)",
           countQuery = "SELECT COUNT(v) FROM Variantes v WHERE v.stock > 0 AND v.producto.habilitado = '1' " +
           "AND v.habilitado = '1' AND v.producto.esCatalogoInterno = false " +
           "AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)")
    Page<Variantes> findConStockYImagenPublico(Pageable pageable);

    @Query("SELECT v FROM Variantes v WHERE v.stock > 0 AND v.producto.habilitado = '1' AND v.habilitado = '1' " +
           "AND v.producto.codigoBarras.codigoBarras LIKE CONCAT('%', :codigoBarras, '%') " +
           "AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)")
    Page<Variantes> findByCodigoBarrasPublico(@Param("codigoBarras") String codigoBarras, Pageable pageable);

    @Query("SELECT v FROM Variantes v WHERE v.stock > 0 AND v.producto.habilitado = '1' AND v.habilitado = '1' " +
           "AND LOWER(v.palabraClave.nombre) = LOWER(:nombre) " +
           "AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)")
    Page<Variantes> findByPalabraClavePublico(@Param("nombre") String nombre, Pageable pageable);

    @Query("SELECT v FROM Variantes v WHERE v.stock > 0 AND v.producto.habilitado = '1' AND v.habilitado = '1' " +
           "AND LOWER(v.producto.nombre) LIKE LOWER(CONCAT('%', :nombre, '%')) " +
           "AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)")
    Page<Variantes> findByNombrePublico(@Param("nombre") String nombre, Pageable pageable);

    // --- filtros de admin (ve todo, sin restriccion de habilitado salvo el filtro elegido) ---
    Page<Variantes> findByStock(int stock, Pageable pageable);
    Page<Variantes> findByStockGreaterThan(int stock, Pageable pageable);

    @Query("SELECT v FROM Variantes v WHERE EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)")
    Page<Variantes> findConImagen(Pageable pageable);

    @Query("SELECT v FROM Variantes v WHERE v.stock > 0 " +
           "AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)")
    Page<Variantes> findConStockYImagenAdmin(Pageable pageable);

    // El ORDER BY pone primero la coincidencia EXACTA del codigo de barras, despues el nombre
    // exacto, despues las que empiezan con el termino, y al final el resto. Sin el, el LIKE
    // '%termino%' devolvia todo mezclado en orden de inserccion: buscar "1336" traia veinte
    // filas que contenian ese texto y el H1336 real podia quedar en la pagina 2, asi que en la
    // practica parecia que no existia (reportado 2026-09-22). Con :nombreOCodigo nulo todas las
    // filas caen en el mismo grupo y el orden queda por id, como antes.
    //
    // Filtro combinado de admin: nombreOCodigo/conStock/conImagenes/habilitado son todos
    // opcionales (Boolean nullable = tri-estado: null = cualquiera). Se combinan con AND.
    // habilitado usa v.habilitado (de la variante), no v.producto.habilitado.
    // nombreOCodigo matchea nombre, codigo de barras O palabra clave (OR, una sola pasada) --
    // tambien usado por el buscador publico/admin /v1/buscar en vez de la cascada vieja de 3
    // queries secuenciales, ver VarianteServiceImpl.buscarVariantes.
    // countQuery explicito obligatorio: con EXISTS + Page, sin countQuery propio Spring genera
    // uno automatico que puede devolver vacio aunque si haya datos.
    // El SELECT trae con JOIN FETCH producto + codigo de barras + palabra clave porque el DTO de
    // resumen lee las tres en cada fila y son EAGER: sin el fetch, cada variante de la pagina
    // costaba 3 SELECT extra. El count usa los mismos joins pero sin FETCH (no se permite fetch
    // en un COUNT). Los joins ademas son explicitos y LEFT donde toca: escribir
    // v.producto.codigoBarras.codigoBarras dentro de un OR genera un INNER JOIN implicito que
    // descarta de TODO el resultado a las variantes cuyo producto no tiene codigo de barras,
    // aunque hubieran matcheado por nombre o palabra clave.
    @Query(value = """
        SELECT v FROM Variantes v
        JOIN FETCH v.producto p
        LEFT JOIN FETCH p.codigoBarras cb
        LEFT JOIN FETCH v.palabraClave pc
        LEFT JOIN p.palabraClave ppc
        WHERE (:nombreOCodigo IS NULL
               OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%'))
               OR (cb IS NOT NULL
                   AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%')))
               OR (pc IS NOT NULL AND LOWER(pc.nombre) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%'))))
          AND (:conStock IS NULL OR (:conStock = TRUE AND v.stock > 0) OR (:conStock = FALSE AND v.stock = 0))
          AND (:conImagenes IS NULL
               OR (:conImagenes = TRUE AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v))
               OR (:conImagenes = FALSE AND NOT EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)))
          AND (:habilitado IS NULL
               OR (:habilitado = TRUE AND v.habilitado = '1' AND p.habilitado = '1')
               OR (:habilitado = FALSE AND (v.habilitado <> '1' OR p.habilitado <> '1')))
          AND (:todosLosCodigos = TRUE OR ((:codigoGenerado = TRUE
                AND (p.codigoBarrasGenerado = TRUE
                     OR (cb.codigoBarras IS NOT NULL AND UPPER(cb.codigoBarras) LIKE 'BRD-%')))
               OR ((:codigoGenerado IS NULL OR :codigoGenerado = FALSE)
                   AND (p.codigoBarrasGenerado IS NULL OR p.codigoBarrasGenerado = FALSE)
                   AND (cb.codigoBarras IS NULL OR UPPER(cb.codigoBarras) NOT LIKE 'BRD-%'))))
          AND (:fechaDesde IS NULL OR v.fechaCreacion >= :fechaDesde)
          AND (:fechaHasta IS NULL OR v.fechaCreacion <= :fechaHasta)
          AND (:talla IS NULL OR LOWER(v.talla) = LOWER(:talla))
          AND (:color IS NULL OR LOWER(v.color) = LOWER(:color))
          AND (:marca IS NULL OR LOWER(v.marca) = LOWER(:marca))
          AND (:categoria IS NULL OR UPPER(COALESCE(pc.nombre, ppc.nombre)) = UPPER(:categoria))
          AND (:precioMin IS NULL OR """ + PRECIO_A_COBRAR + """
           >= :precioMin)
          AND (:precioMax IS NULL OR """ + PRECIO_A_COBRAR + """
           <= :precioMax)
          AND p.esCatalogoInterno = false
        ORDER BY
          CASE
            WHEN :nombreOCodigo IS NULL THEN 5
            WHEN cb IS NOT NULL AND LOWER(cb.codigoBarras) = LOWER(:nombreOCodigo) THEN 0
            WHEN LOWER(p.nombre) = LOWER(:nombreOCodigo) THEN 1
            WHEN cb IS NOT NULL AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT(:nombreOCodigo, '%')) THEN 2
            WHEN LOWER(p.nombre) LIKE LOWER(CONCAT(:nombreOCodigo, '%')) THEN 3
            ELSE 4
          END,
          v.id DESC
        """,
        countQuery = """
        SELECT COUNT(v) FROM Variantes v
        JOIN v.producto p
        LEFT JOIN p.codigoBarras cb
        LEFT JOIN v.palabraClave pc
        LEFT JOIN p.palabraClave ppc
        WHERE (:nombreOCodigo IS NULL
               OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%'))
               OR (cb IS NOT NULL
                   AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%')))
               OR (pc IS NOT NULL AND LOWER(pc.nombre) LIKE LOWER(CONCAT('%', :nombreOCodigo, '%'))))
          AND (:conStock IS NULL OR (:conStock = TRUE AND v.stock > 0) OR (:conStock = FALSE AND v.stock = 0))
          AND (:conImagenes IS NULL
               OR (:conImagenes = TRUE AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v))
               OR (:conImagenes = FALSE AND NOT EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)))
          AND (:habilitado IS NULL
               OR (:habilitado = TRUE AND v.habilitado = '1' AND p.habilitado = '1')
               OR (:habilitado = FALSE AND (v.habilitado <> '1' OR p.habilitado <> '1')))
          AND (:todosLosCodigos = TRUE OR ((:codigoGenerado = TRUE
                AND (p.codigoBarrasGenerado = TRUE
                     OR (cb.codigoBarras IS NOT NULL AND UPPER(cb.codigoBarras) LIKE 'BRD-%')))
               OR ((:codigoGenerado IS NULL OR :codigoGenerado = FALSE)
                   AND (p.codigoBarrasGenerado IS NULL OR p.codigoBarrasGenerado = FALSE)
                   AND (cb.codigoBarras IS NULL OR UPPER(cb.codigoBarras) NOT LIKE 'BRD-%'))))
          AND (:fechaDesde IS NULL OR v.fechaCreacion >= :fechaDesde)
          AND (:fechaHasta IS NULL OR v.fechaCreacion <= :fechaHasta)
          AND (:talla IS NULL OR LOWER(v.talla) = LOWER(:talla))
          AND (:color IS NULL OR LOWER(v.color) = LOWER(:color))
          AND (:marca IS NULL OR LOWER(v.marca) = LOWER(:marca))
          AND (:categoria IS NULL OR UPPER(COALESCE(pc.nombre, ppc.nombre)) = UPPER(:categoria))
          AND (:precioMin IS NULL OR """ + PRECIO_A_COBRAR + """
           >= :precioMin)
          AND (:precioMax IS NULL OR """ + PRECIO_A_COBRAR + """
           <= :precioMax)
          AND p.esCatalogoInterno = false
        """)
    Page<Variantes> buscarVariantesAdmin(@Param("nombreOCodigo") String nombreOCodigo,
                                          @Param("conStock") Boolean conStock,
                                          @Param("conImagenes") Boolean conImagenes,
                                          @Param("habilitado") Boolean habilitado,
                                          @Param("codigoGenerado") Boolean codigoGenerado,
                                          @Param("todosLosCodigos") Boolean todosLosCodigos,
                                          @Param("fechaDesde") java.time.LocalDateTime fechaDesde,
                                          @Param("fechaHasta") java.time.LocalDateTime fechaHasta,
                                          @Param("talla") String talla,
                                          @Param("color") String color,
                                          @Param("marca") String marca,
                                          @Param("precioMin") Double precioMin,
                                          @Param("precioMax") Double precioMax,
                                          @Param("categoria") String categoria,
                                          Pageable pageable);

    // Buscador de "Agregar / Cambiar articulo" en el detalle de un pedido (QA 2026-10-06): solo lo
    // que se puede vender ahora. Antes usaba /buscar, que para el admin trae tambien los articulos
    // sin stock y los deshabilitados: se elegian y el back los rechazaba al guardar. Stock > 0 en el
    // articulo Y en el modelo porque el pedido descuenta de los dos (ArticuloDisponible.disponible).
    // No exige imagen: en mostrador se vende aunque el articulo no tenga foto.
    @Query(value = """
        SELECT v FROM Variantes v
        JOIN FETCH v.producto p
        LEFT JOIN FETCH p.codigoBarras cb
        LEFT JOIN FETCH v.palabraClave pc
        WHERE v.stock > 0 AND p.stock > 0 AND v.habilitado = '1' AND p.habilitado = '1'
          AND p.esCatalogoInterno = false
          AND (LOWER(p.nombre) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(v.marca) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR (pc IS NOT NULL AND LOWER(pc.nombre) LIKE LOWER(CONCAT('%', :termino, '%')))
               OR (cb IS NOT NULL AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT('%', :termino, '%'))))
        ORDER BY
          CASE
            WHEN cb IS NOT NULL AND LOWER(cb.codigoBarras) = LOWER(:termino) THEN 0
            WHEN LOWER(p.nombre) = LOWER(:termino) THEN 1
            WHEN cb IS NOT NULL AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT(:termino, '%')) THEN 2
            WHEN LOWER(p.nombre) LIKE LOWER(CONCAT(:termino, '%')) THEN 3
            ELSE 4
          END,
          v.id DESC
        """,
        countQuery = """
        SELECT COUNT(v) FROM Variantes v
        JOIN v.producto p
        LEFT JOIN p.codigoBarras cb
        LEFT JOIN v.palabraClave pc
        WHERE v.stock > 0 AND p.stock > 0 AND v.habilitado = '1' AND p.habilitado = '1'
          AND p.esCatalogoInterno = false
          AND (LOWER(p.nombre) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(v.marca) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR (pc IS NOT NULL AND LOWER(pc.nombre) LIKE LOWER(CONCAT('%', :termino, '%')))
               OR (cb IS NOT NULL AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT('%', :termino, '%'))))
        """)
    Page<Variantes> buscarVariantesParaPedido(@Param("termino") String termino, Pageable pageable);

    // Catalogo publico con filtros: mismas restricciones de visibilidad que findConStockYImagenPublico
    // (stock>0, producto y variante habilitados, con imagen) + termino/precioMin/precioMax/talla/
    // color/marca opcionales (tri-estado, se combinan con AND). talla/color/marca son match exacto
    // (pensado para dropdowns poblados con /tienda/v1/filtros-disponibles, no texto libre).
    // Mismo criterio que buscarVariantesAdmin: JOIN FETCH del grafo que lee el DTO (producto,
    // codigo de barras, palabra clave) para no pagar 3 SELECT extra por variante, y joins
    // explicitos LEFT sobre codigoBarras para no perder variantes cuyo producto no lo tiene.
    @Query(value = """
        SELECT v FROM Variantes v
        JOIN FETCH v.producto p
        LEFT JOIN FETCH p.codigoBarras cb
        LEFT JOIN FETCH v.palabraClave pc
        LEFT JOIN p.palabraClave ppc
        WHERE v.stock > 0 AND p.habilitado = '1' AND v.habilitado = '1' AND p.esCatalogoInterno = false
          AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)
          AND (:termino IS NULL
               OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(v.marca) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR (pc IS NOT NULL AND LOWER(pc.nombre) LIKE LOWER(CONCAT('%', :termino, '%')))
               OR (cb IS NOT NULL
                   AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT('%', :termino, '%'))))
          AND (:precioMin IS NULL OR """ + PRECIO_A_COBRAR + """
           >= :precioMin)
          AND (:precioMax IS NULL OR """ + PRECIO_A_COBRAR + """
           <= :precioMax)
          AND (:talla IS NULL OR LOWER(v.talla) = LOWER(:talla))
          AND (:color IS NULL OR LOWER(v.color) = LOWER(:color))
          AND (:marca IS NULL OR LOWER(v.marca) = LOWER(:marca))
          AND (:categoria IS NULL OR UPPER(COALESCE(pc.nombre, ppc.nombre)) = UPPER(:categoria))
        """,
        countQuery = """
        SELECT COUNT(v) FROM Variantes v
        JOIN v.producto p
        LEFT JOIN p.codigoBarras cb
        LEFT JOIN v.palabraClave pc
        LEFT JOIN p.palabraClave ppc
        WHERE v.stock > 0 AND p.habilitado = '1' AND v.habilitado = '1' AND p.esCatalogoInterno = false
          AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v)
          AND (:termino IS NULL
               OR LOWER(p.nombre) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR LOWER(v.marca) LIKE LOWER(CONCAT('%', :termino, '%'))
               OR (pc IS NOT NULL AND LOWER(pc.nombre) LIKE LOWER(CONCAT('%', :termino, '%')))
               OR (cb IS NOT NULL
                   AND LOWER(cb.codigoBarras) LIKE LOWER(CONCAT('%', :termino, '%'))))
          AND (:precioMin IS NULL OR """ + PRECIO_A_COBRAR + """
           >= :precioMin)
          AND (:precioMax IS NULL OR """ + PRECIO_A_COBRAR + """
           <= :precioMax)
          AND (:talla IS NULL OR LOWER(v.talla) = LOWER(:talla))
          AND (:color IS NULL OR LOWER(v.color) = LOWER(:color))
          AND (:marca IS NULL OR LOWER(v.marca) = LOWER(:marca))
          AND (:categoria IS NULL OR UPPER(COALESCE(pc.nombre, ppc.nombre)) = UPPER(:categoria))
        """)
    Page<Variantes> buscarVariantesPublicoFiltrado(@Param("termino") String termino,
                                                     @Param("precioMin") Double precioMin,
                                                     @Param("precioMax") Double precioMax,
                                                     @Param("talla") String talla,
                                                     @Param("color") String color,
                                                     @Param("marca") String marca,
                                                     @Param("categoria") String categoria,
                                                     Pageable pageable);

    // Categorias (palabra clave) del catalogo visible al publico, en MAYUSCULAS y sin repetir. Categoria efectiva = la del articulo y, si no tiene, la de su
    // producto (una categoria puesta solo en el producto tambien cuenta).
    @Query("SELECT DISTINCT UPPER(COALESCE(pc.nombre, ppc.nombre)) FROM Variantes v JOIN v.producto p "
         + "LEFT JOIN v.palabraClave pc LEFT JOIN p.palabraClave ppc "
         + "WHERE v.stock > 0 AND p.habilitado = '1' AND v.habilitado = '1' AND p.esCatalogoInterno = false "
         + "AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v) "
         + "AND COALESCE(pc.nombre, ppc.nombre) IS NOT NULL ORDER BY UPPER(COALESCE(pc.nombre, ppc.nombre))")
    java.util.List<String> findCategoriasDisponiblesPublico();

    // Valores disponibles para poblar los filtros en el front (solo del catalogo visible al publico).
    @Query("SELECT DISTINCT v.talla FROM Variantes v WHERE v.stock > 0 AND v.producto.habilitado = '1' " +
           "AND v.habilitado = '1' AND v.producto.esCatalogoInterno = false " +
           "AND v.talla IS NOT NULL AND v.talla <> '' ORDER BY v.talla")
    List<String> findTallasDisponiblesPublico();

    @Query("SELECT DISTINCT v.color FROM Variantes v WHERE v.stock > 0 AND v.producto.habilitado = '1' " +
           "AND v.habilitado = '1' AND v.producto.esCatalogoInterno = false " +
           "AND v.color IS NOT NULL AND v.color <> '' ORDER BY v.color")
    List<String> findColoresDisponiblesPublico();

    @Query("SELECT DISTINCT v.marca FROM Variantes v WHERE v.stock > 0 AND v.producto.habilitado = '1' " +
           "AND v.habilitado = '1' AND v.producto.esCatalogoInterno = false " +
           "AND v.marca IS NOT NULL AND v.marca <> '' ORDER BY v.marca")
    List<String> findMarcasDisponiblesPublico();

    // Object[] como tipo de retorno directo hace que Spring Data trate el metodo como
    // "collection query" y anide la fila real en result[0] en vez de venir aplanada
    // (ver mismo patron/comentario en IVentaRepository.sumVentasRaw). Por eso se expone
    // como List<Object[]> y se aplana en el metodo default.
    @Query("SELECT MIN(COALESCE(v.precioVenta, v.producto.precioVenta)), MAX(COALESCE(v.precioVenta, v.producto.precioVenta)) FROM Variantes v " +
           "WHERE v.stock > 0 AND v.producto.habilitado = '1' AND v.habilitado = '1' " +
           "AND v.producto.esCatalogoInterno = false")
    List<Object[]> findRangoPreciosPublicoRaw();

    default Object[] findRangoPreciosPublico() {
        List<Object[]> filas = findRangoPreciosPublicoRaw();
        return filas.isEmpty() ? new Object[]{null, null} : filas.get(0);
    }

    // --- búsqueda para chatbot: por nombre de producto, marca o palabra clave ---
    // Encontrado 2026-09-06: a diferencia de findConStockYImagenPublico/findCatalogoPublico
    // (mismo criterio de visibilidad de cliente en el resto del catálogo), a esta le faltaba el
    // filtro "con imagen" -- el chatbot podía traer y mostrarle al cliente una tarjeta de un
    // producto sin fotos.
    @Query(value = "SELECT v FROM Variantes v LEFT JOIN v.palabraClave pc " +
                   "WHERE v.stock > 0 AND v.producto.habilitado = '1' AND v.habilitado = '1' " +
                   "AND v.producto.esCatalogoInterno = false " +
                   "AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v) " +
                   "AND (LOWER(v.producto.nombre) LIKE LOWER(CONCAT('%', :q, '%')) " +
                   "OR LOWER(v.marca) LIKE LOWER(CONCAT('%', :q, '%')) " +
                   "OR LOWER(v.descripcion) LIKE LOWER(CONCAT('%', :q, '%')) " +
                   "OR LOWER(v.producto.descripcion) LIKE LOWER(CONCAT('%', :q, '%')) " +
                   "OR LOWER(v.color) LIKE LOWER(CONCAT('%', :q, '%')) " +
                   "OR (pc IS NOT NULL AND LOWER(pc.nombre) LIKE LOWER(CONCAT('%', :q, '%'))) " +
                   "OR (v.producto.codigoBarras IS NOT NULL AND (v.producto.codigoBarras.codigoBarras = :q " +
                   "OR (:parcial = TRUE AND v.producto.codigoBarras.codigoBarras LIKE CONCAT('%', :q, '%')))))",
           countQuery = "SELECT COUNT(v) FROM Variantes v LEFT JOIN v.palabraClave pc " +
                        "WHERE v.stock > 0 AND v.producto.habilitado = '1' AND v.habilitado = '1' " +
                        "AND v.producto.esCatalogoInterno = false " +
                        "AND EXISTS (SELECT 1 FROM VarianteImagen vi WHERE vi.variante = v) " +
                        "AND (LOWER(v.producto.nombre) LIKE LOWER(CONCAT('%', :q, '%')) " +
                        "OR LOWER(v.marca) LIKE LOWER(CONCAT('%', :q, '%')) " +
                   "OR LOWER(v.descripcion) LIKE LOWER(CONCAT('%', :q, '%')) " +
                   "OR LOWER(v.producto.descripcion) LIKE LOWER(CONCAT('%', :q, '%')) " +
                   "OR LOWER(v.color) LIKE LOWER(CONCAT('%', :q, '%')) " +
                        "OR (pc IS NOT NULL AND LOWER(pc.nombre) LIKE LOWER(CONCAT('%', :q, '%'))) " +
                        "OR (v.producto.codigoBarras IS NOT NULL AND (v.producto.codigoBarras.codigoBarras = :q " +
                   "OR (:parcial = TRUE AND v.producto.codigoBarras.codigoBarras LIKE CONCAT('%', :q, '%')))))")
    // codigoParcial: solo para quien puede ver codigos de barras (admin). A un cliente solo le coincide el codigo COMPLETO: con LIKE se podia
    // reconstruir un codigo digito por digito probando /v1/chatbot/buscar?q=7501, q=75012... (auditoria 2026-11-04).
    Page<Variantes> buscarParaChatbot(@Param("q") String q, @Param("parcial") boolean codigoParcial, Pageable pageable);
}
