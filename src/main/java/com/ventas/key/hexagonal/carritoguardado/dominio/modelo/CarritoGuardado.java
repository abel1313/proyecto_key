package com.ventas.key.hexagonal.carritoguardado.dominio.modelo;

import com.ventas.key.hexagonal.carritoguardado.dominio.excepcion.CarritoGuardadoInvalidoException;
import com.ventas.key.hexagonal.carritoguardado.dominio.excepcion.CarritoYaCerradoException;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * [Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>Un carrito que el admin guardó para venderlo después, sin cliente todavía (R1). Mientras está
 * GUARDADO sus piezas están apartadas del stock (R2).
 *
 * @param id        null hasta que se guarda
 * @param nombre    cómo lo reconoce el admin en la lista ("Señora del vestido rojo")
 * @param nota      opcional
 * @param usuarioId quién lo guardó
 * @param cerrado   cuándo se retomó o descartó; null mientras está guardado
 */
public record CarritoGuardado(Integer id, String nombre, String nota, EstadoCarritoGuardado estado,
                              int usuarioId, LocalDateTime creado, LocalDateTime cerrado,
                              List<LineaGuardada> lineas) {

    public static final int MAX_CARACTERES_NOMBRE = 80;
    public static final int MAX_CARACTERES_NOTA = 255;
    public static final int MAX_LINEAS = 100;
    public static final String NOMBRE_SIN_ESCRIBIR = "Carrito sin nombre";

    public CarritoGuardado {
        lineas = lineas == null ? List.of() : List.copyOf(lineas);
    }

    /** R1 y R5: sin cliente; el nombre es opcional y el carrito no puede ir vacío ni repetir artículo. */
    public static CarritoGuardado nuevo(String nombre, String nota, int usuarioId, List<LineaGuardada> lineas,
                                        LocalDateTime ahora) {
        String nombreLimpio = nombre == null || nombre.isBlank() ? NOMBRE_SIN_ESCRIBIR : nombre.trim();
        if (nombreLimpio.length() > MAX_CARACTERES_NOMBRE) {
            throw CarritoGuardadoInvalidoException.nombreLargo(nombreLimpio.length());
        }
        String notaLimpia = nota == null || nota.isBlank() ? null : nota.trim();
        if (notaLimpia != null && notaLimpia.length() > MAX_CARACTERES_NOTA) {
            throw CarritoGuardadoInvalidoException.notaLarga(notaLimpia.length());
        }
        exigirLineasValidas(lineas);
        return new CarritoGuardado(null, nombreLimpio, notaLimpia, EstadoCarritoGuardado.GUARDADO,
                usuarioId, ahora, null, lineas);
    }

    public boolean estaGuardado() {
        return estado == EstadoCarritoGuardado.GUARDADO;
    }

    public int totalDePiezas() {
        return lineas.stream().mapToInt(LineaGuardada::piezas).sum();
    }

    /** R3 y R4: solo un carrito GUARDADO se retoma o se descarta, y una sola vez. */
    public CarritoGuardado cerrarComo(EstadoCarritoGuardado nuevoEstado, LocalDateTime ahora) {
        if (!estaGuardado()) {
            throw new CarritoYaCerradoException(id, estado);
        }
        if (nuevoEstado == EstadoCarritoGuardado.GUARDADO) {
            throw new IllegalArgumentException("Un carrito se cierra como RETOMADO o DESCARTADO");
        }
        return new CarritoGuardado(id, nombre, nota, nuevoEstado, usuarioId, creado, ahora, lineas);
    }

    private static void exigirLineasValidas(List<LineaGuardada> lineas) {
        if (lineas == null || lineas.isEmpty()) {
            throw CarritoGuardadoInvalidoException.sinArticulos();
        }
        if (lineas.size() > MAX_LINEAS) {
            throw CarritoGuardadoInvalidoException.demasiadasLineas(lineas.size());
        }
        Set<Integer> articulosVistos = new HashSet<>();
        for (LineaGuardada linea : lineas) {
            if (!articulosVistos.add(linea.articuloId())) {
                throw CarritoGuardadoInvalidoException.articuloRepetido(linea.articuloId());
            }
        }
    }
}
