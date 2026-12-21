package com.ventas.key.hexagonal.dinerodevuelto.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.SalidaDeDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SalidasDeDineroPort;
import com.ventas.key.hexagonal.preciocantidad.infraestructura.salida.persistencia.TablasDisponibles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;

/** [Hexagonal: Driven Adapter] Tabla {@code salida_dinero} con JDBC (migración {@code migration_dinero_al_cancelar.sql}). */
@Component
public class SalidasDeDineroJdbcAdapter implements SalidasDeDineroPort {

    private static final String TABLA = "salida_dinero";

    private final JdbcTemplate jdbc;
    private final TablasDisponibles tablas;

    public SalidasDeDineroJdbcAdapter(JdbcTemplate jdbc, TablasDisponibles tablas) {
        this.jdbc = jdbc;
        this.tablas = tablas;
    }

    @Override
    public boolean disponible() {
        return tablas.existe(TABLA);
    }

    @Override
    public void guardar(SalidaDeDinero salida) {
        jdbc.update("INSERT INTO salida_dinero (fecha, fecha_hora, monto, pedido_id, motivo, usuario_id) VALUES (?, ?, ?, ?, ?, ?)",
                java.sql.Date.valueOf(salida.fechaHora().toLocalDate()), Timestamp.valueOf(salida.fechaHora()), salida.monto(),
                salida.pedidoId(), salida.motivo(), salida.usuarioId());
    }

    @Override
    public boolean hayDelPedido(int pedidoId) {
        // Solo la de la cancelación: el dinero de más que se regresó antes (R-E1) no quita lo que se puede transferir.
        Integer cuantas = jdbc.queryForObject("SELECT COUNT(*) FROM salida_dinero WHERE pedido_id = ? AND motivo = ?", Integer.class,
                pedidoId, SalidaDeDinero.MOTIVO_CANCELACION);
        return cuantas != null && cuantas > 0;
    }

    @Override
    public BigDecimal montoDelPedido(int pedidoId, String motivo) {
        BigDecimal suma = jdbc.queryForObject("SELECT COALESCE(SUM(monto), 0) FROM salida_dinero WHERE pedido_id = ? AND motivo = ?",
                BigDecimal.class, pedidoId, motivo);
        return suma == null ? BigDecimal.ZERO : suma;
    }

    @Override
    public List<SalidaDeDinero> entre(LocalDate desde, LocalDate hasta) {
        return jdbc.query("SELECT monto, pedido_id, motivo, fecha_hora, usuario_id FROM salida_dinero "
                        + "WHERE fecha BETWEEN ? AND ? ORDER BY fecha_hora DESC, id DESC LIMIT 500",
                (fila, numero) -> new SalidaDeDinero(fila.getBigDecimal("monto"), fila.getInt("pedido_id"), fila.getString("motivo"),
                        fila.getTimestamp("fecha_hora").toLocalDateTime(), fila.getObject("usuario_id", Integer.class)),
                java.sql.Date.valueOf(desde), java.sql.Date.valueOf(hasta));
    }
}
