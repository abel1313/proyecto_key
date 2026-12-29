package com.ventas.key.hexagonal.rifa.aplicacion.servicio;

import com.ventas.key.hexagonal.rifa.dominio.excepcion.CargaSinParticipacionesException;
import com.ventas.key.hexagonal.rifa.dominio.excepcion.GrupoNoEncontradoException;
import com.ventas.key.hexagonal.rifa.dominio.excepcion.UrlParticipacionDuplicadaException;
import com.ventas.key.hexagonal.rifa.dominio.modelo.CantidadDeBoletos;
import com.ventas.key.hexagonal.rifa.dominio.modelo.GrupoDeBoletos;
import com.ventas.key.hexagonal.rifa.dominio.modelo.ModoDeCarga;
import com.ventas.key.hexagonal.rifa.dominio.modelo.Participacion;
import com.ventas.key.hexagonal.rifa.dominio.modelo.PerfilEnRed;
import com.ventas.key.hexagonal.rifa.dominio.modelo.Plataforma;
import com.ventas.key.hexagonal.rifa.dominio.puerto.entrada.GestionarBoletosCasoUso;
import com.ventas.key.hexagonal.rifa.dominio.puerto.salida.BoletosDeRifaPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Carga de boletos por participacion en redes, agrupada por perfil.
 *
 * <p>Las reglas estan en {@code hexagonal/rifa/README.md}. Las dos que mas condicionan este
 * codigo:</p>
 * <ul>
 *   <li><b>D4</b> — una participacion es una <b>fila</b>, porque el sorteo elige filas al
 *       azar. El agrupamiento es de lectura; no se juntan participaciones en una fila.</li>
 *   <li><b>D2</b> — cada URL se valida segun su propio modo: {@code UNICA} la rechaza si ese
 *       mismo perfil ya la tiene en la rifa, {@code REPETIDA_PERMITIDA} la acepta igual.</li>
 * </ul>
 *
 * <p>[Hexagonal: Application Service] [Clean: Use Case Interactor]</p>
 */
@Service
public class GestionarBoletosService implements GestionarBoletosCasoUso {

    private static final Logger log = LoggerFactory.getLogger(GestionarBoletosService.class);

    private final BoletosDeRifaPort boletos;

    public GestionarBoletosService(BoletosDeRifaPort boletos) {
        this.boletos = boletos;
    }

    @Override
    @Transactional(readOnly = true)
    public List<GrupoDeBoletos> verAgrupados(Integer rifaId) {
        return boletos.gruposDeLaRifa(rifaId);
    }

    /**
     * Todo o nada: si la tercera URL choca con una que ya existe, no queda ninguna cargada.
     * Media carga seria peor que ninguna — el admin no sabria cuales entraron.
     */
    @Override
    @Transactional
    public GrupoDeBoletos cargar(CargaDeParticipaciones peticion) {
        List<NuevaParticipacion> pedidas = conUrl(peticion.participaciones());
        if (pedidas.isEmpty()) {
            throw new CargaSinParticipacionesException();
        }

        PerfilEnRed perfil = new PerfilEnRed(peticion.plataforma(), peticion.urlPerfil());
        rechazarDuplicadasEntreSi(pedidas);

        List<GrupoDeBoletos> delPerfil = gruposDelPerfil(peticion.rifaId(), perfil);
        for (NuevaParticipacion nueva : pedidas) {
            validarModo(delPerfil, nueva);
        }

        int boletosCreados = 0;
        for (NuevaParticipacion nueva : pedidas) {
            for (int copia = 0; copia < nueva.cantidad().valor(); copia++) {
                boletos.crearParticipacion(peticion.concursanteId(), perfil,
                        Participacion.nueva(nueva.urlParticipacion(), nueva.motivo()));
                boletosCreados++;
            }
        }

        log.info("Rifa {}: se cargaron {} boletos ({} publicaciones) de {} en {}", peticion.rifaId(),
                boletosCreados, pedidas.size(), peticion.urlPerfil(), peticion.plataforma());
        return grupoOFalla(peticion.rifaId(), perfil);
    }

