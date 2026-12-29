package com.ventas.key.hexagonal.carritoguardado.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.CarritoGuardado;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.EstadoCarritoGuardado;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.LineaGuardada;
import com.ventas.key.hexagonal.carritoguardado.dominio.puerto.salida.CarritosGuardadosPort;
import com.ventas.key.mis.productos.entity.CarritoGuardadoFila;
import com.ventas.key.mis.productos.entity.CarritoGuardadoLineaFila;
import com.ventas.key.mis.productos.repository.ICarritoGuardadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * [Hexagonal: Driven Adapter] [Clean: Frameworks & Drivers — la BD]
 */
@Component
@RequiredArgsConstructor
public class CarritosGuardadosJpaAdapter implements CarritosGuardadosPort {

    private final ICarritoGuardadoRepository repository;

    @Override
    public CarritoGuardado guardar(CarritoGuardado carrito) {
        CarritoGuardadoFila fila = carrito.id() == null
                ? filaNueva(carrito)
                : repository.findById(carrito.id()).orElseGet(() -> filaNueva(carrito));
        fila.setEstado(carrito.estado().name());
        fila.setCerrado(carrito.cerrado());
        return aDominio(repository.save(fila));
    }

    @Override
    public List<CarritoGuardado> buscarGuardados() {
        return repository.findByEstadoOrderByCreadoDesc(EstadoCarritoGuardado.GUARDADO.name()).stream()
                .map(CarritosGuardadosJpaAdapter::aDominio)
                .toList();
    }

    @Override
    public Optional<CarritoGuardado> buscarParaCerrar(int carritoId) {
        return repository.findByIdWithLock(carritoId).map(CarritosGuardadosJpaAdapter::aDominio);
    }

    /** Las líneas solo se escriben al crear: después el carrito nada más cambia de estado. */
    private static CarritoGuardadoFila filaNueva(CarritoGuardado carrito) {
        CarritoGuardadoFila fila = new CarritoGuardadoFila();
        fila.setNombre(carrito.nombre());
        fila.setNota(carrito.nota());
        fila.setUsuarioId(carrito.usuarioId());
        fila.setCreado(carrito.creado());
        for (LineaGuardada linea : carrito.lineas()) {
            CarritoGuardadoLineaFila lineaFila = new CarritoGuardadoLineaFila();
            lineaFila.setVarianteId(linea.articuloId());
            lineaFila.setCantidad(linea.piezas());
            lineaFila.setDetalle(linea.detalleJson());
            fila.getLineas().add(lineaFila);
        }
        return fila;
    }

    private static CarritoGuardado aDominio(CarritoGuardadoFila fila) {
        List<LineaGuardada> lineas = fila.getLineas().stream()
                .map(lineaFila -> new LineaGuardada(lineaFila.getVarianteId(), lineaFila.getCantidad(),
                        lineaFila.getDetalle()))
                .toList();
        return new CarritoGuardado(fila.getId(), fila.getNombre(), fila.getNota(),
                EstadoCarritoGuardado.valueOf(fila.getEstado()), fila.getUsuarioId(), fila.getCreado(),
                fila.getCerrado(), lineas);
    }
}
