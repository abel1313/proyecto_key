package com.ventas.key.mis.productos.service;

import lombok.extern.slf4j.Slf4j;
import com.ventas.key.mis.productos.config.RabbitMQConfig;
import com.ventas.key.mis.productos.entity.PalabraClave;
import com.ventas.key.mis.productos.errores.ErrorGenerico;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.models.PginaDto;
import com.ventas.key.mis.productos.repository.IPalabraClaveRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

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
     */
    @Override
    public PalabraClave save(PalabraClave req) {
        rechazarCategoriaSinNombre(req);
        PalabraClave resultado = super.save(req);
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        return resultado;
    }

    private static void rechazarCategoriaSinNombre(PalabraClave categoria) {
        String nombreEscrito = categoria == null ? null : categoria.getNombre();
        if (nombreEscrito == null || nombreEscrito.isBlank()) {
            throw new ExceptionErrorInesperado("Escribe el nombre de la categoría. No puede quedar vacía ni con solo espacios.");
        }
    }
}
