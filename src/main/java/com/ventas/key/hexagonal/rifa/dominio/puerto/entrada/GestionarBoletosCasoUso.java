package com.ventas.key.hexagonal.rifa.dominio.puerto.entrada;

import com.ventas.key.hexagonal.rifa.dominio.modelo.CantidadDeBoletos;
import com.ventas.key.hexagonal.rifa.dominio.modelo.GrupoDeBoletos;
import com.ventas.key.hexagonal.rifa.dominio.modelo.ModoDeCarga;
import com.ventas.key.hexagonal.rifa.dominio.modelo.Plataforma;

import java.util.List;

/**
 * Lo que se puede hacer con los boletos de una rifa desde la pantalla.
 *
 * <p>[Hexagonal: Driving Port] [Clean: Use Case]</p>
 */
public interface GestionarBoletosCasoUso {

    /** La pantalla: un renglon por (plataforma + perfil), con sus participaciones adentro. */
    List<GrupoDeBoletos> verAgrupados(Integer rifaId);

    /**
     * Alta de un perfil con varias participaciones de una sola pasada: la cabecera
     * (concursante, plataforma, perfil) se carga una vez y se crea una fila por URL
     * (reglas R1 y R3, decision D4).
     */
    GrupoDeBoletos cargar(CargaDeParticipaciones peticion);

    /** Suma una participacion a un grupo que ya existe, sin volver a cargar la cabecera. */
    GrupoDeBoletos agregarParticipacion(Integer rifaId, Plataforma plataforma, String urlPerfil,
            NuevaParticipacion participacion);

    /**
     * Igual que la anterior, pero para el grupo de ESE concursante: si dos personas cargaron el mismo perfil en la rifa, la participacion se suma a la
     * que se eligio y no a la primera que se encuentre. Con {@code concursanteId} nulo se comporta como la anterior.
     */
    default GrupoDeBoletos agregarParticipacion(Integer rifaId, Plataforma plataforma, String urlPerfil,
            NuevaParticipacion participacion, Integer concursanteId) {
        return agregarParticipacion(rifaId, plataforma, urlPerfil, participacion);
    }

    /**
     * Suma {@code cantidad} boletos iguales (misma URL y mismo "que hizo") al grupo, todo o
     * nada. El modo se valida una sola vez: las copias de esta misma carga no cuentan como
     * duplicado entre si, porque repetirla es justo lo que se pidio.
     */
    GrupoDeBoletos agregarParticipaciones(Integer rifaId, Plataforma plataforma, String urlPerfil,
            NuevaParticipacion participacion, CantidadDeBoletos cantidad, Integer concursanteId);

    /**
     * Corrige la URL o lo que hizo en una participacion ya cargada. Sigue siendo un boleto:
     * no cambia el total. La URL nueva se valida con {@code modo} solo si cambio.
     */
    GrupoDeBoletos editarParticipacion(Integer rifaId, Integer boletoId, NuevaParticipacion cambios);

    /** Quita una participacion de un grupo. El grupo puede quedar vacio. */
    GrupoDeBoletos quitarParticipacion(Integer rifaId, Integer boletoId);

    /**
     * El alta completa.
     *
     * @param participaciones las URLs de lo que hizo el cliente. Cada una es un boleto.
     */
    record CargaDeParticipaciones(Integer rifaId, Integer concursanteId, Plataforma plataforma,
            String urlPerfil, List<NuevaParticipacion> participaciones) {
    }

    /**
     * Una URL de participacion y como validarla.
     *
     * @param modo {@code UNICA} rechaza la URL si ya existe; {@code REPETIDA_PERMITIDA} la
     *             acepta igual. Null se toma como {@code UNICA}.
     * @param cantidad cuantos boletos iguales deja esta URL (1 a 50). Null se toma como 1.
     */
    record NuevaParticipacion(String urlParticipacion, String motivo, ModoDeCarga modo,
            CantidadDeBoletos cantidad) {

        public NuevaParticipacion {
            cantidad = cantidad != null ? cantidad : CantidadDeBoletos.uno();
        }

        public NuevaParticipacion(String urlParticipacion, String motivo, ModoDeCarga modo) {
            this(urlParticipacion, motivo, modo, CantidadDeBoletos.uno());
        }
    }
}
