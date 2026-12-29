package com.ventas.key.hexagonal.apikey.infraestructura.dto;

import java.time.LocalDateTime;
import java.util.List;

public record BitacoraResponse(List<Renglon> registros, int pagina, int tamano, long total, int totalPaginas) {

    public record Renglon(LocalDateTime fecha, String movimiento, String usuario, String metodo, String ruta,
                          Integer codigoHttp) {
    }
}
