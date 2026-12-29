package com.ventas.key.mis.productos.models.reportes;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ReporteDiarioDto {
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fecha;
    private Double totalVenta;
    private Double totalGanancia;
    private Long cantidadVentas;
    /** Dinero que se le regresó al cliente ese día (salidas de dinero, regla D5 de dineroporfecha). */
    private Double salidasDeDinero;
    /** totalVenta − salidasDeDinero. */
    private Double dineroNeto;
    /** Lo que costaron las piezas que regresaron dañadas (R-G2): no es dinero que salió, es mercancía que se perdió. */
    private Double perdidaPorDanados;
}
