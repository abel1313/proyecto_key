package com.ventas.key.mis.productos.service;

import lombok.extern.slf4j.Slf4j;
import com.ventas.key.mis.productos.Utils.TextoSinCodigo;
import com.ventas.key.mis.productos.config.RabbitMQConfig;
import com.ventas.key.mis.productos.entity.PalabraClave;
import com.ventas.key.mis.productos.errores.ErrorGenerico;
import com.ventas.key.mis.productos.exeption.ExceptionDataNotFound;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.models.PginaDto;
import com.ventas.key.mis.productos.repository.IPalabraClaveRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class PalabraClaveServiceImpl extends CrudAbstractServiceImpl<
        PalabraClave,
        List<PalabraClave>,
        Optional<PalabraClave>,
        Integer,
        PginaDto<List<PalabraClave>>> {

    /** Lo mismo que deja escribir la pantalla; la columna aguanta 100, pero arriba de eso tronaba con error de BD. */
    static final int LARGO_MAXIMO_DEL_NOMBRE = 80;

    private final IPalabraClaveRepository iPalabraClaveRepository;

    @Autowired private CacheService cacheService;
    @Autowired private RabbitTemplate rabbitTemplate;

    public PalabraClaveServiceImpl(IPalabraClaveRepository repository, ErrorGenerico error) {
        super(repository, error);
        this.iPalabraClaveRepository = repository;
    }

    @Cacheable(value = "palabrasClaveCache", key = "'buscar:' + #nombre + ':' + #pagina + ':' + #size")
    public PginaDto<List<PalabraClave>> buscarPorNombre(String nombre, int pagina, int size) {
        Page<PalabraClave> page = iPalabraClaveRepository
                .findByNombreContainingIgnoreCase(nombre, PageRequest.of(pagina - 1, size));
        PginaDto<List<PalabraClave>> resultado = new PginaDto<>();
        resultado.setPagina(pagina);
        resultado.setTotalPaginas(page.getTotalPages());
        resultado.setTotalRegistros((int) page.getTotalElements());
        resultado.setT(page.getContent());
        return resultado;
    }

    /**
     * Alta y edición pasan por aquí (el update genérico llama a save). Una categoría sin nombre
     * o con solo espacios se guardaba en blanco y salía como renglón vacío en la lista.
     * QA 2026-12-17: también se guardaba una etiqueta de script como nombre; ahora se rechaza, igual que un nombre
     * de más de {@value #LARGO_MAXIMO_DEL_NOMBRE} letras.
     */
    @Override
    public PalabraClave save(PalabraClave req) {
        rechazarCategoriaSinNombre(req);
        rechazarNombreNoValido(req.getNombre());
        PalabraClave resultado = super.save(req);
        limpiarCacheDeCategorias();
        return resultado;
    }

    /**
     * El delete genérico de {@link CrudAbstractServiceImpl} no borra nada: la pantalla decía «Eliminada»
     * y la categoría seguía (prueba 2.5.3 de QA). La categoría no es producto ni artículo, así que se
     * borra de verdad; antes se les quita a los productos y artículos que la usan, como avisa la pantalla.
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PalabraClave delete(Integer idCategoria) throws Exception {
        PalabraClave categoria = iPalabraClaveRepository.findById(idCategoria)
                .orElseThrow(() -> new ExceptionDataNotFound("Esa categoría ya no existe."));
        int productosSinCategoria = iPalabraClaveRepository.quitarCategoriaDeProductos(idCategoria);
        int articulosSinCategoria = iPalabraClaveRepository.quitarCategoriaDeArticulos(idCategoria);
        iPalabraClaveRepository.delete(categoria);
        log.info("Categoría {} «{}» borrada; quedaron sin ella {} productos y {} artículos",
                idCategoria, categoria.getNombre(), productosSinCategoria, articulosSinCategoria);
        limpiarCacheDeCategorias();
        return categoria;
    }

    private void limpiarCacheDeCategorias() {
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
    }

    private static void rechazarCategoriaSinNombre(PalabraClave categoria) {
        String nombreEscrito = categoria == null ? null : categoria.getNombre();
        if (nombreEscrito == null || nombreEscrito.isBlank()) {
            throw new ExceptionErrorInesperado("Escribe el nombre de la categoría. No puede quedar vacía ni con solo espacios.");
        }
    }

    private static void rechazarNombreNoValido(String nombreEscrito) {
        TextoSinCodigo.rechazarSiLlevaCodigo(nombreEscrito, "El nombre de la categoría", "el nombre");
        if (nombreEscrito.trim().length() > LARGO_MAXIMO_DEL_NOMBRE) {
            throw new ExceptionErrorInesperado("El nombre de la categoría puede tener hasta "
                    + LARGO_MAXIMO_DEL_NOMBRE + " letras.");
        }
    }
}
