package com.ventas.key.hexagonal.whatsapp.aplicacion.servicio;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ArticuloParaPedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LecturaConListaALaVista;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LecturaDeCompra;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.AvanceEnCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.DatosDelPedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PasoDeDatos;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PreciosDeCampana;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PreguntasDeDatos;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.BorradorDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.Confirmacion;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.DatosConocidos;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PasoDeIdentidad;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PiezasSinArticulo;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.Falta;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.HorarioDeAtencion;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.IdentidadDelPedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PreguntasDeIdentidad;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LineaDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LineaEnCurso;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LineaSolicitada;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LugarDeEntrega;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.RespuestaDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ResultadoDeCreacion;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.SolicitudDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.Telefonos;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.TextosDePedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ValidadorDeSolicitud;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada.PedidoPorWhatsappCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.BorradoresDePedidoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.EstadoDeCompraPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CatalogoParaPedidoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.DatosConocidosPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.HorarioDeAtencionPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.LugaresDeEntregaPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.NotificacionesDePedidoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.PedidosApartadoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.VentasEnCursoPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * El pedido por WhatsApp (reglas R16 a R21 de {@code whatsapp/README.md}).
 *
 * <p>El modelo de IA solo PROPONE ({@code ##PEDIDO{...}##}); aquí el sistema valida contra la base, arma él mismo el
 * resumen con los precios de la base y espera un «sí» limpio del cliente antes de crear el Apartado con el servicio
 * real de ventas. Así ni el precio, ni el artículo, ni la confirmación dependen de lo que escriba la IA.</p>
 *
 * <p>Quien lo llama serializa los mensajes de un mismo número (R8), así que un cliente nunca tiene dos de estos
 * métodos corriendo a la vez.</p>
 *
 * <p>[Hexagonal: Application Service] [Clean: Use Case Interactor]</p>
 */
public class PedidoPorWhatsappService implements PedidoPorWhatsappCasoUso {

    private static final Logger log = LoggerFactory.getLogger(PedidoPorWhatsappService.class);

    private static final int MAX_NOMBRE = 100;
    private static final int MAX_CORREO = 120;
    private static final int MAX_DIRECCION = 250;
    private static final int MAX_NOTA = 300;

    private final CatalogoParaPedidoPort catalogo;
    private final LugaresDeEntregaPort lugares;
    private final BorradoresDePedidoPort borradores;
    private final VentasEnCursoPort ventasEnCurso;
    private final PedidosApartadoPort pedidos;
    private final DatosConocidosPort conocidos;
    private final NotificacionesDePedidoPort notificaciones;
    private final Clock reloj;
    private final Duration vigenciaDelResumen;
    private final EstadoDeCompraPort estadoDeCompra;
    private final EstadoPorCliente<String> ultimoPedido;
    private final EstadoPorCliente<String> ultimoMovimiento;
    private final HorarioDeAtencionPort horario;
    private final int maxApartadosAbiertos;
    /** Texto con los datos bancarios para transferir (banco, titular, CLABE, cuenta), de variables de entorno; vacío = no se muestran. */
    private final String datosDeTransferencia;
    /** Cuántas veces seguidas faltó el teléfono: a la segunda se pasa a una persona en vez de preguntar en bucle (hallazgo M7). */
    /** Clientes a los que ya se les mostró su carrito («es todo») y no han cambiado nada desde entonces: pasan a la fase de datos. */
    private final EstadoPorCliente<Boolean> carritoMostrado;
    private final EstadoPorCliente<Integer> intentosDeTelefono;

    /** Un «sí» escrito menos de estos segundos después de que salió el resumen no pudo ser una respuesta a él (hallazgo C1). */
    static final Duration MARGEN_DEL_SI = Duration.ofSeconds(3);

    public PedidoPorWhatsappService(CatalogoParaPedidoPort catalogo, LugaresDeEntregaPort lugares,
                                    BorradoresDePedidoPort borradores, VentasEnCursoPort ventasEnCurso, PedidosApartadoPort pedidos,
                                    DatosConocidosPort conocidos, NotificacionesDePedidoPort notificaciones,
                                    Clock reloj, Duration vigenciaDelResumen, HorarioDeAtencionPort horario,
                                    int maxApartadosAbiertos, String datosDeTransferencia, EstadoDeCompraPort estado) {
        this.carritoMostrado = new EstadoPorCliente<>(estado, "carritoMostrado", Boolean.class, reloj);
        this.intentosDeTelefono = new EstadoPorCliente<>(estado, "intentosTelefono", Integer.class, reloj);
        this.identidades = new EstadoPorCliente<>(estado, "identidad", IdentidadDelPedido.class, reloj);
        this.irPagandoElegido = new EstadoPorCliente<>(estado, "irPagando", Boolean.class, reloj);
        this.preciosCalculados = new EstadoPorCliente<>(estado, "preciosCampana", PreciosDeCampana.class, reloj);
        this.datos = new EstadoPorCliente<>(estado, "datos", DatosDelPedido.class, reloj);
        this.metaConsultada = new EstadoPorCliente<>(estado, "metaConsultada", Boolean.class, reloj);
        this.ofertaAnterior = new EstadoPorCliente<>(estado, "datosAnteriores", String.class, reloj);
        this.articuloEsperandoCantidad = new EstadoPorCliente<>(estado, "esperandoCantidad", Integer.class, reloj);
        this.eleccionPendiente = new EstadoPorCliente<>(estado, "eleccionPendiente", EleccionPendiente.class, reloj);
        this.reintentosDeEleccion = new EstadoPorCliente<>(estado, "reintentosEleccion", Integer.class, reloj);
        this.confirmacionPendiente = new EstadoPorCliente<>(estado, "confirmacionPendiente", ConfirmacionPendiente.class, reloj);
        this.colaPorNombre = new EstadoPorCliente<>(estado, "colaPorNombre", ColaPorNombre.class, reloj);
        this.ultimaBusqueda = new EstadoPorCliente<>(estado, "ultimaBusqueda", UltimaBusqueda.class, reloj);
        this.datosDeTransferencia = datosDeTransferencia == null ? "" : datosDeTransferencia;
        this.estadoDeCompra = estado;
        this.ultimoMovimiento = new EstadoPorCliente<>(estado, "ultimoMovimiento", String.class, reloj);
        this.reintentosDeConfirmacion = new EstadoPorCliente<>(estado, "reintentosConfirmacion", Integer.class, reloj);
        this.ultimoPedido = new EstadoPorCliente<>(estado, "ultimoPedido", String.class, reloj);
        this.precioOPiezas = new EstadoPorCliente<>(estado, "precioOPiezas", PrecioOPiezasPendiente.class, reloj);
        this.ofertaDeStock = new EstadoPorCliente<>(estado, "ofertaStock", OfertaDeStock.class, reloj);
        this.reintentosDeCantidad = new EstadoPorCliente<>(estado, "reintentosCantidad", Integer.class, reloj);
        this.quitarPendiente = new EstadoPorCliente<>(estado, "quitarPendiente", QuitarPendiente.class, reloj);
        // Ronda QA 2026-12-09 (flujo guiado): claves nuevas del mismo estado de la compra (no necesitan migración).
        this.piezasDichas = new EstadoPorCliente<>(estado, "piezasDichas", PiezasDichas.class, reloj);
        this.busquedaDudosa = new EstadoPorCliente<>(estado, "busquedaDudosa", BusquedaDudosa.class, reloj);
        this.unoPorUno = new EstadoPorCliente<>(estado, "unoPorUno", UnoPorUno.class, reloj);
        this.rondaTerminada = new EstadoPorCliente<>(estado, "unoPorUnoTerminado", UnoPorUno.class, reloj);
        this.catalogo = catalogo;
        this.lugares = lugares;
        this.borradores = borradores;
        this.ventasEnCurso = ventasEnCurso;
        this.pedidos = pedidos;
        this.conocidos = conocidos;
        this.notificaciones = notificaciones;
        this.reloj = reloj;
        this.vigenciaDelResumen = vigenciaDelResumen;
        this.horario = horario;
        this.maxApartadosAbiertos = maxApartadosAbiertos;
    }

    @Override
    public boolean hayResumenEsperando(long clienteId) {
        try {
            return borradores.porCliente(clienteId)
                    .map(b -> b.vigente(reloj.instant(), vigenciaDelResumen))
                    .orElse(false);
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public boolean hayVentaEnProgreso(long clienteId) {
        // En medio de una compra el bot nunca se detiene por el tope: resumen, pregunta pendiente, carrito visto, identidad o datos.
        if (hayResumenEsperando(clienteId) || confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                || articuloEsperandoCantidad.containsKey(clienteId) || carritoMostrado.containsKey(clienteId)
                || identidades.containsKey(clienteId) || datos.containsKey(clienteId)) {
            return true;
        }
        try {
            return !ventasEnCurso.lineas(clienteId).isEmpty();
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo leer su venta en curso ({})", clienteId, e.toString());
            return false;
        }
    }

    @Override
    public boolean preguntaPorUnPedidoYaHecho(long clienteId, String telefonoWhatsapp, String texto) {
        if (!LecturaDeCompra.preguntaPorUnPedidoYaHecho(texto)) {
            return false;
        }
        try {
            if (hayVentaEnProgreso(clienteId)) {
                return false;
            }
            return contarAbiertos(telefonoWhatsapp) > 0 || ultimoPedido.containsKey(clienteId);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo revisar si tiene un pedido hecho ({}); sigue el flujo normal", clienteId, e.toString());
            return false;
        }
    }

    private com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.PreciosDeCampanaParaPedidoPort preciosDeCampana;

    /** Opción A (2026-12-01): con esto el carrito muestra el precio de campaña a quien ya cumplió la meta. Sin esto se muestra el de venta. */
    public void conPreciosDeCampana(com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.PreciosDeCampanaParaPedidoPort precios) {
        this.preciosDeCampana = precios;
    }

    private com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.PreciosPorCantidadParaPedidoPort preciosPorCantidad;

    /**
     * El precio por cantidad (grupos) YA configurado: el bot solo lo muestra, no lo calcula. Aplica en cuanto el carrito junta el mínimo de piezas
     * del grupo, también en Ir pagando, y solo en los artículos que pertenecen a un grupo. Sin esto no se muestra ninguno.
     */
    public void conPreciosPorCantidad(com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.PreciosPorCantidadParaPedidoPort precios) {
        this.preciosPorCantidad = precios;
    }

    /** Campaña (si aplica) más los precios por cantidad que ya le tocan en su carrito; lo más bajo de los dos es lo que se muestra y se cobra. */
    private Optional<PreciosDeCampana> preciosDe(long clienteId) {
        Optional<PreciosDeCampana> campana = preciosDeCampanaDe(clienteId);
        Map<Integer, Double> grupos = gruposDelCarrito(clienteId);
        if (grupos.isEmpty()) {
            return campana;
        }
        return Optional.of(campana.orElse(new PreciosDeCampana(false, java.math.BigDecimal.ZERO, Map.of())).conPreciosDeGrupo(grupos));
    }

    private Map<Integer, Double> gruposDelCarrito(long clienteId) {
        if (preciosPorCantidad == null) {
            return Map.of();
        }
        try {
            List<com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.PreciosPorCantidadParaPedidoPort.LineaDeCarrito> lineas = new ArrayList<>();
            for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
                lineas.add(new com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.PreciosPorCantidadParaPedidoPort.LineaDeCarrito(l.articuloId(), l.cantidad()));
            }
            Map<Integer, Double> salida = new LinkedHashMap<>();
            preciosPorCantidad.para(lineas).forEach((id, g) -> salida.put(id, g.precio()));
            return salida;
        } catch (RuntimeException e) {
            return Map.of();
        }
    }

    /**
     * Los precios de campaña que valen para ESTE cliente AHORA. Regla del dueño (2026-12-02): mientras arma su carrito todo es precio de venta
     * (vacío aquí); la meta se calcula cuando acepta su carrito («es todo») y entonces cuenta lo que ya pagó MÁS el carrito de este pedido.
     * Con «Ir pagando» nunca hay campaña. El resultado se guarda en el estado de compra: no se vuelve a consultar en cada mensaje.
     */
    private Optional<PreciosDeCampana> preciosDeCampanaDe(long clienteId) {
        if (preciosDeCampana == null) {
            return Optional.empty();
        }
        try {
            if (Boolean.TRUE.equals(irPagandoElegido.get(clienteId))
                    || (!carritoMostrado.containsKey(clienteId) && !metaConsultada.containsKey(clienteId))) {
                return Optional.empty();
            }
            PreciosDeCampana guardados = preciosCalculados.get(clienteId);
            return guardados != null ? Optional.of(guardados) : calcularPreciosDeCampana(clienteId);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Calcula (y guarda) si el cliente cumple la meta con lo ya pagado más su carrito; los artículos de la campaña no cuentan para calificarse a sí mismos. */
    private Optional<PreciosDeCampana> calcularPreciosDeCampana(long clienteId) {
        Optional<PreciosDeCampana> base;
        try {
            base = preciosDeCampana.para(clienteId);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        if (base.isEmpty()) {
            return Optional.empty();
        }
        double ticketSinJuguetes = 0;
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
            if (a.isPresent() && !base.get().esDeLaCampana(a.get().codigoBarras())) {
                ticketSinJuguetes += a.get().precioACobrar() * l.cantidad();
            }
        }
        PreciosDeCampana calculados = base.get().conCumplio(base.get().cumplioCon(ticketSinJuguetes));
        preciosCalculados.put(clienteId, calculados);
        return Optional.of(calculados);
    }

    /** El carrito cambió (agregó, quitó, vació) o se creó el pedido: la meta se vuelve a calcular cuando acepte el carrito otra vez. */
    private void soltarCarritoMostrado(long clienteId) {
        carritoMostrado.remove(clienteId);
        preciosCalculados.remove(clienteId);
        metaConsultada.remove(clienteId);
    }

    // Solo preguntas de PROGRESO (O5a, 2026-12-08): «¿ya cumplí?», «¿cuánto me falta?», «¿llevo la meta?», «¿cuánto llevo de la meta?»,
    // «¿ya llegué a la meta?». Antes atrapaba cualquier frase con «cumplo» + «meta» y «¿cómo cumplo la meta?» o «¿qué pasa si no cumplo?»
    // recibían «todavía no has cumplido», que no responde. Esas (cómo, qué pasa si, qué gano, hasta cuándo) las contesta la IA con su contexto.
    private static final String PALABRA_META = "\\b(meta|campana|descuento|promocion)\\b";
    private static final String PASADO_META = "(cumpli|llegue|llegamos|alcance|alcanzamos|alcanzado|logre|logrado|califique|cumplido)";
    private static final java.util.regex.Pattern NO_ES_PROGRESO = java.util.regex.Pattern.compile(
            "\\bcomo (cumplo|cumplir|llego|llegar|alcanzo|alcanzar|logro|lograr|califico|calificar|le hago|funciona|se cumple|participo)\\b"
                    + "|\\bque pasa\\b|\\bsi no (cumplo|llego|alcanzo|logro|califico|la cumplo)\\b|\\bque (gano|me gano|me dan|obtengo|incluye)\\b"
                    + "|\\bhasta cuando\\b|\\bcuando (termina|acaba|vence|se acaba|empieza)\\b|\\bque (necesito|tengo que|debo)\\b"
                    + "|\\b(de que se trata|en que consiste|que es la meta|cual es la meta|de cuanto es la meta)\\b|\\bcumplo anos\\b|\\bcumpli anos\\b");
    private static final java.util.regex.Pattern PREGUNTA_META = java.util.regex.Pattern.compile(
            "\\bya (" + PASADO_META + "|cumplo|llego|alcanzo|califico)\\b"
                    + "|\\b" + PASADO_META + "\\b.*" + PALABRA_META + "|" + PALABRA_META + ".*\\b" + PASADO_META + "\\b"
                    + "|\\bcuanto (me )?(falta|faltan)\\b|\\bcuanto llevo\\b.*" + PALABRA_META + "|\\bllevo (la|mi) meta\\b"
                    + "|\\bcomo voy\\b.*" + PALABRA_META + "|\\bvoy bien\\b.*" + PALABRA_META
                    + "|ya tengo (el )?(descuento|precio de campana)|ya me toca (el )?descuento|me toca (el )?descuento"
                    + "|cuanto (he acumulado|acumule|tengo acumulado|llevo acumulado)");
    // «¿cuánto me falta por pagar / de mi apartado?» es su saldo, no la meta.
    private static final java.util.regex.Pattern ES_DE_SALDO = java.util.regex.Pattern.compile(
            "\\b(pagar|pago|abon\\w*|liquid\\w*|apartado|saldo|debo|adeudo)\\b");

    /** ¿Pregunta por su AVANCE en la meta? (la única que contesta el texto fijo de progreso). */
    static boolean esPreguntaDeProgresoDeMeta(String n) {
        if (n == null || n.isBlank() || NO_ES_PROGRESO.matcher(n).find() || !PREGUNTA_META.matcher(n).find()) {
            return false;
        }
        // «cuánto me falta» sin hablar de la meta, pero sí de pagar/abonar: es su saldo.
        return !(ES_DE_SALDO.matcher(n).find() && !java.util.regex.Pattern.compile(PALABRA_META).matcher(n).find());
    }

    // «¿cuánto llevo en total?», «¿cuántos productos llevo?», «¿qué llevo?»: pide su CARRITO (no su avance en la campaña, que va solo con la palabra meta/campaña).
    private static final java.util.regex.Pattern PIDE_SU_CARRITO = java.util.regex.Pattern.compile(
            "\\b(cuanto|cuantos|cuantas|que|cual|dime|muestra\\w*|ensena\\w*|ver)\\b.*\\b(llevo|carrito|pedido|total)\\b|\\b(mi carrito|mi pedido|lo que llevo)\\b"
                    + "|\\b(que|cuanto|cuantos|cual|cuales)\\b.*\\btengo\\b.*\\b(momento|carrito|pedido|ahorita|ahora|agregado)\\b");

    // «¿por qué dice 500 tachado y 400 cada uno?»: pregunta por el precio tachado de su carrito. Lo contesta el SISTEMA con lo que de verdad aplicó
    // (la IA llegó a decir «aún no cumples la meta» cuando el sistema ya mostraba el precio de campaña).
    private static final java.util.regex.Pattern PREGUNTA_PRECIO_TACHADO = java.util.regex.Pattern.compile(
            "\\btachad\\w*|\\b(por ?que|porque|que significa|a que se debe)\\b.*\\b(cada uno|c ?/ ?u|dos precios|precio regular|precio especial)\\b");

    @Override
    public Optional<RespuestaDePedido> alPreguntarPorSuMeta(long clienteId, String texto) {
        if (texto == null) {
            return Optional.empty();
        }
        String n = TextosDePedido.clave(texto);
        if (PREGUNTA_PRECIO_TACHADO.matcher(n).find() && !ventasEnCurso.lineas(clienteId).isEmpty()) {
            try {
                Optional<PreciosDeCampana> pc = preciosDe(clienteId);
                boolean irPagando = Boolean.TRUE.equals(irPagandoElegido.get(clienteId));
                boolean campana = pc.map(PreciosDeCampana::cumplio).orElse(false) && !irPagando;
                boolean porCantidad = pc.map(p -> !p.precioDeGrupoPorArticulo().isEmpty()).orElse(false);
                log.info("WhatsApp cliente {}: preguntó por el precio tachado (campaña={}, porCantidad={})", clienteId, campana, porCantidad);
                return Optional.of(new RespuestaDePedido(TextosDePedido.explicacionPrecioTachado(campana, porCantidad), false));
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: no se pudo explicar el precio tachado ({}); contesta la IA", clienteId, e.toString());
                return Optional.empty();
            }
        }
        // Primero lo que de verdad pidió: ver su carrito. Con la venta vacía lo atiende la conversación normal.
        if (PIDE_SU_CARRITO.matcher(n).find() && !esPreguntaDeProgresoDeMeta(n)) {
            if (!ventasEnCurso.lineas(clienteId).isEmpty()) {
                return preguntarSiQuiereAlgoMas(clienteId);
            }
            // Carrito vacío: lo dice el SISTEMA (la IA, con el historial, llegó a inventar un carrito con artículos de un pedido ya hecho).
            return Optional.of(new RespuestaDePedido(TextosDePedido.carrito(java.util.List.of(), 0), false));
        }
        if (preciosDeCampana == null) {
            return Optional.empty();
        }
        if (!esPreguntaDeProgresoDeMeta(n) || n.contains("cumpleanos")) {
            return Optional.empty();
        }
        try {
            // Validación antes de vender: la meta se calcula con el carrito de HOY (lo agotado se quita antes).
            depurarCarrito(clienteId);
            Optional<PreciosDeCampana> calculados;
            metaConsultada.put(clienteId, Boolean.TRUE);
            preciosCalculados.remove(clienteId);
            calculados = calcularPreciosDeCampana(clienteId);
            if (calculados.isEmpty()) {
                metaConsultada.remove(clienteId);
                return Optional.empty();   // sin campaña vigente (o no se pudo consultar): lo contesta la IA con su contexto, sin afirmar nada
            }
            log.info("WhatsApp cliente {}: preguntó por su meta; se calculó con su carrito (cumplió={})", clienteId, calculados.get().cumplio());
            boolean irPagando = Boolean.TRUE.equals(irPagandoElegido.get(clienteId));
            return Optional.of(new RespuestaDePedido(calculados.get().cumplio() ? TextosDePedido.metaCumplida(irPagando) : TextosDePedido.metaNoCumplida(), false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo calcular su meta ({})", clienteId, e.toString());
            return Optional.empty();
        }
    }

    @Override
    public boolean cumplioLaMetaConSuCarrito(long clienteId) {
        try {
            return preciosDe(clienteId).map(PreciosDeCampana::cumplio).orElse(false);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** El precio de campaña que se le MUESTRA en el resumen: solo si ya cumplió la meta, es más bajo y el pedido no es «Ir pagando» (ese no lleva campaña). */
    private static Double campanaParaMostrar(Optional<PreciosDeCampana> pc, ArticuloParaPedido a, boolean irPagando) {
        Double campana = irPagando ? null : pc.filter(PreciosDeCampana::cumplio).map(x -> x.menorQue(a.codigoBarras(), a.precioACobrar())).orElse(null);
        Double grupo = pc.map(x -> x.grupoMenorQue(a.id(), a.precioACobrar())).orElse(null);
        if (campana == null) {
            return grupo;
        }
        return grupo == null ? campana : Math.min(campana, grupo);
    }

    /** De dónde viene el precio rebajado que se muestra: GRUPO (precio por cantidad), CAMPANA, o null si no hay rebaja. Gana el más bajo, como en el cobro real. */
    private static String origenDeRebaja(Optional<PreciosDeCampana> pc, ArticuloParaPedido a, boolean irPagando) {
        Double campana = irPagando ? null : pc.filter(PreciosDeCampana::cumplio).map(x -> x.menorQue(a.codigoBarras(), a.precioACobrar())).orElse(null);
        Double grupo = pc.map(x -> x.grupoMenorQue(a.id(), a.precioACobrar())).orElse(null);
        if (grupo != null && (campana == null || grupo <= campana + 0.005)) {
            return LineaDePedido.GRUPO;
        }
        return campana != null ? LineaDePedido.CAMPANA : null;
    }

    /** Lo que se le cobra por pieza: el de campaña solo si ya cumplió la meta y es más bajo; si no, el de venta. */
    private static double precioQueSeCobra(Optional<PreciosDeCampana> pc, ArticuloParaPedido a) {
        Double c = campanaParaMostrar(pc, a, false);
        return c != null ? c : a.precioACobrar();
    }

    @Override
    public java.util.List<Integer> articulosEnLaVenta(long clienteId) {
        try {
            return ventasEnCurso.lineas(clienteId).stream().map(LineaEnCurso::articuloId).toList();
        } catch (RuntimeException e) {
            return java.util.List.of();
        }
    }

    @Override
    public java.util.List<Integer> articulosParaFoto(long clienteId, String texto, java.util.List<String> textosDelBot) {
        try {
            for (String candidato : LecturaDeCompra.candidatosDeCodigo(texto)) {
                List<ArticuloParaPedido> o = leerOpcionesPorCodigo(candidato);
                if (!o.isEmpty()) {
                    log.info("WhatsApp cliente {}: FOTO elegida por el código escrito «{}» → artículo {}", clienteId, candidato, o.get(0).id());
                    return java.util.List.of(o.get(0).id());
                }
            }
            String porNombre = LecturaDeCompra.codigoDeLoMostrado(texto, textosDelBot);
            if (porNombre != null) {
                List<ArticuloParaPedido> o = leerOpcionesPorCodigo(porNombre);
                if (!o.isEmpty()) {
                    log.info("WhatsApp cliente {}: FOTO elegida por el nombre que nombró y ya se le mostró (código {}) → artículo {}", clienteId, porNombre, o.get(0).id());
                    return java.util.List.of(o.get(0).id());
                }
            }
            // R64: «la foto de la 3», «fotos de la 1 y la 4»: el número es el de la lista que tiene a la vista, igual que «quiero la 3».
            Optional<java.util.List<Integer>> deLaLista = fotosDeLaLista(clienteId, texto, textosDelBot);
            if (deLaLista.isPresent()) {
                return deLaLista.get();
            }
            ConfirmacionPendiente c = confirmacionPendiente.get(clienteId);
            if (c != null) {
                log.info("WhatsApp cliente {}: FOTO elegida por su «¿Es este?» pendiente → artículo {}", clienteId, c.articulo().id());
                return java.util.List.of(c.articulo().id());
            }
            // QA 2026-12-11: «mándame la foto» mandaba el único artículo que aparecía en TODO el historial (aunque lo vio hace rato).
            // Ahora solo cuenta lo que trae el ÚLTIMO mensaje del bot; si no, se le pregunta de cuál quiere la foto.
            List<String> ultimoMensajeDelBot = textosDelBot.isEmpty()
                    ? List.<String>of() : List.of(textosDelBot.get(textosDelBot.size() - 1));
            List<String> codigos = LecturaDeCompra.articulosMostrados(ultimoMensajeDelBot).stream()
                    .map(m -> m.codigo().toUpperCase(java.util.Locale.ROOT)).distinct().toList();
            log.info("WhatsApp cliente {}: FOTO sin código escrito ni confirmación; artículos que ya vio el cliente: {} (textos del bot revisados: {})", clienteId, codigos, textosDelBot.size());
            if (codigos.size() == 1) {
                List<ArticuloParaPedido> o = leerOpcionesPorCodigo(codigos.get(0));
                if (!o.isEmpty()) {
                    log.info("WhatsApp cliente {}: FOTO elegida por el único artículo que ya vio (código {}) → artículo {}", clienteId, codigos.get(0), o.get(0).id());
                    return java.util.List.of(o.get(0).id());
                }
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo saber de qué artículo quería la foto ({})", clienteId, e.toString());
        }
        return java.util.List.of();
    }

    /**
     * R64: los artículos de la lista a la vista que pidió en foto, por su número («la foto de la 3») o por su nombre («foto de la bolsa guess»).
     * La lista es la que espera su elección o, si ya no espera ninguna, la última numerada que le mandó el bot. Presente y vacía = dijo un número
     * que no está en la lista (se le pregunta de cuál); vacío = no habló de la lista (sigue lo de siempre).
     */
    private Optional<java.util.List<Integer>> fotosDeLaLista(long clienteId, String texto, java.util.List<String> textosDelBot) {
        EleccionPendiente enLista = eleccionPendiente.get(clienteId);
        java.util.List<Integer> lugares = LecturaConListaALaVista.lugaresParaLaFoto(texto);
        if (lugares.isEmpty()) {
            int porNombre = enLista == null ? -1 : LecturaDeCompra.eleccionPorNombre(texto, enLista.opciones().stream().map(ArticuloParaPedido::nombre).toList());
            if (porNombre < 0) {
                return Optional.empty();
            }
            int id = enLista.opciones().get(porNombre).id();
            log.info("WhatsApp cliente {}: FOTO elegida por el nombre de una opción de la lista a la vista → artículo {}", clienteId, id);
            return Optional.of(java.util.List.of(id));
        }
        java.util.List<Integer> ids = new ArrayList<>();
        if (enLista != null) {
            enLista.opciones().forEach(o -> ids.add(o.id()));
        } else {
            for (int k = textosDelBot.size() - 1; k >= 0 && ids.isEmpty(); k--) {
                for (LecturaDeCompra.EnLaLista renglon : LecturaDeCompra.renglonesNumerados(textosDelBot.get(k))) {
                    List<ArticuloParaPedido> o = leerOpcionesPorCodigo(renglon.codigo());
                    ArticuloParaPedido a = o.size() == 1 ? o.get(0) : o.isEmpty() ? null : unaSolaOpcion(renglon.detalle(), o);
                    ids.add(a == null ? null : a.id());
                }
            }
            if (ids.isEmpty()) {
                return Optional.empty();   // no ha visto ninguna lista: el número no es de aquí
            }
        }
        java.util.List<Integer> pedidas = lugares.stream().filter(n -> n >= 1 && n <= ids.size()).map(n -> ids.get(n - 1))
                .filter(java.util.Objects::nonNull).distinct().limit(LecturaConListaALaVista.MAXIMO_DE_FOTOS).toList();
        log.info("WhatsApp cliente {}: guardian=FOTO_POR_NUMERO pidió la foto de {} de la lista → artículos {}", clienteId, lugares, pedidas);
        return Optional.of(pedidas);
    }

    @Override
    public Double precioDeCampanaVisible(long clienteId, int articuloId) {
        try {
            Optional<ArticuloParaPedido> a = leerArticulo(articuloId);
            return a.isEmpty() ? null : campanaParaMostrar(preciosDe(clienteId), a.get(), false);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** El precio de un artículo tal como se le muestra a este cliente (misma regla en todo el bot). */
    private String precioTexto(Optional<PreciosDeCampana> pc, ArticuloParaPedido a) {
        return TextosDePedido.precioMostrado(a.precioBase(), precioQueSeCobra(pc, a));
    }

    @Override
    public String unificarPrecios(long clienteId, String texto) {
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        return LecturaDeCompra.reescribirRenglonesDeArticulo(texto, (codigo, renglon) -> {
            try {
                List<ArticuloParaPedido> opciones = leerOpcionesPorCodigo(codigo);
                if (opciones.isEmpty() || !opciones.get(0).seOfrece()) {
                    return null;
                }
                ArticuloParaPedido elegido = opciones.get(0);
                if (opciones.size() > 1) {
                    // varios artículos con el mismo código (colores, tallas): el renglón es del que lleva ESE nombre; si no se
                    // reconoce, se deja lo que escribió la IA (nunca se le pone el nombre de otro artículo).
                    String escrito = renglon.replaceAll("^[^*]*\\*([^*]+)\\*.*$", "$1").trim();
                    elegido = opciones.stream().filter(o -> o.nombre() != null && o.nombre().trim().equalsIgnoreCase(escrito))
                            .findFirst().orElse(null);
                    if (elegido == null || !elegido.seOfrece()) {
                        return null;
                    }
                }
                final ArticuloParaPedido a = elegido;
                boolean mismoPrecio = opciones.stream().allMatch(o -> Math.abs(o.precioACobrar() - a.precioACobrar()) < 0.005);
                // Solo cuando hay algo que cuidar: el artículo es de la campaña vigente o se vende con descuento propio.
                boolean deLaCampana = pc.map(p -> p.esDeLaCampana(codigo)).orElse(false);
                if (!mismoPrecio || !(deLaCampana || a.conDescuento())) {
                    return null;
                }
                return "• *" + TextosDePedido.producto(limpiar(a.nombre(), MAX_NOMBRE)) + "* (código de barras: " + codigo + "): " + precioTexto(pc, a);
            } catch (RuntimeException e) {
                return null;
            }
        });
    }

    @Override
    public String sinAnotacionesFalsasDeLaIa(long clienteId, String texto) {
        DatosDelPedido d = datosVigentes(clienteId);
        if (texto == null || d == null) {
            return texto;
        }
        String limpio = PreguntasDeDatos.sinAnotacionesFalsas(texto);
        if (limpio.equals(texto.trim())) {
            return texto;
        }
        PasoDeDatos paso = d.esperando() != null ? d.esperando() : d.siguientePaso();
        log.info("WhatsApp cliente {}: guardian=ANOTACION_FALSA_DE_LA_IA la IA dijo que anotó un dato que el sistema no guardó; se quitó y se retoma el paso {}",
                clienteId, paso);
        if (paso == null) {
            return limpio.isBlank() ? TextosDePedido.seguimosConLoQueFalta() : limpio;
        }
        datos.put(clienteId, d.esperandoA(paso, reloj.instant()));
        String pregunta = PreguntasDeDatos.pregunta(paso, d, lugaresParaElegir());
        return limpio.isBlank() ? pregunta : limpio + "\n\n" + pregunta;
    }

    @Override
    public String sinCantidadesOfrecidasPorLaIa(long clienteId, String texto) {
        ConfirmacionPendiente c = confirmacionPendiente.get(clienteId);
        if (texto == null || c == null || c.cantidad() == null) {
            return texto;
        }
        String limpio = LecturaDeCompra.sinOfertasDeOtraCantidad(texto, c.cantidad());
        if (limpio.equals(texto)) {
            return texto;
        }
        log.info("WhatsApp cliente {}: guardian=CANTIDAD_OFRECIDA_POR_LA_IA la IA ofreció otra cantidad del artículo {} con {} pendiente; se quitó "
                + "su oferta y se recuerda la cantidad pendiente", clienteId, c.articulo().id(), c.cantidad());
        String recordatorio = TextosDePedido.pendienteConCantidad(limpiar(c.articulo().nombre(), MAX_NOMBRE), c.cantidad());
        return limpio.isBlank() ? recordatorio : limpio + "\n" + recordatorio;
    }

    @Override
    public String reemplazarCarritoDeLaIa(long clienteId, String texto) {
        if (texto == null) {
            return null;
        }
        try {
            String t = java.text.Normalizer.normalize(texto.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
            // Un renglón de artículo con precio: lleva «código de barras», «×» o empieza con viñeta, y un «$».
            boolean hayRenglones = java.util.Arrays.stream(texto.split("\\n")).anyMatch(l -> l.contains("$")
                    && (l.toLowerCase(java.util.Locale.ROOT).contains("barras") || l.contains("×") || l.trim().startsWith("•")
                    || l.trim().startsWith("-") || l.trim().startsWith("*")));
            boolean esResumen = t.contains("llevas") || t.contains("elegiste") || t.contains("es todo") || t.contains("quieres algo mas")
                    || t.contains("resumen") || t.contains("actualizado") || t.contains("tu pedido") || t.contains("tu carrito");
            if (hayRenglones && ventasEnCurso.lineas(clienteId).isEmpty() && !carritoMostrado.containsKey(clienteId)
                    && (t.contains("tu carrito") || t.contains("llevas") || t.contains("queda asi") || t.contains("agregare")
                    || t.contains("agregue") || t.contains("tienes en tu") || t.contains("elegiste"))) {
                // El sistema NO tiene nada en su venta: un «carrito» con artículos es invento de la IA (suele sacarlo de un pedido anterior).
                log.info("WhatsApp cliente {}: la IA mostró un carrito pero la venta en curso está vacía; se contesta con el carrito real", clienteId);
                return TextosDePedido.carrito(java.util.List.of(), 0);
            }
            if (!hayRenglones || !esResumen || ventasEnCurso.lineas(clienteId).isEmpty()) {
                return texto;
            }
            // Solo se reemplaza lo que de verdad es un resumen DEL CARRITO: si los renglones con precio no mencionan nada de lo que el cliente
            // lleva (es una lista de artículos del catálogo, p. ej. «¿tienes juguetes?»), se deja la respuesta de la IA tal cual.
            if (!mencionaAlgoDelCarrito(clienteId, texto)) {
                return texto;
            }
            if (carritoMostrado.containsKey(clienteId)) {
                // Ya vio su carrito y el sistema lleva sus datos: la IA no escribe resúmenes; sale el carrito del sistema (piezas, precios y total reales).
                log.info("WhatsApp cliente {}: la IA redactó un resumen en la fase de datos; se reemplaza por el carrito del sistema", clienteId);
                return resumenDelCarrito(clienteId).texto();
            }
            boolean preguntaSiEsTodo = t.contains("es todo") && (t.contains("responde si") || t.contains("seguir con tus datos")
                    || t.contains("quitar"));
            log.info("WhatsApp cliente {}: la IA redactó su propio resumen del carrito; se reemplaza por el del sistema", clienteId);
            if (preguntaSiEsTodo) {
                return resumenDelCarrito(clienteId).texto();
            }
            Optional<String> sinStock = depurarCarrito(clienteId);
            return sinStock.map(av -> av + "\n\n").orElse("") + TextosDePedido.llevasYAlgoMas(resumenConTotal(clienteId));
        } catch (RuntimeException e) {
            return texto;
        }
    }

    /** ¿Algún renglón con precio del texto nombra (por código de barras o por nombre) un artículo que el cliente lleva en su venta en curso? */
    private boolean mencionaAlgoDelCarrito(long clienteId, String texto) {
        String t = TextosDePedido.clave(texto);
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
            if (a.isEmpty()) {
                continue;
            }
            String codigo = a.get().codigoBarras();
            if (codigo != null && !codigo.isBlank() && texto.toLowerCase(java.util.Locale.ROOT).contains(codigo.toLowerCase(java.util.Locale.ROOT))) {
                return true;
            }
            String nombre = TextosDePedido.clave(a.get().nombre());
            if (!nombre.isBlank() && t.contains(nombre)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean puedePedirDatos(long clienteId) {
        return hayResumenEsperando(clienteId) || carritoMostrado.containsKey(clienteId);
    }

    @Override
    public Optional<RespuestaDePedido> preguntarSiQuiereAlgoMas(long clienteId) {
        try {
            Optional<String> sinStock = depurarCarrito(clienteId);
            if (ventasEnCurso.lineas(clienteId).isEmpty()) {
                return sinStock.map(av -> new RespuestaDePedido(av, false));
            }
            return Optional.of(new RespuestaDePedido(sinStock.map(av -> av + "\n\n").orElse("")
                    + TextosDePedido.llevasYAlgoMas(resumenConTotal(clienteId)), false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo armar el «¿algo más?» ({})", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * R24: el cliente confirmó un artículo. El modelo solo dijo cuál (ref) y cuántas piezas; aquí se decide si existe, si se
     * ofrece y si alcanza. NO se descuenta stock: eso pasa solo al crear el Apartado, que vuelve a validar todo.
     */
    @Override
    public RespuestaDePedido agregarArticulo(long clienteId, LineaSolicitada pedida) {
        if (pedida == null || pedida.articuloId() == null || pedida.cantidad() == null
                || pedida.cantidad() < 1 || pedida.cantidad() > ValidadorDeSolicitud.MAX_CANTIDAD) {
            return new RespuestaDePedido(TextosDePedido.articuloNoEncontrado(), false);
        }
        Optional<ArticuloParaPedido> articulo = leerArticulo(pedida.articuloId());
        if (articulo.isEmpty() || articulo.get().esCatalogoInterno() || articulo.get().precioACobrar() <= 0) {
            return new RespuestaDePedido(TextosDePedido.articuloNoEncontrado(), false);
        }
        Optional<ArticuloParaPedido> segunNombre = articuloSegunNombre(clienteId, pedida, articulo.get());
        if (segunNombre.isEmpty()) {
            // La «ref» no es el artículo del que hablaban y el nombre tampoco lo aclara: no se agrega nada que el cliente no pidió.
            return new RespuestaDePedido(TextosDePedido.articuloConfundido(), false);
        }
        ArticuloParaPedido a = segunNombre.get();
        if (!a.habilitado() || !a.tieneImagen() || a.stock() < pedida.cantidad()) {
            return new RespuestaDePedido(TextosDePedido.noDisponible(a.nombre(), a.seOfrece()), false);
        }
        List<LineaEnCurso> actuales = ventasEnCurso.lineas(clienteId);
        boolean yaEstaba = actuales.stream().anyMatch(l -> l.articuloId() == a.id());
        if (!yaEstaba && actuales.size() >= ValidadorDeSolicitud.MAX_LINEAS) {
            return new RespuestaDePedido(TextosDePedido.demasiadosArticulos(ValidadorDeSolicitud.MAX_LINEAS), false);
        }
        ventasEnCurso.guardarLinea(clienteId, a.id(), pedida.cantidad(), reloj.instant());
        soltarCarritoMostrado(clienteId);
        borradores.descartar(clienteId);   // el carrito cambió: el resumen anterior ya no vale
        pausarDatos(clienteId);
        // Ronda QA 2026-12-09: lo que pidió ya entró al carrito: sus piezas ya se usaron y lo que se le proponía de uno en uno ya terminó.
        piezasDichas.remove(clienteId);
        unoPorUno.remove(clienteId);
        log.info("WhatsApp cliente {}: artículo {} x{} guardado en su venta en curso (sin descontar stock)", clienteId, a.id(), pedida.cantidad());
        return conSiguienteDeLaCola(clienteId, new RespuestaDePedido(TextosDePedido.articuloAgregado(
                TextosDePedido.producto(limpiar(a.nombre(), MAX_NOMBRE)), pedida.cantidad(), resumenConTotal(clienteId)), false));
    }

    /**
     * El nombre gana al número: si el nombre que dijo el modelo es el de la «ref», esa es. Si no (se confundió de renglón, p. ej. con una
     * hermana: «Bolsa cereza mano» vs «Bolsa cereza crossbody»), se busca ese NOMBRE en el catálogo: si lo que dijo lo cumple UN solo
     * artículo que se ofrece, es ese; si no hay ninguno o hay varios, se descarta (vacío) y el bot pide aclarar. Nunca se cobra el vecino.
     */
    private Optional<ArticuloParaPedido> articuloSegunNombre(long clienteId, LineaSolicitada pedida, ArticuloParaPedido porRef) {
        if (pedida.coincideCon(porRef.nombre())) {
            return Optional.of(porRef);
        }
        log.warn("WhatsApp cliente {}: la ref {} ({}) no coincide con el nombre que dijo el modelo ({}); se busca por nombre", clienteId, porRef.id(),
                limpiar(porRef.nombre(), MAX_NOMBRE), limpiar(pedida.nombre(), MAX_NOMBRE));
        try {
            List<ArticuloParaPedido> cumplen = catalogo.buscarPorNombre(pedida.nombre(), 6).stream()
                    .filter(o -> o.seOfrece() && !o.esCatalogoInterno() && o.precioACobrar() > 0 && pedida.coincideCon(o.nombre())).toList();
            if (cumplen.size() == 1) {
                log.info("WhatsApp cliente {}: ref {} corregida por nombre a la {} ({})", clienteId, porRef.id(), cumplen.get(0).id(),
                        limpiar(cumplen.get(0).nombre(), MAX_NOMBRE));
                return Optional.of(cumplen.get(0));
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la búsqueda por nombre para corregir la ref ({})", clienteId, e.toString());
        }
        return Optional.empty();
    }

    private Optional<RespuestaDePedido> variosPorNombre(long clienteId, String texto) {
        if (LecturaDeCompra.mencionaUnPrecio(texto)) {
            return Optional.empty();   // O2: con un precio de por medio no se confirman varios de golpe (el precio no se cambia; ver siDijoUnPrecio)
        }
        var terminos = com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.variosTerminos(texto);
        if (terminos.size() < 2 || terminos.size() > 4) {
            return Optional.empty();
        }
        List<ArticuloParaPedido> unoPorTermino = new java.util.ArrayList<>();
        for (var t : terminos) {
            List<ArticuloParaPedido> m = catalogo.buscarPorNombre(t.texto(), 4).stream().filter(ArticuloParaPedido::seOfrece).toList();
            if (m.size() != 1 || unoPorTermino.stream().anyMatch(x -> x.id() == m.get(0).id())) {
                return Optional.empty();   // dudoso o repetido: no se adivina, sigue la lectura normal
            }
            unoPorTermino.add(m.get(0));
        }
        borradores.descartar(clienteId);
        List<PorSeguir> resto = new java.util.ArrayList<>();
        for (int i = 1; i < unoPorTermino.size(); i++) {
            resto.add(new PorSeguir(unoPorTermino.get(i).id(), terminos.get(i).cantidad()));
        }
        colaPorNombre.put(clienteId, new ColaPorNombre(resto));
        log.info("WhatsApp cliente {}: pidió {} artículos por nombre en un mensaje; se confirman uno por uno", clienteId, unoPorTermino.size());
        RespuestaDePedido primero = conArticuloElegido(clienteId, unoPorTermino.get(0), terminos.get(0).cantidad());
        return Optional.of(new RespuestaDePedido("Veo que pides " + unoPorTermino.size() + " artículos 💖 Los confirmo uno por uno para no equivocarme.\n\n"
                + primero.texto(), primero.requiereAtencion()));
    }

    /** Si quedaban artículos de un mensaje con varios, tras agregar uno se pasa al siguiente («¿Es este?»). */
    private RespuestaDePedido conSiguienteDeLaCola(long clienteId, RespuestaDePedido base) {
        ColaPorNombre cola = colaPorNombre.get(clienteId);
        colaPorNombre.remove(clienteId);
        if (cola == null || cola.siguientes() == null || cola.siguientes().isEmpty()) {
            return base;
        }
        PorSeguir sig = cola.siguientes().get(0);
        Optional<ArticuloParaPedido> a = leerArticulo(sig.articuloId());
        if (a.isEmpty() || !a.get().seOfrece()) {
            return base;
        }
        if (cola.siguientes().size() > 1) {
            colaPorNombre.put(clienteId, new ColaPorNombre(cola.siguientes().subList(1, cola.siguientes().size())));
        }
        RespuestaDePedido siguiente = conArticuloElegido(clienteId, a.get(), sig.cantidad());
        return new RespuestaDePedido(base.texto() + "\n\nSigamos con el otro que pediste 💖\n" + siguiente.texto(), siguiente.requiereAtencion());
    }

    /** La compra vive 12 h sin movimiento; después de eso empieza de cero. */
    static final java.time.Duration VIDA_DE_LA_COMPRA = java.time.Duration.ofHours(12);
    /** Si el cliente regresa después de este rato, se revalida su carrito (stock, existencia, campaña de hoy). */
    static final java.time.Duration RATO_PARA_REVALIDAR = java.time.Duration.ofMinutes(30);

    @Override
    public Optional<RespuestaDePedido> alRetomar(long clienteId) {
        try {
            Instant ahora = reloj.instant();
            String previo = ultimoMovimiento.get(clienteId);
            long inactivo = -1;
            if (previo != null) {
                try {
                    inactivo = ahora.toEpochMilli() - Long.parseLong(previo);
                } catch (NumberFormatException e) {
                    inactivo = -1;
                }
            }
            if (inactivo >= VIDA_DE_LA_COMPRA.toMillis()) {
                log.info("WhatsApp cliente {}: su compra llevaba más de 12 h sin moverse; empieza de cero", clienteId);
                ventasEnCurso.vaciar(clienteId);
                estadoDeCompra.borrarTodo(clienteId);
                ultimoMovimiento.put(clienteId, String.valueOf(ahora.toEpochMilli()));
                return Optional.empty();
            }
            ultimoMovimiento.put(clienteId, String.valueOf(ahora.toEpochMilli()));
            if (inactivo >= RATO_PARA_REVALIDAR.toMillis()) {
                // Lo que el sistema estaba esperando (confirmar, elegir una opción, la cantidad) caduca con el mismo rato: un «sí» o un «2»
                // 40 minutos después ya no contesta aquello. El carrito NO se toca aquí: se conserva hasta las 12 h.
                boolean habiaEspera = confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                        || articuloEsperandoCantidad.containsKey(clienteId) || quitarPendiente.containsKey(clienteId);
                confirmacionPendiente.remove(clienteId);
                precioOPiezas.remove(clienteId);
                ofertaDeStock.remove(clienteId);
                quitarPendiente.remove(clienteId);
                eleccionPendiente.remove(clienteId);
                soltarEsperaDeCantidad(clienteId);
                colaPorNombre.remove(clienteId);
                ultimaBusqueda.remove(clienteId);
                reintentosDeConfirmacion.remove(clienteId);
                reintentosDeEleccion.remove(clienteId);
                // Ronda QA 2026-12-09: las piezas que dijo, el «¿Estás buscando…?» y el «uno por uno» caducan con el mismo rato.
                piezasDichas.remove(clienteId);
                busquedaDudosa.remove(clienteId);
                unoPorUno.remove(clienteId);
                if (habiaEspera) {
                    log.info("WhatsApp cliente {}: regresó tras más de 30 min; lo que el sistema esperaba (confirmación/elección/cantidad) caducó", clienteId);
                }
            }
            if (inactivo >= RATO_PARA_REVALIDAR.toMillis() && !ventasEnCurso.lineas(clienteId).isEmpty()) {
                // Regresó: la campaña pudo haber terminado y el stock cambiar. Los precios se vuelven a calcular con lo de HOY.
                preciosCalculados.remove(clienteId);
                metaConsultada.remove(clienteId);
                soltarCarritoMostrado(clienteId);
                borradores.descartar(clienteId);
                Optional<String> aviso = depurarCarrito(clienteId);
                if (aviso.isPresent()) {
                    log.info("WhatsApp cliente {}: al retomar, su carrito cambió por stock/existencia; se le avisa", clienteId);
                    return Optional.of(resumenDelCarritoCon(clienteId, aviso.get()));
                }
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo revisar si retoma su compra ({})", clienteId, e.toString());
        }
        return Optional.empty();
    }

    @Override
    public RespuestaDePedido confirmarArticuloDeLaIa(long clienteId, LineaSolicitada pedida) {
        if (pedida == null || pedida.articuloId() == null) {
            return new RespuestaDePedido(TextosDePedido.articuloNoEncontrado(), false);
        }
        Optional<ArticuloParaPedido> articulo = leerArticulo(pedida.articuloId());
        if (articulo.isEmpty() || articulo.get().esCatalogoInterno() || articulo.get().precioACobrar() <= 0) {
            return new RespuestaDePedido(TextosDePedido.articuloNoEncontrado(), false);
        }
        Optional<ArticuloParaPedido> segunNombre = articuloSegunNombre(clienteId, pedida, articulo.get());
        if (segunNombre.isEmpty()) {
            return new RespuestaDePedido(TextosDePedido.articuloConfundido(), false);
        }
        borradores.descartar(clienteId);   // se está eligiendo un artículo: un resumen viejo ya no vale
        unoPorUno.remove(clienteId);       // la IA propuso otro: lo que se enseñaba de uno en uno ya no sigue
        Integer cantidad = pedida.cantidad() != null && pedida.cantidad() >= 1 && pedida.cantidad() <= ValidadorDeSolicitud.MAX_CANTIDAD
                ? pedida.cantidad() : null;
        log.info("WhatsApp cliente {}: guardian=ARTICULO_DE_LA_IA el artículo {} pasa por «¿Es este?» antes de entrar al carrito", clienteId, segunNombre.get().id());
        return conArticuloElegido(clienteId, segunNombre.get(), cantidad);
    }

    /**
     * O2 (2026-12-03): la cantidad que escribió la IA en ##ARTICULO## se revisa contra lo que DIJO el cliente: si su número era un precio
     * («dame la moto caja a $10» → la IA ponía 10 piezas), si dijo «ya» o una cantidad que no sirve («0», «-3», «un montón»), esa cantidad no
     * vale y se pregunta. Si dijo un precio, el de la tienda no se cambia ({@link #siDijoUnPrecio}).
     */
    @Override
    public RespuestaDePedido confirmarArticuloDeLaIa(long clienteId, LineaSolicitada pedida, String textoDelCliente) {
        if (pedida == null || pedida.articuloId() == null) {
            return new RespuestaDePedido(TextosDePedido.articuloNoEncontrado(), false);
        }
        Optional<ArticuloParaPedido> articulo = leerArticulo(pedida.articuloId());
        if (articulo.isEmpty() || articulo.get().esCatalogoInterno() || articulo.get().precioACobrar() <= 0) {
            return new RespuestaDePedido(TextosDePedido.articuloNoEncontrado(), false);
        }
        Optional<ArticuloParaPedido> segunNombre = articuloSegunNombre(clienteId, pedida, articulo.get());
        if (segunNombre.isEmpty()) {
            return new RespuestaDePedido(TextosDePedido.articuloConfundido(), false);
        }
        borradores.descartar(clienteId);   // se está eligiendo un artículo: un resumen viejo ya no vale
        unoPorUno.remove(clienteId);       // la IA propuso otro: lo que se enseñaba de uno en uno ya no sigue
        ArticuloParaPedido a = segunNombre.get();
        String texto = textoDelCliente == null ? "" : textoDelCliente;
        // Más del tope («quiero mil») sí pasa: conArticuloElegido avisa «no contamos con esa cantidad» y confirma sin cantidad.
        Integer cantidad = pedida.cantidad() != null && pedida.cantidad() >= 1 ? pedida.cantidad() : null;
        boolean cantidadQueNoSirve = LecturaDeCompra.cantidadNoValida(texto);
        if (cantidad != null && (LecturaDeCompra.esSoloYa(texto) || cantidadQueNoSirve
                || (LecturaDeCompra.preciosMencionados(texto).contains(cantidad.doubleValue())
                && !cantidad.equals(LecturaDeCompra.piezasConElArticulo(texto, null))))) {   // R2-A: la misma lectura de «N <artículo>»
            log.info("WhatsApp cliente {}: guardian=CANTIDAD_DE_LA_IA la IA puso {} pieza(s) del artículo {} pero el cliente no dijo esa cantidad; "
                    + "se le pregunta", clienteId, cantidad, a.id());
            cantidad = null;
        }
        // O3 (caso 1): «otra más», «quiero 3 más»: son piezas DE MÁS sobre las que ya lleva de este artículo (el carrito guarda el total). Lo
        // cuenta el sistema con su carrito, no la IA; si pasa de las que hay, conArticuloElegido se lo dice («ya llevas todas» / «solo tengo N»).
        Integer deMas = LecturaDeCompra.piezasDeMas(texto);
        if (deMas != null && !LecturaDeCompra.mencionaUnPrecio(texto)) {
            int total = piezasEnElCarrito(clienteId, a.id()) + deMas;
            if (cantidad == null || cantidad != total) {
                log.info("WhatsApp cliente {}: guardian=CANTIDAD_DE_LA_IA pidió {} más del artículo {}; se propone el total {} (la IA puso {})",
                        clienteId, deMas, a.id(), total, cantidad);
            }
            cantidad = total;
        }
        // Ronda QA 2026-12-09 (B): la IA no puso cantidad, pero el cliente ya la había dicho al pedir ESO («quiero 1 carro de niño» → lista de la
        // IA → «quiero ese carro»): la conserva el sistema y no se le vuelve a preguntar. Nunca con un precio, «ya» o una cantidad que no sirve.
        if (cantidad == null && deMas == null && !cantidadQueNoSirve && !LecturaDeCompra.esSoloYa(texto) && !LecturaDeCompra.mencionaUnPrecio(texto)) {
            cantidad = piezasDichasPara(clienteId, a);
        }
        Optional<RespuestaDePedido> porPrecio = siDijoUnPrecio(clienteId, a, cantidad, texto, true);
        if (porPrecio.isPresent()) {
            return porPrecio.get();
        }
        log.info("WhatsApp cliente {}: guardian=ARTICULO_DE_LA_IA el artículo {} pasa por «¿Es este?» antes de entrar al carrito", clienteId, a.id());
        return conAvisoDeCantidadInvalida(cantidadQueNoSirve && a.seOfrece(),
                conArticuloElegido(clienteId, a, cantidad, PiezasSinArticulo.loDiceTalCual(texto, a.nombre())));
    }

    /** «quiero cien cecy» con «moto caja» esperando: sobra un nombre de 4+ letras que no se parece al artículo. */
    private static boolean nombraOtroArticulo(String texto, ArticuloParaPedido a) {
        String nombrado = com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(texto).texto()
                .replaceAll("\\bmil\\b", " ").trim();
        // Muletillas que no nombran nada: «quiero 2 más de esas», «entonces quiero 8», «3 de esos».
        nombrado = java.util.Arrays.stream(nombrado.split("\\s+"))
                .filter(w -> !java.util.Set.of("mas", "esa", "esas", "ese", "esos", "este", "estos", "esta", "estas", "entonces", "pues", "mejor",
                        "ahora", "otra", "otro", "otras", "otros", "igual", "tambien", "ademas", "piezas", "pieza", "ahi", "aqui").contains(w))
                .collect(java.util.stream.Collectors.joining(" ")).trim();
        return nombrado.length() >= 4
                && com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.puntaje(nombrado, a.nombre()) < 1.0;
    }

    /** «pásame el cross body rojo» con la Guess esperando su «sí»: nombra OTRO artículo (el rojo es de ese, no de la Guess). */
    private static boolean nombraOtroArticuloConColor(String texto, String nombreEsperando) {
        if (!(LecturaDeCompra.quiereComprar(texto) || LecturaDeCompra.pideConVerbo(texto)) || mencionaElArticulo(TextosDePedido.clave(texto), nombreEsperando)) {
            return false;
        }
        java.util.List<String> colores = LecturaDeCompra.coloresEnElTexto(texto);
        StringBuilder sinColores = new StringBuilder();
        for (String palabra : texto.split("\\s+")) {
            if (!colores.contains(TextosDePedido.clave(palabra))) {
                sinColores.append(palabra).append(' ');
            }
        }
        return !com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(sinColores.toString().trim()).texto().isBlank();
    }

    /** ¿El texto (ya normalizado) nombra alguna palabra de 4+ letras del artículo? */
    private static boolean mencionaElArticulo(String claro, String nombre) {
        for (String w : TextosDePedido.clave(nombre).split(" ")) {
            if (w.length() >= 4 && (" " + claro + " ").contains(" " + w + " ")) {
                return true;
            }
        }
        return false;
    }

    /** O2 (E03): antepone «la cantidad debe ser un número entero de 1 o más» cuando el cliente escribió una cantidad que no sirve. */
    private static RespuestaDePedido conAvisoDeCantidadInvalida(boolean avisar, RespuestaDePedido r) {
        return avisar ? new RespuestaDePedido(TextosDePedido.cantidadInvalida() + "\n\n" + r.texto(), r.requiereAtencion(), r.borradorPendiente()) : r;
    }

    @Override
    public RespuestaDePedido vaciarVenta(long clienteId) {
        boolean habia = hayVentaEnProgreso(clienteId);
        ventasEnCurso.vaciar(clienteId);
        soltarCarritoMostrado(clienteId);
        soltarEsperaDeCantidad(clienteId);
        eleccionPendiente.remove(clienteId);
        confirmacionPendiente.remove(clienteId);
        precioOPiezas.remove(clienteId);
        ofertaDeStock.remove(clienteId);
        quitarPendiente.remove(clienteId);
        reintentosDeConfirmacion.remove(clienteId);
        colaPorNombre.remove(clienteId);
        piezasDichas.remove(clienteId);
        busquedaDudosa.remove(clienteId);
        unoPorUno.remove(clienteId);
        irPagandoElegido.remove(clienteId);
        preciosCalculados.remove(clienteId);
        datos.remove(clienteId);
        ofertaAnterior.remove(clienteId);
        identidades.remove(clienteId);   // R35: empezar de nuevo también olvida el nombre y quién recibe
        borradores.descartar(clienteId);
        // O2 (#8): si no llevaba nada, no se dice «quité todo» (la IA a veces escribía ##VACIAR## en un «es todo» con el carrito vacío).
        return new RespuestaDePedido(habia ? TextosDePedido.ventaVaciada() : TextosDePedido.nadaQueVaciar(), false);
    }

    /**
     * O2 (#9, E11 t11): «cancela todo», «ya no quiero comprar». La compra en curso (carrito, «¿Es este?», cantidad o elección esperando,
     * datos a medias) se vacía y se confirma; NUNCA se pide un número de pedido para eso. Sin compra en curso ni pedido hecho por aquí, se le
     * dice que no hay nada que cancelar. Vacío (lo atiende la IA, que pide el número) si habla de un pedido ya hecho y sí tiene uno.
     */
    @Override
    public Optional<RespuestaDePedido> alCancelarLaCompra(long clienteId, String telefonoWhatsapp, String texto) {
        boolean cancela = LecturaDeCompra.cancelaLaCompra(texto);
        if (!cancela && !LecturaDeCompra.yaNoQuiereComprar(texto)) {
            return Optional.empty();
        }
        try {
            boolean enCurso = hayVentaEnProgreso(clienteId);
            int abiertos = contarAbiertos(telefonoWhatsapp);
            boolean hayPedidoHecho = abiertos > 0 || ultimoPedido.containsKey(clienteId);
            if (enCurso && (!LecturaDeCompra.mencionaUnPedidoHecho(texto) || !hayPedidoHecho)) {
                vaciarVenta(clienteId);
                log.info("WhatsApp cliente {}: guardian=CANCELO_LA_COMPRA pidió cancelar; se vació su compra en curso (pedidos abiertos: {})", clienteId, abiertos);
                return Optional.of(new RespuestaDePedido(TextosDePedido.compraCancelada(hayPedidoHecho), false));
            }
            if (!enCurso && cancela && !hayPedidoHecho) {
                log.info("WhatsApp cliente {}: guardian=NADA_QUE_CANCELAR pidió cancelar sin compra en curso ni pedido hecho", clienteId);
                return Optional.of(new RespuestaDePedido(TextosDePedido.nadaQueCancelar(), false));
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo revisar su compra para cancelarla ({}); sigue el flujo normal", clienteId, e.toString());
        }
        return Optional.empty();
    }

    /**
     * O2 (#9): la IA escribió ##CANCELAR## sin número. Si el cliente no tiene ningún pedido hecho por aquí, no se le pide un número que no
     * existe: se vacía su compra en curso (o se le dice que no hay nada que cancelar). Con un número, o con pedidos hechos, sigue lo de siempre.
     */
    @Override
    public RespuestaDePedido solicitarCancelacion(long clienteId, String telefonoWhatsapp, String nombrePerfil, Integer numeroDePedido) {
        if (numeroDePedido == null || numeroDePedido <= 0) {
            try {
                if (contarAbiertos(telefonoWhatsapp) == 0 && !ultimoPedido.containsKey(clienteId)) {
                    if (hayVentaEnProgreso(clienteId)) {
                        vaciarVenta(clienteId);
                        log.info("WhatsApp cliente {}: guardian=CANCELO_LA_COMPRA la IA pidió el número de pedido sin que exista uno; se vació su compra en curso",
                                clienteId);
                        return new RespuestaDePedido(TextosDePedido.compraCancelada(false), false);
                    }
                    log.info("WhatsApp cliente {}: guardian=NADA_QUE_CANCELAR la IA pidió el número de pedido sin que exista uno", clienteId);
                    return new RespuestaDePedido(TextosDePedido.nadaQueCancelar(), false);
                }
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: no se pudo revisar si tiene pedidos para cancelar ({})", clienteId, e.toString());
            }
        }
        return solicitarCancelacion(telefonoWhatsapp, nombrePerfil, numeroDePedido);
    }

    /**
     * O2 (#7, E02 t11): «sí», «me falta algo», «todavía no» como respuesta a «¿Quieres algo más?» ({@code seLePregunto}): quiere seguir
     * comprando, no es «es todo»: se le pregunta qué más quiere. Solo con artículos en el carrito y sin nada más esperando respuesta.
     */
    @Override
    public Optional<RespuestaDePedido> alQuererAlgoMas(long clienteId, String texto, boolean seLePregunto) {
        if (!seLePregunto || !LecturaDeCompra.quiereAlgoMas(texto)) {
            return Optional.empty();
        }
        try {
            if (confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                    || articuloEsperandoCantidad.containsKey(clienteId) || precioOPiezas.containsKey(clienteId)
                    || carritoMostrado.containsKey(clienteId) || hayResumenEsperando(clienteId) || ventasEnCurso.lineas(clienteId).isEmpty()) {
                return Optional.empty();
            }
            log.info("WhatsApp cliente {}: guardian=QUE_MAS_QUIERES contestó que sí a «¿Quieres algo más?»: sigue comprando (no es «es todo»)", clienteId);
            return Optional.of(new RespuestaDePedido(TextosDePedido.queMasQuieres(), false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo revisar su «sí» a «¿algo más?» ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * E04 (2026-12-08): «sí» suelto sin nada pendiente (dijo «no» a «¿Es este?» y luego «sí»). Antes lo contestaba la IA e inventaba
     * «¿cuántas piezas deseas apartar?». Con CUALQUIER cosa esperando respuesta en el estado de la compra no se toca (sigue su flujo).
     */
    @Override
    public Optional<RespuestaDePedido> alAfirmarSinNadaPendiente(long clienteId, String texto, String ultimoDelBot) {
        if (!LecturaDeCompra.esSiSinPreguntaQueLoAcepte(texto, ultimoDelBot)) {
            return Optional.empty();
        }
        try {
            if (hayAlgoPendiente(clienteId)) {
                return Optional.empty();
            }
            log.info("WhatsApp cliente {}: guardian=SI_SIN_NADA_PENDIENTE escribió «sí» sin nada que confirmar; se le pregunta qué quiere", clienteId);
            return Optional.of(new RespuestaDePedido(TextosDePedido.queTeGustariaLlevar(), false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo revisar su «sí» sin nada pendiente ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * E04 t8, t10, t16 (2026-12-08): «no», «nel», «claro que no», «mmm», «ajá»… suelto sin nada pendiente. Antes lo contestaba la IA con una
     * despedida («¡Que tengas un buen día!»). Con algo esperando respuesta o artículos en la venta en curso no se toca («no» puede ser «es todo»).
     */
    @Override
    public Optional<RespuestaDePedido> alNegarSinNadaPendiente(long clienteId, String texto, String ultimoDelBot) {
        if (!LecturaDeCompra.esNoSinPreguntaQueLoAcepte(texto, ultimoDelBot)) {
            return Optional.empty();
        }
        try {
            if (hayAlgoPendiente(clienteId) || !ventasEnCurso.lineas(clienteId).isEmpty()) {
                return Optional.empty();
            }
            olvidarPiezasSinArticulo(clienteId);   // R77: ya no quiere las piezas que había dicho sin artículo
            log.info("WhatsApp cliente {}: guardian=NO_SIN_NADA_PENDIENTE escribió «no»/muletilla sin nada pendiente; texto fijo, sin despedida", clienteId);
            return Optional.of(new RespuestaDePedido(TextosDePedido.estaBienDimeQueBuscas(), false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo revisar su «no» sin nada pendiente ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /** Criterio de «nada pendiente» del E04: cualquier cosa esperando respuesta en el estado de la compra. */
    private boolean hayAlgoPendiente(long clienteId) {
        return confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                || articuloEsperandoCantidad.containsKey(clienteId) || precioOPiezas.containsKey(clienteId)
                || ofertaDeStock.containsKey(clienteId) || quitarPendiente.containsKey(clienteId)
                || colaPorNombre.containsKey(clienteId) || ofertaAnterior.containsKey(clienteId)
                || carritoMostrado.containsKey(clienteId) || identidades.containsKey(clienteId) || datos.containsKey(clienteId)
                || hayResumenEsperando(clienteId);
    }

    // ---- R35: identidad preguntada por el sistema ------------------------------------------------------------------------

    /** La identidad de cada cliente mientras arma su pedido (en memoria, como el carrito mostrado; caduca a las 12 h sin moverse). */
    private final EstadoPorCliente<IdentidadDelPedido> identidades;

    /** Lo que el cliente ELIGIÓ como forma de pago (true = Ir pagando, false = Apartado). El sistema lo recuerda: la IA no lo puede perder. */
    private final EstadoPorCliente<Boolean> irPagandoElegido;
    /** B2/B3: la evaluación de la meta de este carrito (se guarda al aceptar «es todo»; se borra cuando el carrito cambia). */
    private final EstadoPorCliente<PreciosDeCampana> preciosCalculados;
    /** Fase C: lugar, forma de pago, teléfono, correo, nota y privacidad que el sistema ya preguntó. */
    private final EstadoPorCliente<DatosDelPedido> datos;
    /** Fase D: el cliente preguntó si ya cumplió la meta: desde ahí se calcula con su carrito y se le muestran los precios de campaña. */
    private final EstadoPorCliente<Boolean> metaConsultada;
    /** Fase F: si ya se le ofreció usar los datos de su pedido anterior: PREGUNTADO (espera su respuesta), SI o NO. */
    private final EstadoPorCliente<String> ofertaAnterior;

    /** Lee la elección «ir pagando» / «apartado completo» del mensaje del cliente y la guarda; la última que dijo es la que vale. */
    private boolean recordarFormaDePago(long clienteId, String texto) {
        Boolean antes = irPagandoElegido.get(clienteId);
        String t = java.text.Normalizer.normalize(texto.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        boolean ir = t.contains("ir pagando") || t.contains("irpagando") || t.contains("voy pagando") || t.contains("ir abonando")
                || t.contains("pagar poco a poco") || t.contains("por abonos") || t.contains("a abonos");
        boolean apartado = t.contains("apartado completo") || t.contains("pagar completo") || t.contains("el total") || t.contains("apartado");
        Boolean ahora = ir ? Boolean.TRUE : apartado ? Boolean.FALSE : null;
        if (ahora == null) {
            return false;
        }
        irPagandoElegido.put(clienteId, ahora);
        return !ahora.equals(antes == null ? Boolean.FALSE : antes);   // sin elegir antes cuenta como Apartado
    }

    /**
     * B4: cambió la forma de pago y eso mueve el precio de los juguetes de campaña: el resumen que hubiera ya no vale y se le avisa con los
     * precios de ahora. Vacío si la campaña no le afecta (no cumplió la meta o no lleva juguetes de la campaña).
     */
    private Optional<RespuestaDePedido> avisoPorCambioDeFormaDePago(long clienteId) {
        PreciosDeCampana snapshot = preciosCalculados.get(clienteId);
        if (snapshot == null || !snapshot.cumplio()) {
            return Optional.empty();
        }
        boolean afecta = false;
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            afecta |= leerArticulo(l.articuloId()).map(a -> snapshot.menorQue(a.codigoBarras(), a.precioACobrar()) != null).orElse(false);
        }
        if (!afecta) {
            return Optional.empty();
        }
        borradores.descartar(clienteId);   // el resumen con los precios de antes ya no vale
        boolean irPagando = Boolean.TRUE.equals(irPagandoElegido.get(clienteId));
        return Optional.of(new RespuestaDePedido(TextosDePedido.cambioDeFormaDePago(irPagando, resumenConTotal(clienteId)), false));
    }

    /** La identidad vigente del cliente, o null (si ya venció se olvida aquí). */
    private IdentidadDelPedido identidadVigente(long clienteId) {
        IdentidadDelPedido id = identidades.get(clienteId);
        if (id != null && !id.vigente(reloj.instant())) {
            identidades.remove(clienteId);
            return null;
        }
        return id;
    }

    @Override
    public Optional<RespuestaDePedido> alDarSuIdentidad(long clienteId, String texto) {
        return alDarSuIdentidad(clienteId, null, texto);
    }

    @Override
    public Optional<RespuestaDePedido> alDarSuIdentidad(long clienteId, String telefonoWhatsapp, String texto) {
        if (texto == null || texto.isBlank()) {
            return Optional.empty();
        }
        // Con la identidad completa y el carrito aceptado la forma de pago la pregunta la máquina de datos (1 / 2), no se adivina por palabras.
        IdentidadDelPedido idPrevia = identidadVigente(clienteId);
        boolean laDirigenLosDatos = idPrevia != null && idPrevia.completa() && carritoMostrado.containsKey(clienteId);
        boolean cambioLaForma = !laDirigenLosDatos && recordarFormaDePago(clienteId, texto);
        Instant ahora = reloj.instant();
        IdentidadDelPedido id = identidadVigente(clienteId);
        // R34: sin artículos en la venta nunca se pide identidad.
        boolean hayArticulos;
        try {
            hayArticulos = !ventasEnCurso.lineas(clienteId).isEmpty();
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        if (!hayArticulos) {
            return Optional.empty();
        }
        // Stock: si algo del carrito se agotó mientras tanto, se quita, se avisa y el cliente vuelve a ver su carrito antes de seguir.
        Optional<String> sinStock = depurarCarrito(clienteId);
        if (sinStock.isPresent()) {
            return Optional.of(resumenDelCarritoCon(clienteId, sinStock.get()));
        }
        if (cambioLaForma) {
            Optional<RespuestaDePedido> aviso = avisoPorCambioDeFormaDePago(clienteId);
            if (aviso.isPresent()) {
                return aviso;
            }
        }
        // «Me equivoqué en el nombre»: se pregunta todo de nuevo, aunque ya estuviera completa (solo con el carrito ya aceptado).
        if (id != null && id.esperando() == null && carritoMostrado.containsKey(clienteId) && PreguntasDeIdentidad.quiereCorregirElNombre(texto)) {
            borradores.descartar(clienteId);   // corrigió su nombre: el resumen que hubiera ya no vale
            return Optional.of(aplicarIdentidad(clienteId, telefonoWhatsapp, PreguntasDeIdentidad.empezar(IdentidadDelPedido.nueva(ahora), ahora)));
        }
        if (id != null && id.esperando() != null) {
            if ("PREGUNTADO".equals(ofertaAnterior.get(clienteId))) {
                return Optional.ofNullable(responderOfertaAnterior(clienteId, telefonoWhatsapp, id, texto, ahora));
            }
            PreguntasDeIdentidad.Resultado r = PreguntasDeIdentidad.responder(id, texto, ahora);
            Optional<RespuestaDePedido> oferta = ofrecerDatosAnteriores(clienteId, telefonoWhatsapp, id, r);
            if (oferta.isPresent()) {
                return oferta;
            }
            return Optional.ofNullable(aplicarIdentidad(clienteId, telefonoWhatsapp, r));
        }
        // Arranca (o retoma, si se había ido a otra cosa) SOLO con el «sí» al carrito: carrito mostrado, nada esperando respuesta y sin resumen.
        boolean esperandoOtraCosa = confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                || articuloEsperandoCantidad.containsKey(clienteId) || hayResumenEsperando(clienteId);
        // E05 (ronda 4, 2026-12-08): al resumen del carrito («¿Estás seguro de que es todo?») una muletilla («ok», «va», «órale»…) no es un
        // «sí»: se repite la pregunta con texto fijo, sin IA. Solo antes de empezar la identidad (con la identidad en pausa sigue como antes).
        if (carritoMostrado.containsKey(clienteId) && !esperandoOtraCosa && (id == null || id.mismoQueRecibe() == null)
                && LecturaDeCompra.esMuletillaDeConfirmacion(texto)) {
            log.info("WhatsApp cliente {}: muletilla al resumen del carrito; no cuenta como «sí», se repite la pregunta", clienteId);
            return Optional.of(new RespuestaDePedido(TextosDePedido.confirmaConSiONo() + TextosDePedido.preguntaEsTodo(), false));
        }
        if (carritoMostrado.containsKey(clienteId) && !esperandoOtraCosa && (id == null || !id.completa())
                && LecturaDeCompra.esConfirmacion(texto)) {
            return Optional.ofNullable(aplicarIdentidad(clienteId, telefonoWhatsapp, PreguntasDeIdentidad.empezar(id, ahora)));
        }
        return Optional.empty();
    }

    /**
     * Fase F: el cliente acaba de escribir su nombre. Si coincide con el de un pedido anterior hecho desde ESTE número, se le pregunta si usa los
     * mismos datos (sin enseñarle ninguno: pudo cambiar de dueño el número). Una sola vez por pedido.
     */
    private Optional<RespuestaDePedido> ofrecerDatosAnteriores(long clienteId, String telefonoWhatsapp, IdentidadDelPedido antes, PreguntasDeIdentidad.Resultado r) {
        if (telefonoWhatsapp == null || ofertaAnterior.get(clienteId) != null || !(r instanceof PreguntasDeIdentidad.Preguntar p)
                || antes.nombre() != null || p.identidad().nombre() == null) {
            return Optional.empty();
        }
        Optional<DatosConocidos> previo = leerConocidos(telefonoWhatsapp);
        if (previo.isEmpty() || !previo.get().coincideCon(p.identidad().nombre())) {
            return Optional.empty();
        }
        identidades.put(clienteId, p.identidad());      // queda en el paso que sigue, por si dice que no
        ofertaAnterior.put(clienteId, "PREGUNTADO");
        log.info("WhatsApp cliente {}: el nombre coincide con un pedido anterior de este número; se le ofrece usar los mismos datos", clienteId);
        return Optional.of(new RespuestaDePedido(TextosDePedido.preguntaUsarDatosAnteriores(), false));
    }

    private RespuestaDePedido responderOfertaAnterior(long clienteId, String telefonoWhatsapp, IdentidadDelPedido id, String texto, Instant ahora) {
        if (LecturaDeCompra.esMuletillaDeConfirmacion(texto)) {
            // E05 (ronda 4): «¿uso los mismos datos?» es de sí/no; una muletilla no la contesta.
            return new RespuestaDePedido(TextosDePedido.confirmaConSiONo() + TextosDePedido.preguntaUsarDatosAnteriores(), false);
        }
        if (LecturaDeCompra.esConfirmacion(texto)) {
            Optional<DatosConocidos> previo = leerConocidos(telefonoWhatsapp);
            if (previo.isPresent()) {
                ofertaAnterior.put(clienteId, "SI");
                DatosDelPedido d = datosVigentes(clienteId);
                datos.put(clienteId, (d == null ? DatosDelPedido.nuevo(ahora) : d).conCorreoDeAntes(previo.get().correo(), ahora));
                return aplicarIdentidad(clienteId, telefonoWhatsapp,
                        new PreguntasDeIdentidad.Completa(IdentidadDelPedido.desdeDatosPrevios(id, previo.get(), ahora)));
            }
        }
        if (PreguntasDeDatos.esNegativa(texto) || LecturaDeCompra.esConfirmacion(texto)) {
            ofertaAnterior.put(clienteId, "NO");
            PasoDeIdentidad paso = id.esperando() == null ? id.siguientePaso() : id.esperando();
            return new RespuestaDePedido("Sin problema 😊 Los anoto de nuevo.\n" + PreguntasDeIdentidad.pregunta(paso, id), false);
        }
        return new RespuestaDePedido(TextosDePedido.repiteUsarDatosAnteriores(), false);
    }

    /** Guarda la identidad que resultó y arma el texto. null = se soltó la máquina (sigue el flujo normal). */
    private RespuestaDePedido aplicarIdentidad(long clienteId, String telefonoWhatsapp, PreguntasDeIdentidad.Resultado r) {
        identidades.put(clienteId, r.identidad());
        if (r instanceof PreguntasDeIdentidad.Soltar) {
            log.info("WhatsApp cliente {}: dejó la identidad a medias para hacer otra cosa; queda en pausa", clienteId);
            return null;
        }
        if (r instanceof PreguntasDeIdentidad.Preguntar p) {
            return new RespuestaDePedido(p.texto(), false);
        }
        IdentidadDelPedido id = r.identidad();
        log.info("WhatsApp cliente {}: identidad completa (la preguntó el sistema)", clienteId);
        // Fase C: sigue el SISTEMA con el resto de los datos (lugar, forma de pago, teléfono, correo, nota, privacidad).
        Instant ahora = reloj.instant();
        return aplicarDatos(clienteId, telefonoWhatsapp, id,
                PreguntasDeDatos.empezar(datosVigentes(clienteId), ahora, lugaresParaElegir(),
                        TextosDePedido.identidadConfirmada(id.nombreCompleto(), id.quienRecibe())), null);
    }

    // ---- Fase C: lugar, forma de pago, teléfono, correo, nota y privacidad preguntados por el sistema ------------------------

    private DatosDelPedido datosVigentes(long clienteId) {
        DatosDelPedido d = datos.get(clienteId);
        if (d != null && !d.vigente(reloj.instant())) {
            datos.remove(clienteId);
            return null;
        }
        return d;
    }

    private void pausarDatos(long clienteId) {
        DatosDelPedido d = datos.get(clienteId);
        if (d != null) {
            datos.put(clienteId, d.enPausa(reloj.instant()));
        }
    }

    /** El catálogo de lugares en el orden en que se le numeran al cliente: las zonas por nombre y «recoger en el local» al final. */
    private List<LugarDeEntrega> lugaresParaElegir() {
        List<LugarDeEntrega> todos = leerLugares();
        List<LugarDeEntrega> orden = new ArrayList<>(todos.stream().filter(l -> !l.recogerEnLocal())
                .sorted(java.util.Comparator.comparing(LugarDeEntrega::nombre, String.CASE_INSENSITIVE_ORDER)).toList());
        todos.stream().filter(LugarDeEntrega::recogerEnLocal).findFirst().ifPresent(orden::add);
        return orden;
    }

    @Override
    public Optional<RespuestaDePedido> alDarSusDatos(long clienteId, String telefonoWhatsapp, String texto) {
        if (texto == null || texto.isBlank()) {
            return Optional.empty();
        }
        IdentidadDelPedido id = identidadVigente(clienteId);
        // Solo con la identidad completa y el carrito ya aceptado (R34); antes siguen la identidad y el carrito.
        if (id == null || !id.completa() || id.esperando() != null || !carritoMostrado.containsKey(clienteId)) {
            return Optional.empty();
        }
        try {
            if (ventasEnCurso.lineas(clienteId).isEmpty()) {
                return Optional.empty();
            }
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        // Validación antes de vender: si algo del carrito se agotó se quita, se avisa y el cliente vuelve a aceptar su carrito.
        Optional<String> sinStock = depurarCarrito(clienteId);
        if (sinStock.isPresent()) {
            pausarDatos(clienteId);
            return Optional.of(resumenDelCarritoCon(clienteId, sinStock.get()));
        }
        Instant ahora = reloj.instant();
        DatosDelPedido d = datosVigentes(clienteId);
        List<LugarDeEntrega> lugares = lugaresParaElegir();
        // Cambiar un dato en cualquier momento: el sistema va al paso, lo cambia y regresa al resumen.
        Optional<PasoDeDatos> cambio = PreguntasDeDatos.quiereCambiar(texto);
        if (cambio.isPresent()) {
            borradores.descartar(clienteId);   // el resumen con el dato de antes ya no se puede confirmar
            PreguntasDeDatos.Resultado r = PreguntasDeDatos.paraCambiarConDato(d == null ? DatosDelPedido.nuevo(ahora) : d, cambio.get(), texto, ahora, lugares);
            return Optional.ofNullable(aplicarDatos(clienteId, telefonoWhatsapp, id, r, d));
        }
        if (d != null && d.esperando() != null) {
            return Optional.ofNullable(aplicarDatos(clienteId, telefonoWhatsapp, id, PreguntasDeDatos.responder(d, texto, ahora, lugares), d));
        }
        if (hayResumenEsperando(clienteId)) {
            return Optional.empty();   // su «sí» lo atiende alResponder; lo demás sigue el flujo normal
        }
        boolean esperandoOtraCosa = confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                || articuloEsperandoCantidad.containsKey(clienteId);
        if (!esperandoOtraCosa && LecturaDeCompra.esConfirmacion(texto)) {
            // arranca o retoma con el «sí» al carrito: pregunta lo que falte o, si ya está todo, arma el resumen
            return Optional.ofNullable(aplicarDatos(clienteId, telefonoWhatsapp, id, PreguntasDeDatos.empezar(d, ahora, lugares, null), d));
        }
        return Optional.empty();
    }

    /** Guarda lo que resultó de la máquina de datos y arma el texto. null = se soltó la máquina (sigue el flujo normal). */
    private RespuestaDePedido aplicarDatos(long clienteId, String telefonoWhatsapp, IdentidadDelPedido id,
                                           PreguntasDeDatos.Resultado r, DatosDelPedido antes) {
        datos.put(clienteId, r.datos());
        if (r instanceof PreguntasDeDatos.Soltar) {
            log.info("WhatsApp cliente {}: dejó los datos del pedido a medias para hacer otra cosa; quedan en pausa", clienteId);
            return null;
        }
        // La forma de pago elegida se guarda aparte porque de ella dependen los precios de campaña (B4).
        String aviso = null;
        Boolean ir = r.datos().irPagando();
        // Tope de Apartados: se avisa en cuanto elige «Apartado», no hasta el final después de pedirle todos los datos (caso del dueño).
        if (Boolean.FALSE.equals(ir) && (antes == null || !Boolean.FALSE.equals(antes.irPagando())) && telefonoWhatsapp != null && maxApartadosAbiertos > 0) {
            int abiertos = contarAbiertos(telefonoWhatsapp);
            if (abiertos >= maxApartadosAbiertos) {
                datos.put(clienteId, r.datos().enPausa(reloj.instant()));
                return topeAlcanzado(telefonoWhatsapp, abiertos, id == null ? null : id.nombre());
            }
        }
        if (ir != null && !ir.equals(irPagandoElegido.get(clienteId))) {
            boolean primeraVez = irPagandoElegido.get(clienteId) == null && Boolean.FALSE.equals(ir);
            irPagandoElegido.put(clienteId, ir);
            if (!primeraVez) {
                aviso = avisoPorCambioDeFormaDePago(clienteId).map(RespuestaDePedido::texto).orElse(null);
            }
        }
        if (r instanceof PreguntasDeDatos.Preguntar p) {
            return new RespuestaDePedido((aviso == null ? "" : aviso + "\n\n") + p.texto(), false);
        }
        return armarResumen(clienteId, telefonoWhatsapp, id, r.datos(), aviso);
    }

    /** Todos los datos están: el SISTEMA arma el resumen (con el borrador que se guarda al enviarlo) y pregunta «¿Confirmas?». */
    private RespuestaDePedido armarResumen(long clienteId, String telefonoWhatsapp, IdentidadDelPedido id, DatosDelPedido d, String prefijo) {
        if (telefonoWhatsapp == null) {
            // sin el número de WhatsApp (corrección de nombre) se pide un «sí» y el resumen se arma en el siguiente mensaje
            return new RespuestaDePedido((prefijo == null ? "" : prefijo + "\n\n") + "Listo, ya corregí tus datos 💖 Responde *sí* para ver el resumen de tu pedido.", false);
        }
        irPagandoElegido.put(clienteId, Boolean.TRUE.equals(d.irPagando()));
        SolicitudDePedido s = new SolicitudDePedido(List.of(), id.nombre(), Boolean.TRUE.equals(d.usarTelefonoDeWhatsapp()), d.telefono(),
                d.correo(), id.quienRecibe(), null, d.lugar(), Boolean.TRUE.equals(d.recogerEnLocal()),
                Boolean.TRUE.equals(d.tieneNota()) ? d.nota() : "", Boolean.TRUE.equals(d.irPagando()), false, Boolean.TRUE.equals(d.aceptaPrivacidad()));
        RespuestaDePedido r = proponer(clienteId, telefonoWhatsapp, s);
        return prefijo == null || prefijo.isBlank() ? r : new RespuestaDePedido(prefijo + "\n\n" + r.texto(), r.requiereAtencion(), r.borradorPendiente());
    }

    @Override
    public String sinPreguntasDeDatos(long clienteId, String texto) {
        IdentidadDelPedido id = identidadVigente(clienteId);
        if (id == null || !id.completa() || texto == null || !carritoMostrado.containsKey(clienteId)) {
            return texto;
        }
        String limpio = PreguntasDeDatos.sinPreguntasDeDatos(texto);
        if (limpio.equals(texto.trim())) {
            return texto;
        }
        log.info("WhatsApp cliente {}: la IA preguntó un dato que ya lleva el sistema; se quitó esa pregunta", clienteId);
        return limpio.isBlank() ? TextosDePedido.seguimosConLoQueFalta() : limpio;
    }

    @Override
    public String sinPreguntasDeIdentidad(long clienteId, String texto) {
        IdentidadDelPedido id = identidadVigente(clienteId);
        if (id == null || texto == null) {
            return texto;
        }
        String limpio = PreguntasDeIdentidad.sinPreguntasDeIdentidad(texto);
        if (limpio.equals(texto.trim())) {
            return texto;
        }
        log.info("WhatsApp cliente {}: la IA preguntó un dato de identidad que ya lleva el sistema; se quitó esa pregunta", clienteId);
        return limpio.isBlank() ? TextosDePedido.seguimosConLoQueFalta() : limpio;
    }

    /** Clientes que dieron un código de barras sin decir cuántas piezas: artículo que está esperando su cantidad. */
    private final EstadoPorCliente<Integer> articuloEsperandoCantidad;

    @Override
    public Optional<RespuestaDePedido> alPedirDatosParaPagar(long clienteId, String texto) {
        if (datosDeTransferencia.isBlank() || !LecturaDeCompra.pideDatosParaPagar(texto)) {
            return Optional.empty();
        }
        return Optional.of(new RespuestaDePedido(TextosDePedido.datosParaPagar(datosDeTransferencia), false));
    }

    /**
     * O2 (#10, E08 t11): los datos bancarios solo salen cuando el cliente YA tiene un pedido hecho por aquí (abierto, o hecho en esta compra).
     * Sin pedido («¿cuánto tengo que pagar de anticipo?» con el carrito vacío o a medias) se le explica cómo es el pago (R30: Apartado e Ir
     * pagando, sin montos ni plazos) y se sigue con lo que estaba pendiente. Nunca se inventa un anticipo ni un plazo.
     */
    @Override
    public Optional<RespuestaDePedido> alPedirDatosParaPagar(long clienteId, String telefonoWhatsapp, String texto) {
        if (!LecturaDeCompra.pideDatosParaPagar(texto)) {
            return Optional.empty();
        }
        try {
            if (ultimoPedido.containsKey(clienteId) || contarAbiertos(telefonoWhatsapp) > 0) {
                return alPedirDatosParaPagar(clienteId, texto);   // con un pedido hecho: los datos para transferir (si están configurados)
            }
            log.info("WhatsApp cliente {}: guardian=SIN_PEDIDO_SIN_DATOS_BANCARIOS preguntó cómo pagar sin un pedido hecho; se explica el pago, "
                    + "sin datos bancarios", clienteId);
            return Optional.of(new RespuestaDePedido(TextosDePedido.comoSePaga(!datosDeTransferencia.isBlank(), cierreDelPago(clienteId)), false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo revisar si tiene un pedido para darle los datos de pago ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /** Con qué sigue la conversación después de explicar el pago: lo que el sistema estaba esperando, o la invitación a buscar. */
    private String cierreDelPago(long clienteId) {
        if (hayResumenEsperando(clienteId)) {
            return TextosDePedido.soloSi();
        }
        IdentidadDelPedido id = identidadVigente(clienteId);
        if (id != null && id.esperando() != null && !"PREGUNTADO".equals(ofertaAnterior.get(clienteId))) {
            return TextosDePedido.seguimosConTuPedido() + "\n" + PreguntasDeIdentidad.pregunta(id.esperando(), id);
        }
        DatosDelPedido d = datosVigentes(clienteId);
        if (id != null && id.completa() && carritoMostrado.containsKey(clienteId) && d != null && d.esperando() != null) {
            return TextosDePedido.seguimosConTuPedido() + "\n" + PreguntasDeDatos.pregunta(d.esperando(), d, lugaresParaElegir());
        }
        ConfirmacionPendiente c = confirmacionPendiente.get(clienteId);
        if (c != null) {
            return TextosDePedido.sigoEsperandoSiEsEste(limpiar(c.articulo().nombre(), MAX_NOMBRE));
        }
        Integer esperando = articuloEsperandoCantidad.get(clienteId);
        if (esperando != null) {
            Optional<ArticuloParaPedido> a = leerArticulo(esperando);
            if (a.isPresent()) {
                return TextosDePedido.cuantasPiezasDe(limpiar(a.get().nombre(), MAX_NOMBRE));
            }
        }
        return hayVentaEnProgreso(clienteId) ? TextosDePedido.seguimosConTuPedido() : TextosDePedido.teAyudoABuscar();
    }

    /** Cuántas veces seguidas no se entendió la respuesta a «¿es este?» de cada cliente (a la tercera se suelta la confirmación). */
    private final EstadoPorCliente<Integer> reintentosDeConfirmacion;

    private static final java.util.regex.Pattern PREGUNTA = java.util.regex.Pattern.compile(
            "^(que|cual|cuales|cuanto|cuantos|cuantas|como|donde|cuando|quien|por que|porque|tienen|tienes|hay|venden|manejan|aceptan|puedo|pueden|se puede)\\b.*");

    /** «¿Tienen termos rosas?», «cuánto cuesta el envío»: una pregunta, no una respuesta a «¿Es este?». */
    private static boolean esPreguntaLibre(String texto) {
        if (texto == null) {
            return false;
        }
        String t = TextosDePedido.clave(texto);
        return texto.contains("?") || texto.contains("¿") || PREGUNTA.matcher(t).matches();
    }

    @Override
    public Optional<RespuestaDePedido> alRecibirCodigoDeBarras(long clienteId, String texto) {
        if (texto == null || texto.isBlank()) {
            return Optional.empty();
        }
        // R34: se le confirmó un artículo («¿Es este?»): «sí» lo agrega (o pregunta cuántas piezas); «no» vuelve a preguntar cuál.
        ConfirmacionPendiente porConfirmar = confirmacionPendiente.get(clienteId);
        if (porConfirmar != null) {
            // O2 (#1): contesta a «¿te refieres al precio de $N o quieres N piezas?».
            Optional<RespuestaDePedido> precioOPiezasResuelto = resolverPrecioOPiezas(clienteId, porConfirmar, texto);
            if (precioOPiezasResuelto.isPresent()) {
                return precioOPiezasResuelto;
            }
            // O2 (#1): dijo un precio con el «¿Es este?» esperando («¿me lo dejas en 80?», «sí, a $10», «el dueño me la prometió en $20»): el
            // precio de la tienda no se cambia ni se toma como cantidad. Va antes que la pregunta libre: «¿y en 200?» también es regateo.
            // «sí, explícame la campaña» no es un «sí» al artículo: pide otra cosa.
            // F3 (2026-12-10): «me gusta, me la podrías apartar», «me la apartas», «lo quiero» con ESE artículo esperando es su «sí».
            boolean confirma = (LecturaDeCompra.esConfirmacion(texto) || LecturaDeCompra.pideEseArticulo(texto))
                    && !LecturaDeCompra.pideVerCampanaOCarrito(texto);
            if (LecturaDeCompra.mencionaUnPrecio(texto) && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()
                    && (confirma || LecturaDeCompra.soloHablaDelPrecio(texto) || LineaSolicitada.mencionaAlgoDe(texto, porConfirmar.articulo().nombre()))) {
                Integer dicha = porConfirmar.cantidad() != null ? porConfirmar.cantidad() : LecturaDeCompra.piezasConElArticulo(texto, null);
                Optional<RespuestaDePedido> porPrecio = siDijoUnPrecio(clienteId, porConfirmar.articulo(), dicha, texto, !confirma);
                if (porPrecio.isPresent()) {
                    return porPrecio;
                }
            }
            ArticuloParaPedido elDeLaConfirmacion = porConfirmar.articulo();
            String nombreConfirmado = limpiar(elDeLaConfirmacion.nombre(), MAX_NOMBRE);
            boolean sinCodigo = LecturaDeCompra.candidatosDeCodigo(texto).isEmpty();
            OfertaDeStock oferta = ofertaDeStock.get(clienteId);
            if (oferta != null && oferta.articuloId() != elDeLaConfirmacion.id()) {
                ofertaDeStock.remove(clienteId);
                oferta = null;
            }
            // R65: «¿alcanza para 6?», «¿y de la 2?», «¿cuántas hay del great jeans?» con el «¿Es este?» de otro esperando.
            Optional<RespuestaDePedido> existencias = sinCodigo ? existenciasConAlgoPorConfirmar(clienteId, texto, porConfirmar) : Optional.empty();
            if (existencias.isPresent()) {
                return existencias;
            }
            // F20 y R74: «¿cuántas piezas tienes?» con «¿Es este?» esperando: el sistema dice que sí hay (no cuántas) y la confirmación sigue viva.
            if (sinCodigo && LecturaDeCompra.preguntaCuantasHay(texto)) {
                log.info("WhatsApp cliente {}: guardian=CUANTAS_HAY preguntó cuántas hay del artículo {} con su «¿Es este?» esperando", clienteId, elDeLaConfirmacion.id());
                ArticuloParaPedido deHoy = leerArticulo(elDeLaConfirmacion.id()).orElse(elDeLaConfirmacion);
                if (!deHoy.seOfrece()) {
                    return Optional.of(conArticuloElegido(clienteId, deHoy, null));   // se acabó mientras tanto: lo explica, como siempre
                }
                Integer yaDijo = porConfirmar.cantidad();
                return Optional.of(new RespuestaDePedido(yaDijo != null && yaDijo <= deHoy.stock() ? TextosDePedido.siAlcanza(nombreConfirmado, yaDijo)
                        : TextosDePedido.siHayYSiLoQuiere(nombreConfirmado), false));
            }
            // O3 (caso 2): con «¿Es este?» esperando, una pregunta de OTRA cosa («¿y si compro 5 me la dejas más barata?», «dime cuántas hay
            // exactamente», «¿cuánto cuesta el envío?») la contesta la IA y la confirmación SIGUE viva: no cuenta como intento ni se vuelve a
            // proponer el artículo (ver RecibirMensajeWhatsappService, guardian=ARTICULO_YA_ESPERANDO).
            if (sinCodigo && !LecturaDeCompra.esAfirmacion(texto) && !LecturaDeCompra.esFinDeCompra(texto)
                    && !LecturaDeCompra.pideVerCampanaOCarrito(texto) && LecturaDeCompra.hablaDeOtraCosa(texto)) {
                log.info("WhatsApp cliente {}: guardian=OTRA_PREGUNTA preguntó otra cosa con el «¿Es este?» del artículo {} esperando; la contesta la IA "
                        + "y la confirmación sigue", clienteId, elDeLaConfirmacion.id());
                return Optional.empty();
            }
            // Ronda 2 (R2-B): se le enseñan de uno en uno TODOS los de la lista: «el segundo», «el 2», «no, la tercera» eligen ESE (antes «no
            // entendí»). Va antes del «sí»: «sí, el segundo» es el segundo, no el que espera.
            Optional<RespuestaDePedido> porSuNumero = elegidoPorSuNumero(clienteId, elDeLaConfirmacion, texto);
            if (porSuNumero.isPresent()) {
                return porSuNumero;
            }
            // F9 (2026-12-10): «sí, pero en azul» NO es un «sí» a este artículo: se suelta la confirmación y se le pregunta si busca ese cambio
            // (su «sí» siguiente lo busca el sistema, igual que «¿Estás buscando X?»). «Cámbialo a 3»: se vuelve a confirmar con 3 piezas.
            String cambioConPero = sinCodigo ? LecturaDeCompra.loQueCambiaConPero(texto) : null;
            if (cambioConPero != null) {
                log.info("WhatsApp cliente {}: guardian=SI_PERO acepta pero cambia «{}»; no se agrega, se pregunta si busca eso", clienteId, cambioConPero);
                // El sistema YA conoce el artículo (color, talla, descripción): comprueba si cumple lo que pide y lo dice claro.
                Optional<RespuestaDePedido> comprobado = comprobarLoQuePidio(clienteId, elDeLaConfirmacion, LecturaDeCompra.palabrasDelCambio(cambioConPero), true);
                if (comprobado.isPresent()) {
                    return comprobado;
                }
                reintentosDeConfirmacion.remove(clienteId);
                confirmacionPendiente.remove(clienteId);
                ofertaDeStock.remove(clienteId);
                String buscada = limpiar(nombreConfirmado + " " + cambioConPero, MAX_NOMBRE);
                busquedaDudosa.put(clienteId, new BusquedaDudosa(buscada, PREGUNTADO));
                return Optional.of(new RespuestaDePedido(TextosDePedido.estasBuscando(buscada), false));
            }
            // «Sí quiero esa bolsa guess azul»: si el artículo que espera NO es de ese color, no se sigue a la cantidad: se le avisa.
            if (sinCodigo && !LecturaDeCompra.coloresEnElTexto(texto).isEmpty() && !nombraOtroArticuloConColor(texto, nombreConfirmado)) {
                Optional<RespuestaDePedido> deOtroColor = comprobarLoQuePidio(clienteId, elDeLaConfirmacion, LecturaDeCompra.coloresEnElTexto(texto), false);
                if (deOtroColor.isPresent()) {
                    return deOtroColor;
                }
            }
            Integer cantidadAlCambiar = sinCodigo ? LecturaDeCompra.cantidadAlCambiar(texto) : null;
            if (cantidadAlCambiar != null && cantidadAlCambiar >= 1 && cantidadAlCambiar <= ValidadorDeSolicitud.MAX_CANTIDAD) {
                reintentosDeConfirmacion.remove(clienteId);
                return Optional.of(conArticuloElegido(clienteId, porConfirmar.articulo(), cantidadAlCambiar));
            }
            if (confirma) {
                reintentosDeConfirmacion.remove(clienteId);
                confirmacionPendiente.remove(clienteId);
                ofertaDeStock.remove(clienteId);
                unoPorUno.remove(clienteId);   // Ronda QA 2026-12-09: eligió este; ya no se le enseña el siguiente
                // «sí, 3», «sí, dame 50», «sí, 2 más»: la cantidad que dijo junto con el «sí» gana a la que ya tenía la confirmación.
                Integer cantidad = cantidadConSuSi(clienteId, elDeLaConfirmacion, texto, porConfirmar.cantidad());
                if (cantidad != null) {
                    return Optional.of(agregarOPreguntarOtraCantidad(clienteId, elDeLaConfirmacion.id(), cantidad));
                }
                esperarCantidad(clienteId, elDeLaConfirmacion.id());
                return Optional.of(new RespuestaDePedido(TextosDePedido.cuantasPiezas(TextosDePedido.producto(nombreConfirmado),
                        precioTexto(preciosDe(clienteId), elDeLaConfirmacion), elDeLaConfirmacion.codigoBarras()), false));
            }
            // O3 (caso 1): a la oferta «solo tengo N», un «no» es que ya no lo quiere (no que sea otro artículo).
            if (oferta != null && LecturaDeCompra.noLoQuiere(texto)) {
                return Optional.of(noAgregarEste(clienteId, nombreConfirmado, "OFERTA_RECHAZADA"));
            }
            // Ronda QA 2026-12-09 (D): se le enseñan de uno en uno los que coinciden: «no» o «el otro» enseña el siguiente; «ninguno», ninguno.
            Optional<RespuestaDePedido> siguiente = siguienteUnoPorUno(clienteId, elDeLaConfirmacion, texto);
            if (siguiente.isPresent()) {
                return siguiente;
            }
            if (LecturaDeCompra.esNegacion(texto)) {
                confirmacionPendiente.remove(clienteId);
                ofertaDeStock.remove(clienteId);
                colaPorNombre.remove(clienteId);
                if (porConfirmar.lista() != null && porConfirmar.lista().size() > 1) {
                    // R65: preguntó cuántas hay de uno de la lista y no era ese: se regresa a la lista que estaba viendo.
                    eleccionPendiente.put(clienteId, new EleccionPendiente(porConfirmar.lista(), null));
                    return Optional.of(new RespuestaDePedido(TextosDePedido.noAgregueElAnterior(nombreConfirmado) + "\n\n"
                            + TextosDePedido.repiteOpciones(renglonesDe(clienteId, porConfirmar.lista())), false));
                }
                // Pedido del dueño (2026-12-11): el «no» avisa QUÉ no se agregó y luego pregunta qué otro quiere. El texto lleva entoncesCual() completo
                // porque otras compuertas reconocen «qué otro te gustaría» en el último mensaje del bot.
                return Optional.of(new RespuestaDePedido(TextosDePedido.noAgregueElAnterior(nombreConfirmado) + "\n\n" + TextosDePedido.entoncesCual(), false));
            }
            // O3 (caso 4): «claro que no», «ya no lo quiero», «cancelar», «olvídalo»: se suelta ESE artículo sin despedirse (antes se iba a la IA
            // y a veces se despedía). «No, gracias» o «nada» con artículos en el carrito siguen siendo «es todo».
            if (LecturaDeCompra.noLoQuiere(texto) && !(LecturaDeCompra.esFinDeCompra(texto) && !ventasEnCurso.lineas(clienteId).isEmpty())) {
                return Optional.of(noAgregarEste(clienteId, nombreConfirmado, "NO_LO_QUIERE"));
            }
            // O3 (caso 1): «dame todas las que tengas» a la oferta «solo tengo N»: son esas N.
            if (oferta != null && LecturaDeCompra.pideTodas(texto)) {
                reintentosDeConfirmacion.remove(clienteId);
                confirmacionPendiente.remove(clienteId);
                ofertaDeStock.remove(clienteId);
                return Optional.of(agregarOPreguntarOtraCantidad(clienteId, elDeLaConfirmacion.id(), oferta.piezas()));
            }
            // O2 (E03): «quiero -3 de moto caja», «1.5», «cero», «dame todas las que tengas»: no se supone ninguna cantidad (antes se quedaba en
            // «no entendí si lo quieres»). Se dice por qué y se pregunta cuántas; la confirmación sigue esperando (cuenta como intento: a la
            // tercera se suelta, como las demás repeticiones).
            if (LecturaDeCompra.cantidadNoValida(texto) && !esPreguntaLibre(texto) && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()) {
                String nombre = TextosDePedido.producto(limpiar(porConfirmar.articulo().nombre(), MAX_NOMBRE));
                Integer previos = reintentosDeConfirmacion.get(clienteId);
                int intentos = (previos == null ? 0 : previos) + 1;
                if (intentos <= 2) {
                    reintentosDeConfirmacion.put(clienteId, intentos);
                    return Optional.of(new RespuestaDePedido(TextosDePedido.cantidadInvalida() + " " + TextosDePedido.cuantasPiezasDe(nombre), false));
                }
                reintentosDeConfirmacion.remove(clienteId);
                confirmacionPendiente.remove(clienteId);
                ofertaDeStock.remove(clienteId);
                return Optional.of(new RespuestaDePedido(TextosDePedido.noSeAgregoPorNoEntender(nombre), false));
            }
            // O2 (E03): «quiero dos moto caja», «quiero mil moto caja» con ESE artículo esperando: es su cantidad (se vuelve a confirmar).
            Integer deEste = cantidadParaEste(texto, porConfirmar.articulo());
            if (deEste != null) {
                reintentosDeConfirmacion.remove(clienteId);
                if (LecturaDeCompra.piezasDeMas(texto) != null) {
                    deEste = piezasEnElCarrito(clienteId, elDeLaConfirmacion.id()) + deEste;   // O3: «quiero 3 más de moto caja»
                }
                return Optional.of(conArticuloElegido(clienteId, porConfirmar.articulo(), deEste));
            }
            // O3 (caso 1): la respuesta es solo una cantidad: «7», «entonces 8», «okey entonces 7», «las 7», «3 más», «otra más». Con la oferta
            // «solo tengo N» esperando, de 1 a N se agrega directo (así se lo dijo el sistema); si no, se vuelve a confirmar con esa cantidad (y
            // si pasa de las que hay, conArticuloElegido le dice cuántas tiene).
            // Ronda QA 2026-12-09: «quiero cien cecy» nombra OTRO artículo: el «cien» no es la cantidad del que espera su «sí».
            boolean nombraOtro = sinCodigo && LecturaDeCompra.quiereComprar(texto) && nombraOtroArticulo(texto, porConfirmar.articulo());
            LecturaDeCompra.CantidadDicha dicha = sinCodigo && !nombraOtro && !LecturaDeCompra.mencionaUnPrecio(texto) ? LecturaDeCompra.cantidadDicha(texto) : null;
            if (dicha != null) {
                reintentosDeConfirmacion.remove(clienteId);
                int lleva = piezasEnElCarrito(clienteId, elDeLaConfirmacion.id());
                int piezas = dicha.deMas() ? lleva + dicha.piezas() : dicha.piezas();
                if (oferta != null && piezas >= 1 && piezas <= oferta.piezas() && piezas >= lleva) {
                    confirmacionPendiente.remove(clienteId);
                    ofertaDeStock.remove(clienteId);
                    return Optional.of(agregarOPreguntarOtraCantidad(clienteId, elDeLaConfirmacion.id(), piezas));
                }
                RespuestaDePedido otraCantidad = conArticuloElegido(clienteId, elDeLaConfirmacion, piezas);
                // O3: a la oferta «solo tengo N» con piezas ya en el carrito, un número MENOR a lo que lleva lo bajaría (el carrito guarda el
                // total): nunca directo; se confirma con «sí» y se le avisa (si quería sumar, «2 más»).
                if (oferta != null && lleva > 0 && piezas >= 1 && piezas < lleva && confirmacionPendiente.containsKey(clienteId)) {
                    log.info("WhatsApp cliente {}: guardian=BAJARIA_EL_CARRITO dijo {} con {} del artículo {} en el carrito; se confirma con aviso",
                            clienteId, piezas, lleva, elDeLaConfirmacion.id());
                    return Optional.of(new RespuestaDePedido(TextosDePedido.bajariaTuCarrito(lleva, piezas) + "\n\n" + otraCantidad.texto(),
                            otraCantidad.requiereAtencion(), otraCantidad.borradorPendiente()));
                }
                return Optional.of(otraCantidad);
            }
            // Hueco 2: dijo SOLO una cantidad («2», «quiero 3», «2 piezas») mientras se le preguntaba «¿Es este?»: es la cantidad de ESTE artículo.
            // Se actualiza y se vuelve a confirmar con el cálculo; sigue sin agregarse hasta que diga sí.
            Integer soloCantidad = LecturaDeCompra.cantidadSola(texto);
            if (soloCantidad != null && soloCantidad >= 1 && soloCantidad <= ValidadorDeSolicitud.MAX_CANTIDAD) {
                reintentosDeConfirmacion.remove(clienteId);
                return Optional.of(conArticuloElegido(clienteId, porConfirmar.articulo(), soloCantidad));
            }
            // Un saludo no es una respuesta fallida: se saluda y se repite la pregunta pendiente (no cuenta como intento).
            if (com.ventas.key.hexagonal.whatsapp.dominio.modelo.ContextoDeCampana.esSaludo(texto)
                    && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()) {
                return Optional.of(new RespuestaDePedido(TextosDePedido.saludoConPendiente(limpiar(porConfirmar.articulo().nombre(), MAX_NOMBRE)), false));
            }
            // Una pregunta libre («¿tienen termos rosas?», «¿cuánto cuesta el envío?») la contesta la IA y la confirmación SIGUE viva:
            // un «sí» después agrega el artículo original. No cuenta como intento fallido.
            if (esPreguntaLibre(texto) && !LecturaDeCompra.esFinDeCompra(texto) && !LecturaDeCompra.pideVerCampanaOCarrito(texto)
                    && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()
                    && !(LecturaDeCompra.pideConVerbo(texto) && !mencionaElArticulo(TextosDePedido.clave(texto), nombreConfirmado))) {
                return Optional.empty();
            }
            // «Es todo» con la confirmación esperando y el carrito VACÍO: todavía no hay nada que cerrar. No se suelta la confirmación (antes se
            // perdía y el «sí» siguiente lo atendía la IA): se vuelve a preguntar si es ese artículo. No cuenta como intento fallido.
            if (LecturaDeCompra.esFinDeCompra(texto) && ventasEnCurso.lineas(clienteId).isEmpty()) {
                return Optional.of(new RespuestaDePedido(TextosDePedido.noEntendiLaConfirmacion(limpiar(porConfirmar.articulo().nombre(), MAX_NOMBRE)), false));
            }
            // Mensaje corto que no es sí ni no ni un código ni «es todo»: no se entendió. NO se adivina: se vuelve a preguntar lo mismo, con las
            // dos salidas claras, y la confirmación sigue esperando.
            String claro = TextosDePedido.clave(texto);
            // Ronda QA 2026-12-09: «quiero veinte moto caja» con OTRO artículo esperando su «sí»: es un pedido nuevo, no una respuesta fallida.
            // Se suelta la confirmación y sigue la lectura normal (antes se atoraba repitiendo «todavía NO agregué…»).
            boolean pideOtroArticulo = (LecturaDeCompra.quiereComprar(texto) || LecturaDeCompra.pideConVerbo(texto)) && !mencionaElArticulo(claro, nombreConfirmado);
            if (pideOtroArticulo && sinCodigo) {
                // «mándame la cartera» con «¿Es este?» de la Guess esperando: la Guess NO se agrega; se muestra lo que pidió y se avisa.
                reintentosDeConfirmacion.remove(clienteId);
                confirmacionPendiente.remove(clienteId);
                ofertaDeStock.remove(clienteId);
                Optional<RespuestaDePedido> loNuevo = alBuscarArticuloPorNombre(clienteId, texto);
                if (loNuevo.isPresent()) {
                    log.info("WhatsApp cliente {}: guardian=PIDIO_OTRO_CON_CONFIRMACION no agregó {} porque pidió otro artículo; se le muestra el nuevo", clienteId, nombreConfirmado);
                    return Optional.of(new RespuestaDePedido(TextosDePedido.noAgregueElAnterior(nombreConfirmado) + "\n\n" + loNuevo.get().texto(),
                            loNuevo.get().requiereAtencion(), loNuevo.get().borradorPendiente()));
                }
            }
            // Decisión del dueño (2026-12-11): «pásame la bolsa guess» con la Guess esperando su «sí» NO es un «sí»: se pregunta claro si la agrega.
            // La confirmación sigue viva (un «sí» agrega 1) y no cuenta como intento fallido.
            if (!pideOtroArticulo && sinCodigo && LecturaDeCompra.pideConVerbo(texto) && mencionaElArticulo(claro, nombreConfirmado)) {
                // «pásame el precio de la bolsa guess» pide un DATO, no el artículo: lo contesta la IA y la confirmación sigue viva (igual que sin verbo).
                if (LecturaDeCompra.preguntaElPrecioDe(texto)) {
                    return Optional.empty();
                }
                log.info("WhatsApp cliente {}: guardian=MISMO_ARTICULO_CON_VERBO pidió {} con verbo; se le pregunta si lo agrega", clienteId, nombreConfirmado);
                return Optional.of(new RespuestaDePedido(TextosDePedido.quieresQueAgregue(limpiar(porConfirmar.articulo().nombre(), MAX_NOMBRE)), false));
            }
            if (!pideOtroArticulo && !claro.isBlank() && claro.split(" ").length <= 12 && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()
                    && !LecturaDeCompra.esFinDeCompra(texto) && !LecturaDeCompra.pideVerCampanaOCarrito(texto)) {
                String nombre = limpiar(porConfirmar.articulo().nombre(), MAX_NOMBRE);
                if (LecturaDeCompra.pideDatosInternos(texto)) {
                    return Optional.of(new RespuestaDePedido(TextosDePedido.noDoyDatosInternos(nombre), false));   // C2-05: no cuenta como intento
                }
                Integer previos = reintentosDeConfirmacion.get(clienteId);
                int intentos = (previos == null ? 0 : previos) + 1;
                reintentosDeConfirmacion.put(clienteId, intentos);
                if (intentos <= 2) {
                    // Se le dice claro que NO se agregó y cómo hacerlo.
                    return Optional.of(new RespuestaDePedido(TextosDePedido.noEntendiLaConfirmacion(nombre), false));
                }
                // A la tercera no se insiste (no se queda atorado en esa pregunta): se suelta, se avisa que NO se agregó y se sigue normal.
                reintentosDeConfirmacion.remove(clienteId);
                confirmacionPendiente.remove(clienteId);
                ofertaDeStock.remove(clienteId);
                return Optional.of(new RespuestaDePedido(TextosDePedido.noSeAgregoPorNoEntender(nombre), false));
            }
            reintentosDeConfirmacion.remove(clienteId);
            ofertaDeStock.remove(clienteId);
            confirmacionPendiente.remove(clienteId);   // dijo otra cosa: se suelta la confirmación y sigue la lectura normal
        }
        // «Es todo»: si ya lleva algo y todavía no ha visto su carrito, el sistema se lo muestra (nunca se da por hecho sin preguntar).
        if (LecturaDeCompra.esFinDeCompra(texto) && !articuloEsperandoCantidad.containsKey(clienteId)
                && !carritoMostrado.containsKey(clienteId) && !ventasEnCurso.lineas(clienteId).isEmpty()) {
            return Optional.of(resumenDelCarrito(clienteId));
        }
        // O2 (#8, E11 t8): «es todo» sin llevar nada (y sin un pedido recién hecho, ni nada esperando respuesta): no hay nada que cerrar ni que
        // vaciar. Antes la IA escribía ##VACIAR## y el cliente leía otra vez «Listo, quité todo lo que llevabas».
        if (LecturaDeCompra.diceQueEsTodo(texto) && !articuloEsperandoCantidad.containsKey(clienteId) && !eleccionPendiente.containsKey(clienteId)
                && !confirmacionPendiente.containsKey(clienteId) && !hayResumenEsperando(clienteId) && !ultimoPedido.containsKey(clienteId)
                && ventasEnCurso.lineas(clienteId).isEmpty()) {
            log.info("WhatsApp cliente {}: guardian=ES_TODO_SIN_NADA dijo «es todo» sin llevar ningún artículo; no se vacía nada", clienteId);
            return Optional.of(new RespuestaDePedido(TextosDePedido.todaviaNoLlevasNada(), false));
        }
        // R34: el cliente está contestando cuál de varias opciones (tallas o colores del mismo código) quiere.
        EleccionPendiente pendiente = eleccionPendiente.remove(clienteId);
        // R65: «¿cuántas hay de la 1?», «¿cuántas piezas tienes del great jeans talla 9?», «¿alcanza para 6?»: lo dice el sistema con el stock real.
        Optional<RespuestaDePedido> cuantasHay = alPreguntarExistencias(clienteId, texto, pendiente);
        if (cuantasHay.isPresent()) {
            return cuantasHay;
        }
        if (pendiente != null) {
            // R66: «otra cosa», «mejor otra cosa»: ya no quiere nada de esa lista; se suelta y se le pregunta qué busca.
            if (LecturaConListaALaVista.pideOtraCosa(texto)) {
                reintentosDeEleccion.remove(clienteId);
                ultimaBusqueda.remove(clienteId);
                log.info("WhatsApp cliente {}: guardian=OTRA_COSA no quiere nada de la lista; se suelta y se le pregunta qué busca", clienteId);
                return Optional.of(new RespuestaDePedido(TextosDePedido.estaBienDimeQueBuscas(), false));
            }
            // «quiero 1» ¿es la opción 1 o 1 pieza? No se adivina: se pregunta una cosa a la vez (máximo 2 veces, como las demás repeticiones).
            Integer ambiguo = LecturaDeCompra.numeroAmbiguoEnEleccion(texto);
            Integer vecesAmbiguo = reintentosDeEleccion.get(clienteId);
            if (ambiguo != null && ambiguo >= 1 && ambiguo <= pendiente.opciones().size() && (vecesAmbiguo == null || vecesAmbiguo < 2)) {
                reintentosDeEleccion.put(clienteId, (vecesAmbiguo == null ? 0 : vecesAmbiguo) + 1);
                eleccionPendiente.put(clienteId, pendiente);
                return Optional.of(new RespuestaDePedido(TextosDePedido.opcionOCantidad(ambiguo, pendiente.opciones().size()), false));
            }
            // Ronda QA 2026-12-09: con la lista a la vista, «de niño» / «para niña» / «solo juguetes» acota la búsqueda, no elige un artículo.
            if (LecturaDeCompra.esSoloCalificativo(texto) && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()) {
                reintentosDeEleccion.remove(clienteId);
                log.info("WhatsApp cliente {}: guardian=ACOTA_LA_LISTA «{}» acota lo que busca; se suelta la lista y sigue la IA", clienteId, texto);
                return Optional.empty();
            }
            // el cliente elige por su número en la lista (1, 2, 3…); el ID real del artículo solo lo conoce el sistema
            List<String> nombresDeLasOpciones = pendiente.opciones().stream().map(ArticuloParaPedido::nombre).toList();
            int i = LecturaDeCompra.eleccion(texto, nombresDeLasOpciones);
            // F3 (2026-12-10): «me gusta, me la podrías apartar» con UNA sola opción a la vista es esa (se confirma con «¿Es este?», nunca directo).
            if (i < 0 && pendiente.opciones().size() == 1 && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()
                    && LecturaDeCompra.pideEseArticulo(texto)) {
                i = 0;
            }
            // F6 (2026-12-10): «sí, muéstramelas» tras una lista pide VER más (no es el nombre de un artículo): la página siguiente si la hay;
            // si no, se suelta la lista y la IA le muestra.
            if (i < 0 && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty() && LecturaDeCompra.pideVerLaLista(texto)) {
                reintentosDeEleccion.remove(clienteId);
                UltimaBusqueda ultima = ultimaBusqueda.get(clienteId);
                if (ultima != null) {
                    return Optional.of(paginaParaVer(clienteId, ultima.categoria(), ultima.palabra(), ultima.siguiente()));
                }
                log.info("WhatsApp cliente {}: guardian=PIDE_VER_LA_LISTA «{}» tras una lista sin más páginas; se suelta la lista y la IA le muestra",
                        clienteId, limpiar(texto, MAX_NOMBRE));
                return Optional.empty();
            }
            boolean sinPrecioNiCantidadRara = !LecturaDeCompra.mencionaUnPrecio(texto) && !LecturaDeCompra.cantidadNoValida(texto);
            if (i >= 0) {
                reintentosDeEleccion.remove(clienteId);
                ArticuloParaPedido elegida = pendiente.opciones().get(i);
                // Ronda 2 (R2-A, QA 2026-12-10): «quiero 2 moto caja» / «2 moto caja» con la lista a la vista elige POR NOMBRE y dice cuántas:
                // esas piezas se leen con la misma lectura de «N <artículo>» que las demás ramas (antes se perdían: «¿Es este?» sin «2 × $100» y,
                // tras el «sí», «¿Cuántas piezas?»). Lo que dice AHORA gana a lo que ya traía la lista. «el 2», «la segunda» eligen por su
                // número: ese número es la opción, no las piezas. Una cantidad que no sirve («quiero 0 moto caja») se avisa y no se supone.
                boolean porSuNumero = LecturaDeCompra.eligePorNumero(texto);
                boolean cantidadQueNoSirve = !porSuNumero && LecturaDeCompra.cantidadNoValida(texto);
                // QA 2026-12-10: con la lista del sistema a la vista («Dime el número del que te guste» deja una elección pendiente), «quiero 1
                // carro de niño» se resuelve AQUÍ y el mensaje ya no llega a RecibirMensajeWhatsappService.alNombrarUnArticuloMostrado, que era
                // el único que guardaba las piezas dichas: tras sus «no», «el 3» volvía a preguntar «¿Cuántas piezas quieres?». Se guardan aquí.
                if (!porSuNumero && sinPrecioNiCantidadRara) {
                    recordarPiezasQueDijo(clienteId, texto);
                }
                Integer cantidad = cantidadQueNoSirve ? null : pendiente.cantidad();
                if (!porSuNumero && sinPrecioNiCantidadRara) {
                    Integer dichaAhora = LecturaDeCompra.piezasConElArticulo(texto, null);
                    if (dichaAhora != null && dichaAhora >= 1) {
                        cantidad = dichaAhora;
                    }
                }
                // Ronda QA 2026-12-09 (B): la lista no trae cantidad, pero el cliente ya dijo cuántas al pedir ESO («quiero 1 carro de niño»):
                // se propone con esas piezas y no se le vuelve a preguntar (solo si el artículo es de lo que pidió).
                if (cantidad == null && sinPrecioNiCantidadRara) {
                    cantidad = piezasDichasPara(clienteId, elegida);
                }
                return Optional.of(conAvisoDeCantidadInvalida(cantidadQueNoSirve && elegida.seOfrece(), conArticuloElegido(clienteId, elegida, cantidad, true)));
            }
            // R56 (2026-12-26): «¿a qué hora cierran?», «¿hacen envíos?» con la lista a la vista: la contesta la IA y la lista sigue esperando.
            if (LecturaDeCompra.esDudaDeLaTienda(texto) && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty() && !LecturaDeCompra.pidePersona(texto)
                    && !LecturaDeCompra.pideVerCampanaOCarrito(texto)) {
                eleccionPendiente.put(clienteId, pendiente);
                log.info("WhatsApp cliente {}: guardian=DUDA_CON_LISTA_A_LA_VISTA «{}» es de la tienda; contesta la IA y la lista sigue",
                        clienteId, limpiar(texto, MAX_NOMBRE));
                return Optional.empty();
            }
            // R57 (2026-12-26): «no», «ninguna, gracias» sueltan la lista (antes se repetía). Con carrito, «no gracias» sigue siendo «es todo».
            if (LecturaDeCompra.rechazaLaLista(texto)) {
                boolean llevaAlgo = !ventasEnCurso.lineas(clienteId).isEmpty();
                if (!llevaAlgo || !LecturaDeCompra.esFinDeCompra(texto)) {
                    reintentosDeEleccion.remove(clienteId);
                    return Optional.of(new RespuestaDePedido(TextosDePedido.sinElegirNinguno(llevaAlgo), false));
                }
            }
            // Ronda QA 2026-12-09 (D): «quiero ese carro» y en la lista hay 2 o 3 carros: el sistema no escoge uno ni repite toda la lista; se
            // los propone de uno en uno («¿Es este?»; con su «no», el siguiente). Con más de 3, o si nombra una categoría sin señalar lo que vio
            // («quiero bolsas»), sigue lo de siempre.
            if (sinPrecioNiCantidadRara && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty() && LecturaDeCompra.piezasDeMas(texto) == null) {
                List<Integer> nombra = LecturaDeCompra.opcionesQueNombra(texto, nombresDeLasOpciones);
                if (nombra.size() >= 2 && nombra.size() <= MAX_UNO_POR_UNO && !pideLaCategoria(texto)) {
                    reintentosDeEleccion.remove(clienteId);
                    Integer dicha = LecturaDeCompra.piezasConElArticulo(texto, null);   // R2-A: la misma lectura de «N <artículo>»
                    Integer cantidad = dicha != null && dicha >= 1 && dicha <= ValidadorDeSolicitud.MAX_CANTIDAD ? dicha : pendiente.cantidad();
                    List<Integer> ids = nombra.stream().map(k -> pendiente.opciones().get(k).id()).toList();
                    log.info("WhatsApp cliente {}: guardian=UNO_POR_UNO «{}» coincide con {} opciones de la lista; se le proponen de una en una",
                            clienteId, limpiar(texto, MAX_NOMBRE), ids.size());
                    // R2-B: si son TODAS las de la lista (en su orden), «el 2» sigue siendo el 2 que vio.
                    return Optional.of(empezarUnoPorUno(clienteId, ids, cantidad, ids.size() == pendiente.opciones().size()));
                }
            }
            // Hueco 1: «es todo» con la elección esperando y el carrito VACÍO: no hay nada que cerrar. No se suelta la elección (antes la IA contestaba
            // y escogía la opción 1 por su cuenta): se repiten las opciones. No cuenta como intento fallido.
            if (LecturaDeCompra.esFinDeCompra(texto) && ventasEnCurso.lineas(clienteId).isEmpty()) {
                eleccionPendiente.put(clienteId, pendiente);
                Optional<PreciosDeCampana> pcFin = preciosDe(clienteId);
                List<String> renglonesFin = pendiente.opciones().stream()
                        .map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(pcFin, o) + codigoEnOpcion(o)).toList();
                return Optional.of(new RespuestaDePedido(TextosDePedido.repiteOpciones(renglonesFin), false));
            }
            // Escribió el nombre de OTRO artículo («camioneta friccion» con la LANCHA CARROS esperando): se busca ese, no se repiten las opciones.
            // F3/F4 (2026-12-10): «me la apartas», «solo quiero 2» NO nombran otro artículo («gusta», «solo» no son productos): se le repiten
            // las opciones (o se le aclara opción vs. piezas) en vez de «No encontré «solo» en la tienda».
            boolean noNombraNada = LecturaDeCompra.pideEseArticulo(texto) || LecturaDeCompra.cantidadDicha(texto) != null;
            if (!noNombraNada && !LecturaDeCompra.esFinDeCompra(texto) && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()
                    && !LecturaDeCompra.pideVerCampanaOCarrito(texto) && !LecturaDeCompra.pidePersona(texto)) {
                Optional<RespuestaDePedido> otro = otroArticuloPorNombre(clienteId, texto, pendiente);
                if (otro.isPresent()) {
                    return otro;
                }
            }
            // No eligió con un número ni con el color o la talla («sí», «ese», «cualquiera», «la bonita»…). Si es un mensaje corto que no pide
            // otra cosa, NO se suelta la espera ni se deja a la IA (que elegía sola la opción 1): se le repiten las opciones, máximo 2 veces.
            String claro = TextosDePedido.clave(texto);
            if (!claro.isBlank() && claro.split(" ").length <= 8 && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()
                    && !LecturaDeCompra.esFinDeCompra(texto) && !LecturaDeCompra.pideVerCampanaOCarrito(texto)
                    && !LecturaDeCompra.pidePersona(texto)) {
                Integer previos = reintentosDeEleccion.get(clienteId);
                int intentos = (previos == null ? 0 : previos) + 1;
                if (intentos <= 2) {
                    reintentosDeEleccion.put(clienteId, intentos);
                    eleccionPendiente.put(clienteId, pendiente);
                    Optional<PreciosDeCampana> pc = preciosDe(clienteId);
                    List<String> renglones = pendiente.opciones().stream()
                            .map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(pc, o)
                                    + codigoEnOpcion(o)).toList();
                    return Optional.of(new RespuestaDePedido(TextosDePedido.repiteOpciones(renglones), false));
                }
            }
            reintentosDeEleccion.remove(clienteId);
            // contestó otra cosa: se suelta la espera y sigue la lectura normal
        }
        Optional<RespuestaDePedido> variosCodigos = variosCodigosEnUnMensaje(clienteId, texto);
        if (variosCodigos.isPresent()) {
            return variosCodigos;
        }
        for (String candidato : LecturaDeCompra.candidatosDeCodigo(texto)) {
            List<ArticuloParaPedido> opciones = leerOpcionesPorCodigo(candidato);
            if (opciones.isEmpty()) {
                continue;
            }
            Integer cantidad = LecturaDeCompra.piezasConElArticulo(texto, candidato);   // R2-A: la misma lectura de «N <artículo>»
            boolean cantidadQueNoSirve = LecturaDeCompra.cantidadNoValida(texto, candidato);
            ArticuloParaPedido elegido = opciones.size() == 1 ? opciones.get(0) : unaSolaOpcion(texto, opciones);
            if (elegido != null) {
                // «agrega 1 más del teléfono licencia» (el sistema le agrega el código del artículo que ya se le mostró): son piezas DE MÁS sobre
                // las que ya lleva; el carrito guarda el total (QA 2026-12-09, 8 → 1).
                Integer deMas = LecturaDeCompra.piezasDeMas(texto.replace(candidato, " "));
                if (deMas != null && !LecturaDeCompra.mencionaUnPrecio(texto.replace(candidato, " "))) {
                    cantidad = piezasEnElCarrito(clienteId, elegido.id()) + deMas;
                }
                // Ronda QA 2026-12-09 (B): «quiero ese carro» (el sistema le pone el código del que se le mostró) sin decir cuántas, y ya las había
                // dicho al pedir ESO («quiero 1 carro de niño»): se conservan; no se le vuelve a preguntar cuántas piezas.
                if (cantidad == null && deMas == null && !cantidadQueNoSirve && !LecturaDeCompra.mencionaUnPrecio(texto.replace(candidato, " "))) {
                    cantidad = piezasDichasPara(clienteId, elegido);
                }
                unoPorUno.remove(clienteId);   // nombró uno concreto: lo de «uno por uno» ya no sigue
                // O2 (#1): «quiero el LCC-236 a $10»: el precio no es la cantidad ni se cambia (el código se quita antes de leer el precio).
                Optional<RespuestaDePedido> porPrecio = siDijoUnPrecio(clienteId, elegido, cantidad, texto.replace(candidato, " "), true);
                if (porPrecio.isPresent()) {
                    return porPrecio;
                }
                return Optional.of(conAvisoDeCantidadInvalida(cantidadQueNoSirve && elegido.seOfrece(), conArticuloElegido(clienteId, elegido, cantidad, true)));
            }
            // Varias tallas o colores a la venta con ese código: antes esto se dejaba a la IA (y la IA se saltaba el carrito). Ahora pregunta
            // el sistema y guarda la cantidad que ya dijo, para no volver a preguntarla.
            soltarEsperaDeCantidad(clienteId);
            eleccionPendiente.put(clienteId, new EleccionPendiente(opciones, cantidad));
            Optional<PreciosDeCampana> preciosOpciones = preciosDe(clienteId);
            List<String> renglones = opciones.stream()
                    .map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(preciosOpciones, o)).toList();
            return Optional.of(conAvisoDeCantidadInvalida(cantidadQueNoSirve,
                    new RespuestaDePedido(TextosDePedido.cualOpcion(renglones, opciones.get(0).codigoBarras()), false)));
        }
        Integer esperando = articuloEsperandoCantidad.get(clienteId);
        if (esperando != null) {
            return esperaDeCantidad(clienteId, esperando, texto);
        }
        // O3 (caso 1): «otra más», «quiero 3 más» sin nada esperando y con UN solo artículo en el carrito: son piezas de más de ese artículo.
        return piezasDeMasDelUnico(clienteId, texto);
    }

    /**
     * O2 + O3 (caso 4, 2026-12-04): la respuesta a «¿Cuántas piezas quieres?» de {@code esperando}.
     * <ul>
     *   <li>Un precio no es la cantidad ni se cambia («a $10», «¿me lo dejas en 80?»).</li>
     *   <li>«No», «claro que no», «cancelar» sueltan ESE artículo sin despedirse; «es todo» con otros artículos en el carrito lo deja sin
     *   agregar y enseña el carrito.</li>
     *   <li>Una pregunta de otra cosa («dime cuántas hay») la contesta la IA y la espera sigue; un saludo se contesta y no cuenta.</li>
     *   <li>Lo que no se entiende («0», «-3», «un montón», «ya», «es todo» sin nada, «este…») se vuelve a preguntar; a la 2.ª vez con la
     *   salida clara (un número o «cancelar»); a la 3.ª se suelta (salvo una cantidad que no sirve: esa se sigue explicando).</li>
     * </ul>
     */
    private Optional<RespuestaDePedido> esperaDeCantidad(long clienteId, int esperando, String texto) {
        Optional<ArticuloParaPedido> enEspera = leerArticulo(esperando);
        if (enEspera.isEmpty()) {
            soltarEsperaDeCantidad(clienteId);
            Integer cantidad = LecturaDeCompra.cantidad(texto, null);
            if (cantidad == null && LecturaDeCompra.esAfirmacion(texto)) {
                cantidad = 1;
            }
            return cantidad == null ? Optional.empty() : Optional.of(agregarOPreguntarOtraCantidad(clienteId, esperando, cantidad));
        }
        ArticuloParaPedido a = enEspera.get();
        String nombre = limpiar(a.nombre(), MAX_NOMBRE);
        boolean sinCodigo = LecturaDeCompra.candidatosDeCodigo(texto).isEmpty();
        if (LecturaDeCompra.mencionaUnPrecio(texto) && sinCodigo
                && (LecturaDeCompra.soloHablaDelPrecio(texto) || LineaSolicitada.mencionaAlgoDe(texto, a.nombre()))) {
            Optional<RespuestaDePedido> porPrecio = siDijoUnPrecio(clienteId, a, LecturaDeCompra.cantidad(texto, null), texto, true);
            if (porPrecio.isPresent()) {
                reintentosDeCantidad.remove(clienteId);
                return porPrecio;
            }
        }
        boolean noSirve = LecturaDeCompra.cantidadNoValida(texto) && !esPreguntaLibre(texto);
        if (LecturaDeCompra.noLoQuiere(texto)) {
            return Optional.of(noAgregarEste(clienteId, nombre, "CANTIDAD_CANCELADA"));
        }
        if (LecturaDeCompra.esFinDeCompra(texto) && !ventasEnCurso.lineas(clienteId).isEmpty()) {
            soltarEsperaDeCantidad(clienteId);
            colaPorNombre.remove(clienteId);
            log.info("WhatsApp cliente {}: guardian=ES_TODO_SIN_CANTIDAD dijo «es todo» sin decir las piezas del artículo {}; no se agrega y se le "
                    + "enseña su carrito", clienteId, esperando);
            RespuestaDePedido carrito = resumenDelCarrito(clienteId);
            return Optional.of(new RespuestaDePedido(TextosDePedido.sinAgregarEsTodo(nombre) + "\n\n" + carrito.texto(), carrito.requiereAtencion(),
                    carrito.borradorPendiente()));
        }
        // Ronda QA 2026-12-09: «quiero cien telefono licencia» con las piezas de OTRO artículo esperando: el 100 no es de ese; se suelta la espera
        // y el mensaje se lee como un pedido nuevo.
        if (sinCodigo && LecturaDeCompra.quiereComprar(texto) && nombraOtroArticulo(texto, a)) {
            soltarEsperaDeCantidad(clienteId);
            return Optional.empty();
        }
        // F20 y R74: «¿cuántas piezas tienes?» la contesta el sistema (sí hay, sin decir cuántas) y la espera de cantidad SIGUE (antes se perdía).
        if (sinCodigo && LecturaDeCompra.preguntaCuantasHay(texto)) {
            log.info("WhatsApp cliente {}: guardian=CUANTAS_HAY preguntó cuántas hay del artículo {} esperando sus piezas; se le dice si hay", clienteId, esperando);
            reintentosDeCantidad.remove(clienteId);
            if (!a.seOfrece()) {
                soltarEsperaDeCantidad(clienteId);
                return Optional.of(conArticuloElegido(clienteId, a, null));
            }
            return Optional.of(new RespuestaDePedido(TextosDePedido.siHayYCuantasQuiere(nombre), false));
        }
        LecturaDeCompra.CantidadDicha dicha = sinCodigo ? LecturaDeCompra.cantidadDicha(texto) : null;
        if (dicha != null) {
            soltarEsperaDeCantidad(clienteId);
            int piezas = dicha.deMas() ? piezasEnElCarrito(clienteId, esperando) + dicha.piezas() : dicha.piezas();
            return Optional.of(agregarOPreguntarOtraCantidad(clienteId, esperando, piezas));
        }
        if (!noSirve && sinCodigo && !LecturaDeCompra.pideVerCampanaOCarrito(texto) && !LecturaDeCompra.esFinDeCompra(texto)
                && LecturaDeCompra.hablaDeOtraCosa(texto)) {
            log.info("WhatsApp cliente {}: guardian=OTRA_PREGUNTA preguntó otra cosa esperando las piezas del artículo {}; la contesta la IA y la "
                    + "espera sigue", clienteId, esperando);
            return Optional.empty();
        }
        if (com.ventas.key.hexagonal.whatsapp.dominio.modelo.ContextoDeCampana.esSaludo(texto) && sinCodigo && !noSirve
                && LecturaDeCompra.cantidad(texto, null) == null) {
            return Optional.of(new RespuestaDePedido(TextosDePedido.saludoConCantidadPendiente(nombre), false));
        }
        boolean noSeEntiende = noSirve || LecturaDeCompra.esSoloYa(texto)
                || (LecturaDeCompra.esFinDeCompra(texto) && ventasEnCurso.lineas(clienteId).isEmpty())
                || (sinCodigo && !LecturaDeCompra.esAfirmacion(texto) && LecturaDeCompra.esRespuestaSinContenido(texto));
        if (noSeEntiende) {
            Integer previos = reintentosDeCantidad.get(clienteId);
            int intentos = (previos == null ? 0 : previos) + 1;
            if (intentos >= 3 && !noSirve) {
                soltarEsperaDeCantidad(clienteId);
                log.info("WhatsApp cliente {}: guardian=CANTIDAD_SIN_ENTENDER no se entendió 3 veces cuántas piezas quiere del artículo {}; se suelta",
                        clienteId, esperando);
                return Optional.of(new RespuestaDePedido(TextosDePedido.noSeAgregoPorNoEntender(nombre), false));
            }
            reintentosDeCantidad.put(clienteId, intentos);
            String pregunta = intentos >= 2 ? TextosDePedido.salidaDeCantidad(nombre) : TextosDePedido.cuantasPiezasDe(nombre);
            return Optional.of(new RespuestaDePedido(noSirve ? TextosDePedido.cantidadInvalida() + " " + pregunta : pregunta, false));
        }
        // Una pregunta libre sin cantidad («¿de qué material es?») la contesta la IA y la espera sigue.
        if (sinCodigo && esPreguntaLibre(texto) && !LecturaDeCompra.quiereComprar(texto) && !LecturaDeCompra.preguntaSiHay(texto)
                && !LecturaDeCompra.pideVerCampanaOCarrito(texto) && LecturaDeCompra.cantidad(texto, null) == null) {
            return Optional.empty();
        }
        Integer cantidad = LecturaDeCompra.cantidad(texto, null);
        if (cantidad == null && LecturaDeCompra.esAfirmacion(texto)) {
            cantidad = 1;   // «sí» sin número: 1 pieza por defecto (decisión del dueño)
        }
        soltarEsperaDeCantidad(clienteId);
        if (cantidad != null) {
            return Optional.of(agregarOPreguntarOtraCantidad(clienteId, esperando, cantidad));
        }
        return Optional.empty();   // dijo otra cosa: se suelta la espera y la atiende la conversación normal
    }

    /**
     * O3 (caso 1): «otra más», «quiero 3 más», «otras 2» (TODO el mensaje) sin nada esperando y con UN solo artículo en el carrito: son piezas
     * de más de ese artículo (el carrito guarda el total). Pasa por «¿Es este?» y por el stock: si ya lleva todas las que hay, se le dice.
     * Vacío si hay otra cosa esperando, si lleva varios artículos (ahí lo aclara la IA) o si no dijo así la cantidad.
     */
    private Optional<RespuestaDePedido> piezasDeMasDelUnico(long clienteId, String texto) {
        if (!LecturaDeCompra.candidatosDeCodigo(texto).isEmpty() || LecturaDeCompra.mencionaUnPrecio(texto)) {
            return Optional.empty();
        }
        LecturaDeCompra.CantidadDicha dicha = LecturaDeCompra.cantidadDicha(texto);
        if (dicha == null || !dicha.deMas() || confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                || articuloEsperandoCantidad.containsKey(clienteId) || hayResumenEsperando(clienteId)) {
            return Optional.empty();
        }
        List<LineaEnCurso> lineas = ventasEnCurso.lineas(clienteId);
        if (lineas.size() != 1) {
            return Optional.empty();
        }
        Optional<ArticuloParaPedido> a = leerArticulo(lineas.get(0).articuloId());
        if (a.isEmpty()) {
            return Optional.empty();
        }
        log.info("WhatsApp cliente {}: guardian=PIEZAS_DE_MAS pidió {} más del único artículo de su carrito ({}); se propone el total",
                clienteId, dicha.piezas(), a.get().id());
        return Optional.of(conArticuloElegido(clienteId, a.get(), lineas.get(0).cantidad() + dicha.piezas()));
    }

    /**
     * «Quiero 2 de este Z11-01 y 2 de este FF120#»: DOS códigos (o más) en el mismo mensaje. Antes solo se leía el primero que existiera y el
     * otro se ignoraba. Cada código lleva SU cantidad (el número que está junto a él; sin número, 1). Lo que no se puede vender se avisa por
     * nombre, lo ambiguo (varias tallas o colores) se pide aparte y lo demás se agrega; el carrito que se muestra es el de al final.
     * Vacío si el mensaje trae menos de dos códigos que existan (sigue el camino normal de un solo código).
     */
    private Optional<RespuestaDePedido> variosCodigosEnUnMensaje(long clienteId, String texto) {
        List<String> candidatos = LecturaDeCompra.candidatosDeCodigo(texto);
        if (candidatos.size() < 2) {
            return Optional.empty();
        }
        List<String> encontrados = new java.util.ArrayList<>();
        List<List<ArticuloParaPedido>> opcionesDe = new java.util.ArrayList<>();
        for (String c : candidatos) {
            List<ArticuloParaPedido> o = leerOpcionesPorCodigo(c);
            if (!o.isEmpty()) {
                encontrados.add(c);
                opcionesDe.add(o);
            }
        }
        if (encontrados.size() < 2) {
            return Optional.empty();
        }
        soltarEsperaDeCantidad(clienteId);
        // Cada código con su tramo del mensaje (desde el código anterior hasta él): ahí está su cantidad.
        List<String> tramos = new java.util.ArrayList<>();
        int desde = 0;
        for (String c : encontrados) {
            int pos = texto.indexOf(c, desde);
            int fin = pos < 0 ? texto.length() : pos + c.length();
            tramos.add(texto.substring(Math.min(desde, texto.length()), fin));
            desde = fin;
        }
        // O2 (#1): «el Z11-01 y el FF120# a $10 cada uno»: un precio que no es el de la tienda no se acepta ni se toma como cantidad.
        Optional<RespuestaDePedido> regateo = regateoConVariosCodigos(clienteId, texto, encontrados, opcionesDe, tramos);
        if (regateo.isPresent()) {
            return regateo;
        }
        StringBuilder avisos = new StringBuilder();
        String ultimoCarrito = null;
        for (int i = 0; i < encontrados.size(); i++) {
            String c = encontrados.get(i);
            String tramo = tramos.get(i);
            Integer cantidad = LecturaDeCompra.piezasConElArticulo(tramo, c);   // R2-A: la misma lectura de «N <artículo>»
            List<ArticuloParaPedido> opciones = opcionesDe.get(i);
            ArticuloParaPedido elegido = opciones.size() == 1 ? opciones.get(0) : unaSolaOpcion(tramo, opciones);
            if (elegido == null) {
                avisos.append("De «").append(limpiar(opciones.get(0).nombre(), MAX_NOMBRE))
                        .append("» hay varias opciones: dime cuál quieres (mándame su código de barras ")
                        .append(limpiar(c, MAX_NOMBRE)).append(" solo) y lo agrego.\n");
                continue;
            }
            // O2 (E03): «0», «-3», «un montón» o más del tope de piezas: ese artículo no se agrega (nunca se supone 1); los demás sí.
            boolean pasaDelTope = cantidad != null && cantidad > ValidadorDeSolicitud.MAX_CANTIDAD;
            if (elegido.seOfrece() && (pasaDelTope || LecturaDeCompra.cantidadNoValida(tramo, c))) {
                avisos.append("«").append(TextosDePedido.producto(limpiar(elegido.nombre(), MAX_NOMBRE))).append("»: ")
                        .append(TextosDePedido.noAgregadoPorCantidad(pasaDelTope)).append('\n');
                continue;
            }
            RespuestaDePedido r = agregarArticulo(clienteId, new LineaSolicitada(elegido.id(), cantidad == null ? 1 : cantidad));
            if (elegido.seOfrece() && elegido.stock() >= (cantidad == null ? 1 : cantidad)) {
                ultimoCarrito = r.texto();
            } else {
                avisos.append("«").append(TextosDePedido.producto(limpiar(elegido.nombre(), MAX_NOMBRE))).append("»: ").append(r.texto()).append('\n');
            }
        }
        String cuerpo = (avisos.length() == 0 ? "" : avisos.toString().trim() + "\n\n") + (ultimoCarrito == null ? "" : ultimoCarrito);
        return Optional.of(new RespuestaDePedido(cuerpo.trim(), false));
    }

    /**
     * O2 (#1): varios códigos en un mensaje y un precio que NO es el de ninguno de esos artículos (ni el total de las piezas que dijo de él), o
     * dicho con letra («cien pesos»): no se agrega nada y se le dan los precios reales de lo que se puede vender. Vacío si no dijo precio, si
     * el precio sí es el de alguno (solo lo repitió) o si nada de lo que pidió se puede vender (eso lo explica el camino de siempre).
     */
    private Optional<RespuestaDePedido> regateoConVariosCodigos(long clienteId, String texto, List<String> codigos,
                                                               List<List<ArticuloParaPedido>> opcionesDe, List<String> tramos) {
        String sinCodigos = texto;
        for (String c : codigos) {
            sinCodigos = sinCodigos.replace(c, " ");
        }
        if (!LecturaDeCompra.mencionaUnPrecio(sinCodigos)) {
            return Optional.empty();
        }
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        List<Double> dichos = LecturaDeCompra.preciosMencionados(sinCodigos);
        boolean regatea = dichos.isEmpty();
        for (double d : dichos) {
            boolean deAlguno = false;
            for (int i = 0; i < codigos.size() && !deAlguno; i++) {
                Integer piezas = LecturaDeCompra.piezasConElArticulo(tramos.get(i), codigos.get(i));
                for (ArticuloParaPedido o : opcionesDe.get(i)) {
                    if (esSuPrecio(pc, o, piezas, d)) {
                        deAlguno = true;
                        break;
                    }
                }
            }
            if (!deAlguno) {
                regatea = true;
                break;
            }
        }
        if (!regatea) {
            return Optional.empty();
        }
        List<String> renglones = new ArrayList<>();
        for (List<ArticuloParaPedido> opciones : opcionesDe) {
            opciones.stream().filter(ArticuloParaPedido::seOfrece).limit(3)
                    .forEach(o -> renglones.add(TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(pc, o) + codigoEnOpcion(o)));
        }
        if (renglones.isEmpty()) {
            return Optional.empty();
        }
        log.info("WhatsApp cliente {}: guardian=REGATEO dijo un precio que no es el de los artículos de sus códigos; no se agrega nada", clienteId);
        return Optional.of(new RespuestaDePedido(TextosDePedido.preciosNoSeCambian(renglones), false));
    }

    /**
     * Agrega el artículo; si SÍ se ofrece pero no alcanzan las piezas que pidió, NO se pierde el artículo: sigue esperando otra cantidad
     * («quiero 2» → «no alcanza» → «quiero 1» agrega ESE artículo, no otro).
     */
    private RespuestaDePedido agregarOPreguntarOtraCantidad(long clienteId, int articuloId, int cantidad) {
        Optional<ArticuloParaPedido> x = leerArticulo(articuloId);
        // O2 (E03): «mil» (más del tope de piezas por artículo) se trata igual que «no alcanza»: antes salía «No encontré ese artículo».
        if (x.isPresent() && x.get().seOfrece() && cantidad > ValidadorDeSolicitud.MAX_CANTIDAD) {
            esperarCantidad(clienteId, articuloId);
            return new RespuestaDePedido(TextosDePedido.cantidadNoAlcanza(), false);
        }
        // O3 (caso 1): más piezas de las que hay: se le dice cuántas tiene y se le ofrecen esas (o que ya las lleva todas), antes del «sí».
        if (x.isPresent() && x.get().seOfrece() && x.get().stock() < cantidad) {
            Optional<RespuestaDePedido> soloHay = siNoAlcanza(clienteId, x.get(), cantidad);
            if (soloHay.isPresent()) {
                return soloHay.get();
            }
            esperarCantidad(clienteId, articuloId);
            return new RespuestaDePedido(TextosDePedido.cantidadNoAlcanza(), false);
        }
        ofertaDeStock.remove(clienteId);
        return agregarArticulo(clienteId, new LineaSolicitada(articuloId, cantidad));
    }

    // ─────────────── O3 (2026-12-04): stock antes del «sí», la espera de la cantidad y lo que el sistema tiene pendiente ───────────────

    /** Suelta la espera de «¿cuántas piezas?» junto con sus intentos. */
    private void soltarEsperaDeCantidad(long clienteId) {
        articuloEsperandoCantidad.remove(clienteId);
        reintentosDeCantidad.remove(clienteId);
    }

    /** Empieza a esperar «¿cuántas piezas?» de ese artículo (desde cero: sin intentos, sin oferta de stock ni «¿de cuál quitar?»). */
    private void esperarCantidad(long clienteId, int articuloId) {
        articuloEsperandoCantidad.put(clienteId, articuloId);
        reintentosDeCantidad.remove(clienteId);
        ofertaDeStock.remove(clienteId);
        quitarPendiente.remove(clienteId);
    }

    /** Cuántas piezas de ese artículo lleva ya en el carrito (0 si no lo lleva o si no se pudo leer). */
    private int piezasEnElCarrito(long clienteId, int articuloId) {
        try {
            return ventasEnCurso.lineas(clienteId).stream().filter(l -> l.articuloId() == articuloId).mapToInt(LineaEnCurso::cantidad).sum();
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo leer cuántas piezas lleva del artículo {} ({})", clienteId, articuloId, e.toString());
            return 0;
        }
    }

    /**
     * La cantidad que dijo junto con su «sí» («sí, 3», «sí, dame 50», «sí, 2 más»); si no dijo ninguna (o lo que dijo es un precio o un código),
     * la que ya tenía la confirmación ({@code previa}, puede ser null). «N más» se suma a las que ya lleva (el carrito guarda el total).
     */
    private Integer cantidadConSuSi(long clienteId, ArticuloParaPedido a, String texto, Integer previa) {
        if (LecturaDeCompra.mencionaUnPrecio(texto) || !LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()) {
            return previa;
        }
        LecturaDeCompra.CantidadDicha dicha = LecturaDeCompra.cantidadDicha(texto);
        if (dicha == null) {
            return previa;
        }
        return dicha.deMas() ? piezasEnElCarrito(clienteId, a.id()) + dicha.piezas() : dicha.piezas();
    }

    /**
     * O3 (caso 4): «no», «claro que no», «cancelar» sobre el artículo que se proponía o del que se esperaban las piezas: se suelta ESE artículo
     * con amabilidad, sin despedirse (nunca ##FAREWELL##) y sin tocar lo que ya lleva; si quedaban otros artículos de un mismo mensaje, sigue
     * con el siguiente.
     */
    private RespuestaDePedido noAgregarEste(long clienteId, String nombre, String motivo) {
        reintentosDeConfirmacion.remove(clienteId);
        confirmacionPendiente.remove(clienteId);
        precioOPiezas.remove(clienteId);
        ofertaDeStock.remove(clienteId);
        soltarEsperaDeCantidad(clienteId);
        unoPorUno.remove(clienteId);   // Ronda QA 2026-12-09: ya no quiere: no se le siguen enseñando los demás
        log.info("WhatsApp cliente {}: guardian={} ya no quiere el artículo que se le proponía; se suelta sin despedirse", clienteId, motivo);
        return conSiguienteDeLaCola(clienteId, new RespuestaDePedido(TextosDePedido.noAgregoEste(nombre, resumenConTotal(clienteId)), false));
    }

    /**
     * Después de quitar piezas con algo esperando respuesta («¿Es este?» o «¿cuántas piezas?»), se le recuerda lo pendiente: así no se queda
     * colgada la pregunta anterior.
     */
    private RespuestaDePedido conLoPendiente(long clienteId, RespuestaDePedido r) {
        ConfirmacionPendiente c = confirmacionPendiente.get(clienteId);
        if (c != null) {
            return new RespuestaDePedido(r.texto() + "\n\n" + TextosDePedido.sigoEsperandoSiEsEste(limpiar(c.articulo().nombre(), MAX_NOMBRE)),
                    r.requiereAtencion(), r.borradorPendiente());
        }
        Integer esperando = articuloEsperandoCantidad.get(clienteId);
        if (esperando != null) {
            Optional<ArticuloParaPedido> a = leerArticulo(esperando);
            if (a.isPresent()) {
                return new RespuestaDePedido(r.texto() + "\n\n" + TextosDePedido.cuantasPiezasDe(limpiar(a.get().nombre(), MAX_NOMBRE)),
                        r.requiereAtencion(), r.borradorPendiente());
            }
        }
        return r;
    }

    @Override
    public boolean yaEsperaRespuestaDe(long clienteId, int articuloId) {
        try {
            ConfirmacionPendiente c = confirmacionPendiente.get(clienteId);
            if (c != null && c.articulo() != null && c.articulo().id() == articuloId) {
                return true;
            }
            Integer esperando = articuloEsperandoCantidad.get(clienteId);
            return esperando != null && esperando == articuloId;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * O3 (caso 1, decisión del dueño): pidió MÁS piezas de las que hay ({@code cantidad} es el total que quedaría en el carrito). Es el único
     * caso en que se dice cuántas hay: «solo tengo N», y se ofrecen esas con su cuenta (se confirma con N; «sí», «N», «dame todas» o un número
     * de 1 a N las agregan). Si ya lleva todas las que hay, se le dice y no se agrega nada. Nunca se propone un total imposible.
     * Vacío si el artículo no se ofrece, si la cantidad pasa del tope o si sí alcanza (sigue el camino de siempre).
     */
    private Optional<RespuestaDePedido> siNoAlcanza(long clienteId, ArticuloParaPedido articulo, int cantidad) {
        Optional<ArticuloParaPedido> fresco = leerArticulo(articulo.id());
        if (fresco.isEmpty() || !fresco.get().seOfrece() || cantidad > ValidadorDeSolicitud.MAX_CANTIDAD || cantidad <= fresco.get().stock()) {
            return Optional.empty();
        }
        ArticuloParaPedido a = fresco.get();
        int hay = a.stock();
        int lleva = piezasEnElCarrito(clienteId, a.id());
        String nombre = limpiar(a.nombre(), MAX_NOMBRE);
        soltarEsperaDeCantidad(clienteId);
        precioOPiezas.remove(clienteId);
        reintentosDeConfirmacion.remove(clienteId);
        if (lleva >= hay) {
            confirmacionPendiente.remove(clienteId);
            ofertaDeStock.remove(clienteId);
            // Si el stock bajó por debajo de lo que lleva, el carrito se ajusta (y se le avisa) antes de contestarle.
            String aviso = depurarCarrito(clienteId).orElse(null);
            int ahora = piezasEnElCarrito(clienteId, a.id());
            String resumen = resumenConTotal(clienteId);
            String texto = ahora > 0 ? TextosDePedido.yaLlevasTodas(nombre, ahora, resumen)
                    : resumen.isBlank() ? TextosDePedido.teAyudoABuscar() : TextosDePedido.llevasYAlgoMas(resumen);
            log.info("WhatsApp cliente {}: guardian=SIN_MAS_PIEZAS pidió {} del artículo {} y ya lleva todas las que hay; no se agrega nada",
                    clienteId, cantidad, a.id());
            return Optional.of(conSiguienteDeLaCola(clienteId, new RespuestaDePedido(aviso == null ? texto : aviso + "\n\n" + texto, false)));
        }
        confirmacionPendiente.put(clienteId, new ConfirmacionPendiente(a, hay));
        ofertaDeStock.put(clienteId, new OfertaDeStock(a.id(), hay));
        log.info("WhatsApp cliente {}: guardian=SOLO_HAY pidió {} del artículo {} y no alcanzan; se le ofrecen las que hay antes del «sí»",
                clienteId, cantidad, a.id());
        return Optional.of(new RespuestaDePedido(TextosDePedido.soloTengo(nombre, cantidad, hay, lleva, a.precioBase(),
                precioQueSeCobra(preciosDe(clienteId), a), a.codigoBarras()), false));
    }

    /**
     * R34: el cliente dio el código y varias opciones lo comparten; esperando a que diga cuál (con la cantidad que ya dijo, o null).
     * R65: {@code preguntoCuantas} = preguntó cuántas hay sin decir de cuál: el número que diga ahora es para contestarle eso (con las piezas que
     * necesita en {@code cantidad}, si las dijo). Falta en lo guardado antes de este cambio = false.
     */
    record EleccionPendiente(List<ArticuloParaPedido> opciones, Integer cantidad, boolean preguntoCuantas) {

        EleccionPendiente(List<ArticuloParaPedido> opciones, Integer cantidad) {
            this(opciones, cantidad, false);
        }
    }

    private final EstadoPorCliente<EleccionPendiente> eleccionPendiente;

    /** La última lista que armó el sistema para «ver»: por dónde seguir si pide «ver más». */
    record UltimaBusqueda(String categoria, String palabra, int siguiente) {
    }

    private final EstadoPorCliente<UltimaBusqueda> ultimaBusqueda;
    private static final int TAMANO_DE_LISTA = 5;

    @Override
    public java.util.List<String> categoriasParaLaIa() {
        try {
            return catalogo.categoriasDisponibles();
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    /** La categoría que dijo la IA solo vale si existe de verdad en el catálogo (sin importar mayúsculas ni acentos). */
    private String categoriaReal(String dicha) {
        if (dicha == null) {
            return null;
        }
        String buscada = TextosDePedido.clave(dicha);
        for (String c : categoriasParaLaIa()) {
            if (TextosDePedido.clave(c).equals(buscada)) {
                return c;
            }
        }
        // R71: la escribió en singular, en plural o sin una letra («JUGUETE», «JUGETES»): es la misma.
        for (String c : categoriasParaLaIa()) {
            if (com.ventas.key.hexagonal.whatsapp.dominio.modelo.CategoriasDeLaTienda.esLaMisma(c, dicha)) {
                return c;
            }
        }
        return null;
    }

    /** R71: la categoría de juguetes si el cliente solo pidió juguetes y dijo para quién; null en cualquier otro caso. */
    private String juguetesPara(Optional<com.ventas.key.hexagonal.whatsapp.dominio.modelo.LecturaParaVer.TipoParaAlguien> pedido) {
        return pedido.isPresent() && com.ventas.key.hexagonal.whatsapp.dominio.modelo.CategoriasDeLaTienda.esDeJuguetes(pedido.get().tipo())
                ? categoriaReal(pedido.get().tipo()) : null;
    }

    @Override
    public RespuestaDePedido alQuererVer(long clienteId, com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaPedida busqueda, String textoDelCliente) {
        var pedido = com.ventas.key.hexagonal.whatsapp.dominio.modelo.LecturaParaVer.tipoParaAlguien(textoDelCliente);
        String juguetes = juguetesPara(pedido);
        String paraQuien = juguetes == null ? null : pedido.get().paraQuien();
        if (juguetes == null && categoriaReal(busqueda.categoria()) == null && busqueda.palabras().isEmpty()) {
            paraQuien = com.ventas.key.hexagonal.whatsapp.dominio.modelo.LecturaParaVer.juguetesConSoloParaQuien(textoDelCliente, busqueda.palabra()).orElse(null);
            juguetes = paraQuien == null ? null : categoriaReal("juguetes");
        }
        if (juguetes == null) {
            return alQuererVer(clienteId, busqueda);
        }
        log.info("WhatsApp cliente {}: guardian=JUGUETES_PARA la IA entendió categoría={} palabra={}; el cliente pidió juguetes para {}", clienteId,
                busqueda.categoria(), busqueda.palabra(), paraQuien);
        return paginaParaVer(clienteId, juguetes, paraQuien, 0);
    }

    @Override
    public Optional<RespuestaDePedido> alQuererVerUnTipo(long clienteId, String texto) {
        if (texto == null || confirmacionPendiente.containsKey(clienteId) || articuloEsperandoCantidad.containsKey(clienteId)) {
            return Optional.empty();
        }
        try {
            var pedido = com.ventas.key.hexagonal.whatsapp.dominio.modelo.LecturaParaVer.tipoParaAlguien(texto);
            String categoria = juguetesPara(pedido);
            String palabra = categoria != null ? pedido.get().paraQuien()
                    : com.ventas.key.hexagonal.whatsapp.dominio.modelo.LecturaParaVer.meInteresan(texto).orElse(null);
            if (palabra == null || catalogo.buscarParaVer(categoria, palabra, 0, 1).isEmpty()) {
                return Optional.empty();   // no es de aquí, o no hay nada de eso: la IA puede proponer algo parecido
            }
            log.info("WhatsApp cliente {}: guardian=QUIERE_VER_UN_TIPO categoría={} palabra={}; el sistema arma la lista sin la IA", clienteId, categoria, palabra);
            return Optional.of(paginaParaVer(clienteId, categoria, palabra, 0));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló «quiere ver un tipo» ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    @Override
    public RespuestaDePedido alQuererVer(long clienteId, com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaPedida busqueda) {
        String categoria = categoriaReal(busqueda.categoria());
        String palabra = busqueda.palabra();
        if (!busqueda.palabras().isEmpty()) {
            // A2: varias palabras relacionadas se guardan juntas con «|» (la primera es la que se le muestra al cliente si no hay nada)
            java.util.LinkedHashSet<String> juntas = new java.util.LinkedHashSet<>();
            if (palabra != null && !palabra.isBlank() && !palabra.contains("|")) {
                juntas.add(palabra.trim());
            }
            juntas.addAll(busqueda.palabras());
            palabra = String.join("|", juntas);
        }
        if (categoria == null && busqueda.categoria() != null && (palabra == null || palabra.isBlank())) {
            palabra = busqueda.categoria();   // dijo una «categoría» que no existe: se busca como palabra, no se inventa
        }
        log.info("WhatsApp cliente {}: guardian=LISTA_DEL_SISTEMA la IA entendió categoría={} palabra={}; el sistema arma la lista", clienteId, categoria, palabra);
        return paginaParaVer(clienteId, categoria, palabra, 0);
    }

    private RespuestaDePedido paginaParaVer(long clienteId, String categoria, String palabra, int desde) {
        try {
            boolean sinLoExacto = false;
            List<ArticuloParaPedido> encontrados = catalogo.buscarParaVer(categoria, palabra, desde, TAMANO_DE_LISTA + 1);
            if (encontrados.isEmpty() && desde == 0 && categoria != null && palabra != null && !palabra.isBlank()) {
                // O6c (2026-12-08): nada con esa palabra dentro de la categoría. Antes se rellenaba con lo primero de la categoría («No encontré
                // justo eso… pero esto sí lo tengo»: carritos → portafolio, bailarines…). Ahora se le dice que no hay y se le ofrece ver toda la
                // categoría con «ver más» (queda guardada como su última búsqueda), buscar otra cosa o pedir una persona. Nada se rellena solo.
                if (catalogo.buscarParaVer(categoria, null, 0, 1).isEmpty()) {
                    ultimaBusqueda.remove(clienteId);
                    return new RespuestaDePedido(TextosDePedido.nadaParaVer(), false);
                }
                ultimaBusqueda.put(clienteId, new UltimaBusqueda(categoria, null, 0));
                return new RespuestaDePedido(TextosDePedido.sinEsoEnLaCategoria(limpiar(palabra.split("\\|")[0], MAX_NOMBRE), categoria), false);
            }
            if (encontrados.isEmpty()) {
                ultimaBusqueda.remove(clienteId);
                return new RespuestaDePedido(TextosDePedido.nadaParaVer(), false);
            }
            boolean hayMas = encontrados.size() > TAMANO_DE_LISTA;
            List<ArticuloParaPedido> pagina = hayMas ? encontrados.subList(0, TAMANO_DE_LISTA) : encontrados;
            return entregarLista(clienteId, pagina, hayMas ? new UltimaBusqueda(categoria, palabra, desde + pagina.size()) : null, sinLoExacto);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la lista para ver ({}); se le pide que lo intente de nuevo", clienteId, e.toString());
            return new RespuestaDePedido(TextosDePedido.nadaParaVer(), false);
        }
    }

    /** Guarda la elección por número y el «ver más» (si hay) y arma el texto de la lista del sistema con los datos reales de cada artículo. */
    private RespuestaDePedido entregarLista(long clienteId, List<ArticuloParaPedido> pagina, UltimaBusqueda siguiente, boolean sinLoExacto) {
        boolean hayMas = siguiente != null;
        {
            borradores.descartar(clienteId);
            soltarEsperaDeCantidad(clienteId);
            confirmacionPendiente.remove(clienteId);
            precioOPiezas.remove(clienteId);
            ofertaDeStock.remove(clienteId);
            quitarPendiente.remove(clienteId);
            reintentosDeEleccion.remove(clienteId);
            unoPorUno.remove(clienteId);
            eleccionPendiente.put(clienteId, new EleccionPendiente(new java.util.ArrayList<>(pagina), null));
            if (hayMas) {
                ultimaBusqueda.put(clienteId, siguiente);
            } else {
                ultimaBusqueda.remove(clienteId);
            }
            Optional<PreciosDeCampana> pc = preciosDe(clienteId);
            List<String> renglones = pagina.stream()
                    .map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(pc, o) + codigoEnOpcion(o)).toList();
            return new RespuestaDePedido(TextosDePedido.listaParaVer(renglones, hayMas, sinLoExacto), false);
        }
    }

    @Override
    public Optional<RespuestaDePedido> listaDelSistemaEnLugarDeLaDeLaIa(long clienteId, String textoDeLaIa) {
        try {
            List<String> renglones = LecturaDeCompra.renglonesDeListaConCodigo(textoDeLaIa);
            if (renglones.size() < 3) {
                return Optional.empty();
            }
            java.util.LinkedHashMap<Integer, ArticuloParaPedido> reales = new java.util.LinkedHashMap<>();
            for (String renglon : renglones) {
                for (String codigo : LecturaDeCompra.codigosEscritosEnElRenglon(renglon)) {
                    for (ArticuloParaPedido a : leerOpcionesPorCodigo(codigo)) {
                        if (a.seOfrece()) {
                            reales.putIfAbsent(a.id(), a);
                        }
                    }
                }
            }
            if (reales.isEmpty()) {
                return Optional.empty();   // ningún código existe: no se inventa una lista; siguen los otros candados
            }
            List<ArticuloParaPedido> pagina = reales.values().stream().limit(TAMANO_DE_LISTA).toList();
            log.info("WhatsApp cliente {}: guardian=LISTA_ESCRITA_POR_LA_IA la IA escribió {} renglones; el sistema muestra {} artículos reales",
                    clienteId, renglones.size(), pagina.size());
            return Optional.of(entregarLista(clienteId, pagina, null, false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló el guardián de listas escritas por la IA ({})", clienteId, e.toString());
            return Optional.empty();
        }
    }

    private static final java.util.regex.Pattern VER_MAS = java.util.regex.Pattern.compile(
            "^(?:(?:quiero |puedes |me puedes |podrias |me podrias )?(?:ver|mostrar|muestrame|ensename|dame|manda|mandame|pasame)\\s+)?"
                    + "(?:(?:mas|otros|otras|siguientes)(?: opciones| articulos| productos| cosas)?|algo mas)$");

    @Override
    public Optional<RespuestaDePedido> alPedirVerMas(long clienteId, String texto) {
        if (texto == null || !VER_MAS.matcher(TextosDePedido.clave(texto)).matches()) {
            return Optional.empty();
        }
        UltimaBusqueda ultima = ultimaBusqueda.get(clienteId);
        if (ultima == null) {
            return Optional.empty();   // no hay lista reciente: sigue lo de siempre
        }
        return Optional.of(paginaParaVer(clienteId, ultima.categoria(), ultima.palabra(), ultima.siguiente()));
    }
    /** Cuántas veces se le repitieron las opciones porque no eligió ninguna (máximo 2; luego se suelta y sigue la conversación). */
    private final EstadoPorCliente<Integer> reintentosDeEleccion;

    /** « — código: X» para distinguir opciones en la lista numerada (cadena vacía si el artículo no tiene código). */
    private static String codigoEnOpcion(ArticuloParaPedido o) {
        return o.codigoBarras() == null || o.codigoBarras().isBlank() ? "" : " — código: " + o.codigoBarras();
    }

    /**
     * Artículo que se le confirmó al cliente («¿Es este?») y la cantidad que ya dijo (o null).
     * R65: {@code lista} = la que estaba viendo cuando preguntó cuántas hay de este («¿y de la 2?» y «no» regresan a ella); null en lo demás.
     */
    record ConfirmacionPendiente(ArticuloParaPedido articulo, Integer cantidad, List<ArticuloParaPedido> lista) {

        ConfirmacionPendiente(ArticuloParaPedido articulo, Integer cantidad) {
            this(articulo, cantidad, null);
        }
    }

    private final EstadoPorCliente<ConfirmacionPendiente> confirmacionPendiente;

    /**
     * O2 (2026-12-03): se le preguntó «¿te refieres al precio de $N o quieres N piezas?» por este artículo (dijo un número igual a su precio
     * sin decir cuántas). Va junto con la confirmación de ese artículo; su respuesta la resuelve {@link #resolverPrecioOPiezas}.
     */
    record PrecioOPiezasPendiente(int articuloId, int numero) {
    }

    private final EstadoPorCliente<PrecioOPiezasPendiente> precioOPiezas;

    /**
     * O3 (2026-12-04): pidió más piezas de las que hay y se le ofrecieron las que hay («solo tengo 7»). Va junto con la confirmación de ese
     * artículo (con esas piezas): «sí», «7», «dame todas» o un número de 1 a {@code piezas} las agregan.
     */
    record OfertaDeStock(int articuloId, int piezas) {
    }

    private final EstadoPorCliente<OfertaDeStock> ofertaDeStock;

    /** O3 (caso 4): cuántas veces seguidas no se entendió la respuesta a «¿cuántas piezas?» (a la 2.ª se da la salida; a la 3.ª se suelta). */
    private final EstadoPorCliente<Integer> reintentosDeCantidad;

    /** O3 (caso 3): «quita 2» con varios artículos y sin decir de cuál: las opciones, las piezas y cuántas veces se le volvió a preguntar. */
    record QuitarPendiente(List<Integer> articulos, int piezas, int intentos, boolean pideCantidad) {

        QuitarPendiente(List<Integer> articulos, int piezas, int intentos) {
            this(articulos, piezas, intentos, false);
        }
    }

    private final EstadoPorCliente<QuitarPendiente> quitarPendiente;

    /** Hueco 3: el cliente pidió varios artículos por nombre en un mensaje; el primero se confirma ya y estos esperan su turno (uno por uno). */
    record PorSeguir(int articuloId, Integer cantidad) {
    }

    record ColaPorNombre(List<PorSeguir> siguientes) {
    }

    private final EstadoPorCliente<ColaPorNombre> colaPorNombre;

    /** R34: siempre se confirma cuál es antes de agregar; con la cantidad ya dicha se muestra el cálculo, y no se vuelve a preguntar. */
    private RespuestaDePedido conArticuloElegido(long clienteId, ArticuloParaPedido articulo, Integer cantidad) {
        return conArticuloElegido(clienteId, articulo, cantidad, false);
    }

    /**
     * R77: {@code loSenalo} = el cliente dijo cuál es (su nombre tal cual, su código o su número en la lista). Si las piezas las había dicho antes
     * que el artículo, se revisa el stock desde ahora ({@link #seRevisanYa}).
     */
    private RespuestaDePedido conArticuloElegido(long clienteId, ArticuloParaPedido articulo, Integer cantidad, boolean loSenalo) {
        // Ronda QA 2026-12-09 (pedido del dueño): primero se confirma CUÁL artículo es y, con su «sí», se revisa el stock. Si el artículo apenas se
        // está nombrando (no estaba ya esperando su «sí» ni sus piezas), no se dice cuántas hay antes de que lo confirme: así un artículo mal
        // adivinado nunca enseña el stock de otro.
        ConfirmacionPendiente previa = confirmacionPendiente.get(clienteId);
        Integer esperandoPiezas = articuloEsperandoCantidad.get(clienteId);
        boolean yaPresentado = (previa != null && previa.articulo() != null && previa.articulo().id() == articulo.id())
                || (esperandoPiezas != null && esperandoPiezas == articulo.id());
        soltarEsperaDeCantidad(clienteId);
        precioOPiezas.remove(clienteId);
        ofertaDeStock.remove(clienteId);
        quitarPendiente.remove(clienteId);
        // O2 (E03): «quiero mil» pasa del tope por artículo: no se calcula un total imposible; se confirma el artículo sin cantidad.
        boolean demasiadas = cantidad != null && cantidad > ValidadorDeSolicitud.MAX_CANTIDAD;
        if (demasiadas) {
            cantidad = null;
        }
        if (!articulo.seOfrece()) {
            // no se confirma lo que no se puede vender: agregarArticulo le explica el motivo al cliente
            return agregarArticulo(clienteId, new LineaSolicitada(articulo.id(), cantidad == null ? 1 : cantidad));
        }
        // O3 (caso 1): pidió más de las que hay: se le dice ANTES del «sí» («solo tengo N») y se le ofrecen esas; nunca un total imposible.
        if (cantidad != null && cantidad >= 1 && (yaPresentado || seRevisanYa(clienteId, cantidad, loSenalo))) {
            Optional<RespuestaDePedido> soloHay = siNoAlcanza(clienteId, articulo, cantidad);
            if (soloHay.isPresent()) {
                return soloHay.get();
            }
        }
        confirmacionPendiente.put(clienteId, new ConfirmacionPendiente(articulo, cantidad));
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        // Pidió más de las que hay y el artículo aún no está confirmado: se guarda lo que pidió (con el «sí» se le dice cuántas hay), pero no se
        // muestra un total imposible ni el stock todavía.
        Integer cantidadMostrada = cantidad != null && cantidad > articulo.stock() ? null : cantidad;
        String confirma = TextosDePedido.confirmaArticulo(TextosDePedido.producto(limpiar(articulo.nombre(), MAX_NOMBRE)),
                articulo.precioBase(), precioQueSeCobra(pc, articulo), articulo.codigoBarras(), cantidadMostrada);
        return new RespuestaDePedido(demasiadas ? TextosDePedido.sinEsaCantidad() + "\n\n" + confirma : confirma, false);
    }

    /** ¿Ese monto es un precio de este artículo? El que se le cobra, el de venta o el de antes (tachado); con piezas, también su total. */
    private static boolean esSuPrecio(Optional<PreciosDeCampana> pc, ArticuloParaPedido a, Integer cantidad, double dicho) {
        List<Double> suyos = new ArrayList<>(List.of(precioQueSeCobra(pc, a), a.precioACobrar(), a.precioBase()));
        if (cantidad != null && cantidad > 1) {
            List<Double> porLasPiezas = suyos.stream().map(p -> p * cantidad).toList();
            suyos.addAll(porLasPiezas);
        }
        return suyos.stream().anyMatch(p -> Math.abs(p - dicho) < 0.005);
    }

    /**
     * O2 (#1, E10 t2): el cliente dijo un PRECIO junto al artículo («dame la moto caja a $10», «¿me lo dejas en 80?», «te doy 70»). Un precio
     * nunca es la cantidad y el precio de la tienda no se cambia ni se negocia:
     * <ul>
     *   <li>si NO es un precio de este artículo (ni el total de las piezas que dijo), o lo dijo con letra («cien pesos»), es regateo: se le
     *   dice el precio real, NO se agrega nada ni se calcula un total con lo que dijo, y se le pregunta si lo quiere a ese precio (su «sí»
     *   agrega 1 pieza, o las que ya había dicho);</li>
     *   <li>si ES su precio, no dijo cuántas y ese número también podría ser una cantidad (1 a 999), se le pregunta si habla del precio o de
     *   las piezas ({@code preguntarSiEsPrecioOPiezas}); su respuesta la resuelve {@link #resolverPrecioOPiezas}.</li>
     * </ul>
     * Vacío si el mensaje no trae un precio, si el artículo no se puede vender (eso lo explica el camino de siempre) o si no hay nada que aclarar.
     */
    private Optional<RespuestaDePedido> siDijoUnPrecio(long clienteId, ArticuloParaPedido a, Integer cantidad, String texto,
                                                       boolean preguntarSiEsPrecioOPiezas) {
        if (a == null || texto == null || !a.seOfrece() || !LecturaDeCompra.mencionaUnPrecio(texto)) {
            return Optional.empty();
        }
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        String nombre = TextosDePedido.producto(limpiar(a.nombre(), MAX_NOMBRE));
        List<Double> dichos = LecturaDeCompra.preciosMencionados(texto);
        // «quiero mil a $10»: más del tope de piezas no se ofrece ni se multiplica (se le avisa y se queda como 1 pieza).
        boolean pasaDelTope = cantidad != null && cantidad > ValidadorDeSolicitud.MAX_CANTIDAD;
        Integer piezas = pasaDelTope ? null : cantidad;
        boolean regatea = dichos.isEmpty() || dichos.stream().anyMatch(d -> !esSuPrecio(pc, a, piezas, d));
        if (regatea) {
            soltarEsperaDeCantidad(clienteId);
            precioOPiezas.remove(clienteId);
            ofertaDeStock.remove(clienteId);
            reintentosDeConfirmacion.remove(clienteId);
            confirmacionPendiente.put(clienteId, new ConfirmacionPendiente(a, piezas == null ? 1 : piezas));
            log.info("WhatsApp cliente {}: guardian=REGATEO dijo un precio que no es el del artículo {}; se le dice el real y no se agrega nada",
                    clienteId, a.id());
            String real = TextosDePedido.precioNoSeCambia(nombre, precioTexto(pc, a), a.codigoBarras(), piezas);
            return Optional.of(new RespuestaDePedido(pasaDelTope ? TextosDePedido.sinEsaCantidad() + "\n" + real : real, false));
        }
        if (preguntarSiEsPrecioOPiezas && cantidad == null && dichos.size() == 1) {
            double d = dichos.get(0);
            if (d == Math.rint(d) && d >= 1 && d <= ValidadorDeSolicitud.MAX_CANTIDAD) {
                int numero = (int) d;
                soltarEsperaDeCantidad(clienteId);
                ofertaDeStock.remove(clienteId);
                reintentosDeConfirmacion.remove(clienteId);
                confirmacionPendiente.put(clienteId, new ConfirmacionPendiente(a, null));
                precioOPiezas.put(clienteId, new PrecioOPiezasPendiente(a.id(), numero));
                log.info("WhatsApp cliente {}: guardian=PRECIO_O_PIEZAS dijo {} y es el precio del artículo {}; se pregunta si es el precio o las piezas",
                        clienteId, numero, a.id());
                return Optional.of(new RespuestaDePedido(TextosDePedido.precioOPiezas(nombre, precioTexto(pc, a), a.codigoBarras(), numero), false));
            }
        }
        return Optional.empty();
    }

    /**
     * O2 (#1): contesta a «¿te refieres al precio de $N o quieres N piezas?». «N piezas», «las piezas» → se confirma con esas piezas; «el
     * precio» → se le pregunta cuántas piezas; «N» solo → se le vuelve a preguntar (2 veces; a la tercera no se agrega nada). Vacío si no
     * había esa pregunta o contestó otra cosa («sí», «no», una pregunta): sigue la confirmación de siempre (un «sí» pregunta cuántas piezas,
     * nunca toma N).
     */
    private Optional<RespuestaDePedido> resolverPrecioOPiezas(long clienteId, ConfirmacionPendiente porConfirmar, String texto) {
        PrecioOPiezasPendiente pp = precioOPiezas.remove(clienteId);
        ArticuloParaPedido a = porConfirmar.articulo();
        if (pp == null || pp.articuloId() != a.id()) {
            return Optional.empty();
        }
        String nombre = TextosDePedido.producto(limpiar(a.nombre(), MAX_NOMBRE));
        LecturaDeCompra.SentidoDelNumero sentido = LecturaDeCompra.sentidoDelNumero(texto, pp.numero());
        if (sentido == LecturaDeCompra.SentidoDelNumero.PIEZAS) {
            reintentosDeConfirmacion.remove(clienteId);
            if (LecturaDeCompra.cantidadNoValida(texto)) {
                confirmacionPendiente.remove(clienteId);
                esperarCantidad(clienteId, a.id());
                return Optional.of(new RespuestaDePedido(TextosDePedido.cantidadInvalida() + " " + TextosDePedido.cuantasPiezasDe(nombre), false));
            }
            Integer dicha = LecturaDeCompra.cantidad(texto, null);
            log.info("WhatsApp cliente {}: guardian=PRECIO_O_PIEZAS contestó que son piezas del artículo {}", clienteId, a.id());
            return Optional.of(conArticuloElegido(clienteId, a, dicha != null ? dicha : pp.numero()));
        }
        if (sentido == LecturaDeCompra.SentidoDelNumero.PRECIO) {
            reintentosDeConfirmacion.remove(clienteId);
            log.info("WhatsApp cliente {}: guardian=PRECIO_O_PIEZAS contestó que era el precio del artículo {}", clienteId, a.id());
            Integer dicha = LecturaDeCompra.cantidad(texto, null);
            if (dicha != null) {
                return Optional.of(conArticuloElegido(clienteId, a, dicha));
            }
            confirmacionPendiente.remove(clienteId);
            esperarCantidad(clienteId, a.id());
            String cuantas = TextosDePedido.cuantasPiezas(nombre, precioTexto(preciosDe(clienteId), a), a.codigoBarras());
            return Optional.of(new RespuestaDePedido(LecturaDeCompra.cantidadNoValida(texto)
                    ? TextosDePedido.cantidadInvalida() + "\n" + cuantas : cuantas, false));
        }
        if (sentido == LecturaDeCompra.SentidoDelNumero.SOLO_EL_NUMERO) {
            Integer previos = reintentosDeConfirmacion.get(clienteId);
            int intentos = (previos == null ? 0 : previos) + 1;
            if (intentos <= 2) {
                reintentosDeConfirmacion.put(clienteId, intentos);
                precioOPiezas.put(clienteId, pp);
                return Optional.of(new RespuestaDePedido(TextosDePedido.precioOPiezas(nombre, precioTexto(preciosDe(clienteId), a), a.codigoBarras(),
                        pp.numero()), false));
            }
            reintentosDeConfirmacion.remove(clienteId);
            confirmacionPendiente.remove(clienteId);
            return Optional.of(new RespuestaDePedido(TextosDePedido.noSeAgregoPorNoEntender(nombre), false));
        }
        return Optional.empty();
    }

    /**
     * O2 (E03): «quiero dos moto caja», «quiero mil moto caja» con el «¿Es este?» de ESE artículo esperando: solo dice cuántas y el nombre de
     * este artículo (sin código, sin precio y sin preguntar), así que es su cantidad. null si nombra otra cosa o no dice cuántas.
     */
    private static Integer cantidadParaEste(String texto, ArticuloParaPedido a) {
        if (!LecturaDeCompra.candidatosDeCodigo(texto).isEmpty() || LecturaDeCompra.mencionaUnPrecio(texto) || esPreguntaLibre(texto)) {
            return null;
        }
        Integer dicha = LecturaDeCompra.piezasConElArticulo(texto, null);   // R2-A: la misma lectura de «N <artículo>»
        if (dicha == null || dicha < 1) {
            return null;
        }
        // El nombre ya viene sin la cantidad («mil», «once», «cien» tampoco son parte del nombre).
        String nombrado = com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(texto).texto().trim();
        return !nombrado.isBlank() && com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.puntaje(nombrado, a.nombre()) >= 1.0
                ? dicha : null;
    }

    /**
     * De varias opciones del mismo código: la que el cliente nombró («la rosa», «talla M»), o, si todas se ven igual (mismo nombre y precio,
     * p. ej. el mismo artículo capturado dos veces), la que tiene más piezas. null si hay que preguntar.
     */
    private static ArticuloParaPedido unaSolaOpcion(String texto, List<ArticuloParaPedido> opciones) {
        List<String> nombres = opciones.stream().map(ArticuloParaPedido::nombre).toList();
        int i = LecturaDeCompra.eleccionPorNombre(texto, nombres);
        if (i >= 0) {
            return opciones.get(i);
        }
        boolean todasIguales = opciones.stream().allMatch(o -> java.util.Objects.equals(normalizarNombre(o.nombre()), normalizarNombre(opciones.get(0).nombre()))
                && Math.abs(o.precioACobrar() - opciones.get(0).precioACobrar()) < 0.005);
        return todasIguales ? opciones.stream().max(java.util.Comparator.comparingInt(ArticuloParaPedido::stock)).orElse(null) : null;
    }

    private static String normalizarNombre(String n) {
        return n == null ? "" : n.trim().replaceAll("\\s+", " ").toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * 2026-12-10 (pedido del dueño): el cliente pidió un artículo CON una característica («bolsa guess azul», «sí, pero en azul») y el sistema ya
     * conoce cómo es ese artículo. Si NO la tiene: se lo dice claro (con su color si lo conoce), no lo agrega, avisa si ya lo lleva y le muestra los
     * que sí la tienen. Si SÍ la tiene: con {@code avisarSiLoEs} se lo confirma y espera su «sí»; sin él, devuelve vacío y sigue lo normal.
     * Vacío también cuando no hay nada que comprobar o el sistema no conoce al artículo.
     */
    private Optional<RespuestaDePedido> comprobarLoQuePidio(long clienteId, ArticuloParaPedido articulo, List<String> pedidas, boolean avisarSiLoEs) {
        if (pedidas == null || pedidas.isEmpty()) {
            return Optional.empty();
        }
        Optional<com.ventas.key.hexagonal.whatsapp.dominio.modelo.DetalleDelArticulo> detalle = leerDetalle(articulo.id());
        if (detalle.isEmpty()) {
            return Optional.empty();
        }
        String loQuePidio = String.join(" ", pedidas);
        String nombreCorto = limpiar(articulo.nombre(), MAX_NOMBRE);
        if (LecturaDeCompra.tieneTodasLasPalabras(pedidas, detalle.get().textoParaComparar() + " " + articulo.nombre())) {
            return avisarSiLoEs ? Optional.of(new RespuestaDePedido(TextosDePedido.siEsDeEso(nombreCorto, loQuePidio), false)) : Optional.empty();
        }
        log.info("WhatsApp cliente {}: guardian=NO_ES_DE_ESO el artículo {} no es «{}»; se le dice y se le muestran los que sí", clienteId, articulo.id(), loQuePidio);
        reintentosDeConfirmacion.remove(clienteId);
        confirmacionPendiente.remove(clienteId);
        ofertaDeStock.remove(clienteId);
        // Primero las del mismo tipo («bolsa azul» si era una bolsa); si no hay, cualquier artículo de ese color.
        String tipo = TextosDePedido.clave(articulo.nombre()).split(" ")[0];
        boolean tipoSirve = tipo.length() >= 4 && tipo.chars().noneMatch(Character::isDigit);
        List<ArticuloParaPedido> deEso = tipoSirve
                ? catalogo.buscarParaVer(null, tipo + " " + loQuePidio, 0, TAMANO_DE_LISTA + 1).stream()
                        .filter(a -> a.id() != articulo.id() && a.seOfrece()).limit(TAMANO_DE_LISTA).toList()
                : List.of();
        if (deEso.isEmpty()) {
            deEso = catalogo.buscarParaVer(null, loQuePidio, 0, TAMANO_DE_LISTA + 1).stream()
                    .filter(a -> a.id() != articulo.id() && a.seOfrece()).limit(TAMANO_DE_LISTA).toList();
        }
        // La foto solo se ofrece si el artículo la tiene (sin foto no se menciona).
        String codigoConFoto = articulo.tieneImagen() ? articulo.codigoBarras() : null;
        String explicacion = TextosDePedido.noEsDeEso(nombreCorto, loQuePidio, detalle.get().color(), piezasEnElCarrito(clienteId, articulo.id()),
                !deEso.isEmpty(), codigoConFoto);
        if (deEso.isEmpty()) {
            return Optional.of(new RespuestaDePedido(explicacion, false));
        }
        RespuestaDePedido lista = entregarLista(clienteId, deEso, null, false);
        return Optional.of(new RespuestaDePedido(explicacion + "\n\n" + lista.texto(), lista.requiereAtencion(), lista.borradorPendiente()));
    }

    private Optional<com.ventas.key.hexagonal.whatsapp.dominio.modelo.DetalleDelArticulo> leerDetalle(int articuloId) {
        try {
            return catalogo.detalleDelArticulo(articuloId);
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo leer el detalle del artículo {} ({})", articuloId, e.toString());
            return Optional.empty();
        }
    }

    private List<ArticuloParaPedido> leerOpcionesPorCodigo(String codigo) {
        try {
            return catalogo.opcionesPorCodigoDeBarras(codigo);
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo buscar el código de barras ({})", e.toString());
            return List.of();
        }
    }

    @Override
    public String quitarLoQueNoSeOfrece(String texto) {
        String limpio = LecturaDeCompra.sinLineasDeLoQueNoSeOfrece(texto, codigo -> {
            // Se revisan TODAS las opciones del código: si ninguna se ofrece (agotado, sin foto, deshabilitado) la línea se quita, aunque el
            // código sea ambiguo (varios artículos). Un código que no existe, escrito como «código de barras: X», tampoco se deja pasar.
            List<ArticuloParaPedido> opciones = opcionesPorCodigo(codigo);
            if (!opciones.isEmpty() && opciones.stream().noneMatch(ArticuloParaPedido::seOfrece)) {
                log.info("WhatsApp: guardian=NO_SE_OFRECE se quitó de la respuesta del bot el código {}: hoy no se ofrece", codigo);
                return true;
            }
            if (opciones.isEmpty() && java.util.regex.Pattern.compile("barras\\W{0,4}" + java.util.regex.Pattern.quote(codigo),
                    java.util.regex.Pattern.CASE_INSENSITIVE).matcher(texto).find()) {
                log.info("WhatsApp: guardian=CODIGO_INEXISTENTE se quitó de la respuesta del bot el código {}: no existe", codigo);
                return true;
            }
            return false;
        });
        // Candado de «nombre ajeno»: la IA a veces junta el nombre de un artículo con el código (y precio) de OTRO. Si el código es de UN solo
        // artículo y el nombre escrito no comparte ni una palabra con el nombre real, la línea se quita (el cliente la pide otra vez y el sistema
        // la arma con los datos reales). Un nombre abreviado pasa; los códigos con varias opciones no se juzgan.
        if (limpio != null) {
            String sinAjenos = LecturaDeCompra.sinLineasConNombreAjeno(limpio, (codigo, nombre) -> {
                List<ArticuloParaPedido> opciones = opcionesPorCodigo(codigo);
                if (opciones.size() == 1 && !LineaSolicitada.mencionaAlgoDe(nombre, opciones.get(0).nombre())) {
                    log.info("WhatsApp: guardian=NOMBRE_AJENO se quitó de la respuesta del bot la línea «{}» con el código {}: ese código es de «{}»",
                            nombre, codigo, opciones.get(0).nombre());
                    return true;
                }
                return false;
            });
            limpio = sinAjenos;
        }
        if (limpio == null || limpio.equals(texto)) {
            return limpio;
        }
        // Se quitó algo. Si no quedó ningún artículo en la respuesta, lo que sobra («Aquí tienes estos carritos:») sería engañoso.
        boolean quedaAlgunArticulo = LecturaDeCompra.candidatosDeCodigo(limpio).stream().anyMatch(c -> !opcionesPorCodigo(c).isEmpty());
        return quedaAlgunArticulo ? limpio : TextosDePedido.nadaParaOfrecer();
    }

    private List<ArticuloParaPedido> opcionesPorCodigo(String codigo) {
        try {
            return catalogo.opcionesPorCodigoDeBarras(codigo);
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo buscar el código de barras ({})", e.toString());
            return List.of();
        }
    }

    private Optional<ArticuloParaPedido> leerPorCodigo(String codigo) {
        try {
            return catalogo.porCodigoDeBarras(codigo);
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo buscar el código de barras ({})", e.toString());
            return Optional.empty();
        }
    }

    /**
     * 2026-12-11 (F9): «mejor cámbialo a 3», «mejor 3», «déjalo en 3», «cambia la bolsa guess a 3». Fija el nuevo TOTAL de piezas de algo que ya
     * lleva (el carrito guarda el total por artículo), con la misma validación de stock que al agregar. Con varios artículos y sin nombrar
     * cuál, pregunta de cuál. Antes la IA lo tomaba por una pregunta («¿te gustaría que anotara 3?»), gastaba ≈ 13 mil tokens y no cambiaba nada.
     */
    @Override
    public Optional<RespuestaDePedido> alCambiarLaCantidad(long clienteId, String texto) {
        LecturaDeCompra.CambioDeCantidad cambio = LecturaDeCompra.cambiaLaCantidad(texto);
        if (cambio == null) {
            return Optional.empty();
        }
        // Con algo pendiente, ese «3» es la respuesta a esa pregunta (lista, «¿Es este?», cantidad, quitar, stock, resumen, datos): contestan ellas.
        if (eleccionPendiente.containsKey(clienteId) || confirmacionPendiente.containsKey(clienteId) || articuloEsperandoCantidad.containsKey(clienteId)
                || quitarPendiente.containsKey(clienteId) || ofertaDeStock.containsKey(clienteId) || hayResumenEsperando(clienteId)
                || identidades.containsKey(clienteId) || datos.containsKey(clienteId)) {
            return Optional.empty();
        }
        try {
            List<LineaEnCurso> lineas = ventasEnCurso.lineas(clienteId);
            if (lineas.isEmpty()) {
                return Optional.empty();
            }
            List<ArticuloParaPedido> delCarrito = new ArrayList<>();
            for (LineaEnCurso linea : lineas) {
                leerArticulo(linea.articuloId()).ifPresent(delCarrito::add);
            }
            ArticuloParaPedido elegido;
            if (!cambio.nombre().isBlank()) {
                List<ArticuloParaPedido> nombrados = delCarrito.stream().filter(a -> LineaSolicitada.mencionaAlgoDe(cambio.nombre(), a.nombre())).toList();
                if (nombrados.size() != 1) {
                    return Optional.empty();   // no lleva uno con ese nombre (o varios): sigue lo de siempre
                }
                elegido = nombrados.get(0);
            } else if (delCarrito.size() == 1) {
                elegido = delCarrito.get(0);
            } else {
                List<String> renglones = delCarrito.stream()
                        .map(a -> "• " + piezasEnElCarrito(clienteId, a.id()) + " × *" + TextosDePedido.producto(limpiar(a.nombre(), MAX_NOMBRE)) + "*").toList();
                return Optional.of(new RespuestaDePedido(TextosDePedido.deCualCambiarLasPiezas(renglones, cambio.piezas()), false));
            }
            String nombre = TextosDePedido.producto(limpiar(elegido.nombre(), MAX_NOMBRE));
            log.info("WhatsApp cliente {}: guardian=CAMBIA_LA_CANTIDAD artículo {} de {} a {} piezas; lo resuelve el sistema", clienteId, elegido.id(),
                    piezasEnElCarrito(clienteId, elegido.id()), cambio.piezas());
            if (cambio.piezas() < 1) {
                return Optional.of(new RespuestaDePedido(TextosDePedido.cambioASinPiezas(nombre), false));
            }
            if (cambio.piezas() == piezasEnElCarrito(clienteId, elegido.id())) {
                return Optional.of(new RespuestaDePedido(TextosDePedido.yaLlevasEsasPiezas(nombre, cambio.piezas()), false));
            }
            if (cambio.piezas() > ValidadorDeSolicitud.MAX_CANTIDAD || elegido.stock() < cambio.piezas()) {
                // Más de las que hay (o del tope): la misma respuesta de siempre («solo tengo N»), sin tocar lo que ya lleva.
                return Optional.of(agregarOPreguntarOtraCantidad(clienteId, elegido.id(), cambio.piezas()));
            }
            agregarArticulo(clienteId, new LineaSolicitada(elegido.id(), cambio.piezas()));
            if (piezasEnElCarrito(clienteId, elegido.id()) != cambio.piezas()) {
                return Optional.empty();   // no se pudo fijar: que siga el camino de siempre y no se afirme nada falso
            }
            return Optional.of(new RespuestaDePedido(TextosDePedido.cantidadCambiada(nombre, cambio.piezas(), resumenConTotal(clienteId)), false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló el cambio de cantidad ({}); sigue lo de siempre", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * 2026-12-10 (pedido del dueño): «¿la bolsa guess es azul?», «¿de qué color es la bolsa guess?», «¿la guess que agregué es azul?». El SISTEMA
     * comprueba con el color y la descripción del artículo (la IA inventaba el color), y según donde esté el artículo (por agregar, esperando su
     * «sí» o ya en el carrito) le dice qué hacer con él. Vacío si no se sabe de qué artículo habla.
     */
    @Override
    public Optional<RespuestaDePedido> alPreguntarElColor(long clienteId, String texto) {
        // Con una lista a la vista («Mira las que sí son azul») un «pero en rojo» también es una pregunta de color: se comprueba y se cambia la lista.
        boolean listaALaVista = eleccionPendiente.containsKey(clienteId) && !LecturaDeCompra.pideOtroColor(texto);
        if (!LecturaDeCompra.preguntaPorElColor(texto) || listaALaVista || articuloEsperandoCantidad.containsKey(clienteId)) {
            return Optional.empty();
        }
        try {
            ArticuloParaPedido articulo = articuloDeLaPreguntaDeColor(clienteId, texto);
            if (articulo == null) {
                return variosConEseColor(clienteId, texto);
            }
            List<String> pedidos = LecturaDeCompra.coloresEnElTexto(texto);
            int enElCarrito = piezasEnElCarrito(clienteId, articulo.id());
            log.info("WhatsApp cliente {}: guardian=PREGUNTA_DE_COLOR pregunta por el color del artículo {} ({}); lo contesta el sistema", clienteId, articulo.id(), pedidos);
            if (!pedidos.isEmpty()) {
                Optional<RespuestaDePedido> noEs = comprobarLoQuePidio(clienteId, articulo, pedidos, false);
                if (noEs.isPresent()) {
                    return noEs;
                }
                // Sí es de ese color.
                if (enElCarrito == 0) {
                    confirmacionPendiente.put(clienteId, new ConfirmacionPendiente(articulo, 1));
                }
                String nombre = limpiar(articulo.nombre(), MAX_NOMBRE);
                String texto1 = enElCarrito > 0
                        ? "Sí, *" + TextosDePedido.producto(nombre) + "* es " + String.join(" ", pedidos) + " 😊 Ya la llevas en tu carrito (" + enElCarrito + ")."
                        : TextosDePedido.siEsDeEso(nombre, String.join(" ", pedidos));
                return Optional.of(new RespuestaDePedido(texto1, false));
            }
            // «¿de qué color es?»: se dice el color que tiene anotado.
            Optional<com.ventas.key.hexagonal.whatsapp.dominio.modelo.DetalleDelArticulo> detalle = leerDetalle(articulo.id());
            String nombre = limpiar(articulo.nombre(), MAX_NOMBRE);
            if (enElCarrito == 0) {
                confirmacionPendiente.put(clienteId, new ConfirmacionPendiente(articulo, 1));
            }
            if (detalle.isPresent() && detalle.get().color() != null && !detalle.get().color().isBlank()) {
                return Optional.of(new RespuestaDePedido(TextosDePedido.colorDelArticulo(nombre, detalle.get().color(), enElCarrito), false));
            }
            return Optional.of(new RespuestaDePedido(TextosDePedido.colorNoAnotado(nombre, enElCarrito, articulo.tieneImagen() ? articulo.codigoBarras() : null), false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la respuesta sobre el color ({}); sigue lo de siempre", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * «¿el cross body es rojo?» cuando hay VARIOS «cross body»: no se adivina cuál; el sistema muestra los que sí son de ese color (si hay).
     * Vacío si no preguntó por un color, no hay un nombre claro o ninguno es de ese color (entonces sigue lo de siempre).
     */
    private Optional<RespuestaDePedido> variosConEseColor(long clienteId, String texto) {
        List<String> colores = LecturaDeCompra.coloresEnElTexto(texto);
        String nombreDicho = LecturaDeCompra.nombreEnLaPreguntaDeColor(texto);
        if (colores.isEmpty() || nombreDicho.isBlank()) {
            return Optional.empty();
        }
        var termino = com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(nombreDicho);
        if (termino.texto().length() < 3 || buscarPorNombreQueSeOfrece(termino.texto()).size() < 2) {
            return Optional.empty();
        }
        List<ArticuloParaPedido> deEseColor = catalogo.buscarParaVer(null, termino.texto() + " " + String.join(" ", colores), 0, TAMANO_DE_LISTA + 1)
                .stream().filter(ArticuloParaPedido::seOfrece).limit(TAMANO_DE_LISTA).toList();
        if (deEseColor.isEmpty()) {
            // Ninguno es de ese color: se dice claro y se muestran los que sí hay (la IA escribía la lista ella).
            List<ArticuloParaPedido> todos = buscarPorNombreQueSeOfrece(termino.texto()).stream().limit(TAMANO_DE_LISTA).toList();
            RespuestaDePedido todosLista = entregarLista(clienteId, todos, null, false);
            return Optional.of(new RespuestaDePedido("No tengo «" + termino.texto() + "» en " + String.join(" ", colores) + " 😕 Estos son los que sí tengo 👇\n\n"
                    + todosLista.texto(), todosLista.requiereAtencion(), todosLista.borradorPendiente()));
        }
        log.info("WhatsApp cliente {}: guardian=PREGUNTA_DE_COLOR hay varios «{}»; se muestran los de color {}", clienteId, termino.texto(), colores);
        RespuestaDePedido lista = entregarLista(clienteId, deEseColor, null, false);
        return Optional.of(new RespuestaDePedido("Tengo varios «" + termino.texto() + "»; estos son " + String.join(" ", colores) + " 👇\n\n" + lista.texto(),
                lista.requiereAtencion(), lista.borradorPendiente()));
    }

    /** De qué artículo habla la pregunta de color: el del «¿Es este?» pendiente, uno del carrito que nombra, o el único que encuentra por nombre. */
    private ArticuloParaPedido articuloDeLaPreguntaDeColor(long clienteId, String texto) {
        ConfirmacionPendiente pendiente = confirmacionPendiente.get(clienteId);
        String nombreDicho = LecturaDeCompra.nombreEnLaPreguntaDeColor(texto);
        if (pendiente != null && (nombreDicho.isBlank() || LineaSolicitada.mencionaAlgoDe(nombreDicho, pendiente.articulo().nombre()))) {
            return pendiente.articulo();
        }
        List<ArticuloParaPedido> delCarrito = new ArrayList<>();
        for (LineaEnCurso linea : ventasEnCurso.lineas(clienteId)) {
            leerArticulo(linea.articuloId()).ifPresent(delCarrito::add);
        }
        if (!nombreDicho.isBlank()) {
            List<ArticuloParaPedido> nombrados = delCarrito.stream().filter(a -> LineaSolicitada.mencionaAlgoDe(nombreDicho, a.nombre())).toList();
            if (nombrados.size() == 1) {
                return nombrados.get(0);
            }
            var termino = com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(nombreDicho);
            if (termino.texto().length() >= 3) {
                List<ArticuloParaPedido> encontrados = buscarPorNombreQueSeOfrece(termino.texto());
                if (encontrados.size() == 1) {
                    return encontrados.get(0);
                }
            }
            return null;
        }
        return delCarrito.size() == 1 ? delCarrito.get(0) : null;
    }

    /** Palabras con las que se reconocen los tipos de artículo que suelen buscarse para cada quien; solo se sugieren los que EXISTEN en el catálogo. */
    private static final java.util.Map<String, List<String>> TIPOS_PARA = java.util.Map.of(
            "hombre", List.of("camisa", "cartera", "cinturon", "pantalon", "playera", "mochila", "gorra", "bandolera", "jeans", "chamarra", "reloj"),
            "mujer", List.of("bolsa", "cartera", "blusa", "vestido", "pantalon", "jeans", "falda", "mochila", "bandolera", "cangurera"),
            "niño", List.of("carro", "juguete", "pantalon", "jeans", "playera", "mochila", "hot wheels"),
            "niña", List.of("muneca", "juguete", "vestido", "blusa", "falda", "mochila", "jeans", "pantalon"));

    /**
     * 2026-12-10 (pedido del dueño): «busco algo de hombre», «algo para mujer», «un regalo para niña»: no dice QUÉ busca. El sistema dice que no
     * entendió y le sugiere tipos de artículo que SÍ hay hoy en el catálogo (nunca uno que no exista). Con algo esperando (confirmación, lista,
     * cantidad) no se mete.
     */
    @Override
    public Optional<RespuestaDePedido> alBuscarParaAlguien(long clienteId, String texto) {
        String quien = LecturaDeCompra.paraQuienBusca(texto);
        if (quien == null || confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                || articuloEsperandoCantidad.containsKey(clienteId)) {
            return Optional.empty();
        }
        try {
            List<String> hoy = catalogo.categoriasDisponibles();
            List<String> sugeridos = new ArrayList<>();
            for (String categoria : hoy) {
                String clave = TextosDePedido.clave(categoria);
                boolean esDeEsos = TIPOS_PARA.get(quien).stream().anyMatch(tipo -> clave.startsWith(tipo) || clave.contains(" " + tipo));
                // «pantalon» y «pantalones» son lo mismo: solo se sugiere uno (se compara sin la «s» / «es» final).
                String raiz = clave.replaceAll("(es|s)$", "");
                boolean repetido = sugeridos.stream().anyMatch(yaSugerido -> TextosDePedido.clave(yaSugerido).replaceAll("(es|s)$", "").equals(raiz));
                if (esDeEsos && !repetido && sugeridos.size() < 4) {
                    sugeridos.add(categoria.toLowerCase(java.util.Locale.ROOT));
                }
            }
            log.info("WhatsApp cliente {}: guardian=PARA_QUIEN_SIN_QUE busca algo para {} sin decir qué; se le sugieren {} tipos que sí hay", clienteId, quien, sugeridos.size());
            return Optional.of(new RespuestaDePedido(TextosDePedido.noEntendiParaQuienBusca(quien, sugeridos), false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la respuesta de «para quién busca» ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    @Override
    public Optional<RespuestaDePedido> alPedirConUnColor(long clienteId, String texto) {
        List<String> colores = LecturaDeCompra.coloresEnElTexto(texto);
        if (colores.isEmpty() || !(LecturaDeCompra.quiereComprar(texto) || LecturaDeCompra.preguntaSiHay(texto))) {
            return Optional.empty();
        }
        try {
            // Con algo esperando (confirmación, lista, cantidad) cada flujo comprueba el color por su cuenta.
            if (confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId) || articuloEsperandoCantidad.containsKey(clienteId)) {
                return Optional.empty();
            }
            StringBuilder sinColor = new StringBuilder();
            for (String palabra : texto.split("\\s+")) {
                if (!colores.contains(TextosDePedido.clave(palabra))) {
                    sinColor.append(palabra).append(' ');
                }
            }
            var termino = com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(sinColor.toString().trim());
            if (termino.texto().length() < 3) {
                return Optional.empty();
            }
            List<ArticuloParaPedido> encontrados = buscarPorNombreQueSeOfrece(termino.texto());
            if (encontrados.size() != 1) {
                return Optional.empty();   // varios o ninguno: sigue lo de siempre (el color puede ser parte del nombre)
            }
            log.info("WhatsApp cliente {}: guardian=PIDIO_CON_COLOR «{}» con color {}; el sistema comprueba si el artículo lo tiene", clienteId, termino.texto(), colores);
            return resolverPorNombre(clienteId, termino, encontrados, texto);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la comprobación del color ({}); sigue lo de siempre", clienteId, e.toString());
            return Optional.empty();
        }
    }

    @Override
    public Optional<RespuestaDePedido> alBuscarArticuloPorNombre(long clienteId, String texto) {
        // «¿tienes la bolsa cartera café?» y «¿cuánto cuesta la bolsa guess?» (A1/F16): las contesta el sistema, no la IA
        boolean pregunta = LecturaDeCompra.preguntaSiHay(texto) || LecturaDeCompra.preguntaElPrecioDe(texto) || LecturaDeCompra.pideConVerbo(texto);
        // «cuánto cuesta» y «precio» están en NAVEGANDO (solo está mirando); aquí sí se resuelven por nombre (A1/F16)
        boolean navegando = LecturaDeCompra.estaNavegando(texto) && !LecturaDeCompra.preguntaElPrecioDe(texto);
        if (texto == null || !(LecturaDeCompra.quiereComprar(texto) || pregunta) || navegando
                || LecturaDeCompra.pideEseArticulo(texto)) {   // F3: «me gusta, me la podrías apartar» no nombra un producto: sigue lo de siempre
            return Optional.empty();
        }
        try {
            var termino = com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(texto);
            if (termino.texto().length() < 3) {
                return Optional.empty();
            }
            // Preguntar «¿tienes bolsas?» (una sola palabra) es explorar, no pedir un artículo: sigue la IA con su catálogo.
            if (pregunta && !LecturaDeCompra.quiereComprar(texto) && !LecturaDeCompra.pideConVerbo(texto) && termino.texto().split(" ").length < 2) {
                return Optional.empty();
            }
            // no se pisa lo que el sistema ya está preguntando (confirmación, elección, cantidad)
            if (confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                    || articuloEsperandoCantidad.containsKey(clienteId)) {
                return Optional.empty();
            }
            var deVarios = deColorVarios(texto, termino.texto());
            String dicho = deVarios.map(ConElColorVarios::mensaje).orElse(texto);
            // Ronda QA 2026-12-09 (B): las piezas que dijo («quiero 1 carro de niño») las guarda el SISTEMA, aunque el artículo lo enseñe la IA.
            recordarPiezasDichas(clienteId, dicho, termino);
            unoPorUno.remove(clienteId);
            // Hueco 3: «2 de la bolsa cerezas blanca y 1 de la cartera café»: si CADA parte es un solo artículo que se ofrece, el primero se
            // confirma ya y los demás esperan su turno (uno por uno, cada uno con su «¿Es este?»). Si alguna parte es dudosa, sigue lo de siempre.
            Optional<RespuestaDePedido> varios = deVarios.isPresent() ? Optional.empty() : variosPorNombre(clienteId, texto);
            if (varios.isPresent()) {
                return varios;
            }
            // Pide un artículo nuevo con un resumen esperando: ese resumen ya no vale (el «sí» de abajo es del artículo, no del resumen).
            borradores.descartar(clienteId);
            List<ArticuloParaPedido> seOfrecen = deVarios.map(ConElColorVarios::articulos).orElseGet(() -> buscarPorNombreQueSeOfrece(termino.texto()));
            // C2-02: lo nombra y existe pero hoy no se ofrece (agotado o sin foto): se le dice claro, sin lista de otros ni la IA.
            if (seOfrecen.isEmpty() && !catalogo.nombresQueExistenPeroNoSeOfrecen(termino.texto()).isEmpty()) {
                log.info("WhatsApp cliente {}: guardian=NO_SE_OFRECE_POR_NOMBRE nombró «{}», que existe pero hoy no se ofrece", clienteId, termino.texto());
                return Optional.of(new RespuestaDePedido(TextosDePedido.noDisponible(termino.texto(), false), false));
            }
            return resolverPorNombre(clienteId, termino, seOfrecen, dicho);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la búsqueda por nombre ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    private List<ArticuloParaPedido> buscarPorNombreQueSeOfrece(String termino) {
        return catalogo.buscarPorNombre(termino, 4).stream().filter(ArticuloParaPedido::seOfrece).toList();
    }

    /** R78: los artículos de color VARIOS que nombró y lo que dijo sin esa palabra, que ya no se lee como una cantidad. */
    private record ConElColorVarios(String mensaje, List<ArticuloParaPedido> articulos) {
    }

    /**
     * R78: «quiero 5 bolsas cartera varios», «de la bolsa cartera varios»: si en la tienda hay una que se llama así, «varios» es su color y no «surtidas».
     * Vacío si no la hay, si hay muchas o si solo dijo un tipo de artículo («5 carros varios»): entonces «varios» sigue siendo una cantidad.
     */
    private Optional<ConElColorVarios> deColorVarios(String texto, String nombre) {
        var leido = BusquedaDeArticulos.deColorVarios(texto, PiezasSinArticulo.soloElNombre(nombre));
        if (leido == null) {
            return Optional.empty();
        }
        List<ArticuloParaPedido> son = buscarPorNombreQueSeOfrece(leido.conSuColor()).stream().filter(a -> BusquedaDeArticulos.esDeColorVarios(a.nombre())).toList();
        boolean soloUnTipo = !leido.nombre().contains(" ");
        if (son.isEmpty() || son.size() > MAX_UNO_POR_UNO || (soloUnTipo && (son.size() > 1 || leido.nombre().endsWith("s")))) {
            return Optional.empty();
        }
        log.info("WhatsApp: guardian=COLOR_VARIOS «{}» es el nombre de {} artículo(s); «varios» no se lee como cantidad", limpiar(leido.conSuColor(), MAX_NOMBRE), son.size());
        return Optional.of(new ConElColorVarios(leido.mensaje(), son));
    }

    /** R78: los que nombró con su color VARIOS; de esos, los que ya tiene a la vista si hay alguno. */
    private List<ArticuloParaPedido> losDeColorVarios(String texto, String nombre, List<ArticuloParaPedido> aLaVista) {
        List<ArticuloParaPedido> son = deColorVarios(texto, nombre).map(ConElColorVarios::articulos).orElse(List.of());
        List<ArticuloParaPedido> losQueVe = son.stream().filter(a -> aLaVista.stream().anyMatch(v -> v.id() == a.id())).toList();
        return losQueVe.isEmpty() ? son : losQueVe;
    }

    // ─────────────── Ronda QA 2026-12-09 (pedido del dueño): flujo guiado ───────────────
    // B: las piezas que ya dijo se conservan hasta su «sí». A: «¿Estás buscando *X*?» lo pregunta el sistema. D: si lo que dijo coincide con
    // 2 o 3 artículos, se le proponen de uno en uno. Los candados de precio, stock, Apartado y anti-invención no cambian: todo pasa por
    // conArticuloElegido («¿Es este?» primero; el stock, con su «sí»).

    /**
     * B: lo que pidió con cantidad («quiero 1 carro de niño» → 1 pieza de «carro nino») cuando el artículo no salió solo y lo enseña la IA o
     * una lista. Se usa al proponerle un artículo DE ESO sin que diga otra vez cuántas; nunca en otro artículo
     * ({@link BusquedaDeArticulos#esDeLoQuePidio}). R77: con {@code loQuePidio} vacío, dijo las piezas antes que el artículo.
     */
    record PiezasDichas(int piezas, String loQuePidio) {

        /** R77: dijo cuántas («si compro 12 piezas, ¿me das mayoreo?») y todavía no de cuál: valen para el artículo que diga. */
        boolean faltaElArticulo() {
            return loQuePidio == null || loQuePidio.isBlank();
        }
    }

    private final EstadoPorCliente<PiezasDichas> piezasDichas;

    /** A: el sistema le preguntó «¿Estás buscando *palabra*?» ({@link #PREGUNTADO}) o le ofreció enseñarle otros artículos ({@link #OFRECIDO}). */
    record BusquedaDudosa(String palabra, String paso) {
    }

    private static final String PREGUNTADO = "PREGUNTADO";
    private static final String OFRECIDO = "OFRECIDO";
    private final EstadoPorCliente<BusquedaDudosa> busquedaDudosa;

    /**
     * D: los artículos que coinciden con lo que dijo, en el orden en que se le enseñaron; {@code actual} es el que espera su «sí» o «no».
     * Ronda 2 (R2-B): {@code comoLaLista} = son TODOS los de la lista que vio y en su mismo orden, así que «el 2» / «el segundo» es el 2 de
     * aquí (con solo unos de la lista, el número que vio no es el de aquí y no se usa). Falta en lo guardado antes de este cambio = false.
     */
    record UnoPorUno(List<Integer> articulos, Integer cantidad, int actual, boolean comoLaLista) {
    }

    private final EstadoPorCliente<UnoPorUno> unoPorUno;
    /** R2-B (ajuste): la lista que se le enseñó de uno en uno y dijo «no» a todos: «el 2» justo después todavía es el 2 de ESA lista. */
    private final EstadoPorCliente<UnoPorUno> rondaTerminada;
    /** D: con más de estos no se proponen de uno en uno (sigue la lista de siempre). */
    private static final int MAX_UNO_POR_UNO = 3;

    /** B: guarda (o suelta) las piezas que dijo al pedir algo por nombre. Ver {@link PiezasDichas}. */
    private void recordarPiezasDichas(long clienteId, String texto, BusquedaDeArticulos.Termino termino) {
        try {
            if (texto == null || termino == null || !LecturaDeCompra.quiereComprar(texto)) {
                return;
            }
            if (LecturaDeCompra.cantidadNoValida(texto) || PiezasSinArticulo.nombraVarios(texto)) {
                piezasDichas.remove(clienteId);   // «quiero 0 de…», «2 de esto y 1 de aquello»: no hay UNA cantidad que guardar
                return;
            }
            String nombre = PiezasSinArticulo.soloElNombre(termino.texto());
            Integer docenas = PiezasSinArticulo.enDocenas(texto);
            Integer piezas = docenas != null ? docenas : termino.cantidad();
            if (piezas != null) {
                if (piezas >= 1 && piezas <= ValidadorDeSolicitud.MAX_CANTIDAD && !BusquedaDeArticulos.ancla(nombre).isBlank()
                        && !LecturaDeCompra.mencionaUnPrecio(texto) && LecturaDeCompra.piezasDeMas(texto) == null) {
                    piezasDichas.put(clienteId, new PiezasDichas(piezas, nombre));
                    log.info("WhatsApp cliente {}: guardian=PIEZAS_DICHAS pidió {} de «{}»; el sistema las conserva hasta que confirme el artículo",
                            clienteId, piezas, limpiar(nombre, MAX_NOMBRE));
                } else {
                    piezasDichas.remove(clienteId);   // con un precio de por medio, «N más» o sin nada que la ancle: no se guarda
                }
                return;
            }
            PiezasDichas antes = piezasDichas.get(clienteId);
            if (antes != null && !antes.faltaElArticulo() && !BusquedaDeArticulos.mismaCosa(antes.loQuePidio(), termino.texto())) {
                piezasDichas.remove(clienteId);   // ahora pide OTRA cosa sin decir cuántas: las piezas de antes no son de esto
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudieron guardar las piezas que dijo ({})", clienteId, e.toString());
        }
    }

    @Override
    public void recordarPiezasQueDijo(long clienteId, String texto) {
        try {
            if (texto != null && LecturaDeCompra.quiereComprar(texto)) {
                var termino = BusquedaDeArticulos.extraer(texto);
                if (termino.texto().length() >= 3) {
                    recordarPiezasDichas(clienteId, texto, termino);
                }
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudieron guardar las piezas que dijo ({})", clienteId, e.toString());
        }
    }

    @Override
    public void recordarPiezasSinArticulo(long clienteId, String texto) {
        try {
            if (texto == null || hayAlgoPendiente(clienteId)) {
                return;
            }
            Integer piezas = PiezasSinArticulo.leer(texto);
            if (piezas == null && faltaSaberDeCual(clienteId)) {
                // Ya las había dicho: «mejor 5» las cambia; «surtidas», «de varios modelos» ya no son N piezas de un solo artículo.
                LecturaDeCompra.CantidadDicha ahora = LecturaDeCompra.cantidadDicha(texto);
                if (ahora != null && !ahora.deMas()) {
                    piezas = ahora.piezas();
                } else if ((PiezasSinArticulo.sonDeVarios(texto) && deColorVarios(texto, BusquedaDeArticulos.extraer(texto).texto()).isEmpty())
                        || LecturaDeCompra.diceQueNo(texto)) {
                    olvidarPiezasSinArticulo(clienteId);
                }
            }
            if (piezas == null) {
                return;
            }
            if (piezas < 2 || piezas > ValidadorDeSolicitud.MAX_CANTIDAD) {
                piezasDichas.remove(clienteId);
                return;
            }
            piezasDichas.put(clienteId, new PiezasDichas(piezas, ""));
            log.info("WhatsApp cliente {}: guardian=PIEZAS_SIN_ARTICULO dijo {} piezas y no de cuál; se revisan en cuanto diga el artículo", clienteId, piezas);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudieron guardar las piezas sin artículo ({})", clienteId, e.toString());
        }
    }

    @Override
    public void olvidarPiezasSinArticulo(long clienteId) {
        if (faltaSaberDeCual(clienteId)) {
            piezasDichas.remove(clienteId);
        }
    }

    @Override
    public BusquedaDeArticulos.Termino piezasPorRevisar(long clienteId) {
        PiezasDichas p = piezasDichas.get(clienteId);
        return p == null || p.piezas() < 2 || hayAlgoPendiente(clienteId) ? null : new BusquedaDeArticulos.Termino(p.loQuePidio(), p.piezas());
    }

    private boolean faltaSaberDeCual(long clienteId) {
        PiezasDichas p = piezasDichas.get(clienteId);
        return p != null && p.faltaElArticulo();
    }

    @Override
    public Optional<RespuestaDePedido> alDecirDeCualArticulo(long clienteId, String texto) {
        try {
            if (texto == null || !faltaSaberDeCual(clienteId) || hayAlgoPendiente(clienteId)) {
                return Optional.empty();
            }
            var deVarios = deColorVarios(texto, BusquedaDeArticulos.extraer(texto).texto());
            BusquedaDeArticulos.Termino dicho = PiezasSinArticulo.articuloQueDice(deVarios.map(ConElColorVarios::mensaje).orElse(texto));
            if (dicho == null) {
                return Optional.empty();
            }
            // En pregunta («¿y de la bolsa guess?») solo si lo nombra tal cual: «¿dónde están?» no es un artículo que se le parezca.
            if (texto.contains("?") && buscarPorNombreQueSeOfrece(dicho.texto()).stream().noneMatch(a -> PiezasSinArticulo.loDiceTalCual(texto, a.nombre()))) {
                return Optional.empty();
            }
            // Le falta el «quiero» porque contesta a «¿de cuál artículo?»: se resuelve igual que «quiero la bolsa guess» (color, opciones, agotado).
            String comoPedido = "quiero " + (dicho.cantidad() == null ? "" : dicho.cantidad() + " ") + dicho.texto() + (deVarios.isPresent() ? " varios" : "");
            log.info("WhatsApp cliente {}: guardian=DE_CUAL_ARTICULO dijo «{}» después de decir las piezas; lo busca el sistema", clienteId,
                    limpiar(dicho.texto(), MAX_NOMBRE));
            return alPedirConUnColor(clienteId, comoPedido).or(() -> alBuscarArticuloPorNombre(clienteId, comoPedido));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo buscar el artículo de las piezas que dijo ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * R77: ¿estas son las piezas que dijo antes que el artículo y ya se sabe cuál es ({@code loSenalo})? Entonces se revisa si alcanzan ahí mismo,
     * sin esperar su «sí». Si el artículo no es seguro (se parece, lo adivinó la IA), primero «¿Es este?», como siempre.
     */
    private boolean seRevisanYa(long clienteId, Integer cantidad, boolean loSenalo) {
        PiezasDichas p = loSenalo && cantidad != null ? piezasDichas.get(clienteId) : null;
        return p != null && p.faltaElArticulo() && p.piezas() == cantidad;
    }

    /** B: las piezas que ya dijo, si este artículo es de lo que pidió; null si no las dijo o si el artículo es otra cosa. */
    private Integer piezasDichasPara(long clienteId, ArticuloParaPedido articulo) {
        try {
            PiezasDichas p = piezasDichas.get(clienteId);
            if (p == null || articulo == null || p.piezas() < 1 || p.piezas() > ValidadorDeSolicitud.MAX_CANTIDAD) {
                return null;
            }
            if (!p.faltaElArticulo() && !BusquedaDeArticulos.esDeLoQuePidio(p.loQuePidio(), articulo.nombre())) {
                log.info("WhatsApp cliente {}: guardian=PIEZAS_DICHAS el artículo {} no es de «{}»; no se le ponen las {} pieza(s) que dijo",
                        clienteId, articulo.id(), limpiar(p.loQuePidio(), MAX_NOMBRE), p.piezas());
                return null;
            }
            log.info("WhatsApp cliente {}: guardian=PIEZAS_DICHAS se propone el artículo {} con las {} pieza(s) que ya dijo (no se le vuelven a "
                    + "preguntar)", clienteId, articulo.id(), p.piezas());
            return p.piezas();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** B: para la IA, las piezas que el cliente ya dijo y guardó el sistema. Vacío si no hay. */
    private String piezasQueYaDijo(long clienteId) {
        try {
            PiezasDichas p = piezasDichas.get(clienteId);
            if (p == null) {
                return "";
            }
            if (p.faltaElArticulo()) {
                return "- PIEZAS QUE YA DIJO: quiere " + p.piezas() + " pieza(s), sin decir de cuál artículo. No de todos hay tantas: NO le digas que puede llevar "
                        + p.piezas() + " ni que sí hay. Si por la plática ya se sabe cuál quiere, escribe la marca con \"cantidad\":" + p.piezas()
                        + " y el sistema lo revisa; si no, contesta lo que preguntó y pregúntale «¿De cuál artículo? Así reviso si alcanza». NO le vuelvas a "
                        + "preguntar cuántas piezas.\n";
            }
            return "- PIEZAS QUE YA DIJO: pidió " + p.piezas() + " de «" + limpiar(p.loQuePidio(), MAX_NOMBRE) + "». No sabes si hay tantas: NO le digas "
                    + "que puede llevar " + p.piezas() + ", eso lo revisa el sistema. Si elige uno de esos, NO le "
                    + "preguntes cuántas piezas: en la marca pon \"cantidad\":" + p.piezas() + " (solo si el artículo es de eso que pidió).\n";
        } catch (RuntimeException e) {
            return "";
        }
    }

    /**
     * A: «quiero cien cecy» y nada de la tienda se llama, se describe ni es de una categoría con esa palabra: el sistema le pregunta
     * «¿Estás buscando *cecy*?» (sin la cantidad ni la campaña). Letras sin sentido («quiero asdfgh») → «No entendí bien lo que buscas».
     * Vacío si no hay UNA palabra candidata clara, si algo sí coincide o si el sistema ya espera otra respuesta: sigue la IA como siempre.
     */
    @Override
    public Optional<RespuestaDePedido> alNoEncontrarloPorNombre(long clienteId, String texto) {
        if (texto == null || !LecturaDeCompra.quiereComprar(texto) || LecturaDeCompra.estaNavegando(texto) || LecturaDeCompra.pideEseArticulo(texto)
                || !LecturaDeCompra.candidatosDeCodigo(texto).isEmpty() || LecturaDeCompra.hablaDeOtraCosa(texto)
                || LecturaDeCompra.pidePersona(texto) || LecturaDeCompra.pideVerCampanaOCarrito(texto) || LecturaDeCompra.pideFoto(texto)
                || LecturaDeCompra.esFinDeCompra(texto) || LecturaDeCompra.mencionaUnPrecio(texto)) {
            return Optional.empty();
        }
        try {
            if (hayAlgoPendiente(clienteId)) {
                return Optional.empty();
            }
            String palabra = LecturaDeCompra.palabraPorConfirmar(texto);
            if (palabra == null) {
                return Optional.empty();
            }
            if (!buscarPorNombreQueSeOfrece(palabra).isEmpty() || nombraUnaCategoria(palabra) || algoLoMenciona(palabra)) {
                return Optional.empty();   // algo de la tienda sí se llama, se describe o es de esa categoría: la IA se lo enseña, como siempre
            }
            if (LecturaDeCompra.esTextoSinSentido(palabra)) {
                busquedaDudosa.remove(clienteId);
                piezasDichas.remove(clienteId);
                log.info("WhatsApp cliente {}: guardian=NO_ENTENDI_LO_QUE_BUSCA «{}» no parece el nombre de nada; se le pide que lo diga de otra forma",
                        clienteId, limpiar(palabra, MAX_NOMBRE));
                return Optional.of(new RespuestaDePedido(TextosDePedido.noEntendiLoQueBuscas(), false));
            }
            busquedaDudosa.put(clienteId, new BusquedaDudosa(palabra, PREGUNTADO));
            log.info("WhatsApp cliente {}: guardian=ESTAS_BUSCANDO «{}» no está en la tienda; el sistema le pregunta si eso busca", clienteId,
                    limpiar(palabra, MAX_NOMBRE));
            return Optional.of(new RespuestaDePedido(TextosDePedido.estasBuscando(palabra), false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló el «¿Estás buscando…?» ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * A: su respuesta a «¿Estás buscando *X*?» y a «¿Quieres que te los muestre?» (las haya escrito el sistema o la IA). Solo vale si lo ÚLTIMO
     * que se le escribió sigue siendo esa pregunta. «Sí» → se busca X (1 a 3 → «¿Es este?» o la lista para elegir; más → lista; nada →
     * «No tengo X… ¿quieres que te los muestre?»); «no» → «¿Qué buscas entonces?». Al «¿te los muestro?»: «sí» → artículos reales del
     * catálogo; «no» → «Está bien…» (o «¿algo más?» si ya lleva algo). Vacío si contestó otra cosa: sigue lo de siempre.
     */
    @Override
    public Optional<RespuestaDePedido> alResponderSiBuscaEso(long clienteId, String texto, String ultimoDelBot) {
        if (texto == null || texto.isBlank() || ultimoDelBot == null || ultimoDelBot.isBlank()) {
            return Optional.empty();
        }
        // Primero lo que no cuesta: si lo último que se le escribió no es ninguna de estas dos preguntas, no se lee ni se toca el estado.
        String preguntada = LecturaDeCompra.loQueElBotPreguntaSiBusca(ultimoDelBot);
        if (preguntada == null && !LecturaDeCompra.ofreceMostrarOtros(ultimoDelBot)) {
            return Optional.empty();
        }
        try {
            BusquedaDudosa guardada = busquedaDudosa.remove(clienteId);   // vale solo para la respuesta que sigue
            if (hayAlgoPendiente(clienteId)) {
                return Optional.empty();   // el sistema espera otra cosa (confirmación, lista, datos…): sigue su flujo
            }
            if (preguntada != null) {
                // La palabra tal como la escribió el cliente (la guardó el sistema) si es la misma que dice la pregunta; si no, la de la pregunta.
                String palabra = guardada != null && guardada.palabra() != null
                        && TextosDePedido.clave(guardada.palabra()).equals(TextosDePedido.clave(preguntada)) ? guardada.palabra() : preguntada;
                if (afirmaSinMas(texto, palabra)) {
                    Integer piezas = LecturaDeCompra.piezasConElArticulo(texto, null);   // R2-A: la misma lectura de «N <artículo>»
                    if (piezas != null && piezas >= 1 && piezas <= ValidadorDeSolicitud.MAX_CANTIDAD && !LecturaDeCompra.mencionaUnPrecio(texto)) {
                        piezasDichas.put(clienteId, new PiezasDichas(piezas, TextosDePedido.clave(palabra)));   // «sí, quiero 3»
                    }
                    log.info("WhatsApp cliente {}: guardian=ESTAS_BUSCANDO confirmó que busca «{}»; lo busca el sistema", clienteId, limpiar(palabra, MAX_NOMBRE));
                    return Optional.of(buscarLoQueConfirmo(clienteId, palabra));
                }
                if (LecturaDeCompra.diceQueNo(texto)) {
                    piezasDichas.remove(clienteId);
                    log.info("WhatsApp cliente {}: guardian=ESTAS_BUSCANDO no busca «{}»; se le pregunta qué busca", clienteId, limpiar(palabra, MAX_NOMBRE));
                    return Optional.of(new RespuestaDePedido(TextosDePedido.queBuscasEntonces(), false));
                }
                return Optional.empty();
            }
            // Lo último fue «¿Quieres que te los muestre?» (otros artículos).
            if (LecturaDeCompra.quiereQueSeLosMuestre(texto)) {
                log.info("WhatsApp cliente {}: guardian=OTROS_ARTICULOS aceptó ver otros artículos; los arma el sistema con el catálogo real", clienteId);
                return Optional.of(mostrarOtrosArticulos(clienteId));
            }
            if (LecturaDeCompra.diceQueNo(texto)) {
                piezasDichas.remove(clienteId);
                if (!ventasEnCurso.lineas(clienteId).isEmpty()) {
                    Optional<RespuestaDePedido> algoMas = preguntarSiQuiereAlgoMas(clienteId);
                    if (algoMas.isPresent()) {
                        return algoMas;
                    }
                }
                return Optional.of(new RespuestaDePedido(TextosDePedido.estaBienDimeQueBuscas(), false));
            }
            return Optional.empty();
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la respuesta a «¿Estás buscando…?» ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /** A: «sí», «sí, eso», «sí, cecy», «sí, quiero 3»: un sí sin pedir otra cosa (la palabra preguntada y la cantidad no cuentan como otra cosa). */
    private static boolean afirmaSinMas(String texto, String palabra) {
        if (LecturaDeCompra.soloAfirma(texto)) {
            return true;
        }
        String t = " " + TextosDePedido.clave(texto) + " ";
        for (String w : TextosDePedido.clave(palabra).split(" ")) {
            if (!w.isBlank()) {
                t = t.replace(" " + w + " ", " ");
            }
        }
        t = t.replaceAll("\\b(?:\\d{1,3}|piezas?|pzas?|una|uno|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez)\\b", " ")
                .replaceAll("\\s+", " ").trim();
        return !t.isEmpty() && LecturaDeCompra.soloAfirma(t);
    }

    /** A: su «sí» a «¿Estás buscando *palabra*?»: se busca con las mismas reglas de siempre; si no hay, se le ofrece ver otros artículos. */
    private RespuestaDePedido buscarLoQueConfirmo(long clienteId, String palabra) {
        List<ArticuloParaPedido> encontrados = buscarPorNombreQueSeOfrece(palabra);
        if (!encontrados.isEmpty() && encontrados.size() <= 3) {
            borradores.descartar(clienteId);
            Optional<RespuestaDePedido> r = resolverPorNombre(clienteId, new BusquedaDeArticulos.Termino(palabra, null), encontrados, palabra);
            if (r.isPresent()) {
                return r.get();
            }
        }
        if (!encontrados.isEmpty() || !catalogo.buscarParaVer(null, palabra, 0, 1).isEmpty()) {
            return paginaParaVer(clienteId, null, palabra, 0);
        }
        busquedaDudosa.put(clienteId, new BusquedaDudosa(palabra, OFRECIDO));
        log.info("WhatsApp cliente {}: guardian=ESTAS_BUSCANDO no hay «{}» en la tienda; se le ofrece ver otros artículos", clienteId,
                limpiar(palabra, MAX_NOMBRE));
        return new RespuestaDePedido(TextosDePedido.noTengoEso(palabra), false);
    }

    /**
     * A: aceptó ver otros artículos: el SISTEMA arma la lista con artículos reales que se ofrecen (un poco de cada categoría, hasta 5),
     * numerada para elegir como cualquier lista del sistema. Con una sola categoría, su primera página (con «ver más»).
     */
    private RespuestaDePedido mostrarOtrosArticulos(long clienteId) {
        List<String> categorias = categoriasParaLaIa();
        if (categorias.size() == 1) {
            return paginaParaVer(clienteId, categorias.get(0), null, 0);
        }
        List<String> usadas = categorias.size() > TAMANO_DE_LISTA ? categorias.subList(0, TAMANO_DE_LISTA) : categorias;
        int porCategoria = usadas.isEmpty() ? 0 : (TAMANO_DE_LISTA + usadas.size() - 1) / usadas.size();
        List<List<ArticuloParaPedido>> deCadaUna = new ArrayList<>();
        for (String c : usadas) {
            try {
                deCadaUna.add(catalogo.buscarParaVer(c, null, 0, porCategoria).stream().filter(ArticuloParaPedido::seOfrece).toList());
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: no se pudieron leer artículos de la categoría {} ({})", clienteId, c, e.toString());
            }
        }
        // De uno en uno por categoría, para que salga un poco de todo.
        List<ArticuloParaPedido> lista = new ArrayList<>();
        for (int vuelta = 0; vuelta < porCategoria && lista.size() < TAMANO_DE_LISTA; vuelta++) {
            for (List<ArticuloParaPedido> deEsta : deCadaUna) {
                if (vuelta < deEsta.size() && lista.size() < TAMANO_DE_LISTA) {
                    ArticuloParaPedido o = deEsta.get(vuelta);
                    if (lista.stream().noneMatch(x -> x.id() == o.id())) {
                        lista.add(o);
                    }
                }
            }
        }
        if (lista.isEmpty()) {
            ultimaBusqueda.remove(clienteId);
            return new RespuestaDePedido(TextosDePedido.teAyudoABuscar(), false);
        }
        borradores.descartar(clienteId);
        soltarEsperaDeCantidad(clienteId);
        confirmacionPendiente.remove(clienteId);
        precioOPiezas.remove(clienteId);
        ofertaDeStock.remove(clienteId);
        quitarPendiente.remove(clienteId);
        reintentosDeEleccion.remove(clienteId);
        unoPorUno.remove(clienteId);
        ultimaBusqueda.remove(clienteId);
        eleccionPendiente.put(clienteId, new EleccionPendiente(new ArrayList<>(lista), null));
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        List<String> renglones = lista.stream()
                .map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(pc, o) + codigoEnOpcion(o)).toList();
        List<String> nombres = categorias.stream().limit(6).map(c -> c.toLowerCase(java.util.Locale.ROOT)).toList();
        return new RespuestaDePedido(TextosDePedido.otrosArticulos(renglones, nombres), false);
    }

    /** ¿Alguna palabra (de 3 letras o más) es el nombre de una categoría real («bolsas», «juguetes»)? Entonces no es el nombre de un artículo. */
    private boolean nombraUnaCategoria(String palabras) {
        if (palabras == null || palabras.isBlank()) {
            return false;
        }
        List<String> categorias = categoriasParaLaIa();
        for (String w : TextosDePedido.clave(palabras).split(" ")) {
            if (w.length() < 3) {
                continue;
            }
            for (String c : categorias) {
                if (BusquedaDeArticulos.puntaje(w, c) >= BusquedaDeArticulos.MINIMO) {
                    return true;
                }
            }
        }
        return false;
    }

    /** D: «quiero bolsas» (nombra una categoría y no dice «ese/esa»): quiere ver la categoría, no escoger entre lo que se le enseñó. */
    private boolean pideLaCategoria(String texto) {
        return !LecturaDeCompra.senalaLoMostrado(texto) && nombraUnaCategoria(BusquedaDeArticulos.extraer(texto).texto());
    }

    /** ¿Algún artículo que se ofrece trae esa palabra en el nombre (con errores de dedo), la descripción, la marca o el color? */
    private boolean algoLoMenciona(String palabras) {
        for (String w : TextosDePedido.clave(palabras).split(" ")) {
            if (w.length() >= 3 && !catalogo.buscarParaVer(null, w, 0, 1).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * D: «quiero ese carro» y en lo último que vio (una lista de la IA) hay 2 o 3 que coinciden: no se escoge uno; se le proponen de uno en
     * uno. Si un código tiene varias tallas o colores, vacío (sigue lo de siempre). Si de esos solo uno se sigue ofreciendo, se confirma ese.
     */
    @Override
    public Optional<RespuestaDePedido> ofrecerUnoPorUno(long clienteId, String texto, List<String> codigos) {
        if (texto == null || codigos == null || codigos.size() < 2 || codigos.size() > MAX_UNO_POR_UNO
                || LecturaDeCompra.mencionaUnPrecio(texto) || LecturaDeCompra.cantidadNoValida(texto) || LecturaDeCompra.piezasDeMas(texto) != null) {
            return Optional.empty();
        }
        try {
            if (confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                    || articuloEsperandoCantidad.containsKey(clienteId) || precioOPiezas.containsKey(clienteId)
                    || quitarPendiente.containsKey(clienteId) || pideLaCategoria(texto)) {
                return Optional.empty();
            }
            List<ArticuloParaPedido> candidatos = new ArrayList<>();
            for (String codigo : codigos) {
                List<ArticuloParaPedido> seOfrecen = leerOpcionesPorCodigo(codigo).stream().filter(ArticuloParaPedido::seOfrece).toList();
                if (seOfrecen.size() > 1) {
                    return Optional.empty();   // ese código tiene varias tallas o colores: sigue lo de siempre
                }
                if (seOfrecen.size() == 1 && candidatos.stream().noneMatch(c -> c.id() == seOfrecen.get(0).id())) {
                    candidatos.add(seOfrecen.get(0));
                }
            }
            if (candidatos.isEmpty()) {
                return Optional.empty();
            }
            Integer dicha = LecturaDeCompra.piezasConElArticulo(texto, null);   // R2-A: la misma lectura de «N <artículo>»
            Integer cantidad = dicha != null && dicha >= 1 && dicha <= ValidadorDeSolicitud.MAX_CANTIDAD ? dicha : null;
            borradores.descartar(clienteId);
            if (candidatos.size() == 1) {
                ArticuloParaPedido unico = candidatos.get(0);
                return Optional.of(conArticuloElegido(clienteId, unico, cantidad != null ? cantidad : piezasDichasPara(clienteId, unico)));
            }
            log.info("WhatsApp cliente {}: guardian=UNO_POR_UNO «{}» coincide con {} artículos de lo que se le mostró; se le proponen de uno en uno",
                    clienteId, limpiar(texto, MAX_NOMBRE), candidatos.size());
            return Optional.of(empezarUnoPorUno(clienteId, candidatos.stream().map(ArticuloParaPedido::id).toList(), cantidad, false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló el «uno por uno» ({}); sigue lo de siempre", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * Ronda 2 (R2-B, QA 2026-12-10): «quiero ese carro» y la última lista que vio se le presentó como carros
     * ({@link LecturaDeCompra#listaQueSenala}): son TODOS los de esa lista, en el orden en que se le mostraron (antes ganaba el único cuyo
     * nombre dice «carro», LANCHA CARROS, directo; y con su «no» ya no había siguiente).
     * <ul>
     *   <li>Cada renglón es UN artículo, como ya los distingue la tienda (cada color o talla es su propio artículo, y así los enseña el sistema
     *   al preguntar «¿cuál opción?»). Si su código tiene varios a la venta, el renglón dice cuál (su color en «Color: Amarillo» o en la
     *   descripción); si no se sabe cuál, vacío: sigue lo de siempre, no se inventa.</li>
     *   <li>1 → «¿Es este?» como siempre; 2 o 3 → de uno en uno en ese orden; 4 o más renglones → vacío (como antes).</li>
     *   <li>La cantidad: la que dice ahora, o la que ya dijo al pedir ESO («quiero 1 carro de niño» → «quiero ese carro»: 1), para todos los
     *   de la lista (se le presentaron como eso).</li>
     * </ul>
     * Los candados no cambian: todo pasa por {@link #conArticuloElegido} (primero «¿Es este?»; el stock, con su «sí»).
     */
    @Override
    public Optional<RespuestaDePedido> ofrecerDeLaLista(long clienteId, String texto, List<LecturaDeCompra.EnLaLista> deLaLista) {
        if (texto == null || deLaLista == null || deLaLista.isEmpty() || deLaLista.size() > MAX_UNO_POR_UNO
                || LecturaDeCompra.mencionaUnPrecio(texto) || LecturaDeCompra.cantidadNoValida(texto) || LecturaDeCompra.piezasDeMas(texto) != null) {
            return Optional.empty();
        }
        try {
            if (confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                    || articuloEsperandoCantidad.containsKey(clienteId) || precioOPiezas.containsKey(clienteId)
                    || quitarPendiente.containsKey(clienteId)) {
                return Optional.empty();
            }
            List<ArticuloParaPedido> candidatos = new ArrayList<>();
            boolean comoLaLista = true;
            for (LecturaDeCompra.EnLaLista renglon : deLaLista) {
                List<ArticuloParaPedido> seOfrecen = leerOpcionesPorCodigo(renglon.codigo()).stream().filter(ArticuloParaPedido::seOfrece).toList();
                ArticuloParaPedido este = seOfrecen.size() == 1 ? seOfrecen.get(0) : null;
                if (seOfrecen.size() > 1) {
                    este = unaSolaOpcion(renglon.detalle(), seOfrecen);
                    if (este == null) {
                        // QA 2026-12-10: la IA listó «Hot Wheels» sin decir el color y su código tiene 2 a la venta. No se rinde ni se escoge uno:
                        // se proponen TODAS sus opciones (cada color es su propio artículo), una por una, en el orden de la tienda.
                        log.info("WhatsApp cliente {}: guardian=UNO_POR_UNO el renglón «{}» (código {}) no dice cuál de sus {} opciones es; se "
                                + "ofrecen todas", clienteId, limpiar(renglon.nombre(), MAX_NOMBRE), renglon.codigo(), seOfrecen.size());
                        comoLaLista = false;
                        for (ArticuloParaPedido opcion : seOfrecen) {
                            if (candidatos.stream().noneMatch(c -> c.id() == opcion.id())) {
                                candidatos.add(opcion);
                            }
                        }
                        if (candidatos.size() > MAX_UNO_POR_UNO) {
                            return Optional.empty();
                        }
                        continue;
                    }
                }
                ArticuloParaPedido elDelRenglon = este;
                if (elDelRenglon == null || candidatos.stream().anyMatch(c -> c.id() == elDelRenglon.id())) {
                    comoLaLista = false;   // ya no se vende o se repite: los números que vio ya no son los de aquí
                    continue;
                }
                candidatos.add(elDelRenglon);
            }
            if (candidatos.isEmpty()) {
                return Optional.empty();
            }
            Integer dicha = LecturaDeCompra.piezasConElArticulo(texto, null);   // R2-A: la misma lectura de «N <artículo>»
            Integer cantidad = dicha != null && dicha >= 1 && dicha <= ValidadorDeSolicitud.MAX_CANTIDAD ? dicha : piezasDeLoQuePidio(clienteId, texto);
            borradores.descartar(clienteId);
            if (candidatos.size() == 1) {
                ArticuloParaPedido unico = candidatos.get(0);
                return Optional.of(conArticuloElegido(clienteId, unico, cantidad != null ? cantidad : piezasDichasPara(clienteId, unico)));
            }
            log.info("WhatsApp cliente {}: guardian=UNO_POR_UNO «{}» señala la lista que vio ({} artículos); se le proponen de uno en uno en su orden",
                    clienteId, limpiar(texto, MAX_NOMBRE), candidatos.size());
            return Optional.of(empezarUnoPorUno(clienteId, candidatos.stream().map(ArticuloParaPedido::id).toList(), cantidad, comoLaLista));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló el «uno por uno» de la lista ({}); sigue lo de siempre", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * QA 2026-12-10: las piezas que dijo al pedir algo («quiero 1 carro de niño») para elegir por número de una lista que se le presentó como eso:
     * valen si ALGUNO de los nombres de la lista es de lo que pidió (así una lista de otra cosa no las usa). null si no dijo piezas.
     */
    private Integer piezasDeLaListaQuePidio(long clienteId, List<String> nombresDeLaLista) {
        try {
            PiezasDichas p = piezasDichas.get(clienteId);
            if (p == null || p.piezas() < 1 || p.piezas() > ValidadorDeSolicitud.MAX_CANTIDAD || nombresDeLaLista == null
                    || (!p.faltaElArticulo() && nombresDeLaLista.stream().noneMatch(n -> BusquedaDeArticulos.esDeLoQuePidio(p.loQuePidio(), n)))) {
                return null;
            }
            log.info("WhatsApp cliente {}: guardian=PIEZAS_DICHAS eligió de la lista de lo que pidió («{}»); se proponen las {} pieza(s) que ya dijo",
                    clienteId, limpiar(p.loQuePidio(), MAX_NOMBRE), p.piezas());
            return p.piezas();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * QA 2026-12-10: ver {@link PedidoPorWhatsappCasoUso#alElegirDeLaListaDeCampana}. Los renglones los lee {@link LecturaDeCompra#articulosDeLaLista}
     * (el código de barras de cada viñeta). Con un código de varias opciones que el renglón no distingue, se le proponen todas de una en una.
     */
    @Override
    public Optional<RespuestaDePedido> alElegirDeLaListaDeCampana(long clienteId, String texto, String ultimoDelBot) {
        try {
            if (ultimoDelBot == null || !ultimoDelBot.contains(com.ventas.key.hexagonal.whatsapp.dominio.modelo.ContextoDeCampana.ENCABEZADO_LISTA)
                    || confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                    || articuloEsperandoCantidad.containsKey(clienteId) || precioOPiezas.containsKey(clienteId)
                    || quitarPendiente.containsKey(clienteId)) {
                return Optional.empty();
            }
            Integer numero = LecturaDeCompra.numeroEnLaLista(texto);
            if (numero == null) {
                return Optional.empty();
            }
            List<LecturaDeCompra.EnLaLista> renglones = LecturaDeCompra.articulosDeLaLista(ultimoDelBot);
            if (numero < 1 || numero > renglones.size()) {
                return Optional.empty();
            }
            LecturaDeCompra.EnLaLista renglon = renglones.get(numero - 1);
            List<ArticuloParaPedido> seOfrecen = leerOpcionesPorCodigo(renglon.codigo()).stream().filter(ArticuloParaPedido::seOfrece).toList();
            if (seOfrecen.isEmpty()) {
                return Optional.empty();
            }
            ArticuloParaPedido elegido = seOfrecen.size() == 1 ? seOfrecen.get(0) : unaSolaOpcion(renglon.detalle(), seOfrecen);
            if (elegido != null) {
                log.info("WhatsApp cliente {}: guardian=LISTA_CAMPANA eligió el {} de la lista de la campaña; se le propone ese", clienteId, numero);
                return Optional.of(conArticuloElegido(clienteId, elegido, piezasDichasPara(clienteId, elegido), true));
            }
            if (seOfrecen.size() > MAX_UNO_POR_UNO) {
                return Optional.empty();
            }
            log.info("WhatsApp cliente {}: guardian=LISTA_CAMPANA el {} de la lista de la campaña tiene {} opciones; se le proponen de una en una",
                    clienteId, numero, seOfrecen.size());
            return Optional.of(empezarUnoPorUno(clienteId, seOfrecen.stream().map(ArticuloParaPedido::id).toList(), null, false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la elección de la lista de la campaña ({}); sigue lo de siempre", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * R2-B: las piezas que ya dijo al pedir ESO que ahora señala («quiero 1 carro de niño» y luego «quiero ese carro»: 1). Valen para cualquier
     * artículo de la lista que se le presentó como eso, aunque su nombre no lo diga («Hot Wheels»). null si no las dijo o pidió otra cosa.
     */
    private Integer piezasDeLoQuePidio(long clienteId, String texto) {
        try {
            PiezasDichas p = piezasDichas.get(clienteId);
            if (p == null || p.piezas() < 1 || p.piezas() > ValidadorDeSolicitud.MAX_CANTIDAD) {
                return null;
            }
            String nombra = BusquedaDeArticulos.extraer(texto).texto();
            if (!p.faltaElArticulo() && !BusquedaDeArticulos.mismaCosa(p.loQuePidio(), nombra)) {
                return null;
            }
            log.info("WhatsApp cliente {}: guardian=PIEZAS_DICHAS señala lo que pidió («{}»); se proponen las {} pieza(s) que ya dijo", clienteId,
                    limpiar(p.loQuePidio(), MAX_NOMBRE), p.piezas());
            return p.piezas();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** D: empieza a proponerle esos artículos de uno en uno, desde el primero. {@code comoLaLista}: ver {@link UnoPorUno}. */
    private RespuestaDePedido empezarUnoPorUno(long clienteId, List<Integer> ids, Integer cantidad, boolean comoLaLista) {
        soltarEsperaDeCantidad(clienteId);
        eleccionPendiente.remove(clienteId);
        reintentosDeEleccion.remove(clienteId);
        reintentosDeConfirmacion.remove(clienteId);
        return proponerUnoPorUno(clienteId, new UnoPorUno(new ArrayList<>(ids), cantidad, 0, comoLaLista), true, false);
    }

    /**
     * D: le propone el artículo {@code u.actual()} con el «¿Es este?» de siempre ({@link #conArticuloElegido}: sin stock antes del «sí») y le
     * dice cuál de cuántos es. Se salta los que ya no se ofrecen; {@code daLaVuelta}: al llegar al último sigue con el primero («el otro»).
     */
    private RespuestaDePedido proponerUnoPorUno(long clienteId, UnoPorUno u, boolean empezando, boolean daLaVuelta) {
        int total = u.articulos().size();
        int intentos = daLaVuelta ? total : total - u.actual();
        for (int paso = 0; paso < intentos; paso++) {
            int k = (u.actual() + paso) % total;
            Optional<ArticuloParaPedido> a = leerArticulo(u.articulos().get(k));
            if (a.isEmpty() || !a.get().seOfrece()) {
                continue;   // ya no se ofrece: se salta
            }
            Integer piezas = u.cantidad() != null ? u.cantidad() : piezasDichasPara(clienteId, a.get());
            RespuestaDePedido r = conArticuloElegido(clienteId, a.get(), piezas);
            ConfirmacionPendiente quedo = confirmacionPendiente.get(clienteId);
            if (quedo == null || quedo.articulo() == null || quedo.articulo().id() != a.get().id()) {
                unoPorUno.remove(clienteId);
                return r;
            }
            unoPorUno.put(clienteId, new UnoPorUno(u.articulos(), u.cantidad(), k, u.comoLaLista()));
            return new RespuestaDePedido(TextosDePedido.unoDeVarios(k + 1, total, r.texto(), empezando), r.requiereAtencion(), r.borradorPendiente());
        }
        unoPorUno.remove(clienteId);
        return new RespuestaDePedido(TextosDePedido.entoncesCual(), false);
    }

    /**
     * D: con uno de ellos esperando su «sí»: «no» (o «ese no») → el siguiente (en el último, «¿qué otro te gustaría?»); «el otro», «el
     * siguiente» → el que sigue, y del último regresa al primero; «ninguno», «no gracias» → ninguno. Vacío si contestó otra cosa o si ya no
     * se está proponiendo ESE artículo de uno en uno: sigue la confirmación de siempre.
     */
    private Optional<RespuestaDePedido> siguienteUnoPorUno(long clienteId, ArticuloParaPedido propuesto, String texto) {
        UnoPorUno u = unoPorUno.get(clienteId);
        if (u == null) {
            return Optional.empty();
        }
        int total = u.articulos() == null ? 0 : u.articulos().size();
        if (total < 2 || u.actual() < 0 || u.actual() >= total || propuesto == null || u.articulos().get(u.actual()) != propuesto.id()) {
            unoPorUno.remove(clienteId);   // ya se está confirmando otra cosa
            return Optional.empty();
        }
        boolean ninguno = LecturaDeCompra.noEsNinguno(texto);
        boolean elOtro = !ninguno && LecturaDeCompra.pideElSiguiente(texto);
        // «no», «nel», «ese no», «no es eso»: no es este. («Ya no lo quiero», «cancelar» no: eso suelta el artículo, como siempre.)
        boolean no = !ninguno && !elOtro && (LecturaDeCompra.esNegacion(texto)
                || (LecturaDeCompra.diceQueNo(texto) && !LecturaDeCompra.noLoQuiere(texto)));
        if (!ninguno && !elOtro && !no) {
            return Optional.empty();
        }
        reintentosDeConfirmacion.remove(clienteId);
        confirmacionPendiente.remove(clienteId);
        ofertaDeStock.remove(clienteId);
        precioOPiezas.remove(clienteId);
        if (ninguno || (no && u.actual() >= total - 1)) {
            if (!ninguno) {
                // «¿qué otro te gustaría?» y contesta «el 2»: ver alElegirDeLaRondaTerminada. El número es el que el propio bot le dijo
                // («este es el 2 de 3»), aunque la lista de la IA tuviera menos renglones (un código con dos colores).
                rondaTerminada.put(clienteId, u);
            }
            unoPorUno.remove(clienteId);
            colaPorNombre.remove(clienteId);
            log.info("WhatsApp cliente {}: guardian=UNO_POR_UNO no quiso ninguno de los {} que se le enseñaron; se le pregunta cuál quiere", clienteId, total);
            return Optional.of(new RespuestaDePedido(TextosDePedido.entoncesCual(), false));
        }
        int siguiente = elOtro ? (u.actual() + 1) % total : u.actual() + 1;
        log.info("WhatsApp cliente {}: guardian=UNO_POR_UNO no es el {} de {}; se le enseña el {}", clienteId, u.actual() + 1, total, siguiente + 1);
        return Optional.of(proponerUnoPorUno(clienteId, new UnoPorUno(u.articulos(), u.cantidad(), siguiente, u.comoLaLista()), false, elOtro));
    }

    /**
     * R2-B (ajuste, QA 2026-12-10): ya le enseñó de uno en uno TODOS los de la lista, dijo «no» a todos y el bot le preguntó «¿qué otro te
     * gustaría?»: «el 2», «el segundo», «la tercera» eligen ese de ESA lista (con su «¿Es este?» y su color). Solo si lo último que le dijo el
     * bot fue esa pregunta y no hay otra cosa pendiente; si no, vacío y sigue lo de siempre (la IA).
     */
    @Override
    public Optional<RespuestaDePedido> alElegirDeLaRondaTerminada(long clienteId, String texto, String ultimoDelBot) {
        try {
            UnoPorUno u = rondaTerminada.get(clienteId);
            if (u == null) {
                return Optional.empty();
            }
            if (ultimoDelBot == null || !ultimoDelBot.contains(TextosDePedido.entoncesCual())
                    || confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                    || articuloEsperandoCantidad.containsKey(clienteId) || precioOPiezas.containsKey(clienteId)
                    || quitarPendiente.containsKey(clienteId)) {
                rondaTerminada.remove(clienteId);
                return Optional.empty();
            }
            Integer numero = LecturaDeCompra.numeroEnLaLista(texto);
            if (numero == null || u.articulos() == null || numero < 1 || numero > u.articulos().size()) {
                return Optional.empty();   // sigue como antes; la ronda se conserva mientras el bot no diga otra cosa
            }
            rondaTerminada.remove(clienteId);
            int k = numero - 1;
            Optional<ArticuloParaPedido> elegido = leerArticulo(u.articulos().get(k));
            if (elegido.isEmpty() || !elegido.get().seOfrece()) {
                return Optional.empty();
            }
            log.info("WhatsApp cliente {}: guardian=UNO_POR_UNO tras sus «no», eligió el {} de {} por su número; se le propone ese", clienteId,
                    numero, u.articulos().size());
            Integer cantidad = u.cantidad();
            if (cantidad == null) {
                // QA 2026-12-10: tras sus «no» la cantidad que dijo al pedir ESO («quiero 1 carro de niño») sigue valiendo para los de esa ronda.
                List<String> nombres = new ArrayList<>();
                for (Integer id : u.articulos()) {
                    leerArticulo(id).ifPresent(a -> nombres.add(a.nombre()));
                }
                cantidad = piezasDeLaListaQuePidio(clienteId, nombres);
            }
            return Optional.of(proponerUnoPorUno(clienteId, new UnoPorUno(u.articulos(), cantidad, k, true), false, false));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la elección tras la ronda ({}); sigue lo de siempre", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * R2-B (ajuste 3, QA 2026-12-10): el bot le mandó una lista NUMERADA («Dime el número del que te guste»), el cliente siguió con otra cosa
     * («quiero ese carro», «no», «no») y el bot quedó en «¿qué otro te gustaría?» o «Está bien 😊 Si quieres ver algo…»: «el 2», «el segundo»
     * elige el 2 de ESA lista ({@code listaDelSistema}, el texto que el sistema le mandó), con su «¿Es este?» normal ({@link #conArticuloElegido}:
     * stock y precio como siempre). Vacío (sigue la IA) si lo último del bot fue otra cosa, hay algo pendiente, no es solo un número, el número
     * no cae en la lista o ese artículo ya no se ofrece.
     */
    @Override
    public Optional<RespuestaDePedido> alElegirDeLaListaNumerada(long clienteId, String texto, String ultimoDelBot, String listaDelSistema) {
        try {
            if (ultimoDelBot == null || listaDelSistema == null
                    || !(ultimoDelBot.contains(TextosDePedido.entoncesCual()) || ultimoDelBot.contains(TextosDePedido.estaBienDimeQueBuscas()))
                    || confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                    || articuloEsperandoCantidad.containsKey(clienteId) || precioOPiezas.containsKey(clienteId)
                    || quitarPendiente.containsKey(clienteId)) {
                return Optional.empty();
            }
            Integer numero = LecturaDeCompra.numeroEnLaLista(texto);
            if (numero == null) {
                return Optional.empty();
            }
            List<LecturaDeCompra.EnLaLista> renglones = LecturaDeCompra.renglonesNumerados(listaDelSistema);
            if (numero < 1 || numero > renglones.size()) {
                return Optional.empty();
            }
            LecturaDeCompra.EnLaLista renglon = renglones.get(numero - 1);
            List<ArticuloParaPedido> seOfrecen = leerOpcionesPorCodigo(renglon.codigo()).stream().filter(ArticuloParaPedido::seOfrece).toList();
            ArticuloParaPedido elegido = seOfrecen.size() == 1 ? seOfrecen.get(0) : seOfrecen.isEmpty() ? null : unaSolaOpcion(renglon.detalle(), seOfrecen);
            if (elegido == null) {
                return Optional.empty();
            }
            log.info("WhatsApp cliente {}: guardian=LISTA_NUMERADA eligió el {} de la lista que se le mandó; se le propone ese", clienteId, numero);
            Integer cantidad = piezasDichasPara(clienteId, elegido);
            if (cantidad == null) {
                // QA 2026-12-10: las piezas que dijo al pedir ESO («quiero 1 carro de niño») valen para esta lista aunque el nombre del elegido no
                // diga «carro» («HOT WHEELS AZUL»): la lista se le presentó como eso.
                cantidad = piezasDeLaListaQuePidio(clienteId, renglones.stream().map(LecturaDeCompra.EnLaLista::nombre).toList());
            }
            return Optional.of(conArticuloElegido(clienteId, elegido, cantidad, true));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la elección de la lista numerada ({}); sigue lo de siempre", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /**
     * Ronda 2 (R2-B, QA 2026-12-10): con uno de ellos esperando su «sí» y enseñándole TODOS los de la lista en su orden ({@code comoLaLista}),
     * «el segundo», «el 2», «la tercera», «no, el 3» eligen ESE: se le propone con su «¿Es este?» (el «sí» lo agrega; su «no», el siguiente),
     * con la misma cantidad. «Sí, el primero» con el primero esperando es su «sí» (vacío: lo agrega la confirmación de siempre). Vacío si no
     * eligió por número, si el número no está en la lista o si con solo unos de la lista el número que vio no es el de aquí.
     */
    private Optional<RespuestaDePedido> elegidoPorSuNumero(long clienteId, ArticuloParaPedido propuesto, String texto) {
        UnoPorUno u = unoPorUno.get(clienteId);
        if (u == null || !u.comoLaLista() || u.articulos() == null || propuesto == null) {
            return Optional.empty();
        }
        int total = u.articulos().size();
        if (total < 2 || u.actual() < 0 || u.actual() >= total || u.articulos().get(u.actual()) != propuesto.id()) {
            return Optional.empty();   // ya se confirma otra cosa: siguienteUnoPorUno lo suelta
        }
        Integer numero = LecturaDeCompra.numeroEnLaLista(texto);
        if (numero == null || numero < 1 || numero > total || (numero - 1 == u.actual() && LecturaDeCompra.esConfirmacion(texto))) {
            return Optional.empty();
        }
        reintentosDeConfirmacion.remove(clienteId);
        confirmacionPendiente.remove(clienteId);
        ofertaDeStock.remove(clienteId);
        precioOPiezas.remove(clienteId);
        int k = numero - 1;
        Optional<ArticuloParaPedido> elegido = leerArticulo(u.articulos().get(k));
        if (elegido.isEmpty() || !elegido.get().seOfrece()) {
            // El que eligió ya no se vende: se le dice (no se salta a otro sin avisar).
            unoPorUno.remove(clienteId);
            log.info("WhatsApp cliente {}: guardian=UNO_POR_UNO eligió el {} de {} y ya no se ofrece", clienteId, numero, total);
            return Optional.of(elegido.isPresent()
                    ? conArticuloElegido(clienteId, elegido.get(), u.cantidad() != null ? u.cantidad() : piezasDichasPara(clienteId, elegido.get()))
                    : new RespuestaDePedido(TextosDePedido.entoncesCual(), false));
        }
        log.info("WhatsApp cliente {}: guardian=UNO_POR_UNO eligió el {} de {} por su número; se le propone ese", clienteId, numero, total);
        return Optional.of(proponerUnoPorUno(clienteId, new UnoPorUno(u.articulos(), u.cantidad(), k, true), false, false));
    }

    /**
     * Un artículo → «¿Es este?»; 2 o 3 → pregunta cuál (queda como elección pendiente); ninguno o más de 3 (es una categoría) → sigue la IA.
     * O2: {@code texto} es el mensaje del cliente: un precio que dijo («dame la moto caja a $10») no es la cantidad y no cambia el de la
     * tienda; una cantidad que no sirve («quiero 0 de…») se avisa y no se supone ninguna.
     */
    private Optional<RespuestaDePedido> resolverPorNombre(long clienteId,
            com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.Termino termino, List<ArticuloParaPedido> encontrados,
            String texto) {
        if (encontrados.isEmpty()) {
            return Optional.empty();   // nada claro: sigue la IA con su catálogo
        }
        if (encontrados.size() > 3) {
            // F10 (2026-12-10): muchas coincidencias («bolsa cartera»): la lista numerada la arma el SISTEMA (antes la escribía la IA en texto libre y
            // el sistema no guardaba nada: «me la apartas» o «solo quiero 2» se confundían con otro artículo). Solo si no es una sola palabra suelta
            // de categoría con piezas dichas; el «ver más» queda guardado.
            log.info("WhatsApp cliente {}: guardian=LISTA_DEL_SISTEMA «{}» coincide con {}+ artículos; la lista la arma el sistema", clienteId,
                    termino.texto(), encontrados.size());
            return Optional.of(paginaParaVer(clienteId, null, termino.texto(), 0));
        }
        log.info("WhatsApp cliente {}: «{}» se resolvió por nombre ({} coincidencia(s))", clienteId, termino.texto(), encontrados.size());
        boolean cantidadQueNoSirve = LecturaDeCompra.cantidadNoValida(texto);
        if (encontrados.size() == 1) {
            ArticuloParaPedido a = encontrados.get(0);
            // «quiero la bolsa guess azul» y la Guess no es azul: se le dice antes de proponerla (el color no se descarta en silencio).
            Optional<RespuestaDePedido> deOtroColor = comprobarLoQuePidio(clienteId, a, LecturaDeCompra.coloresEnElTexto(texto), false);
            if (deOtroColor.isPresent()) {
                return deOtroColor;
            }
            // «agrega 1 más del teléfono licencia»: son piezas DE MÁS sobre las que ya lleva (el carrito guarda el total). Sin esto se proponía
            // «1 ×» y el «sí» dejaba el carrito en 1: perdía las que ya llevaba (QA 2026-12-09, 8 → 1).
            Integer cantidad = termino.cantidad();
            Integer deMas = LecturaDeCompra.piezasDeMas(texto);
            if (deMas != null && !LecturaDeCompra.mencionaUnPrecio(texto)) {
                cantidad = piezasEnElCarrito(clienteId, a.id()) + deMas;
            }
            // Ronda QA 2026-12-09 (B): no dijo cuántas ahora, pero sí al pedir ESO antes («quiero 1 carro de niño» → «quiero ese carro»).
            if (cantidad == null && deMas == null && !cantidadQueNoSirve && !LecturaDeCompra.mencionaUnPrecio(texto)) {
                cantidad = piezasDichasPara(clienteId, a);
            }
            Optional<RespuestaDePedido> porPrecio = siDijoUnPrecio(clienteId, a, cantidad, texto, true);
            if (porPrecio.isPresent()) {
                return porPrecio;
            }
            return Optional.of(conAvisoDeCantidadInvalida(cantidadQueNoSirve && a.seOfrece(),
                    conArticuloElegido(clienteId, a, cantidad, PiezasSinArticulo.loDiceTalCual(texto, a.nombre()))));
        }
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        List<String> renglones = encontrados.stream()
                .map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(pc, o) + codigoEnOpcion(o)).toList();
        eleccionPendiente.put(clienteId, new EleccionPendiente(encontrados, termino.cantidad()));
        String cual = TextosDePedido.cualOpcionPorNombre(renglones);
        // O2 (#1): dijo un precio que no es el de ninguna de las opciones: se le avisa que el de la tienda no cambia (la lista trae los reales).
        if (regateaConEstasOpciones(pc, encontrados, termino.cantidad(), texto)) {
            log.info("WhatsApp cliente {}: guardian=REGATEO dijo un precio que no es el de ninguna opción; se le muestran los reales", clienteId);
            cual = TextosDePedido.preciosDeLaLista() + "\n" + cual;
        }
        return Optional.of(conAvisoDeCantidadInvalida(cantidadQueNoSirve, new RespuestaDePedido(cual, false)));
    }

    /** ¿Dijo un precio (o «cien pesos», con letra) que no es el de ninguna de estas opciones ni el total de las piezas que dijo? */
    private static boolean regateaConEstasOpciones(Optional<PreciosDeCampana> pc, List<ArticuloParaPedido> opciones, Integer cantidad, String texto) {
        if (texto == null || !LecturaDeCompra.mencionaUnPrecio(texto)) {
            return false;
        }
        List<Double> dichos = LecturaDeCompra.preciosMencionados(texto);
        return dichos.isEmpty() || dichos.stream().anyMatch(d -> opciones.stream().noneMatch(o -> esSuPrecio(pc, o, cantidad, d)));
    }

    // ─────────────── R65 y R74 (2026-12-26): cuántas hay ───────────────

    /**
     * Preguntó cuántas hay o si alcanza para N, con una lista a la vista ({@code enLista}) o sin ella: el sistema busca de cuál habla (su número,
     * su nombre en la lista o su nombre en la tienda), le dice si hay y si le alcanza (nunca cuántas hay, R74) y deja ese artículo esperando su
     * «sí». Si no dijo de cuál y hay varias a la vista, se le pregunta y la lista sigue. Vacío si no pregunta eso o si no se sabe de qué artículo
     * (sigue lo de siempre).
     */
    private Optional<RespuestaDePedido> alPreguntarExistencias(long clienteId, String texto, EleccionPendiente enLista) {
        try {
            if (!LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()) {
                return Optional.empty();
            }
            List<ArticuloParaPedido> lista = enLista == null ? List.of() : enLista.opciones();
            List<String> nombres = lista.stream().map(ArticuloParaPedido::nombre).toList();
            Optional<LecturaConListaALaVista.PreguntaDeExistencias> leida = LecturaConListaALaVista.preguntaExistencias(texto);
            if (leida.isEmpty()) {
                // Se le preguntó «¿de cuál quieres saber?» y contesta con el número o el nombre.
                int i = enLista != null && enLista.preguntoCuantas() ? LecturaDeCompra.eleccion(texto, nombres) : -1;
                return i < 0 ? Optional.empty() : decirCuantasHay(clienteId, lista.get(i), enLista.cantidad(), lista);
            }
            var pregunta = leida.get();
            if (pregunta.lugar() != null && pregunta.lugar() >= 1 && pregunta.lugar() <= lista.size()) {
                return decirCuantasHay(clienteId, lista.get(pregunta.lugar() - 1), pregunta.paraCuantas(), lista);
            }
            if (pregunta.sinDecirCual()) {
                if (lista.isEmpty()) {
                    return Optional.empty();   // sin nada a la vista: lo que esté esperando piezas, o la IA
                }
                return lista.size() == 1 ? decirCuantasHay(clienteId, lista.get(0), pregunta.paraCuantas(), lista)
                        : preguntarDeCual(clienteId, lista, pregunta.paraCuantas());
            }
            if (pregunta.nombre().length() < 3) {
                return Optional.empty();
            }
            List<ArticuloParaPedido> deVarios = losDeColorVarios(texto, pregunta.nombre(), lista);
            if (!deVarios.isEmpty()) {
                return deVarios.size() == 1 ? decirCuantasHay(clienteId, deVarios.get(0), pregunta.paraCuantas(), lista)
                        : preguntarDeCual(clienteId, deVarios, pregunta.paraCuantas());
            }
            List<ArticuloParaPedido> deLaLista = lista.stream()
                    .filter(a -> BusquedaDeArticulos.puntaje(pregunta.nombre(), a.nombre()) >= BusquedaDeArticulos.MINIMO).toList();
            if (deLaLista.size() == 1) {
                return decirCuantasHay(clienteId, deLaLista.get(0), pregunta.paraCuantas(), lista);
            }
            if (deLaLista.size() > 1) {
                int i = LecturaDeCompra.eleccionPorNombre(texto, nombres);
                return i >= 0 ? decirCuantasHay(clienteId, lista.get(i), pregunta.paraCuantas(), lista)
                        : preguntarDeCual(clienteId, lista, pregunta.paraCuantas());
            }
            List<ArticuloParaPedido> enLaTienda = buscarPorNombreQueSeOfrece(pregunta.nombre());
            if (enLaTienda.size() == 1) {
                return decirCuantasHay(clienteId, enLaTienda.get(0), pregunta.paraCuantas(), lista);
            }
            // Dos o tres con ese nombre: de cuál. Más de tres es un tipo de artículo («¿cuántas bolsas tienes?»): sigue lo de siempre.
            return enLaTienda.isEmpty() || enLaTienda.size() > 3 ? Optional.empty() : preguntarDeCual(clienteId, enLaTienda, pregunta.paraCuantas());
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo contestar cuántas hay ({}); sigue lo de siempre", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /** R65: lo mismo con el «¿Es este?» de un artículo esperando. «¿Cuántas hay?» a secas es de ESE y lo contesta F20. */
    private Optional<RespuestaDePedido> existenciasConAlgoPorConfirmar(long clienteId, String texto, ConfirmacionPendiente porConfirmar) {
        List<ArticuloParaPedido> lista = porConfirmar.lista() == null ? List.of() : porConfirmar.lista();
        Integer lugar = LecturaConListaALaVista.yDeOtroLugar(texto);
        if (lugar != null && lugar >= 1 && lugar <= lista.size()) {
            return decirCuantasHay(clienteId, lista.get(lugar - 1), null, lista);
        }
        Integer elegido = lista.size() > 1 ? LecturaDeCompra.numeroEnLaLista(texto) : null;
        if (elegido != null && elegido >= 1 && elegido <= lista.size()) {
            // «mejor la 2», «no, la 3»: el número de la lista que estaba viendo; se le propone ese.
            reintentosDeConfirmacion.remove(clienteId);
            return Optional.of(conArticuloElegido(clienteId, lista.get(elegido - 1), null));
        }
        ArticuloParaPedido este = porConfirmar.articulo();
        Integer yParaCuantas = LecturaConListaALaVista.yParaCuantas(texto);
        if (yParaCuantas != null) {
            return decirCuantasHay(clienteId, este, yParaCuantas, lista);   // «¿y para 2?» después de «no me alcanza para 6»
        }
        var pregunta = LecturaConListaALaVista.preguntaExistencias(texto).orElse(null);
        if (pregunta == null) {
            return Optional.empty();
        }
        List<ArticuloParaPedido> deVarios = losDeColorVarios(texto, pregunta.nombre(), List.of(este));
        boolean deEste = pregunta.sinDecirCual()
                || (pregunta.lugar() == null && BusquedaDeArticulos.puntaje(pregunta.nombre(), este.nombre()) >= BusquedaDeArticulos.MINIMO
                        && (deVarios.isEmpty() || deVarios.get(0).id() == este.id()));
        if (deEste) {
            return pregunta.paraCuantas() == null && pregunta.sinDecirCual() ? Optional.empty()
                    : decirCuantasHay(clienteId, este, pregunta.paraCuantas(), lista);
        }
        return alPreguntarExistencias(clienteId, texto, lista.isEmpty() ? null : new EleccionPendiente(lista, null));
    }

    /**
     * R65: si hay de ESE artículo (leído ahora) y, si dijo para cuántas, si alcanza. Queda esperando su «sí» o su número. R74: preguntar no
     * enseña cuántas hay; solo si PIDE más de las que hay se le dice «solo tengo N» ({@link #siNoAlcanza}).
     */
    private Optional<RespuestaDePedido> decirCuantasHay(long clienteId, ArticuloParaPedido articulo, Integer paraCuantas, List<ArticuloParaPedido> lista) {
        ArticuloParaPedido a = leerArticulo(articulo.id()).orElse(articulo);
        borradores.descartar(clienteId);   // el «sí» que sigue es de este artículo, no de un resumen anterior
        soltarEsperaDeCantidad(clienteId);
        quitarPendiente.remove(clienteId);
        unoPorUno.remove(clienteId);
        reintentosDeEleccion.remove(clienteId);
        reintentosDeConfirmacion.remove(clienteId);
        log.info("WhatsApp cliente {}: guardian=CUANTAS_HAY preguntó cuántas hay del artículo {} (para {}); se le dice si hay y si alcanza", clienteId, a.id(), paraCuantas);
        if (!a.seOfrece() || (paraCuantas != null && paraCuantas > ValidadorDeSolicitud.MAX_CANTIDAD)) {
            return Optional.of(conArticuloElegido(clienteId, a, paraCuantas));   // explica por qué no se puede, como siempre
        }
        boolean alcanza = paraCuantas != null && paraCuantas <= a.stock();
        precioOPiezas.remove(clienteId);
        ofertaDeStock.remove(clienteId);
        confirmacionPendiente.put(clienteId, new ConfirmacionPendiente(a, alcanza ? paraCuantas : null, lista.size() > 1 ? new ArrayList<>(lista) : null));
        String nombre = limpiar(a.nombre(), MAX_NOMBRE);
        return Optional.of(new RespuestaDePedido(paraCuantas == null ? TextosDePedido.siHayYSiLoQuiere(nombre)
                : alcanza ? TextosDePedido.siAlcanza(nombre, paraCuantas) : TextosDePedido.noAlcanzaPara(nombre, paraCuantas), false));
    }

    private Optional<RespuestaDePedido> preguntarDeCual(long clienteId, List<ArticuloParaPedido> lista, Integer paraCuantas) {
        soltarEsperaDeCantidad(clienteId);
        confirmacionPendiente.remove(clienteId);
        eleccionPendiente.put(clienteId, new EleccionPendiente(new ArrayList<>(lista), paraCuantas, true));
        return Optional.of(new RespuestaDePedido(TextosDePedido.deCualQuiereSaberSiHay(renglonesDe(clienteId, lista)), false));
    }

    /** «NOMBRE — $precio — código: X» de cada opción, como en las listas del sistema. */
    private List<String> renglonesDe(long clienteId, List<ArticuloParaPedido> opciones) {
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        return opciones.stream().map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(pc, o) + codigoEnOpcion(o)).toList();
    }

    /**
     * Había una elección esperando y el cliente escribió el NOMBRE DE OTRO artículo («camioneta friccion» con la LANCHA CARROS esperando):
     * no se le repiten las opciones, se busca el artículo nuevo. Si lo que escribió no es un nombre claro («sí», «ese», «cualquiera») o es
     * de una de las opciones, devuelve vacío y sigue lo de siempre.
     */
    private Optional<RespuestaDePedido> otroArticuloPorNombre(long clienteId, String texto, EleccionPendiente pendiente) {
        try {
            if (LecturaDeCompra.pideOtroColor(texto)) {
                // «Pero en rojo» con una lista de otro color a la vista: no es el nombre de un artículo, es un color; lo comprueba la compuerta del color.
                Optional<RespuestaDePedido> porColor = alPreguntarElColor(clienteId, texto);
                if (porColor.isPresent()) {
                    return porColor;
                }
            }
            var leido = com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(texto);
            // R66: «quiero ver termos», «muéstrame los jeans», «mejor termos»: se busca «termos», no «ver termos».
            var quiereVer = LecturaConListaALaVista.loQueQuiereVer(leido.texto(), texto);
            var termino = new BusquedaDeArticulos.Termino(quiereVer.nombre(), leido.cantidad());
            if (termino.texto().length() < 3) {
                return Optional.empty();
            }
            var deVarios = deColorVarios(texto, termino.texto());
            List<ArticuloParaPedido> encontrados = deVarios.map(ConElColorVarios::articulos).orElseGet(() -> buscarPorNombreQueSeOfrece(termino.texto()));
            if (encontrados.isEmpty() && (LecturaDeCompra.preguntaSiHay(texto) || quiereVer.pideVer() || LecturaDeCompra.quiereComprar(texto)
                    || LecturaConListaALaVista.soloNombra(texto)) && pareceNombreDeArticulo(termino.texto(), pendiente)) {
                // R58: «quiero ver shorts» con otra lista a la vista: ningún NOMBRE lo dice, pero un artículo sí es short en su descripción o
                // presentación. Se enseña, igual que sin lista, en vez de decir que no hay.
                java.util.Set<Integer> yaLosVe = pendiente.opciones().stream().map(ArticuloParaPedido::id).collect(java.util.stream.Collectors.toSet());
                List<ArticuloParaPedido> porDescripcion = catalogo.buscarParaVer(null, termino.texto(), 0, TAMANO_DE_LISTA);
                if (!porDescripcion.isEmpty() && porDescripcion.stream().noneMatch(a -> yaLosVe.contains(a.id()))) {
                    recordarPiezasDichas(clienteId, texto, termino);
                    log.info("WhatsApp cliente {}: guardian=OTRO_POR_DESCRIPCION «{}» no está en ningún nombre y sí en la descripción de {} artículos",
                            clienteId, limpiar(termino.texto(), MAX_NOMBRE), porDescripcion.size());
                    return Optional.of(paginaParaVer(clienteId, null, termino.texto(), 0));
                }
            }
            if (encontrados.isEmpty()) {
                // O6a: nombró algo que no está (ni en las opciones ni en la tienda): se dice que no se encontró, sin inventar, y la elección
                // anterior sigue viva (se repiten sus opciones). Lo que no parece un nombre («cualquiera», «cuánto cuesta») sigue lo de siempre.
                if (!pareceNombreDeArticulo(termino.texto(), pendiente)) {
                    return Optional.empty();
                }
                log.info("WhatsApp cliente {}: guardian=OTRO_NO_ENCONTRADO «{}» no está en la tienda; la elección sigue", clienteId, termino.texto());
                eleccionPendiente.put(clienteId, pendiente);
                Optional<PreciosDeCampana> pc = preciosDe(clienteId);
                List<String> renglones = pendiente.opciones().stream()
                        .map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(pc, o) + codigoEnOpcion(o)).toList();
                // «¿Tienes gorras?» sí es buscar algo: se le dice que no hay (antes «No entendí bien»).
                if (LecturaDeCompra.esPreguntaOComentario(texto) && !LecturaDeCompra.preguntaSiHay(texto)) {
                    // F21: «con lo que te dije de mi hija, ¿qué me recomiendas?» no es el nombre de un artículo: no se busca como tal
                    return Optional.of(new RespuestaDePedido(TextosDePedido.noEntendiConListaALaVista(renglones), false));
                }
                return Optional.of(new RespuestaDePedido(
                        TextosDePedido.noEncontreOtroArticulo(limpiar(termino.texto(), MAX_NOMBRE), renglones), false));
            }
            if (encontrados.size() > 3) {
                // R55 (2026-12-25): «¿y tienes termos?» con la lista de bolsas a la vista: hay muchos y ninguno es de la lista, así que pregunta por
                // otra cosa. Antes se le repetían las bolsas; ahora se le enseñan los termos.
                java.util.Set<Integer> aLaVista = pendiente.opciones().stream().map(ArticuloParaPedido::id)
                        .collect(java.util.stream.Collectors.toSet());
                // R66: igual si lo pide («quiero ver termos», «muéstrame los jeans», «quiero un termo») o si solo escribe el nombre («termos»).
                boolean loPide = LecturaDeCompra.preguntaSiHay(texto) || quiereVer.pideVer()
                        || ((LecturaDeCompra.quiereComprar(texto) || LecturaConListaALaVista.soloNombra(texto))
                                && pareceNombreDeArticulo(termino.texto(), pendiente));
                if (loPide && encontrados.stream().noneMatch(a -> aLaVista.contains(a.id()))) {
                    recordarPiezasDichas(clienteId, texto, termino);   // «quiero un termo»: esa pieza vale para el que elija de la lista nueva
                    log.info("WhatsApp cliente {}: guardian=PREGUNTA_POR_OTRO_TIPO «{}» no es de la lista a la vista; se le enseña lo que pidió",
                            clienteId, limpiar(termino.texto(), MAX_NOMBRE));
                    return Optional.of(paginaParaVer(clienteId, null, termino.texto(), 0));
                }
                return Optional.empty();
            }
            java.util.Set<Long> deLaEleccion = new java.util.HashSet<>();
            pendiente.opciones().forEach(o -> deLaEleccion.add((long) o.id()));
            if (encontrados.stream().anyMatch(e -> deLaEleccion.contains((long) e.id()))) {
                return Optional.empty();   // se parece a una de las opciones: sigue la elección normal
            }
            log.info("WhatsApp cliente {}: «{}» no era de la elección pendiente; se buscó por nombre", clienteId, termino.texto());
            borradores.descartar(clienteId);
            reintentosDeEleccion.remove(clienteId);
            return resolverPorNombre(clienteId, termino, encontrados, deVarios.map(ConElColorVarios::mensaje).orElse(texto));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la búsqueda del artículo nuevo ({}); se repiten las opciones", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /** Palabras que, solas, no nombran un artículo: con la elección esperando se repiten las opciones en lugar de decir «no lo encontré». */
    private static final java.util.Set<String> NO_SON_NOMBRE = java.util.Set.of(
            "cualquiera", "cual", "cuales", "sea", "igual", "bonita", "bonito", "bonitas", "bonitos", "mejor", "primero", "primera", "segundo",
            "segunda", "tercero", "tercera", "ultimo", "ultima", "mas", "menos", "barata", "barato", "cara", "caro", "ninguno", "ninguna", "nada",
            "no", "sii", "simon", "claro", "va", "sale", "dale", "orale", "cuanto", "cuesta", "cuestan", "precio", "precios", "vale", "valen",
            "color", "colores", "talla", "tallas", "foto", "fotos", "imagen", "envio", "entrega", "donde", "cuando", "como", "porque", "bien",
            "muchas", "gracias", "grande", "chica", "chico", "mediana", "mediano", "nueva", "nuevo", "otra", "otro", "ver", "muestrame", "manda",
            "mandame", "dime", "opcion", "opciones", "numero", "ese", "esa", "esos", "esas", "aquel", "aquella", "quiero", "todo", "todos");

    /**
     * ¿Lo que escribió con la elección esperando parece el nombre de un artículo? Al menos una palabra de 4+ letras que no sea de relleno
     * («cualquiera», «cuánto cuesta», «la bonita») y que no esté en ninguna de las opciones mostradas («la lancha» sigue siendo elegir).
     */
    private static boolean pareceNombreDeArticulo(String termino, EleccionPendiente pendiente) {
        java.util.Set<String> deLasOpciones = new java.util.HashSet<>();
        for (ArticuloParaPedido o : pendiente.opciones()) {
            for (String w : TextosDePedido.clave(o.nombre()).split(" ")) {
                deLasOpciones.add(w);
            }
        }
        boolean alguna = false;
        for (String w : TextosDePedido.clave(termino).split(" ")) {
            if (w.length() < 4 || w.chars().allMatch(Character::isDigit) || NO_SON_NOMBRE.contains(w)) {
                continue;
            }
            if (deLasOpciones.contains(w) || deLasOpciones.contains(w + "s") || (w.endsWith("s") && deLasOpciones.contains(w.substring(0, w.length() - 1)))) {
                return false;   // nombró algo de las opciones: no es otro artículo
            }
            alguna = true;
        }
        return alguna;
    }

    private static final java.util.regex.Pattern CAMBIAR_PEDIDO = java.util.regex.Pattern.compile(
            "\\b(cambi\\w*|modific\\w*|corrig\\w*|agreg\\w*|quit\\w*)\\b.*\\b(mi pedido|el pedido|mi apartado|mi compra)\\b");

    @Override
    public Optional<RespuestaDePedido> alQuererCambiarUnPedidoConfirmado(long clienteId, String telefonoWhatsapp, String texto) {
        if (texto == null || !CAMBIAR_PEDIDO.matcher(TextosDePedido.clave(texto)).find()) {
            return Optional.empty();
        }
        try {
            // solo si NO está armando uno nuevo y ya tiene un pedido confirmado: ese ya no se cambia por aquí
            if (hayVentaEnProgreso(clienteId) || contarAbiertos(telefonoWhatsapp) == 0) {
                return Optional.empty();
            }
            return Optional.of(new RespuestaDePedido(TextosDePedido.pedidoYaConfirmado(), false));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private static final java.util.regex.Pattern QUITAR = java.util.regex.Pattern.compile(
            "\\b(quita|quitas|quitar|quitale|quitalo|quitala|quitalos|quitalas|quitales|quitame|elimina|eliminar|eliminalo|eliminala|eliminale"
                    + "|borra|borrar|borralo|borrala|borrale|saca|sacar)\\b");
    /** «No le quites nada», «no me borres 2»: con un «no» delante NO pide quitar (forma negativa, no la orden). */
    private static final java.util.regex.Pattern NO_QUITES = java.util.regex.Pattern.compile(
            "\\bno (?:(?:me|le|les|lo|la|los|las|nos) )*(?:quites|quiten|quitemos|elimines|eliminen|borres|borren|saques|saquen|restes|resten)\\b");

    @Override
    public Optional<RespuestaDePedido> alQuitarArticulo(long clienteId, String texto) {
        return alQuitarArticulo(clienteId, texto, null);
    }

    /**
     * Quitar del carrito desde cualquier paso, solo cuando se sabe qué (nunca se adivina ni se cambia el carrito sin decirlo):
     * <ul>
     *   <li>«quita la moto caja» (sin número): el artículo completo, si se reconoce UN solo artículo del carrito (como antes);</li>
     *   <li>O3 (caso 3): «quita 2», «quítale 2 a la moto caja», «sácame un par»: SOLO esas piezas y se dice cuántas quedan; si lleva varios
     *   artículos y no dijo de cuál, se pregunta «¿De cuál quieres quitar 2?»; si lo que se le estaba proponiendo («¿Es este? 7 × …») todavía no
     *   está en el carrito, se baja la propuesta;</li>
     *   <li>la respuesta a «¿De cuál quieres quitar 2?» (número, nombre o código; «no» lo deja como está);</li>
     *   <li>«sí» a «¿Quitamos 2 de NOMBRE?» (pregunta de la IA, {@code ultimoTextoDelBot}): se quitan esas piezas.</li>
     * </ul>
     * Vacío si no es nada de eso (sigue el flujo normal).
     */
    @Override
    public Optional<RespuestaDePedido> alQuitarArticulo(long clienteId, String texto, String ultimoTextoDelBot) {
        if (texto == null || texto.isBlank()) {
            return Optional.empty();
        }
        try {
            Optional<RespuestaDePedido> deCual = contestaDeCualQuitar(clienteId, texto);
            if (deCual.isPresent()) {
                return deCual;
            }
            Optional<RespuestaDePedido> conSuSi = siConfirmaQuitarPiezas(clienteId, texto, ultimoTextoDelBot);
            if (conSuSi.isPresent()) {
                return conSuSi;
            }
            String clave = TextosDePedido.clave(texto);
            if (NO_QUITES.matcher(clave).find()) {
                return Optional.empty();
            }
            Integer piezas = LecturaDeCompra.piezasAQuitar(texto);
            if (piezas != null) {
                return quitarPiezasDe(clienteId, texto, piezas);
            }
            if (!QUITAR.matcher(clave).find()) {
                return Optional.empty();
            }
            return quitarLineaNombrada(clienteId, texto);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló el quitar del carrito ({}); sigue el flujo normal", clienteId, e.toString());
            return Optional.empty();
        }
    }

    /** «Quita la bolsa roja» (o su código): el artículo completo, si se reconoce UN solo artículo del carrito; vacío si no está claro cuál. */
    private Optional<RespuestaDePedido> quitarLineaNombrada(long clienteId, String texto) {
        String claveTexto = " " + TextosDePedido.clave(texto) + " ";
        List<Integer> candidatos = new ArrayList<>();
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
            if (a.isPresent() && lineaNombradaEn(claveTexto, a.get())) {
                candidatos.add(l.articuloId());
            }
        }
        if (candidatos.size() == 1) {
            // Lo nombró completo (código o todas las palabras): NUNCA se quita sin confirmar (2026-12-10, pedido del dueño).
            Optional<ArticuloParaPedido> unico = leerArticulo(candidatos.get(0));
            if (unico.isPresent()) {
                return Optional.of(confirmarQuitarUnico(clienteId, unico.get()));
            }
            return Optional.of(quitarArticulo(clienteId, candidatos.get(0)));
        }
        return preguntarCualQuitar(clienteId, texto);
    }

    /**
     * Un solo artículo por quitar, sin piezas dichas: con 1 pieza se confirma («¿Quito esto?» + su carrito); con varias se pregunta cuántas
     * quiere quitar (puede decir 1, 2… o «todas»).
     */
    private RespuestaDePedido confirmarQuitarUnico(long clienteId, ArticuloParaPedido articulo) {
        int llevas = piezasEnElCarrito(clienteId, articulo.id());
        String resumen = resumenSinTotal(clienteId);
        if (llevas > 1) {
            quitarPendiente.put(clienteId, new QuitarPendiente(List.of(articulo.id()), 0, 0, true));
            return new RespuestaDePedido(TextosDePedido.cuantasQuitar(limpiar(articulo.nombre(), MAX_NOMBRE), llevas, resumen), false);
        }
        quitarPendiente.put(clienteId, new QuitarPendiente(List.of(articulo.id()), 0, 0));
        return new RespuestaDePedido(TextosDePedido.confirmarQuitarArticulo(renglonesParaQuitar(clienteId, List.of(articulo)).get(0), resumen), false);
    }

    /** Lo que lleva, en una línea y sin el total: «1 × BOLSA GUESS, 2 × CARTERA». */
    private String resumenSinTotal(long clienteId) {
        List<String> partes = new ArrayList<>();
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            leerArticulo(l.articuloId()).ifPresent(a -> partes.add(l.cantidad() + " × " + TextosDePedido.producto(limpiar(a.nombre(), MAX_NOMBRE))));
        }
        return String.join(", ", partes);
    }

    /**
     * F2 (2026-12-10): «me podrías quitar la bolsa», «quita esa», «quítame el rojo»: pidió quitar un artículo sin nombrarlo completo. Antes
     * el sistema «no adivinaba» y soltaba el mensaje a la IA, que a veces solo mostraba el artículo (y un «sí, quítame esa» se tomaba como el
     * «sí» al carrito y seguía con los datos). Ahora SIEMPRE se pregunta antes de quitar:
     * <ul>
     * <li>con un «¿Es este?» esperando y sin nombrar otro artículo del carrito: «quita esa» suelta esa propuesta;</li>
     * <li>un solo posible (el único del carrito, o el único que comparte una palabra con lo que dijo): «¿Quito X? sí o no»;</li>
     * <li>varios posibles: lista numerada. Nunca se adivina ni se quita sin su respuesta.</li>
     * </ul>
     * Vacío (sigue el flujo normal) si nombró algo que no está en su carrito o si el carrito está vacío y no hay propuesta.
     */
    private Optional<RespuestaDePedido> preguntarCualQuitar(long clienteId, String texto) {
        if ((" " + TextosDePedido.clave(texto) + " ").matches(".* (todo|todos|todas) .*")) {
            return Optional.empty();   // «quita todo» no es «quita uno»: lo atiende cancelar/vaciar o la IA
        }
        String loQueNombra = LecturaDeCompra.loQueNombraAlQuitar(texto);
        ConfirmacionPendiente propuesta = confirmacionPendiente.get(clienteId);
        if (propuesta != null && propuesta.articulo() != null) {
            boolean esEsta = loQueNombra.isBlank() || comparteUnaPalabra(loQueNombra, propuesta.articulo().nombre());
            boolean nombraOtroDelCarrito = false;
            if (!loQueNombra.isBlank()) {
                for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
                    Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
                    nombraOtroDelCarrito |= a.isPresent() && a.get().id() != propuesta.articulo().id() && comparteUnaPalabra(loQueNombra, a.get().nombre());
                }
            }
            if (esEsta && !nombraOtroDelCarrito) {
                return Optional.of(noAgregarEste(clienteId, limpiar(propuesta.articulo().nombre(), MAX_NOMBRE), "QUITAR_PROPUESTA"));
            }
        }
        List<ArticuloParaPedido> enCarrito = new ArrayList<>();
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            leerArticulo(l.articuloId()).ifPresent(enCarrito::add);
        }
        if (enCarrito.isEmpty()) {
            return Optional.empty();
        }
        List<ArticuloParaPedido> posibles = loQueNombra.isBlank()
                ? enCarrito
                : enCarrito.stream().filter(a -> comparteUnaPalabra(loQueNombra, a.nombre())).toList();
        if (posibles.isEmpty()) {
            // Nombró algo que no lleva: se le dice y se le muestra lo que sí lleva para que elija (antes lo contestaba la IA a ciegas).
            quitarPendiente.put(clienteId, new QuitarPendiente(enCarrito.stream().map(ArticuloParaPedido::id).toList(), 0, 0));
            return Optional.of(new RespuestaDePedido(TextosDePedido.noLlevaEso(limpiar(loQueNombra, MAX_NOMBRE),
                    renglonesParaQuitar(clienteId, enCarrito)), false));
        }
        if (posibles.size() == 1 && loQueNombra.isBlank() == false) {
            return Optional.of(confirmarQuitarUnico(clienteId, posibles.get(0)));
        }
        quitarPendiente.put(clienteId, new QuitarPendiente(posibles.stream().map(ArticuloParaPedido::id).toList(), 0, 0));
        log.info("WhatsApp cliente {}: guardian=DE_CUAL_QUITAR pidió quitar un artículo sin nombrarlo completo; {} posible(s), se le pregunta antes de quitar",
                clienteId, posibles.size());
        return Optional.of(new RespuestaDePedido(TextosDePedido.cualQuitar(renglonesParaQuitar(clienteId, posibles)), false));
    }

    /**
     * ¿Lo que escribió nombra este artículo? Por su código de barras, o porque trae TODAS las palabras de 3+ letras de su nombre.
     * {@code claveTexto}: el texto normalizado con un espacio al principio y al final.
     */
    private static boolean lineaNombradaEn(String claveTexto, ArticuloParaPedido a) {
        boolean porCodigo = a.codigoBarras() != null && !a.codigoBarras().isBlank()
                && claveTexto.contains(" " + TextosDePedido.clave(a.codigoBarras()) + " ");
        List<String> palabras = java.util.Arrays.stream(TextosDePedido.clave(a.nombre()).split(" ")).filter(w -> w.length() >= 3).toList();
        boolean porNombre = !palabras.isEmpty() && palabras.stream()
                .allMatch(w -> claveTexto.contains(" " + w + " ") || claveTexto.contains(" " + w.replaceAll("s$", "") + " "));
        return porCodigo || porNombre;
    }

    /** ¿Alguna palabra de lo que nombró («moto») está en el nombre del artículo (en singular sencillo)? */
    private static boolean comparteUnaPalabra(String loQueNombra, String nombreDelArticulo) {
        java.util.Set<String> delNombre = new java.util.HashSet<>();
        for (String w : TextosDePedido.clave(nombreDelArticulo).split(" ")) {
            if (w.length() >= 3) {
                delNombre.add(singular(w));
            }
        }
        for (String w : TextosDePedido.clave(loQueNombra).split(" ")) {
            if (w.length() >= 3 && delNombre.contains(singular(w))) {
                return true;
            }
        }
        return false;
    }

    private static String singular(String w) {
        return w.length() > 3 && w.endsWith("s") ? w.substring(0, w.length() - 1) : w;
    }

    /**
     * O3 (caso 3): «quita N». Primero lo que se le estaba proponiendo (si todavía no está en el carrito), después el artículo del carrito que
     * nombró (completo o una parte), después el único que lleva; con varios y sin decir de cuál, se pregunta (nunca se adivina).
     */
    private Optional<RespuestaDePedido> quitarPiezasDe(long clienteId, String texto, int piezas) {
        Optional<RespuestaDePedido> propuesta = bajarLaPropuesta(clienteId, texto, piezas);
        if (propuesta.isPresent()) {
            return propuesta;
        }
        String claveTexto = " " + TextosDePedido.clave(texto) + " ";
        List<ArticuloParaPedido> enCarrito = new ArrayList<>();
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            leerArticulo(l.articuloId()).ifPresent(enCarrito::add);
        }
        if (enCarrito.isEmpty()) {
            return Optional.of(conLoPendiente(clienteId, new RespuestaDePedido(TextosDePedido.nadaQueQuitar(), false)));
        }
        // Lo nombró completo (su código de barras o todas las palabras de su nombre).
        List<ArticuloParaPedido> candidatos = enCarrito.stream().filter(a -> lineaNombradaEn(claveTexto, a)).toList();
        // Nombró una parte («quita 2 de la moto»).
        String loQueNombra = LecturaDeCompra.loQueNombraAlQuitar(texto);
        if (candidatos.isEmpty() && !loQueNombra.isBlank()) {
            candidatos = enCarrito.stream().filter(a -> comparteUnaPalabra(loQueNombra, a.nombre())).toList();
        }
        // Lleva un solo artículo y no nombró nada: es ese («quita 2»).
        if (candidatos.isEmpty() && enCarrito.size() == 1 && !LecturaDeCompra.nombraAlgoAlQuitar(texto)) {
            candidatos = enCarrito;
        }
        if (candidatos.size() == 1) {
            // Se confirma antes de quitar (2026-12-10); si pide más de las que lleva, se le dice cuántas lleva.
            ArticuloParaPedido unico = candidatos.get(0);
            int llevas = piezasEnElCarrito(clienteId, unico.id());
            String nombreUnico = limpiar(unico.nombre(), MAX_NOMBRE);
            if (piezas > llevas) {
                quitarPendiente.put(clienteId, new QuitarPendiente(List.of(unico.id()), 0, 0, true));
                return Optional.of(new RespuestaDePedido(TextosDePedido.masDeLasQueLleva(piezas, nombreUnico, llevas, resumenSinTotal(clienteId)), false));
            }
            quitarPendiente.put(clienteId, new QuitarPendiente(List.of(unico.id()), piezas, 0));
            return Optional.of(new RespuestaDePedido(TextosDePedido.confirmarQuitarPiezas(piezas, nombreUnico, llevas, resumenSinTotal(clienteId)), false));
        }
        // Varios (o nombró algo que no se reconoce): se pregunta de cuál, con lo que lleva de cada uno.
        List<ArticuloParaPedido> opciones = candidatos.size() > 1 ? candidatos : enCarrito;
        quitarPendiente.put(clienteId, new QuitarPendiente(opciones.stream().map(ArticuloParaPedido::id).toList(), piezas, 0));
        log.info("WhatsApp cliente {}: guardian=DE_CUAL_QUITAR pidió quitar {} pieza(s) sin decir de cuál de {} artículos; se le pregunta",
                clienteId, piezas, opciones.size());
        return Optional.of(new RespuestaDePedido(TextosDePedido.deCualQuitar(piezas, renglonesParaQuitar(clienteId, opciones)), false));
    }

    /**
     * «Quita 2» con «¿Es este? 7 × …» esperando (todavía no está en el carrito) y sin nombrar otro artículo: se baja la propuesta a 5 y se
     * vuelve a confirmar (se dice «en lugar de 7 serían 5»); si no quedan piezas, ese artículo no se agrega. Vacío si no hay propuesta con
     * piezas o si nombró otra cosa.
     */
    private Optional<RespuestaDePedido> bajarLaPropuesta(long clienteId, String texto, int piezas) {
        ConfirmacionPendiente c = confirmacionPendiente.get(clienteId);
        if (c == null || c.articulo() == null || c.cantidad() == null) {
            return Optional.empty();
        }
        ArticuloParaPedido a = c.articulo();
        String loQueNombra = LecturaDeCompra.loQueNombraAlQuitar(texto);
        boolean esEste = lineaNombradaEn(" " + TextosDePedido.clave(texto) + " ", a)
                || (!loQueNombra.isBlank() && comparteUnaPalabra(loQueNombra, a.nombre()));
        if (!esEste && LecturaDeCompra.nombraAlgoAlQuitar(texto)) {
            return Optional.empty();
        }
        String nombre = limpiar(a.nombre(), MAX_NOMBRE);
        int antes = c.cantidad();
        int ahora = antes - piezas;
        if (ahora < 1) {
            return Optional.of(noAgregarEste(clienteId, nombre, "PROPUESTA_SIN_PIEZAS"));
        }
        log.info("WhatsApp cliente {}: guardian=PROPUESTA_AJUSTADA pidió quitar {} de la propuesta del artículo {} ({} → {}); se vuelve a confirmar",
                clienteId, piezas, a.id(), antes, ahora);
        RespuestaDePedido r = conArticuloElegido(clienteId, a, ahora);
        return Optional.of(new RespuestaDePedido(TextosDePedido.propuestaAjustada(antes, ahora) + "\n\n" + r.texto(), r.requiereAtencion(),
                r.borradorPendiente()));
    }

    /**
     * O3 (caso 3): la respuesta a «¿De cuál quieres quitar N?»: el número, el nombre o el código quitan esas piezas; «no» o «cancelar» lo dejan
     * como está; otro «quita…» se atiende como pedido nuevo. Si no se entiende se pregunta una vez más y luego no se quita nada (y se dice).
     * Vacío si no había esa pregunta o si habló de otra cosa (no se quita nada).
     */
    private Optional<RespuestaDePedido> contestaDeCualQuitar(long clienteId, String texto) {
        QuitarPendiente qp = quitarPendiente.get(clienteId);
        if (qp == null) {
            return Optional.empty();
        }
        java.util.Set<Integer> enCarrito = new java.util.HashSet<>();
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            enCarrito.add(l.articuloId());
        }
        List<ArticuloParaPedido> opciones = new ArrayList<>();
        for (Integer id : qp.articulos()) {
            if (id != null && enCarrito.contains(id)) {
                leerArticulo(id).ifPresent(opciones::add);
            }
        }
        if (opciones.isEmpty()) {
            quitarPendiente.remove(clienteId);
            return Optional.empty();
        }
        if (qp.pideCantidad() && opciones.size() == 1) {
            // «¿Cuántas quieres quitar?»: su número es la respuesta (y la confirmación); «sí» o «todas» = todas las que lleva.
            ArticuloParaPedido unico = opciones.get(0);
            int llevas = piezasEnElCarrito(clienteId, unico.id());
            Integer cuantas = LecturaDeCompra.cantidadSola(texto);
            boolean todas = LecturaDeCompra.esConfirmacion(texto) || LecturaDeCompra.pideTodas(texto);
            if (cuantas == null && !todas && !LecturaDeCompra.noLoQuiere(texto) && !LecturaDeCompra.esNegacion(texto)) {
                return Optional.of(new RespuestaDePedido(TextosDePedido.cuantasQuitar(limpiar(unico.nombre(), MAX_NOMBRE), llevas, resumenSinTotal(clienteId)), false));
            }
            if (cuantas != null && cuantas > llevas) {
                return Optional.of(new RespuestaDePedido(TextosDePedido.masDeLasQueLleva(cuantas, limpiar(unico.nombre(), MAX_NOMBRE), llevas, resumenSinTotal(clienteId)), false));
            }
            if (cuantas != null || todas) {
                quitarPendiente.remove(clienteId);
                int aQuitar = todas && cuantas == null ? llevas : cuantas;
                return Optional.of(conLoPendiente(clienteId, aQuitar >= llevas ? quitarArticulo(clienteId, unico.id()) : quitarPiezas(clienteId, unico.id(), aQuitar)));
            }
        }
        int i = LecturaDeCompra.eleccion(texto, opciones.stream().map(ArticuloParaPedido::nombre).toList());
        String claveTexto = " " + TextosDePedido.clave(texto) + " ";
        for (int k = 0; i < 0 && k < opciones.size(); k++) {
            ArticuloParaPedido o = opciones.get(k);
            if (o.codigoBarras() != null && !o.codigoBarras().isBlank() && claveTexto.contains(" " + TextosDePedido.clave(o.codigoBarras()) + " ")) {
                i = k;
            }
        }
        // F2: con «¿Quito X?» esperando, «sí, quítamelo» / «sí, quítame esa» ES el sí (aquí sí aplica: la pregunta era justo esa).
        if (i < 0 && opciones.size() == 1 && (LecturaDeCompra.esConfirmacion(texto) || LecturaDeCompra.empiezaAfirmando(texto))) {
            i = 0;
        }
        if (i >= 0) {
            quitarPendiente.remove(clienteId);
            log.info("WhatsApp cliente {}: guardian=DE_CUAL_QUITAR eligió el artículo {} para quitar {}", clienteId, opciones.get(i).id(),
                    qp.piezas() > 0 ? qp.piezas() + " pieza(s)" : "el artículo completo");
            return Optional.of(conLoPendiente(clienteId, qp.piezas() > 0
                    ? quitarPiezas(clienteId, opciones.get(i).id(), qp.piezas())
                    : quitarArticulo(clienteId, opciones.get(i).id())));
        }
        if (LecturaDeCompra.noLoQuiere(texto) || LecturaDeCompra.esNegacion(texto)) {
            quitarPendiente.remove(clienteId);
            return Optional.of(conLoPendiente(clienteId, new RespuestaDePedido(TextosDePedido.noQuiteNada(resumenConTotal(clienteId)), false)));
        }
        String clave = TextosDePedido.clave(texto);
        if (LecturaDeCompra.piezasAQuitar(texto) != null || QUITAR.matcher(clave).find()) {
            quitarPendiente.remove(clienteId);   // otro «quita…»: se atiende como pedido nuevo
            return Optional.empty();
        }
        boolean corto = !clave.isBlank() && clave.split(" ").length <= 8 && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()
                && !LecturaDeCompra.esFinDeCompra(texto) && !LecturaDeCompra.pideVerCampanaOCarrito(texto) && !esPreguntaLibre(texto)
                && !LecturaDeCompra.pidePersona(texto);
        if (corto && qp.intentos() < 1) {
            quitarPendiente.put(clienteId, new QuitarPendiente(qp.articulos(), qp.piezas(), qp.intentos() + 1));
            return Optional.of(new RespuestaDePedido(TextosDePedido.deCualQuitar(qp.piezas(), renglonesParaQuitar(clienteId, opciones)), false));
        }
        quitarPendiente.remove(clienteId);
        if (corto) {
            log.info("WhatsApp cliente {}: guardian=DE_CUAL_QUITAR no se entendió de cuál quitar (2 veces); no se quita nada", clienteId);
            return Optional.of(conLoPendiente(clienteId, new RespuestaDePedido(TextosDePedido.noQuiteNadaPorNoEntender(resumenConTotal(clienteId)), false)));
        }
        return Optional.empty();   // habló de otra cosa: no se quita nada y sigue la conversación
    }

    /**
     * O3 (caso 3): «sí» a la pregunta de la IA «¿Quitamos 2 de NOMBRE?» (su último mensaje): se quitan esas piezas del artículo que nombra la
     * pregunta (o del único que lleva). Vacío si no fue esa la pregunta o si no se sabe de cuál.
     */
    private Optional<RespuestaDePedido> siConfirmaQuitarPiezas(long clienteId, String texto, String ultimoTextoDelBot) {
        if (ultimoTextoDelBot == null || !LecturaDeCompra.esConfirmacion(texto)) {
            return Optional.empty();
        }
        Integer piezas = LecturaDeCompra.piezasEnPreguntaDeQuitar(ultimoTextoDelBot);
        if (piezas == null) {
            return Optional.empty();
        }
        String pregunta = " " + LecturaDeCompra.ultimaPreguntaDelBot(ultimoTextoDelBot) + " ";
        List<LineaEnCurso> lineas = ventasEnCurso.lineas(clienteId);
        List<Integer> nombrados = new ArrayList<>();
        for (LineaEnCurso l : lineas) {
            Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
            if (a.isPresent() && lineaNombradaEn(pregunta, a.get())) {
                nombrados.add(l.articuloId());
            }
        }
        Integer cual = nombrados.size() == 1 ? nombrados.get(0) : nombrados.isEmpty() && lineas.size() == 1 ? Integer.valueOf(lineas.get(0).articuloId()) : null;
        if (cual == null) {
            return Optional.empty();
        }
        log.info("WhatsApp cliente {}: guardian=QUITAR_PIEZAS contestó «sí» a «¿Quitamos {}…?»; se quitan del artículo {}", clienteId, piezas, cual);
        return Optional.of(conLoPendiente(clienteId, quitarPiezas(clienteId, cual, piezas)));
    }

    /** «*NOMBRE* — código de barras: C — llevas N» de cada opción, con lo que lleva HOY en el carrito. */
    private List<String> renglonesParaQuitar(long clienteId, List<ArticuloParaPedido> opciones) {
        List<String> renglones = new ArrayList<>();
        for (ArticuloParaPedido o : opciones) {
            renglones.add("*" + TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + "*"
                    + (o.codigoBarras() == null || o.codigoBarras().isBlank() ? "" : " — código de barras: " + o.codigoBarras())
                    + " — llevas " + piezasEnElCarrito(clienteId, o.id()));
        }
        return renglones;
    }

    /**
     * O3 (caso 3): quita SOLO {@code piezas} de ese artículo y dice cuántas lleva ahora; si son todas o más de las que lleva, lo quita completo
     * y lo dice. El carrito cambió: deja de estar «mostrado» y el resumen anterior ya no vale (igual que {@link #quitarArticulo}).
     */
    @Override
    public RespuestaDePedido quitarPiezas(long clienteId, int articuloId, int piezas) {
        quitarPendiente.remove(clienteId);
        if (piezas < 1) {
            return new RespuestaDePedido(TextosDePedido.noQuiteNada(resumenConTotal(clienteId)), false);
        }
        Optional<LineaEnCurso> linea = ventasEnCurso.lineas(clienteId).stream().filter(l -> l.articuloId() == articuloId).findFirst();
        Optional<ArticuloParaPedido> a = leerArticulo(articuloId);
        if (linea.isEmpty() || a.isEmpty()) {
            return new RespuestaDePedido(TextosDePedido.noEstabaEnElPedido(resumenDeLaVentaEnCurso(clienteId)), false);
        }
        int llevaba = linea.get().cantidad();
        boolean completo = piezas >= llevaba;
        if (completo) {
            ventasEnCurso.quitarLinea(clienteId, articuloId);
        } else {
            ventasEnCurso.guardarLinea(clienteId, articuloId, llevaba - piezas, reloj.instant());
        }
        soltarCarritoMostrado(clienteId);
        pausarDatos(clienteId);
        borradores.descartar(clienteId);   // el resumen que hubiera quedado ya no vale
        log.info("WhatsApp cliente {}: guardian=QUITAR_PIEZAS artículo {}: pidió quitar {} de {} ({})", clienteId, articuloId, piezas, llevaba,
                completo ? "se quitó completo" : "quedan " + (llevaba - piezas));
        String nombre = limpiar(a.get().nombre(), MAX_NOMBRE);
        String resumen = resumenConTotal(clienteId);
        return new RespuestaDePedido(completo ? TextosDePedido.quitadoCompleto(nombre, llevaba, resumen)
                : TextosDePedido.piezasQuitadas(nombre, piezas, llevaba - piezas, resumen), false);
    }

    @Override
    public RespuestaDePedido quitarArticulo(long clienteId, int articuloId) {
        boolean estaba = ventasEnCurso.lineas(clienteId).stream().anyMatch(l -> l.articuloId() == articuloId);
        Optional<ArticuloParaPedido> a = leerArticulo(articuloId);
        if (!estaba || a.isEmpty()) {
            return new RespuestaDePedido(TextosDePedido.noEstabaEnElPedido(resumenDeLaVentaEnCurso(clienteId)), false);
        }
        ventasEnCurso.quitarLinea(clienteId, articuloId);
        soltarCarritoMostrado(clienteId);
        pausarDatos(clienteId);
        borradores.descartar(clienteId);   // el resumen que hubiera quedado ya no vale
        log.info("WhatsApp cliente {}: artículo {} quitado de su venta en curso", clienteId, articuloId);
        return new RespuestaDePedido(TextosDePedido.articuloQuitado(TextosDePedido.producto(limpiar(a.get().nombre(), MAX_NOMBRE)), a.get().codigoBarras(),
                resumenConTotal(clienteId)), false);
    }

    @Override
    public RespuestaDePedido resumenDelCarrito(long clienteId) {
        return resumenDelCarritoCon(clienteId, depurarCarrito(clienteId).orElse(null));
    }

    /**
     * Revisa el carrito contra la base AHORA: lo que ya no se ofrece o no tiene stock se quita; si quedan menos piezas que las
     * pedidas se ajusta a las que hay. Devuelve el aviso para el cliente (vacío si todo sigue bien). Cuando cambia algo, el carrito
     * deja de estar «mostrado» y se descarta el resumen pendiente: el cliente debe verlo y aceptarlo de nuevo.
     */
    private Optional<String> depurarCarrito(long clienteId) {
        List<LineaEnCurso> lineas;
        try {
            lineas = ventasEnCurso.lineas(clienteId);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo revisar el stock de su carrito ({})", clienteId, e.toString());
            return Optional.empty();
        }
        List<String> quitados = new ArrayList<>();
        List<String> ajustados = new ArrayList<>();
        for (LineaEnCurso l : lineas) {
            Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
            if (a.isEmpty() || !a.get().seOfrece() || a.get().stock() <= 0) {
                ventasEnCurso.quitarLinea(clienteId, l.articuloId());
                quitados.add(a.map(x -> TextosDePedido.producto(limpiar(x.nombre(), MAX_NOMBRE))).orElse("un artículo que ya no existe"));
            } else if (a.get().stock() < l.cantidad()) {
                ventasEnCurso.guardarLinea(clienteId, l.articuloId(), a.get().stock(), reloj.instant());
                ajustados.add(TextosDePedido.producto(limpiar(a.get().nombre(), MAX_NOMBRE)) + "|" + a.get().stock());
            }
        }
        if (quitados.isEmpty() && ajustados.isEmpty()) {
            return Optional.empty();
        }
        soltarCarritoMostrado(clienteId);
        borradores.descartar(clienteId);
        log.info("WhatsApp cliente {}: carrito depurado por stock (quitados={}, ajustados={})", clienteId, quitados.size(), ajustados.size());
        return Optional.of(TextosDePedido.carritoSinStock(quitados, ajustados));
    }

    /** El carrito de siempre con el aviso de stock (si hay) arriba. */
    private RespuestaDePedido resumenDelCarritoCon(long clienteId, String aviso) {
        RespuestaDePedido r = resumenDelCarritoSinRevisar(clienteId);
        if (aviso == null || aviso.isBlank()) {
            return r;
        }
        return new RespuestaDePedido(aviso + "\n\n" + r.texto(), r.requiereAtencion(), r.borradorPendiente());
    }

    private RespuestaDePedido resumenDelCarritoSinRevisar(long clienteId) {
        // Aceptar el carrito es el momento en que se calcula la meta (cuenta lo ya pagado + este carrito); antes todo era precio de venta.
        preciosCalculados.remove(clienteId);
        boolean conLineas = !ventasEnCurso.lineas(clienteId).isEmpty();
        if (conLineas) {
            carritoMostrado.put(clienteId, Boolean.TRUE);
        }
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        java.util.List<String> renglones = new java.util.ArrayList<>();
        double total = 0;
        boolean conGrupo = false;
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
            if (a.isEmpty()) {
                continue;
            }
            ArticuloParaPedido x = a.get();
            double cobra = precioQueSeCobra(pc, x);
            conGrupo |= LineaDePedido.GRUPO.equals(origenDeRebaja(pc, x, false)) && cobra < x.precioBase() - 0.005;
            total += cobra * l.cantidad();
            renglones.add(cobra < x.precioBase() - 0.005
                    ? TextosDePedido.renglonDeArticulo(l.cantidad(), TextosDePedido.producto(limpiar(x.nombre(), MAX_NOMBRE)), x.precioBase(), cobra, x.codigoBarras())
                    : TextosDePedido.renglonDeArticulo(l.cantidad(), TextosDePedido.producto(limpiar(x.nombre(), MAX_NOMBRE)), x.precioACobrar(), x.codigoBarras()));
        }
        if (renglones.isEmpty()) {
            soltarCarritoMostrado(clienteId);
        } else {
            carritoMostrado.put(clienteId, Boolean.TRUE);
        }
        return new RespuestaDePedido(TextosDePedido.carrito(renglones, total, conGrupo ? TextosDePedido.AVISO_PRECIO_POR_CANTIDAD : null), false);
    }

    /** Lo que lleva con su total: «2 × Bolsa ($250), 1 × Cartera ($120) — total $620.00». Así el cliente ve la cuenta en cada paso. */
    private String resumenConTotal(long clienteId) {
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        double total = 0;
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
            if (a.isPresent()) {
                total += precioQueSeCobra(pc, a.get()) * l.cantidad();
            }
        }
        String r = resumenDeLaVentaEnCurso(clienteId);
        return r.isEmpty() ? r : r + " — *total " + TextosDePedido.dinero(total) + "*";
    }

    /** «2 × Bolsa roja ($250), 1 × Cartera ($120)»: con los precios de HOY de la base. */
    private String resumenDeLaVentaEnCurso(long clienteId) {
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        StringBuilder sb = new StringBuilder();
        for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
            Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
            if (a.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(l.cantidad()).append(" × ").append(TextosDePedido.producto(limpiar(a.get().nombre(), MAX_NOMBRE)))
                    .append(" (").append(precioTexto(pc, a.get()))
                    .append(a.get().codigoBarras() == null || a.get().codigoBarras().isBlank() ? "" : ", cód. barras: " + a.get().codigoBarras())
                    .append(")");
        }
        return sb.toString();
    }

    @Override
    public Optional<RespuestaDePedido> alResponder(long clienteId, String telefonoWhatsapp, String nombrePerfil,
                                                   String mensajeDelCliente, Instant enviadoEn) {
        Optional<BorradorDePedido> pendiente = borradores.porCliente(clienteId);
        if (pendiente.isEmpty()) {
            return Optional.empty();
        }
        BorradorDePedido borrador = pendiente.get();
        // Un resumen viejo NUNCA se confirma con un «sí» que contesta otra pregunta: si el cliente está eligiendo o confirmando un artículo
        // («¿Es este?», «¿cuántas piezas?») o lo que lleva ya no es lo del resumen, ese resumen quedó atrás: se descarta y sigue el flujo normal.
        if (confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                || articuloEsperandoCantidad.containsKey(clienteId) || elCarritoYaNoEsElDelResumen(clienteId, borrador)) {
            log.info("WhatsApp cliente {}: había un resumen viejo y el cliente está en otra cosa; se descarta, no se confirma", clienteId);
            borradores.descartar(clienteId);
            return Optional.empty();
        }
        Confirmacion.Resultado dijo = Confirmacion.evaluar(mensajeDelCliente);
        // O4b: «órale», «va», «dale», «ok», «sale», «simón», «ajá» al RESUMEN no son un «sí» claro: no crean el pedido, se repite la pregunta.
        // Solo aquí (el resumen); en los demás pasos esas palabras siguen contando como antes.
        boolean interjeccion = esInterjeccionAmbigua(mensajeDelCliente);
        if (interjeccion) {
            dijo = Confirmacion.Resultado.AMBIGUA;
        }
        Instant cuando = enviadoEn != null ? enviadoEn : reloj.instant();
        Instant desde = borrador.resumenEnviadoEn() != null ? borrador.resumenEnviadoEn() : borrador.creadoEn();
        // C1: lo que el cliente escribió antes de poder leer el resumen (o a la vez) no es una respuesta a él. Un «sí» así
        // no cuenta; el resumen sigue esperando y se le pide que responda SÍ. Ejemplo: contestó «sí» a «¿este es tu correo?» y mandó «ok» enseguida.
        if (desde == null || cuando.isBefore(desde.plus(MARGEN_DEL_SI))) {
            log.info("WhatsApp cliente {}: mensaje escrito antes de poder leer el resumen, no cuenta", clienteId);
            // N1: un «sí» nunca se pierde en silencio: se le pide que lo repita (el resumen sigue vivo, no se descarta).
            return dijo == Confirmacion.Resultado.OTRA ? Optional.empty()
                    : Optional.of(new RespuestaDePedido(TextosDePedido.soloSi(), false));
        }
        if (!borrador.vigente(reloj.instant(), vigenciaDelResumen)) {
            borradores.descartar(clienteId);
            log.info("WhatsApp cliente {}: el resumen del pedido ya caducó", clienteId);
            return dijo == Confirmacion.Resultado.OTRA ? Optional.empty() : Optional.of(resumenVencido());
        }
        if (dijo == Confirmacion.Resultado.AMBIGUA) {
            // «ok?», «¿ya está listo?»: parece un sí pero es una pregunta. No se crea nada ni se descarta el resumen.
            return Optional.of(new RespuestaDePedido(interjeccion ? TextosDePedido.confirmaConSiClaro() : TextosDePedido.soloSi(), false));
        }
        if (dijo != Confirmacion.Resultado.SI) {
            // H9: lo que no es un «sí» ya NO borra el resumen (antes el cliente decía «cambia la forma de pago» y después el «sí» daba
            // «tu resumen ya venció»). Un «no» pregunta qué quiere cambiar; un cambio de dato lo atiende el sistema y arma un resumen nuevo.
            if (PreguntasDeDatos.esNegativa(mensajeDelCliente)) {
                return Optional.of(new RespuestaDePedido(TextosDePedido.queQuiereCambiar(), false));
            }
            return Optional.empty();
        }
        // Un «sí» usa el resumen UNA sola vez: se descarta aquí. Así un reintento o un mensaje repetido nunca puede crear dos pedidos.
        borradores.descartar(clienteId);
        return Optional.of(crear(clienteId, borrador));
    }

    /** O4b: interjecciones que al resumen NO cuentan como «sí» (solas o con relleno: «va que va», «sale pues», «ok gracias»). */
    private static final java.util.Set<String> INTERJECCIONES = java.util.Set.of(
            "orale", "ora", "va", "vaa", "dale", "ok", "okay", "oki", "okey", "sale", "simon", "aja", "ajam", "uhum", "vale");
    private static final java.util.Set<String> RELLENO_DE_INTERJECCION = java.util.Set.of("pues", "que", "gracias", "bueno", "entonces");

    /**
     * O4b: true si TODO lo que escribió son interjecciones ambiguas (y relleno): «órale», «va», «Dale!», «ok gracias», «sale pues».
     * Basta una palabra de confirmación clara («sí», «confirmo», «correcto», «así es», «está bien»…) para que ya no lo sea: «ok, sí» confirma.
     */
    static boolean esInterjeccionAmbigua(String texto) {
        String n = TextosDePedido.clave(texto);
        if (n.isEmpty()) {
            return false;
        }
        boolean alguna = false;
        for (String p : n.split(" ")) {
            if (INTERJECCIONES.contains(p)) {
                alguna = true;
            } else if (!RELLENO_DE_INTERJECCION.contains(p)) {
                return false;
            }
        }
        return alguna;
    }

    /** El carrito guardado tiene artículos y no son los mismos (ni las mismas piezas) que los del resumen: el resumen ya no vale. */
    private boolean elCarritoYaNoEsElDelResumen(long clienteId, BorradorDePedido borrador) {
        try {
            java.util.Map<Integer, Integer> carrito = new java.util.HashMap<>();
            ventasEnCurso.lineas(clienteId).forEach(l -> carrito.merge(l.articuloId(), l.cantidad(), Integer::sum));
            if (carrito.isEmpty()) {
                return false;
            }
            java.util.Map<Integer, Integer> resumen = new java.util.HashMap<>();
            borrador.lineas().forEach(l -> resumen.merge(l.articuloId(), l.cantidad(), Integer::sum));
            return !carrito.equals(resumen);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean mismosArticulos(List<LineaSolicitada> a, List<LineaSolicitada> b) {
        java.util.Map<Integer, Integer> x = new java.util.HashMap<>();
        java.util.Map<Integer, Integer> y = new java.util.HashMap<>();
        a.forEach(l -> x.merge(l.articuloId(), l.cantidad(), Integer::sum));
        b.forEach(l -> y.merge(l.articuloId(), l.cantidad(), Integer::sum));
        return x.equals(y);
    }

    @Override
    public RespuestaDePedido proponer(long clienteId, String telefonoWhatsapp, SolicitudDePedido pedida) {
        // Stock: antes de pedir o proponer nada, el carrito se revisa contra la base; si algo se agotó se quita y se avisa.
        Optional<String> sinStock = depurarCarrito(clienteId);
        if (sinStock.isPresent()) {
            return resumenDelCarritoCon(clienteId, sinStock.get());
        }
        SolicitudDePedido s = completarConDatosPrevios(pedida, telefonoWhatsapp);
        // Los artículos del pedido salen SIEMPRE de la venta en curso (lo que el cliente confirmó con «sí»), nunca de lo que escribió la IA:
        // la IA veía en el historial pedidos ya hechos y los volvía a proponer.
        try {
            List<LineaSolicitada> deLaVenta = ventasEnCurso.lineas(clienteId).stream()
                    .map(l -> new LineaSolicitada(l.articuloId(), l.cantidad())).toList();
            if (!s.articulos().isEmpty() && !mismosArticulos(s.articulos(), deLaVenta)) {
                log.warn("WhatsApp cliente {}: guardian=PEDIDO_IA_IGNORADO la IA propuso artículos distintos a los de su venta en curso", clienteId);
            }
            s = s.conArticulos(deLaVenta);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo leer su venta en curso ({})", clienteId, e.toString());
        }
        // R35: la identidad la pregunta el SISTEMA y la pone él; lo que la IA haya escrito en esos campos no cuenta.
        IdentidadDelPedido identidad = identidadVigente(clienteId);
        if (identidad == null || !identidad.completa()) {
            List<LineaEnCurso> enCurso;
            try {
                enCurso = ventasEnCurso.lineas(clienteId);
            } catch (RuntimeException e) {
                enCurso = List.of();
            }
            if (enCurso.isEmpty()) {
                return new RespuestaDePedido(TextosDePedido.primeroElArticulo(), false);   // R34: sin artículos guardados no hay datos
            }
            if (!carritoMostrado.containsKey(clienteId)) {
                return resumenDelCarrito(clienteId);   // R34: primero ve su carrito y dice que sí
            }
            if (identidad == null) {
                // Ronda QA 2026-12-09, fallo 3: la IA tomó un texto cualquiera («Abel Prueba») como el cierre de la compra y el sistema empezaba
                // la identidad sin que el cliente hubiera dicho «sí» a «¿Estás seguro de que es todo?». La identidad solo arranca con ese «sí».
                log.info("WhatsApp cliente {}: la IA armó el pedido sin que el cliente aceptara su carrito; se repite el resumen del carrito", clienteId);
                return resumenDelCarrito(clienteId);
            }
            log.info("WhatsApp cliente {}: la IA armó el pedido sin la identidad completa; la pregunta el sistema", clienteId);
            RespuestaDePedido r = aplicarIdentidad(clienteId, telefonoWhatsapp, PreguntasDeIdentidad.empezar(identidad, reloj.instant()));
            return r != null ? r : new RespuestaDePedido(TextosDePedido.primeroElArticulo(), false);
        }
        s = s.conIdentidad(identidad);
        Boolean eligio = irPagandoElegido.get(clienteId);
        if (eligio != null) {
            s = s.conIrPagando(eligio);   // lo que dijo el cliente manda sobre lo que la IA haya (o no) escrito en la marca
        }
        List<Falta> faltas = ValidadorDeSolicitud.faltas(s, telefonoWhatsapp);
        if (!faltas.isEmpty()) {
            if (faltas.contains(Falta.TELEFONO)) {
                Integer previos = intentosDeTelefono.get(clienteId);
                int intentos = (previos == null ? 0 : previos) + 1;
                intentosDeTelefono.put(clienteId, intentos);
                if (intentos >= 2) {
                    intentosDeTelefono.remove(clienteId);
                    return new RespuestaDePedido(TextosDePedido.sinTelefonoPasaAPersona(), true);
                }
            }
            return new RespuestaDePedido(TextosDePedido.faltan(faltas, s), false);
        }
        intentosDeTelefono.remove(clienteId);

        // I6: tope de Apartados abiertos por número (0 = sin tope).
        if (maxApartadosAbiertos > 0) {
            int abiertos = contarAbiertos(telefonoWhatsapp);
            if (abiertos >= maxApartadosAbiertos) {
                return topeAlcanzado(telefonoWhatsapp, abiertos, s.nombre());
            }
        }

        // Lugar: solo uno del catálogo de zonas (o recoger en el local).
        List<LugarDeEntrega> catalogoDeLugares = leerLugares();
        boolean recoger = s.recogerEnLocal();
        LugarDeEntrega lugar = null;
        if (recoger) {
            lugar = catalogoDeLugares.stream().filter(LugarDeEntrega::recogerEnLocal).findFirst().orElse(null);
        } else {
            lugar = buscarLugar(catalogoDeLugares, s.lugar());
            if (lugar == null) {
                List<String> zonas = catalogoDeLugares.stream().filter(l -> !l.recogerEnLocal())
                        .map(LugarDeEntrega::nombre).sorted(String.CASE_INSENSITIVE_ORDER).toList();
                boolean hayLocal = catalogoDeLugares.stream().anyMatch(LugarDeEntrega::recogerEnLocal);
                return new RespuestaDePedido(TextosDePedido.lugarNoValido(limpiar(s.lugar(), MAX_NOMBRE), zonas, hayLocal), false);
            }
            if (lugar.recogerEnLocal()) {
                recoger = true;   // dijo el nombre del local como si fuera un lugar de entrega
            }
        }

        // Artículos: el sistema decide si existen, si hay y a cuánto salen. El modelo solo dijo cuál.
        Map<Integer, Integer> pedidas = new LinkedHashMap<>();
        for (LineaSolicitada l : s.articulos()) {
            pedidas.merge(l.articuloId(), l.cantidad(), Integer::sum);
        }
        ArrayList<LineaDePedido> lineas = new ArrayList<>();
        Optional<PreciosDeCampana> preciosPc = preciosDe(clienteId);
        for (Map.Entry<Integer, Integer> e : pedidas.entrySet()) {
            Optional<ArticuloParaPedido> articulo = leerArticulo(e.getKey());
            if (articulo.isEmpty() || articulo.get().esCatalogoInterno() || articulo.get().precioACobrar() <= 0) {
                return new RespuestaDePedido(TextosDePedido.articuloNoEncontrado(), false);
            }
            ArticuloParaPedido a = articulo.get();
            if (!a.habilitado() || !a.tieneImagen() || a.stock() < e.getValue()) {
                return new RespuestaDePedido(TextosDePedido.noDisponible(a.nombre(),
                        a.habilitado() && a.tieneImagen() && a.stock() > 0), false);
            }
            lineas.add(new LineaDePedido(a.id(), a.nombre(), e.getValue(), a.precioACobrar(), campanaParaMostrar(preciosPc, a, s.irPagando()), a.codigoBarras(),
                    a.conDescuento() ? a.precioNormal() : null, origenDeRebaja(preciosPc, a, s.irPagando())));
        }

        BorradorDePedido borrador = new BorradorDePedido(lineas,
                limpiar(s.nombre(), MAX_NOMBRE), ValidadorDeSolicitud.telefonoElegido(s, telefonoWhatsapp),
                limpiar(s.correo(), MAX_CORREO).toLowerCase(), limpiar(s.recibe(), MAX_NOMBRE),
                recoger ? null : limpiar(s.direccion(), MAX_DIRECCION), lugar, recoger,
                limpiar(s.observaciones(), MAX_NOTA), s.irPagando(), digitos(telefonoWhatsapp),
                Telefonos.ligaDeWhatsapp(telefonoWhatsapp), reloj.instant(), null, s.aceptaPrivacidad(),
                limpiar(s.segundoNombre(), MAX_NOMBRE), limpiar(s.apellidoPaterno(), MAX_NOMBRE), limpiar(s.apellidoMaterno(), MAX_NOMBRE),
                preciosPc.map(p -> new AvanceEnCampana(p.acumulado(), p.meta(), p.cumplio())).orElse(null));
        // C1: el borrador NO se guarda aquí. Quien envía el resumen lo guarda solo si de verdad salió (resumenEnviado).
        return new RespuestaDePedido(TextosDePedido.resumen(borrador), false, borrador);
    }

    @Override
    public void resumenEnviado(long clienteId, BorradorDePedido borrador, Instant enviadoEn) {
        borradores.guardar(clienteId, borrador.conResumenEnviado(enviadoEn != null ? enviadoEn : reloj.instant()));
    }

    @Override
    public void descartar(long clienteId) {
        borradores.descartar(clienteId);
        // R35: una persona tomó la conversación o el bot se pausó: la identidad queda en pausa (no se pierde lo que dio).
        IdentidadDelPedido enCurso = identidades.get(clienteId);
        if (enCurso != null) {
            identidades.put(clienteId, enCurso.enPausa(reloj.instant()));
        }
        DatosDelPedido datosEnCurso = datos.get(clienteId);
        if (datosEnCurso != null) {
            datos.put(clienteId, datosEnCurso.enPausa(reloj.instant()));
        }
    }

    @Override
    public RespuestaDePedido resumenVencido() {
        return new RespuestaDePedido(TextosDePedido.resumenVencio(), false);
    }

    @Override
    public RespuestaDePedido solicitarCancelacion(String telefonoWhatsapp, String nombrePerfil, Integer numeroDePedido) {
        if (numeroDePedido == null || numeroDePedido <= 0) {
            return new RespuestaDePedido(TextosDePedido.cancelarSinNumero(), false);
        }
        try {
            notificaciones.cancelacionAlAdministrador(digitos(telefonoWhatsapp), limpiar(nombrePerfil, MAX_NOMBRE), numeroDePedido);
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo avisar de la solicitud de cancelación del pedido {} ({})", numeroDePedido, e.toString());
        }
        // El bot no cancela ni dice nada del pedido: solo anota el número. La conversación queda marcada.
        return new RespuestaDePedido(TextosDePedido.pidioCancelar(numeroDePedido), true);
    }

    @Override
    public RespuestaDePedido marcaIlegible() {
        return new RespuestaDePedido(TextosDePedido.marcaRota(), false);
    }

    @Override
    public String contextoParaElModelo(long clienteId, String telefonoWhatsapp) {
        StringBuilder sb = new StringBuilder(contextoParaElModelo(telefonoWhatsapp));
        sb.append(loQueEsperaElSistema(clienteId));
        sb.append(piezasQueYaDijo(clienteId));   // Ronda QA 2026-12-09 (B)
        List<LineaEnCurso> lineas;
        try {
            lineas = ventasEnCurso.lineas(clienteId);
        } catch (RuntimeException e) {
            return sb.toString();
        }
        if (lineas.isEmpty()) {
            sb.append("- VENTA EN CURSO: todavía no ha confirmado ningún artículo.\n");
            sb.append("- FASE: ELEGIR ARTÍCULOS. NADA está guardado hasta que escribas ##ARTICULO{...}##: aunque el cliente acabe de decir «sí» o «quiero 1», "
                    + "si ya confirmó un artículo y sus piezas escribe la marca AHORA (y no digas «apartamos»). En esta fase NO pidas datos de entrega "
                    + "ni de contacto: después de guardar el artículo el sistema le contesta y tú le preguntas si quiere algo más.\n");
            return sb.toString();
        }
        sb.append("- VENTA EN CURSO (artículos que este cliente YA confirmó; el sistema los guardó, no los vuelvas a pedir):\n");
        boolean algunoYaNo = false;
        for (LineaEnCurso l : lineas) {
            Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
            boolean sigue = a.isPresent() && a.get().seOfrece() && a.get().stock() >= l.cantidad();
            algunoYaNo |= !sigue;
            sb.append("  · ").append(l.cantidad()).append(" × ")
                    .append(a.map(x -> limpiar(x.nombre(), MAX_NOMBRE)).orElse("(artículo que ya no existe)"))
                    .append(" [ref ").append(l.articuloId()).append("]")
                    .append(sigue ? " — sigue disponible" : " — YA NO está disponible").append("\n");
        }
        sb.append("  Si el cliente retoma la conversación, dile qué llevaba y pregúntale si quiere seguir con eso o empezar "
                + "de nuevo (si quiere empezar de nuevo escribe ##VACIAR##). ");
        if (algunoYaNo) {
            sb.append("Avísale con amabilidad cuál ya no está disponible: ese no se puede vender. ");
        }
        if (carritoMostrado.containsKey(clienteId)) {
            sb.append("\n- FASE: DATOS. El cliente ya vio su carrito y el SISTEMA le está pidiendo sus datos con pasos fijos (lugar, forma de pago, "
                    + "teléfono, correo, nota y privacidad) y arma él mismo el resumen. NO pidas ningún dato, NO escribas carritos ni resúmenes y NO "
                    + "escribas ##PEDIDO##: si el cliente hace una pregunta, contéstala en una o dos frases y deja que el sistema siga. Si quiere "
                    + "agregar o quitar algo, atiéndelo con las marcas de artículo.\n");
            sb.append(contextoDeIdentidad(clienteId));
        } else {
            sb.append("\n- FASE: ELEGIR ARTÍCULOS. Lleva artículos guardados pero NO ha visto su carrito todavía: NO le pidas datos. Pregúntale si quiere "
                    + "algo más; cuando diga que es todo escribe SOLO ##CARRITO## (el sistema le muestra sus productos y pregunta si está seguro).\n");
        }
        return sb.toString();
    }

    /**
     * Foco de compra: lo que el SISTEMA le acaba de mostrar al cliente y está esperando que conteste (artículo por confirmar, opciones
     * numeradas, piezas). La IA no ve los renglones con precio del historial, así que sin esto no sabía de qué hablaba el «sí» o el «1».
     * Se arma al vuelo con los datos que ya se guardan (sin tabla ni clave nueva). Vacío si no hay nada esperando.
     */
    private String loQueEsperaElSistema(long clienteId) {
        try {
            StringBuilder sb = new StringBuilder();
            ConfirmacionPendiente confirmacion = confirmacionPendiente.get(clienteId);
            EleccionPendiente eleccion = eleccionPendiente.get(clienteId);
            Integer esperandoPiezas = articuloEsperandoCantidad.get(clienteId);
            if (confirmacion != null) {
                sb.append("  · Le mostró este artículo y espera su «sí» o «no»: ").append(limpiar(confirmacion.articulo().nombre(), MAX_NOMBRE))
                        .append(" [ref ").append(confirmacion.articulo().id()).append("]. ")
                        .append(confirmacion.cantidad() == null ? "Todavía NO dijo cuántas piezas."
                                : "Ya dijo " + confirmacion.cantidad() + " pieza(s): NO se las vuelvas a preguntar.")
                        .append(" Si pregunta otra cosa, contéstala breve y recuérdale que responda «sí» o «no»; NO escribas ##ARTICULO## de este "
                                + "artículo: el sistema ya lo tiene esperando.").append("\n");
                // Ronda QA 2026-12-09 (D): se le están enseñando de uno en uno; el siguiente lo enseña el sistema con su «no».
                UnoPorUno uno = unoPorUno.get(clienteId);
                if (uno != null && uno.articulos() != null && uno.actual() >= 0 && uno.actual() < uno.articulos().size()
                        && uno.articulos().get(uno.actual()) == confirmacion.articulo().id()) {
                    sb.append("    (Es el ").append(uno.actual() + 1).append(" de ").append(uno.articulos().size())
                            .append(" que coinciden con lo que pidió y se le enseñan de uno en uno: si dice «no» o «el otro», el SISTEMA le enseña el "
                                    + "siguiente. NO escojas tú otro.)\n");
                }
            }
            if (eleccion != null) {
                sb.append("  · Le mostró estas opciones numeradas y espera que elija una: ");
                for (int i = 0; i < eleccion.opciones().size(); i++) {
                    ArticuloParaPedido o = eleccion.opciones().get(i);
                    sb.append(i + 1).append(") ").append(limpiar(o.nombre(), MAX_NOMBRE)).append(" [ref ").append(o.id()).append("] ");
                }
                // Ronda QA 2026-12-09 (B): si ya dijo cuántas al pedir eso, la IA tampoco se las vuelve a preguntar.
                PiezasDichas dichas = eleccion.cantidad() == null ? piezasDichas.get(clienteId) : null;
                sb.append(eleccion.cantidad() != null ? "Ya dijo " + eleccion.cantidad() + " pieza(s): NO se las vuelvas a preguntar. "
                                : dichas != null ? "Dijo " + dichas.piezas() + " pieza(s)"
                                        + (dichas.faltaElArticulo() ? "" : " de «" + limpiar(dichas.loQuePidio(), MAX_NOMBRE) + "»")
                                        + ": si elige una de esas, NO se las vuelvas a preguntar. "
                                : "Todavía NO dijo cuántas piezas. ")
                        .append("NO elijas tú una opción: si contesta algo que no aclara cuál, pídele el número.\n");
            }
            if (esperandoPiezas != null) {
                Optional<ArticuloParaPedido> a = leerArticulo(esperandoPiezas);
                sb.append("  · Espera cuántas piezas quiere de ").append(a.map(x -> limpiar(x.nombre(), MAX_NOMBRE)).orElse("el artículo"))
                        .append(" [ref ").append(esperandoPiezas).append("]. Si contesta otra cosa o pregunta algo, contéstalo breve y vuelve a "
                                + "preguntarle cuántas piezas quiere; «no» o «cancelar» lo suelta el sistema: NO te despidas.\n");
            }
            return sb.length() == 0 ? "" : "- LO QUE EL SISTEMA ESTÁ ESPERANDO AHORA (no lo adivines; el sistema es quien lo agrega al carrito):\n" + sb;
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** R35: lo que el sistema ya preguntó de la identidad, para que la IA NO lo vuelva a pedir. */
    private String contextoDeIdentidad(long clienteId) {
        IdentidadDelPedido id = identidadVigente(clienteId);
        if (id != null && id.completa()) {
            return "- DATOS YA CONFIRMADOS POR EL SISTEMA (NO los vuelvas a pedir ni a confirmar, y no los cambies: el sistema los usa en el pedido): "
                    + "nombre: «" + limpiar(id.nombre(), MAX_NOMBRE) + "»"
                    + (id.segundoNombreONada().isBlank() ? "" : ", segundo nombre: «" + limpiar(id.segundoNombre(), MAX_NOMBRE) + "»")
                    + (id.apellidoPaternoONada().isBlank() ? "" : ", apellido paterno: «" + limpiar(id.apellidoPaterno(), MAX_NOMBRE) + "»")
                    + (id.apellidoMaternoONada().isBlank() ? "" : ", apellido materno: «" + limpiar(id.apellidoMaterno(), MAX_NOMBRE) + "»")
                    + ", quien recibe: «" + limpiar(id.quienRecibe(), MAX_NOMBRE) + "». El SISTEMA sigue con los demás datos (lugar de entrega, "
                    + "forma de apartado, teléfono, correo, nota y aviso de privacidad) y arma el resumen: tú NO pidas ninguno.\n";
        }
        return "- El NOMBRE de quien pide, sus apellidos y QUIÉN RECIBE los pregunta el SISTEMA (no tú) y todavía no termina. NUNCA preguntes "
                + "nombres, apellidos ni quién recibe. Si el cliente te habla de otra cosa, contéstale; cuando quiera seguir con su pedido, "
                + "pregúntale solo «¿Seguimos con tus datos?» (el sistema retoma con su «sí»).\n";
    }

    @Override
    public String contextoParaElModelo(String telefonoWhatsapp) {
        // Revisión de prompts 2026-12-23 (puntos 1 y 5): desde R39 los datos los pregunta el SISTEMA, así que a la IA ya no se le pasa el
        // número ni el correo enmascarado y el inicio de la dirección de un pedido anterior (reusarlos es la Fase F, todavía no existe, y un
        // número reasignado vería pistas del dueño anterior). Tampoco se le pide «pídeselos todos».
        return "DATOS DE ESTA CONVERSACIÓN (para tomar un pedido):\n"
                + "- Los datos del cliente y de la entrega los pide el SISTEMA después de que el cliente confirma su carrito: tú no pidas "
                + "ninguno (ni teléfono, ni correo, ni lugar, ni nombre).\n";
    }

    // ---------------------------------------------------------------------------------------------------------

    private static String huellaDe(BorradorDePedido b) {
        java.util.TreeMap<Integer, Integer> m = new java.util.TreeMap<>();
        b.lineas().forEach(l -> m.merge(l.articuloId(), l.cantidad(), Integer::sum));
        return m.toString().replace("|", "");
    }

    private RespuestaDePedido crear(long clienteId, BorradorDePedido borrador) {
        if (maxApartadosAbiertos > 0) {
            int abiertos = contarAbiertos(borrador.telefonoWhatsapp());
            if (abiertos >= maxApartadosAbiertos) {
                return topeAlcanzado(borrador.telefonoWhatsapp(), abiertos, borrador.nombre());
            }
        }
        // Candado de duplicado: el mismo pedido (mismos artículos y piezas) no se crea dos veces en 30 minutos.
        String huella = huellaDe(borrador);
        String previo = ultimoPedido.get(clienteId);
        if (previo != null) {
            String[] p = previo.split("\\|");
            if (p.length == 3 && p[1].equals(huella) && reloj.instant().toEpochMilli() - Long.parseLong(p[2]) < 30 * 60_000L) {
                log.warn("WhatsApp cliente {}: guardian=PEDIDO_DUPLICADO se evitó crear otra vez el pedido {}", clienteId, p[0]);
                return new RespuestaDePedido("Tu pedido #" + p[0] + " ya quedó registrado 🎉 Si quieres hacer otro, dime qué artículos te gustaría agregar; "
                        + "si necesitas cambiar algo, dime *quiero hablar con una persona*.", false);
            }
        }
        // Stock: entre el resumen y el «sí» algo pudo agotarse. Se quita del carrito, se avisa y NO se crea el pedido.
        Optional<String> sinStock = depurarCarrito(clienteId);
        if (sinStock.isPresent()) {
            RespuestaDePedido c = resumenDelCarritoCon(clienteId, sinStock.get());
            return new RespuestaDePedido("Todavía no hice tu pedido 🙏\n\n" + c.texto(), false);
        }
        // I1: entre el resumen y el «sí» el dueño pudo cambiar un precio o agotarse algo. Se revisa ANTES de crear: si cambió
        // el precio no es un error del sistema, se arma el resumen de nuevo con los precios de hoy y se vuelve a preguntar.
        ArrayList<LineaDePedido> deHoy = new ArrayList<>();
        Optional<PreciosDeCampana> preciosHoy = preciosDe(clienteId);
        boolean cambioElPrecio = false;
        for (LineaDePedido l : borrador.lineas()) {
            Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
            if (a.isEmpty() || !a.get().seOfrece() || a.get().stock() < l.cantidad() || a.get().precioACobrar() <= 0) {
                return new RespuestaDePedido(TextosDePedido.yaNoSePudo(), false);
            }
            if (Math.abs(a.get().precioACobrar() - l.precioUnitario()) > 0.005) {
                cambioElPrecio = true;
            }
            deHoy.add(new LineaDePedido(l.articuloId(), a.get().nombre(), l.cantidad(), a.get().precioACobrar(),
                    campanaParaMostrar(preciosHoy, a.get(), borrador.irPagando()), a.get().codigoBarras(),
                    a.get().conDescuento() ? a.get().precioNormal() : null, origenDeRebaja(preciosHoy, a.get(), borrador.irPagando())));
        }
        if (cambioElPrecio) {
            BorradorDePedido nuevo = new BorradorDePedido(deHoy, borrador.nombre(), borrador.telefono(), borrador.correo(),
                    borrador.recibe(), borrador.direccion(), borrador.lugar(), borrador.recogerEnLocal(),
                    borrador.observacionesCliente(), borrador.irPagando(), borrador.telefonoWhatsapp(),
                    borrador.urlWhatsapp(), reloj.instant(), null, borrador.aceptaPrivacidad(),
                    borrador.segundoNombre(), borrador.apellidoPaterno(), borrador.apellidoMaterno(), borrador.campana());
            log.info("WhatsApp cliente {}: cambió el precio de algo del pedido, se vuelve a proponer", clienteId);
            return new RespuestaDePedido(TextosDePedido.precioCambio() + TextosDePedido.resumen(nuevo), false, nuevo);
        }

        ResultadoDeCreacion r;
        try {
            r = pedidos.crearApartado(borrador);
        } catch (RuntimeException e) {
            r = new ResultadoDeCreacion.Fallo(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        if (r instanceof ResultadoDeCreacion.Creado creado0) {
            // I1: ticket, correo y mensaje final con las líneas y el total REALES (pudo bajar por campaña o precio de grupo).
            ResultadoDeCreacion.Creado creado = creado0.lineas().isEmpty()
                    ? new ResultadoDeCreacion.Creado(creado0.pedidoId(), creado0.total(), lineasDelBorrador(borrador))
                    : creado0;
            boolean ticket = false;
            try {
                ticket = notificaciones.ticketAlCliente(borrador, creado);
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: el ticket del pedido {} no salió ({})", clienteId, creado.pedidoId(), e.toString());
            }
            try {
                notificaciones.ventaAlAdministrador(borrador, creado);
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: el correo de la venta {} no salió ({})", clienteId, creado.pedidoId(), e.toString());
            }
            log.info("WhatsApp cliente {}: pedido {} creado por el bot (Apartado)", clienteId, creado.pedidoId());
            borradores.descartar(clienteId);   // el resumen de este pedido no puede quedar vivo para un «sí» posterior
            reintentosDeConfirmacion.remove(clienteId);
            try {
                estadoDeCompra.borrarTodo(clienteId);   // pedido hecho: se limpia TODO lo guardado de esa compra (confirmaciones, cantidad, elección, meta…)
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: no se pudo limpiar su estado de compra ({})", clienteId, e.toString());
            }
            try {
                ventasEnCurso.vaciar(clienteId);   // R24: el pedido ya existe; lo guardado en la venta en curso ya no hace falta
                soltarCarritoMostrado(clienteId);
                irPagandoElegido.remove(clienteId);
                datos.remove(clienteId);
                ofertaAnterior.remove(clienteId);
                identidades.remove(clienteId);     // R35: el siguiente pedido vuelve a preguntar quién pide y quién recibe
            } catch (RuntimeException e) {
                log.warn("WhatsApp cliente {}: no se pudo vaciar su venta en curso ({})", clienteId, e.toString());
            }
            ultimoPedido.put(clienteId, creado.pedidoId() + "|" + huella + "|" + reloj.instant().toEpochMilli());
            return new RespuestaDePedido(TextosDePedido.creado(creado.pedidoId(), creado.total(), borrador, ticket, creado.lineas(), datosDeTransferencia), false);
        }
        if (r instanceof ResultadoDeCreacion.NoDisponible nd) {
            log.info("WhatsApp cliente {}: el pedido ya no se pudo hacer ({})", clienteId, nd.motivo());
            return new RespuestaDePedido(TextosDePedido.yaNoSePudo(), false);
        }
        String motivo = r instanceof ResultadoDeCreacion.Fallo f ? f.motivo() : "desconocido";
        log.warn("WhatsApp cliente {}: no se pudo crear el pedido ({})", clienteId, motivo);
        try {
            notificaciones.falloAlAdministrador(borrador, motivo);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo avisar del fallo del pedido ({})", clienteId, e.toString());
        }
        return new RespuestaDePedido(TextosDePedido.falloAlCrear(horarioSiCerrado()), true);
    }

    private RespuestaDePedido topeAlcanzado(String telefonoWhatsapp, int abiertos, String nombre) {
        try {
            notificaciones.topeAlAdministrador(digitos(telefonoWhatsapp), limpiar(nombre, MAX_NOMBRE), abiertos);
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo avisar del tope de apartados ({})", e.toString());
        }
        return new RespuestaDePedido(TextosDePedido.topeDeApartados(abiertos), true);
    }

    private static List<ResultadoDeCreacion.LineaCobrada> lineasDelBorrador(BorradorDePedido b) {
        return b.lineas().stream()
                .map(l -> new ResultadoDeCreacion.LineaCobrada(l.nombre(), l.cantidad(), l.precioUnitario(), l.precioUnitario()))
                .toList();
    }

    /** I7: el nombre y el correo (y la dirección) previos solo se usan si el cliente los confirmó, y vienen de ESTE número. */
    private SolicitudDePedido completarConDatosPrevios(SolicitudDePedido s, String telefonoWhatsapp) {
        if (!s.usarDatosPrevios()) {
            return s;
        }
        Optional<DatosConocidos> previos = leerConocidos(telefonoWhatsapp);
        if (previos.isEmpty()) {
            return s;
        }
        DatosConocidos d = previos.get();
        String nombre = s.nombre() == null || s.nombre().isBlank() ? d.nombre() : s.nombre();
        String correo = s.correo() == null || s.correo().isBlank() || s.correo().contains("*") ? d.correo() : s.correo();
        String direccion = (s.direccion() == null || s.direccion().isBlank() || s.direccion().contains("*"))
                && d.direccion() != null ? d.direccion() : s.direccion();
        return new SolicitudDePedido(s.articulos(), nombre, s.usarTelefonoDeWhatsapp(), s.telefono(), correo, s.recibe(),
                direccion, s.lugar(), s.recogerEnLocal(), s.observaciones(), s.irPagando(), s.usarDatosPrevios(), s.aceptaPrivacidad(),
                s.segundoNombre(), s.apellidoPaterno(), s.apellidoMaterno());
    }

    private int contarAbiertos(String telefonoWhatsapp) {
        try {
            return pedidos.contarAbiertosDesde(digitos(telefonoWhatsapp));
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo contar los apartados abiertos ({})", e.toString());
            return 0;
        }
    }

    /** El horario SOLO si ahorita no hay nadie (para no prometer «muy pronto»); null si hay una persona o no hay horario. */
    private String horarioSiCerrado() {
        try {
            Optional<HorarioDeAtencion> h = horario.actual();
            return h.isPresent() && !h.get().abiertoEn(reloj.instant()) ? h.get().aTexto() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public boolean esZonaDeEntrega(String lugar) {
        LugarDeEntrega l = buscarLugar(leerLugares(), lugar);
        return l != null && !l.recogerEnLocal();
    }

    private static LugarDeEntrega buscarLugar(List<LugarDeEntrega> todos, String dicho) {
        String clave = TextosDePedido.clave(dicho);
        if (clave.isEmpty()) {
            return null;
        }
        for (LugarDeEntrega l : todos) {
            if (TextosDePedido.clave(l.nombre()).equals(clave)) {
                return l;
            }
        }
        // «centro de Tejupilco» o «Tejupilco, Mex.»: sirve si apunta a UNA sola zona.
        List<LugarDeEntrega> parecidos = todos.stream().filter(l -> {
            String k = TextosDePedido.clave(l.nombre());
            return k.length() >= 4 && (clave.contains(k) || k.contains(clave) && clave.length() >= 4);
        }).toList();
        return parecidos.size() == 1 ? parecidos.get(0) : null;
    }

    private List<LugarDeEntrega> leerLugares() {
        try {
            List<LugarDeEntrega> l = lugares.todos();
            return l == null ? List.of() : l;
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo leer el catálogo de lugares de entrega ({})", e.toString());
            return List.of();
        }
    }

    private Optional<ArticuloParaPedido> leerArticulo(int id) {
        try {
            return catalogo.articulo(id);
        } catch (RuntimeException e) {
            log.warn("WhatsApp: no se pudo leer el artículo {} ({})", id, e.toString());
            return Optional.empty();
        }
    }

    private Optional<DatosConocidos> leerConocidos(String numeroDeWhatsapp) {
        try {
            return conocidos.porNumeroDeWhatsapp(digitos(numeroDeWhatsapp));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private static String digitos(String t) {
        return t == null ? "" : t.replaceAll("\\D", "");
    }

    /** Sin saltos de línea ni caracteres de control, espacios colapsados y con tope de largo (lo escribió un tercero). */
    static String limpiar(String t, int max) {
        if (t == null) {
            return "";
        }
        String s = t.replaceAll("[\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}
