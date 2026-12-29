package com.ventas.key.hexagonal.dineroporfecha.aplicacion.servicio;

import com.ventas.key.hexagonal.dineroporfecha.dominio.excepcion.DineroPorFechaException;
import com.ventas.key.hexagonal.dineroporfecha.dominio.modelo.DineroDelDia;
import com.ventas.key.hexagonal.dineroporfecha.dominio.modelo.DineroDelPeriodo;
import com.ventas.key.hexagonal.dineroporfecha.dominio.modelo.EntradaDeDinero;
import com.ventas.key.hexagonal.dineroporfecha.dominio.modelo.EntradaPorForma;
import com.ventas.key.hexagonal.dineroporfecha.dominio.puerto.entrada.ConsultarDineroPorFechaCasoUso;
import com.ventas.key.hexagonal.dineroporfecha.dominio.puerto.salida.MovimientosDeDineroPort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * [Hexagonal: Application Service] Junta lo que entró y lo que salió por día, y lo que entró por forma de pago.
 * Java puro: las reglas de qué cuenta están en el README y en el SQL del adaptador.
 */
public class ConsultarDineroPorFechaService implements ConsultarDineroPorFechaCasoUso {

    private final MovimientosDeDineroPort movimientos;

    public ConsultarDineroPorFechaService(MovimientosDeDineroPort movimientos) {
        this.movimientos = movimientos;
    }

    @Override
    public DineroDelPeriodo delPeriodo(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || desde.isAfter(hasta)) {
            throw DineroPorFechaException.fechasInvalidas();
        }
        List<EntradaDeDinero> entradas = movimientos.entradas(desde, hasta);
        Map<LocalDate, BigDecimal> salidas = movimientos.salidas(desde, hasta);
        return new DineroDelPeriodo(desde, hasta, diasConMovimiento(entradas, salidas), sumadoPorForma(entradas));
    }

    /** Un renglón por cada día que entró o salió dinero, del más viejo al más nuevo. */
    private static List<DineroDelDia> diasConMovimiento(List<EntradaDeDinero> entradas, Map<LocalDate, BigDecimal> salidas) {
        Map<LocalDate, BigDecimal> entradasPorDia = new TreeMap<>();
        for (EntradaDeDinero entrada : entradas) {
            entradasPorDia.merge(entrada.dia(), entrada.monto(), BigDecimal::add);
        }
        Map<LocalDate, BigDecimal> todosLosDias = new TreeMap<>(entradasPorDia);
        salidas.keySet().forEach(dia -> todosLosDias.putIfAbsent(dia, BigDecimal.ZERO));
        List<DineroDelDia> dias = new ArrayList<>();
        for (LocalDate dia : todosLosDias.keySet()) {
            dias.add(new DineroDelDia(dia, entradasPorDia.getOrDefault(dia, BigDecimal.ZERO),
                    salidas.getOrDefault(dia, BigDecimal.ZERO)));
        }
        return dias;
    }

    /** Lo que entró con cada forma de pago en todo el periodo, de la que más dinero trajo a la que menos. */
    private static List<EntradaPorForma> sumadoPorForma(List<EntradaDeDinero> entradas) {
        Map<String, EntradaPorForma> porForma = new LinkedHashMap<>();
        for (EntradaDeDinero entrada : entradas) {
            porForma.merge(entrada.forma(),
                    new EntradaPorForma(entrada.forma(), entrada.movimientos(), entrada.monto(), entrada.comision()),
                    (acumulada, nueva) -> new EntradaPorForma(acumulada.forma(), acumulada.movimientos() + nueva.movimientos(),
                            acumulada.monto().add(nueva.monto()), acumulada.comision().add(nueva.comision())));
        }
        List<EntradaPorForma> lista = new ArrayList<>(porForma.values());
        lista.sort(Comparator.comparing(EntradaPorForma::monto).reversed());
        return lista;
    }
}
