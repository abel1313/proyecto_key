package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.Utils.NombreArchivoImagen;
import com.ventas.key.mis.productos.Utils.TextoSinCodigo;
import com.ventas.key.mis.productos.config.RabbitMQConfig;
import com.ventas.key.mis.productos.dto.CompletarProductoDto;
import com.ventas.key.mis.productos.dto.EstadoCargaProductoDto;
import com.ventas.key.mis.productos.entity.CodigoBarra;
import com.ventas.key.mis.productos.entity.EstadoCargaImagen;
import com.ventas.key.mis.productos.entity.Producto;
import com.ventas.key.mis.productos.entity.ProductoImagen;
import com.ventas.key.mis.productos.entity.productoVariantes.VarianteImagen;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.exeption.ExceptionOperacionNoPermitida;
import com.ventas.key.mis.productos.exeption.ExceptionServicioExterno;
import com.ventas.key.mis.productos.exeption.ExceptionDataNotFound;
import com.ventas.key.mis.productos.exeption.ExceptionDuplicado;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.hexagonal.infraestructura.ImageneClienteDisco;
import com.ventas.key.mis.productos.hexagonal.infraestructura.dto.ImagenDto;
import com.ventas.key.mis.productos.repository.ICodigoBarrasRepository;
import com.ventas.key.mis.productos.repository.IImagenRepository;
import com.ventas.key.mis.productos.repository.IPalabraClaveRepository;
import com.ventas.key.mis.productos.repository.IProductoImagenRepository;
import com.ventas.key.mis.productos.repository.IProductosRepository;
import com.ventas.key.mis.productos.repository.IVarianteImagenRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import com.ventas.key.mis.productos.service.api.ICargaImagenService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CargaImagenesServiceImpl implements ICargaImagenService {

    private final IProductosRepository iProductosRepository;
    private final IVarianteRepository iVarianteRepository;
    private final IProductoImagenRepository iProductoImagenRepository;
    private final IVarianteImagenRepository iVarianteImagenRepository;
    private final IImagenRepository iImagenRepository;
    private final ICodigoBarrasRepository iCodigoBarrasRepository;
    private final IPalabraClaveRepository iPalabraClaveRepository;
    private final ImageneClienteDisco imageneClienteDisco;
    private final CacheService cacheService;
    private final RabbitTemplate rabbitTemplate;

    @Value("${api.imagenes}")
    private String endpointImagenes;

    @PostConstruct
    public void normalizarEndpoints() {
        if (!endpointImagenes.endsWith("/")) endpointImagenes = endpointImagenes + "/";
    }

    @Override
    @Transactional
    public EstadoCargaProductoDto crearBorrador() {
        CodigoBarra codigoBarras = new CodigoBarra();
        codigoBarras.setCodigoBarras(generarCodigoBarrasTemporal());
        codigoBarras = iCodigoBarrasRepository.save(codigoBarras);

        Producto producto = getProducto(codigoBarras);
        producto = iProductosRepository.save(producto);

        Variantes variante = new Variantes();
        variante.setProducto(producto);
        variante.setStock(1);
        variante = iVarianteRepository.save(variante);

        // El listado admin/no-habilitados esta cacheado y es donde se ven los borradores;
        // sin este evict el borrador recien creado no aparece hasta que la subida async
        // termine con exito (que es el otro punto donde se limpia cache) — y si la subida
        // falla, no aparece nunca hasta que expire la cache.
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }

        return new EstadoCargaProductoDto(producto.getId(), variante.getId(), EstadoCargaImagen.PENDIENTE, null, null, null);
    }

    private static Producto getProducto(CodigoBarra codigoBarras) {
        Producto producto = new Producto();
        producto.setStock(1);
        producto.setHabilitado('0');
        // La tabla producto tiene varias columnas NOT NULL preexistentes (nombre, precio_costo,
        // piezas, precio_venta, precio_rebaja — la migracion de carga rapida no las toco).
        // Placeholders vacios/cero igual que codigoBarrasGenerado: se pisan en cuanto el front
        // manda los datos reales via /completar. El borrador nace deshabilitado, asi que estos
        // valores nunca se ven en el catalogo publico.
        producto.setNombre("");
        producto.setPrecioCosto(0.0);
        producto.setPiezas(0.0);
        producto.setColor("");
        producto.setPrecioVenta(0.0);
        producto.setPrecioRebaja(0.0);
        producto.setCodigoBarras(codigoBarras);
        producto.setCodigoBarrasGenerado(true);
        producto.setEstadoImagen(EstadoCargaImagen.PENDIENTE);
        return producto;
    }

    @Override
    @Transactional
    public EstadoCargaProductoDto marcarPendienteParaReintento(Integer productoId) {
        Producto producto = iProductosRepository.findById(productoId)
                .orElseThrow(() -> new ExceptionDataNotFound("No existe el producto borrador con id: " + productoId));
        Variantes variante = iVarianteRepository.findByProductoId(productoId).stream().findFirst()
                .orElseThrow(() -> new ExceptionDataNotFound("El producto " + productoId + " no tiene artículo asociado"));

        producto.setEstadoImagen(EstadoCargaImagen.PENDIENTE);
        producto.setMensajeErrorImagen(null);
        iProductosRepository.save(producto);

        return new EstadoCargaProductoDto(producto.getId(), variante.getId(), EstadoCargaImagen.PENDIENTE, null, null, null);
    }

    // Se llama desde el controller (bean externo), nunca desde crearBorrador()/marcarPendienteParaReintento()
    // de este mismo servicio: si se llamara con "this." el proxy de Spring no la ejecutaria async.
    // Corre en el pool acotado "cargaImagenesExecutor" (ver AsyncConfig) para que subir muchas
    // imagenes seguidas no dispare un hilo sin limite por cada una.
    @Async("cargaImagenesExecutor")
    @Override
    public void subirImagenAsync(Integer productoId, Integer varianteId, byte[] bytes, String nombreArchivo) {
        try {
            ImagenDto imagenSubida = subirImagenAMicro(bytes, nombreArchivo);

            Producto producto = iProductosRepository.findById(productoId)
                    .orElseThrow(() -> new ExceptionDataNotFound("No existe el producto: " + productoId));
            Variantes variante = iVarianteRepository.findById(varianteId)
                    .orElseThrow(() -> new ExceptionDataNotFound("No existe el artículo: " + varianteId));

            ProductoImagen productoImagen = new ProductoImagen();
            productoImagen.setProducto(producto);
            productoImagen.setImagen(iImagenRepository.getReferenceById(imagenSubida.getId()));
            productoImagen.setPrincipal(true);
            iProductoImagenRepository.save(productoImagen);

            VarianteImagen varianteImagen = new VarianteImagen();
            varianteImagen.setVariante(variante);
            varianteImagen.setImagen(iImagenRepository.getReferenceById(imagenSubida.getId()));
            varianteImagen.setPrincipal(true);
            iVarianteImagenRepository.save(varianteImagen);

            producto.setEstadoImagen(EstadoCargaImagen.EXITOSO);
            producto.setMensajeErrorImagen(null);
            iProductosRepository.save(producto);

            cacheService.evictAll();
            try {
                rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
            } catch (Exception e) {
                log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
            }

            log.info("Carga rapida OK productoId={} articuloId={} imagenId={}", productoId, varianteId, imagenSubida.getId());
        } catch (Exception e) {
            log.error("Carga rapida fallo productoId={} articuloId={} archivo={}: {}",
                    productoId, varianteId, nombreArchivo, e.getMessage(), e);
            iProductosRepository.findById(productoId).ifPresent(producto -> {
                producto.setEstadoImagen(EstadoCargaImagen.FALLIDO);
                producto.setMensajeErrorImagen(e.getMessage());
                iProductosRepository.save(producto);
            });
        }
    }

    private String generarCodigoBarrasTemporal() {
        return "BRD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }

    private ImagenDto subirImagenAMicro(byte[] bytes, String nombreArchivo) {
        // La foto llega tal cual del celular, y muchas traen un nombre que no coincide con su
        // formato real (".png" que por dentro es JPEG). El micro compara nombre contra bytes y
        // la rechazaba con 400; la carga rapida era el unico punto que no pasaba por aqui.
        String nombre = NombreArchivoImagen.normalizar(nombreArchivo, bytes);
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        ByteArrayResource recurso = new ByteArrayResource(bytes) {
            @Override
            public String getFilename() { return nombre; }
        };
        builder.part("files", recurso);

        List<ImagenDto> microImagenes = imageneClienteDisco.save(builder.build());
        if (microImagenes == null || microImagenes.isEmpty()) {
            throw new ExceptionServicioExterno("No se pudo subir la imagen al servicio de imagenes, intenta de nuevo");
        }
        return microImagenes.get(0);
    }

    // Transaccional porque construirEstados() lee producto.palabraClave, que es LAZY:
    // fuera de transaccion el proxy revienta con LazyInitializationException.
    @Override
    @Transactional(readOnly = true)
    public List<EstadoCargaProductoDto> consultarEstado(List<Integer> productoIds) {
        return construirEstados(iProductosRepository.findAllById(productoIds));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EstadoCargaProductoDto> listarFallidas() {
        return construirEstados(iProductosRepository.findByEstadoImagenOrderByIdDesc(EstadoCargaImagen.FALLIDO));
    }

    @Override
    @Transactional
    public List<EstadoCargaProductoDto> listarBorradores() {
        List<Producto> borradores = iProductosRepository.findBorradores();

        // Autorreparacion: si el codigo sigue siendo el placeholder BRD- pero el flag quedo en
        // false/null (drift historico, ver findBorradores), se vuelve a dejar consistente aqui.
        // Sin esto el borrador seguia sin salir en ningun filtro por codigoGenerado.
        List<Producto> aReparar = borradores.stream()
                .filter(p -> !Boolean.TRUE.equals(p.getCodigoBarrasGenerado()))
                .toList();
        if (!aReparar.isEmpty()) {
            aReparar.forEach(p -> p.setCodigoBarrasGenerado(true));
            iProductosRepository.saveAll(aReparar);
            log.warn("Se reparo codigoBarrasGenerado=true en {} borradores con codigo BRD- ids={}",
                    aReparar.size(), aReparar.stream().map(Producto::getId).toList());
        }

        return construirEstados(borradores);
    }

    // Un producto es borrador mientras conserve el codigo placeholder BRD- o el flag en true.
    // Se miran los dos con OR: son dos marcas del mismo estado y pueden estar desincronizadas.
    // QA 2026-12-17: el flag ya no se apaga al capturar el codigo real, solo al publicar, asi que
    // un borrador con su codigo real sigue siendo borrador (y sigue en Carga rapida).
    private static boolean esBorrador(Producto producto) {
        if (Boolean.TRUE.equals(producto.getCodigoBarrasGenerado())) return true;
        return tieneCodigoTemporal(producto);
    }

    // El codigo sigue siendo el placeholder BRD- que se puso al crear el borrador.
    private static boolean tieneCodigoTemporal(Producto producto) {
        String codigo = producto.getCodigoBarras() != null ? producto.getCodigoBarras().getCodigoBarras() : null;
        return codigo != null && codigo.toUpperCase().startsWith("BRD-");
    }

    private List<EstadoCargaProductoDto> construirEstados(List<Producto> productos) {
        if (productos.isEmpty()) return List.of();
        List<Integer> productoIds = productos.stream().map(Producto::getId).toList();

        Map<Integer, Integer> varianteIdPorProducto = new LinkedHashMap<>();
        iVarianteRepository.findByProductoIdIn(productoIds)
                .forEach(v -> varianteIdPorProducto.putIfAbsent(v.getProducto().getId(), v.getId()));

        Map<Integer, ProductoImagen> imagenPorProducto = new LinkedHashMap<>();
        iProductoImagenRepository.findPrimeraImagenByProductoIdIn(productoIds)
                .forEach(pi -> imagenPorProducto.putIfAbsent(pi.getProducto().getId(), pi));

        return productos.stream().map(p -> {
            ProductoImagen pi = imagenPorProducto.get(p.getId());
            Long imagenId = pi != null ? pi.getImagen().getId() : null;
            String urlImagen = imagenId != null ? endpointImagenes + "v1/imagenes/file/" + imagenId : null;
            EstadoCargaProductoDto dto = new EstadoCargaProductoDto(
                    p.getId(), varianteIdPorProducto.get(p.getId()), p.getEstadoImagen(),
                    imagenId, urlImagen, p.getMensajeErrorImagen());

            // Lo ya capturado viaja de vuelta para que la pantalla de Carga rapida repinte el
            // formulario del borrador. Sin esto, "Guardar avance" si persistia pero al reabrir
            // la tarjeta salia todo en blanco.
            dto.setNombre(p.getNombre());
            dto.setPrecioCosto(p.getPrecioCosto());
            dto.setPiezas(p.getPiezas());
            dto.setColor(p.getColor());
            dto.setPrecioVenta(p.getPrecioVenta());
            dto.setPrecioRebaja(p.getPrecioRebaja());
            dto.setDescripcion(p.getDescripcion());
            dto.setMarca(p.getMarca());
            dto.setContenido(p.getContenido());
            if (p.getPalabraClave() != null) {
                dto.setPalabraClaveId(p.getPalabraClave().getId());
                dto.setPalabraClaveNombre(p.getPalabraClave().getNombre());
            }
            dto.setCodigoBarras(codigoBarrasReal(p));
            return dto;
        }).toList();
    }

    // El codigo que el usuario capturo, o null si todavia es el placeholder autogenerado:
    // el front deja el campo vacio en ese caso para que se capture el real.
    private static String codigoBarrasReal(Producto producto) {
        String codigo = producto.getCodigoBarras() != null ? producto.getCodigoBarras().getCodigoBarras() : null;
        if (codigo == null || codigo.toUpperCase().startsWith("BRD-")) return null;
        return codigo;
    }

    @Override
    @Transactional
    public Producto completarProducto(Integer productoId, CompletarProductoDto req) {
        Producto producto = iProductosRepository.findById(productoId)
                .orElseThrow(() -> new ExceptionDataNotFound("No existe el producto borrador con id: " + productoId));

        rechazarSiNoEsBorradorDeCargaRapida(producto);
        rechazarDatosNoValidos(req);

        if (req.getNombre() != null) producto.setNombre(req.getNombre().trim());
        if (req.getPrecioCosto() != null) producto.setPrecioCosto(req.getPrecioCosto());
        if (req.getPiezas() != null) producto.setPiezas(req.getPiezas());
        if (req.getColor() != null) producto.setColor(req.getColor());
        if (req.getPrecioVenta() != null) producto.setPrecioVenta(req.getPrecioVenta());
        if (req.getPrecioRebaja() != null) producto.setPrecioRebaja(req.getPrecioRebaja());
        if (req.getDescripcion() != null) producto.setDescripcion(req.getDescripcion());
        if (req.getMarca() != null) producto.setMarca(req.getMarca());
        if (req.getContenido() != null) producto.setContenido(req.getContenido());
        if (req.getPalabraClaveId() != null) {
            producto.setPalabraClave(iPalabraClaveRepository.getReferenceById(req.getPalabraClaveId()));
        }

        if (req.getCodigoBarras() != null && !req.getCodigoBarras().isBlank()
                && esBorrador(producto)) {
            asignarCodigoBarrasDelBorrador(producto, req.getCodigoBarras().trim());
        }

        if (Boolean.TRUE.equals(req.getHabilitar())) {
            if (tieneCodigoTemporal(producto)) {
                throw new ExceptionOperacionNoPermitida(
                        "No se puede habilitar el producto " + productoId
                                + ": todavia tiene un codigo de barras autogenerado, asigna el codigo real primero");
            }
            if (producto.getEstadoImagen() != EstadoCargaImagen.EXITOSO) {
                throw new ExceptionOperacionNoPermitida(
                        "No se puede habilitar el producto " + productoId
                                + ": la imagen todavia no termina de subirse correctamente (estadoImagen="
                                + producto.getEstadoImagen() + ")");
            }
            rechazarSiFaltaParaPublicar(producto);
            producto.setHabilitado('1');
            // Hasta aqui deja de ser borrador: sale de Carga rapida y entra a Productos y a la tienda.
            producto.setCodigoBarrasGenerado(false);
        }

        Producto guardado = iProductosRepository.save(producto);
        sincronizarVariantes(guardado, req);
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        return guardado;
    }

    /**
     * QA 2026-12-17 (Carga rápida): /completar cambiaba cualquier producto por su id, también uno
     * ya publicado que nunca pasó por aquí, y se saltaba las reglas de Productos. Solo se completa
     * un producto que nació en la carga rápida (tiene estado de imagen) y que todavía no se publica.
     */
    private static void rechazarSiNoEsBorradorDeCargaRapida(Producto producto) {
        boolean nacioEnCargaRapida = producto.getEstadoImagen() != null;
        boolean yaPublicado = producto.getHabilitado() == '1';
        if (!nacioEnCargaRapida || yaPublicado) {
            throw new ExceptionOperacionNoPermitida(
                    "El producto " + producto.getId() + " no es un borrador de la carga rápida pendiente de publicar. "
                            + "Edítalo desde Productos.");
        }
    }

    /**
     * QA 2026-12-17: «Guardar avance» y «Guardar y publicar» guardaban {@code <script>} en el nombre,
     * la marca, el color y la descripción, y precios y piezas negativos. Mismas reglas que el alta de
     * producto (ProductosServiceImpl.validarDatosDelProducto) para lo que llegue; lo vacío pasa porque
     * el avance se guarda a medias.
     */
    private static void rechazarDatosNoValidos(CompletarProductoDto req) {
        TextoSinCodigo.rechazarSiLlevaCodigo(req.getNombre(), "El nombre", "el nombre");
        TextoSinCodigo.rechazarSiLlevaCodigo(req.getMarca(), "La marca", "la marca");
        TextoSinCodigo.rechazarSiLlevaCodigo(req.getColor(), "El color", "el color");
        TextoSinCodigo.rechazarSiLlevaCodigo(req.getContenido(), "El contenido neto", "el contenido");
        TextoSinCodigo.rechazarSiLlevaCodigo(req.getDescripcion(), "La descripción", "el texto");
        TextoSinCodigo.rechazarSiLlevaCodigo(req.getCodigoBarras(), "El código de barras", "el código");
        rechazarSiEsNegativo(req.getPrecioCosto(), "El precio de compra");
        rechazarSiEsNegativo(req.getPrecioVenta(), "El precio de venta");
        rechazarSiEsNegativo(req.getPrecioRebaja(), "El precio con descuento");
        rechazarSiEsNegativo(req.getPiezas(), "El número de piezas");
    }

    private static void rechazarSiEsNegativo(Double valor, String queCampo) {
        if (valor != null && valor < 0) {
            throw new ExceptionErrorInesperado(queCampo + " no puede ser negativo");
        }
    }

    /**
     * QA 2026-12-17: se publicó un producto con precio de venta -$10, sin revisar el nombre ni que el
     * descuento fuera menor. Para publicar se revisa el producto ya con los datos nuevos: nombre,
     * precio de venta mayor a $0 (decisión del dueño) y, si lleva descuento, menor al normal (la misma
     * regla que el 💲 del artículo).
     */
    private static void rechazarSiFaltaParaPublicar(Producto producto) {
        if (producto.getNombre() == null || producto.getNombre().isBlank()) {
            throw new ExceptionErrorInesperado("Para publicar, escribe el nombre del producto.");
        }
        Double precioDeVenta = producto.getPrecioVenta();
        if (precioDeVenta == null || precioDeVenta <= 0) {
            throw new ExceptionErrorInesperado("Para publicar, el precio de venta tiene que ser mayor a $0.");
        }
        Double precioConDescuento = producto.getPrecioRebaja();
        if (precioConDescuento != null && precioConDescuento > 0 && precioConDescuento >= precioDeVenta) {
            throw new ExceptionErrorInesperado(String.format(
                    "El precio con descuento tiene que ser menor al de venta ($%.2f). Déjalo en 0 si no lleva descuento.",
                    precioDeVenta));
        }
    }

    // crearBorrador() deja la variante con solo producto+stock: sin descripcion, color, marca ni
    // contenido. Completar los datos escribia unicamente en Producto, asi que la variante -- que es
    // lo que el cliente ve en la tienda y lo que devuelven /v1/variantes/buscar y /porProducto --
    // se quedaba vacia para siempre. Aqui se le bajan los campos que comparte con el producto.
    private void sincronizarVariantes(Producto producto, CompletarProductoDto req) {
        List<Variantes> variantes = iVarianteRepository.findByProductoId(producto.getId());
        if (variantes.isEmpty()) return;

        for (Variantes variante : variantes) {
            if (req.getDescripcion() != null) variante.setDescripcion(req.getDescripcion());
            if (req.getColor() != null) variante.setColor(req.getColor());
            if (req.getMarca() != null) variante.setMarca(req.getMarca());
            if (req.getContenido() != null) variante.setContenidoNeto(req.getContenido());
            if (req.getPalabraClaveId() != null) {
                variante.setPalabraClave(iPalabraClaveRepository.getReferenceById(req.getPalabraClaveId()));
            }
        }
        iVarianteRepository.saveAll(variantes);
        log.info("Carga rapida: se sincronizaron {} artículos del producto {}", variantes.size(), producto.getId());
    }

    @Override
    @Transactional
    public void eliminarBorrador(Integer productoId) {
        Producto producto = iProductosRepository.findById(productoId)
                .orElseThrow(() -> new ExceptionDataNotFound("No existe el producto borrador con id: " + productoId));

        if (!esBorrador(producto) || producto.getHabilitado() == '1') {
            throw new ExceptionOperacionNoPermitida(
                    "El producto " + productoId + " ya se publicó, no se puede descartar como borrador. "
                            + "Deshabilítalo desde Productos.");
        }

        List<Integer> varianteIds = iVarianteRepository.findByProductoId(productoId).stream().map(Variantes::getId).toList();

        List<Long> imagenIds = new ArrayList<>(iProductoImagenRepository.findImagenIdsByProductoIdIn(List.of(productoId)));
        if (!varianteIds.isEmpty()) {
            imagenIds.addAll(iVarianteImagenRepository.findImagenIdsByVarianteIdIn(varianteIds));
        }

        iProductoImagenRepository.deleteByProductoIdIn(List.of(productoId));
        if (!varianteIds.isEmpty()) {
            iVarianteImagenRepository.deleteByVarianteIdIn(varianteIds);
            iVarianteRepository.deleteAllById(varianteIds);
        }

        if (!imagenIds.isEmpty()) {
            List<Long> idsUnicos = imagenIds.stream().distinct().toList();
            iImagenRepository.deleteByIdIn(idsUnicos);
            try {
                imageneClienteDisco.delete(idsUnicos);
            } catch (Exception e) {
                log.warn("No se pudo eliminar la imagen del microservicio ids={}: {}", idsUnicos, e.getMessage());
            }
        }

        CodigoBarra codigoBarrasPlaceholder = producto.getCodigoBarras();
        iProductosRepository.delete(producto);
        if (codigoBarrasPlaceholder != null) {
            iCodigoBarrasRepository.delete(codigoBarrasPlaceholder);
        }

        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        log.info("Se descarto el borrador productoId={} (artículos={}, imagenes={})", productoId, varianteIds.size(), imagenIds.size());
    }

    /**
     * Pone (o corrige) el codigo real de un borrador. QA 2026-12-17: antes esto apagaba
     * codigoBarrasGenerado, y con solo «Guardar avance» el borrador salia de Carga rapida y caia en
     * Productos deshabilitado, sin aviso. Decision del dueño: sigue en Carga rapida hasta publicarlo,
     * asi que el flag se queda en true y lo apaga completarProducto() al publicar.
     * Volver a guardar con el mismo codigo no hace nada; con otro codigo se cambia.
     */
    private void asignarCodigoBarrasDelBorrador(Producto producto, String codigoBarrasReal) {
        CodigoBarra codigoAnterior = producto.getCodigoBarras();
        if (codigoAnterior != null && codigoBarrasReal.equalsIgnoreCase(codigoAnterior.getCodigoBarras())) {
            return;
        }
        iProductosRepository.findByCodigoBarras_CodigoBarrasIgnoreCase(codigoBarrasReal)
                .filter(otroProducto -> !otroProducto.getId().equals(producto.getId()))
                .ifPresent(otroProducto -> {
                    throw new ExceptionDuplicado("El código de barras " + codigoBarrasReal
                            + " ya lo tiene otro producto. Revisa que lo hayas escrito bien.");
                });

        CodigoBarra codigoBarrasNuevo = new CodigoBarra();
        codigoBarrasNuevo.setCodigoBarras(codigoBarrasReal);
        codigoBarrasNuevo = iCodigoBarrasRepository.save(codigoBarrasNuevo);

        producto.setCodigoBarras(codigoBarrasNuevo);
        producto.setCodigoBarrasGenerado(true);
        iProductosRepository.save(producto);

        if (codigoAnterior != null) {
            iCodigoBarrasRepository.delete(codigoAnterior);
        }
    }
}