    @Override
    @Transactional
    public GrupoDeBoletos agregarParticipacion(Integer rifaId, Plataforma plataforma,
            String urlPerfil, NuevaParticipacion participacion) {
        return agregarParticipacion(rifaId, plataforma, urlPerfil, participacion, null);
    }

    @Override
    @Transactional
    public GrupoDeBoletos agregarParticipacion(Integer rifaId, Plataforma plataforma,
            String urlPerfil, NuevaParticipacion participacion, Integer concursanteId) {
        return agregarParticipaciones(rifaId, plataforma, urlPerfil, participacion,
                CantidadDeBoletos.uno(), concursanteId);
    }

    @Override
    @Transactional
    public GrupoDeBoletos agregarParticipaciones(Integer rifaId, Plataforma plataforma,
            String urlPerfil, NuevaParticipacion participacion, CantidadDeBoletos cantidad,
            Integer concursanteId) {
        PerfilEnRed perfil = new PerfilEnRed(plataforma, urlPerfil);
        GrupoDeBoletos grupo = concursanteId == null ? grupoOFalla(rifaId, perfil) : grupoDelConcursanteOFalla(rifaId, perfil, concursanteId);

        if (participacion == null || !tieneUrl(participacion)) {
            throw new CargaSinParticipacionesException();
        }
        validarModo(gruposDelPerfil(rifaId, perfil), participacion);

        for (int copia = 0; copia < cantidad.valor(); copia++) {
            boletos.crearParticipacion(grupo.concursanteId(), perfil,
                    Participacion.nueva(participacion.urlParticipacion(), participacion.motivo()));
        }

        // Se registra el id del concursante y no la URL que manda el usuario: así nadie mete renglones falsos en el log (SonarQube, PR 118).
        log.info("Rifa {}: +{} participacion(es) para el concursante {} en {}", rifaId, cantidad.valor(), grupo.concursanteId(), plataforma);
        return concursanteId == null ? grupoOFalla(rifaId, perfil) : grupoDelConcursanteOFalla(rifaId, perfil, concursanteId);
    }

    /**
     * Quita una sola participacion. El grupo puede quedar vacio, y eso esta bien: significa
     * que el cliente sigue en la rifa por otras redes, o que se le quito todo lo que habia
     * cargado en esta.
     */
    /**
     * Solo se valida el duplicado si cambio la publicacion: corregir lo que hizo en un boleto
     * que "se repite" no es un duplicado nuevo.
     */
    @Override
    @Transactional
    public GrupoDeBoletos editarParticipacion(Integer rifaId, Integer boletoId, NuevaParticipacion cambios) {
        GrupoDeBoletos grupo = grupoDelBoleto(rifaId, boletoId);
        if (cambios == null || !tieneUrl(cambios)) {
            throw new CargaSinParticipacionesException();
        }
        Participacion actual = grupo.participaciones().stream()
                .filter(p -> boletoId.equals(p.boletoId()))
                .findFirst()
                .orElseThrow();

        boolean cambioLaPublicacion = !actual.claveUrl().equals(PerfilEnRed.normalizar(cambios.urlParticipacion()));
        if (cambioLaPublicacion) {
            List<GrupoDeBoletos> otros = gruposDelPerfil(rifaId, grupo.perfil()).stream()
                    .map(g -> g.sin(boletoId))
                    .toList();
            validarModo(otros, cambios);
        }

        String motivo = cambios.motivo() == null || cambios.motivo().isBlank() ? null : cambios.motivo().trim();
        boletos.actualizarParticipacion(boletoId, cambios.urlParticipacion().trim(), motivo);
        log.info("Rifa {}: se edito el boleto {} del grupo {}", rifaId, boletoId, grupo.perfil().urlPerfil());
        return grupoOFalla(rifaId, grupo.perfil());
    }

    @Override
    @Transactional
    public GrupoDeBoletos quitarParticipacion(Integer rifaId, Integer boletoId) {
        GrupoDeBoletos grupo = grupoDelBoleto(rifaId, boletoId);

        boletos.borrarParticipacion(boletoId);
        log.info("Rifa {}: se quito el boleto {} del grupo {}", rifaId, boletoId,
                grupo.perfil().urlPerfil());

        return boletos.buscarGrupo(rifaId, grupo.perfil())
                .orElseGet(() -> new GrupoDeBoletos(grupo.concursanteId(), grupo.nombreConcursante(),
                        grupo.perfil(), List.of()));
    }

