package com.ventas.key.hexagonal.correoenviado.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.correoenviado.dominio.modelo.CorreoEnviado;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.FiltroDeCorreos;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.PaginaDeCorreos;
import com.ventas.key.hexagonal.correoenviado.dominio.modelo.ResultadoDeCorreo;
import com.ventas.key.hexagonal.correoenviado.dominio.puerto.salida.CorreosEnviadosPort;
import com.ventas.key.mis.productos.entity.CorreoEnviadoFila;
import com.ventas.key.mis.productos.repository.ICorreoEnviadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class CorreosEnviadosJpaAdapter implements CorreosEnviadosPort {

    private static final LocalDateTime DESDE_SIEMPRE = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final LocalDateTime HASTA_SIEMPRE = LocalDateTime.of(3000, 1, 1, 0, 0);

    private final ICorreoEnviadoRepository repository;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void guardar(CorreoEnviado correo) {
        CorreoEnviadoFila fila = new CorreoEnviadoFila();
        fila.setFecha(correo.fecha());
        fila.setDestinatario(correo.destinatario());
        fila.setAsunto(correo.asunto());
        fila.setResultado(correo.resultado().name());
        fila.setError(correo.error());
        repository.save(fila);
    }

    @Override
    public PaginaDeCorreos buscar(FiltroDeCorreos filtro) {
        Page<CorreoEnviadoFila> filas = repository.buscar(filtro.buscar(),
                filtro.resultado() == null ? null : filtro.resultado().name(),
                filtro.desde() == null ? DESDE_SIEMPRE : filtro.desde().atStartOfDay(),
                filtro.hasta() == null ? HASTA_SIEMPRE : filtro.hasta().plusDays(1).atStartOfDay(),
                PageRequest.of(filtro.pagina(), filtro.tamano()));
        return new PaginaDeCorreos(filas.getContent().stream().map(CorreosEnviadosJpaAdapter::aDominio).toList(),
                filtro.pagina(), filtro.tamano(), filas.getTotalElements(), filas.getTotalPages());
    }

    private static CorreoEnviado aDominio(CorreoEnviadoFila fila) {
        return new CorreoEnviado(fila.getFecha(), fila.getDestinatario(), fila.getAsunto(),
                ResultadoDeCorreo.valueOf(fila.getResultado()), fila.getError());
    }
}
