package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.pedido;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.EstadoDeCompraPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/**
 * El estado de la compra en la tabla {@code whatsapp_estado_compra} (una fila por conversación y clave; migración
 * {@code migration_whatsapp_estado_compra.sql}). Los valores se guardan como JSON. Fechas en UTC.
 *
 * <p>Nunca tira la conversación: si la tabla no existe o el JSON no se puede leer, se loguea y se comporta como «no hay estado»
 * (igual que antes de que existiera, cuando vivía en memoria).</p>
 *
 * <p>[Hexagonal: Driven Adapter] [Clean: Gateway]</p>
 */
@Component
public class EstadoDeCompraJdbcAdapter implements EstadoDeCompraPort {

    private static final Logger log = LoggerFactory.getLogger(EstadoDeCompraJdbcAdapter.class);

    private final JdbcTemplate jdbc;
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    public EstadoDeCompraJdbcAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public <T> Optional<T> leer(long clienteId, String clave, Class<T> tipo) {
        try {
            List<String> filas = jdbc.query("SELECT valor FROM whatsapp_estado_compra WHERE cliente_id = ? AND clave = ?",
                    (rs, n) -> rs.getString(1), clienteId, clave);
            if (filas.isEmpty() || filas.get(0) == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(json.readValue(filas.get(0), tipo));
        } catch (Exception e) {
            log.warn("WhatsApp cliente {}: no se pudo leer el estado «{}» ({})", clienteId, clave, e.toString());
            return Optional.empty();
        }
    }

    @Override
    public void guardar(long clienteId, String clave, Object valor, Instant ahora) {
        try {
            String texto = json.writeValueAsString(valor);
            Timestamp t = Timestamp.valueOf(LocalDateTime.ofInstant(ahora, ZoneOffset.UTC));
            int cambiadas = jdbc.update("UPDATE whatsapp_estado_compra SET valor = ?, actualizado_at = ? WHERE cliente_id = ? AND clave = ?",
                    texto, t, clienteId, clave);
            if (cambiadas == 0) {
                jdbc.update("INSERT INTO whatsapp_estado_compra (cliente_id, clave, valor, actualizado_at) VALUES (?, ?, ?, ?)",
                        clienteId, clave, texto, t);
            }
        } catch (Exception e) {
            log.warn("WhatsApp cliente {}: no se pudo guardar el estado «{}» ({})", clienteId, clave, e.toString());
        }
    }

    @Override
    public void borrar(long clienteId, String clave) {
        try {
            jdbc.update("DELETE FROM whatsapp_estado_compra WHERE cliente_id = ? AND clave = ?", clienteId, clave);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo borrar el estado «{}» ({})", clienteId, clave, e.toString());
        }
    }

    @Override
    public void borrarTodo(long clienteId) {
        try {
            jdbc.update("DELETE FROM whatsapp_estado_compra WHERE cliente_id = ?", clienteId);
        } catch (RuntimeException e) {
            log.warn("WhatsApp cliente {}: no se pudo borrar su estado de compra ({})", clienteId, e.toString());
        }
    }

    @Override
    public int borrarSinMovimientoDesde(Instant limite) {
        return jdbc.update("DELETE FROM whatsapp_estado_compra WHERE actualizado_at < ?",
                Timestamp.valueOf(LocalDateTime.ofInstant(limite, ZoneOffset.UTC)));
    }
}
