package com.ventas.key.hexagonal.dineroporfecha.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.comisionterminal.infraestructura.salida.persistencia.ComisionDelCatalogoDePagos;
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

    /**
     * D6 (R-G2, 2026-12-18): si al contado le devolvieron piezas, su venta bajó, pero ese día sí entró lo que se cobró. Lo que se le
     * regresó o se le dejó a favor después se suma de vuelta aquí, y lo regresado sale como salida el día de la devolución.
     */
    private static final String DINERO_DE_MAS_DEL_PEDIDO =
            "COALESCE((SELECT SUM(sd.monto) FROM salida_dinero sd WHERE sd.pedido_id = p.id AND sd.motivo = 'DINERO_DE_MAS'), 0) "
                    + "+ COALESCE((SELECT SUM(sf.monto) FROM saldo_a_favor_movimiento sf WHERE sf.pedido_id = p.id AND sf.tipo = 'DINERO_DE_MAS'), 0)";

    /**
     * D8 (R12 de dinerodevuelto, 2026-12-20): lo que se pagó del contado con el saldo a favor no es dinero que entra ese día (ya
     * entró cuando el cliente pagó el pedido que se canceló). Se resta lo usado menos lo que regresó al saldo al anular.
     */
    private static final String SALDO_A_FAVOR_USADO_EN_EL_PEDIDO =
            " - COALESCE((SELECT SUM(-su.monto) FROM saldo_a_favor_movimiento su "
                    + "WHERE su.pedido_id = p.id AND su.tipo IN ('PAGO', 'PAGO_ANULADO')), 0)";

    /** Ambiente sin las tablas de dinerodevuelto: no hay dinero de más anotado. */
    private static final String SIN_DINERO_DE_MAS = "0";

    private static final String INICIO_HASTA_EL_MONTO =
            "SELECT m.dia AS dia, m.forma AS forma, COUNT(*) AS movimientos, "
                    + "COALESCE(SUM(m.monto), 0) AS monto, COALESCE(SUM(m.comision), 0) AS comision FROM ("
                    // D1 y D3: ventas de un pedido sin abonos, por el día de la venta. Con abonos, el dinero entró en ellos (D2 y D9).
                    + "SELECT CAST(v.fecha_venta AS DATE) AS dia, COALESCE(tp.forma_pago, " + SIN_FORMA + ") AS forma, "
                    + "v.total_venta + ";

    private static final String INICIO =
            " AS monto, "
                    + ComisionDelCatalogoDePagos.PESOS_DE_LA_VENTA_SQL + " AS comision "
                    + "FROM ventas v "
                    + "LEFT JOIN pedidos p ON p.id = v.pedido_id "
                    + "LEFT JOIN pagos_y_meses pm ON pm.id = v.pagos_y_meses_id "
                    + "LEFT JOIN tipo_pago tp ON tp.id = pm.tipo_pago_id "
                    + "LEFT JOIN meses_intereses mi ON mi.id = pm.meses_intereses_id "
                    + "LEFT JOIN tarifa_terminal tt ON tt.id = mi.tarifa_id "
                    + "LEFT JOIN iva_terminal it ON it.id = mi.iva_id "
                    + "WHERE v.fecha_venta >= ? AND v.fecha_venta < ? "
                    + "AND (p.id IS NULL OR NOT EXISTS (SELECT 1 FROM abono_pedido a0 WHERE a0.pedido_id = p.id)) "
                    + "AND (v.estado_venta <> 'Devuelta' OR ";

    private static final String ABONOS =
            ") UNION ALL "
                    // D2 y D9: cada abono por su fecha de pago, sin los pagados con saldo a favor. También los de un pedido que se terminó
                    // de pagar y pasó a contado: manda que el pedido tenga abonos, no el tipo que tiene hoy.
                    + "SELECT a.fecha_pago AS dia, COALESCE(tp.forma_pago, " + SIN_FORMA + ") AS forma, "
                    + "a.monto AS monto, 0.0 AS comision "
                    + "FROM abono_pedido a "
                    + "JOIN pedidos p ON p.id = a.pedido_id "
                    + "LEFT JOIN pagos_y_meses pm ON pm.id = "
                    + "CASE a.metodo_pago WHEN 'TRANSFERENCIA' THEN ? WHEN 'TARJETA' THEN ? ELSE ? END "
                    + "LEFT JOIN tipo_pago tp ON tp.id = pm.tipo_pago_id "
                    + "WHERE a.fecha_pago BETWEEN ? AND ? AND a.metodo_pago <> 'SALDO_A_FAVOR' "
                    + "AND UPPER(COALESCE(p.estado_pedido, '')) <> 'PENDIENTE' "
                    + "AND (UPPER(COALESCE(p.estado_pedido, '')) <> 'CANCELADO' OR ";

    private static final String FIN = ")) m GROUP BY m.dia, m.forma";

    private static final String ENTRADAS =
            INICIO_HASTA_EL_MONTO + DINERO_DE_MAS_DEL_PEDIDO + SALDO_A_FAVOR_USADO_EN_EL_PEDIDO + INICIO + DINERO_ANOTADO_AL_CANCELAR + ABONOS + DINERO_ANOTADO_AL_CANCELAR + FIN;

    private static final String ENTRADAS_SIN_TABLAS_DE_DINERO_DEVUELTO =
            INICIO_HASTA_EL_MONTO + SIN_DINERO_DE_MAS + INICIO + SIN_DINERO_ANOTADO + ABONOS + SIN_DINERO_ANOTADO + FIN;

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
