package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.Utils.TextoSinCodigo;

import lombok.extern.slf4j.Slf4j;
import com.ventas.key.mis.productos.config.RabbitMQConfig;
import com.ventas.key.mis.productos.entity.LugarEntrega;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.errores.ErrorGenerico;
import com.ventas.key.mis.productos.exeption.ExceptionDataNotFound;
import com.ventas.key.mis.productos.models.PginaDto;
import com.ventas.key.mis.productos.repository.ILugarEntregaRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class LugarEntregaServiceImpl extends CrudAbstractServiceImpl<
        LugarEntrega,
        List<LugarEntrega>,
        Optional<LugarEntrega>,
        Integer,
        PginaDto<List<LugarEntrega>>> {

    private final ILugarEntregaRepository iLugarEntregaRepository;
    private final ProductoSombraServiceImpl productoSombraService;

    @Autowired private CacheService cacheService;
    @Autowired private RabbitTemplate rabbitTemplate;

    public LugarEntregaServiceImpl(ILugarEntregaRepository repository, ErrorGenerico error,
                                    ProductoSombraServiceImpl productoSombraService) {
        super(repository, error);
        this.iLugarEntregaRepository = repository;
        this.productoSombraService = productoSombraService;
    }

    // La variante "sombra" solo se crea/sincroniza si costoEnvio viene con valor -- sin costo
    // no hace falta una linea de cobro por envio (ver ProductoSombraServiceImpl y FlorPedido).
    @Override
    public LugarEntrega save(LugarEntrega req) {
        rechazarNombreNoValido(req.getNombre());
        rechazarNumerosNoValidos(req);
        if (Boolean.TRUE.equals(req.getEsRecogerEnTienda())) {
            prepararFilaDelLocal(req);
        }
        if (req.getCostoEnvio() != null) {
            int stock = ProductoSombraServiceImpl.STOCK_SIN_CONTROL;
            Variantes varianteExistente = req.getId() != null
                    ? iLugarEntregaRepository.findById(req.getId()).map(LugarEntrega::getVariante).orElse(null)
                    : null;
            if (varianteExistente != null) {
                productoSombraService.sincronizar(varianteExistente, "Envio a " + req.getNombre(), req.getCostoEnvio(), 0.0, stock);
                req.setVariante(varianteExistente);
            } else {
                req.setVariante(productoSombraService.crear("Envio a " + req.getNombre(), req.getCostoEnvio(), 0.0, stock));
            }
        }
        LugarEntrega resultado = super.save(req);
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        return resultado;
    }

    static final int LARGO_MAXIMO_DEL_NOMBRE = 80;
    static final int HORAS_EXTRA_MAXIMAS = 720;

    /**
     * 2026-12-17 (QA de Envios): el back guardaba cualquier nombre, incluso con una etiqueta de
     * script, y el aviso de eliminar del front la metia como HTML. El front ya avisa, pero la
     * regla vive aqui para que nadie la salte llamando al API directo.
     */
    private static void rechazarNombreNoValido(String nombreEscrito) {
        if (nombreEscrito == null || nombreEscrito.isBlank()) {
            throw new ExceptionErrorInesperado("Escribe el nombre de la zona.");
        }
        TextoSinCodigo.rechazarSiLlevaCodigo(nombreEscrito, "El nombre de la zona", "el nombre");
        if (nombreEscrito.trim().length() > LARGO_MAXIMO_DEL_NOMBRE) {
            throw new ExceptionErrorInesperado("El nombre de la zona puede tener hasta " + LARGO_MAXIMO_DEL_NOMBRE + " letras.");
        }
    }

    /**
     * Un costo negativo creaba una variante sombra con precio negativo, y un dia fuera de 1..7
     * tronaba despues en EntregaZonaServiceImpl (DayOfWeek.of) con un error 500.
     */
    private static void rechazarNumerosNoValidos(LugarEntrega req) {
        Double costoEscrito = req.getCostoEnvio();
        if (costoEscrito != null && (costoEscrito.isNaN() || costoEscrito.isInfinite() || costoEscrito < 0)) {
            throw new ExceptionErrorInesperado("El costo de envío no puede ser negativo.");
        }
        Integer horasEscritas = req.getHorasExtraAnticipacion();
        if (horasEscritas != null && (horasEscritas < 0 || horasEscritas > HORAS_EXTRA_MAXIMAS)) {
            throw new ExceptionErrorInesperado("Las horas extra van de 0 a " + HORAS_EXTRA_MAXIMAS + ".");
        }
        Integer diaEscrito = req.getDiaEntregaSemanal();
        if (diaEscrito != null && (diaEscrito < 1 || diaEscrito > 7)) {
            throw new ExceptionErrorInesperado("El día de entrega va de 1 (lunes) a 7 (domingo).");
        }
        rechazarCoordenadaFueraDeRango(req.getLatitud(), 90, "La latitud");
        rechazarCoordenadaFueraDeRango(req.getLongitud(), 180, "La longitud");
    }

    private static void rechazarCoordenadaFueraDeRango(Double coordenada, int limite, String queCoordenada) {
        if (coordenada != null && (coordenada.isNaN() || Math.abs(coordenada) > limite)) {
            throw new ExceptionErrorInesperado(queCoordenada + " del punto en el mapa no es válida. Vuelve a marcarlo.");
        }
    }

    /**
     * "Recoger en tienda" es la fila del local, no una zona (2026-10-07): solo puede haber una, y
     * envio, horas extra y dia de entrega no aplican (nadie le lleva nada al local). Antes se
     * podia prender en cualquier zona ("El estanco" con envio y horas) y el carrito le pedia al
     * cliente fecha de recogida para un lugar que no es la tienda.
     */
    private void prepararFilaDelLocal(LugarEntrega req) {
        iLugarEntregaRepository.findByEsRecogerEnTiendaTrue().stream()
                .filter(otro -> !otro.getId().equals(req.getId()))
                .findFirst()
                .ifPresent(otro -> {
                    throw new ExceptionErrorInesperado("\"" + otro.getNombre() + "\" ya es la fila de recoger en tienda. "
                            + "Solo puede haber una: apágala ahí primero o edita esa.");
                });
        req.setCostoEnvio(null);
        req.setHorasExtraAnticipacion(null);
        req.setDiaEntregaSemanal(null);
    }

    // La implementacion base (CrudAbstractServiceImpl.delete) no hace nada -- hay que
    // sobreescribirla para que si borre, igual que VarianteServiceImpl.delete. Los pedidos
    // que ya tenian este lugar quedan con lugar_entrega_id = NULL (FK ON DELETE SET NULL).
    @Transactional
    @Override
    public LugarEntrega delete(Integer id) throws Exception {
        LugarEntrega lugar = iLugarEntregaRepository.findById(id)
                .orElseThrow(() -> new ExceptionDataNotFound("Lugar de entrega no encontrado: " + id));
        iLugarEntregaRepository.delete(lugar);
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        return lugar;
    }
}
