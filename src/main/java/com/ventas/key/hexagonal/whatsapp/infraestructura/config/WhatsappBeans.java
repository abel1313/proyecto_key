package com.ventas.key.hexagonal.whatsapp.infraestructura.config;

import com.ventas.key.hexagonal.whatsapp.aplicacion.servicio.AdministrarConversacionesService;
import com.ventas.key.hexagonal.whatsapp.aplicacion.servicio.EnvioConVentanaService;
import com.ventas.key.hexagonal.whatsapp.aplicacion.servicio.PedidoPorWhatsappService;
import com.ventas.key.hexagonal.whatsapp.aplicacion.servicio.RecibirMensajeWhatsappService;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada.AdministrarConversacionesWhatsappCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada.PedidoPorWhatsappCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada.RecibirMensajeWhatsappCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.AvisoAlAdministradorPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.BorradoresDePedidoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CatalogoParaPedidoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CerebroWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.ClientesWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.ControlDeAbusoWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.DatosConocidosPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.EnvioWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.HorarioDeAtencionPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.LugaresDeEntregaPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.MensajesWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.NotificacionesDePedidoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CampanaParaElBotPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.FotosDeArticuloPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.PedidosApartadoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.VentasEnCursoPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.Executor;

/** Arma los casos de uso de WhatsApp con sus adaptadores. Los servicios son Java puro. */
@Configuration
public class WhatsappBeans {

    // Su propio reloj, en UTC: la ventana de 24 h se compara con la hora de Meta (Instant), sin zonas.
    private static final Clock RELOJ = Clock.systemUTC();

    /**
     * Procesa el webhook fuera del hilo de la petición. Pool chico y cola corta: si se llena, el
     * webhook responde 503 y Meta reintenta (ver {@code WhatsappProcesador}); nunca se pierde un mensaje.
     */
    @Bean("whatsappExecutor")
    public Executor whatsappExecutor() {
        ThreadPoolTaskExecutor ejecutor = new ThreadPoolTaskExecutor();
        ejecutor.setCorePoolSize(2);
        ejecutor.setMaxPoolSize(4);
        ejecutor.setQueueCapacity(100);
        ejecutor.setThreadNamePrefix("whatsapp-");
        // Política por defecto (rechazar): el controlador lo convierte en 503.
        ejecutor.initialize();
        return ejecutor;
    }

    @Bean
    public EnvioConVentanaService envioConVentanaService(
            ClientesWhatsappPort clientes, MensajesWhatsappPort mensajes, EnvioWhatsappPort envio,
            @Value("${whatsapp.cloud.metodo-pago-activo:false}") boolean metodoDePagoActivo,
            @Value("${whatsapp.etiqueta-ambiente:}") String etiquetaAmbiente) {
        return new EnvioConVentanaService(clientes, mensajes, envio, RELOJ, metodoDePagoActivo, etiquetaAmbiente);
    }

    @Bean
    public RecibirMensajeWhatsappCasoUso recibirMensajeWhatsappCasoUso(
            ClientesWhatsappPort clientes, MensajesWhatsappPort mensajes, CerebroWhatsappPort cerebro,
            ControlDeAbusoWhatsappPort abuso, EnvioConVentanaService envio,
            HorarioDeAtencionPort horario, AvisoAlAdministradorPort aviso, PedidoPorWhatsappCasoUso pedidos,
            CampanaParaElBotPort campana, FotosDeArticuloPort fotos,
            @Value("${whatsapp.bot.pausa-minutos:5}") long pausaMinutos,
            @Value("${whatsapp.bot.campana-ventana-minutos:360}") long campanaVentanaMinutos,
            @Value("${whatsapp.bot.pedidos-habilitado:false}") boolean pedidosHabilitado,
            @Value("${whatsapp.bot.numeros-de-prueba:}") String numerosDePrueba,
            @Value("${whatsapp.simulador.habilitado:false}") boolean simuladorHabilitado,
            @Value("${whatsapp.bot.ahorro.saludo-fijo:false}") boolean saludoFijo,
            @Value("${whatsapp.bot.ahorro.sin-sentido-fijo:false}") boolean sinSentidoFijo,
            @Value("${whatsapp.bot.ahorro.repetido-fijo:false}") boolean repetidoFijo,
            @Value("${whatsapp.bot.ahorro.repetido-minutos:10}") long repetidoMinutos) {
        // R31: lista de números (separados por coma) que el bot atiende mientras el WhatsApp es de prueba; vacía = todos.
        java.util.Set<String> prueba = new java.util.HashSet<>();
        for (String n : numerosDePrueba.split(",")) {
            String diez = com.ventas.key.hexagonal.whatsapp.dominio.modelo.Telefonos.diezDigitos(n.trim());
            if (diez != null) {
                prueba.add(diez);
            }
        }
        // R16: con el interruptor apagado (lo normal hasta probarlo en QA) el bot no toma pedidos y ni lo menciona.
        RecibirMensajeWhatsappService servicio = new RecibirMensajeWhatsappService(clientes, mensajes, cerebro, abuso, envio, RELOJ,
                Duration.ofMinutes(pausaMinutos), horario, aviso, pedidosHabilitado ? pedidos : null, campana, pedidosHabilitado, fotos,
                Duration.ofMinutes(Math.max(1, campanaVentanaMinutos)), prueba);
        servicio.conSaludoFijo(saludoFijo);
        servicio.conSinSentidoFijo(sinSentidoFijo);
        servicio.conRepetidoFijo(repetidoFijo, Duration.ofMinutes(repetidoMinutos));
        if (simuladorHabilitado) {
            // Solo QA (whatsapp.simulador.habilitado): los números ficticios 5215500000xxx pasan siempre el filtro de prueba.
            servicio.conNumerosSiempreAtendidos(com.ventas.key.hexagonal.whatsapp.infraestructura.simulador.NumerosSimulados::esSimulado);
        }
        return servicio;
    }

