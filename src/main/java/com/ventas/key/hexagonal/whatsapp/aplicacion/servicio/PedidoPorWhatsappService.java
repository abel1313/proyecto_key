package com.ventas.key.hexagonal.whatsapp.aplicacion.servicio;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ArticuloParaPedido;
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

    private static final String VERBO_META = "(cumpli\\w*|cumplo|cumple|llegue|llegamos|alcance|alcanzado|alcanzo|califiq\\w*|califico|logre|lograr)";
    private static final java.util.regex.Pattern PREGUNTA_META = java.util.regex.Pattern.compile(
            "(\\b" + VERBO_META + "\\b.*\\b(meta|campana|descuento|promocion)\\b|\\b(meta|campana|descuento|promocion)\\b.*\\b" + VERBO_META + "\\b"
                    + "|ya tengo (el )?(descuento|precio de campana)|ya me toca (el )?descuento|me toca (el )?descuento"
                    + "|cuanto (he acumulado|acumule|tengo acumulado) .*(meta|campana|descuento))");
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
        if (PIDE_SU_CARRITO.matcher(n).find() && !PREGUNTA_META.matcher(n).find()) {
            if (!ventasEnCurso.lineas(clienteId).isEmpty()) {
                return preguntarSiQuiereAlgoMas(clienteId);
            }
            // Carrito vacío: lo dice el SISTEMA (la IA, con el historial, llegó a inventar un carrito con artículos de un pedido ya hecho).
            return Optional.of(new RespuestaDePedido(TextosDePedido.carrito(java.util.List.of(), 0), false));
        }
        if (preciosDeCampana == null) {
            return Optional.empty();
        }
        if (!PREGUNTA_META.matcher(n).find() || n.contains("cumpleanos")) {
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
                    return java.util.List.of(o.get(0).id());
                }
            }
            String porNombre = LecturaDeCompra.codigoDeLoMostrado(texto, textosDelBot);
            if (porNombre != null) {
                List<ArticuloParaPedido> o = leerOpcionesPorCodigo(porNombre);
                if (!o.isEmpty()) {
                    return java.util.List.of(o.get(0).id());
                }
            }
            ConfirmacionPendiente c = confirmacionPendiente.get(clienteId);
            if (c != null) {
                return java.util.List.of(c.articulo().id());
            }
            List<String> codigos = LecturaDeCompra.articulosMostrados(textosDelBot).stream()
                    .map(m -> m.codigo().toUpperCase(java.util.Locale.ROOT)).distinct().toList();
            if (codigos.size() == 1) {
                List<ArticuloParaPedido> o = leerOpcionesPorCodigo(codigos.get(0));
                if (!o.isEmpty()) {
                    return java.util.List.of(o.get(0).id());
                }
            }
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo saber de qué artículo quería la foto ({})", clienteId, e.toString());
        }
        return java.util.List.of();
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
                        || articuloEsperandoCantidad.containsKey(clienteId);
                confirmacionPendiente.remove(clienteId);
                eleccionPendiente.remove(clienteId);
                articuloEsperandoCantidad.remove(clienteId);
                colaPorNombre.remove(clienteId);
                ultimaBusqueda.remove(clienteId);
                reintentosDeConfirmacion.remove(clienteId);
                reintentosDeEleccion.remove(clienteId);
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
        Integer cantidad = pedida.cantidad() != null && pedida.cantidad() >= 1 && pedida.cantidad() <= ValidadorDeSolicitud.MAX_CANTIDAD
                ? pedida.cantidad() : null;
        log.info("WhatsApp cliente {}: guardian=ARTICULO_DE_LA_IA el artículo {} pasa por «¿Es este?» antes de entrar al carrito", clienteId, segunNombre.get().id());
        return conArticuloElegido(clienteId, segunNombre.get(), cantidad);
    }

    @Override
    public RespuestaDePedido vaciarVenta(long clienteId) {
        ventasEnCurso.vaciar(clienteId);
        soltarCarritoMostrado(clienteId);
        articuloEsperandoCantidad.remove(clienteId);
        eleccionPendiente.remove(clienteId);
        confirmacionPendiente.remove(clienteId);
        colaPorNombre.remove(clienteId);
        irPagandoElegido.remove(clienteId);
        preciosCalculados.remove(clienteId);
        datos.remove(clienteId);
        ofertaAnterior.remove(clienteId);
        identidades.remove(clienteId);   // R35: empezar de nuevo también olvida el nombre y quién recibe
        borradores.descartar(clienteId);
        return new RespuestaDePedido(TextosDePedido.ventaVaciada(), false);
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
            PreguntasDeDatos.Preguntar p = PreguntasDeDatos.paraCambiar(d == null ? DatosDelPedido.nuevo(ahora) : d, cambio.get(), ahora, lugares);
            datos.put(clienteId, p.datos());
            return Optional.of(new RespuestaDePedido(p.texto(), false));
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
            if (LecturaDeCompra.esConfirmacion(texto)) {
                reintentosDeConfirmacion.remove(clienteId);
                confirmacionPendiente.remove(clienteId);
                ArticuloParaPedido a = porConfirmar.articulo();
                if (porConfirmar.cantidad() != null) {
                    return Optional.of(agregarOPreguntarOtraCantidad(clienteId, a.id(), porConfirmar.cantidad()));
                }
                articuloEsperandoCantidad.put(clienteId, a.id());
                return Optional.of(new RespuestaDePedido(TextosDePedido.cuantasPiezas(TextosDePedido.producto(limpiar(a.nombre(), MAX_NOMBRE)),
                        precioTexto(preciosDe(clienteId), a), a.codigoBarras()), false));
            }
            if (LecturaDeCompra.esNegacion(texto)) {
                confirmacionPendiente.remove(clienteId);
                colaPorNombre.remove(clienteId);
                return Optional.of(new RespuestaDePedido(TextosDePedido.entoncesCual(), false));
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
                    && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()) {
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
            if (!claro.isBlank() && claro.split(" ").length <= 12 && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()
                    && !LecturaDeCompra.esFinDeCompra(texto) && !LecturaDeCompra.pideVerCampanaOCarrito(texto)) {
                String nombre = limpiar(porConfirmar.articulo().nombre(), MAX_NOMBRE);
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
                return Optional.of(new RespuestaDePedido(TextosDePedido.noSeAgregoPorNoEntender(nombre), false));
            }
            reintentosDeConfirmacion.remove(clienteId);
            confirmacionPendiente.remove(clienteId);   // dijo otra cosa: se suelta la confirmación y sigue la lectura normal
        }
        // «Es todo»: si ya lleva algo y todavía no ha visto su carrito, el sistema se lo muestra (nunca se da por hecho sin preguntar).
        if (LecturaDeCompra.esFinDeCompra(texto) && !articuloEsperandoCantidad.containsKey(clienteId)
                && !carritoMostrado.containsKey(clienteId) && !ventasEnCurso.lineas(clienteId).isEmpty()) {
            return Optional.of(resumenDelCarrito(clienteId));
        }
        // R34: el cliente está contestando cuál de varias opciones (tallas o colores del mismo código) quiere.
        EleccionPendiente pendiente = eleccionPendiente.remove(clienteId);
        if (pendiente != null) {
            // «quiero 1» ¿es la opción 1 o 1 pieza? No se adivina: se pregunta una cosa a la vez (máximo 2 veces, como las demás repeticiones).
            Integer ambiguo = LecturaDeCompra.numeroAmbiguoEnEleccion(texto);
            Integer vecesAmbiguo = reintentosDeEleccion.get(clienteId);
            if (ambiguo != null && ambiguo >= 1 && ambiguo <= pendiente.opciones().size() && (vecesAmbiguo == null || vecesAmbiguo < 2)) {
                reintentosDeEleccion.put(clienteId, (vecesAmbiguo == null ? 0 : vecesAmbiguo) + 1);
                eleccionPendiente.put(clienteId, pendiente);
                return Optional.of(new RespuestaDePedido(TextosDePedido.opcionOCantidad(ambiguo, pendiente.opciones().size()), false));
            }
            // el cliente elige por su número en la lista (1, 2, 3…); el ID real del artículo solo lo conoce el sistema
            int i = LecturaDeCompra.eleccion(texto, pendiente.opciones().stream().map(ArticuloParaPedido::nombre).toList());
            if (i >= 0) {
                reintentosDeEleccion.remove(clienteId);
                return Optional.of(conArticuloElegido(clienteId, pendiente.opciones().get(i), pendiente.cantidad()));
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
            if (!LecturaDeCompra.esFinDeCompra(texto) && LecturaDeCompra.candidatosDeCodigo(texto).isEmpty()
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
            Integer cantidad = LecturaDeCompra.cantidad(texto, candidato);
            ArticuloParaPedido elegido = opciones.size() == 1 ? opciones.get(0) : unaSolaOpcion(texto, opciones);
            if (elegido != null) {
                return Optional.of(conArticuloElegido(clienteId, elegido, cantidad));
            }
            // Varias tallas o colores a la venta con ese código: antes esto se dejaba a la IA (y la IA se saltaba el carrito). Ahora pregunta
            // el sistema y guarda la cantidad que ya dijo, para no volver a preguntarla.
            articuloEsperandoCantidad.remove(clienteId);
            eleccionPendiente.put(clienteId, new EleccionPendiente(opciones, cantidad));
            Optional<PreciosDeCampana> preciosOpciones = preciosDe(clienteId);
            List<String> renglones = opciones.stream()
                    .map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(preciosOpciones, o)).toList();
            return Optional.of(new RespuestaDePedido(TextosDePedido.cualOpcion(renglones, opciones.get(0).codigoBarras()), false));
        }
        Integer esperando = articuloEsperandoCantidad.get(clienteId);
        if (esperando != null) {
            Integer cantidad = LecturaDeCompra.cantidad(texto, null);
            if (cantidad == null && LecturaDeCompra.esAfirmacion(texto)) {
                cantidad = 1;   // «sí» sin número: 1 pieza por defecto (decisión del dueño)
            }
            articuloEsperandoCantidad.remove(clienteId);
            if (cantidad != null) {
                return Optional.of(agregarOPreguntarOtraCantidad(clienteId, esperando, cantidad));
            }
            // dijo otra cosa: se suelta la espera y la atiende la conversación normal
        }
        return Optional.empty();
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
        articuloEsperandoCantidad.remove(clienteId);
        StringBuilder avisos = new StringBuilder();
        String ultimoCarrito = null;
        int desde = 0;
        for (int i = 0; i < encontrados.size(); i++) {
            String c = encontrados.get(i);
            int pos = texto.indexOf(c, desde);
            int fin = pos < 0 ? texto.length() : pos + c.length();
            String tramo = texto.substring(Math.min(desde, texto.length()), fin);
            desde = fin;
            Integer cantidad = LecturaDeCompra.cantidad(tramo, c);
            List<ArticuloParaPedido> opciones = opcionesDe.get(i);
            ArticuloParaPedido elegido = opciones.size() == 1 ? opciones.get(0) : unaSolaOpcion(tramo, opciones);
            if (elegido == null) {
                avisos.append("De «").append(limpiar(opciones.get(0).nombre(), MAX_NOMBRE))
                        .append("» hay varias opciones: dime cuál quieres (mándame su código de barras ")
                        .append(limpiar(c, MAX_NOMBRE)).append(" solo) y lo agrego.\n");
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
     * Agrega el artículo; si SÍ se ofrece pero no alcanzan las piezas que pidió, NO se pierde el artículo: sigue esperando otra cantidad
     * («quiero 2» → «no alcanza» → «quiero 1» agrega ESE artículo, no otro).
     */
    private RespuestaDePedido agregarOPreguntarOtraCantidad(long clienteId, int articuloId, int cantidad) {
        Optional<ArticuloParaPedido> x = leerArticulo(articuloId);
        if (x.isPresent() && x.get().seOfrece() && x.get().stock() < cantidad) {
            articuloEsperandoCantidad.put(clienteId, articuloId);
            return new RespuestaDePedido(TextosDePedido.cantidadNoAlcanza(), false);
        }
        return agregarArticulo(clienteId, new LineaSolicitada(articuloId, cantidad));
    }

    /** R34: el cliente dio el código y varias opciones lo comparten; esperando a que diga cuál (con la cantidad que ya dijo, o null). */
    record EleccionPendiente(List<ArticuloParaPedido> opciones, Integer cantidad) {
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
        return null;
    }

    @Override
    public RespuestaDePedido alQuererVer(long clienteId, com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaPedida busqueda) {
        String categoria = categoriaReal(busqueda.categoria());
        String palabra = busqueda.palabra();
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
                // Nada con esa palabra dentro de la categoría: se le enseña lo que sí hay de esa categoría, diciéndole que no es justo eso.
                encontrados = catalogo.buscarParaVer(categoria, null, 0, TAMANO_DE_LISTA + 1);
                sinLoExacto = true;
                palabra = null;
            }
            if (encontrados.isEmpty()) {
                ultimaBusqueda.remove(clienteId);
                return new RespuestaDePedido(TextosDePedido.nadaParaVer(), false);
            }
            boolean hayMas = encontrados.size() > TAMANO_DE_LISTA;
            List<ArticuloParaPedido> pagina = hayMas ? encontrados.subList(0, TAMANO_DE_LISTA) : encontrados;
            borradores.descartar(clienteId);
            articuloEsperandoCantidad.remove(clienteId);
            confirmacionPendiente.remove(clienteId);
            reintentosDeEleccion.remove(clienteId);
            eleccionPendiente.put(clienteId, new EleccionPendiente(new java.util.ArrayList<>(pagina), null));
            if (hayMas) {
                ultimaBusqueda.put(clienteId, new UltimaBusqueda(categoria, palabra, desde + pagina.size()));
            } else {
                ultimaBusqueda.remove(clienteId);
            }
            Optional<PreciosDeCampana> pc = preciosDe(clienteId);
            List<String> renglones = pagina.stream()
                    .map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(pc, o) + codigoEnOpcion(o)).toList();
            return new RespuestaDePedido(TextosDePedido.listaParaVer(renglones, hayMas, sinLoExacto), false);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la lista para ver ({}); se le pide que lo intente de nuevo", clienteId, e.toString());
            return new RespuestaDePedido(TextosDePedido.nadaParaVer(), false);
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

    /** Artículo que se le confirmó al cliente («¿Es este?») y la cantidad que ya dijo (o null). */
    record ConfirmacionPendiente(ArticuloParaPedido articulo, Integer cantidad) {
    }

    private final EstadoPorCliente<ConfirmacionPendiente> confirmacionPendiente;

    /** Hueco 3: el cliente pidió varios artículos por nombre en un mensaje; el primero se confirma ya y estos esperan su turno (uno por uno). */
    record PorSeguir(int articuloId, Integer cantidad) {
    }

    record ColaPorNombre(List<PorSeguir> siguientes) {
    }

    private final EstadoPorCliente<ColaPorNombre> colaPorNombre;

    /** R34: siempre se confirma cuál es antes de agregar; con la cantidad ya dicha se muestra el cálculo, y no se vuelve a preguntar. */
    private RespuestaDePedido conArticuloElegido(long clienteId, ArticuloParaPedido articulo, Integer cantidad) {
        articuloEsperandoCantidad.remove(clienteId);
        if (!articulo.seOfrece()) {
            // no se confirma lo que no se puede vender: agregarArticulo le explica el motivo al cliente
            return agregarArticulo(clienteId, new LineaSolicitada(articulo.id(), cantidad == null ? 1 : cantidad));
        }
        confirmacionPendiente.put(clienteId, new ConfirmacionPendiente(articulo, cantidad));
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        return new RespuestaDePedido(TextosDePedido.confirmaArticulo(TextosDePedido.producto(limpiar(articulo.nombre(), MAX_NOMBRE)),
                articulo.precioBase(), precioQueSeCobra(pc, articulo), articulo.codigoBarras(), cantidad), false);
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

    @Override
    public Optional<RespuestaDePedido> alBuscarArticuloPorNombre(long clienteId, String texto) {
        boolean pregunta = LecturaDeCompra.preguntaSiHay(texto);   // «¿tienes la bolsa cartera café?»: la contesta el sistema, no la IA
        if (texto == null || !(LecturaDeCompra.quiereComprar(texto) || pregunta) || LecturaDeCompra.estaNavegando(texto)) {
            return Optional.empty();
        }
        try {
            var termino = com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(texto);
            if (termino.texto().length() < 3) {
                return Optional.empty();
            }
            // Preguntar «¿tienes bolsas?» (una sola palabra) es explorar, no pedir un artículo: sigue la IA con su catálogo.
            if (pregunta && !LecturaDeCompra.quiereComprar(texto) && termino.texto().split(" ").length < 2) {
                return Optional.empty();
            }
            // no se pisa lo que el sistema ya está preguntando (confirmación, elección, cantidad)
            if (confirmacionPendiente.containsKey(clienteId) || eleccionPendiente.containsKey(clienteId)
                    || articuloEsperandoCantidad.containsKey(clienteId)) {
                return Optional.empty();
            }
            // Hueco 3: «2 de la bolsa cerezas blanca y 1 de la cartera café»: si CADA parte es un solo artículo que se ofrece, el primero se
            // confirma ya y los demás esperan su turno (uno por uno, cada uno con su «¿Es este?»). Si alguna parte es dudosa, sigue lo de siempre.
            Optional<RespuestaDePedido> varios = variosPorNombre(clienteId, texto);
            if (varios.isPresent()) {
                return varios;
            }
            // Pide un artículo nuevo con un resumen esperando: ese resumen ya no vale (el «sí» de abajo es del artículo, no del resumen).
            borradores.descartar(clienteId);
            return resolverPorNombre(clienteId, termino, buscarPorNombreQueSeOfrece(termino.texto()));
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la búsqueda por nombre ({}); sigue la IA", clienteId, e.toString());
            return Optional.empty();
        }
    }

    private List<ArticuloParaPedido> buscarPorNombreQueSeOfrece(String termino) {
        return catalogo.buscarPorNombre(termino, 4).stream().filter(ArticuloParaPedido::seOfrece).toList();
    }

    /** Un artículo → «¿Es este?»; 2 o 3 → pregunta cuál (queda como elección pendiente); ninguno o más de 3 (es una categoría) → sigue la IA. */
    private Optional<RespuestaDePedido> resolverPorNombre(long clienteId,
            com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.Termino termino, List<ArticuloParaPedido> encontrados) {
        if (encontrados.isEmpty() || encontrados.size() > 3) {
            return Optional.empty();   // nada claro, o es una categoría («bolsas»): sigue la IA con su catálogo
        }
        log.info("WhatsApp cliente {}: «{}» se resolvió por nombre ({} coincidencia(s))", clienteId, termino.texto(), encontrados.size());
        if (encontrados.size() == 1) {
            return Optional.of(conArticuloElegido(clienteId, encontrados.get(0), termino.cantidad()));
        }
        Optional<PreciosDeCampana> pc = preciosDe(clienteId);
        List<String> renglones = encontrados.stream()
                .map(o -> TextosDePedido.producto(limpiar(o.nombre(), MAX_NOMBRE)) + " — " + precioTexto(pc, o) + codigoEnOpcion(o)).toList();
        eleccionPendiente.put(clienteId, new EleccionPendiente(encontrados, termino.cantidad()));
        return Optional.of(new RespuestaDePedido(TextosDePedido.cualOpcionPorNombre(renglones), false));
    }

    /**
     * Había una elección esperando y el cliente escribió el NOMBRE DE OTRO artículo («camioneta friccion» con la LANCHA CARROS esperando):
     * no se le repiten las opciones, se busca el artículo nuevo. Si lo que escribió no es un nombre claro («sí», «ese», «cualquiera») o es
     * de una de las opciones, devuelve vacío y sigue lo de siempre.
     */
    private Optional<RespuestaDePedido> otroArticuloPorNombre(long clienteId, String texto, EleccionPendiente pendiente) {
        try {
            var termino = com.ventas.key.hexagonal.whatsapp.dominio.modelo.BusquedaDeArticulos.extraer(texto);
            if (termino.texto().length() < 3) {
                return Optional.empty();
            }
            List<ArticuloParaPedido> encontrados = buscarPorNombreQueSeOfrece(termino.texto());
            if (encontrados.isEmpty() || encontrados.size() > 3) {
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
            return resolverPorNombre(clienteId, termino, encontrados);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: falló la búsqueda del artículo nuevo ({}); se repiten las opciones", clienteId, e.toString());
            return Optional.empty();
        }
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

    private static final java.util.regex.Pattern QUITAR = java.util.regex.Pattern.compile("\\b(quita|quitar|quitale|quitalo|quitala|elimina|eliminar|borra|borrar|saca|sacar)\\b");

    @Override
    public Optional<RespuestaDePedido> alQuitarArticulo(long clienteId, String texto) {
        if (texto == null || !QUITAR.matcher(TextosDePedido.clave(texto)).find()) {
            return Optional.empty();
        }
        try {
            String claveTexto = " " + TextosDePedido.clave(texto) + " ";
            List<Integer> candidatos = new ArrayList<>();
            for (LineaEnCurso l : ventasEnCurso.lineas(clienteId)) {
                Optional<ArticuloParaPedido> a = leerArticulo(l.articuloId());
                if (a.isEmpty()) {
                    continue;
                }
                boolean porCodigo = a.get().codigoBarras() != null && !a.get().codigoBarras().isBlank()
                        && claveTexto.contains(" " + TextosDePedido.clave(a.get().codigoBarras()) + " ");
                // por nombre: todas las palabras de 3+ letras del nombre del artículo están en lo que escribió
                List<String> palabras = java.util.Arrays.stream(TextosDePedido.clave(a.get().nombre()).split(" ")).filter(w -> w.length() >= 3).toList();
                boolean porNombre = !palabras.isEmpty() && palabras.stream().allMatch(w -> claveTexto.contains(" " + w + " ") || claveTexto.contains(" " + w.replaceAll("s$", "") + " "));
                if (porCodigo || porNombre) {
                    candidatos.add(l.articuloId());
                }
            }
            if (candidatos.size() != 1) {
                return Optional.empty();   // no se adivina cuál: sigue el flujo normal (la IA lo pregunta)
            }
            return Optional.of(quitarArticulo(clienteId, candidatos.get(0)));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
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
            return Optional.of(new RespuestaDePedido(TextosDePedido.soloSi(), false));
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
                                : "Ya dijo " + confirmacion.cantidad() + " pieza(s): NO se las vuelvas a preguntar.").append("\n");
            }
            if (eleccion != null) {
                sb.append("  · Le mostró estas opciones numeradas y espera que elija una: ");
                for (int i = 0; i < eleccion.opciones().size(); i++) {
                    ArticuloParaPedido o = eleccion.opciones().get(i);
                    sb.append(i + 1).append(") ").append(limpiar(o.nombre(), MAX_NOMBRE)).append(" [ref ").append(o.id()).append("] ");
                }
                sb.append(eleccion.cantidad() == null ? "Todavía NO dijo cuántas piezas. " : "Ya dijo " + eleccion.cantidad() + " pieza(s): NO se las vuelvas a preguntar. ")
                        .append("NO elijas tú una opción: si contesta algo que no aclara cuál, pídele el número.\n");
            }
            if (esperandoPiezas != null) {
                Optional<ArticuloParaPedido> a = leerArticulo(esperandoPiezas);
                sb.append("  · Espera cuántas piezas quiere de ").append(a.map(x -> limpiar(x.nombre(), MAX_NOMBRE)).orElse("el artículo"))
                        .append(" [ref ").append(esperandoPiezas).append("].\n");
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
            return "- DATOS YA CONFIRMADOS POR EL SISTEMA (NO los vuelvas a pedir ni a confirmar, y no los cambies: el sistema los pone en la marca): "
                    + "nombre: «" + limpiar(id.nombre(), MAX_NOMBRE) + "»"
                    + (id.segundoNombreONada().isBlank() ? "" : ", segundo nombre: «" + limpiar(id.segundoNombre(), MAX_NOMBRE) + "»")
                    + (id.apellidoPaternoONada().isBlank() ? "" : ", apellido paterno: «" + limpiar(id.apellidoPaterno(), MAX_NOMBRE) + "»")
                    + (id.apellidoMaternoONada().isBlank() ? "" : ", apellido materno: «" + limpiar(id.apellidoMaterno(), MAX_NOMBRE) + "»")
                    + ", quien recibe: «" + limpiar(id.quienRecibe(), MAX_NOMBRE) + "». El sistema ya le preguntó en qué lugar se lo entregamos: "
                    + "toma su respuesta y sigue con lo que falta (forma de apartado, teléfono, correo, nota, privacidad). En la marca deja vacíos "
                    + "\"nombre\", \"segundoNombre\", \"apellidoPaterno\", \"apellidoMaterno\" y \"recibe\".\n";
        }
        return "- El NOMBRE de quien pide, sus apellidos y QUIÉN RECIBE los pregunta el SISTEMA (no tú) y todavía no termina. NUNCA preguntes "
                + "nombres, apellidos ni quién recibe. Si el cliente te habla de otra cosa, contéstale; cuando quiera seguir con su pedido, "
                + "pregúntale solo «¿Seguimos con tus datos?» (el sistema retoma con su «sí»).\n";
    }

    @Override
    public String contextoParaElModelo(String telefonoWhatsapp) {
        StringBuilder sb = new StringBuilder("DATOS DE ESTA CONVERSACIÓN (para tomar un pedido):\n");
        if (Telefonos.diezDigitos(telefonoWhatsapp) == null) {
            sb.append("- El número desde el que escribe el cliente NO sirve como teléfono de contacto (no es un número "
                    + "de México de 10 dígitos). NO le preguntes si usamos este número: pídele un teléfono de 10 dígitos "
                    + "una sola vez; si no lo tiene, pásalo a una persona con ##HUMANO##.\n");
        } else {
            sb.append("- Número desde el que escribe el cliente: +").append(digitos(telefonoWhatsapp))
                    .append(". Si le preguntas por su teléfono, puede usar este mismo (si dice que sí, usa ")
                    .append("\"telefonoDeWhatsapp\":true; si da otro, escríbelo en \"telefono\").\n");
        }
        Optional<DatosConocidos> previos = leerConocidos(telefonoWhatsapp);
        if (previos.isPresent()) {
            DatosConocidos d = previos.get();
            // R35: el nombre ya no se le muestra a la IA: la identidad la pregunta el sistema en cada pedido.
            sb.append("- Este número ya hizo un pedido antes. Dio el correo ").append(d.correoEnmascarado());
            if (!d.direccionParcial().isEmpty()) {
                sb.append(" y una dirección que empieza con «").append(d.direccionParcial()).append("»");
            }
            sb.append(". Esto es SOLO para la fase de datos (después de confirmar su carrito): antes no lo menciones ni digas «ya tengo tu "
                    + "nombre». Los datos completos los tiene el sistema, tú solo ves esto. Pregúntale si quiere usar los mismos "
                    + "(\"¿Sigues usando el correo ").append(d.correoEnmascarado()).append("?\"); si dice que sí, en la marca "
                    + "pon \"usarDatosPrevios\":true y deja vacío el campo que va a reutilizar (\"correo\" y, si quiere la "
                    + "misma dirección, \"direccion\"). Si dice que no, pídele el dato nuevo completo. Nunca los des por "
                    + "buenos sin su respuesta.\n");
        } else {
            sb.append("- Este número no nos ha dado datos antes: pídeselos todos.\n");
        }
        return sb.toString();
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
