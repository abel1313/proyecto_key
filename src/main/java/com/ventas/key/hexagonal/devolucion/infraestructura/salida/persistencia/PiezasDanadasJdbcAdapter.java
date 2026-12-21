package com.ventas.key.hexagonal.devolucion.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.devolucion.dominio.modelo.PiezaDanada;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.PiezasDanadasPort;
import com.ventas.key.hexagonal.preciocantidad.infraestructura.salida.persistencia.TablasDisponibles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/** [Hexagonal: Driven Adapter] Tabla {@code pieza_danada} (migración #30, {@code migration_devolucion_parcial.sql}). */
@Component
public class PiezasDanadasJdbcAdapter implements PiezasDanadasPort {

    private static final String TABLA = "pieza_danada";

    private final JdbcTemplate jdbc;
    private final TablasDisponibles tablas;

    public PiezasDanadasJdbcAdapter(JdbcTemplate jdbc, TablasDisponibles tablas) {
        this.jdbc = jdbc;
        this.tablas = tablas;
    }

    @Override
    public boolean disponible() {
        return tablas.existe(TABLA);
    }

    @Override
    public void guardar(PiezaDanada pieza) {
        jdbc.update("INSERT INTO pieza_danada (pedido_id, variante_id, producto_id, cantidad, costo_unitario, perdida, nota, fecha, "
                        + "fecha_hora, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                pieza.pedidoId(), pieza.varianteId(), pieza.productoId(), pieza.cantidad(),
                pieza.costoUnitario() == null ? BigDecimal.ZERO : pieza.costoUnitario(), pieza.perdida(), pieza.nota(),
                Date.valueOf(pieza.fechaHora().toLocalDate()), Timestamp.valueOf(pieza.fechaHora()), pieza.usuarioId());
    }

    @Override
    public Map<LocalDate, BigDecimal> perdidaPorDia(LocalDate desde, LocalDate hasta) {
        Map<LocalDate, BigDecimal> perdidaPorDia = new TreeMap<>();
        jdbc.query("SELECT fecha, COALESCE(SUM(perdida), 0) AS perdida FROM pieza_danada WHERE fecha BETWEEN ? AND ? GROUP BY fecha",
                renglon -> {
                    perdidaPorDia.put(renglon.getDate("fecha").toLocalDate(), renglon.getBigDecimal("perdida"));
                },
                Date.valueOf(desde), Date.valueOf(hasta));
        return perdidaPorDia;
    }
}
