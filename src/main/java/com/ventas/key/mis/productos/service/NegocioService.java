package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.dto.negocio.AlertaStockUpdateDto;
import com.ventas.key.mis.productos.dto.negocio.ContactosPublicosDto;
import com.ventas.key.mis.productos.dto.negocio.ContactosUpdateDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ventas.key.mis.productos.dto.negocio.FiltroDefectoDto;
import com.ventas.key.mis.productos.dto.negocio.FiltrosPorDefectoDto;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.dto.negocio.HorarioUpdateDto;
import com.ventas.key.mis.productos.dto.negocio.NegocioConfigDto;
import com.ventas.key.mis.productos.dto.negocio.UbicacionUpdateDto;
import com.ventas.key.mis.productos.dto.negocio.NegocioEstadoDto;
import com.ventas.key.mis.productos.dto.negocio.RedSocialCreateDto;
import com.ventas.key.mis.productos.dto.negocio.RedSocialDto;
import com.ventas.key.mis.productos.dto.negocio.RedSocialUpdateDto;
import com.ventas.key.mis.productos.entity.ConfiguracionNegocio;
import com.ventas.key.mis.productos.entity.RedSocialNegocio;
import com.ventas.key.mis.productos.exeption.ExceptionDataNotFound;
import com.ventas.key.mis.productos.repository.IConfiguracionNegocioRepository;
import com.ventas.key.mis.productos.repository.IRedSocialNegocioRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class NegocioService {

    private static final int CONFIG_ID = 1;

    private final IConfiguracionNegocioRepository repo;
    private final IRedSocialNegocioRepository redSocialRepo;

    public NegocioEstadoDto getEstado() {
        ConfiguracionNegocio config = obtenerConfig();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("HH:mm");
        // Los links de contacto solo se exponen al frontend cuando el negocio está cerrado.
        // El horario si se expone siempre (abierto o cerrado) -- el front lo necesita en los
        // dos casos para armar el texto de estado ("atendemos hasta las X" / "abrimos a las X").
        return NegocioEstadoDto.builder()
                .abierto(config.isAbierto())
                .whatsappUrl(config.isAbierto() ? null : config.getWhatsappUrl())
                .facebookUrl(config.isAbierto() ? null : config.getFacebookUrl())
                .instagramUrl(config.isAbierto() ? null : config.getInstagramUrl())
                .tiktokUrl(config.isAbierto() ? null : config.getTiktokUrl())
                .horaApertura(config.getHoraApertura() != null ? config.getHoraApertura().format(fmt) : null)
                .horaCierre(config.getHoraCierre() != null ? config.getHoraCierre().format(fmt) : null)
                .horaAperturaFinSemana(config.getHoraAperturaFinSemana() != null ? config.getHoraAperturaFinSemana().format(fmt) : null)
                .horaCierreFinSemana(config.getHoraCierreFinSemana() != null ? config.getHoraCierreFinSemana().format(fmt) : null)
                .build();
    }

    /** Público — para el QR del ticket. A diferencia de getEstado(), siempre expone los links,
     *  sin importar si el negocio está abierto o cerrado. */
    public ContactosPublicosDto getContactosPublicos() {
        ConfiguracionNegocio config = obtenerConfig();
        return ContactosPublicosDto.builder()
                .whatsappUrl(config.getWhatsappUrl())
                .facebookUrl(config.getFacebookUrl())
                .instagramUrl(config.getInstagramUrl())
                .tiktokUrl(config.getTiktokUrl())
                .direccion(config.getDireccion())
                .latitud(config.getLatitud())
                .longitud(config.getLongitud())
                .build();
    }

    public NegocioConfigDto getConfig() {
        ConfiguracionNegocio config = obtenerConfig();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("HH:mm");
        return NegocioConfigDto.builder()
                .abierto(config.isAbierto())
                .whatsappUrl(config.getWhatsappUrl())
                .facebookUrl(config.getFacebookUrl())
                .instagramUrl(config.getInstagramUrl())
                .tiktokUrl(config.getTiktokUrl())
                .horaApertura(config.getHoraApertura() != null ? config.getHoraApertura().format(fmt) : null)
                .horaCierre(config.getHoraCierre() != null ? config.getHoraCierre().format(fmt) : null)
                .horaAperturaFinSemana(config.getHoraAperturaFinSemana() != null ? config.getHoraAperturaFinSemana().format(fmt) : null)
                .horaCierreFinSemana(config.getHoraCierreFinSemana() != null ? config.getHoraCierreFinSemana().format(fmt) : null)
                .umbralStockBajo(config.getUmbralStockBajo() != null
                        ? config.getUmbralStockBajo() : ConfiguracionNegocio.UMBRAL_DEFAULT_STOCK_BAJO)
                .direccion(config.getDireccion())
                .latitud(config.getLatitud())
                .longitud(config.getLongitud())
                .build();
    }

    // ── Filtros por defecto de tienda/buscar y productos/buscar ─────────────────────────────
    // Clave = nombre con el que el front guarda cada filtro. TIPO: "bool", "texto" o "numero".
    // Las claves "SOLO_TIENDA" no existen en productos/buscar.
    private static final Map<String, String> FILTROS_TIPO = Map.ofEntries(
            Map.entry("mostrarConStock", "bool"), Map.entry("mostrarSinStock", "bool"),
            Map.entry("mostrarConImagenes", "bool"), Map.entry("mostrarSinImagenes", "bool"),
            Map.entry("mostrarHabilitados", "bool"), Map.entry("mostrarNoHabilitados", "bool"),
            Map.entry("mostrarCodigoGenerado", "bool"), Map.entry("mostrarCodigoReal", "bool"),
            Map.entry("filtroCategoria", "texto"),
            Map.entry("filtroTalla", "texto"), Map.entry("filtroColor", "texto"), Map.entry("filtroMarca", "texto"),
            Map.entry("filtroPrecioMin", "numero"), Map.entry("filtroPrecioMax", "numero"));
    private static final Set<String> SOLO_TIENDA =
            Set.of("filtroTalla", "filtroColor", "filtroMarca", "filtroPrecioMin", "filtroPrecioMax");
    private static final int MAX_JSON_FILTROS = 4000;

    private static final ObjectMapper objectMapper = new ObjectMapper();

    /** Cualquier sesión puede leerlos (el personal que abre las pantallas). Sin nada guardado: mapa vacío. */
    public FiltrosPorDefectoDto getFiltrosPorDefecto() {
        String json = obtenerConfig().getFiltrosDefectoJson();
        if (json == null || json.isBlank()) return new FiltrosPorDefectoDto(new LinkedHashMap<>());
        try {
            return objectMapper.readValue(json, FiltrosPorDefectoDto.class);
        } catch (Exception e) {
            log.warn("filtros_defecto_json ilegible, se ignora: {}", e.getMessage());
            return new FiltrosPorDefectoDto(new LinkedHashMap<>());
        }
    }

    /**
     * Reemplaza TODOS los filtros por defecto con lo que llega (lo que no viene se quita). Un filtro sin valor, o sin ninguna de las
     * dos casillas (tienda / productos), no se guarda. Las categorías, tallas, colores y marcas se guardan en MAYÚSCULAS.
     */
    @Transactional
    public FiltrosPorDefectoDto actualizarFiltrosPorDefecto(FiltrosPorDefectoDto dto) {
        Map<String, FiltroDefectoDto> limpio = new LinkedHashMap<>();
        if (dto != null && dto.getFiltros() != null) {
            dto.getFiltros().forEach((clave, f) -> {
                String tipo = FILTROS_TIPO.get(clave);
                if (tipo == null) throw new ExceptionErrorInesperado("El filtro «" + clave + "» no existe.");
                if (f == null || (!f.isTienda() && !f.isProductos())) return;
                if (f.isProductos() && SOLO_TIENDA.contains(clave)) {
                    throw new ExceptionErrorInesperado("El filtro «" + clave + "» solo existe en Tienda → Buscar.");
                }
                Object valor = valorValido(clave, tipo, f.getValor());
                if (valor == null) return;
                limpio.put(clave, new FiltroDefectoDto(valor, f.isTienda(), f.isProductos()));
            });
        }
        String json;
        try {
            json = limpio.isEmpty() ? null : objectMapper.writeValueAsString(new FiltrosPorDefectoDto(limpio));
        } catch (Exception e) {
            throw new ExceptionErrorInesperado("No se pudieron guardar los filtros por defecto.");
        }
        if (json != null && json.length() > MAX_JSON_FILTROS) throw new ExceptionErrorInesperado("Los filtros por defecto son demasiado largos.");
        ConfiguracionNegocio config = obtenerConfig();
        config.setFiltrosDefectoJson(json);
        config.setActualizadoEn(LocalDateTime.now());
        repo.save(config);
        return new FiltrosPorDefectoDto(limpio);
    }

    /** null = sin valor (el filtro no se guarda). Una casilla en false tampoco se guarda: no filtrar y «no tener filtro» es lo mismo. */
    private static Object valorValido(String clave, String tipo, Object v) {
        if (v == null) return null;
        switch (tipo) {
            case "bool":
                if (v instanceof Boolean b) return b ? Boolean.TRUE : null;
                throw new ExceptionErrorInesperado("El filtro «" + clave + "» es de sí/no.");
            case "numero": {
                if (!(v instanceof Number n)) {
                    if (v instanceof String st && st.isBlank()) return null;
                    throw new ExceptionErrorInesperado("El filtro «" + clave + "» es un número.");
                }
                if (n.doubleValue() < 0) throw new ExceptionErrorInesperado("El filtro «" + clave + "» no puede ser negativo.");
                return n;
            }
            default: {
                String t = v.toString().trim().toUpperCase();
                if (t.isEmpty()) return null;
                if (t.length() > 100) throw new ExceptionErrorInesperado("El filtro «" + clave + "» no puede pasar de 100 letras.");
                return t;
            }
        }
    }

    @Transactional
    public NegocioConfigDto actualizarUmbralStockBajo(AlertaStockUpdateDto dto) {
        ConfiguracionNegocio config = obtenerConfig();
        if (dto.getUmbralStockBajo() != null && dto.getUmbralStockBajo() > 0) {
            config.setUmbralStockBajo(dto.getUmbralStockBajo());
        }
        config.setActualizadoEn(LocalDateTime.now());
        repo.save(config);
        return getConfig();
    }

    /** Vacio o null = sin horario propio ese dia (vuelve a valer el de entre semana). */
    private static LocalDateTime horaOpcional(String texto, LocalDate hoy, DateTimeFormatter fmt) {
        return texto == null || texto.isBlank() ? null : LocalDateTime.of(hoy, LocalTime.parse(texto.trim(), fmt));
    }

    @Transactional
    public NegocioConfigDto actualizarHorario(HorarioUpdateDto dto) {
        ConfiguracionNegocio config = obtenerConfig();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("HH:mm");
        LocalDate hoy = LocalDate.now();
        if (dto.getHoraApertura() != null) {
            config.setHoraApertura(LocalDateTime.of(hoy, LocalTime.parse(dto.getHoraApertura(), fmt)));
        }
        if (dto.getHoraCierre() != null) {
            config.setHoraCierre(LocalDateTime.of(hoy, LocalTime.parse(dto.getHoraCierre(), fmt)));
        }
        if (dto.getHoraAperturaFinSemana() != null || dto.getHoraCierreFinSemana() != null) {
            config.setHoraAperturaFinSemana(horaOpcional(dto.getHoraAperturaFinSemana(), hoy, fmt));
            config.setHoraCierreFinSemana(horaOpcional(dto.getHoraCierreFinSemana(), hoy, fmt));
        }
        config.setActualizadoEn(LocalDateTime.now());
        repo.save(config);
        return getConfig();
    }

    @Transactional
    public ConfiguracionNegocio abrir() {
        ConfiguracionNegocio config = obtenerConfig();
        config.setAbierto(true);
        config.setAbiertoDesde(LocalDateTime.now());
        config.setActualizadoEn(LocalDateTime.now());
        log.info("Negocio abierto a las {}", config.getAbiertoDesde());
        return repo.save(config);
    }

    @Transactional
    public ConfiguracionNegocio cerrar() {
        ConfiguracionNegocio config = obtenerConfig();
        config.setAbierto(false);
        config.setCerradoDesde(LocalDateTime.now());
        config.setActualizadoEn(LocalDateTime.now());
        log.info("Negocio cerrado a las {}", config.getCerradoDesde());
        return repo.save(config);
    }

    @Transactional
    public ConfiguracionNegocio actualizarContactos(ContactosUpdateDto dto) {
        ConfiguracionNegocio config = obtenerConfig();
        rechazarLinkDeContactoNoSeguro(dto.getWhatsappUrl(), config.getWhatsappUrl(), "El link de WhatsApp");
        rechazarLinkDeContactoNoSeguro(dto.getFacebookUrl(), config.getFacebookUrl(), "El link de Facebook");
        rechazarLinkDeContactoNoSeguro(dto.getInstagramUrl(), config.getInstagramUrl(), "El link de Instagram");
        rechazarLinkDeContactoNoSeguro(dto.getTiktokUrl(), config.getTiktokUrl(), "El link de TikTok");
        if (dto.getWhatsappUrl() != null) config.setWhatsappUrl(dto.getWhatsappUrl());
        if (dto.getFacebookUrl() != null) config.setFacebookUrl(dto.getFacebookUrl());
        if (dto.getInstagramUrl() != null) config.setInstagramUrl(dto.getInstagramUrl());
        if (dto.getTiktokUrl() != null) config.setTiktokUrl(dto.getTiktokUrl());
        config.setActualizadoEn(LocalDateTime.now());
        return repo.save(config);
    }

    // QA 2026-12-21: los links de contacto se guardaban tal cual y se pegan en el href de cada
    // correo que se manda a los clientes (EmailService.agregarRedSocial). Uno con comillas o
    // que no empieza con https:// podia meter codigo en esos correos. Vacio pasa (lo borra), y
    // el mismo link que ya estaba guardado tambien: el front manda los 4 juntos y un link viejo
    // escrito sin https:// no debe impedir cambiar los otros.
    private void rechazarLinkDeContactoNoSeguro(String link, String linkGuardado, String queLink) {
        if (link == null || link.isBlank() || link.equals(linkGuardado)) {
            return;
        }
        String linkSinEspacios = link.trim();
        boolean esLinkWeb = linkSinEspacios.toLowerCase().startsWith("https://")
                || linkSinEspacios.toLowerCase().startsWith("http://");
        boolean llevaCaracteresDeCodigo = linkSinEspacios.matches("(?s).*[\\s\"'<>`].*");
        if (!esLinkWeb || llevaCaracteresDeCodigo) {
            throw new ExceptionErrorInesperado(queLink + " tiene que empezar con https:// y no llevar espacios ni comillas");
        }
    }

    // Las 3 se guardan juntas y se permite limpiarlas (mandar null en las tres borra la ubicacion
    // y login/registro dejan de mostrar el mapa). Por eso NO se usa el "if (!= null)" de
    // actualizarContactos: ahi null significa "no lo toques", aqui significa "borralo".
    @Transactional
    public NegocioConfigDto actualizarUbicacion(UbicacionUpdateDto dto) {
        ConfiguracionNegocio config = obtenerConfig();
        String direccion = dto.getDireccion() != null ? dto.getDireccion().trim() : null;
        config.setDireccion(direccion != null && !direccion.isEmpty() ? direccion : null);
        config.setLatitud(dto.getLatitud());
        config.setLongitud(dto.getLongitud());
        config.setActualizadoEn(LocalDateTime.now());
        repo.save(config);
        return getConfig();
    }

    @Transactional
    public void verificarAutoCierre() {
        ConfiguracionNegocio config = obtenerConfig();
        if (!config.isAbierto()) return;

        LocalTime horaLimite = config.getHoraCierre() != null
                ? config.getHoraCierre().toLocalTime()
                : LocalTime.of(21, 0);

        if (!LocalTime.now().isAfter(horaLimite)) return;

        // ⚠️ Antes esto cerraba el negocio cada vez que corría (cada minuto, sin excepción) en
        // cuanto la hora del día pasaba horaLimite, sin importar qué tan reciente fuera un
        // abrir() manual. Resultado: si el admin abría el negocio después de la hora de cierre
        // (ej. un evento especial a las 10pm con horaCierre en 9pm), el scheduler lo revertía a
        // cerrado en un máximo de 60 segundos, una y otra vez, hasta medianoche -- imposible
        // mantenerlo abierto. Si abiertoDesde es POSTERIOR a la hora límite de HOY, fue un abrir()
        // deliberado después de la hora de cierre -- se respeta y no se revierte. Solo se
        // auto-cierra el caso para el que existe este scheduler: quedó abierto desde antes de la
        // hora límite y nadie lo cerró a mano.
        LocalDateTime limiteHoy = LocalDateTime.of(LocalDate.now(), horaLimite);
        if (config.getAbiertoDesde() != null && config.getAbiertoDesde().isAfter(limiteHoy)) {
            return;
        }

        config.setAbierto(false);
        config.setCerradoDesde(LocalDateTime.now());
        config.setActualizadoEn(LocalDateTime.now());
        repo.save(config);
        log.warn("Negocio cerrado automáticamente por hora límite {}", horaLimite);
    }

    /** Público — solo las redes activas, para que el front las pinte en la tienda. */
    public List<RedSocialDto> listarRedesSocialesPublico() {
        return redSocialRepo.findByActivoTrue().stream()
                .map(r -> RedSocialDto.builder().nombre(r.getNombre()).url(r.getUrl()).build())
                .toList();
    }

    /** Solo ADMIN — todas las redes (activas e inactivas) para gestionarlas en el panel. */
    public List<RedSocialNegocio> listarRedesSociales() {
        return redSocialRepo.findAll();
    }

    @Transactional
    public RedSocialNegocio crearRedSocial(RedSocialCreateDto dto) {
        RedSocialNegocio red = new RedSocialNegocio();
        red.setNombre(dto.getNombre());
        red.setUrl(dto.getUrl());
        red.setActivo(true);
        return redSocialRepo.save(red);
    }

    @Transactional
    public RedSocialNegocio actualizarRedSocial(Integer id, RedSocialUpdateDto dto) {
        RedSocialNegocio red = redSocialRepo.findById(id)
                .orElseThrow(() -> new ExceptionDataNotFound("No se encontró la red social con id " + id));
        if (dto.getNombre() != null) red.setNombre(dto.getNombre());
        if (dto.getUrl() != null) red.setUrl(dto.getUrl());
        if (dto.getActivo() != null) red.setActivo(dto.getActivo());
        return redSocialRepo.save(red);
    }

    @Transactional
    public void eliminarRedSocial(Integer id) {
        if (!redSocialRepo.existsById(id)) {
            throw new ExceptionDataNotFound("No se encontró la red social con id " + id);
        }
        redSocialRepo.deleteById(id);
    }

    private ConfiguracionNegocio obtenerConfig() {
        // Ordenado por id ASC a proposito: sin esto, MySQL no garantiza el orden de un
        // findAll() sin ORDER BY, y "la primera fila" podia variar entre llamadas. Si alguna
        // vez llega a haber mas de una fila (ej. una carrera entre 2 requests casi simultaneos
        // la primera vez que se crea la config), eso hacia que se borrara la fila equivocada
        // segun cual "ganara" en ser la primera -- con riesgo real de perder datos ya guardados.
        // Con el orden fijo, siempre se conserva la fila mas antigua (menor id) de forma estable.
        List<ConfiguracionNegocio> configs = repo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        if (configs.isEmpty()) {
            return repo.save(new ConfiguracionNegocio());
        }
        ConfiguracionNegocio horaNegocio =  configs.stream().findFirst().get();
        List<Integer> ids = configs.stream()
                .map(ConfiguracionNegocio::getId)
                .filter(id -> !id.equals(horaNegocio.getId()))
                .toList();
        if (!ids.isEmpty()) {
            repo.deleteAllById(ids);
        }
        return repo.findById(horaNegocio.getId())
                .orElseThrow(() -> new ExceptionDataNotFound("No se encontro el configuracio"));

    }
}