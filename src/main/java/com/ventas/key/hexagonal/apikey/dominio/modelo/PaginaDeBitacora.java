package com.ventas.key.hexagonal.apikey.dominio.modelo;

import java.util.List;

public record PaginaDeBitacora(List<RegistroDeBitacora> registros, int pagina, int tamano, long total,
                               int totalPaginas) {
}