    /**
     * Regla D2. Solo el modo {@code UNICA} mira lo cargado; {@code REPETIDA_PERMITIDA} pasa
     * derecho a proposito.
     *
     * <p>Duplicado es la misma publicacion en el mismo perfil de la misma red. Otro
     * participante con la misma publicacion no lo es: en un sorteo por publicacion todos
     * pegan la misma url.</p>
     */
    private void validarModo(List<GrupoDeBoletos> delPerfil, NuevaParticipacion nueva) {
        if (!ModoDeCarga.oPorDefecto(nueva.modo()).exigeQueNoExista()) {
            return;
        }
        for (GrupoDeBoletos grupo : delPerfil) {
            Participacion repetida = grupo.buscarPorUrl(nueva.urlParticipacion());
            if (repetida != null) {
                throw new UrlParticipacionDuplicadaException(nueva.urlParticipacion(),
                        grupo.nombreConcursante(), repetida.boletoId());
            }
        }
    }

    /** Puede haber mas de uno si el mismo perfil se cargo con dos concursantes distintos. */
    private List<GrupoDeBoletos> gruposDelPerfil(Integer rifaId, PerfilEnRed perfil) {
        return boletos.gruposDeLaRifa(rifaId).stream()
                .filter(g -> g.perfil().mismoQue(perfil))
                .toList();
    }

    /**
     * Dos URLs iguales dentro del mismo alta. No llegan a la base, asi que
     * {@link #validarModo} no las veria: la primera todavia no esta guardada cuando se
     * valida la segunda.
     */
    private void rechazarDuplicadasEntreSi(List<NuevaParticipacion> pedidas) {
        List<String> vistas = new ArrayList<>();
        for (NuevaParticipacion nueva : pedidas) {
            String clave = PerfilEnRed.normalizar(nueva.urlParticipacion());
            if (vistas.contains(clave) && ModoDeCarga.oPorDefecto(nueva.modo()).exigeQueNoExista()) {
                throw new UrlParticipacionDuplicadaException(nueva.urlParticipacion(),
                        "este mismo alta", null);
            }
            vistas.add(clave);
        }
    }

    private GrupoDeBoletos grupoDelBoleto(Integer rifaId, Integer boletoId) {
        return boletos.gruposDeLaRifa(rifaId).stream()
                .filter(g -> g.participaciones().stream().anyMatch(p -> boletoId.equals(p.boletoId())))
                .findFirst()
                .orElseThrow(() -> new GrupoNoEncontradoException(String.format(
                        "El boleto %d no existe en la rifa %d", boletoId, rifaId)));
    }

    /** El grupo de ese perfil que es del concursante elegido (si el mismo perfil lo cargaron dos personas, no se confunde con el de la otra). */
    private GrupoDeBoletos grupoDelConcursanteOFalla(Integer rifaId, PerfilEnRed perfil, Integer concursanteId) {
        return boletos.buscarGrupo(rifaId, perfil, concursanteId)
                .orElseThrow(() -> new GrupoNoEncontradoException(String.format(
                        "Ese participante no tiene boletos cargados de '%s' en %s dentro de la rifa %d",
                        perfil.urlPerfil(), perfil.plataforma(), rifaId)));
    }

    private GrupoDeBoletos grupoOFalla(Integer rifaId, PerfilEnRed perfil) {
        return boletos.buscarGrupo(rifaId, perfil)
                .orElseThrow(() -> new GrupoNoEncontradoException(String.format(
                        "No hay boletos cargados de '%s' en %s dentro de la rifa %d",
                        perfil.urlPerfil(), perfil.plataforma(), rifaId)));
    }

    private List<NuevaParticipacion> conUrl(List<NuevaParticipacion> participaciones) {
        if (participaciones == null) {
            return List.of();
        }
        return participaciones.stream().filter(this::tieneUrl).toList();
    }

    private boolean tieneUrl(NuevaParticipacion p) {
        return p != null && p.urlParticipacion() != null && !p.urlParticipacion().isBlank();
    }
}
