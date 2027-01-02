package com.ventas.key.mis.productos.service;

import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaDelNegocio;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada.ConsultarReglasCasoUso;
import com.ventas.key.hexagonal.comisionterminal.dominio.modelo.ComisionDeTerminal;
import com.ventas.key.hexagonal.comisionterminal.infraestructura.salida.persistencia.ComisionDelCatalogoDePagos;
import com.ventas.key.mis.productos.exeption.ExceptionDataNotFound;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.exeption.ExceptionOperacionNoPermitida;
import com.ventas.key.hexagonal.grupopedido.dominio.modelo.GrupoPedidos;
import com.ventas.key.hexagonal.grupopedido.dominio.puerto.entrada.ConsultarGruposCasoUso;
import com.ventas.key.hexagonal.grupopedido.dominio.puerto.entrada.TitularAlCancelarCasoUso;
import com.ventas.key.hexagonal.grupopedido.infraestructura.dto.GrupoEnListaResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ventas.key.mis.productos.Utils.AuthenticationUtils;
import com.ventas.key.mis.productos.Utils.CompradorDelPedido;
import com.ventas.key.mis.productos.entity.*;
import com.ventas.key.mis.productos.entity.DetalleVentaVariante;
import com.ventas.key.mis.productos.entity.MesesIntereses;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.entity.PagosYMeses;
import com.ventas.key.mis.productos.errores.ErrorGenerico;
import com.ventas.key.mis.productos.handleExeption.GenericException;
import com.ventas.key.mis.productos.models.PageableDto;
import com.ventas.key.mis.productos.models.PginaDto;
import com.ventas.key.mis.productos.models.UsuarioDto;
import com.ventas.key.mis.productos.models.abonos.AbonoRequest;
import com.ventas.key.mis.productos.models.pedidos.AbonoDetalleItem;
import com.ventas.key.mis.productos.models.pedidos.CambiarTipoPedidoRequest;
import com.ventas.key.hexagonal.articulo.dominio.modelo.ArticuloAVender;
import com.ventas.key.mis.productos.models.pedidos.DetalleItemResponse;
import com.ventas.key.mis.productos.models.pedidos.EditarEntregaPedidoRequest;
import com.ventas.key.mis.productos.models.pedidos.NotificarPedidoRequest;
import com.ventas.key.mis.productos.models.pedidos.PedidoDetalleResponse;
import com.ventas.key.mis.productos.models.pedidos.PedidoGenerico;
import com.ventas.key.mis.productos.models.pedidos.PedidosDTOPedido;
import com.ventas.key.mis.productos.repository.IAbonoRepository;
import com.ventas.key.mis.productos.repository.IGrupoPedidoMiembroRepository;
import com.ventas.key.mis.productos.repository.IAccesorioRamoRepository;
import com.ventas.key.mis.productos.repository.IClienteRepository;
import com.ventas.key.mis.productos.repository.IColorFlorRepository;
import com.ventas.key.mis.productos.repository.IDetallePagoRepository;
import com.ventas.key.mis.productos.repository.IDetallePedidoRepository;
import com.ventas.key.mis.productos.repository.ILugarEntregaRepository;
import com.ventas.key.mis.productos.repository.IPagosYMesesRepository;
import com.ventas.key.mis.productos.repository.IPagoTarjetaIntentoRepository;
import com.ventas.key.mis.productos.repository.IPedidoRepository;
import com.ventas.key.mis.productos.repository.IProductosRepository;
import com.ventas.key.mis.productos.repository.IPromocionRepository;
import com.ventas.key.mis.productos.repository.IRamoPedidoDetalleRepository;
import com.ventas.key.mis.productos.repository.IUsuarioRepository;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import com.ventas.key.mis.productos.repository.IVarianteImagenRepository;
import com.ventas.key.mis.productos.repository.IVentaRepository;
import com.ventas.key.mis.productos.config.RabbitMQConfig;
import com.ventas.key.mis.productos.service.api.IPedidoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.RequestBody;

