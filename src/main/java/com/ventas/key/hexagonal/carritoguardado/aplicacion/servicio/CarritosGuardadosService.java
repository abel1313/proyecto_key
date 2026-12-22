package com.ventas.key.hexagonal.carritoguardado.aplicacion.servicio;

import com.ventas.key.hexagonal.carritoguardado.dominio.excepcion.CarritoGuardadoNoEncontradoException;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.CarritoGuardado;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.CarritoRetomado;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.EstadoCarritoGuardado;
import com.ventas.key.hexagonal.carritoguardado.dominio.modelo.LineaGuardada;
import com.ventas.key.hexagonal.carritoguardado.dominio.puerto.entrada.CarritosGuardadosCasoUso;
import com.ventas.key.hexagonal.carritoguardado.dominio.puerto.salida.ApartarStockPort;
import com.ventas.key.hexagonal.carritoguardado.dominio.puerto.salida.CarritosGuardadosPort;
import com.ventas.key.hexagonal.carritoguardado.dominio.puerto.salida.QuienUsaCarritosPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * [Hexagonal: Application Service] [Clean: Use Case Interactor]
 *
 * <p>Todo en una transacción: si a la tercera línea ya no le alcanza el stock, las dos primeras
 * regresan solas (rollback) y no queda un carrito a medias.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CarritosGuardadosService implements CarritosGuardadosCasoUso {

    private final CarritosGuardadosPort carritos;
    private final ApartarStockPort stock;
    private final QuienUsaCarritosPort quienUsa;

    @Override
    @Transactional
    public CarritoGuardado guardar(String nombre, String nota, List<LineaGuardada> lineas) {
        CarritoGuardado nuevo = CarritoGuardado.nuevo(nombre, nota, quienUsa.actual().usuarioId(), lineas,
                LocalDateTime.now());
        // Siempre en el mismo orden (por artículo): dos guardados al mismo tiempo no se bloquean cruzado.
        nuevo.lineas().stream()
                .sorted(Comparator.comparingInt(LineaGuardada::articuloId))
                .forEach(linea -> stock.apartar(linea.articuloId(), linea.piezas()));
        CarritoGuardado guardado = carritos.guardar(nuevo);
        stock.avisarQueCambioElStock();
        log.info("Carrito guardado {} ({}): {} piezas apartadas", guardado.id(), guardado.nombre(),
                guardado.totalDePiezas());
        return guardado;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CarritoGuardado> listarGuardados() {
        return carritos.buscarGuardados();
    }

    @Override
    @Transactional
    public CarritoRetomado retomar(int carritoId) {
        return cerrarDevolviendoStock(carritoId, EstadoCarritoGuardado.RETOMADO);
    }

    @Override
    @Transactional
    public void descartar(int carritoId) {
        cerrarDevolviendoStock(carritoId, EstadoCarritoGuardado.DESCARTADO);
    }

    /** Devuelve también cuánto stock libre quedó en cada artículo (lo usa Retomar). */
    private CarritoRetomado cerrarDevolviendoStock(int carritoId, EstadoCarritoGuardado estado) {
        CarritoGuardado carrito = carritos.buscarParaCerrar(carritoId)
                .orElseThrow(() -> new CarritoGuardadoNoEncontradoException(carritoId));
        CarritoGuardado cerrado = carritos.guardar(carrito.cerrarComo(estado, LocalDateTime.now()));
        Map<Integer, Integer> stockLibrePorArticulo = new LinkedHashMap<>();
        cerrado.lineas().stream()
                .sorted(Comparator.comparingInt(LineaGuardada::articuloId))
                .forEach(linea -> stockLibrePorArticulo.put(linea.articuloId(),
                        stock.devolver(linea.articuloId(), linea.piezas())));
        stock.avisarQueCambioElStock();
        log.info("Carrito guardado {} {}: {} piezas regresaron al stock", carritoId, estado, cerrado.totalDePiezas());
        return new CarritoRetomado(cerrado, stockLibrePorArticulo);
    }
}
