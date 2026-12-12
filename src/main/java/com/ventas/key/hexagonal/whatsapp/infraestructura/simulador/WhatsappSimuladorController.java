package com.ventas.key.hexagonal.whatsapp.infraestructura.simulador;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ArticuloParaPedido;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ClienteWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.DireccionMensaje;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MensajeEntrante;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.MensajeWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.TrazaDeTurno;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.entrada.RecibirMensajeWhatsappCasoUso;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.CatalogoParaPedidoPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.ClientesWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.MensajesWhatsappPort;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import com.ventas.key.mis.productos.repository.IVarianteRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Simulador del bot para QA: escribe como si fuera un cliente (con un número ficticio 5215500000xxx) y devuelve lo que el bot contestó,
 * sin pasar por Meta. Corre el flujo REAL (IA, carrito, resumen, Apartado), así que los pedidos y el stock cambian de verdad en la base.
 * Solo existe con {@code whatsapp.simulador.habilitado=true}; lo protege la regla {@code /v1/whatsapp/**} (admin).
 *
 * <p>[Hexagonal: Driving Adapter]</p>
 */
@RestController
@RequestMapping("/v1/whatsapp/simulador")
@ConditionalOnProperty(name = "whatsapp.simulador.habilitado", havingValue = "true")
public class WhatsappSimuladorController {

    public record MensajeSimulado(String telefono, String texto, String nombre) {
    }

    private final RecibirMensajeWhatsappCasoUso recibir;
    private final ClientesWhatsappPort clientes;
    private final MensajesWhatsappPort mensajes;
    private final CatalogoParaPedidoPort catalogo;
    private final IVarianteRepository variantes;

    public WhatsappSimuladorController(RecibirMensajeWhatsappCasoUso recibir, ClientesWhatsappPort clientes,
                                       MensajesWhatsappPort mensajes, CatalogoParaPedidoPort catalogo, IVarianteRepository variantes) {
        this.recibir = recibir;
        this.clientes = clientes;
        this.mensajes = mensajes;
        this.catalogo = catalogo;
        this.variantes = variantes;
    }

    /** El cliente ficticio escribe; la respuesta trae lo que el bot mandó (puede ser más de un mensaje o una foto) y el estado de la conversación. */
    @PostMapping("/mensaje")
    public ResponseEntity<?> mensaje(@RequestBody MensajeSimulado cuerpo) {
        if (cuerpo == null || cuerpo.telefono() == null || cuerpo.texto() == null || cuerpo.texto().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Falta telefono o texto"));
        }
        if (!NumerosSimulados.esSimulado(cuerpo.telefono())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "El teléfono debe ser ficticio: 5215500000NNN (10 dígitos que empiezan con 5500000)"));
        }
        String waId = "sim-in-" + UUID.randomUUID();
        // La traza dice quién escribió la respuesta (el SISTEMA con reglas fijas o la IA) y qué filtros la tocaron. Solo vive en este turno.
        TrazaDeTurno.iniciar();
        long entradaAntes = com.ventas.key.mis.productos.chatbot.ChatbotBase.TOKENS_ENTRADA.sum();
        long salidaAntes = com.ventas.key.mis.productos.chatbot.ChatbotBase.TOKENS_SALIDA.sum();
        long llamadasAntes = com.ventas.key.mis.productos.chatbot.ChatbotBase.LLAMADAS_IA.sum();
        long enMemoriaAntes = com.ventas.key.mis.productos.chatbot.ChatbotBase.TOKENS_EN_MEMORIA.sum();
        List<String> traza;
        try {
            recibir.recibir(new MensajeEntrante(waId, cuerpo.telefono().replaceAll("\\D", ""), cuerpo.nombre() == null ? "Cliente de prueba" : cuerpo.nombre(),
                    "text", cuerpo.texto(), Instant.now()));
        } finally {
            traza = TrazaDeTurno.terminar();
        }
        String quien = TrazaDeTurno.quien(traza);
        ClienteWhatsapp cliente = clientes.porTelefono(cuerpo.telefono().replaceAll("\\D", "")).orElse(null);
        if (cliente == null) {
            return ResponseEntity.ok(Map.of("respuestas", List.of(), "aviso", "No se creó la conversación"));
        }
        List<MensajeWhatsapp> ultimos = mensajes.ultimos(cliente.id(), 60);
        int desde = 0;
        for (int i = 0; i < ultimos.size(); i++) {
            if (waId.equals(ultimos.get(i).waMessageId())) {
                desde = i + 1;
            }
        }
        List<Map<String, Object>> respuestas = new ArrayList<>();
        for (MensajeWhatsapp m : ultimos.subList(desde, ultimos.size())) {
            if (m.direccion() == DireccionMensaje.SALIENTE) {
                Map<String, Object> r = new java.util.LinkedHashMap<>();
                r.put("origen", m.origen());
                r.put("quien", quien);
                r.put("tipo", m.tipo());
                r.put("texto", m.contenido());
                r.put("estado", m.estado());
                r.put("motivo", m.motivo());
                respuestas.add(r);
            }
        }
        ClienteWhatsapp actual = clientes.porId(cliente.id()).orElse(cliente);
        Map<String, Object> salida = new java.util.LinkedHashMap<>();
        salida.put("telefono", actual.telefono());
        salida.put("respuestas", respuestas);
        salida.put("quien", quien);
        salida.put("traza", traza);
        salida.put("requiereAtencion", actual.requiereAtencion());
        salida.put("atencionMotivo", actual.atencionMotivo());
        salida.put("botPausado", actual.botFijoHumano() || actual.pausaBotDesde() != null);
        // Lo que costó ESTE turno en la IA (diferencia de los contadores del pod; en QA solo escribe el simulador, así que sale exacto).
        long entrada = com.ventas.key.mis.productos.chatbot.ChatbotBase.TOKENS_ENTRADA.sum() - entradaAntes;
        long salidaIa = com.ventas.key.mis.productos.chatbot.ChatbotBase.TOKENS_SALIDA.sum() - salidaAntes;
        long enMemoria = com.ventas.key.mis.productos.chatbot.ChatbotBase.TOKENS_EN_MEMORIA.sum() - enMemoriaAntes;
        salida.put("tokens", Map.of("entrada", entrada, "salida", salidaIa, "total", entrada + salidaIa,
                "llamadasIa", com.ventas.key.mis.productos.chatbot.ChatbotBase.LLAMADAS_IA.sum() - llamadasAntes,
                "enMemoria", enMemoria, "sinMemoria", entrada - enMemoria));
        return ResponseEntity.ok(salida);
    }

    /** Artículos que el bot sí ofrece hoy (con stock, foto y habilitados): el material para armar el guion de cada compra. */
    @GetMapping("/catalogo")
    @Transactional(readOnly = true)
    public ResponseEntity<ResponseGeneric<ArticuloParaPedido>> catalogo(@RequestParam(required = false) String q,
                                                                         @RequestParam(defaultValue = "40") int max) {
        String filtro = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<ArticuloParaPedido> lista = variantes.ofrecidasParaBuscarPorNombre().stream()
                .map(v -> catalogo.articulo(v.getId()).orElse(null))
                .filter(a -> a != null && a.seOfrece())
                .filter(a -> filtro.isEmpty() || (a.nombre() != null && a.nombre().toLowerCase(Locale.ROOT).contains(filtro))
                        || (a.codigoBarras() != null && a.codigoBarras().contains(filtro)))
                .limit(Math.max(1, Math.min(max, 200)))
                .toList();
        return ResponseEntity.ok(new ResponseGeneric<>(lista));
    }
}
