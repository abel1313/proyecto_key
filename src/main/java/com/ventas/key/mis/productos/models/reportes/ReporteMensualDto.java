package com.ventas.key.mis.productos.models.reportes;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ReporteMensualDto {
    private String mes; // "yyyy-MM"
    private Double totalVenta;
    private Double totalGanancia;
    private Long cantidadVentas;
    private List<ReporteDiarioDto> porDia;
    /** Dinero que se le regresó al cliente en el mes (salidas de dinero). */
    private Double salidasDeDinero;
    /** totalVenta − salidasDeDinero. */
    private Double dineroNeto;
    /** Lo que costaron las piezas que regresaron dañadas (R-G2): no es dinero que salió, es mercancía que se perdió. */
    private Double perdidaPorDanados;
}
