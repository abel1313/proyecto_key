package com.ventas.key.mis.productos.service;

import com.ventas.key.hexagonal.comisionterminal.dominio.modelo.ComisionDeTerminal;
import com.ventas.key.hexagonal.comisionterminal.infraestructura.salida.persistencia.ComisionDelCatalogoDePagos;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DestinoDelDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DineroDeCancelacion;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.AbonoConSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DuenoDelSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoACancelar;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.DineroDeMasCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.RegistrarDineroDeCancelacionCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.SaldoAFavorCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.infraestructura.salida.persistencia.PedidoACancelarDesdeEntidad;

import com.ventas.key.hexagonal.articulo.dominio.modelo.ArticuloAVender;
import com.ventas.key.hexagonal.grupopedido.dominio.puerto.entrada.TitularAlCancelarCasoUso;
import com.ventas.key.mis.productos.Utils.AuthenticationUtils;
import com.ventas.key.mis.productos.Utils.CacheNames;
import com.ventas.key.mis.productos.Utils.CompradorDelPedido;
import com.ventas.key.mis.productos.entity.*;
import com.ventas.key.mis.productos.exeption.ExceptionSinPermiso;
import com.ventas.key.mis.productos.entity.productoVariantes.Variantes;
import com.ventas.key.mis.productos.models.NotificacionRequest;
import com.ventas.key.mis.productos.models.abonos.*;
import com.ventas.key.mis.productos.repository.*;
import com.ventas.key.mis.productos.service.api.IAbonoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class AbonoServiceImpl implements IAbonoService {

    /** Guarda a qué tipo de precio se vendió cada línea (venta, rebaja, campaña...). Opcional: sin él la venta sale igual, sin tipo. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ClasificadorTipoPrecio clasificadorTipoPrecio;
    /** Liga cada línea al viaje de compra de donde salieron sus piezas (fletes, fase 2). Opcional y nunca tira la venta. */
    @org.springframework.beans.factory.annotation.Autowired(required = false) private AsignadorDeViajeEnVenta asignadorDeViaje;

    /** Para releer el pedido ya bloqueado. null fuera de Spring. */
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    /** Por campo (no por constructor) para no cambiar cómo se arma en las pruebas; puede ser null fuera de Spring. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CacheService cacheService;

    /** Qué pasa con el dinero al cancelar (R-D1). Por campo, igual que cacheService; null fuera de Spring = como antes. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private RegistrarDineroDeCancelacionCasoUso registrarDineroDeCancelacion;
    /** Saldo a favor del cliente: pagar un abono con él y la transferencia de un Apartado cancelado. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private SaldoAFavorCasoUso saldoAFavor;
    /** Dinero de más al editar un pedido ya pagado (R-E1). null fuera de Spring = lo pagado es la suma de los abonos, como antes. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private DineroDeMasCasoUso dineroDeMas;
    /** Copia el stock a «Arma tu ramo» cuando el artículo es un color de flor. Por campo, igual que los de arriba. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private StockDelColorDeFlor stockDelColorDeFlor;

    /** Medio centavo: los montos son Double y sumar abonos con centavos deja diferencias de millonésimas. */
    private static final double TOLERANCIA = 0.005;

    /** Forma de pago de un abono hecho con el saldo a favor (cabe en abono_pedido.metodo_pago, VARCHAR(15)). */
    static final String PAGO_CON_SALDO = "SALDO_A_FAVOR";

    private static final Set<String> TIPOS_CREDITO = Set.of("APARTADO", "FIADO");

    // IDs del catálogo pagos_y_meses — efectivo=1, transferencia=62, tarjeta débito=2
    private static final int PAGOS_EFECTIVO      = 1;
    private static final int PAGOS_TRANSFERENCIA = 62;
    private static final int PAGOS_TARJETA       = 2;

    private final IAbonoAnuladoRepository abonoAnuladoRepository;
    private final IAbonoRepository abonoRepository;
    private final IPedidoRepository pedidoRepository;
    private final IVentaRepository ventaRepository;
    private final IPagosYMesesRepository pagosYMesesRepository;
    private final IUsuarioRepository usuarioRepository;
    private final IVarianteRepository varianteRepository;
    private final IProductosRepository productosRepository;
    private final EmailService emailService;
    private final WhatsappService whatsappService;
    private final RestockNotificacionService restockNotificacionService;
    private final BloqueoStock bloqueoStock;
    // Hotfix 2026-12-17 (R21 de grupopedido): si el cancelado pagaba el grupo, pasa al pedido vivo mas viejo.
    private final TitularAlCancelarCasoUso titularAlCancelar;

    @Override
    @Transactional
    public AbonoResponse registrarAbono(int pedidoId, AbonoRequest request) {
        // Con bloqueo: dos cobros a la vez leían lo mismo pagado y el segundo pisaba al primero.
        Pedido pedido = pedidoRepository.findByIdWithLock(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + pedidoId));
        // El abono al grupo ya había leído el pedido antes de bloquearlo y el bloqueo no refresca lo leído:
        // sin releer, un abono confirmado mientras tanto se pisaba y el pedido pagado seguía debiendo.
        if (entityManager != null) {
            entityManager.refresh(pedido, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        }

        if (!TIPOS_CREDITO.contains(pedido.getTipoPedido())) {
            throw new RuntimeException("El pedido " + pedidoId + " es de tipo " + pedido.getTipoPedido() + " y no admite abonos");
        }
        if ("PAGADO".equals(pedido.getEstadoPedido())) {
            throw new RuntimeException("El pedido " + pedidoId + " ya está completamente pagado");
        }
        if ("cancelado".equals(pedido.getEstadoPedido())) {
            throw new RuntimeException("El pedido " + pedidoId + " está cancelado");
        }

        double totalPagado = pedido.getTotalPagado() != null ? pedido.getTotalPagado() : 0.0;
        double saldoPendiente = enCentavos(pedido.getTotalPedido() - totalPagado);
        if (request.getMonto() <= 0) {
            throw new RuntimeException("El monto del abono debe ser mayor a cero");
        }
        if (request.getMonto() > saldoPendiente + TOLERANCIA) {
            throw new RuntimeException(
                String.format("El monto $%.2f excede el saldo pendiente de $%.2f", request.getMonto(), saldoPendiente));
        }
        // Un Apartado es sin dinero: solo se acepta el pago completo. Un adelanto es Ir pagando.
        if ("APARTADO".equals(pedido.getTipoPedido()) && saldoPendiente - request.getMonto() > 0.01) {
            throw new RuntimeException(String.format(
                "Un Apartado se paga completo al recogerlo: debe $%.2f. Para dar un abono, cambia el pedido a Ir pagando",
                saldoPendiente));
        }

        String metodoPago = request.getMetodoPago() != null ? request.getMetodoPago() : "EFECTIVO";

        // DN-1: crédito solo acepta EFECTIVO o TRANSFERENCIA
        if ("TARJETA".equals(metodoPago)) {
            throw new RuntimeException("Los pedidos de crédito (APARTADO/FIADO) solo aceptan EFECTIVO o TRANSFERENCIA");
        }

        // Con el saldo a favor (R-D1, R8 de dinerodevuelto): todo o una parte sale del saldo del mismo cliente del pedido,
        // nunca de más de lo que tiene; el resto se cobra con la forma de pago elegida.
        AbonoConSaldo reparto = AbonoConSaldo.de(request.getMonto(), metodoPago, request.getMontoConSaldo());
        String formaDeCobro = reparto.hayQueCobrar() ? metodoPago : PAGO_CON_SALDO;
        double montoCobrado = reparto.aCobrar().doubleValue();

        // NF-3: validar monto_dado cuando se recibe efectivo (contra lo que se cobra, no contra lo que sale del saldo)
        if ("EFECTIVO".equals(formaDeCobro) && request.getMontoDado() != null
                && request.getMontoDado() < montoCobrado) {
            throw new RuntimeException(
                String.format("El monto entregado $%.2f es menor a lo que se cobra $%.2f",
                        request.getMontoDado(), montoCobrado));
        }
        if (reparto.usaSaldo()) {
            if (saldoAFavor == null) {
                throw new RuntimeException("El saldo a favor no está disponible");
            }
            saldoAFavor.pagarCon(PedidoACancelarDesdeEntidad.duenoDelSaldo(pedido), reparto.delSaldo(), pedidoId,
                    usuarioActualId());
        }

        // Un pago mixto son dos filas con la misma referencia: así «Anular» quita las dos y regresa lo del saldo.
        String referenciaDelPago = reparto.esMixto() && request.getPagoRef() == null
                ? java.util.UUID.randomUUID().toString() : request.getPagoRef();
        LocalDate fechaDelPago = request.getFechaPago() != null ? request.getFechaPago() : LocalDate.now();
        if (reparto.esMixto()) {
            guardarParteDelAbono(pedido, reparto.delSaldo().doubleValue(), PAGO_CON_SALDO, request.getNota(), null,
                    referenciaDelPago, fechaDelPago);
        }
        AbonoPedido abono = guardarParteDelAbono(pedido, reparto.hayQueCobrar() ? montoCobrado : reparto.total().doubleValue(), formaDeCobro,
                request.getNota(), "EFECTIVO".equals(formaDeCobro) ? request.getMontoDado() : null, referenciaDelPago, fechaDelPago);

        double nuevoTotalPagado = enCentavos(totalPagado + request.getMonto());
        pedido.setTotalPagado(nuevoTotalPagado);

        if (nuevoTotalPagado >= pedido.getTotalPedido() - TOLERANCIA) {
            pedido.setEstadoPedido("PAGADO");
            if ("APARTADO".equals(pedido.getTipoPedido())) {
                pedido.setFechaRecogida(LocalDate.now());
            }
            log.info("Pedido {} liquidado — tipo: {}, total: {}", pedidoId, pedido.getTipoPedido(), pedido.getTotalPedido());
            crearVentaDesdePedido(pedido, formaDeCobro, request.getUsuarioId());
        }

        pedidoRepository.save(pedido);

        double saldo = Math.max(0.0, pedido.getTotalPedido() - nuevoTotalPagado);
        AbonoResponse resp = toAbonoResponse(abono);
        if (reparto.usaSaldo()) {
            resp.setMonto(reparto.total().doubleValue());
            resp.setMontoConSaldo(reparto.delSaldo().doubleValue());
        }
        resp.setEstadoPedido(pedido.getEstadoPedido());
        resp.setSaldoRestante(saldo);

        if (request.getNotificacion() != null) {
            String correo  = correoCliente(pedido);
            String telefono = telefonoCliente(pedido);
            String asunto  = "PAGADO".equals(pedido.getEstadoPedido())
                    ? "✅ Apartado liquidado — Novedades Jade"
                    : "Comprobante de abono — Novedades Jade";
            enviarNotificaciones(request.getNotificacion(), pedido.getCliente(), correo, telefono, asunto, resp);
        }

        return resp;
    }

    @Override
    public List<AbonoResponse> obtenerAbonos(int pedidoId) {
        if (!pedidoRepository.existsById(pedidoId)) {
            throw new RuntimeException("Pedido no encontrado: " + pedidoId);
        }
        return abonoRepository.findByPedidoIdOrderByFechaPagoAsc(pedidoId)
                .stream().map(this::toAbonoResponse).toList();
    }

    @Override
    @Transactional
    public AnularAbonoResponse anularAbono(int abonoId, AnularAbonoRequest request) {
        String motivo = request == null || request.getMotivo() == null ? "" : request.getMotivo().trim();
        if (motivo.isEmpty()) {
            throw new RuntimeException("Escribe el motivo: sin él no se puede anular el pago");
        }
        if (motivo.length() > 200) {
            throw new RuntimeException("El motivo es de máximo 200 caracteres");
        }
        AbonoPedido abono = abonoRepository.findById(abonoId)
                .orElseThrow(() -> new RuntimeException("Pago no encontrado: " + abonoId + " (quizá ya se anuló)"));

        // Un pago al grupo se repartio en varias filas con el mismo pagoRef: se anula completo.
        List<AbonoPedido> partes = abono.getPagoRef() == null
                ? List.of(abono) : abonoRepository.findByPagoRef(abono.getPagoRef());

        // Bloqueo por pedido en orden de id (sin cruces si dos personas anulan a la vez).
        List<Integer> pedidoIds = partes.stream().map(a -> a.getPedido().getId()).distinct().sorted().toList();
        for (Integer pid : pedidoIds) {
            Pedido p = pedidoRepository.findByIdWithLock(pid)
                    .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + pid));
            if ("cancelado".equals(p.getEstadoPedido())) {
                throw new RuntimeException("El pedido " + pid + " está cancelado: sus pagos ya no se anulan "
                        + "(el dinero se devuelve con la cancelación)");
            }
            if (!TIPOS_CREDITO.contains(p.getTipoPedido())) {
                throw new RuntimeException("El pedido " + pid + " es de contado: para corregir su cobro "
                        + "cámbialo a Apartado o Ir pagando");
            }
        }

        for (Integer pid : pedidoIds) {
            revisarQueNoQuedePagadoNegativo(pid, partes);
        }

        Integer usuarioId = AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId).orElse(null);
        LocalDateTime ahora = LocalDateTime.now();
        double montoTotal = 0.0;
        for (AbonoPedido parte : partes) {
            AbonoPedidoAnulado a = new AbonoPedidoAnulado();
            a.setAbonoIdOriginal(parte.getId());
            a.setPedidoId(parte.getPedido().getId());
            a.setMonto(parte.getMonto());
            a.setFechaPago(parte.getFechaPago());
            a.setMetodoPago(parte.getMetodoPago());
            a.setNota(parte.getNota());
            a.setMontoDado(parte.getMontoDado());
            a.setPagoRef(parte.getPagoRef());
            a.setMotivoAnulacion(motivo);
            a.setFechaAnulacion(ahora);
            a.setAnuladoPorUsuario(usuarioId);
            abonoAnuladoRepository.save(a);
            if (PAGO_CON_SALDO.equals(parte.getMetodoPago()) && saldoAFavor != null) {
                DuenoDelSaldo duenoDelPago = PedidoACancelarDesdeEntidad.duenoDelSaldo(parte.getPedido());
                if (duenoDelPago != null) {
                    saldoAFavor.regresarPagoAnulado(duenoDelPago, BigDecimal.valueOf(parte.getMonto()), parte.getPedido().getId(), usuarioId);
                }
            }
            montoTotal += parte.getMonto();
            abonoRepository.delete(parte);
        }
        abonoRepository.flush();

        List<AnularAbonoResponse.PedidoTrasAnular> resumen = new ArrayList<>();
        for (Integer pid : pedidoIds) {
            ajustarEstadoALosAbonos(pid, usuarioId);   // recalcula lo pagado; si ya no cubre, vuelve a Falta pagar y borra la venta
            Pedido p = pedidoRepository.findById(pid).orElseThrow();
            // Un Apartado solo se entrega pagado: si dejo de estarlo, regresa a "Falta entregar".
            if ("APARTADO".equals(p.getTipoPedido()) && !"PAGADO".equals(p.getEstadoPedido()) && p.isEntregado()) {
                p.marcarEntregado(false);
            }
            double montoDelPedido = partes.stream().filter(x -> x.getPedido().getId().equals(pid))
                    .mapToDouble(AbonoPedido::getMonto).sum();
            String registro = String.format("[%s] Se anuló un pago de $%.2f. Motivo: %s", LocalDate.now(), montoDelPedido, motivo);
            String previas = p.getObservaciones();
            p.setObservaciones(previas == null || previas.isBlank() ? registro : previas + "\n" + registro);
            pedidoRepository.save(p);

            double pagado = p.getTotalPagado() != null ? p.getTotalPagado() : 0.0;
            double total = p.getTotalPedido() != null ? p.getTotalPedido() : 0.0;
            resumen.add(new AnularAbonoResponse.PedidoTrasAnular(pid, p.getTipoPedido(), p.getEstadoPedido(),
                    pagado, Math.max(0.0, total - pagado), p.isEntregado()));
        }

        log.info("Pago {} anulado ({} parte(s), ${}) por usuario {}: {}", abonoId, partes.size(), montoTotal, usuarioId, motivo);
        if (cacheService != null) cacheService.evictAll();
        String mensaje = String.format("Se anuló el pago de $%.2f.", montoTotal);
        return new AnularAbonoResponse(montoTotal, mensaje, resumen);
    }

    @Override
    public List<AbonoAnuladoResponse> obtenerAbonosAnulados(int pedidoId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + pedidoId));
        revisarQuePuedeVerLosPagosDelPedido(pedido);
        return abonoAnuladoRepository.findByPedidoIdOrderByFechaAnulacionDesc(pedidoId).stream().map(a -> {
            String quien = a.getAnuladoPorUsuario() == null ? null
                    : usuarioRepository.findById(a.getAnuladoPorUsuario()).map(Usuario::getUsername).orElse(null);
            return new AbonoAnuladoResponse(a.getId(), a.getPedidoId(), a.getMonto(), a.getFechaPago(),
                    a.getMetodoPago(), a.getNota(), a.getMotivoAnulacion(), a.getFechaAnulacion(), quien);
        }).toList();
    }

    /**
     * QA 2026-12-14 (Perfiles y menús, «cada quien ve solo lo suyo»): SecurityConfig deja entrar a
     * GET /v1/abonos/{pedidoId}/anulados con la pantalla de Mis pedidos, y con ella un cliente podía
     * pedir los pagos anulados del pedido de OTRO cliente cambiando el número en la dirección.
     * Pasan el administrador, quien tiene la acción «anular-abono» (puede anular pagos de cualquier
     * pedido, así que también verlos) y el dueño del pedido.
     */
    private void revisarQuePuedeVerLosPagosDelPedido(Pedido pedido) {
        if (AuthenticationUtils.tieneAccion("pedidos/mis-pedidos", "anular-abono")) {
            return;
        }
        Cliente clienteDeLaCuenta = AuthenticationUtils.currentUsuario().getCliente();
        boolean esSuPedido = clienteDeLaCuenta != null && pedido.getCliente() != null
                && pedido.getCliente().getId().equals(clienteDeLaCuenta.getId());
        if (!esSuPedido) {
            throw new ExceptionSinPermiso("No puedes ver los pagos de un pedido que no es tuyo");
        }
    }

    @Override
    public List<EstadoCuentaDto> reporteEstadoCuenta() {
        return abonoRepository.findPedidosConSaldo().stream().map(p -> {
            List<AbonoResponse> abonos = abonoRepository
                    .findByPedidoIdOrderByFechaPagoAsc(p.getId())
                    .stream().map(this::toAbonoResponse).toList();

            double totalPagado = p.getTotalPagado() != null ? p.getTotalPagado() : 0.0;
            double totalPedido = p.getTotalPedido() != null ? p.getTotalPedido() : 0.0;

            EstadoCuentaDto dto = new EstadoCuentaDto();
            dto.setPedidoId(p.getId());
            dto.setTipoPedido(p.getTipoPedido());
            dto.setEstadoPedido(p.getEstadoPedido());
            dto.setCliente(nombreCliente(p));
            dto.setTelefono(telefonoCliente(p));
            dto.setTotalPedido(totalPedido);
            dto.setTotalPagado(totalPagado);
            dto.setSaldo(totalPedido - totalPagado);
            dto.setFechaPedido(p.getFechaPedido());
            dto.setAbonos(abonos);
            dto.setEntregado(p.isEntregado());
            return dto;
        }).toList();
    }

    @Override
    public List<ReportePagadosDto> reportePagados() {
        return abonoRepository.findPedidosPagados().stream().map(p -> {
            List<AbonoResponse> abonos = abonoRepository
                    .findByPedidoIdOrderByFechaPagoAsc(p.getId())
                    .stream().map(this::toAbonoResponse).toList();

            LocalDate ultimoPago = abonos.stream()
                    .map(AbonoResponse::getFechaPago)
                    .filter(f -> f != null)
                    .max(Comparator.naturalOrder())
                    .orElse(null);

            ReportePagadosDto dto = new ReportePagadosDto();
            dto.setPedidoId(p.getId());
            dto.setTipoPedido(p.getTipoPedido());
            dto.setCliente(nombreCliente(p));
            dto.setTelefono(telefonoCliente(p));
            dto.setTotalPedido(p.getTotalPedido());
            dto.setFechaPedido(p.getFechaPedido());
            dto.setFechaUltimoPago(ultimoPago);
            dto.setAbonos(abonos);
            return dto;
        }).toList();
    }

    @Override
    public List<ReporteCanceladosDto> reporteCancelados() {
        return abonoRepository.findPedidosCancelados().stream().map(p -> {
            List<AbonoResponse> abonos = abonoRepository
                    .findByPedidoIdOrderByFechaPagoAsc(p.getId())
                    .stream().map(this::toAbonoResponse).toList();

            double totalPagado  = p.getTotalPagado()  != null ? p.getTotalPagado()  : 0.0;
            double totalPedido  = p.getTotalPedido()  != null ? p.getTotalPedido()  : 0.0;
            boolean esFiado     = "FIADO".equals(p.getTipoPedido());

            ReporteCanceladosDto dto = new ReporteCanceladosDto();
            dto.setPedidoId(p.getId());
            dto.setTipoPedido(p.getTipoPedido());
            dto.setCliente(nombreCliente(p));
            dto.setTelefono(telefonoCliente(p));
            dto.setTotalPedido(totalPedido);
            dto.setTotalPagado(totalPagado);
            dto.setSaldoAFavor(esFiado ? 0.0 : totalPagado);
            dto.setDeudaPendiente(esFiado ? totalPedido - totalPagado : 0.0);
            dto.setMotivo(p.getMotivoCancelacion());
            dto.setFechaPedido(p.getFechaPedido());
            dto.setFechaCancelacion(p.getFechaCancelacion());
            dto.setPuedeTransferir(!esFiado && totalPagado > 0);
            dto.setAbonos(abonos);
            return dto;
        }).toList();
    }

    /**
     * Devuelve stock al cancelar, asi que hay que invalidar el catalogo: sin esto el cliente
     * seguia viendo el stock viejo hasta 1-6 horas (segun el cache), que es lo que le tocaba de
     * TTL. PedidoServiceImpl y VentaServiceImpl ya lo hacian; abonos era el unico flujo de stock
     * que no invalidaba nada.
     */
    @Override
    @Transactional
    @CacheEvict(value = {CacheNames.PRODUCTOS, CacheNames.PRODUCTOS_BUSQUEDA, CacheNames.PRODUCTO_DETALLE,
            CacheNames.VARIANTES, CacheNames.VARIANTES_NOMBRE, CacheNames.VARIANTES_CODIGO_BARRAS},
            allEntries = true)
    public CancelarAbonoResponse cancelarPedido(int pedidoId, CancelarAbonoRequest request) {
        if (cacheService != null) cacheService.evictAllDespuesDelCommit();   // el @CacheEvict corre antes del commit: se repite ya confirmado
        // Con bloqueo: una segunda cancelacion simultanea espera aqui y luego ve "cancelado".
        Pedido pedido = pedidoRepository.findByIdWithLock(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + pedidoId));

        if (!TIPOS_CREDITO.contains(pedido.getTipoPedido())) {
            throw new RuntimeException("El pedido " + pedidoId + " no es de tipo crédito");
        }
        if ("cancelado".equals(pedido.getEstadoPedido())) {
            throw new RuntimeException("El pedido ya está cancelado");
        }

        // PAGADO significa que ya se liquido por completo y ya existe una Venta (ver
        // registrarAbono -> crearVentaDesdePedido) -- cancelar aqui es una devolucion real,
        // solo la puede hacer un ADMIN, y el motivo no puede ser el de "no se presento"
        // porque el cliente si cumplio, solo esta regresando la mercancia.
        boolean esDevolucion = "PAGADO".equals(pedido.getEstadoPedido());
        if (esDevolucion) {
            if (!AuthenticationUtils.isAdminContext()) {
                throw new RuntimeException("Solo un administrador puede cancelar un pedido de crédito ya pagado");
            }
            if ("TIMEOUT".equals(request.getMotivo()) || "NO_SE_PRESENTO".equals(request.getMotivo())) {
                throw new RuntimeException("Ese motivo es para pedidos que no se recogieron, no aplica para un pedido ya pagado");
            }
        }

        // R-D1: se revisa qué pasa con el dinero ANTES de tocar el stock, así un rechazo no deja nada a medias.
        PedidoACancelar pedidoACancelar = PedidoACancelarDesdeEntidad.de(pedido);
        DestinoDelDinero destinoElegido = DestinoDelDinero.desdeTexto(request.getDestinoDinero());
        if (registrarDineroDeCancelacion != null) {
            registrarDineroDeCancelacion.revisar(pedidoACancelar, destinoElegido);
        }

        boolean esFiado = "FIADO".equals(pedido.getTipoPedido());
        // Desde 2026-10-06 la entrega se guarda aparte (dominio entrega): un Ir pagando que
        // "todavia no se lo lleva" tiene la mercancia en la tienda y al cancelarlo SI regresa.
        boolean fiadoSeLoLlevo = esFiado && pedido.isEntregado();
        boolean stockDevuelto = false;

        // FIADO activo que ya se llevo la mercancia -- no se le exige regresarla solo por dejar
        // de pagar (queda como deuda incobrable). PAGADO si regresa stock porque es una
        // devolucion real (el cliente esta regresando algo que ya tenia).
        if (!fiadoSeLoLlevo || esDevolucion) {
            for (DetallePedido dp : pedido.getDetalles()) {
                Variantes v = bloqueoStock.bloquear(dp.getVariante());
                int stockAntes = v.getStock();
                v.setStock(v.getStock() + dp.getCantidad());
                varianteRepository.save(v);
                copiarStockAlColorDeFlor(v);
                restockNotificacionService.notificarSiRestock(v, stockAntes);
                Producto prod = bloqueoStock.bloquear(dp.getProducto());
                prod.setStock(prod.getStock() + dp.getCantidad());
                productosRepository.save(prod);
            }
            stockDevuelto = true;
        }

        double totalPagado   = pedido.getTotalPagado()  != null ? pedido.getTotalPagado()  : 0.0;
        double totalPendiente = pedido.getTotalPedido() != null ? pedido.getTotalPedido() - totalPagado : 0.0;

        pedido.setEstadoPedido("cancelado");
        String motivo = request.getMotivo() != null ? request.getMotivo() : "CANCELADO";
        pedido.setMotivoCancelacion(motivo.length() > 150 ? motivo.substring(0, 150) : motivo);
        pedido.setFechaCancelacion(LocalDate.now());
        pedidoRepository.save(pedido);
        titularAlCancelar.alCancelarPedido(pedido.getId(),
                AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId).orElse(null));

        if (esDevolucion) {
            ventaRepository.findByPedidoId(pedido.getId()).ifPresent(this::marcarDevuelta);
            ventaRepository.ventasRepetidasDelPedido(pedido.getId()).forEach(this::marcarDevuelta);
        }

        DineroDeCancelacion dinero = registrarDineroDeCancelacion == null ? null
                : registrarDineroDeCancelacion.registrar(pedidoACancelar, destinoElegido, usuarioActualId());

        String inicio = esDevolucion
                ? "Pedido pagado cancelado (devolución). Stock devuelto."
                : fiadoSeLoLlevo
                    ? String.format("Ir pagando cancelado. Stock NO devuelto (el cliente ya se llevó los artículos). Deuda incobrable: $%.2f", totalPendiente)
                : esFiado
                    ? "Ir pagando cancelado. Stock devuelto (no se lo había llevado)."
                    : "APARTADO cancelado. Stock devuelto.";
        String msg = (inicio + " " + frasePorElDinero(dinero, totalPagado, fiadoSeLoLlevo)).trim();

        log.info("Pedido {} cancelado — tipo: {}, stock devuelto: {}", pedidoId, pedido.getTipoPedido(), stockDevuelto);
        CancelarAbonoResponse resp = new CancelarAbonoResponse(
                pedidoId, pedido.getTipoPedido(), "cancelado", totalPagado, totalPendiente, stockDevuelto, msg,
                null, null, null);
        if (dinero != null && dinero.decision().hayDinero()) {
            resp.setDestinoDinero(dinero.decision().destino().name());
            resp.setMontoDelCliente(dinero.decision().monto().doubleValue());
            resp.setSaldoAFavor(dinero.saldoDelCliente() == null ? null : dinero.saldoDelCliente().doubleValue());
        }

        if (request.getNotificacion() != null) {
            String correo   = correoCliente(pedido);
            String telefono = telefonoCliente(pedido);
            List<String> errores = new ArrayList<>();
            if (request.getNotificacion().isEnviarCorreo()) {
                String notifCorreo = request.getNotificacion().getCorreo();
                boolean usaCorreoManual = notifCorreo != null && !notifCorreo.isBlank();
                String destinoCorreo = usaCorreoManual ? notifCorreo : correo;
                if (!usaCorreoManual && pedido.getCliente() != null
                        && !Boolean.TRUE.equals(pedido.getCliente().getCorreoVerificado())) {
                    resp.setCorreoEnviado(false);
                    errores.add("El correo del cliente no esta verificado, no se envio el ticket");
                } else {
                    boolean ok = emailService.enviarTicket(destinoCorreo, "Cancelación de pedido — Novedades Jade",
                            request.getNotificacion().getTicketHtml());
                    resp.setCorreoEnviado(ok);
                    if (!ok) errores.add("No se pudo enviar el correo");
                }
            }
            if (request.getNotificacion().isEnviarWhatsapp()) {
                boolean ok = whatsappService.enviarMensaje(telefono, request.getNotificacion().getTicketTexto());
                resp.setWhatsappEnviado(ok);
                if (!ok) errores.add("No se pudo enviar el WhatsApp");
            }
            if (!errores.isEmpty()) resp.setErroresEnvio(errores);
        }
        return resp;
    }

    /** Descuenta stock al transferir, mismo motivo que en cancelarPedido. */
    @Override
    @Transactional
    @CacheEvict(value = {CacheNames.PRODUCTOS, CacheNames.PRODUCTOS_BUSQUEDA, CacheNames.PRODUCTO_DETALLE,
            CacheNames.VARIANTES, CacheNames.VARIANTES_NOMBRE, CacheNames.VARIANTES_CODIGO_BARRAS},
            allEntries = true)
    public TransferirAbonoResponse transferirAbono(int pedidoIdOrigen, TransferirAbonoRequest request) {
        if (cacheService != null) cacheService.evictAllDespuesDelCommit();
        Pedido origen = pedidoRepository.findById(pedidoIdOrigen)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + pedidoIdOrigen));

        if (!"cancelado".equals(origen.getEstadoPedido())) {
            throw new RuntimeException("Solo se puede transferir desde un pedido cancelado");
        }
        if (!"APARTADO".equals(origen.getTipoPedido())) {
            throw new RuntimeException("Solo se puede transferir el saldo de un APARTADO (no de FIADO)");
        }

        // R7: se pasa lo que pagó ese pedido, sin pasar de lo que el cliente tiene a favor. Si el dinero se le regresó o ya se
        // usó (en otra transferencia o en un abono), no queda nada que pasar: antes se podía transferir dos veces.
        PedidoACancelar origenCancelado = PedidoACancelarDesdeEntidad.de(origen);
        Integer quienTransfiere = usuarioActualId();
        double montoTransferido = saldoAFavor != null
                ? saldoAFavor.disponibleParaTransferir(origenCancelado, quienTransfiere).doubleValue()
                : (origen.getTotalPagado() != null ? origen.getTotalPagado() : 0.0);
        if (montoTransferido <= 0) {
            throw new RuntimeException("No hay saldo a favor para transferir en el pedido " + pedidoIdOrigen
                    + " (se le regresó al cliente o ya se usó)");
        }

        Variantes variante = varianteRepository.findByIdWithLock(request.getNuevaVarianteId())
                .orElseThrow(() -> new RuntimeException("Artículo no encontrado: " + request.getNuevaVarianteId()));
        Producto modelo = bloqueoStock.bloquear(variante.getProducto());
        ArticuloAVender.deArticulo(
                ArticuloAVender.nombreVisible(modelo.getNombre(), variante.getTalla(), variante.getColor()),
                modelo.getHabilitado() == '1', modelo.getStock() != null ? modelo.getStock() : 0,
                variante.getHabilitado() == '1', variante.getStock())
                .exigirQueSePuedaVender(request.getCantidad());

        double totalNuevo = request.getPrecioUnitario() * request.getCantidad();

        // Descontar stock del nuevo producto
        variante.setStock(variante.getStock() - request.getCantidad());
        varianteRepository.save(variante);
        copiarStockAlColorDeFlor(variante);
        Producto prod = variante.getProducto();
        prod.setStock(prod.getStock() - request.getCantidad());
        productosRepository.save(prod);

        // El pedido nuevo ya nace con dinero, asi que es Ir pagando: un Apartado es sin dinero.
        DetallePedido detalle = new DetallePedido();
        detalle.setCantidad(request.getCantidad());
        detalle.setPrecioUnitario(request.getPrecioUnitario());
        detalle.setSubTotal(totalNuevo);
        detalle.setProducto(prod);
        detalle.setVariante(variante);

        Pedido nuevoPedido = new Pedido();
        nuevoPedido.setTipoPedido("FIADO");
        nuevoPedido.setEstadoPedido("FIADO");
        nuevoPedido.setTotalPedido(totalNuevo);
        nuevoPedido.setTotalPagado(0.0);
        nuevoPedido.setCliente(origen.getCliente());
        nuevoPedido.setClienteSinRegistro(origen.getClienteSinRegistro());
        copiarQuienRecibeYDonde(origen, nuevoPedido);
        nuevoPedido.setFechaPedido(LocalDate.now());
        nuevoPedido.setFechaHoraRegistro(LocalDateTime.now());
        nuevoPedido.setObservaciones("Transferido desde pedido #" + pedidoIdOrigen);
        detalle.setPedido(nuevoPedido);
        List<DetallePedido> detalles = new ArrayList<>();
        detalles.add(detalle);
        nuevoPedido.setDetalles(detalles);

        Pedido savedPedido = pedidoRepository.save(nuevoPedido);

        // El dinero ya entró cuando el cliente pagó el pedido cancelado: aquí se paga con su saldo a favor, no con efectivo de hoy
        // (como EFECTIVO, el reporte de dinero lo contaba dos veces). Sin dueño del saldo (pedido viejo sin datos del cliente) no
        // quedó anotado al cancelar y sus abonos ya no cuentan (D4): ahí sí se registra como siempre.
        String formaDelTransferido = saldoAFavor != null && origenCancelado.dueno() != null ? PAGO_CON_SALDO : "EFECTIVO";
        AbonoPedido abonoTransferido = new AbonoPedido();
        abonoTransferido.setPedido(savedPedido);
        abonoTransferido.setMonto(montoTransferido);
        abonoTransferido.setFechaPago(LocalDate.now());
        abonoTransferido.setMetodoPago(formaDelTransferido);
        abonoTransferido.setNota("Transferido desde pedido #" + pedidoIdOrigen);
        abonoRepository.save(abonoTransferido);
        if (saldoAFavor != null) {
            saldoAFavor.transferir(origenCancelado.dueno(), BigDecimal.valueOf(montoTransferido), pedidoIdOrigen, savedPedido.getId(),
                    quienTransfiere);
        }

        savedPedido.setTotalPagado(montoTransferido);
        double saldoPendiente = Math.max(0.0, totalNuevo - montoTransferido);
        String estadoFinal;

        if (montoTransferido >= totalNuevo - TOLERANCIA) {
            savedPedido.setEstadoPedido("PAGADO");
            savedPedido.setFechaRecogida(LocalDate.now());
            estadoFinal = "PAGADO";
            crearVentaDesdePedido(savedPedido, formaDelTransferido, request.getUsuarioId());
        } else {
            estadoFinal = "FIADO";
        }

        pedidoRepository.save(savedPedido);

        String msg = estadoFinal.equals("PAGADO")
                ? String.format("Transferencia completa. Nuevo pedido #%d liquidado con $%.2f transferidos.", savedPedido.getId(), montoTransferido)
                : String.format("Nuevo pedido #%d creado. Saldo pendiente: $%.2f", savedPedido.getId(), saldoPendiente);
        double sobrante = enCentavos(montoTransferido - totalNuevo);
        if (sobrante > TOLERANCIA) {
            msg += String.format(" Al cliente le sobran $%.2f: en el pedido #%d elige si se le regresan o se quedan a su favor.",
                    sobrante, savedPedido.getId());
        }

        log.info("Transferencia pedido {} → nuevo pedido {}, monto: {}", pedidoIdOrigen, savedPedido.getId(), montoTransferido);
        return new TransferirAbonoResponse(savedPedido.getId(), totalNuevo, montoTransferido, saldoPendiente, estadoFinal, msg);
    }

    /** El pedido nuevo es para la misma persona: se entrega igual que el cancelado (quién recibe, dónde y sus referencias). */
    private static void copiarQuienRecibeYDonde(Pedido origen, Pedido nuevo) {
        nuevo.setNombreReceptor(origen.getNombreReceptor());
        nuevo.setLugarEntrega(origen.getLugarEntrega());
        nuevo.setDireccionEntrega(origen.getDireccionEntrega());
        nuevo.setLatitud(origen.getLatitud());
        nuevo.setLongitud(origen.getLongitud());
        nuevo.setReferencias(origen.getReferencias());
        nuevo.setUrlFacebook(origen.getUrlFacebook());
    }

    private void copiarStockAlColorDeFlor(Variantes articulo) {
        if (stockDelColorDeFlor != null) {
            stockDelColorDeFlor.copiarDe(articulo);
        }
    }

    private void marcarDevuelta(Venta venta) {
        venta.setEstadoVenta("Devuelta");
        ventaRepository.save(venta);
    }

    @Override
    @Transactional
    public void ajustarTrasEditarArticulos(int pedidoId, Integer usuarioId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + pedidoId));
        if (!TIPOS_CREDITO.contains(pedido.getTipoPedido()) || "cancelado".equals(pedido.getEstadoPedido())) {
            return;
        }
        if ("PAGADO".equals(pedido.getEstadoPedido()) && pagadoSinDineroDeMas(pedidoId) >= pedido.getTotalPedido() - 0.005) {
            // R-E1: sigue pagado. La venta es la misma, con su fecha de pago; solo cambian sus lineas.
            ventaRepository.findByPedidoId(pedidoId).ifPresentOrElse(
                    venta -> rehacerLineasDeLaVenta(venta, pedido),
                    () -> pedido.setEstadoPedido(pedido.getTipoPedido()));   // pagado sin venta: se crea abajo, como antes
            pedidoRepository.save(pedido);
        }
        ajustarEstadoALosAbonos(pedidoId, usuarioId);
    }

    @Override
    @Transactional
    public void ajustarEstadoALosAbonos(int pedidoId, Integer usuarioId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + pedidoId));
        if (!TIPOS_CREDITO.contains(pedido.getTipoPedido()) || "cancelado".equals(pedido.getEstadoPedido())) {
            return;
        }
        List<AbonoPedido> abonos = abonoRepository.findByPedidoIdOrderByFechaPagoAsc(pedidoId);
        double pagado = pagadoSinDineroDeMas(pedidoId);
        pedido.setTotalPagado(pagado);

        boolean cubre = pagado >= pedido.getTotalPedido() - 0.005;
        boolean estabaPagado = "PAGADO".equals(pedido.getEstadoPedido());
        if (cubre && !estabaPagado) {
            pedido.setEstadoPedido("PAGADO");
            if ("APARTADO".equals(pedido.getTipoPedido())) {
                pedido.setFechaRecogida(LocalDate.now());
            }
            String metodo = abonos.isEmpty() ? "EFECTIVO" : abonos.get(abonos.size() - 1).getMetodoPago();
            crearVentaDesdePedido(pedido, metodo, usuarioId);
            log.info("Pedido {} liquidado al repartir abonos", pedidoId);
        } else if (!cubre && estabaPagado) {
            // Mismo criterio que reabrir un contado: la venta se borra, no se marca; se vuelve a
            // crear cuando los abonos liquiden el pedido (si no, ingresos contarian doble).
            List<Venta> repetidas = ventaRepository.ventasRepetidasDelPedido(pedidoId);
            ventaRepository.findByPedidoId(pedidoId).ifPresent(ventaRepository::delete);
            repetidas.forEach(ventaRepository::delete);
            pedido.setEstadoPedido(pedido.getTipoPedido());
            log.info("Pedido {} vuelve a {} al repartir abonos: pagado {} de {}", pedidoId,
                    pedido.getTipoPedido(), pagado, pedido.getTotalPedido());
        }
        pedidoRepository.save(pedido);
    }

    @Override
    @Transactional
    public DineroDeMasResponse resolverDineroDeMas(int pedidoId, String destinoTexto) {
        if (dineroDeMas == null) {
            throw new RuntimeException("Todavía no se puede anotar el dinero de más");
        }
        DestinoDelDinero elegido = DestinoDelDinero.desdeTexto(destinoTexto);
        Pedido pedido = pedidoRepository.findByIdWithLock(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + pedidoId));
        Integer usuarioId = usuarioActualId();
        DineroDeCancelacion dinero = dineroDeMas.resolver(PedidoACancelarDesdeEntidad.conDineroDeMas(pedido), elegido, usuarioId);
        ajustarEstadoALosAbonos(pedidoId, usuarioId);   // lo pagado baja a lo que cuesta el pedido

        String frase = dinero.decision().enPalabras();
        String registro = String.format("[%s] Le sobraron $%.2f al editar el pedido. %s", LocalDate.now(), dinero.decision().monto(), frase);
        String previas = pedido.getObservaciones();
        pedido.setObservaciones(previas == null || previas.isBlank() ? registro : previas + "\n" + registro);
        pedidoRepository.save(pedido);
        if (cacheService != null) cacheService.evictAll();
        log.info("Dinero de más del pedido {}: ${} -> {} (usuario {})", pedidoId, dinero.decision().monto(),
                dinero.decision().destino(), usuarioId);
        return new DineroDeMasResponse(pedidoId, dinero.decision().monto(), dinero.decision().destino().name(), frase,
                dinero.saldoDelCliente());
    }

    /** Lo que cuenta como pagado: los abonos menos el dinero de más que ya se regresó o se dejó a favor (R-E1). */
    private double pagadoSinDineroDeMas(int pedidoId) {
        double abonos = abonoRepository.findByPedidoIdOrderByFechaPagoAsc(pedidoId).stream()
                .mapToDouble(AbonoPedido::getMonto).sum();
        return abonos - dineroDeMasSacadoDe(pedidoId);
    }

    private double dineroDeMasSacadoDe(int pedidoId) {
        return dineroDeMas == null ? 0.0 : dineroDeMas.yaSacadoDe(pedidoId).doubleValue();
    }

    /**
     * Un pago no se anula si de ese pedido ya salió más dinero de más (regresado o a favor) que lo que quedaría pagado:
     * el pedido quedaría pagado en negativo y ese dinero se habría dado dos veces.
     */
    private void revisarQueNoQuedePagadoNegativo(int pedidoId, List<AbonoPedido> partesQueSeAnulan) {
        double sacado = dineroDeMasSacadoDe(pedidoId);
        if (sacado <= 0.005) {
            return;
        }
        double queda = abonoRepository.findByPedidoIdOrderByFechaPagoAsc(pedidoId).stream()
                .filter(abono -> partesQueSeAnulan.stream().noneMatch(parte -> parte.getId().equals(abono.getId())))
                .mapToDouble(AbonoPedido::getMonto).sum();
        if (queda - sacado < -0.005) {
            throw new RuntimeException(String.format("Del pedido %d ya salieron $%.2f de dinero de más (se le regresaron al cliente "
                    + "o quedaron a su favor). Si anulas este pago, el pedido quedaría pagado en menos de cero", pedidoId, sacado));
        }
    }

    /**
     * R-E1: la venta de un pedido pagado que se edita se queda con su id, su fecha de pago, su forma de pago y quien la
     * registró; sus lineas se cambian por las del pedido de ahora (con la fecha de la venta) y se recalculan total y ganancia.
     * Las lineas viejas se borran por orphanRemoval (y su liga a un viaje, por la llave en cascada).
     */
    private void rehacerLineasDeLaVenta(Venta venta, Pedido pedido) {
        LocalDate diaDeLaVenta = venta.getFechaVenta() != null ? venta.getFechaVenta().toLocalDate() : LocalDate.now();
        if (venta.getDetalles() == null) {
            venta.setDetalles(new ArrayList<>());
        }
        java.util.Map<Integer, Double> costoDeLaVentaPorArticulo = costoDeCadaArticuloEn(venta);
        double porcentajeDeComision = porcentajeDeComisionDe(venta, pedido);
        List<DetalleVentaVariante> lineasNuevas = lineasDeVentaDe(pedido, diaDeLaVenta, porcentajeDeComision);
        // Lo que costó cada pieza se queda como se vendió (2026-12-18): si el costo del producto cambió después, la ganancia de esa venta no se mueve.
        lineasNuevas.forEach(linea -> {
            Double costoAlVender = costoDeLaVentaPorArticulo.get(linea.getVariante().getId());
            if (costoAlVender != null) {
                linea.setPrecioCosto(costoAlVender);
                linea.setGanancia(gananciaDeLaLinea(linea.getSubTotal(), costoAlVender, linea.getCantidad(), porcentajeDeComision));
            }
        });
        venta.getDetalles().clear();
        lineasNuevas.forEach(linea -> linea.setVenta(venta));
        venta.getDetalles().addAll(lineasNuevas);
        venta.setTotalVenta(lineasNuevas.stream().mapToDouble(DetalleVentaVariante::getSubTotal).sum());
        venta.setGananciaTotal(lineasNuevas.stream().mapToDouble(DetalleVentaVariante::getGanancia).sum());
        venta.setCliente(pedido.getCliente());
        venta.setClienteSinRegistro(pedido.getClienteSinRegistro());
        ventaRepository.saveAndFlush(venta);   // las lineas nuevas necesitan id para ligarlas a su viaje
        if (asignadorDeViaje != null) {
            asignadorDeViaje.asignar(venta);
        }
        log.info("Venta {} del pedido {} actualizada tras editarlo: total {}, sigue con fecha {}", venta.getId(), pedido.getId(),
                venta.getTotalVenta(), diaDeLaVenta);
    }

    /**
     * Lo que se queda la terminal al rehacer una venta (2026-12-19): la misma regla que al crearla. Un pedido a crédito se
     * cobró en abonos y su venta nace sin comisión ({@link #crearVentaDesdePedido}); uno de contado lleva la de su forma de pago.
     */
    private static double porcentajeDeComisionDe(Venta venta, Pedido pedido) {
        if (TIPOS_CREDITO.contains(pedido.getTipoPedido())) {
            return 0.0;
        }
        return ComisionDelCatalogoDePagos.porcentajeDe(venta.getPagosYMeses());
    }

    /** Lo que se gana en una línea: lo cobrado menos lo que costó y menos lo que se queda la terminal. */
    private static double gananciaDeLaLinea(double subTotal, double costoUnitario, int cantidad, double porcentajeDeComision) {
        return subTotal - costoUnitario * cantidad - ComisionDeTerminal.pesosDe(subTotal, porcentajeDeComision);
    }

    /** El costo unitario con el que se vendió cada artículo en esa venta (el primero que aparezca). */
    private static java.util.Map<Integer, Double> costoDeCadaArticuloEn(Venta venta) {
        java.util.Map<Integer, Double> costoPorArticulo = new java.util.HashMap<>();
        for (DetalleVentaVariante linea : venta.getDetalles()) {
            if (linea.getVariante() != null && linea.getPrecioCosto() != null) {
                costoPorArticulo.putIfAbsent(linea.getVariante().getId(), linea.getPrecioCosto());
            }
        }
        return costoPorArticulo;
    }

    @Override
    @Transactional
    public void rehacerVentaDelPedido(int pedidoId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RuntimeException("Pedido no encontrado: " + pedidoId));
        ventaRepository.findByPedidoId(pedidoId).ifPresent(venta -> rehacerLineasDeLaVenta(venta, pedido));
    }

    /** Frase del dinero para el mensaje de la cancelación. Sin el caso de uso (fuera de Spring), la de antes. */
    private static String frasePorElDinero(DineroDeCancelacion dinero, double totalPagado, boolean fiadoSeLoLlevo) {
        if (fiadoSeLoLlevo) {
            return "";
        }
        if (dinero == null) {
            return totalPagado > 0 ? String.format("Saldo a favor del cliente: $%.2f", totalPagado) : "";
        }
        String frase = dinero.decision().enPalabras();
        if (dinero.decision().hayDinero() && !dinero.guardado()) {
            frase += " (No quedó registrado: falta correr la migración del dinero al cancelar.)";
        }
        return frase;
    }

    private static Integer usuarioActualId() {
        return AuthenticationUtils.currentUsuarioOpt().map(Usuario::getId).orElse(null);
    }

    private void crearVentaDesdePedido(Pedido pedido, String metodoPago, Integer usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado al crear venta: " + usuarioId));

        int pagosYMesesId = switch (metodoPago) {
            case "TRANSFERENCIA" -> PAGOS_TRANSFERENCIA;
            case "TARJETA"       -> PAGOS_TARJETA;
            default              -> PAGOS_EFECTIVO;
        };

        PagosYMeses pagosYMeses = pagosYMesesRepository.findById(pagosYMesesId)
                .orElseThrow(() -> new RuntimeException("Catálogo de pago no encontrado: " + pagosYMesesId));

        // Un pedido a crédito se paga en abonos de varias formas: su venta no descuenta comisión de terminal, igual que el
        // reporte de dinero, que cuenta cada abono sin comisión.
        List<DetalleVentaVariante> detallesVenta = lineasDeVentaDe(pedido, LocalDate.now(), 0.0);

        double totalVenta    = detallesVenta.stream().mapToDouble(DetalleVentaVariante::getSubTotal).sum();
        double gananciaTotal = detallesVenta.stream().mapToDouble(DetalleVentaVariante::getGanancia).sum();

        Venta venta = new Venta();
        venta.setEstadoVenta("Entregado");
        venta.setFechaVenta(LocalDateTime.now());
        venta.setUsuario(usuario);
        venta.setCliente(pedido.getCliente());
        venta.setClienteSinRegistro(pedido.getClienteSinRegistro());
        venta.setPagosYMeses(pagosYMeses);
        venta.setPedido(pedido);
        venta.setTotalVenta(totalVenta);
        venta.setGananciaTotal(gananciaTotal);
        detallesVenta.forEach(dvv -> dvv.setVenta(venta));
        venta.setDetalles(detallesVenta);

        ventaRepository.save(venta);
        if (asignadorDeViaje != null) {
            asignadorDeViaje.asignar(venta);
        }
        log.info("Venta creada para pedido {} — total: {}, método: {}", pedido.getId(), totalVenta, metodoPago);
    }

    /** Una linea de venta por cada linea del pedido, con su costo, ganancia (sin lo de la terminal) y tipo de precio de hoy. */
    private List<DetalleVentaVariante> lineasDeVentaDe(Pedido pedido, LocalDate fechaDeLaVenta, double porcentajeDeComision) {
        List<DetalleVentaVariante> lineas = new ArrayList<>();
        java.util.Map<Integer, String> origenesDePrecio = clasificadorTipoPrecio == null ? null : clasificadorTipoPrecio.origenesDe(pedido.getDetalles());
        for (DetallePedido dp : pedido.getDetalles()) {
            // Un producto sin precio de compra truena aquí y deshace el abono que liquida: cuenta como 0 (igual que el cobro con tarjeta).
            Double costoRegistrado = dp.getVariante().getProducto().getPrecioCosto();
            double precioCosto = costoRegistrado != null ? costoRegistrado : 0.0;
            double subTotal    = dp.getSubTotal();
            double ganancia    = gananciaDeLaLinea(subTotal, precioCosto, dp.getCantidad(), porcentajeDeComision);

            DetalleVentaVariante dvv = new DetalleVentaVariante();
            dvv.setCantidad(dp.getCantidad());
            dvv.setPrecioUnitario(dp.getPrecioUnitario());
            dvv.setSubTotal(subTotal);
            dvv.setPrecioCosto(precioCosto);
            dvv.setGanancia(ganancia);
            dvv.setFechaVenta(fechaDeLaVenta);
            dvv.setVariante(dp.getVariante());
            dvv.setPromocion(dp.getPromocion());
            dvv.setTipoPrecio(clasificadorTipoPrecio == null ? null : clasificadorTipoPrecio.deLinea(dp, origenesDePrecio));
            lineas.add(dvv);
        }
        return lineas;
    }

    private static double enCentavos(double monto) {
        return Math.round(monto * 100.0) / 100.0;
    }

    /** Guarda una fila de pago. Solo escribe el abono; lo pagado del pedido lo suma quien llama. */
    private AbonoPedido guardarParteDelAbono(Pedido pedido, double monto, String formaDePago, String nota, Double montoDado,
                                             String referenciaDelPago, LocalDate fechaDelPago) {
        AbonoPedido parte = new AbonoPedido();
        parte.setPedido(pedido);
        parte.setMonto(monto);
        parte.setFechaPago(fechaDelPago);
        parte.setMetodoPago(formaDePago);
        parte.setNota(nota);
        parte.setMontoDado(montoDado);
        parte.setPagoRef(referenciaDelPago);
        return abonoRepository.save(parte);
    }

    private AbonoResponse toAbonoResponse(AbonoPedido a) {
        Double cambio = null;
        if ("EFECTIVO".equals(a.getMetodoPago()) && a.getMontoDado() != null && a.getMontoDado() > a.getMonto()) {
            cambio = Math.round((a.getMontoDado() - a.getMonto()) * 100.0) / 100.0;
        }
        AbonoResponse r = new AbonoResponse();
        r.setId(a.getId());
        r.setMonto(a.getMonto());
        r.setFechaPago(a.getFechaPago());
        r.setMetodoPago(a.getMetodoPago());
        r.setNota(a.getNota());
        r.setMontoDado(a.getMontoDado());
        r.setCambio(cambio);
        return r;
    }

    // Comprador de la venta primero y la cuenta del admin solo si no hay (2026-10-13: estaba al
    // revés). Ver CompradorDelPedido; vale también para a quién se le manda el comprobante.
    private String nombreCliente(Pedido p) {
        String nombre = CompradorDelPedido.nombre(p);
        return nombre != null ? nombre : "Sin nombre";
    }

    private String telefonoCliente(Pedido p) {
        String telefono = CompradorDelPedido.telefono(p);
        return telefono != null ? telefono : "";
    }

    private String correoCliente(Pedido p) {
        String correo = CompradorDelPedido.correo(p);
        return correo != null ? correo : "";
    }

    private void enviarNotificaciones(NotificacionRequest notif, Cliente cliente, String correo, String telefono,
                                      String asunto, AbonoResponse resp) {
        List<String> errores = new ArrayList<>();
        if (notif.isEnviarCorreo()) {
            boolean usaCorreoManual = notif.getCorreo() != null && !notif.getCorreo().isBlank();
            String destinoCorreo = usaCorreoManual ? notif.getCorreo() : correo;
            if (!usaCorreoManual && cliente != null && !Boolean.TRUE.equals(cliente.getCorreoVerificado())) {
                resp.setCorreoEnviado(false);
                errores.add("El correo del cliente no esta verificado, no se envio el ticket");
            } else {
                boolean ok = emailService.enviarTicket(destinoCorreo, asunto, notif.getTicketHtml());
                resp.setCorreoEnviado(ok);
                if (!ok) errores.add("No se pudo enviar el correo");
            }
        }
        if (notif.isEnviarWhatsapp()) {
            boolean ok = whatsappService.enviarMensaje(telefono, notif.getTicketTexto());
            resp.setWhatsappEnviado(ok);
            if (!ok) errores.add("No se pudo enviar el WhatsApp");
        }
        if (!errores.isEmpty()) resp.setErroresEnvio(errores);
    }
}
