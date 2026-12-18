package com.ventas.key.mis.productos.service;

import com.ventas.key.hexagonal.dineroporfecha.dominio.modelo.DineroDelPeriodo;
import com.ventas.key.hexagonal.dineroporfecha.dominio.modelo.DineroDelDia;
import com.ventas.key.hexagonal.dineroporfecha.dominio.puerto.entrada.ConsultarDineroPorFechaCasoUso;
import com.ventas.key.mis.productos.entity.Cliente;
import com.ventas.key.mis.productos.entity.Venta;
import com.ventas.key.mis.productos.exeption.ExceptionDataNotFound;
import com.ventas.key.mis.productos.models.reportes.ProductoMasVendidoDto;
import com.ventas.key.mis.productos.models.reportes.PromocionReporteDto;
import com.ventas.key.mis.productos.models.reportes.ReporteClienteDto;
import com.ventas.key.mis.productos.models.reportes.ReporteDiarioDto;
import com.ventas.key.mis.productos.models.reportes.ReporteMensualDto;
import com.ventas.key.mis.productos.models.reportes.VentaResumenItem;
import com.ventas.key.mis.productos.repository.IClienteRepository;
import com.ventas.key.mis.productos.repository.IDetalleVentaVarianteRepository;
import com.ventas.key.mis.productos.repository.IPromocionRepository;
import com.ventas.key.mis.productos.repository.IVentaRepository;
import com.ventas.key.mis.productos.service.api.IReporteVentasService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class ReporteVentasServiceImpl implements IReporteVentasService {

    private final IVentaRepository iVentaRepository;
    private final IDetalleVentaVarianteRepository iDetalleVentaVarianteRepository;
    private final IClienteRepository iClienteRepository;
    private final IPromocionRepository iPromocionRepository;
    /** El dinero por el día en que entra y sale (R-A1): ventas de contado, abonos y dinero regresado. */
    private final ConsultarDineroPorFechaCasoUso dineroPorFecha;

    @Override
    public ReporteDiarioDto reporteDiario(LocalDate fecha) {
        LocalDateTime desde = fecha.atStartOfDay();
        LocalDateTime hasta = fecha.atTime(23, 59, 59);
        Object[] fila = iVentaRepository.sumVentas(desde, hasta);
        DineroDelPeriodo dinero = dineroPorFecha.delPeriodo(fecha, fecha);
        return new ReporteDiarioDto(
                fecha,
                dinero.entradas().doubleValue(),
                fila[1] != null ? (Double) fila[1] : 0.0,
                (Long) fila[2],
                dinero.salidas().doubleValue(),
                dinero.neto().doubleValue());
    }

    @Override
    public ReporteMensualDto reporteMensual(String mes) {
        YearMonth ym = YearMonth.parse(mes, DateTimeFormatter.ofPattern("yyyy-MM"));
        LocalDateTime desde = ym.atDay(1).atStartOfDay();
        LocalDateTime hasta = ym.atEndOfMonth().atTime(23, 59, 59);

        Object[] totales = iVentaRepository.sumVentas(desde, hasta);
        List<Object[]> filasPorDia = iVentaRepository.sumVentasPorDia(desde, hasta);

        DineroDelPeriodo dinero = dineroPorFecha.delPeriodo(ym.atDay(1), ym.atEndOfMonth());
        List<ReporteDiarioDto> porDia = diasDelMes(filasPorDia, dinero);

        return new ReporteMensualDto(
                mes,
                dinero.entradas().doubleValue(),
                totales[1] != null ? (Double) totales[1] : 0.0,
                (Long) totales[2],
                porDia,
                dinero.salidas().doubleValue(),
                dinero.neto().doubleValue());
    }

    /**
     * Un renglón por cada día con ventas o con dinero que entró o salió. El dinero sale de los abonos y ventas de contado
     * (R-A1); la ganancia y el número de ventas, de las ventas de ese día (la de un Ir pagando, el día que se liquida).
     */
    private static List<ReporteDiarioDto> diasDelMes(List<Object[]> ventasPorDia, DineroDelPeriodo dinero) {
        Map<LocalDate, ReporteDiarioDto> dias = new TreeMap<>();
        for (Object[] fila : ventasPorDia) {
            LocalDate dia = ((java.sql.Date) fila[0]).toLocalDate();
            dias.put(dia, new ReporteDiarioDto(dia, 0.0, fila[2] != null ? (Double) fila[2] : 0.0, (Long) fila[3], 0.0, 0.0));
        }
        for (DineroDelDia dineroDelDia : dinero.dias()) {
            ReporteDiarioDto renglon = dias.computeIfAbsent(dineroDelDia.dia(),
                    dia -> new ReporteDiarioDto(dia, 0.0, 0.0, 0L, 0.0, 0.0));
            renglon.setTotalVenta(dineroDelDia.entradas().doubleValue());
            renglon.setSalidasDeDinero(dineroDelDia.salidas().doubleValue());
            renglon.setDineroNeto(dineroDelDia.neto().doubleValue());
        }
        return new ArrayList<>(dias.values());
    }

    @Override
    public ReporteClienteDto reporteCliente(int clienteId) {
        Cliente cliente = iClienteRepository.findById(clienteId)
                .orElseThrow(() -> new ExceptionDataNotFound("Cliente no encontrado: " + clienteId));

        List<Venta> ventas = iVentaRepository.findByClienteIdOrderByFechaVentaDesc(clienteId);

        List<VentaResumenItem> items = ventas.stream()
                .map(v -> new VentaResumenItem(v.getId(), v.getFechaVenta(), v.getTotalVenta(), v.getGananciaTotal()))
                .toList();

        double totalGastado = ventas.stream()
                .mapToDouble(v -> v.getTotalVenta() != null ? v.getTotalVenta() : 0.0)
                .sum();

        return new ReporteClienteDto(clienteId, cliente.getNombrePersona(), (long) ventas.size(), totalGastado, items);
    }

    @Override
    public List<ProductoMasVendidoDto> productosMasVendidos(LocalDate desde, LocalDate hasta, int limite) {
        List<Object[]> filas = iDetalleVentaVarianteRepository.productosMasVendidos(
                desde, hasta, PageRequest.of(0, limite));

        return filas.stream()
                .map(f -> new ProductoMasVendidoDto(
                        (Integer) f[0],
                        (String) f[1],
                        (String) f[2],
                        (String) f[3],
                        (Long) f[4],
                        (Double) f[5]))
                .toList();
    }

    @Override
    public List<PromocionReporteDto> reportePromociones(LocalDate desde, LocalDate hasta) {
        List<Object[]> filas = iPromocionRepository.reportePromociones(desde, hasta);

        return filas.stream()
                .map(f -> new PromocionReporteDto(
                        (Integer) f[0],
                        (String) f[1],
                        ((Number) f[2]).longValue(),
                        ((Number) f[3]).longValue(),
                        ((Number) f[4]).doubleValue(),
                        ((Number) f[5]).doubleValue(),
                        f[6] != null ? ((Date) f[6]).toLocalDate() : null))
                .toList();
    }
}
