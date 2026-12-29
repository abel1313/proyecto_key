package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.Utils.CompradorDelPedido;
import com.ventas.key.mis.productos.Utils.TextoSinCodigo;
import com.ventas.key.mis.productos.entity.LugarEntrega;
import com.ventas.key.mis.productos.entity.Pedido;
import com.ventas.key.mis.productos.exeption.ExceptionDataNotFound;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.models.pedidos.EntregaZonaPendienteDto;
import com.ventas.key.mis.productos.models.pedidos.EntregaZonaSemanaResponse;
import com.ventas.key.mis.productos.models.pedidos.ProgramarEntregaZonaRequest;
import com.ventas.key.mis.productos.repository.ILugarEntregaRepository;
import com.ventas.key.mis.productos.repository.IPedidoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.regex.Pattern;

/**
 * "Entregas por zona" (2026-09-04): el cliente en el checkout de Tienda solo elige LA ZONA
 * (Zacazonapan, Tejupilco, Luvianos...), nunca un punto exacto -- el dueño hace un viaje por
 * semana a cada zona y decide un único punto de encuentro para todos los que pidieron ahí esa
 * semana (lunes a viernes), no es entrega puerta a puerta por cliente. Esta pantalla es donde el
 * admin arma ese viaje: ve cuántos pedidos hay pendientes de la zona esta semana, elige
 * fecha/hora/punto de encuentro, y de un jalón se les avisa a todos por correo. No aplica a
 * "recoger en tienda" (ver LugarEntrega.esRecogerEnTienda) ni a ramos de flores (tienen su propio
 * flujo de fecha por pedido).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EntregaZonaServiceImpl {

    private final ILugarEntregaRepository iLugarEntregaRepository;
    private final IPedidoRepository iPedidoRepository;
    private final EmailService emailService;

    public EntregaZonaSemanaResponse listarPendientesSemana(Integer lugarEntregaId) {
        return listarPendientes(lugarEntregaId, null, null);
    }

    /**
     * Pedidos pendientes de una zona cuya FECHA DE PEDIDO cae en el rango dado.
     *
     * Con desde/hasta en null se comporta como antes (la semana en curso, lunes a viernes), que
     * es lo que hacía siempre: la pantalla no tenía forma de pedir otro rango, así que un pedido
     * de la semana pasada que nunca se entregó quedaba invisible aquí.
     */
    public EntregaZonaSemanaResponse listarPendientes(Integer lugarEntregaId, LocalDate desde, LocalDate hasta) {
        LugarEntrega lugar = obtenerZonaReal(lugarEntregaId);
        LocalDate[] rango = resolverRango(desde, hasta);

        LocalDate fechaSugerida = null;
        if (lugar.getDiaEntregaSemanal() != null) {
            DayOfWeek diaConfigurado = DayOfWeek.of(lugar.getDiaEntregaSemanal());
            // Se sugiere el día configurado de la semana en curso, no del rango consultado: el
            // viaje se hace esta semana aunque se estén cobrando pedidos viejos.
            LocalDate lunesActual = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            fechaSugerida = lunesActual.with(TemporalAdjusters.nextOrSame(diaConfigurado));
        }

        List<Pedido> pendientes = iPedidoRepository.findPendientesDeZonaEnRango(lugarEntregaId, rango[0], rango[1]);
        List<EntregaZonaPendienteDto> dtos = pendientes.stream()
                .map(p -> new EntregaZonaPendienteDto(p.getId(), nombreDe(p), correoDe(p), p.getTotalPedido(),
                        p.getFechaPedido(), p.getFechaRecogida(), p.getHoraRecogida()))
                .toList();

        return new EntregaZonaSemanaResponse(rango[0], rango[1], fechaSugerida, dtos);
    }

    /** Rango pedido, o la semana en curso (lunes a viernes) si no vino ninguno. */
    private LocalDate[] resolverRango(LocalDate desde, LocalDate hasta) {
        if (desde == null && hasta == null) {
            LocalDate lunes = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            return new LocalDate[]{ lunes, lunes.plusDays(4) };
        }
        // Con uno solo de los dos se toma ese día suelto, que es lo que espera quien filtra por
        // una fecha puntual.
        LocalDate ini = desde != null ? desde : hasta;
        LocalDate fin = hasta != null ? hasta : desde;
        if (ini.isAfter(fin)) {
            throw new RuntimeException("La fecha inicial no puede ser posterior a la final");
        }
        return new LocalDate[]{ ini, fin };
    }

    @Transactional
    public int programarEntrega(Integer lugarEntregaId, ProgramarEntregaZonaRequest request) {
        if (request.getFecha() == null || request.getHora() == null || request.getHora().isBlank()
                || request.getPuntoEncuentro() == null || request.getPuntoEncuentro().isBlank()) {
            throw new RuntimeException("Fecha, hora y punto de encuentro son obligatorios");
        }
        rechazarViajeNoValido(request);
        LugarEntrega lugar = obtenerZonaReal(lugarEntregaId);

        // Se usa EL MISMO rango que la pantalla listó, no la semana recalculada aquí: si no,
        // el admin ve un conjunto de pedidos y el correo le llega a otro.
        LocalDate[] rango = resolverRango(request.getDesde(), request.getHasta());
        List<Pedido> pendientes = iPedidoRepository.findPendientesDeZonaEnRango(lugarEntregaId, rango[0], rango[1]);

        int enviados = 0;
        for (Pedido pedido : pendientes) {
            pedido.setFechaRecogida(request.getFecha());
            pedido.setHoraRecogida(request.getHora());
            pedido.setPuntoEncuentro(request.getPuntoEncuentro());
            // El punto del mapa se copia a cada pedido avisado: asi el cliente lo vuelve a
            // consultar desde su propio pedido y no depende de tener el correo a la mano.
            pedido.setLatitudEncuentro(request.getLatitud());
            pedido.setLongitudEncuentro(request.getLongitud());
            iPedidoRepository.save(pedido);

            String correo = correoDe(pedido);
            if (correo == null || correo.isBlank()) continue;
            try {
                boolean ok = emailService.enviarProgramacionEntregaZona(correo, nombreParaElCorreo(pedido), pedido.getId(),
                        lugar.getNombre(), request.getFecha(), request.getHora(), request.getPuntoEncuentro(),
                        request.getLatitud(), request.getLongitud());
                if (ok) enviados++;
            } catch (Exception e) {
                log.warn("No se pudo avisar de la entrega de zona al pedido {}: {}", pedido.getId(), e.getMessage());
            }
        }
        log.info("Entrega de zona '{}' programada para {} {} en '{}': {} pedido(s), {} correo(s) enviado(s)",
                lugar.getNombre(), request.getFecha(), request.getHora(), request.getPuntoEncuentro(),
                pendientes.size(), enviados);
        return enviados;
    }

    static final int LARGO_MAXIMO_DEL_PUNTO = 255;
    private static final ZoneId ZONA_DE_LA_TIENDA = ZoneId.of("America/Mexico_City");
    private static final Pattern HORA_DE_RELOJ = Pattern.compile("([01]\\d|2[0-3]):[0-5]\\d");

    /**
     * 2026-12-17 (QA de Envíos): hora y punto de encuentro llegan tal cual al correo de cada
     * cliente de la zona. Sin esta revisión el back aceptaba una etiqueta de script en el punto,
     * una hora de texto libre (más de 10 letras tronaba la columna con un 500) y una fecha que ya
     * pasó. Lo mismo que el front avisa, pero aquí, para que nadie lo salte llamando al API.
     */
    private static void rechazarViajeNoValido(ProgramarEntregaZonaRequest request) {
        String puntoEscrito = request.getPuntoEncuentro().trim();
        TextoSinCodigo.rechazarSiLlevaCodigo(puntoEscrito, "El punto de encuentro", "la referencia del lugar");
        if (puntoEscrito.length() > LARGO_MAXIMO_DEL_PUNTO) {
            throw new ExceptionErrorInesperado("El punto de encuentro puede tener hasta " + LARGO_MAXIMO_DEL_PUNTO + " letras.");
        }
        if (!HORA_DE_RELOJ.matcher(request.getHora().trim()).matches()) {
            throw new ExceptionErrorInesperado("Escribe la hora como 10:30 (de 00:00 a 23:59).");
        }
        if (request.getFecha().isBefore(LocalDate.now(ZONA_DE_LA_TIENDA))) {
            throw new ExceptionErrorInesperado("La fecha de entrega ya pasó. Escoge hoy o un día después.");
        }
        rechazarCoordenadaFueraDeRango(request.getLatitud(), 90, "La latitud");
        rechazarCoordenadaFueraDeRango(request.getLongitud(), 180, "La longitud");
        request.setPuntoEncuentro(puntoEscrito);
        request.setHora(request.getHora().trim());
    }

    private static void rechazarCoordenadaFueraDeRango(Double coordenada, int limite, String queCoordenada) {
        if (coordenada != null && (coordenada.isNaN() || Math.abs(coordenada) > limite)) {
            throw new ExceptionErrorInesperado(queCoordenada + " del punto de encuentro no es válida. Vuelve a marcarlo.");
        }
    }

    private LugarEntrega obtenerZonaReal(Integer lugarEntregaId) {
        LugarEntrega lugar = iLugarEntregaRepository.findById(lugarEntregaId)
                .orElseThrow(() -> new ExceptionDataNotFound("Lugar de entrega no encontrado: " + lugarEntregaId));
        if (Boolean.TRUE.equals(lugar.getEsRecogerEnTienda())) {
            throw new RuntimeException("\"" + lugar.getNombre() + "\" es recoger en tienda, no una zona de entrega");
        }
        return lugar;
    }

    /**
     * Lo que se ve en la columna Cliente. Primero el nombre que se puso en la venta, y solo si no
     * hay, el de quien la hizo (2026-10-13: estaba al revés y salía el admin en todas las ventas
     * de mostrador). Mismo orden que la card de Mis pedidos.
     */
    private String nombreDe(Pedido pedido) {
        String nombre = CompradorDelPedido.nombre(pedido);
        return nombre != null ? nombre : "Cliente";
    }

    /** Con quién se saluda en el correo: la persona dueña del correo al que se manda. */
    private String nombreParaElCorreo(Pedido pedido) {
        String nombre = CompradorDelPedido.nombreDelTitular(pedido);
        return nombre != null ? nombre : "Cliente";
    }

    /** El aviso va al comprador de la venta, no a la cuenta del admin que la capturó. */
    private String correoDe(Pedido pedido) {
        return CompradorDelPedido.correo(pedido);
    }
}
