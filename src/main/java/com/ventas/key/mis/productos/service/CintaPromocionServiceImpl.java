package com.ventas.key.mis.productos.service;

import lombok.extern.slf4j.Slf4j;
import com.ventas.key.mis.productos.config.RabbitMQConfig;
import com.ventas.key.mis.productos.entity.CintaPromocion;
import com.ventas.key.hexagonal.cinta.dominio.excepcion.FraseDeCintaInvalidaException;
import com.ventas.key.hexagonal.cinta.dominio.modelo.FraseDeCinta;
import com.ventas.key.hexagonal.cinta.dominio.puerto.entrada.AdministrarFrasesDeCintaCasoUso;
import com.ventas.key.hexagonal.cinta.infraestructura.salida.persistencia.FrasesDeCintaJpaAdapter;
import com.ventas.key.mis.productos.errores.ErrorGenerico;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.exeption.ExceptionDataNotFound;
import com.ventas.key.mis.productos.models.PginaDto;
import com.ventas.key.mis.productos.repository.ICintaPromocionRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class CintaPromocionServiceImpl extends CrudAbstractServiceImpl<
        CintaPromocion,
        List<CintaPromocion>,
        Optional<CintaPromocion>,
        Integer,
        PginaDto<List<CintaPromocion>>> {

    private final ICintaPromocionRepository iCintaPromocionRepository;

    @Autowired private CacheService cacheService;
    @Autowired private RabbitTemplate rabbitTemplate;
    @Autowired private AdministrarFrasesDeCintaCasoUso administrarFrases;

    public CintaPromocionServiceImpl(ICintaPromocionRepository repository, ErrorGenerico error) {
        super(repository, error);
        this.iCintaPromocionRepository = repository;
    }

    // Publico, sin auth (lo pinta la cinta al visitante) -- cacheado porque se pide en cada
    // carga de pantalla; se invalida en save/delete via cacheService.evictAll().
    @Cacheable(value = "cintaActivosCache")
    public List<CintaPromocion> obtenerActivos() {
        return iCintaPromocionRepository.findByActivoTrueOrderByOrdenAsc();
    }

    @Override
    public CintaPromocion save(CintaPromocion req) {
        exigirQueSePuedaGuardar(req);
        CintaPromocion resultado = super.save(req);
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        return resultado;
    }

    /**
     * Reglas de la frase (hexagonal/cinta, ReglasDeLaCinta): texto y explicacion sin codigo, sin la palabra "grupo" en un descuento por
     * cantidad, y que la campana o el descuento ligado exista. Se limpian espacios antes de guardar. Error de regla = 400 con el mensaje.
     */
    private void exigirQueSePuedaGuardar(CintaPromocion req) {
        FraseDeCinta frase;
        try {
            frase = FrasesDeCintaJpaAdapter.aDominioParaGuardar(req);
            administrarFrases.exigirQueSePuedaGuardar(frase);
        } catch (FraseDeCintaInvalidaException e) {
            throw new ExceptionErrorInesperado(e.getMessage());
        }
        req.setTexto(frase.texto());
        req.setExplicacion(frase.explicacion());
    }

    // La implementacion base (CrudAbstractServiceImpl.delete) no hace nada -- hay que
    // sobreescribirla para que si borre, igual que LugarEntregaServiceImpl.delete.
    @Transactional
    @Override
    public CintaPromocion delete(Integer id) throws Exception {
        CintaPromocion cinta = iCintaPromocionRepository.findById(id)
                .orElseThrow(() -> new ExceptionDataNotFound("Frase de cinta no encontrada: " + id));
        iCintaPromocionRepository.delete(cinta);
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        return cinta;
    }
}