import java.time.LocalDate;
import java.time.LocalDateTime;
import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.LineaPorCantidad;
import com.ventas.key.hexagonal.preciocantidad.dominio.modelo.PrecioDeGrupo;
import com.ventas.key.hexagonal.preciocantidad.dominio.puerto.entrada.CalcularPreciosPorCantidadCasoUso;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Service
@Slf4j
public class PedidoServiceImpl extends CrudAbstractServiceImpl<
        Pedido,
        List<Pedido>,
        Optional<Pedido>,
        Integer,
        PginaDto<List<Pedido>>> implements IPedidoService {

    private static final String DEBES_COMPLETAR_TUS_DATOS =
            "Debes completar tus datos (nombre, apellido paterno, telefono) antes de generar un pedido";

    private final ObjectMapper objectMapper;
    private final IClienteRepository iClienteRepository;
    private final IProductosRepository iProductoRepository;
    private final IPedidoRepository iPedidoRepository;
    private final VentaServiceImpl vImpl;
    private final IUsuarioRepository iUsuarioRepository;
    private final IDetallePagoRepository iDetallePagoRepository;
    private final IDetallePedidoRepository iDetallePedidoRepository;
    private final IPagosYMesesRepository iPagosYMesesRepository;
    private final IVarianteRepository iVarianteRepository;
    private final IPromocionRepository iPromocionRepository;
    private final PromocionServiceImpl promocionService;
    private final ILugarEntregaRepository iLugarEntregaRepository;
    private final IRamoPedidoDetalleRepository iRamoPedidoDetalleRepository;
    private final IAccesorioRamoRepository iAccesorioRamoRepository;
    private final IColorFlorRepository iColorFlorRepository;
    /** Días para recoger en tienda (2026-12-22: se cambia en «⚙️ Reglas del negocio»). Por campo para no tocar el constructor. */
    @org.springframework.beans.factory.annotation.Autowired
    private ConsultarReglasCasoUso reglasDelNegocio;

    @Autowired private CacheService cacheService;
    @Autowired private BloqueoStock bloqueoStock;
    /** Precio por cantidad (grupos). Opcional: sin el, todo se cobra como antes. */
    @Autowired(required = false) private CalcularPreciosPorCantidadCasoUso preciosPorCantidad;
    /** Vuelve a decidir el precio por cantidad de las lineas de un pedido ya guardado (al quitar piezas). Opcional: sin el, todo como antes. */
    @Autowired(required = false) private com.ventas.key.hexagonal.pedidoarticulo.dominio.puerto.salida.RepreciarPorCantidadPort repreciarPorCantidad;
    /** El precio de antes de las lineas cobradas con precio de grupo (para regresarlas si el pedido se edita). */
    @Autowired(required = false) private com.ventas.key.hexagonal.preciocantidad.dominio.puerto.salida.PreciosBaseDeLineaPort preciosBaseDeLinea;
    /** Guarda a qué tipo de precio se vendió cada línea (venta, rebaja, campaña...). Opcional: sin él la venta sale igual, sin tipo. */
    @Autowired(required = false) private ClasificadorTipoPrecio clasificadorTipoPrecio;
    /** Pagar con el saldo a favor el contado que se cobra con 💵 Cobrar (R12). Opcional: sin él, un cobro que lo pide falla. */
    @Autowired(required = false) private com.ventas.key.hexagonal.dinerodevuelto.infraestructura.entrada.legado.ContadoConSaldoAFavor contadoConSaldoAFavor;
    /** Liga cada línea al viaje de compra de donde salieron sus piezas (fletes, fase 2). Opcional y nunca tira la venta. */
    @Autowired(required = false) private AsignadorDeViajeEnVenta asignadorDeViaje;
    @Autowired(required = false) private com.ventas.key.hexagonal.campana.dominio.puerto.salida.PreciosDeCampanaEnPedidoPort preciosDeCampana;
    @Autowired(required = false) private com.ventas.key.hexagonal.campana.dominio.puerto.entrada.ParticiparEnCampanaCasoUso campanas;
    @Autowired private RabbitTemplate rabbitTemplate;
    @Autowired private IVarianteImagenRepository iVarianteImagenRepository;

    // Base del micro de imagenes, para armar la url de la miniatura de cada linea del pedido.
    @org.springframework.beans.factory.annotation.Value("${api.imagenes}")
    private String endpointImagenes;

    @jakarta.annotation.PostConstruct
    public void normalizarEndpointImagenes() {
        if (endpointImagenes != null && !endpointImagenes.endsWith("/")) {
            endpointImagenes = endpointImagenes + "/";
        }
    }
    @Autowired private IVentaRepository iVentaRepository;
    // Cobros con tarjeta (dominio pagotarjeta). Puede faltar en pruebas unitarias: entonces no se revisa.
    @Autowired(required = false) private IPagoTarjetaIntentoRepository iPagoTarjetaIntentoRepository;
    /** Qué pasa con el dinero al cancelar (R-D1). Opcional: sin él se cancela como antes, sin registro del dinero. */
    @Autowired(required = false) private com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.RegistrarDineroDeCancelacionCasoUso registrarDineroDeCancelacion;
    // Sin la propiedad (produccion sin la migracion corrida) NO se consulta la tabla de cobros: la revision no existe.
    @org.springframework.beans.factory.annotation.Value("${pagos.tarjeta.habilitado:false}")
    private boolean pagoTarjetaHabilitado;
    @Autowired private IAbonoRepository iAbonoRepository;
    @Autowired(required = false) private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    @Autowired private IGrupoPedidoMiembroRepository iGrupoPedidoMiembroRepository;
    @Autowired private ConsultarGruposCasoUso consultarGrupos;
    // Hotfix 2026-12-17 (R21 de grupopedido): si el cancelado pagaba el grupo, pasa al pedido vivo mas viejo.
    @Autowired private TitularAlCancelarCasoUso titularAlCancelar;
    @Autowired private com.ventas.key.mis.productos.service.api.IAbonoService iAbonoService;
    @Autowired private EmailService emailService;
    @Autowired private RestockNotificacionService restockNotificacionService;

    // Correo fijo del ambiente (mismo que ya usa el chat/Arma tu ramo para escalar sin depender
    // de que cada cuenta ADMIN tenga su propio correo cargado en su perfil) -- pedido 2026-09-04:
    // el aviso de "nuevo pedido" no llegaba a contacto@/admin@ porque antes solo se mandaba a las
    // cuentas ADMIN con Usuario.email lleno, y ninguna lo tenia. Ahora se manda a AMBOS: este
    // correo fijo (garantizado) y, ademas, a cualquier ADMIN que si tenga su propio correo cargado.
    @org.springframework.beans.factory.annotation.Value("${chat.admin-email:}")
    private String correoAdminAmbiente;

    public PedidoServiceImpl(final IPedidoRepository iPedidoRepository, ErrorGenerico error,
                             final IClienteRepository iClienteRepository,
                             final IProductosRepository iProductoRepository,
                             final VentaServiceImpl vImpl,
                             final IUsuarioRepository iUsuarioRepository,
                             final ObjectMapper objectMapper,
                             final IDetallePagoRepository iDetallePagoRepository,
                             final IDetallePedidoRepository iDetallePedidoRepository,
                             final IPagosYMesesRepository iPagosYMesesRepository,
                             final IVarianteRepository iVarianteRepository,
                             final IPromocionRepository iPromocionRepository,
                             final PromocionServiceImpl promocionService,
                             final ILugarEntregaRepository iLugarEntregaRepository,
                             final IRamoPedidoDetalleRepository iRamoPedidoDetalleRepository,
                             final IAccesorioRamoRepository iAccesorioRamoRepository,
                             final IColorFlorRepository iColorFlorRepository) {
        super(iPedidoRepository, error);
        this.iProductoRepository = iProductoRepository;
        this.iClienteRepository = iClienteRepository;
        this.iPedidoRepository = iPedidoRepository;
        this.iUsuarioRepository = iUsuarioRepository;
        this.vImpl = vImpl;
        this.objectMapper = objectMapper;
        this.iDetallePagoRepository = iDetallePagoRepository;
        this.iDetallePedidoRepository = iDetallePedidoRepository;
        this.iPagosYMesesRepository = iPagosYMesesRepository;
        this.iVarianteRepository = iVarianteRepository;
        this.iPromocionRepository = iPromocionRepository;
        this.promocionService = promocionService;
        this.iLugarEntregaRepository = iLugarEntregaRepository;
        this.iRamoPedidoDetalleRepository = iRamoPedidoDetalleRepository;
        this.iAccesorioRamoRepository = iAccesorioRamoRepository;
        this.iColorFlorRepository = iColorFlorRepository;
    }

    // Bug encontrado 2026-08-28: ColorFlor.stock (lo que ve el cliente en "Arma tu ramo" al
    // repartir flores entre colores) es una copia separada del stock real, que vive en la
    // variante "sombra" de ese color (ver ProductoSombraServiceImpl). Cada vez que un pedido
    // mueve el stock de esa variante (venta, cancelación, edición de detalle) hay que empujar el
    // mismo valor a ColorFlor.stock -- si no, con cada ramo vendido la variante baja pero
    // ColorFlor.stock se queda pegado en el número viejo, hasta que el configurador ofrece más
    // flores de las que en realidad quedan y el pedido explota al guardar con "Stock
    // insuficiente" (síntoma reportado: el configurador decía 100 disponibles, la variante ya
    // tenía 20). No hace falta clamp a 0: la variante nunca queda negativa (los checks de arriba
    // ya lo garantizan), así que tampoco ColorFlor.stock.
    private void sincronizarStockColorFlor(Variantes variante) {
        iColorFlorRepository.findByVarianteId(variante.getId()).ifPresent(color -> {
            color.setStock(variante.getStock());
            iColorFlorRepository.save(color);
        });
    }

    // lugarEntregaId es opcional (null = no se captura el lugar de entrega en ese pedido)
    private LugarEntrega resolveLugarEntrega(Integer lugarEntregaId) {
        if (lugarEntregaId == null) return null;
        return iLugarEntregaRepository.findById(lugarEntregaId)
                .orElseThrow(() -> new RuntimeException("Lugar de entrega no encontrado: " + lugarEntregaId));
    }

    // 2026-09-04: la fecha de recogida solo la elige el cliente cuando va a "recoger en tienda"
    // (LugarEntrega.esRecogerEnTienda) -- sin lugar elegido tambien cuenta como recoger en tienda
    // (comportamiento historico, antes de que existiera este catalogo con la distincion). Para una
    // zona de entrega real (Tejupilco, Zacazonapan, etc.) la fecha se deja en null a proposito: la
    // coordina el admin despues a mano (PUT /{id}/entrega), el scheduler de auto-cancelacion por
    // TIMEOUT nunca la toca porque solo busca pedidos con fechaRecogida no nula.
    private LocalDate resolverFechaRecogida(LugarEntrega lugarEntrega, LocalDate fechaElegida) {
        boolean esRecogerEnTienda = lugarEntrega == null || Boolean.TRUE.equals(lugarEntrega.getEsRecogerEnTienda());
        if (!esRecogerEnTienda) return null;

        LocalDate hoy = LocalDate.now();
        int diasParaRecoger = reglasDelNegocio.entero(ReglaDelNegocio.DIAS_PARA_RECOGER);
        LocalDate maxFecha = hoy.plusDays(diasParaRecoger);
        if (fechaElegida == null) return maxFecha;
        if (fechaElegida.isBefore(hoy) || fechaElegida.isAfter(maxFecha)) {
            throw new RuntimeException("La fecha para recoger en tienda debe ser entre hoy y los próximos "
                    + diasParaRecoger + (diasParaRecoger == 1 ? " día" : " días"));
        }
        return fechaElegida;
    }

    @Transactional
    public Pedido savePedido(@RequestBody PedidosDTOPedido requestG, BindingResult result) throws Exception {

        // QA 2026-12-12: una cuenta sin cliente manda el pedido sin id de cliente; antes eso
        // tronaba con un error técnico. Ahora dice qué falta.
        if (requestG.getCliente() == null || requestG.getCliente().getId() <= 0) {
            throw new ExceptionErrorInesperado(DEBES_COMPLETAR_TUS_DATOS);
        }
        Cliente cliente = this.iClienteRepository.findById(requestG.getCliente().getId())
                .orElseThrow(() -> new ExceptionDataNotFound("No se encontró el cliente del pedido"));
        if (!Boolean.TRUE.equals(cliente.getCorreoVerificado())) {
            throw new RuntimeException("Debes verificar tu correo antes de generar un pedido");
        }
        if (!Boolean.TRUE.equals(cliente.getDatosCompletos())) {
            throw new RuntimeException(DEBES_COMPLETAR_TUS_DATOS);
        }
        // El cliente, el estado y el tipo del pedido los manda el front, y el front no es de confiar: quien no es administrador solo puede pedir A SU
        // NOMBRE, y solo en los estados/tipos que usa el cliente (Pendiente; APARTADO con anticipo en flores). Antes un usuario comun podia crear
        // pedidos a nombre de otro cliente (le llegaba el correo), ya "Entregado"/"Pagado" o como FIADO (auditoria de seguridad 2026-11-03).
        String estadoPedido = requestG.getEstadoPedido();
        String tipoSolicitado = requestG.getTipoPedido();
        if (!AuthenticationUtils.isAdminContext()) {
            Usuario actual = AuthenticationUtils.currentUsuario();
            boolean esSuyo = actual.getCliente() != null && actual.getCliente().getId() != null
                    && actual.getCliente().getId().equals(cliente.getId());
            if (!esSuyo) {
                throw new com.ventas.key.mis.productos.exeption.ExceptionSinPermiso("No puedes generar pedidos a nombre de otro cliente");
            }
            if (!"Pendiente".equals(estadoPedido) && !"APARTADO".equals(estadoPedido)) {
                estadoPedido = "Pendiente";
            }
            if (tipoSolicitado != null && !"NORMAL".equals(tipoSolicitado) && !"APARTADO".equals(tipoSolicitado)) {
                tipoSolicitado = "NORMAL";
            }
        }
        Pedido pedido = new Pedido();
        pedido.setCliente(cliente);
        pedido.setEstadoPedido(estadoPedido);
        pedido.setFechaPedido(requestG.getFechaPedido());
        pedido.setFechaHoraRegistro(LocalDateTime.now());
        pedido.setObservaciones(requestG.getObservaciones());
        pedido.setNombreReceptor(requestG.getNombreReceptor());
        pedido.setDireccionEntrega(requestG.getDireccionEntrega());
        pedido.setLatitud(requestG.getLatitud());
        pedido.setLongitud(requestG.getLongitud());
        pedido.setReferencias(requestG.getReferencias());
        LugarEntrega lugarEntrega = resolveLugarEntrega(requestG.getLugarEntregaId());
        pedido.setLugarEntrega(lugarEntrega);
        pedido.setFechaRecogida(resolverFechaRecogida(lugarEntrega, requestG.getFechaRecogida()));
        pedido.setUrlFacebook(requestG.getUrlFacebook());
        String tipoPedido = tipoSolicitado != null ? tipoSolicitado : "NORMAL";
        pedido.setTipoPedido(tipoPedido);
        pedido.setTotalPagado(0.0);

        List<DetallePedido> detallePedido = new ArrayList<>();
        // Precio por cantidad: con TODO lo que lleva el pedido (las piezas solo se suman dentro del mismo grupo).
        Map<Integer, PrecioDeGrupo> preciosDeGrupo = preciosDeGrupoDelPedido(requestG.getDetalles());

        for (var mpa : requestG.getDetalles()) {
            if (mpa.getCantidad() == null || mpa.getCantidad() <= 0) {
                throw new RuntimeException("La cantidad es obligatoria y debe ser mayor a 0");
            }

            Variantes variante = null;
            Producto prod;

            if (mpa.getVarianteId() != null) {
                // Tambien se relee: el precio por cantidad ya trajo el articulo, y sin releerlo la ultima pieza se vendia dos veces.
                variante = bloqueoStock.bloquear(iVarianteRepository.findByIdWithLock(mpa.getVarianteId())
                        .orElseThrow(() -> new RuntimeException("Artículo no encontrado: " + mpa.getVarianteId())));
                // findByIdWithLock aqui esperaba el bloqueo pero devolvia el producto que ya trajo el articulo (valor viejo).
                prod = bloqueoStock.bloquear(variante.getProducto());
                articuloAVender(prod, variante).exigirQueSePuedaVender(mpa.getCantidad());

                variante.setStock(variante.getStock() - mpa.getCantidad());
                iVarianteRepository.save(variante);
                sincronizarStockColorFlor(variante);
            } else {
                prod = bloqueoStock.bloquear(this.iProductoRepository.findById(mpa.getProducto().getId())
                        .orElseThrow(() -> new RuntimeException("Producto no encontrado: " + mpa.getProducto().getId())));
                ArticuloAVender.soloModelo(prod.getNombre(), prod.getHabilitado() == '1', stockDe(prod))
                        .exigirQueSePuedaVender(mpa.getCantidad());
            }

            // Lineas sin promocionId deben pagar el precio de catalogo — el precio con descuento
            // solo es valido dentro de una promocion (validada aparte en validarLineasDePromocion).
            // Sin este chequeo, el front (o cualquiera con el token) podia mandar cualquier precio.
            double precioLinea = mpa.getPrecioUnitario() == null ? 0.0 : mpa.getPrecioUnitario();
            if (mpa.getPromocionId() == null) {
                PrecioDeGrupo grupo = preciosDeGrupo.get(prod.getId());
                validarPrecioCatalogo(prod, variante, mpa.getPrecioUnitario(), grupo);
                // Si el pedido junta el minimo del grupo, se cobra su precio de grupo aunque el front mande el normal (gana el mas bajo).
                precioLinea = precioAplicado(precioLinea, grupo);
            }

            prod.setStock(prod.getStock() - mpa.getCantidad());
            this.iProductoRepository.save(prod);

            DetallePedido dta = new DetallePedido();
            dta.setCantidad(mpa.getCantidad());
            dta.setPrecioUnitario(precioLinea);
            // Si la linea se cobra con precio de grupo, se recuerda el que tenia antes (se registra al guardar el pedido).
            if (mpa.getPromocionId() == null && mpa.getPrecioUnitario() != null && precioLinea < mpa.getPrecioUnitario() - 0.005) {
                dta.setPrecioAntesDeGrupo(mpa.getPrecioUnitario());
            }
            // El subtotal se CALCULA, no se lee del request. El precio unitario si viene del
            // front, pero pasa por validarPrecioCatalogo (linea sin promocion) o por
            // validarLineasDePromocion (linea con promocion). El subtotal no lo validaba nadie:
            // con promocionId el request podia traer el precio correcto y un subTotal de 1, y
            // como totalPedido se arma sumando subtotales, el pedido entero quedaba en 1.
            dta.setSubTotal(precioLinea * mpa.getCantidad());
            dta.setPedido(pedido);
            dta.setProducto(prod);
            dta.setVariante(variante);
            if (mpa.getPromocionId() != null) {
                Promocion promocion = this.iPromocionRepository.findById(mpa.getPromocionId())
                        .orElseThrow(() -> new RuntimeException("La promocion ya no esta disponible"));
                dta.setPromocion(promocion);
            }
            detallePedido.add(dta);
        }

        validarLineasDePromocion(detallePedido);

        pedido.setDetalles(detallePedido);
        double totalPedido = detallePedido.stream().mapToDouble(DetallePedido::getSubTotal).sum();
        pedido.setTotalPedido(totalPedido);
        Pedido saved = this.iPedidoRepository.save(pedido);
        recordarPreciosAntesDeGrupo(detallePedido);
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        notificarPedidoCreado(saved);
        return saved;
    }

    /**
     * Al generar un pedido (2026-09-03): confirmación SIEMPRE al cliente (comprobante, no
     * transaccional -- no depende de recibirCorreos, ver EmailService.enviarConfirmacionPedido) y
     * aviso a los admins SOLO si quien generó el pedido fue el propio cliente (si lo generó un
     * admin, ya lo sabe). Nunca debe tumbar la transacción de creación del pedido si el correo falla.
     */
    private void notificarPedidoCreado(Pedido pedido) {
        // Trazabilidad completa (pedido 2026-09-04, para aislar de una vez un correo que aparecia
        // en el log sin explicacion clara junto al aviso de pedido) -- info, no debug, para que
        // quede en el log de siempre sin tener que cambiar el nivel de logging del pod.
        Cliente clienteLog = pedido.getCliente();
        log.info("notificarPedidoCreado INICIO pedidoId={} clienteId={} clienteCorreo={} generadoPorAdmin={}",
                pedido.getId(),
                clienteLog != null ? clienteLog.getId() : null,
                clienteLog != null ? clienteLog.getCorreoElectronico() : null,
                AuthenticationUtils.isAdminContext());

        try {
            Cliente cliente = pedido.getCliente();
            if (cliente != null && cliente.getCorreoElectronico() != null && !cliente.getCorreoElectronico().isBlank()) {
                emailService.enviarConfirmacionPedido(
                        cliente.getCorreoElectronico(), cliente.getNombrePersona(), pedido.getId(), pedido.getTotalPedido());
                log.info("notificarPedidoCreado: confirmacion al cliente mandada a {}", cliente.getCorreoElectronico());
            } else {
                log.info("notificarPedidoCreado: cliente sin correo, no se manda confirmacion");
            }
        } catch (Exception e) {
            log.warn("No se pudo enviar confirmacion de pedido id={}: {}", pedido.getId(), e.getMessage(), e);
        }

        if (AuthenticationUtils.isAdminContext()) {
            log.info("notificarPedidoCreado FIN pedidoId={}: lo genero un admin, no se avisa a nadie mas", pedido.getId());
            return;
        }

        try {
            String nombreCliente = pedido.getCliente() != null ? pedido.getCliente().getNombrePersona() : "Cliente";
            Set<String> destinatarios = new LinkedHashSet<>();
            log.info("notificarPedidoCreado: correoAdminAmbiente (chat.admin-email) = '{}'", correoAdminAmbiente);
            if (correoAdminAmbiente != null && !correoAdminAmbiente.isBlank()) {
                destinatarios.add(correoAdminAmbiente);
            }
            List<Usuario> admins = iUsuarioRepository.findByRoles_NombreRolAndEnabledTrue("ROLE_ADMIN");
            log.info("notificarPedidoCreado: {} cuenta(s) ROLE_ADMIN encontrada(s): {}",
                    admins.size(),
                    admins.stream()
                            .map(a -> a.getId() + ":" + a.getUsername() + ":" + a.getEmail())
                            .reduce((a, b) -> a + ", " + b).orElse("(ninguna)"));
            for (Usuario admin : admins) {
                if (admin.getEmail() != null && !admin.getEmail().isBlank()) {
                    destinatarios.add(admin.getEmail());
                }
            }
            log.info("notificarPedidoCreado: destinatarios finales del aviso = {}", destinatarios);
            for (String destino : destinatarios) {
                emailService.enviarAvisoNuevoPedido(destino, pedido.getId(), nombreCliente, pedido.getTotalPedido());
                log.info("notificarPedidoCreado: aviso de pedido mandado a {}", destino);
            }
            log.info("notificarPedidoCreado FIN pedidoId={}: {} aviso(s) mandado(s)", pedido.getId(), destinatarios.size());
        } catch (Exception e) {
            log.warn("No se pudo avisar a los admins del pedido nuevo id={}: {}", pedido.getId(), e.getMessage(), e);
        }
    }

    // El precio/subtotal que manda el cliente en una linea normal (sin promocionId) debe
    // coincidir con el precio real del producto — de lo contrario cualquiera con sesion podria
    // editar el request y pagar lo que quiera. Tolerancia de 1 centavo por redondeo de Double.
    /**
     * Una linea sin promocion se cobra a uno de los dos precios del catalogo: el normal o el de
     * rebaja. Nada mas.
     *
     * <p>Hasta el 2026-09-22 solo se aceptaba el normal, asi que para venderle mas barato a
     * alguien habia que armarle una promocion -- mas trabajo, y quedaba registrada una promocion
     * que nunca existio. El campo {@code precio_rebaja} ya existia: se capturaba y se mostraba en
     * el admin, pero no habia forma de cobrarlo.
     *
     * <p>Sigue sin poder mandarse un precio arbitrario: los dos valores salen del catalogo, asi
     * que el front elige entre ellos pero no inventa ninguno. El subtotal tampoco se valida
     * porque ya no se usa el del request -- se calcula (ver savePedido).
     */
    private void validarPrecioCatalogo(Producto prod, Variantes variante, Double precioUnitario) {
        validarPrecioCatalogo(prod, variante, precioUnitario, null);
    }

    private void validarPrecioCatalogo(Producto prod, Variantes variante, Double precioUnitario, PrecioDeGrupo grupo) {
        if (precioUnitario == null) {
            throw new RuntimeException("Falta el precio de " + prod.getNombre());
        }
        // El articulo puede tener precio propio (2026-09-29); si no, son los del producto.
        Double precioNormal = variante != null ? variante.precioNormal() : prod.getPrecioVenta();
        Double precioDescuento = variante != null ? variante.precioDescuento() : prod.getPrecioRebaja();
        double normal = precioNormal != null ? precioNormal : 0.0;
        // La rebaja solo la puede dar el admin (hotfix 2026-09-29): es un descuento que decide en
        // el momento, no un precio de lista. Para un cliente no existe, ni en el mensaje de error.
        // Salvo que el admin la haya activado en la card (R8): ahi ES el precio de lista.
        boolean puedeRebaja = AuthenticationUtils.isAdminContext()
                || (variante != null && variante.cobraConDescuento());
        double rebaja = puedeRebaja && precioDescuento != null ? precioDescuento : 0.0;

        boolean esNormal = Math.abs(precioUnitario - normal) <= 0.01;
        // Una rebaja en 0 significa "este producto no tiene rebaja", no "sale gratis".
        boolean esRebaja = rebaja > 0 && Math.abs(precioUnitario - rebaja) <= 0.01;
        // El precio de grupo solo es valido si el pedido junto el minimo del grupo (se calcula en el back).
        boolean esGrupo = grupo != null && Math.abs(precioUnitario - grupo.precio().doubleValue()) <= 0.01;

        if (!esNormal && !esRebaja && !esGrupo) {
            String validos = rebaja > 0
                    ? String.format("%.2f (normal) o %.2f (rebaja)", normal, rebaja)
                    : String.format("%.2f", normal);
            if (grupo != null) {
                validos += String.format(" o %.2f (precio de grupo)", grupo.precio().doubleValue());
            }
            throw new RuntimeException(String.format(
                    "El precio de %s no es valido: llego %.2f y los precios de catalogo son %s",
                    prod.getNombre(), precioUnitario, validos));
        }
    }

    /** Los precios de grupo que le tocan a este pedido, por producto. Las lineas de una promocion (combo) no cuentan. */
    private Map<Integer, PrecioDeGrupo> preciosDeGrupoDelPedido(List<com.ventas.key.mis.productos.models.pedidos.DetallePedidosDTOPedido> detalles) {
        if (preciosPorCantidad == null || detalles == null) {
            return Map.of();
        }
        List<LineaPorCantidad> lineas = new ArrayList<>();
        for (var mpa : detalles) {
            if (mpa.getPromocionId() != null || mpa.getCantidad() == null || mpa.getCantidad() <= 0) {
                continue;
            }
            if (mpa.getVarianteId() != null) {
                iVarianteRepository.findById(mpa.getVarianteId())
                        .ifPresent(v -> lineas.add(new LineaPorCantidad(v.getProducto().getId(), mpa.getCantidad())));
            } else if (mpa.getProducto() != null) {
                lineas.add(new LineaPorCantidad(mpa.getProducto().getId(), mpa.getCantidad()));
            }
        }
        return preciosPorCantidad.calcular(lineas);
    }

    /** Registra el precio de antes de las lineas cobradas con precio de grupo. Va DESPUES de guardar el pedido: hasta entonces las lineas no tienen id. */
    private void recordarPreciosAntesDeGrupo(List<DetallePedido> detalles) {
        if (preciosBaseDeLinea == null || detalles == null) {
            return;
        }
        Map<Integer, java.math.BigDecimal> bases = new LinkedHashMap<>();
        for (DetallePedido d : detalles) {
            if (d.getId() != null && d.getPrecioAntesDeGrupo() != null) {
                bases.put(d.getId(), java.math.BigDecimal.valueOf(d.getPrecioAntesDeGrupo()));
            }
        }
        preciosBaseDeLinea.guardar(bases);
    }

    /** Gana el precio mas bajo: el de grupo solo se usa si es menor al que llego. */
    private static double precioAplicado(double precio, PrecioDeGrupo grupo) {
        return grupo != null && grupo.precio().doubleValue() < precio - 0.005 ? grupo.precio().doubleValue() : precio;
    }

    // Agrupa las lineas del pedido que traen promocionId y valida cada combo contra
    // PromocionServiceImpl (vigencia, precios, y que el pedido sea de contado).
    private void validarLineasDePromocion(List<DetallePedido> detallePedido) {
        Map<Integer, List<PromocionServiceImpl.LineaPromocionCheck>> lineasPorPromocion = new LinkedHashMap<>();
        for (DetallePedido d : detallePedido) {
            if (d.getPromocion() != null) {
                lineasPorPromocion.computeIfAbsent(d.getPromocion().getId(), k -> new ArrayList<>())
                        .add(new PromocionServiceImpl.LineaPromocionCheck(
                                d.getVariante().getId(), d.getCantidad(), d.getPrecioUnitario()));
            }
        }
        for (var entry : lineasPorPromocion.entrySet()) {
            promocionService.validarLineasPromocion(entry.getKey(), entry.getValue());
        }
    }

    @Transactional
    @Override
    public PedidoGenerico updatePedido(int id, PedidoGenerico requestG) throws Exception {
        // Con bloqueo: dos cobros a la vez creaban dos ventas del mismo pedido.
        Pedido pedido = this.iPedidoRepository.findByIdWithLock(id)
                .orElseThrow(() -> new GenericException(500, "El pedido no existe"));

        exigirSinCobroConTarjeta(id, "cobrar en efectivo");      // no se cobra dos veces: efectivo y tarjeta a la vez
        if ("Entregado".equals(pedido.getEstadoPedido())) {
            throw new RuntimeException("El pedido ya fue confirmado");
        }
        if ("cancelado".equals(pedido.getEstadoPedido())) {
            throw new RuntimeException("El pedido está cancelado y no se puede confirmar");
        }
        if ("APARTADO".equals(pedido.getTipoPedido()) || "FIADO".equals(pedido.getTipoPedido())) {
            throw new RuntimeException("Los pedidos de tipo " + pedido.getTipoPedido() + " se liquidan mediante abonos, no por esta vía");
        }
        exigirQueNoEstePagado(pedido);

        PagosYMeses pagosYMeses = iPagosYMesesRepository.findById(requestG.getPagosYMesesId())
                .orElseThrow(() -> new RuntimeException("Opción de pago no válida"));

        MesesIntereses mesesIntereses = pagosYMeses.getMesesIntereses();

        // Lo que se queda la terminal, en % del precio: 0 en efectivo y transferencia; con tarjeta, la tarifa más su IVA.
        double porcentajeDeComision = ComisionDelCatalogoDePagos.porcentajeDe(pagosYMeses);

        // detallePago solo aplica cuando hay tarifa/IVA (para tarjetas)
        DetallePago detallePago = null;
        if (mesesIntereses.getTarifaTerminal() != null && mesesIntereses.getIvaTerminal() != null) {
            DetallePagoId detallePagoId = new DetallePagoId(
                    pagosYMeses.getTipoPago().getId(),
                    mesesIntereses.getTarifaTerminal().getId(),
                    mesesIntereses.getIvaTerminal().getId()
            );
            detallePago = iDetallePagoRepository.findById(detallePagoId).orElse(null);
        }

        Usuario quienCobra = usuarioQueCobra(requestG);

        Venta venta = new Venta();
        venta.setEstadoVenta("Entregado");
        venta.setFechaVenta(LocalDateTime.now());
        venta.setPedido(pedido);
        venta.setUsuario(quienCobra);
        venta.setCliente(pedido.getCliente());
        venta.setClienteSinRegistro(pedido.getClienteSinRegistro());
        venta.setDetallePago(detallePago);
        venta.setPagosYMeses(pagosYMeses);

        List<DetalleVentaVariante> det = new ArrayList<>();
        java.util.Map<Integer, String> origenesDePrecio = clasificadorTipoPrecio == null ? null : clasificadorTipoPrecio.origenesDe(pedido.getDetalles());
        for (DetallePedido dp : pedido.getDetalles()) {
            // Un producto sin precio de compra truena aquí y deshace el cobro del pedido: cuenta como 0 (igual que el cobro con tarjeta).
            Double costoRegistrado = dp.getVariante().getProducto().getPrecioCosto();
            double precioCosto = costoRegistrado != null ? costoRegistrado : 0.0;
            double subTotal     = dp.getSubTotal();
            double costoTotal   = precioCosto * dp.getCantidad();
            double comision     = ComisionDeTerminal.pesosDe(subTotal, porcentajeDeComision);
            double ganancia     = subTotal - costoTotal - comision;

            DetalleVentaVariante dvv = new DetalleVentaVariante();
            dvv.setCantidad(dp.getCantidad());
            dvv.setPrecioUnitario(dp.getPrecioUnitario());
            dvv.setSubTotal(subTotal);
            dvv.setPrecioCosto(precioCosto);
            dvv.setGanancia(ganancia);
            dvv.setFechaVenta(LocalDate.now());
            dvv.setVariante(dp.getVariante());
            dvv.setTipoPrecio(clasificadorTipoPrecio == null ? null : clasificadorTipoPrecio.deLinea(dp, origenesDePrecio));
            dvv.setVenta(venta);
            det.add(dvv);
        }

        double totalVenta    = det.stream().mapToDouble(DetalleVentaVariante::getSubTotal).sum();
        double gananciaTotal = det.stream().mapToDouble(DetalleVentaVariante::getGanancia).sum();

        venta.setTotalVenta(totalVenta);
        venta.setGananciaTotal(gananciaTotal);
        venta.setDetalles(det);

        pedido.setEstadoPedido("Entregado");
        this.iPedidoRepository.save(pedido);
        pagarConSaldoAFavor(pedido, totalVenta, pagosYMeses, requestG.getMontoConSaldo());
        notificarSeguimientoPedido(pedido);
        this.vImpl.save(venta);
        if (asignadorDeViaje != null) {
            asignadorDeViaje.asignar(venta);
        }
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        return new PedidoGenerico();
    }

    /**
     * Un Ir pagando que se termino de pagar y paso a contado quedaba «PAGADO» con su venta hecha, y «Cobrar» lo cobraba otra vez.
     * Se revisa tambien la venta, por los pedidos que ya estan asi en la base.
     */
    private void exigirQueNoEstePagado(Pedido pedido) {
        if ("PAGADO".equals(pedido.getEstadoPedido()) || iVentaRepository.findByPedidoId(pedido.getId()).isPresent()) {
            throw new ExceptionOperacionNoPermitida("El pedido " + pedido.getId() + " ya está pagado: no se cobra otra vez");
        }
    }

    /**
     * Quien registra la venta es quien esta cobrando. Antes se buscaba el usuario del cliente del pedido, y un cliente sin registro
     * no tiene: «Cobrar» fallaba. Sin sesion (aviso de Mercado Pago) se queda la busqueda de siempre.
     */
    private Usuario usuarioQueCobra(PedidoGenerico requestG) {
        Integer usuarioId = AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId)
                .orElseGet(() -> usuarioDelCliente(requestG.getCliente().getId()));
        return iUsuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ExceptionDataNotFound("No se encontró el usuario"));
    }

    private Integer usuarioDelCliente(int clienteId) {
        UsuarioDto usuario = iUsuarioRepository.findUserByIdCliente(clienteId)
                .orElseThrow(() -> new ExceptionDataNotFound("No se encontró el usuario"));
        return (int) usuario.getIdUsuario();
    }

    /** R12 de dinerodevuelto: la parte del contado que paga con su saldo a favor. Sin monto no hace nada. */
    private void pagarConSaldoAFavor(Pedido pedido, double totalDelPedido, PagosYMeses formaDelResto, Double montoConSaldo) {
        if (montoConSaldo == null || montoConSaldo <= 0) {
            return;
        }
        if (contadoConSaldoAFavor == null) {
            throw new RuntimeException("El saldo a favor no está disponible");
        }
        contadoConSaldoAFavor.pagar(pedido, totalDelPedido, formaDelResto, montoConSaldo,
                AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId).orElse(null));
    }

    @Override
    public PageableDto<List<PedidoGenerico>> obtenerPedido(int id, int size, int pageSize) {
        // `id` es un cliente_id -- sin este chequeo cualquier usuario autenticado podia mandar el
        // id de OTRO cliente por la URL y ver su historial completo de pedidos (nombre, correo,
        // telefono y detalle de cada compra), pura IDOR (encontrado 2026-08-27). ADMIN si puede
        // consultar el de cualquiera; un cliente solo el suyo, sin importar que id venga en la URL.
        int idEfectivo = AuthenticationUtils.isAdminContext() ? id : idClientePropio();
        Pageable pageable = PageRequest.of(pageSize, size);
        Page<String> jsonList = iPedidoRepository.findPedidoPorId2(idEfectivo, pageable);
        return getListPageableDto(jsonList);
    }

    @Override
    public PageableDto<List<PedidoGenerico>> obtenerPedidoPorId(int idPedido, int idCliente,int size, int pageSize) {
        // Mismo chequeo que obtenerPedido() -- idCliente tambien es atacable por URL.
        int idClienteEfectivo = AuthenticationUtils.isAdminContext() ? idCliente : idClientePropio();
        Pageable pageable = PageRequest.of(pageSize, size);
        Page<String> jsonList = iPedidoRepository.pediodPorId(idPedido, idClienteEfectivo,pageable);
        return getListPageableDto(jsonList);
    }

    /** Cliente del usuario autenticado, o -1 (ningun cliente tiene ese id) si no tiene uno ligado. */
    private int idClientePropio() {
        Cliente cliente = AuthenticationUtils.currentUsuario().getCliente();
        return cliente != null ? cliente.getId() : -1;
    }

    @Override
    public PageableDto<List<PedidoGenerico>> buscarClientePorPedido(String buscar, Integer lugarEntregaId, List<String> tipoPedido, List<String> estadoPedido, int size, int pageSize) {
        Pageable pageable = PageRequest.of(pageSize, size);
        boolean sinFiltroTipo = (tipoPedido == null || tipoPedido.isEmpty());
        // IN (:tipoPedido) necesita una lista no vacia siempre -- si no hay filtro, se manda un
        // dummy con los 3 tipos validos, pero sinFiltroTipo=true hace que el OR ya no dependa de el.
        List<String> tiposParaQuery = sinFiltroTipo
                ? List.of("NORMAL", "APARTADO", "FIADO")
                : tipoPedido;

        boolean sinFiltroEstado = (estadoPedido == null || estadoPedido.isEmpty());
        // estado_pedido esta guardado con mayusculas inconsistentes segun quien lo escribio
        // ('PAGADO', 'cancelado', 'Entregado'), asi que se compara en mayusculas de los dos lados
        // para que el front pueda mandar el valor como lo tenga a la mano.
        List<String> estadosParaQuery = sinFiltroEstado
                ? List.of("PAGADO")
                : estadoPedido.stream().map(e -> e.toUpperCase()).toList();
        Page<String> jsonList;
        if(buscar.isEmpty()){
            jsonList = iPedidoRepository.buscarTodosLosPedidos(lugarEntregaId, sinFiltroTipo, tiposParaQuery, sinFiltroEstado, estadosParaQuery, pageable);
        }else{
            jsonList = iPedidoRepository.buscarPedidosPorCliente(buscar, lugarEntregaId, sinFiltroTipo, tiposParaQuery, sinFiltroEstado, estadosParaQuery, pageable);
        }
        PageableDto<List<PedidoGenerico>> pagina = getListPageableDto(jsonList);
        marcarGrupos(pagina.getList());
        return pagina;
    }

    /** A cada card le pone el grupo activo en el que esta, para que muestre el total de todos. */
    private void marcarGrupos(List<PedidoGenerico> pedidos) {
        if (pedidos == null || pedidos.isEmpty()) {
            return;
        }
        List<Integer> ids = pedidos.stream().map(p -> p.getPedido().getId()).toList();
        Map<Integer, GrupoPedidos> grupos = consultarGrupos.gruposActivosDe(ids);
        for (PedidoGenerico p : pedidos) {
            GrupoPedidos grupo = grupos.get(p.getPedido().getId());
            if (grupo != null) {
                p.getPedido().setGrupo(GrupoEnListaResponse.de(grupo, p.getPedido().getId()));
            }
        }
    }


    private static ArticuloAVender articuloAVender(Producto prod, Variantes variante) {
        return ArticuloAVender.deArticulo(
                ArticuloAVender.nombreVisible(prod.getNombre(), variante.getTalla(), variante.getColor()),
                prod.getHabilitado() == '1', stockDe(prod),
                variante.getHabilitado() == '1', variante.getStock());
    }

    private static int stockDe(Producto prod) {
        return prod.getStock() != null ? prod.getStock() : 0;
    }

    /**
     * Un pedido con un cobro de tarjeta en proceso, o ya cobrado y no devuelto del todo, no se cancela ni cambia de
     * forma de cobro por esta via: el dinero esta en la tarjeta del cliente y regresarlo es una devolucion en
     * Mercado Pago (dominio pagotarjeta). Si no, el pedido quedaria sin cobro y la tarjeta cobrada.
     */
    private void exigirSinCobroConTarjeta(int pedidoId, String queSeIntenta) {
        if (!pagoTarjetaHabilitado || iPagoTarjetaIntentoRepository == null) {
            return;
        }
        if (iPagoTarjetaIntentoRepository.existsByPedidoIdAndEstadoIn(pedidoId,
                java.util.List.of("CREADO", "ENVIADO", "APROBADO", "COBRADO_SIN_APLICAR", "DEVUELTO_PARCIAL"))) {
            throw new RuntimeException("El pedido " + pedidoId + " tiene un cobro con tarjeta en proceso o sin devolver por "
                    + "completo, así que no se puede " + queSeIntenta + " todavía. Primero hay que cancelar el cobro "
                    + "o devolver el dinero de la tarjeta");
        }
    }

    /** Con su propia transacción: llamar al de abajo desde aquí la reusa (sin ella, el bloqueo del pedido falla). */
    @Transactional
    @Override
    public void deletePedidoById(int id, String motivo) {
        deletePedidoById(id, motivo, null);
    }

    @Transactional
    @Override
    public String deletePedidoById(int id, String motivo, String destinoDinero) {
        // Con bloqueo: una segunda cancelacion simultanea espera aqui y luego ve "cancelado".
        Pedido pedido = iPedidoRepository.findByIdWithLock(id)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));
        exigirSinCobroConTarjeta(id, "cancelar");

        if ("cancelado".equals(pedido.getEstadoPedido())) {
            throw new RuntimeException("No se puede cancelar un pedido en estado: " + pedido.getEstadoPedido());
        }

        // Entregado (venta al contado) y PAGADO (credito ya liquidado) significan que la mercancia
        // y el dinero ya cambiaron de manos y que ya existe una Venta ligada al pedido -- cancelar
        // aqui es en realidad una devolucion, solo la puede registrar un ADMIN, y no se puede usar
        // un motivo de "no se presento" (eso afectaria el score de rifa de un cliente que si cumplio).
        boolean esDevolucion = "Entregado".equals(pedido.getEstadoPedido()) || "PAGADO".equals(pedido.getEstadoPedido());
        if (esDevolucion) {
            if (!AuthenticationUtils.isAdminContext()) {
                throw new RuntimeException("Solo un administrador puede cancelar un pedido que ya fue entregado o pagado");
            }
            if ("TIMEOUT".equals(motivo) || "NO_SE_PRESENTO".equals(motivo)) {
                throw new RuntimeException("Ese motivo es para pedidos que no se recogieron, no aplica para un pedido ya entregado");
            }
        }

        // FIADO activo ya entrego la mercancia al cliente (igual que en AbonoServiceImpl.cancelarPedido) --
        // no se le devuelve el stock solo por dejar de pagar, queda como deuda incobrable. Si ya es una
        // devolucion (PAGADO/Entregado) si se devuelve, porque el cliente esta regresando algo que ya tenia.
        // Desde 2026-10-06 la entrega va aparte: un Ir pagando que todavia no se lo lleva tiene la
        // mercancia en la tienda, asi que al cancelarlo si regresa stock.
        boolean esFiadoActivo = "FIADO".equals(pedido.getTipoPedido()) && !esDevolucion
                && pedido.isEntregado();

        // R-D1: se revisa qué pasa con el dinero ANTES de tocar el stock, así un rechazo no deja nada a medias.
        com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoACancelar pedidoACancelar =
                com.ventas.key.hexagonal.dinerodevuelto.infraestructura.salida.persistencia.PedidoACancelarDesdeEntidad.de(pedido);
        com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DestinoDelDinero destinoElegido =
                com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DestinoDelDinero.desdeTexto(destinoDinero);
        if (registrarDineroDeCancelacion != null) {
            registrarDineroDeCancelacion.revisar(pedidoACancelar, destinoElegido);
        }

        if (!esFiadoActivo) {
            pedido.getDetalles().forEach(detalle -> {
                // Orden de bloqueo igual que en las ventas: articulo -> producto. Los dos vienen del pedido (EAGER):
                // se bloquean y se releen, si no se pisaba lo que vendio otra caja mientras tanto.
                Variantes varianteBloqueada = bloqueoStock.bloquear(detalle.getVariante());
                Producto prod = bloqueoStock.bloquear(detalle.getProducto());
                prod.setStock(prod.getStock() + detalle.getCantidad());
                iProductoRepository.save(prod);

                if (varianteBloqueada != null) {
                    Variantes variante = varianteBloqueada;
                    int stockAntes = variante.getStock();
                    variante.setStock(variante.getStock() + detalle.getCantidad());
                    iVarianteRepository.save(variante);
                    sincronizarStockColorFlor(variante);
                    restockNotificacionService.notificarSiRestock(variante, stockAntes);
                }
            });
        }

        pedido.setEstadoPedido("cancelado");
        pedido.setMotivoCancelacion(motivo);
        pedido.setFechaCancelacion(LocalDate.now());
        iPedidoRepository.save(pedido);
        titularAlCancelar.alCancelarPedido(pedido.getId(),
                AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId).orElse(null));
        notificarSeguimientoPedido(pedido);

        if (esDevolucion) {
            iVentaRepository.findByPedidoId(pedido.getId()).ifPresent(this::marcarDevuelta);
            iVentaRepository.ventasRepetidasDelPedido(pedido.getId()).forEach(this::marcarDevuelta);
        }

        String fraseDelDinero = "";
        if (registrarDineroDeCancelacion != null) {
            Integer quienCancela = AuthenticationUtils.currentUsuarioOpt().map(u -> u.getId()).orElse(null);
            com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DineroDeCancelacion dinero =
                    registrarDineroDeCancelacion.registrar(pedidoACancelar, destinoElegido, quienCancela);
            fraseDelDinero = dinero.decision().enPalabras();
            if (dinero.decision().hayDinero() && !dinero.guardado()) {
                fraseDelDinero += " (No quedó registrado: falta correr la migración del dinero al cancelar.)";
            }
        }

        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        return fraseDelDinero;
    }

    @Transactional
    @Override
    public void eliminarDetallePedido(int pedidoId, int productoId, int cantidad, Integer detalleId) {
        exigirSinCobroConTarjeta(pedidoId, "quitar artículos");
        // Una cantidad negativa sumaba piezas a la linea sin revisar stock y bajaba el inventario.
        if (cantidad < 1) {
            throw new RuntimeException("La cantidad a quitar tiene que ser al menos 1");
        }
        Pedido pedido = iPedidoRepository.findByIdWithLock(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));

        if ("Entregado".equals(pedido.getEstadoPedido())) {
            throw new RuntimeException("No se puede modificar un pedido ya entregado");
        }
        if ("cancelado".equals(pedido.getEstadoPedido())) {
            throw new RuntimeException("No se puede modificar un pedido cancelado");
        }

        // Con detalleId se quita esa linea exacta. Solo con el producto se tomaba la primera de ese
        // modelo: con dos tallas del mismo modelo (o el mismo articulo en promocion y suelto) se
        // quitaba la que no era.
        DetallePedido detalle = pedido.getDetalles().stream()
                .filter(d -> detalleId != null ? d.getId().equals(detalleId) : d.getProducto().getId().equals(productoId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("El artículo no existe en este pedido"));
        if (!detalle.getProducto().getId().equals(productoId)) {
            throw new RuntimeException("La linea " + detalleId + " del pedido #" + pedidoId + " no es de ese artículo");
        }

        // Una promocion es un combo: o esta completa, o no esta (R4 del dominio pedidoarticulo).
        // Hasta el 2026-09-22 este boton dejaba sacar una linea suelta de una promocion, y el
        // resto del combo se quedaba al precio promocional -- cobrando un descuento por una
        // condicion que ya no se cumplia, y en silencio.
        if (detalle.getPromocion() != null) {
            throw new RuntimeException(String.format(
                    "'%s' es parte de la promocion '%s' y no se puede quitar solo: el precio de "
                            + "promocion existe porque se llevan todas las piezas juntas. Hay que quitar "
                            + "la promocion completa (DELETE /v1/pedidos/%d/promociones/%d)",
                    detalle.getProducto().getNombre(),
                    detalle.getPromocion().getDescripcion(),
                    pedidoId,
                    detalle.getPromocion().getId()));
        }

        if (cantidad >= detalle.getCantidad() && pedido.getDetalles().size() == 1) {
            throw new RuntimeException(String.format(
                    "'%s' es el ultimo articulo del pedido #%d. Para regresar todo, cancela el pedido",
                    detalle.getProducto().getNombre(), pedidoId));
        }

        // articulo -> producto, bloqueados y releidos (vienen del pedido por EAGER).
        bloqueoStock.bloquear(detalle.getVariante());
        Producto prod = bloqueoStock.bloquear(detalle.getProducto());

        if (cantidad >= detalle.getCantidad()) {
            prod.setStock(prod.getStock() + detalle.getCantidad());
            iProductoRepository.save(prod);
            if (detalle.getVariante() != null) {
                Variantes variante = iVarianteRepository.findById(detalle.getVariante().getId())
                        .orElseThrow(() -> new RuntimeException("Artículo no encontrado al devolver stock"));
                variante.setStock(variante.getStock() + detalle.getCantidad());
                iVarianteRepository.save(variante);
                sincronizarStockColorFlor(variante);
            }
            iDetallePedidoRepository.delete(detalle);
            pedido.getDetalles().remove(detalle);
        } else {
            prod.setStock(prod.getStock() + cantidad);
            iProductoRepository.save(prod);
            if (detalle.getVariante() != null) {
                Variantes variante = iVarianteRepository.findById(detalle.getVariante().getId())
                        .orElseThrow(() -> new RuntimeException("Artículo no encontrado al devolver stock"));
                variante.setStock(variante.getStock() + cantidad);
                iVarianteRepository.save(variante);
                sincronizarStockColorFlor(variante);
            }
            detalle.setCantidad(detalle.getCantidad() - cantidad);
            detalle.setSubTotal(detalle.getPrecioUnitario() * detalle.getCantidad());
            iDetallePedidoRepository.save(detalle);
        }

        // Precio por cantidad (grupos de precio): con lo que queda en el pedido, las lineas regresan a su precio de antes si el grupo ya no
        // junta su minimo (o pasan al de grupo si lo junta). Va ANTES de recalcular el total.
        if (repreciarPorCantidad != null) {
            repreciarPorCantidad.repreciar(pedidoId);
        }

        // El detalle que se quito/redujo ya no debe seguir contando en el total del pedido --
        // sin este recalculo, totalPedido se quedaba con el valor de antes de la edicion.
        double nuevoTotal = pedido.getDetalles().stream().mapToDouble(DetallePedido::getSubTotal).sum();
        pedido.setTotalPedido(nuevoTotal);
        iPedidoRepository.save(pedido);

        // La cuenta es solo de este pedido: si lo abonado ya cubre el total nuevo queda PAGADO, y lo
        // que sobre es saldo a favor de su cliente (no se pasa a otros pedidos del grupo).
        iAbonoService.ajustarTrasEditarArticulos(pedidoId,
                AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId).orElse(null));

        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
    }

    @Override
    public PedidoDetalleResponse getDetallePedido(int id) {
        Pedido pedido = iPedidoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + id));

        // El detalle de un pedido solo lo puede ver su dueno o ADMIN -- mismo patron que
        // editarDatosEntrega() (encontrado junto con la misma IDOR en obtenerPedido/obtenerPedidoPorId).
        if (!AuthenticationUtils.isAdminContext()) {
            Cliente clienteActual = AuthenticationUtils.currentUsuario().getCliente();
            if (clienteActual == null || pedido.getCliente() == null
                    || !pedido.getCliente().getId().equals(clienteActual.getId())) {
                throw new RuntimeException("No puedes ver el detalle de un pedido que no es tuyo");
            }
        }

        double totalPagado = pedido.getTotalPagado() != null ? pedido.getTotalPagado() : 0.0;
        double totalPedido = pedido.getTotalPedido() != null ? pedido.getTotalPedido() : 0.0;

        PedidoDetalleResponse resp = new PedidoDetalleResponse();
        resp.setPedidoId(pedido.getId());
        resp.setTipoPedido(pedido.getTipoPedido());
        resp.setEstadoPedido(pedido.getEstadoPedido());
        resp.setTotalPedido(totalPedido);
        resp.setTotalPagado(totalPagado);
        resp.setSaldoPendiente(Math.max(0.0, totalPedido - totalPagado));
        // El front avisa antes de pasar a Ir pagando: «con Ir pagando no entra el descuento de campaña».
        if (preciosDeCampana != null && preciosDeCampana.tiene(pedido.getId())) {
            resp.setTieneJuguetesConPrecioDeCampana(true);
        }
        // Solo el administrador ve si el pedido tiene un codigo de campana (para el boton de reenviarlo); el cliente no.
        if (campanas != null && AuthenticationUtils.isAdminContext() && campanas.pedidoTieneCodigo(pedido.getId())) {
            resp.setTieneCodigoDeCampana(true);
        }
        if (AuthenticationUtils.isAdminContext() && !"cancelado".equalsIgnoreCase(pedido.getEstadoPedido()) && PedidoDatosClienteService.sinDatosDelCliente(pedido)) {
            resp.setSinDatosDelCliente(true);
        }
        if (AuthenticationUtils.isAdminContext()) {
            resp.setTieneDatosDeCliente(PedidoDatosClienteService.tieneDatosDeCliente(pedido));
            resp.setClienteTitular(com.ventas.key.mis.productos.Utils.CompradorDelPedido.nombreDelTitular(pedido));
            resp.setPuedeEditarCliente(PedidoDatosClienteService.puedeEditarCliente(pedido));
        }
        if (AuthenticationUtils.isAdminContext() && PedidoDatosClienteService.puedeEditarCliente(pedido)) {
            var csr = pedido.getClienteSinRegistro();
            var datos = new PedidoDetalleResponse.DatosClienteEditable();
            datos.setId(csr.getId());
            datos.setNombre(csr.getNombrePersona());
            datos.setSegundoNombre(csr.getSegundoNombre());
            datos.setApellido(csr.getApeidoPaterno());
            datos.setApellidoMaterno(csr.getApeidoMaterno());
            datos.setFechaNacimiento(csr.getFechaNacimiento() == null ? null : csr.getFechaNacimiento().toString());
            datos.setSexo(csr.getSexo());
            datos.setCorreo(csr.getCorreoElectronico());
            datos.setTelefono(csr.getNumeroTelefonico());
            resp.setClienteSinRegistro(datos);
        }
        resp.setEntregado(pedido.isEntregado());
        resp.setFechaPedido(pedido.getFechaPedido());
        resp.setFechaHoraRegistro(pedido.getFechaHoraRegistro() != null
                ? pedido.getFechaHoraRegistro()
                : (pedido.getFechaPedido() != null ? pedido.getFechaPedido().atStartOfDay() : null));
        resp.setFechaRecogida(pedido.getFechaRecogida());
        resp.setHoraRecogida(pedido.getHoraRecogida());
        resp.setPuntoEncuentro(pedido.getPuntoEncuentro());
        resp.setLatitudEncuentro(pedido.getLatitudEncuentro());
        resp.setLongitudEncuentro(pedido.getLongitudEncuentro());
        resp.setObservaciones(pedido.getObservaciones());
        resp.setMotivoCancelacion(pedido.getMotivoCancelacion());
        resp.setFechaCancelacion(pedido.getFechaCancelacion());
        resp.setNombreReceptor(pedido.getNombreReceptor());
        resp.setDatosVisibles(pedido.getDatosVisibles());
        resp.setDireccionEntrega(pedido.getDireccionEntrega());
        resp.setLatitud(pedido.getLatitud());
        resp.setLongitud(pedido.getLongitud());
        resp.setReferencias(pedido.getReferencias());
        resp.setUrlFacebook(pedido.getUrlFacebook());
        if (pedido.getLugarEntrega() != null) {
            resp.setLugarEntregaId(pedido.getLugarEntrega().getId());
            resp.setLugarEntregaNombre(pedido.getLugarEntrega().getNombre());
        }
        resp.setRecogeEnLocal(pedido.getLugarEntrega() == null
                || Boolean.TRUE.equals(pedido.getLugarEntrega().getEsRecogerEnTienda()));

        // El nombre de la venta primero (cliente sin registro, luego el que se escribió como receptor) y
        // la cuenta de quien la hizo solo si no hay: el mismo orden que la card de Mis pedidos (2026-10-13:
        // estaba al revés y el detalle enseñaba al admin). Ver CompradorDelPedido.
        if (pedido.getClienteSinRegistro() != null || pedido.getCliente() != null) {
            resp.setClienteNombre(CompradorDelPedido.nombre(pedido));
            resp.setClienteTelefono(CompradorDelPedido.telefono(pedido));
            resp.setClienteCorreo(CompradorDelPedido.correo(pedido));
        }

        // metodoPago/montoDado solo existen para ventas NORMAL al contado (vienen de la Venta
        // ligada al pedido); en créditos (APARTADO/FIADO) cada abono tiene los suyos, ver abonos[].
        iVentaRepository.findByPedidoId(pedido.getId()).ifPresent(venta -> {
            if (venta.getPagosYMeses() != null && venta.getPagosYMeses().getTipoPago() != null) {
                resp.setMetodoPago(venta.getPagosYMeses().getTipoPago().getFormaPago());
            }
            resp.setMontoDado(venta.getMontoDado());
        });

        resp.setAbonos(iAbonoRepository.findByPedidoIdOrderByFechaPagoAsc(pedido.getId()).stream()
                .map(a -> new AbonoDetalleItem(
                        a.getId(), a.getMonto(), a.getFechaPago(), a.getMetodoPago(), a.getNota(), a.getMontoDado(),
                        a.getPagoRef()))
                .toList());

        // esRamoFlores / esLineaInterna: para que el front pueda distinguir el pedido de flores y
        // esconder/agrupar la linea del papel sin depender del nombre del producto (fragil).
        var ramosDelPedido = iRamoPedidoDetalleRepository.findByPedidoId(pedido.getId());
        boolean esRamoFlores = !ramosDelPedido.isEmpty();
        resp.setEsRamoFlores(esRamoFlores);
        // fechaHoraEntregaRamo: antes se guardaba (ver RamoPedidoDetalle.fechaHoraEntrega) pero
        // nunca se le mostraba al cliente en su propio pedido -- pedido explicito del usuario
        // 2026-09-08 ("en pedidos se tiene que ver lo mismo cuando lo van a recibir").
        if (esRamoFlores) {
            resp.setFechaHoraEntregaRamo(ramosDelPedido.get(0).getFechaHoraEntrega());
        }
        Integer varianteIdPapel = esRamoFlores
                ? iAccesorioRamoRepository.findFirstByEsPapelTrueAndActivoTrue()
                        .map(a -> a.getVariante() != null ? a.getVariante().getId() : null)
                        .orElse(null)
                : null;

        // Una sola consulta para las fotos de todas las lineas, en vez de una por renglon: un
        // pedido de diez articulos haria diez viajes a la base solo para las miniaturas.
        Map<Integer, Long> imagenPorVariante = resolverImagenesDe(pedido);

        // Lineas cobradas con precio de campana y el precio que tenian antes (vacio si no hay campanas o falta la tabla).
        Map<Integer, java.math.BigDecimal> preciosDeCampanaPorLinea = preciosBaseDeLinea == null || pedido.getDetalles() == null
                ? Map.of()
                : preciosBaseDeLinea.leer(pedido.getDetalles().stream().map(DetallePedido::getId).toList(),
                        com.ventas.key.hexagonal.preciocantidad.dominio.modelo.OrigenDePrecio.CAMPANA);

        List<DetalleItemResponse> detalles = pedido.getDetalles().stream().map(dp -> {
            DetalleItemResponse item = new DetalleItemResponse();
            item.setId(dp.getId());
            item.setCantidad(dp.getCantidad());
            item.setPrecioUnitario(dp.getPrecioUnitario());
            item.setSubTotal(dp.getSubTotal());
            if (dp.getProducto() != null) {
                item.setProductoId(dp.getProducto().getId());
                item.setProductoNombre(dp.getProducto().getNombre());
                if (dp.getProducto().getCodigoBarras() != null) {
                    item.setCodigoBarras(dp.getProducto().getCodigoBarras().getCodigoBarras());
                }
            }
            if (dp.getVariante() != null) {
                item.setVarianteId(dp.getVariante().getId());
                item.setTalla(dp.getVariante().getTalla());
                item.setColor(dp.getVariante().getColor());
                item.setDescripcion(dp.getVariante().getDescripcion());
                item.setEsLineaInterna(varianteIdPapel != null && varianteIdPapel.equals(dp.getVariante().getId()));

                Long imagenId = imagenPorVariante.get(dp.getVariante().getId());
                if (imagenId != null) {
                    item.setImagenId(imagenId);
                    item.setUrlImagen(endpointImagenes + "v1/imagenes/thumbnail/" + imagenId);
                }
            }
            if (dp.getPromocion() != null) {
                item.setPromocionId(dp.getPromocion().getId());
                item.setPromocionDescripcion(dp.getPromocion().getDescripcion());
            }
            java.math.BigDecimal precioAntes = preciosDeCampanaPorLinea.get(dp.getId());
            if (precioAntes != null) {
                item.setPrecioNormal(precioAntes.doubleValue());
                item.setConPrecioDeCampana(true);
            }
            return item;
        }).toList();

        resp.setDetalles(detalles);
        return resp;
    }

    /**
     * Foto de cada variante del pedido, en una sola consulta.
     *
     * <p>Se queda con la primera que devuelve la consulta, que ya viene ordenada con la principal
     * adelante. Las variantes sin foto simplemente no entran al mapa.
     *
     * <p>Best effort: si el listado de imagenes falla, el pedido se muestra igual sin fotos. Un
     * cliente que no puede ver su pedido porque el micro de imagenes esta caido seria peor que
     * uno que lo ve sin miniaturas.
     */
    private Map<Integer, Long> resolverImagenesDe(Pedido pedido) {
        List<Integer> varianteIds = pedido.getDetalles().stream()
                .map(dp -> dp.getVariante() != null ? dp.getVariante().getId() : null)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (varianteIds.isEmpty()) return Map.of();

        try {
            Map<Integer, Long> porVariante = new LinkedHashMap<>();
            for (Object[] fila : iVarianteImagenRepository.findVarianteIdConImagenIdIn(varianteIds)) {
                porVariante.putIfAbsent((Integer) fila[0], (Long) fila[1]);
            }
            return porVariante;
        } catch (RuntimeException e) {
            log.warn("No se pudieron resolver las imagenes del pedido {}: {}", pedido.getId(), e.getMessage());
            return Map.of();
        }
    }

    private static final Set<String> TIPOS_CREDITO_PEDIDO = Set.of("APARTADO", "FIADO");

    /**
     * Cambia la forma de cobro de un pedido ya creado, cobrando lo que falte en el mismo paso.
     *
     * <p>Caso que lo origina (2026-09-22): se aparto un pedido, al ir a entregarlo el cliente
     * decidio pagarlo completo, y no habia forma de cambiarlo -- quedo registrado como apartado
     * porque la unica alternativa era cancelar y rehacer el pedido entero, devolviendo y
     * volviendo a descontar todo el stock.
     *
     * <p><b>Al pasar a contado, el cobro se hace ANTES de cambiar el tipo</b>: registrarAbono() exige
     * que el pedido sea de credito, asi que si primero se pasara a NORMAL el abono quedaria
     * rechazado. Al pasar a Apartado / Ir pagando es al reves: primero el tipo (ver abajo).
     *
     * <p>Se delega en registrarAbono() en vez de escribir el cobro aca: ahi ya viven la
     * validacion del monto contra el saldo, el paso a PAGADO, la creacion de la venta al
     * liquidar y el aviso al cliente. Duplicarlo seria tener dos caminos que cobran distinto.
     */
    @Transactional
    public PedidoDetalleResponse cambiarTipoPedido(int pedidoId, CambiarTipoPedidoRequest request) {
        return cambiarTipo(pedidoId, request, false);
    }

    @Override
    @Transactional
    public void cambiarTipoDentroDeGrupo(int pedidoId, String tipoNuevo, String nota) {
        CambiarTipoPedidoRequest request = new CambiarTipoPedidoRequest();
        request.setTipoPedido(tipoNuevo);
        request.setNota(nota);
        cambiarTipo(pedidoId, request, true);
    }

    /** @param delGrupo el cambio lo pide el grupo completo (R20), que ya valido que se puede */
    private PedidoDetalleResponse cambiarTipo(int pedidoId, CambiarTipoPedidoRequest request, boolean delGrupo) {
        // Con bloqueo: el cambio puede traer un cobro, y dos cobros a la vez no pueden pisarse.
        Pedido pedido = iPedidoRepository.findByIdWithLock(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + pedidoId));
        exigirSinCobroConTarjeta(pedidoId, "cambiar su forma de cobro");

        String tipoNuevo = request.getTipoPedido() != null ? request.getTipoPedido().toUpperCase() : null;
        if (tipoNuevo == null || !Set.of("NORMAL", "APARTADO", "FIADO").contains(tipoNuevo)) {
            throw new RuntimeException("Tipo de pedido invalido: " + request.getTipoPedido()
                    + ". Los validos son NORMAL, APARTADO y FIADO");
        }
        boolean contadoYaEntregado = "Entregado".equals(pedido.getEstadoPedido());
        if (contadoYaEntregado && (TIPOS_CREDITO_PEDIDO.contains(pedido.getTipoPedido())
                || !TIPOS_CREDITO_PEDIDO.contains(tipoNuevo))) {
            throw new RuntimeException("El pedido " + pedidoId + " ya se entrego y se cobro de contado: "
                    + "solo se puede pasar a Apartado o Ir pagando");
        }
        if ("cancelado".equals(pedido.getEstadoPedido())) {
            throw new RuntimeException("El pedido " + pedidoId + " esta cancelado");
        }
        if (tipoNuevo.equals(pedido.getTipoPedido())) {
            throw new RuntimeException("El pedido " + pedidoId + " ya es de tipo " + tipoNuevo);
        }
        // Un grupo exige que todos sus pedidos tengan la misma forma de cobro (grupopedido R3, R9):
        // uno solo no se cambia; se cambia el grupo completo (R20, PUT /v1/grupos-pedido/{id}/tipo).
        if (!delGrupo && iGrupoPedidoMiembroRepository.estaEnGrupoActivo(pedidoId)) {
            throw new ExceptionOperacionNoPermitida("El pedido " + pedidoId + " esta unido con otros pedidos: "
                    + "su forma de cobro se cambia para todo el grupo");
        }

        // Un contado que viene de Ir pagando o Apartado conserva sus abonos: ese dinero si entro, dia por dia.
        boolean contadoPagadoConAbonos = contadoYaEntregado
                && !iAbonoRepository.findByPedidoIdOrderByFechaPagoAsc(pedidoId).isEmpty();
        // Un Apartado es sin dinero: si el cliente ya dio algo, o da algo ahora, es Ir pagando.
        if ("APARTADO".equals(tipoNuevo)) {
            boolean sinDineroAnotado = (contadoYaEntregado && !contadoPagadoConAbonos) || pedido.getTotalPagado() == null;
            double yaPagado = sinDineroAnotado ? 0.0 : pedido.getTotalPagado();
            if (request.traeCobro() || yaPagado > 0.01) {
                throw new RuntimeException("Un Apartado es sin dinero: si el cliente ya dio algo, "
                        + "el pedido es Ir pagando");
            }
        }

        String tipoOriginal = pedido.getTipoPedido();
        // El pedido que el cliente hizo desde su cuenta: contado que nadie ha cobrado. Si el
        // cliente pide pasarlo a Ir pagando y deja un adelanto, ese adelanto si se cobra.
        boolean enLineaSinCobrar = "NORMAL".equals(tipoOriginal) && "Pendiente".equalsIgnoreCase(pedido.getEstadoPedido());
        if (contadoPagadoConAbonos) {
            regresarContadoASusAbonos(pedido, tipoNuevo, request.getNota());
        } else if (contadoYaEntregado) {
            reabrirContadoComoCredito(pedido, tipoNuevo, request.getNota());
        }

        if (request.traeCobro() && !contadoYaEntregado && !enLineaSinCobrar && !TIPOS_CREDITO_PEDIDO.contains(tipoOriginal)) {
            throw new RuntimeException("El pedido " + pedidoId + " es de tipo " + tipoOriginal
                    + " y no tiene saldo que cobrar");
        }

        // Con Ir pagando no entra el descuento de campana: los juguetes con precio de campana regresan a su precio de antes (y el total sube).
        // Apartado y Contado lo conservan. Va antes de cobrar para que el saldo ya sea el correcto.
        // Al reves (Ir pagando -> Apartado) NO se vuelve a aplicar el precio de campana: Ir pagando siempre se cobra normal (regla del dueno 2026-11-10).
        boolean preciosRestaurados = "FIADO".equals(tipoNuevo) && preciosDeCampana != null && preciosDeCampana.restaurar(pedidoId);
        if (preciosRestaurados) {
            // Las lineas que regresaron a su precio normal vuelven a entrar al precio por cantidad (grupos de precio): si el pedido junta el minimo
            // de su grupo, pasan a su precio de grupo. Solo recalcula el grupo; el precio de campana no se vuelve a aplicar (sus marcas ya se borraron).
            if (repreciarPorCantidad != null) {
                repreciarPorCantidad.repreciar(pedidoId);
                pedido.setTotalPedido(pedido.getDetalles().stream()
                        .mapToDouble(d -> d.getSubTotal() == null ? 0.0 : d.getSubTotal()).sum());
            }
            String registro = String.format("[%s] Con Ir pagando no entra el descuento de campaña: los juguetes regresaron a su precio normal.", LocalDate.now());
            String previas = pedido.getObservaciones();
            pedido.setObservaciones(previas == null || previas.isBlank() ? registro : previas + "\n" + registro);
            iPedidoRepository.save(pedido);
        }

        // Si pasa a Apartado o Ir pagando, el tipo cambia ANTES de cobrar: un Apartado solo acepta
        // el pago completo, y el adelanto que se da al pasarlo a Ir pagando ya es de Ir pagando.
        if (TIPOS_CREDITO_PEDIDO.contains(tipoNuevo) && !tipoNuevo.equals(pedido.getTipoPedido())) {
            // El pedido que el cliente hizo desde su cuenta nace 'Pendiente' (no es copia del tipo).
            // Antes el estado se quedaba 'Pendiente' al pasarlo a Apartado: Entregas por zona lo
            // seguia viendo como pedido en linea y el cancelador automatico (que busca 'Pendiente')
            // lo cancelaba aunque el cliente hubiera pedido que se lo apartaran (2026-10-07).
            if ((tipoOriginal != null && tipoOriginal.equals(pedido.getEstadoPedido()))
                    || enLineaSinCobrar) {
                pedido.setEstadoPedido(tipoNuevo);
            }
            pedido.setTipoPedido(tipoNuevo);
            iPedidoRepository.save(pedido);
        }

        // El total cambio (precio normal y quiza precio de grupo): lo abonado se vuelve a cuadrar contra el total nuevo (un Apartado que ya estaba
        // PAGADO deja de estarlo si ahora falta dinero), igual que al editar los articulos del pedido.
        if (preciosRestaurados) {
            iAbonoService.ajustarTrasEditarArticulos(pedidoId,
                    AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId).orElse(null));
        }

        double totalPagado = pedido.getTotalPagado() != null ? pedido.getTotalPagado() : 0.0;
        double saldoPendiente = pedido.getTotalPedido() - totalPagado;

        // Pasar a contado significa que se termino de pagar: o ya estaba liquidado, o el cobro
        // que viene en este request lo liquida. Sin esta validacion quedarian pedidos NORMAL con
        // saldo pendiente, que es justamente lo que NORMAL dice que no existe.
        if ("NORMAL".equals(tipoNuevo)) {
            double cobroAhora = request.traeCobro() ? request.getMonto() : 0.0;
            if (saldoPendiente - cobroAhora > 0.005) {
                throw new RuntimeException(String.format(
                        "Para pasar el pedido a contado hay que cobrar el saldo completo. Falta $%.2f y en este cambio se cobran $%.2f",
                        saldoPendiente, cobroAhora));
            }
        }

        if (request.traeCobro()) {
            AbonoRequest abono = new AbonoRequest();
            abono.setMonto(request.getMonto());
            abono.setMetodoPago(request.getMetodoPago());
            abono.setMontoDado(request.getMontoDado());
            // Si el abono liquida, registrarAbono crea la Venta y exige el usuario.
            abono.setUsuarioId(request.getUsuarioId() != null ? request.getUsuarioId()
                    : AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId).orElse(null));
            abono.setNota(notaDelCambio(tipoOriginal, tipoNuevo, request.getNota()));
            iAbonoService.registrarAbono(pedidoId, abono);

            // registrarAbono ya guardo el pedido (total pagado, estado, fecha de recogida): hay
            // que releerlo para no pisar esos cambios con la copia vieja que quedo en memoria.
            pedido = iPedidoRepository.findById(pedidoId).orElseThrow();
        }

        if ("NORMAL".equals(tipoNuevo)) {
            pedido = dejarCobradoDeContado(pedido, request.getUsuarioId());
        }

        // Mientras el pedido sigue abierto, estadoPedido es copia del tipo (así se crea en
        // VentaServiceImpl). Si no se mueve junto, el grupo de pedidos muestra el tipo viejo.
        if (tipoOriginal != null && tipoOriginal.equals(pedido.getEstadoPedido())) {
            pedido.setEstadoPedido(tipoNuevo);
        }
        pedido.setTipoPedido(tipoNuevo);
        iPedidoRepository.save(pedido);
        log.info("Pedido {} cambio de {} a {} — cobro en el cambio: {}",
                pedidoId, tipoOriginal, tipoNuevo, request.traeCobro() ? request.getMonto() : 0.0);

        cacheService.evictAll();
        return getDetallePedido(pedidoId);
    }

    /**
     * Un credito ya pagado que pasa a contado queda como cualquier contado cobrado: estado «Entregado» (es el pago; si ya se lo llevo va
     * aparte, en {@code entregado}). Antes se quedaba «PAGADO»: se podia cobrar otra vez y al cancelarlo no salia el dinero del cliente.
     */
    private Pedido dejarCobradoDeContado(Pedido pedido, Integer usuarioDeLaPeticion) {
        if (!"PAGADO".equals(pedido.getEstadoPedido())) {
            // Los abonos ya cubren el total pero el pedido seguia abierto (centavos): se liquida y se crea su venta.
            iAbonoService.ajustarEstadoALosAbonos(pedido.getId(),
                    AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId).orElse(usuarioDeLaPeticion));
        }
        Pedido liquidado = iPedidoRepository.findById(pedido.getId()).orElseThrow();
        if (!"PAGADO".equals(liquidado.getEstadoPedido())) {
            throw new RuntimeException("El pedido " + pedido.getId() + " todavía no queda pagado: revisa sus pagos registrados antes de "
                    + "pasarlo a contado");
        }
        liquidado.setEstadoPedido("Entregado");
        return liquidado;
    }

    /**
     * Un pedido de contado que se cobro completo (y ya tiene su Venta) pasa a credito porque en
     * realidad el cliente no pago todo: p. ej. una promocion que se registro como efectivo.
     *
     * <p>La Venta se BORRA, no se marca: cuando los abonos liquiden el pedido,
     * registrarAbono() crea la Venta real. Si la vieja siguiera ahi, el ingreso y "mas vendidos"
     * (que suma detalle_venta_variantes sin mirar el estado de la venta) contarian doble.
     * El stock no se toca: ya salio.
     */
    private void reabrirContadoComoCredito(Pedido pedido, String tipoNuevo, String notaDelUsuario) {
        // Lo pagado regresa a cero: si una parte se pago con saldo a favor, o ya se regreso dinero, esa cuenta se perderia.
        String dineroYaMovido = dineroYaMovidoDelPedido(pedido.getId());
        if (dineroYaMovido != null) {
            throw new ExceptionOperacionNoPermitida("El pedido " + pedido.getId() + " ya tiene " + dineroYaMovido
                    + ", así que no se puede pasar a Apartado o Ir pagando. Cancélalo (ahí se elige qué pasa con el dinero) y hazlo de nuevo");
        }
        borrarLaVentaDelPedido(pedido.getId(), "al pasar a " + tipoNuevo);

        pedido.setTipoPedido(tipoNuevo);
        pedido.setEstadoPedido(tipoNuevo);
        pedido.setTotalPagado(0.0);
        if ("APARTADO".equals(tipoNuevo)) {
            pedido.marcarEntregado(false);   // un Apartado se entrega hasta que se paga (E8)
        }

        String registro = String.format("[%s] Se cobro como contado y se paso a %s%s",
                LocalDate.now(), "FIADO".equals(tipoNuevo) ? "Ir pagando" : "Apartado",
                notaDelUsuario == null || notaDelUsuario.isBlank() ? "" : ": " + notaDelUsuario);
        String previas = pedido.getObservaciones();
        pedido.setObservaciones(previas == null || previas.isBlank() ? registro : previas + "\n" + registro);

        iPedidoRepository.saveAndFlush(pedido);
    }

    /**
     * Un contado que se pago con abonos (venia de Ir pagando o Apartado) regresa a credito con esos mismos abonos: sigue pagado y con su
     * venta. Si un pago se registro mal, se anula en «Pagos registrados», y ahi el pedido vuelve a deber.
     */
    private void regresarContadoASusAbonos(Pedido pedido, String tipoNuevo, String notaDelUsuario) {
        pedido.setTipoPedido(tipoNuevo);
        pedido.setEstadoPedido("PAGADO");
        String registro = String.format("[%s] Paso de contado a %s con sus pagos registrados%s",
                LocalDate.now(), "FIADO".equals(tipoNuevo) ? "Ir pagando" : "Apartado",
                notaDelUsuario == null || notaDelUsuario.isBlank() ? "" : ": " + notaDelUsuario);
        String previas = pedido.getObservaciones();
        pedido.setObservaciones(previas == null || previas.isBlank() ? registro : previas + "\n" + registro);
        iPedidoRepository.saveAndFlush(pedido);
    }

    /** Largo maximo del motivo, igual que al anular un pago. */
    private static final int LARGO_MAXIMO_MOTIVO = 200;

    /**
     * Un pedido de contado se marco cobrado por error (2026-12-22, pedido del dueño): regresa a «Falta pagar» y «Falta entregar» y queda
     * igual que un pedido de contado que nadie ha cobrado (Pendiente), con las mismas opciones: cambiar articulos, bajar el precio,
     * cobrarlo con 💵 Cobrar o pasarlo a Apartado / Ir pagando.
     *
     * <p>La Venta se BORRA, como en {@link #reabrirContadoComoCredito}: el dinero nunca entro, y al cobrarlo de nuevo se crea la venta
     * real. El stock no se toca: las piezas siguen apartadas en el pedido.
     *
     * <p>No se deja si ya se movio dinero ligado al pedido (dinero regresado, saldo a favor, piezas devueltas): esas cuentas quedarian
     * colgando de una venta que ya no existe. Tampoco con cobro de tarjeta ni dentro de un grupo de pedidos.
     */
    @Override
    @Transactional
    public PedidoDetalleResponse regresarContadoAFaltaPagar(int pedidoId, String motivo) {
        if (!AuthenticationUtils.isAdminContext()) {
            throw new ExceptionOperacionNoPermitida("Solo el administrador puede regresar un pedido a «Falta pagar»");
        }
        String motivoLimpio = motivo == null ? "" : motivo.trim();
        if (motivoLimpio.isEmpty()) {
            throw new RuntimeException("Escribe por qué se regresa a «Falta pagar»: sin el motivo no se puede");
        }
        if (motivoLimpio.length() > LARGO_MAXIMO_MOTIVO) {
            throw new RuntimeException("El motivo es muy largo: máximo " + LARGO_MAXIMO_MOTIVO + " letras");
        }
        Pedido pedido = iPedidoRepository.findByIdWithLock(pedidoId)
                .orElseThrow(() -> new ExceptionDataNotFound("Pedido no encontrado: " + pedidoId));
        boolean esContado = pedido.getTipoPedido() == null || "NORMAL".equals(pedido.getTipoPedido());
        if (!esContado || !"Entregado".equals(pedido.getEstadoPedido())) {
            throw new ExceptionOperacionNoPermitida("El pedido " + pedidoId + " no está cobrado de contado: solo un pedido de contado ya "
                    + "pagado se regresa así. En Apartado o Ir pagando se anula el pago");
        }
        exigirSinCobroConTarjeta(pedidoId, "regresar a «Falta pagar»");
        if (iGrupoPedidoMiembroRepository.estaEnGrupoActivo(pedidoId)) {
            throw new ExceptionOperacionNoPermitida("El pedido " + pedidoId + " está unido con otros pedidos: sepáralo primero");
        }
        if (!iAbonoRepository.findByPedidoIdOrderByFechaPagoAsc(pedidoId).isEmpty()) {
            throw new ExceptionOperacionNoPermitida("El pedido " + pedidoId + " se pagó con abonos: para corregirlo pásalo a Ir pagando "
                    + "y anula el pago que no es");
        }
        String dineroYaMovido = dineroYaMovidoDelPedido(pedidoId);
        if (dineroYaMovido != null) {
            throw new ExceptionOperacionNoPermitida("El pedido " + pedidoId + " ya tiene " + dineroYaMovido
                    + ", así que no se puede regresar a «Falta pagar». Si no se cobró, cancélalo y hazlo de nuevo");
        }

        borrarLaVentaDelPedido(pedidoId, "al regresarlo a Falta pagar");
        pedido.setTipoPedido("NORMAL");
        pedido.setEstadoPedido("Pendiente");
        pedido.setTotalPagado(0.0);
        pedido.marcarEntregado(false);
        String registro = String.format("[%s] Se regresó a Falta pagar y Falta entregar: %s", LocalDate.now(), motivoLimpio);
        String previas = pedido.getObservaciones();
        pedido.setObservaciones(previas == null || previas.isBlank() ? registro : previas + "\n" + registro);
        iPedidoRepository.saveAndFlush(pedido);
        log.info("Pedido {} regresado de contado cobrado a Falta pagar", pedidoId);

        cacheService.evictAll();
        return getDetallePedido(pedidoId);
    }

    /** Borra la venta del pedido, y tambien las repetidas si es de los que se cobraron dos veces: ninguna debe seguir contando. */
    private void borrarLaVentaDelPedido(int pedidoId, String cuando) {
        List<Venta> repetidas = iVentaRepository.ventasRepetidasDelPedido(pedidoId);
        iVentaRepository.findByPedidoId(pedidoId).ifPresent(venta -> borrarVenta(pedidoId, venta, cuando));
        repetidas.forEach(venta -> borrarVenta(pedidoId, venta, cuando));
    }

    private void borrarVenta(int pedidoId, Venta venta, String cuando) {
        log.info("Pedido {}: se borra la venta de contado {} (total {}) {}", pedidoId, venta.getId(), venta.getTotalVenta(), cuando);
        iVentaRepository.delete(venta);
    }

    private void marcarDevuelta(Venta venta) {
        venta.setEstadoVenta("Devuelta");
        iVentaRepository.save(venta);
    }

    /** Qué dinero ya se movió ligado al pedido, para decírselo a quien lo intenta; {@code null} si ninguno. */
    private String dineroYaMovidoDelPedido(int pedidoId) {
        if (contarFilasDelPedido("salida_dinero", pedidoId) > 0) {
            return "dinero regresado al cliente";
        }
        if (contarFilasDelPedido("saldo_a_favor_movimiento", pedidoId) > 0) {
            return "movimientos de saldo a favor";
        }
        if (contarFilasDelPedido("pieza_danada", pedidoId) > 0) {
            return "piezas devueltas dañadas";
        }
        return null;
    }

    /** Cuenta las filas de una tabla de dinero que apuntan al pedido. Si la tabla no existe (falta su migracion), cuenta 0. */
    private long contarFilasDelPedido(String tabla, int pedidoId) {
        if (jdbcTemplate == null) {
            return 0;
        }
        try {
            Long filas = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + tabla + " WHERE pedido_id = ?", Long.class, pedidoId);
            return filas == null ? 0 : filas;
        } catch (org.springframework.dao.DataAccessException tablaQueNoExiste) {
            log.warn("No se pudo revisar {} del pedido {}: {}", tabla, pedidoId, tablaQueNoExiste.getMessage());
            return 0;
        }
    }

    /**
     * La nota del abono deja escrito el cambio ademas de lo que haya puesto quien lo hizo.
     *
     * <p>Sin el prefijo automatico, un abono de un cambio de forma de cobro se ve igual que
     * cualquier otro en el historial, y dentro de un mes nadie sabe por que ese pedido paso de
     * apartado a contado.
     */
    private String notaDelCambio(String tipoAnterior, String tipoNuevo, String notaDelUsuario) {
        String cambio = String.format("Cambio de %s a %s", tipoAnterior, tipoNuevo);
        return (notaDelUsuario == null || notaDelUsuario.isBlank())
                ? cambio
                : cambio + ": " + notaDelUsuario;
    }

    // Edicion de solo los datos de entrega (quien recibe, direccion, fecha de entrega,
    // observaciones) -- no toca lineas ni stock, se puede llamar en cualquier momento despues
    // de creado el pedido (venta directa los manda opcionales; si quedan vacios, se completan
    // aqui despues).
    @Transactional
    @Override
    public PedidoDetalleResponse editarDatosEntrega(int id, EditarEntregaPedidoRequest requestG) {
        Pedido pedido = iPedidoRepository.findByIdWithLock(id)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado"));

        // El cliente solo puede editar la entrega de SU propio pedido; ADMIN puede cualquiera.
        // Mismo patron que ResenaServiceImpl (dueno vs ADMIN) -- ver SecurityConfig, esta ruta
        // ya no exige ROLE_ADMIN, asi que la validacion de propiedad vive aqui.
        if (!AuthenticationUtils.isAdminContext()) {
            Cliente clienteActual = AuthenticationUtils.currentUsuario().getCliente();
            if (clienteActual == null || pedido.getCliente() == null
                    || !pedido.getCliente().getId().equals(clienteActual.getId())) {
                throw new RuntimeException("No puedes editar la entrega de un pedido que no es tuyo");
            }
        }

        if ("cancelado".equals(pedido.getEstadoPedido())) {
            throw new RuntimeException("No se pueden editar los datos de entrega de un pedido cancelado");
        }

        // fechaEntrega/lugarEntregaId aqui no recalculan nada de flores (fechaLimitePago,
        // cargoUrgenteMonto, esUrgente) -- un pedido de ramo podia cotizarse sin urgencia, pagarse,
        // y despues moverse a una fecha urgente por este endpoint sin cobrar el cargo. Reportado
        // por el front 2026-08-17 (ya bloqueado en su UI); aqui se bloquea tambien del lado del
        // back para que no se pueda saltar llamando el endpoint directo. Usar
        // PUT /v1/flores/pedidos/{id}/editar-ramo para mover la fecha de un ramo, que si recotiza.
        boolean tocaFechaOLugar = requestG.getFechaEntrega() != null || requestG.getLugarEntregaId() != null;
        if (tocaFechaOLugar && !iRamoPedidoDetalleRepository.findByPedidoId(id).isEmpty()) {
            throw new RuntimeException("Este pedido es un ramo de flores -- la fecha de entrega y el lugar no se "
                    + "pueden cambiar desde aqui porque no recalculan el cargo de urgencia. Para mover la fecha usa "
                    + "PUT /v1/flores/pedidos/" + id + "/editar-ramo (el lugar todavia no se puede cambiar en un "
                    + "ramo por ningun endpoint).");
        }

        if (requestG.getNombreReceptor() != null) {
            if ("RECEPTOR".equals(pedido.getDatosVisibles()) && requestG.getNombreReceptor().isBlank()) {
                throw new RuntimeException("No se puede dejar vacío el nombre de quien recibe: es el dato que se muestra en este pedido. "
                        + "Primero elige mostrar los datos del cliente.");
            }
            pedido.setNombreReceptor(requestG.getNombreReceptor());
        }
        if (requestG.getDireccionEntrega() != null) {
            pedido.setDireccionEntrega(requestG.getDireccionEntrega());
        }
        if (requestG.getLatitud() != null) {
            pedido.setLatitud(requestG.getLatitud());
        }
        if (requestG.getLongitud() != null) {
            pedido.setLongitud(requestG.getLongitud());
        }
        if (requestG.getReferencias() != null) {
            pedido.setReferencias(requestG.getReferencias());
        }
        if (requestG.getLugarEntregaId() != null) {
            pedido.setLugarEntrega(resolveLugarEntrega(requestG.getLugarEntregaId()));
        }
        if (requestG.getUrlFacebook() != null) {
            pedido.setUrlFacebook(requestG.getUrlFacebook());
        }
        if (requestG.getFechaEntrega() != null) {
            pedido.setFechaRecogida(requestG.getFechaEntrega());
        }
        if (requestG.getObservaciones() != null) {
            pedido.setObservaciones(requestG.getObservaciones());
        }

        iPedidoRepository.save(pedido);
        cacheService.evictAll();
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_IMAGENES, RabbitMQConfig.ROUTING_KEY_CACHE_EVICT_ALL, "evict");
        } catch (Exception e) {
            log.warn("No se pudo avisar a Rabbit para invalidar cache (no bloquea la operacion): {}", e.getMessage());
        }
        return getDetallePedido(pedido.getId());
    }

    @Override
    public boolean notificarPedido(int id, NotificarPedidoRequest requestG) {
        if (iPedidoRepository.findById(id).isEmpty()) {
            throw new RuntimeException("Pedido no encontrado: " + id);
        }
        String asunto = "Comprobante de tu pedido #" + id + " — Novedades Jade";
        return emailService.enviarTicket(requestG.getCorreo(), asunto, requestG.getTicketHtml());
    }

    /**
     * Correo de seguimiento ante un cambio de estado del pedido (confirmado/entregado o
     * cancelado). NO transaccional -- respeta Cliente.recibirCorreos, a diferencia del ticket de
     * compra (notificarPedido) que el cliente dispara explícitamente con un checkbox propio.
     * Nunca debe tumbar la transacción que confirma/cancela el pedido si el envío falla.
     */
    private void notificarSeguimientoPedido(Pedido pedido) {
        try {
            Cliente cliente = pedido.getCliente();
            if (cliente == null || cliente.estaDadoDeBaja() || !Boolean.TRUE.equals(cliente.getRecibirCorreos())) return;
            String correo = cliente.getCorreoElectronico();
            if (correo == null || correo.isBlank()) return;
            emailService.enviarSeguimientoPedido(correo, cliente.getNombrePersona(), pedido.getId(), pedido.getEstadoPedido());
        } catch (Exception e) {
            log.warn("No se pudo notificar seguimiento del pedido id={}: {}", pedido.getId(), e.getMessage());
        }
    }

    private PageableDto<List<PedidoGenerico>> getListPageableDto(Page<String> jsonList) {
        PageableDto<List<PedidoGenerico>> pedidoPage = new PageableDto<>();
        pedidoPage.setTotalPaginas(jsonList.getTotalPages());
        List<PedidoGenerico> pedidos = new ArrayList<>();
        try {
            for (String json : jsonList) {
                PedidoGenerico pedido = objectMapper.readValue(json, PedidoGenerico.class);
                pedidos.add(pedido);
            }
            pedidoPage.setList(pedidos);
            return pedidoPage;
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error al convertir JSON a objeto", e);
        }
    }
}