    /** El resumen espera el «sí» del cliente {@code whatsapp.bot.pedido-vigencia-minutos} minutos (30 por defecto). */
    @Bean
    public PedidoPorWhatsappCasoUso pedidoPorWhatsappCasoUso(
            CatalogoParaPedidoPort catalogo, LugaresDeEntregaPort lugares, BorradoresDePedidoPort borradores,
            VentasEnCursoPort ventasEnCurso, PedidosApartadoPort pedidos, DatosConocidosPort conocidos, NotificacionesDePedidoPort notificaciones,
            HorarioDeAtencionPort horario, CampanaParaElBotPort campanaParaPrecios, ClientesWhatsappPort clientesParaPrecios,
            com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.EstadoDeCompraPort estado,
            org.springframework.beans.factory.ObjectProvider<com.ventas.key.hexagonal.preciocantidad.dominio.puerto.entrada.CalcularPreciosPorCantidadCasoUso> precioCantidad,
            com.ventas.key.mis.productos.repository.IVarianteRepository variantesParaGrupos,
            @Value("${whatsapp.bot.pedido-vigencia-minutos:30}") long vigenciaMinutos,
            @Value("${whatsapp.bot.max-apartados-abiertos:3}") int maxApartadosAbiertos,
            @Value("${whatsapp.bot.transferencia.banco:}") String banco,
            @Value("${whatsapp.bot.transferencia.titular:}") String titular,
            @Value("${whatsapp.bot.transferencia.clabe:}") String clabe,
            @Value("${whatsapp.bot.transferencia.cuenta:}") String cuenta) {
        // max-apartados-abiertos: 3 por decisión del dueño (2026-11-28); 0 = sin tope.
        PedidoPorWhatsappService servicio = new PedidoPorWhatsappService(catalogo, lugares, borradores, ventasEnCurso, pedidos, conocidos,
                notificaciones, RELOJ, Duration.ofMinutes(vigenciaMinutos), horario, Math.max(0, maxApartadosAbiertos),
                datosDeTransferencia(banco, titular, clabe, cuenta), estado);
        servicio.conPreciosDeCampana(new com.ventas.key.hexagonal.whatsapp.infraestructura.salida.campana.PreciosDeCampanaParaPedidoAdapter(
                campanaParaPrecios, clientesParaPrecios));
        // Precio por cantidad ya configurado (solo lectura): si ese dominio no está disponible, el bot muestra el precio de venta.
        precioCantidad.ifAvailable(calculo -> servicio.conPreciosPorCantidad(
                new com.ventas.key.hexagonal.whatsapp.infraestructura.salida.pedido.PreciosPorCantidadParaPedidoAdapter(calculo, variantesParaGrupos)));
        return servicio;
    }

    /** Los datos bancarios salen de variables de entorno del VPS (nunca del repositorio); sin CLABE ni cuenta no se muestra nada. */
    static String datosDeTransferencia(String banco, String titular, String clabe, String cuenta) {
        boolean hayClabe = clabe != null && !clabe.isBlank();
        boolean hayCuenta = cuenta != null && !cuenta.isBlank();
        if (!hayClabe && !hayCuenta) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (banco != null && !banco.isBlank()) {
            sb.append("Banco: ").append(banco.trim()).append('\n');
        }
        if (titular != null && !titular.isBlank()) {
            sb.append("A nombre de: ").append(titular.trim()).append('\n');
        }
        if (hayClabe) {
            sb.append("CLABE: ").append(clabe.trim()).append('\n');
        }
        if (hayCuenta) {
            sb.append("Cuenta: ").append(cuenta.trim()).append('\n');
        }
        return sb.toString().trim();
    }

    @Bean
    public AdministrarConversacionesWhatsappCasoUso administrarConversacionesWhatsappCasoUso(
            ClientesWhatsappPort clientes, MensajesWhatsappPort mensajes, EnvioConVentanaService envio,
            BorradoresDePedidoPort borradores, HorarioDeAtencionPort horario,
            com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.VentasEnCursoPort ventasEnCurso,
            @Value("${whatsapp.bot.pausa-minutos:5}") long pausaMinutos) {
        return new AdministrarConversacionesService(clientes, mensajes, envio, RELOJ, Duration.ofMinutes(pausaMinutos), borradores, horario)
                .conVentasEnCurso(ventasEnCurso);
    }
}
