package com.ventas.key.hexagonal.dineroporfecha.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.dineroporfecha.dominio.modelo.EntradaDeDinero;
import com.ventas.key.hexagonal.dineroporfecha.dominio.puerto.salida.MovimientosDeDineroPort;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * [Hexagonal: Driven Adapter] SQL de solo lectura del dinero que entra y sale (reglas D1 a D5 del README).
 *
 * <p>Todo el SQL es fijo de esta clase; las fechas y los ids del catálogo van como parámetros. Si el ambiente todavía no
 * tiene las tablas de {@code dinerodevuelto} (migración del dinero al cancelar), usa la consulta sin ellas: los pedidos
 * cancelados no cuentan (como antes) y no hay salidas.
 */
@Component
public class MovimientosDeDineroJdbcAdapter implements MovimientosDeDineroPort {

    /** Los mismos renglones de {@code pagos_y_meses} con los que se crea la venta al liquidar ({@code AbonoServiceImpl}). */
    private static final int PAGOS_EFECTIVO = 1;
    private static final int PAGOS_TARJETA = 2;
    private static final int PAGOS_TRANSFERENCIA = 62;

    private static final String SIN_FORMA = "'Sin forma de pago registrada'";

    /** D4: al cancelar el pedido quedó anotado qué pasó con su dinero (se regresó o quedó a favor). */
    private static final String DINERO_ANOTADO_AL_CANCELAR =
            "(EXISTS (SELECT 1 FROM salida_dinero s WHERE s.pedido_id = p.id AND s.motivo = 'CANCELACION') "
                    + "OR EXISTS (SELECT 1 FROM saldo_a_favor_movimiento f WHERE f.pedido_id = p.id AND f.tipo = 'CANCELACION'))";

    /** Ambiente sin las tablas de dinerodevuelto: ningún pedido cancelado tiene su dinero anotado. */
    private static final String SIN_DINERO_ANOTADO = "(1 = 0)";

    private static final String INICIO =
            "SELECT m.dia AS dia, m.forma AS forma, COUNT(*) AS movimientos, "
                    + "COALESCE(SUM(m.monto), 0) AS monto, COALESCE(SUM(m.comision), 0) AS comision FROM ("
                    // D1 y D3: ventas que no son de un pedido a crédito con abonos, por el día de la venta.
                    + "SELECT CAST(v.fecha_venta AS DATE) AS dia, COALESCE(tp.forma_pago, " + SIN_FORMA + ") AS forma, "
                    + "v.total_venta AS monto, "
                    + "v.total_venta * (COALESCE(tt.tarifa, 0) + COALESCE(it.iva, 0)) / 100.0 AS comision "
                    + "FROM ventas v "
                    + "LEFT JOIN pedidos p ON p.id = v.pedido_id "
                    + "LEFT JOIN pagos_y_meses pm ON pm.id = v.pagos_y_meses_id "
                    + "LEFT JOIN tipo_pago tp ON tp.id = pm.tipo_pago_id "
                    + "LEFT JOIN meses_intereses mi ON mi.id = pm.meses_intereses_id "
                    + "LEFT JOIN tarifa_terminal tt ON tt.id = mi.tarifa_id "
                    + "LEFT JOIN iva_terminal it ON it.id = mi.iva_id "
                    + "WHERE v.fecha_venta >= ? AND v.fecha_venta < ? "
                    + "AND (p.id IS NULL OR p.tipo_pedido NOT IN ('APARTADO', 'FIADO') "
                    + "OR NOT EXISTS (SELECT 1 FROM abono_pedido a0 WHERE a0.pedido_id = p.id)) "
                    + "AND (v.estado_venta <> 'Devuelta' OR ";

    private static final String ABONOS =
            ") UNION ALL "
                    // D2: abonos de Apartado e Ir pagando por su fecha de pago, sin los pagados con saldo a favor.
                    + "SELECT a.fecha_pago AS dia, COALESCE(tp.forma_pago, " + SIN_FORMA + ") AS forma, "
                    + "a.monto AS monto, 0.0 AS comision "
                    + "FROM abono_pedido a "
                    + "JOIN pedidos p ON p.id = a.pedido_id "
                    + "LEFT JOIN pagos_y_meses pm ON pm.id = "
                    + "CASE a.metodo_pago WHEN 'TRANSFERENCIA' THEN ? WHEN 'TARJETA' THEN ? ELSE ? END "
                    + "LEFT JOIN tipo_pago tp ON tp.id = pm.tipo_pago_id "
                    + "WHERE a.fecha_pago BETWEEN ? AND ? AND a.metodo_pago <> 'SALDO_A_FAVOR' "
                    + "AND p.tipo_pedido IN ('APARTADO', 'FIADO') "
                    + "AND (UPPER(COALESCE(p.estado_pedido, '')) <> 'CANCELADO' OR ";

    private static final String FIN = ")) m GROUP BY m.dia, m.forma";

    private static final String ENTRADAS =
            INICIO + DINERO_ANOTADO_AL_CANCELAR + ABONOS + DINERO_ANOTADO_AL_CANCELAR + FIN;

    private static final String ENTRADAS_SIN_TABLAS_DE_DINERO_DEVUELTO =
            INICIO + SIN_DINERO_ANOTADO + ABONOS + SIN_DINERO_ANOTADO + FIN;

    /** D5: el dinero que se le regresó al cliente, por el día en que salió. */
    private static final String SALIDAS =
            "SELECT s.fecha AS dia, COALESCE(SUM(s.monto), 0) AS monto FROM salida_dinero s "
                    + "WHERE s.fecha BETWEEN ? AND ? GROUP BY s.fecha";

    private final JdbcTemplate jdbc;

    public MovimientosDeDineroJdbcAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntradaDeDinero> entradas(LocalDate desde, LocalDate hasta) {
        try {
            return entradasCon(ENTRADAS, desde, hasta);
        } catch (BadSqlGrammarException faltanTablasDeDineroDevuelto) {
            return entradasCon(ENTRADAS_SIN_TABLAS_DE_DINERO_DEVUELTO, desde, hasta);
        }
    }

    private List<EntradaDeDinero> entradasCon(String consulta, LocalDate desde, LocalDate hasta) {
        return jdbc.query(consulta,
                (rs, fila) -> new EntradaDeDinero(rs.getDate("dia").toLocalDate(), rs.getString("forma"),
                        rs.getInt("movimientos"), dinero(rs.getBigDecimal("monto")), dinero(rs.getBigDecimal("comision"))),
                Timestamp.valueOf(desde.atStartOfDay()), Timestamp.valueOf(hasta.plusDays(1).atStartOfDay()),
                PAGOS_TRANSFERENCIA, PAGOS_TARJETA, PAGOS_EFECTIVO,
                Date.valueOf(desde), Date.valueOf(hasta));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<LocalDate, BigDecimal> salidas(LocalDate desde, LocalDate hasta) {
        Map<LocalDate, BigDecimal> salidasPorDia = new TreeMap<>();
        try {
            jdbc.query(SALIDAS,
                    rs -> {
                        salidasPorDia.put(rs.getDate("dia").toLocalDate(), dinero(rs.getBigDecimal("monto")));
                    },
                    Date.valueOf(desde), Date.valueOf(hasta));
        } catch (BadSqlGrammarException faltaLaTablaDeSalidas) {
            return Map.of();
        }
        return salidasPorDia;
    }

    private static BigDecimal dinero(BigDecimal monto) {
        return monto == null ? BigDecimal.ZERO : monto;
    }
}
