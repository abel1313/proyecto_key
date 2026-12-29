package com.ventas.key.hexagonal.correoenviado.dominio.modelo;

import java.util.List;

public record PaginaDeCorreos(List<CorreoEnviado> correos, int pagina, int tamano, long total, int totalPaginas) {
}
