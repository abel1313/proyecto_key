package com.ventas.key.hexagonal.whatsapp.infraestructura.salida.pedido;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.LineaEnCurso;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.VentasEnCursoPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * La venta en curso del bot en la tabla {@code whatsapp_venta_en_curso} (una fila por conversación y artículo; migración
 * {@code migration_whatsapp_venta_en_curso.sql}). Fechas en UTC como el resto de las tablas de WhatsApp. No toca stock.
 *
 * <p>[Hexagonal: Driven Adapter] [Clean: Gateway]</p>
 */
@Component
public class VentasEnCursoJdbcAdapter implements VentasEnCursoPort {

    private final JdbcTemplate jdbc;

    public VentasEnCursoJdbcAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<LineaEnCurso> lineas(long clienteId) {
        return jdbc.query("SELECT variante_id, cantidad FROM whatsapp_venta_en_curso WHERE cliente_id = ? ORDER BY id",
                (rs, n) -> new LineaEnCurso(rs.getInt(1), rs.getInt(2)), clienteId);
    }

    @Override
    public void guardarLinea(long clienteId, int articuloId, int cantidad, Instant ahora) {
        Timestamp t = Timestamp.valueOf(LocalDateTime.ofInstant(ahora, ZoneOffset.UTC));
        int cambiadas = jdbc.update("UPDATE whatsapp_venta_en_curso SET cantidad = ?, actualizado_at = ? WHERE cliente_id = ? AND variante_id = ?",
                cantidad, t, clienteId, articuloId);
        if (cambiadas == 0) {
            jdbc.update("INSERT INTO whatsapp_venta_en_curso (cliente_id, variante_id, cantidad, creado_at, actualizado_at) VALUES (?, ?, ?, ?, ?)",
                    clienteId, articuloId, cantidad, t, t);
        }
    }

    @Override
    public int borrarSinMovimientoDesde(Instant limite) {
        return jdbc.update("DELETE FROM whatsapp_venta_en_curso WHERE actualizado_at < ?",
                Timestamp.valueOf(LocalDateTime.ofInstant(limite, ZoneOffset.UTC)));
    }

    @Override
    public List<com.ventas.key.hexagonal.whatsapp.dominio.modelo.VentaEnCursoDeCliente> todas() {
        record Fila(long clienteId, String telefono, String nombre, int articuloId, String articulo, int cantidad, Timestamp movido) {
        }
        List<Fila> filas = jdbc.query("""
                SELECT e.cliente_id, c.telefono, c.nombre, e.variante_id,
                       TRIM(CONCAT_WS(' ', p.nombre, v.talla, v.color)) AS articulo, e.cantidad, e.actualizado_at
                FROM whatsapp_venta_en_curso e
                JOIN whatsapp_cliente c ON c.id = e.cliente_id
                LEFT JOIN variantes v ON v.id = e.variante_id
                LEFT JOIN producto p ON p.id = v.producto_id
                ORDER BY e.actualizado_at DESC, e.id
                """, (rs, n) -> new Fila(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getString(5), rs.getInt(6), rs.getTimestamp(7)));
        java.util.Map<Long, List<Fila>> porCliente = new java.util.LinkedHashMap<>();
        for (Fila f : filas) {
            porCliente.computeIfAbsent(f.clienteId(), k -> new java.util.ArrayList<>()).add(f);
        }
        List<com.ventas.key.hexagonal.whatsapp.dominio.modelo.VentaEnCursoDeCliente> r = new java.util.ArrayList<>();
        for (List<Fila> grupo : porCliente.values()) {
            Fila primera = grupo.get(0);
            Instant ultimo = grupo.stream().map(g -> g.movido().toLocalDateTime().toInstant(ZoneOffset.UTC)).max(Instant::compareTo).orElse(null);
            r.add(new com.ventas.key.hexagonal.whatsapp.dominio.modelo.VentaEnCursoDeCliente(primera.clienteId(), primera.telefono(), primera.nombre(),
                    grupo.stream().map(g -> new com.ventas.key.hexagonal.whatsapp.dominio.modelo.VentaEnCursoDeCliente.Linea(g.articuloId(),
                            g.articulo() == null || g.articulo().isBlank() ? "(artículo que ya no existe)" : g.articulo(), g.cantidad())).toList(),
                    ultimo));
        }
        r.sort(java.util.Comparator.comparing(com.ventas.key.hexagonal.whatsapp.dominio.modelo.VentaEnCursoDeCliente::actualizadoEn,
                java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())));
        return r;
    }

    @Override
    public void quitarLinea(long clienteId, int articuloId) {
        jdbc.update("DELETE FROM whatsapp_venta_en_curso WHERE cliente_id = ? AND variante_id = ?", clienteId, articuloId);
    }

    @Override
    public void vaciar(long clienteId) {
        jdbc.update("DELETE FROM whatsapp_venta_en_curso WHERE cliente_id = ?", clienteId);
    }
}
