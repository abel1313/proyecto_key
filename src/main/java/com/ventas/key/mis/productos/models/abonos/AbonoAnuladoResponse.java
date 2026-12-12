package com.ventas.key.mis.productos.models.abonos;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AbonoAnuladoResponse {
    private Integer id;
    private Integer pedidoId;
    private Double monto;
    @JsonFormat(pattern = "dd/MM/yyyy")
    private LocalDate fechaPago;
    private String metodoPago;
    private String nota;
    private String motivo;
    @JsonFormat(pattern = "dd/MM/yyyy HH:mm")
    private LocalDateTime fechaAnulacion;
    /** Quién lo anuló (usuario). */
    private String anuladoPor;
}
