package com.ventas.key.hexagonal.whatsapp.aplicacion.servicio;

import com.ventas.key.hexagonal.whatsapp.dominio.excepcion.ConversacionNoEncontradaException;
import com.ventas.key.hexagonal.whatsapp.dominio.excepcion.EnvioRechazadoException;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ClienteWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.EstadoMensaje;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MensajeWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.OrigenMensaje;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.HorarioDeAtencion;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.Pagina;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PendientesDeAtencion;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PlantillaWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ResumenDeConversacion;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.VentanaDe24Horas;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada.AdministrarConversacionesWhatsappCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.BorradoresDePedidoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.ClientesWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.HorarioDeAtencionPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.MensajesWhatsappPort;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Lo que hace una persona desde la pantalla (reglas R4 y R10 de {@code whatsapp/README.md}).
 *
 * <p>[Hexagonal: Application Service] [Clean: Use Case Interactor]</p>
 */
public class AdministrarConversacionesService implements AdministrarConversacionesWhatsappCasoUso {

    private static final int MAX_SIZE = 100;

    private final ClientesWhatsappPort clientes;
    private final MensajesWhatsappPort mensajes;
    private final EnvioConVentanaService envio;
    private final Clock reloj;
    private final Duration pausaDelBot;
    /** Para descartar el resumen de un pedido cuando una persona toma o contesta la conversación (hallazgo I5); puede ser null. */
    private final BorradoresDePedidoPort borradores;
    /** El mismo horario que usa el bot: dentro de él el icono avisa; fuera solo llega el correo (R26). */
    private final HorarioDeAtencionPort horario;
    /** Para la pantalla «Ventas en curso del bot»; puede ser null. */
    private com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.VentasEnCursoPort ventasEnCurso;

    public AdministrarConversacionesService conVentasEnCurso(com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.VentasEnCursoPort ventas) {
        this.ventasEnCurso = ventas;
        return this;
    }

    @Override
    public java.util.List<com.ventas.key.hexagonal.whatsapp.dominio.modelo.VentaEnCursoDeCliente> ventasEnCurso() {
        return ventasEnCurso == null ? java.util.List.of() : ventasEnCurso.todas();
    }

    public AdministrarConversacionesService(ClientesWhatsappPort clientes, MensajesWhatsappPort mensajes,
                                            EnvioConVentanaService envio, Clock reloj, Duration pausaDelBot,
                                            BorradoresDePedidoPort borradores, HorarioDeAtencionPort horario) {
        this.clientes = clientes;
        this.mensajes = mensajes;
        this.envio = envio;
        this.reloj = reloj;
        this.pausaDelBot = pausaDelBot;
        this.borradores = borradores;
        this.horario = horario;
    }

    @Override
    public Pagina<ResumenDeConversacion> listar(int pagina, int size) {
        Instant ahora = reloj.instant();
        return clientes.listar(Math.max(pagina, 0), limitar(size)).mapear(c -> resumen(c, ahora));
    }

    @Override
    public PendientesDeAtencion pendientes() {
        boolean dentro = true;   // sin horario configurado se trata como abierto (igual que el bot)
        try {
            var h = horario == null ? java.util.Optional.<HorarioDeAtencion>empty() : horario.actual();
            dentro = h.isEmpty() || h.get().abiertoEn(reloj.instant());
        } catch (RuntimeException e) {
            // si no se puede leer el horario, se avisa (es preferible un aviso de más que perder una conversación)
        }
        return new PendientesDeAtencion(clientes.contarQueRequierenAtencion(), dentro);
    }

    @Override
    public ResumenDeConversacion conversacionPorTelefono(String telefono) {
        String digitos = telefono == null ? "" : telefono.replaceAll("\\D", "");
        if (digitos.length() < 8 || digitos.length() > 20) {
            throw new ConversacionNoEncontradaException(0);
        }
        return resumen(clientes.porTelefono(digitos).orElseThrow(() -> new ConversacionNoEncontradaException(0)), reloj.instant());
    }

    @Override
    public ResumenDeConversacion conversacion(long clienteId) {
        return resumen(cliente(clienteId), reloj.instant());
    }

    @Override
    public Pagina<MensajeWhatsapp> mensajes(long clienteId, int pagina, int size) {
        cliente(clienteId);
        return mensajes.historial(clienteId, Math.max(pagina, 0), limitar(size));
    }

    @Override
    public MensajeWhatsapp responder(long clienteId, String texto) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("Escribe un mensaje");
        }
        MensajeWhatsapp registro = envio.enviarTexto(clienteId, OrigenMensaje.PERSONA, texto);
        return alTerminar(clienteId, registro);
    }

    @Override
    public MensajeWhatsapp enviarPlantilla(long clienteId, PlantillaWhatsapp plantilla) {
        MensajeWhatsapp registro = envio.enviarPlantilla(clienteId, OrigenMensaje.PERSONA, plantilla);
        return alTerminar(clienteId, registro);
    }

    @Override
    public ResumenDeConversacion tomar(long clienteId) {
        cliente(clienteId);
        descartarResumen(clienteId);
        clientes.tomarConversacion(clienteId, reloj.instant());
        return conversacion(clienteId);
    }

    @Override
    public ResumenDeConversacion devolverAlBot(long clienteId) {
        cliente(clienteId);
        clientes.reanudarBot(clienteId);
        clientes.marcarAtencion(clienteId, false);
        return conversacion(clienteId);
    }

    @Override
    public ResumenDeConversacion marcarAtendida(long clienteId) {
        cliente(clienteId);
        clientes.marcarAtencion(clienteId, false);
        return conversacion(clienteId);
    }

    /** Si salió, el bot se aparta (R10) y ya no hace falta la marca; si no salió, el historial ya trae el motivo. */
    private MensajeWhatsapp alTerminar(long clienteId, MensajeWhatsapp registro) {
        if (registro.estado() == EstadoMensaje.ENVIADO) {
            // I5: aunque el bot reanude después, un resumen que quedó esperando ya no vale: una persona entró a la conversación.
            descartarResumen(clienteId);
            clientes.pausarBot(clienteId, reloj.instant());
            clientes.marcarAtencion(clienteId, false);
            return registro;
        }
        throw new EnvioRechazadoException(registro);
    }

    private void descartarResumen(long clienteId) {
        if (borradores != null) {
            borradores.descartar(clienteId);
        }
    }

    private ResumenDeConversacion resumen(ClienteWhatsapp c, Instant ahora) {
        boolean abierta = c.ventanaAbierta(ahora);
        return new ResumenDeConversacion(c, c.botPausado(ahora, pausaDelBot), abierta,
                abierta ? VentanaDe24Horas.cierraEn(c.ultimoEntranteAt()) : null,
                mensajes.contarSinResponder(c.id()));
    }

    private ClienteWhatsapp cliente(long id) {
        return clientes.porId(id).orElseThrow(() -> new ConversacionNoEncontradaException(id));
    }

    private static int limitar(int size) {
        return size <= 0 ? 30 : Math.min(size, MAX_SIZE);
    }
}
