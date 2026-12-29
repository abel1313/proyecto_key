package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.entity.Imagen;
import com.ventas.key.mis.productos.entity.Producto;
import com.ventas.key.mis.productos.entity.ProductoImagen;
import com.ventas.key.mis.productos.entity.productoVariantes.VarianteImagen;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.hexagonal.dominio.mapper.RequestProductoImagen;
import com.ventas.key.mis.productos.hexagonal.infraestructura.ImagenProductoClienteVPS;
import com.ventas.key.mis.productos.models.ReconciliacionResultadoDto;
import com.ventas.key.mis.productos.repository.IImagenPresentacionRepository;
import com.ventas.key.mis.productos.repository.IImagenRepository;
import com.ventas.key.mis.productos.repository.ILogoRepository;
import com.ventas.key.mis.productos.repository.IProductoImagenRepository;
import com.ventas.key.mis.productos.repository.IProductosRepository;
import com.ventas.key.mis.productos.repository.IVarianteImagenRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReconciliacionImagenService {

    @Value("${guardar-imagenes.ruta_imagenes}")
    private String rutaImagenes;

    // Margen que la limpieza le da a un archivo recien escrito para que su fila llegue a la BD
    // (subida en curso). Es un campo y no una constante para poder ajustarlo desde las pruebas.
    private long ventanaGraciaSegundos = 3600;

    private final IProductosRepository iProductosRepository;
    private final IVarianteRepository iVarianteRepository;
    private final IProductoImagenRepository iProductoImagenRepository;
    private final IVarianteImagenRepository iVarianteImagenRepository;
    private final IImagenRepository iImagenRepository;
    private final IImagenPresentacionRepository iImagenPresentacionRepository;
    private final ILogoRepository iLogoRepository;
    private final ImagenProductoClienteVPS imagenProductoClienteVPS;

    private volatile ReconciliacionResultadoDto ultimoResultado;
    private volatile boolean enProceso = false;

    @Async
    public void reconciliarTodos() {
        reconciliar(null);
    }

    @Async
    public void reconciliarProducto(Integer productoId) {
        reconciliar(productoId);
    }

    public boolean isEnProceso() {
        return enProceso;
    }

    private void reconciliar(Integer soloProductoId) {
        enProceso = true;
        ReconciliacionResultadoDto resultado = new ReconciliacionResultadoDto();
        try {
            if (soloProductoId != null) {
                procesarProducto(soloProductoId, resultado);
                resultado.setProductosRevisados(1);
                iVarianteRepository.findByProductoId(soloProductoId)
                        .forEach(v -> procesarVariante(v, resultado));
            } else {
                int page = 0;
                Page<Producto> pagina;
                do {
                    pagina = iProductosRepository.findAll(PageRequest.of(page++, 50, Sort.by("id").ascending()));
                    for (Producto p : pagina.getContent()) {
                        procesarProducto(p.getId(), resultado);
                        resultado.setProductosRevisados(resultado.getProductosRevisados() + 1);
                        iVarianteRepository.findByProductoId(p.getId())
                                .forEach(v -> procesarVariante(v, resultado));
                    }
                } while (!pagina.isLast());
            }
            resultado.setEnProceso(false);
            ultimoResultado = resultado;
            log.info("Reconciliacion completada: {} productos, {} artículos, {} reparados, {} faltantes en disco",
                    resultado.getProductosRevisados(), resultado.getVariantesRevisadas(),
                    resultado.getReparados().size(), resultado.getFaltantesEnDisco().size());
        } catch (Exception e) {
            log.error("Error durante la reconciliacion: {}", e.getMessage(), e);
            resultado.setEnProceso(false);
            ultimoResultado = resultado;
        } finally {
            enProceso = false;
        }
    }

    private void procesarProducto(Integer productoId, ReconciliacionResultadoDto resultado) {
        List<ProductoImagen> relaciones = iProductoImagenRepository.findByProductoId(productoId);
        if (relaciones.isEmpty()) return;

        List<RequestProductoImagen> aReenviar = new ArrayList<>();
        for (ProductoImagen rel : relaciones) {
            String nombreArchivo = rel.getImagen().getBase64();
            Path ruta = Paths.get(rutaImagenes, nombreArchivo);
            if (Files.exists(ruta)) {
                RequestProductoImagen req = new RequestProductoImagen();
                req.setProductoId(productoId);
                req.setImagenId(rel.getImagen().getId());
                aReenviar.add(req);
            } else {
                resultado.getFaltantesEnDisco().add("PRODUCTO id=" + productoId + " | " + nombreArchivo);
                log.warn("Archivo faltante en disco - PRODUCTO id={} archivo={}", productoId, nombreArchivo);
            }
        }

        if (!aReenviar.isEmpty()) {
            try {
                imagenProductoClienteVPS.saveAll(aReenviar);
                aReenviar.forEach(r -> resultado.getReparados().add(
                        "PRODUCTO id=" + productoId + " imagenId=" + r.getImagenId()));
                log.info("Re-enviadas {} imagenes del producto {}", aReenviar.size(), productoId);
            } catch (Exception e) {
                log.error("Error re-enviando imagenes del producto {}: {}", productoId, e.getMessage());
            }
        }
    }

    private void procesarVariante(Variantes variante, ReconciliacionResultadoDto resultado) {
        List<VarianteImagen> relaciones = iVarianteImagenRepository.findByVarianteId(variante.getId());
        if (relaciones.isEmpty()) return;

        List<RequestProductoImagen> aReenviar = new ArrayList<>();
        for (VarianteImagen rel : relaciones) {
            String nombreArchivo = rel.getImagen().getBase64();
            Path ruta = Paths.get(rutaImagenes, nombreArchivo);
            if (Files.exists(ruta)) {
                RequestProductoImagen req = new RequestProductoImagen();
                req.setProductoId(variante.getProducto().getId());
                req.setImagenId(rel.getImagen().getId());
                aReenviar.add(req);
            } else {
                resultado.getFaltantesEnDisco().add("ARTÍCULO id=" + variante.getId() + " | " + nombreArchivo);
                log.warn("Archivo faltante en disco - ARTÍCULO id={} archivo={}", variante.getId(), nombreArchivo);
            }
        }

        if (!aReenviar.isEmpty()) {
            try {
                imagenProductoClienteVPS.saveAll(aReenviar);
                aReenviar.forEach(r -> resultado.getReparados().add(
                        "ARTÍCULO id=" + variante.getId() + " imagenId=" + r.getImagenId()));
                resultado.setVariantesRevisadas(resultado.getVariantesRevisadas() + aReenviar.size());
                log.info("Re-enviadas {} imagenes del artículo {}", aReenviar.size(), variante.getId());
            } catch (Exception e) {
                log.error("Error re-enviando imagenes del artículo {}: {}", variante.getId(), e.getMessage());
            }
        }
    }

    /**
     * Borra del disco los ARCHIVOS que ya no le pertenecen a nadie: todo archivo de
     * `ruta_imagenes` cuyo nombre no este registrado en `imagen`, `imagen_presentacion` ni `logo`.
     * Nunca toca productos ni variantes -- un producto sin imagen no se borra, solo deja de
     * aparecer en el catalogo publico (lo filtra el EXISTS de buscarVariantesPublicoFiltrado).
     */
    @Async
    public void limpiarDiscoDia() {
        enProceso = true;
        try {
            ejecutarLimpiezaDisco();
        } finally {
            enProceso = false;
        }
    }

    private void ejecutarLimpiezaDisco() {
        ReconciliacionResultadoDto resultado = new ReconciliacionResultadoDto();

        // TODO lo que viva en este directorio tiene que estar aqui, no solo la tabla `imagen`:
        // imagen_presentacion (login/registro) y logo escriben en la MISMA ruta
        // (guardar-imagenes.ruta_imagenes, ver ImagenPresentacionService y LogoService). Cuando
        // esta lista solo traia los nombres de `imagen`, esos archivos se consideraban huerfanos y
        // se borraban cada noche -- habia que volver a subir las imagenes de presentacion a diario.
        Set<String> nombresValidos = new HashSet<>(iImagenRepository.findAllBase64());
        nombresValidos.addAll(iImagenPresentacionRepository.findAllNombresArchivo());
        nombresValidos.addAll(iLogoRepository.findAllNombresArchivo());

        File directorio = new File(rutaImagenes);
        File[] archivos = directorio.listFiles();
        if (archivos == null) {
            log.warn("El directorio de imagenes no existe o esta vacio: {}", rutaImagenes);
            ultimoResultado = resultado;
            return;
        }

        Instant limiteGracia = Instant.now().minusSeconds(ventanaGraciaSegundos);
        int eliminados = 0;
        long bytes = 0;

        for (File archivo : archivos) {
            if (!archivo.isFile()) continue;
            try {
                BasicFileAttributes attr = Files.readAttributes(archivo.toPath(), BasicFileAttributes.class);
                if (attr.creationTime().toInstant().isAfter(limiteGracia)) continue;

                if (!nombresValidos.contains(archivo.getName())) {
                    bytes += archivo.length();
                    Files.delete(archivo.toPath());
                    eliminados++;
                    log.info("Archivo huerfano eliminado: {}", archivo.getName());
                }
            } catch (IOException e) {
                log.error("Error al procesar archivo {}: {}", archivo.getName(), e.getMessage());
            }
        }

        resultado.setArchivosEliminadosDisco(eliminados);
        resultado.setBytesLiberados(bytes);
        resultado.setEnProceso(false);
        log.info("Limpieza disco completada: {} archivos eliminados, {} bytes liberados", eliminados, bytes);
        ultimoResultado = resultado;
    }

    /**
     * «Limpiar BD» borra de verdad (DELETE) las filas de imagen cuyo archivo no esta en
     * ruta_imagenes. Si la carpeta no existe o esta vacia -- un despliegue sin el volumen montado,
     * por ejemplo -- TODAS las imagenes parecerian «sin archivo» y el boton dejaria a todo el
     * catalogo sin fotos. Por eso se revisa antes de arrancar y se responde 400 (hallazgo QA 2026-12-21).
     */
    public void rechazarSiLaCarpetaDeImagenesNoTieneArchivos() {
        File carpetaDeImagenes = new File(rutaImagenes);
        File[] archivosEnLaCarpeta = carpetaDeImagenes.listFiles();
        if (archivosEnLaCarpeta == null || archivosEnLaCarpeta.length == 0) {
            throw new ExceptionErrorInesperado(
                    "No encontré archivos en la carpeta de imágenes del servidor, así que no borré nada. "
                    + "Si la carpeta está vacía, limpiar ahora dejaría a todos los productos sin foto.");
        }
    }

    @Async
    public void limpiarBdHuerfanos() {
        enProceso = true;
        ReconciliacionResultadoDto resultado = new ReconciliacionResultadoDto();
        try {
            List<Long> imagenesSinArchivo = new ArrayList<>();
            int imagenesRevisadas = 0;
            int page = 0;
            Page<Imagen> pagina;
            do {
                pagina = iImagenRepository.findAll(PageRequest.of(page++, 100));
                for (Imagen img : pagina.getContent()) {
                    if (img.getBase64() == null) continue;
                    imagenesRevisadas++;
                    Path ruta = Paths.get(rutaImagenes, img.getBase64());
                    if (!Files.exists(ruta)) {
                        imagenesSinArchivo.add(img.getId());
                    }
                }
            } while (!pagina.isLast());

            if (seriaUnBorradoMasivo(imagenesSinArchivo.size(), imagenesRevisadas)) {
                resultado.setAvisoDeLimpieza("No borré nada: a " + imagenesSinArchivo.size() + " de "
                        + imagenesRevisadas + " imágenes les falta el archivo. Son demasiadas para ser un "
                        + "accidente; revisa que la carpeta de imágenes del servidor esté completa.");
                log.warn("Limpieza BD detenida: {} de {} imagenes sin archivo en {}",
                        imagenesSinArchivo.size(), imagenesRevisadas, rutaImagenes);
            } else if (!imagenesSinArchivo.isEmpty()) {
                iProductoImagenRepository.deleteByImagenIdIn(imagenesSinArchivo);
                iVarianteImagenRepository.deleteByImagenIdIn(imagenesSinArchivo);
                iImagenRepository.deleteByIdIn(imagenesSinArchivo);
                resultado.setImagenesEliminadas(imagenesSinArchivo.size());
                log.info("Limpieza BD completada: {} registros eliminados sin archivo en disco", imagenesSinArchivo.size());
            }
        } catch (Exception e) {
            log.error("Error durante la limpieza de BD: {}", e.getMessage(), e);
            resultado.setAvisoDeLimpieza("La limpieza de BD falló a medias; revisa el log del servidor.");
        } finally {
            // Antes no habia finally: si algo tronaba, enProceso se quedaba en true y ningun boton
            // de esta pantalla volvia a funcionar hasta reiniciar el servidor.
            resultado.setEnProceso(false);
            ultimoResultado = resultado;
            enProceso = false;
        }
    }

    /** Mas de la mitad de las imagenes «sin archivo» no es basura: es la carpeta que falta o esta incompleta. */
    static boolean seriaUnBorradoMasivo(int imagenesSinArchivo, int imagenesRevisadas) {
        return imagenesRevisadas > 0 && imagenesSinArchivo * 2 > imagenesRevisadas;
    }

    public ReconciliacionResultadoDto getUltimoResultado() {
        return ultimoResultado;
    }
}