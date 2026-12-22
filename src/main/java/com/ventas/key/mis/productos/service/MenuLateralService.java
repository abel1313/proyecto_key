package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.entity.QuienVeLaPantalla;
import com.ventas.key.mis.productos.entity.Submenu;
import com.ventas.key.mis.productos.models.PantallaDelMenuDto;
import com.ventas.key.mis.productos.repository.ISubmenuRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

// Arma el menú izquierdo desde la base (2026-12-22, pedido del dueño: que el menú sea configurable
// desde Menús y submenús). Antes los nombres, iconos, orden y grupos estaban fijos en
// navbar.component.html y la base solo decía quién veía qué. Aquí solo se decide QUÉ SALE en el
// menú; quién puede entrar a cada pantalla lo siguen cuidando SecurityConfig y los guards del front.
@Service
public class MenuLateralService {

    private static final Set<QuienVeLaPantalla> LO_QUE_VE_QUIEN_NO_HA_ENTRADO =
            EnumSet.of(QuienVeLaPantalla.TODOS, QuienVeLaPantalla.SIN_SESION);

    private final ISubmenuRepository submenuRepository;

    public MenuLateralService(ISubmenuRepository submenuRepository) {
        this.submenuRepository = submenuRepository;
    }

    // Menú de quien no ha entrado: solo lo marcado TODOS o SIN_SESION.
    @Transactional(readOnly = true)
    public List<PantallaDelMenuDto> menuSinSesion() {
        return ordenarParaElMenu(submenuRepository.findByEnMenuTrue().stream()
                .filter(pantalla -> LO_QUE_VE_QUIEN_NO_HA_ENTRADO.contains(pantalla.getQuienLaVe())));
    }

    // Menú de quien ya entró: lo que tiene por permiso (rutasConPermiso, las mismas del JWT) más
    // lo que ve cualquier cuenta. SOLO_CLIENTES no le sale al administrador.
    @Transactional(readOnly = true)
    public List<PantallaDelMenuDto> menuConSesion(Set<String> rutasConPermiso, boolean esAdministrador) {
        return ordenarParaElMenu(submenuRepository.findByEnMenuTrue().stream()
                .filter(pantalla -> laVeQuienYaEntro(pantalla, rutasConPermiso, esAdministrador)));
    }

    private boolean laVeQuienYaEntro(Submenu pantalla, Set<String> rutasConPermiso, boolean esAdministrador) {
        return switch (pantalla.getQuienLaVe()) {
            case TODOS, CON_SESION -> true;
            case SIN_SESION -> false;
            case SOLO_CLIENTES -> !esAdministrador;
            case CON_PERMISO -> rutasConPermiso.contains(pantalla.getRuta());
        };
    }

    private List<PantallaDelMenuDto> ordenarParaElMenu(java.util.stream.Stream<Submenu> pantallasQueSalen) {
        return pantallasQueSalen
                .map(MenuLateralService::comoPantallaDelMenu)
                .sorted(Comparator
                        .comparing(MenuLateralService::lugarEnElMenu, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(PantallaDelMenuDto::orden, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());
    }

    // Los grupos y las pantallas sueltas comparten una sola escala: el grupo se acomoda por su
    // orden y la pantalla suelta por el suyo (Inicio 1, grupo Tienda 2, Favoritos 30…).
    private static Integer lugarEnElMenu(PantallaDelMenuDto pantalla) {
        return pantalla.grupoId() != null ? pantalla.grupoOrden() : pantalla.orden();
    }

    private static PantallaDelMenuDto comoPantallaDelMenu(Submenu pantalla) {
        return new PantallaDelMenuDto(
                pantalla.getNombre(),
                pantalla.getRuta(),
                pantalla.getIcono(),
                pantalla.getOrden(),
                pantalla.getMenu() != null ? pantalla.getMenu().getId() : null,
                pantalla.getMenu() != null ? pantalla.getMenu().getNombre() : null,
                pantalla.getMenu() != null ? pantalla.getMenu().getIcono() : null,
                pantalla.getMenu() != null ? pantalla.getMenu().getOrden() : null,
                pantalla.getDescripcion());
    }
}
