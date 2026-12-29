package com.ventas.key.hexagonal.dinerodevuelto.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DuenoDelSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.MovimientoDeSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.TipoDeMovimiento;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.salida.SaldoAFavorPort;
import com.ventas.key.hexagonal.preciocantidad.infraestructura.salida.persistencia.TablasDisponibles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

/**
 * [Hexagonal: Driven Adapter] Tabla {@code saldo_a_favor_movimiento} con JDBC (migración {@code migration_dinero_al_cancelar.sql}).
 * El monto se guarda con signo (entra +, sale -), así el saldo es un {@code SUM}.
 */
@Component
public class SaldoAFavorJdbcAdapter implements SaldoAFavorPort {

    private static final String TABLA = "saldo_a_favor_movimiento";
    private static final String DEL_DUENO = " WHERE cliente_id <=> ? AND cliente_sin_registro_id <=> ?";

    private final JdbcTemplate jdbc;
    private final TablasDisponibles tablas;

    public SaldoAFavorJdbcAdapter(JdbcTemplate jdbc, TablasDisponibles tablas) {
        this.jdbc = jdbc;
        this.tablas = tablas;
    }

    @Override
    public boolean disponible() {
        return tablas.existe(TABLA);
    }

    @Override
    public void guardar(MovimientoDeSaldo movimiento) {
        DuenoDelSaldo dueno = movimiento.dueno();
        jdbc.update("INSERT INTO saldo_a_favor_movimiento (cliente_id, cliente_sin_registro_id, tipo, monto, pedido_id, fecha_hora, "
                        + "usuario_id, nota) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                dueno.clienteId(), dueno.clienteSinRegistroId(), movimiento.tipo().name(), movimiento.montoConSigno(),
                movimiento.pedidoId(), Timestamp.valueOf(movimiento.fechaHora()), movimiento.usuarioId(), movimiento.nota());
    }

    @Override
    public BigDecimal saldoDe(DuenoDelSaldo dueno) {
        return sumar("SELECT COALESCE(SUM(monto), 0) FROM saldo_a_favor_movimiento" + DEL_DUENO, dueno);
    }

    @Override
    public BigDecimal saldoBloqueadoDe(DuenoDelSaldo dueno) {
        // FOR UPDATE sobre los renglones del cliente: un segundo cobro con el mismo saldo espera a que este termine.
        jdbc.queryForList("SELECT id FROM saldo_a_favor_movimiento" + DEL_DUENO + " FOR UPDATE",
                dueno.clienteId(), dueno.clienteSinRegistroId());
        return saldoDe(dueno);
    }

    @Override
    public boolean hayCancelacionDelPedido(int pedidoId) {
        Integer cuantos = jdbc.queryForObject("SELECT COUNT(*) FROM saldo_a_favor_movimiento WHERE pedido_id = ? AND tipo = ?",
                Integer.class, pedidoId, TipoDeMovimiento.CANCELACION.name());
        return cuantos != null && cuantos > 0;
    }

    @Override
    public BigDecimal montoDelPedido(int pedidoId, TipoDeMovimiento tipo) {
        BigDecimal suma = jdbc.queryForObject("SELECT COALESCE(SUM(ABS(monto)), 0) FROM saldo_a_favor_movimiento WHERE pedido_id = ? AND tipo = ?",
                BigDecimal.class, pedidoId, tipo.name());
        return suma == null ? BigDecimal.ZERO : suma;
    }

    @Override
    public BigDecimal transferidoDesde(int pedidoOrigenId) {
        BigDecimal suma = jdbc.queryForObject("SELECT COALESCE(SUM(-monto), 0) FROM saldo_a_favor_movimiento WHERE pedido_id = ? AND tipo = ?",
                BigDecimal.class, pedidoOrigenId, TipoDeMovimiento.TRANSFERENCIA.name());
        return suma == null ? BigDecimal.ZERO : suma;
    }

    @Override
    public List<MovimientoDeSaldo> movimientosDe(DuenoDelSaldo dueno) {
        return jdbc.query("SELECT tipo, monto, pedido_id, fecha_hora, usuario_id, nota FROM saldo_a_favor_movimiento" + DEL_DUENO
                        + " ORDER BY fecha_hora DESC, id DESC LIMIT 200",
                (fila, numero) -> new MovimientoDeSaldo(dueno, TipoDeMovimiento.valueOf(fila.getString("tipo")),
                        fila.getBigDecimal("monto").abs(), fila.getInt("pedido_id"), fila.getTimestamp("fecha_hora").toLocalDateTime(),
                        fila.getObject("usuario_id", Integer.class), fila.getString("nota")),
                dueno.clienteId(), dueno.clienteSinRegistroId());
    }

    private BigDecimal sumar(String sql, DuenoDelSaldo dueno) {
        BigDecimal suma = jdbc.queryForObject(sql, BigDecimal.class, dueno.clienteId(), dueno.clienteSinRegistroId());
        return suma == null ? BigDecimal.ZERO : suma;
    }
}
