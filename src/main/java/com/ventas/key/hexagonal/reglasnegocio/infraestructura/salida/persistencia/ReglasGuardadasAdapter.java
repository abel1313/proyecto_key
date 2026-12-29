package com.ventas.key.hexagonal.reglasnegocio.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaDelNegocio;
import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ValorGuardado;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.salida.ReglasGuardadasPort;
import com.ventas.key.mis.productos.entity.ReglaNegocioFila;
import com.ventas.key.mis.productos.repository.IReglaNegocioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * [Hexagonal: Driven Adapter] [Clean: Frameworks & Drivers — JDBC/JPA]
 *
 * <p>Lee con JdbcTemplate y no con el repositorio JPA a propósito: si la tabla todavía no existe (la migración no se
 * corrió), el error de un repositorio JPA marcaría para deshacer la transacción de quien llama (por ejemplo, guardar un
 * pedido). Con JdbcTemplate el error se atrapa aquí y se usan los valores de fábrica.
 *
 * <p>Lo leído se guarda en memoria {@value #SEGUNDOS_EN_MEMORIA} segundos para no ir a la base en cada venta. Al
 * guardar o borrar se olvida, así el cambio se ve al momento en esta instancia.
 */
@Slf4j
@Component
public class ReglasGuardadasAdapter implements ReglasGuardadasPort {

    static final int SEGUNDOS_EN_MEMORIA = 60;
    private static final String SELECT_TODAS = "SELECT clave, valor, actualizado, actualizado_por FROM regla_negocio";

    private record LoLeido(Map<ReglaDelNegocio, ValorGuardado> valores, Instant cuando) {
    }

    private final JdbcTemplate jdbc;
    private final IReglaNegocioRepository repositorio;
    private final AtomicReference<LoLeido> enMemoria = new AtomicReference<>();

    public ReglasGuardadasAdapter(JdbcTemplate jdbc, IReglaNegocioRepository repositorio) {
        this.jdbc = jdbc;
        this.repositorio = repositorio;
    }

    @Override
    public Map<ReglaDelNegocio, ValorGuardado> todas() {
        LoLeido leido = enMemoria.get();
        if (leido == null || leido.cuando().plus(Duration.ofSeconds(SEGUNDOS_EN_MEMORIA)).isBefore(Instant.now())) {
            leido = new LoLeido(leerDeLaBase(), Instant.now());
            enMemoria.set(leido);
        }
        return leido.valores();
    }

    @Override
    public void guardar(ReglaDelNegocio regla, String valor, String quien, LocalDateTime cuando) {
        ReglaNegocioFila fila = repositorio.findById(regla.name()).orElseGet(ReglaNegocioFila::new);
        fila.setClave(regla.name());
        fila.setValor(valor);
        fila.setActualizado(cuando);
        fila.setActualizadoPor(quien);
        repositorio.save(fila);
        enMemoria.set(null);
    }

    @Override
    public void borrar(ReglaDelNegocio regla) {
        if (repositorio.existsById(regla.name())) {
            repositorio.deleteById(regla.name());
        }
        enMemoria.set(null);
    }

    private Map<ReglaDelNegocio, ValorGuardado> leerDeLaBase() {
        Map<ReglaDelNegocio, ValorGuardado> valores = new EnumMap<>(ReglaDelNegocio.class);
        try {
            jdbc.query(SELECT_TODAS, renglon -> {
                String clave = renglon.getString("clave");
                String valor = renglon.getString("valor");
                Timestamp actualizado = renglon.getTimestamp("actualizado");
                String actualizadoPor = renglon.getString("actualizado_por");
                // Una clave que ya no es regla (se quitó del código) se ignora.
                ReglaDelNegocio.deClave(clave).ifPresent(regla -> valores.put(regla, new ValorGuardado(valor,
                        actualizado == null ? null : actualizado.toLocalDateTime(), actualizadoPor)));
            });
        } catch (DataAccessException e) {
            log.warn("No se pudieron leer las reglas del negocio (¿falta correr migration_regla_negocio.sql?); "
                    + "se usan los valores de fábrica: {}", e.getMostSpecificCause().getMessage());
        }
        return valores;
    }
}
