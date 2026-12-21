package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.entity.AccionSubmenu;
import com.ventas.key.mis.productos.entity.Permiso;
import com.ventas.key.mis.productos.entity.Roles;
import com.ventas.key.mis.productos.entity.Submenu;
import com.ventas.key.mis.productos.entity.Usuario;
import com.ventas.key.mis.productos.entity.UsuarioSubmenu;
import com.ventas.key.mis.productos.entity.UsuarioSubmenuEscritura;
import com.ventas.key.mis.productos.errores.ErrorGenerico;
import com.ventas.key.mis.productos.exeption.ExceptionDataNotFound;
import com.ventas.key.mis.productos.exeption.ExceptionDuplicado;
import com.ventas.key.mis.productos.Utils.AuthenticationUtils;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.mapper.UserDto;
import com.ventas.key.mis.productos.mapper.UserUpdate;
import com.ventas.key.mis.productos.models.ActualizarMiPerfilRequestDto;
import com.ventas.key.mis.productos.models.CambioCorreoPendienteResponseDto;
import com.ventas.key.mis.productos.models.MiPerfilResponseDto;
import com.ventas.key.mis.productos.models.PermisosEfectivosDto;
import com.ventas.key.mis.productos.models.PginaDto;
import com.ventas.key.mis.productos.repository.BaseRepository;
import com.ventas.key.mis.productos.repository.IPermisoRepository;
import com.ventas.key.mis.productos.repository.IRolRepository;
import com.ventas.key.mis.productos.repository.ISubmenuRepository;
import com.ventas.key.mis.productos.repository.IUsuarioRepository;
import com.ventas.key.mis.productos.repository.IUsuarioSubmenuRepository;
import com.ventas.key.mis.productos.repository.IUsuarioSubmenuEscrituraRepository;
import com.ventas.key.mis.productos.service.api.IUsuarioService;
import java.util.HashSet;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import java.time.LocalDateTime;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class UsuarioServiceImpl extends CrudAbstractServiceImpl<Usuario, List<Usuario>, Optional<Usuario>, Integer, PginaDto<List<Usuario>>>
        implements IUsuarioService {

    private static final org.slf4j.Logger BITACORA = org.slf4j.LoggerFactory.getLogger(UsuarioServiceImpl.class);

    private final PasswordEncoder passwordEncoder;
    private final IUsuarioRepository usuarioRepository;
    private final IRolRepository rolRepository;
    private final IPermisoRepository permisoRepository;
    private final ISubmenuRepository submenuRepository;
    private final IUsuarioSubmenuRepository usuarioSubmenuRepository;
    private final IUsuarioSubmenuEscrituraRepository usuarioSubmenuEscrituraRepository;
    private final UsuarioVerificacionService usuarioVerificacionService;
    private final SesionRefreshService sesionRefreshService;

    public UsuarioServiceImpl(BaseRepository<Usuario, Integer> repoGenerico, ErrorGenerico error,
                              IUsuarioRepository usuarioRepository,
                              PasswordEncoder passwordEncoder,
                              IRolRepository rolRepository,
                              IPermisoRepository permisoRepository,
                              ISubmenuRepository submenuRepository,
                              IUsuarioSubmenuRepository usuarioSubmenuRepository,
                              IUsuarioSubmenuEscrituraRepository usuarioSubmenuEscrituraRepository,
                              UsuarioVerificacionService usuarioVerificacionService,
                              SesionRefreshService sesionRefreshService) {
        super(repoGenerico, error);
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.rolRepository = rolRepository;
        this.permisoRepository = permisoRepository;
        this.submenuRepository = submenuRepository;
        this.usuarioSubmenuRepository = usuarioSubmenuRepository;
        this.usuarioSubmenuEscrituraRepository = usuarioSubmenuEscrituraRepository;
        this.usuarioVerificacionService = usuarioVerificacionService;
        this.sesionRefreshService = sesionRefreshService;
    }

    @Override
    public PginaDto<List<UserDto>> findAllPage(int pagina, int size, String buscar) {
        return findAllPage(pagina, size, buscar, true);
    }

    // activos=false -> lista los desactivados (soft-delete), para poder reactivarlos.
    public PginaDto<List<UserDto>> findAllPage(int pagina, int size, String buscar, boolean activos) {
        Pageable pageable = PageRequest.of(pagina - 1, size);
        Page<UserDto> dataPaginacion;

        if (buscar.isEmpty()) {
            dataPaginacion = (activos
                    ? usuarioRepository.findByEnabledTrue(pageable)
                    : usuarioRepository.findByEnabledFalse(pageable)
            ).map(this::toUserDto);
        } else {
            dataPaginacion = (activos
                    ? usuarioRepository.findAllPage(buscar, pageable)
                    : usuarioRepository.findAllPageInactivos(buscar, pageable)
            ).map(this::toUserDto);
        }

        PginaDto<List<UserDto>> pginaDto = new PginaDto<>();
        pginaDto.setPagina(pagina);
        pginaDto.setTotalPaginas(dataPaginacion.getTotalPages());
        pginaDto.setTotalRegistros((int) dataPaginacion.getTotalElements());
        pginaDto.setT(dataPaginacion.getContent());
        return pginaDto;
    }

    private UserDto toUserDto(Usuario u) {
        UserDto dto = new UserDto();
        dto.setId(u.getId());
        dto.setUsername(u.getUsername());
        dto.setEmail(u.getEmail());
        dto.setEnabled(u.getEnabled());
        dto.setRol(u.getRoles().getNombreRol());
        dto.setPermisosExtra(u.getPermisosExtra().stream()
                .map(Permiso::getNombrePermiso)
                .collect(Collectors.toSet()));
        dto.setAceptoPrivacidad(u.getAceptoPrivacidad());
        dto.setFechaAceptoPrivacidad(u.getFechaAceptoPrivacidad());
        return dto;
    }

    // No toca password ni email: password solo se cambia via resetearPasswordAleatoria() (admin)
    // o PasswordResetService.cambiarPassword() (self-service, valida la actual). El email solo se
    // cambia via UsuarioVerificacionService.solicitarCambioCorreo/confirmarCambioCorreo (requiere
    // validar un codigo antes de aplicarse) - nunca directo desde este update generico.
    @Override
    public UserUpdate updateUserDto(UserUpdate usuarioDto, int id) {
        Usuario existe = usuarioRepository.findById(id)
                .orElseThrow(() -> new ExceptionErrorInesperado("Usuario no encontrado"));
        // Validar ANTES de guardar: username tiene constraint unique en BD -- sin este chequeo,
        // el duplicado recien se detectaba al hacer commit de la transaccion, con un mensaje
        // crudo de JPA/Hibernate que se le mostraba tal cual al usuario (encontrado 2026-09-04,
        // hotfix urgente en prod).
        if (!existe.getUsername().equalsIgnoreCase(usuarioDto.getUsername())
                && usuarioRepository.existsByUsername(usuarioDto.getUsername())) {
            throw new ExceptionDuplicado("Ese nombre de usuario ya está en uso");
        }
        if (!usuarioDto.isEnabled()) {
            rechazarSiEsLaCuentaConectada(id, NO_DESACTIVAR_TU_CUENTA);
        }
        existe.setUsername(usuarioDto.getUsername());
        existe.setEnabled(usuarioDto.isEnabled());
        usuarioRepository.save(existe);
        return new UserUpdate();
    }

    /**
     * El propio usuario logueado actualiza su username (nunca su password ni su email aqui - ver
     * comentario de updateUserDto). Identifica al usuario por el username del JWT
     * (authentication.getName()), nunca por un id que mande el body/path - evita que un usuario
     * edite la cuenta de otro.
     */
    @Override
    @Transactional
    public void actualizarMiPerfil(String usernameActual, ActualizarMiPerfilRequestDto request) {
        Usuario existe = usuarioRepository.findByUsername(usernameActual)
                .orElseThrow(() -> new ExceptionErrorInesperado("Usuario no encontrado"));
        // Mismo chequeo que updateUserDto -- username es unique en BD, validar antes de guardar.
        if (!existe.getUsername().equalsIgnoreCase(request.getUsername())
                && usuarioRepository.existsByUsername(request.getUsername())) {
            throw new ExceptionDuplicado("Ese nombre de usuario ya está en uso");
        }
        existe.setUsername(request.getUsername());
        usuarioRepository.save(existe);
    }

    /** Self-service: lo que el propio usuario puede ver de su cuenta (pedido en QA 2026-09-02,
     *  para que el cliente pueda confirmar si aceptó el aviso de privacidad y cuándo). */
    @Override
    public MiPerfilResponseDto obtenerMiPerfil(String username) {
        Usuario u = usuarioRepository.findByUsername(username)
                .orElseThrow(() -> new ExceptionErrorInesperado("Usuario no encontrado"));
        return new MiPerfilResponseDto(u.getUsername(), u.getEmail(), u.getAceptoPrivacidad(), u.getFechaAceptoPrivacidad());
    }

    /**
     * Self-service: acepta el aviso de privacidad ahora mismo -- pensado para cuentas que nunca
     * pasaron por el registro publico (el unico lugar donde antes se podia aceptar), como un
     * admin, o cualquier cuenta vieja creada antes de este control (pedido 2026-09-04: "como
     * admin no lo acepte, entonces como lo aceptaria ahora?"). Idempotente: si ya lo habia
     * aceptado, no pisa la fecha original.
     */
    @Override
    @Transactional
    public void aceptarPrivacidad(String username) {
        Usuario existe = usuarioRepository.findByUsername(username)
                .orElseThrow(() -> new ExceptionErrorInesperado("Usuario no encontrado"));
        if (Boolean.TRUE.equals(existe.getAceptoPrivacidad())) {
            return;
        }
        existe.setAceptoPrivacidad(true);
        existe.setFechaAceptoPrivacidad(LocalDateTime.now());
        usuarioRepository.save(existe);
    }

    /** Admin: solicita el cambio de correo de OTRO usuario (por id) - manda el codigo al correo nuevo. */
    @Override
    public boolean solicitarCambioCorreo(Integer id, String correoNuevo) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        return usuarioVerificacionService.solicitarCambioCorreo(usuario, correoNuevo);
    }

    /** Admin: confirma el codigo del cambio de correo de OTRO usuario (por id). */
    @Override
    public void confirmarCambioCorreo(Integer id, String codigo) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        usuarioVerificacionService.confirmarCambioCorreo(usuario, codigo);
    }

    /** Admin: estado del cambio de correo pendiente de OTRO usuario (por id). */
    @Override
    public CambioCorreoPendienteResponseDto obtenerCambioCorreoPendiente(Integer id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        return usuarioVerificacionService.obtenerCambioCorreoPendiente(usuario);
    }

    // Sin 0/O/1/l/I para que sea mas facil de dictar por telefono sin confundir caracteres.
    private static final String CHARSET_PASSWORD_ALEATORIA = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final int LONGITUD_PASSWORD_ALEATORIA = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Genera una contrasena aleatoria nueva, la asigna al usuario y la devuelve (el admin se la pasa al usuario). */
    @Transactional
    public String resetearPasswordAleatoria(Integer id) {
        Usuario existe = usuarioRepository.findById(id)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        String nuevaPassword = generarPasswordAleatoria();
        existe.setPassword(passwordEncoder.encode(nuevaPassword));
        existe.setPasswordTemporal(true);
        existe.setPasswordActualizadoEn(LocalDateTime.now());
        usuarioRepository.save(existe);

        // El reseteo por admin suele ser la respuesta a una cuenta comprometida: si no se cierran
        // las sesiones, quien ya estaba dentro sigue con su refresh token vigente.
        sesionRefreshService.cerrarTodasLasSesiones(existe.getId());
        return nuevaPassword;
    }

    private String generarPasswordAleatoria() {
        StringBuilder sb = new StringBuilder(LONGITUD_PASSWORD_ALEATORIA);
        for (int i = 0; i < LONGITUD_PASSWORD_ALEATORIA; i++) {
            sb.append(CHARSET_PASSWORD_ALEATORIA.charAt(RANDOM.nextInt(CHARSET_PASSWORD_ALEATORIA.length())));
        }
        return sb.toString();
    }

    @Override
    public void eliminarUsuario(int id) {
        Usuario existe = usuarioRepository.findById(id)
                .orElseThrow(() -> new ExceptionDataNotFound("El usuario no existe"));
        rechazarSiEsLaCuentaConectada(id, NO_DESACTIVAR_TU_CUENTA);
        existe.setEnabled(false);
        usuarioRepository.save(existe);
    }

    // QA 2026-12-21: el admin podia desactivar su propia cuenta (boton Eliminar o el switch de
    // Habilitado) o quitarse el rol de admin; si era el unico admin, nadie podia volver a
    // activarlo sin tocar la base. Se compara con el usuario del JWT, nunca con lo que mande el body.
    private static final String NO_DESACTIVAR_TU_CUENTA =
            "No puedes desactivar tu propia cuenta. Pídele a otro administrador que lo haga.";

    private void rechazarSiEsLaCuentaConectada(Integer idUsuario, String mensaje) {
        AuthenticationUtils.currentUsuarioOpt()
                .filter(usuarioConectado -> usuarioConectado.getId().equals(idUsuario))
                .ifPresent(usuarioConectado -> {
                    throw new ExceptionErrorInesperado(mensaje);
                });
    }

    // Contraparte de eliminarUsuario -- reactiva a alguien a quien se le hizo soft-delete
    // (por accidente o porque volvió a hacer falta), sin tener que tocar la base a mano.
    @Transactional
    public UserDto activarUsuario(int id) {
        Usuario existe = usuarioRepository.findById(id)
                .orElseThrow(() -> new ExceptionDataNotFound("El usuario no existe"));
        existe.setEnabled(true);
        return toUserDto(usuarioRepository.save(existe));
    }

    @Override
    public Integer existeClientePorIdUsuario(Integer idUsuario) {
        return usuarioRepository.existsUsuarioByClienteId(idUsuario);
    }

    @Transactional
    public UserDto cambiarRol(Integer usuarioId, Integer rolId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        Roles rol = rolRepository.findById(rolId)
                .orElseThrow(() -> new ExceptionDataNotFound("Rol no encontrado"));
        boolean cambiaDeRol = usuario.getRoles() == null || !rol.getId().equals(usuario.getRoles().getId());
        if (cambiaDeRol) {
            rechazarSiEsLaCuentaConectada(usuarioId, "No puedes cambiar tu propio rol: perderías el acceso a esta pantalla. Pídele a otro administrador que lo haga.");
        }
        usuario.setRoles(rol);
        return toUserDto(usuarioRepository.save(usuario));
    }

    @Transactional
    public UserDto agregarPermisoExtra(Integer usuarioId, Integer permisoId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        Permiso permiso = permisoRepository.findById(permisoId)
                .orElseThrow(() -> new ExceptionDataNotFound("Permiso no encontrado"));
        usuario.getPermisosExtra().add(permiso);
        return toUserDto(usuarioRepository.save(usuario));
    }

    @Transactional
    public UserDto quitarPermisoExtra(Integer usuarioId, Integer permisoId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        usuario.getPermisosExtra().removeIf(p -> p.getId().equals(permisoId));
        return toUserDto(usuarioRepository.save(usuario));
    }

    public List<Roles> listarRoles() {
        return rolRepository.findAll();
    }

    public List<Permiso> listarPermisos() {
        return permisoRepository.findAll();
    }

    // ── Excepciones de pantalla por usuario (usuario_submenu) ───────────────────
    // Ver PLAN_PERMISOS_PANTALLAS.md seccion 3 -- concedido=true suma una pantalla que el rol no
    // da, concedido=false quita una que el rol si daria, sin tocar el rol para nadie mas.

    @Transactional
    public UsuarioSubmenu agregarSubmenuUsuario(Integer usuarioId, Integer submenuId, boolean concedido) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        Submenu submenu = submenuRepository.findById(submenuId)
                .orElseThrow(() -> new ExceptionDataNotFound("Submenu no encontrado"));
        UsuarioSubmenu excepcion = usuarioSubmenuRepository.findByUsuarioIdAndSubmenuId(usuarioId, submenuId)
                .orElseGet(() -> {
                    UsuarioSubmenu nueva = new UsuarioSubmenu();
                    nueva.setUsuario(usuario);
                    nueva.setSubmenu(submenu);
                    return nueva;
                });
        excepcion.setConcedido(concedido);
        return usuarioSubmenuRepository.save(excepcion);
    }

    @Transactional
    public void quitarSubmenuUsuario(Integer usuarioId, Integer submenuId) {
        usuarioSubmenuRepository.findByUsuarioIdAndSubmenuId(usuarioId, submenuId)
                .ifPresent(usuarioSubmenuRepository::delete);
    }

    public List<UsuarioSubmenu> listarExcepcionesSubmenu(Integer usuarioId) {
        return usuarioSubmenuRepository.findByUsuarioId(usuarioId);
    }

    // ── Excepciones de ✏️ Editar por usuario (usuario_submenu_escritura, 2026-12-14) ─────────
    // Igual que las de Ver de arriba, pero para Editar: concedido=true le da Editar aunque su rol
    // no se lo dé, concedido=false se lo quita aunque su rol sí. Falla 1.3.4 de QA.

    @Transactional
    public UsuarioSubmenuEscritura agregarEditarUsuario(Integer usuarioId, Integer submenuId, boolean concedido) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        Submenu submenu = submenuRepository.findById(submenuId)
                .orElseThrow(() -> new ExceptionDataNotFound("Submenu no encontrado"));
        UsuarioSubmenuEscritura excepcionDeEditar = usuarioSubmenuEscrituraRepository
                .findByUsuarioIdAndSubmenuId(usuarioId, submenuId)
                .orElseGet(() -> {
                    UsuarioSubmenuEscritura nueva = new UsuarioSubmenuEscritura();
                    nueva.setUsuario(usuario);
                    nueva.setSubmenu(submenu);
                    return nueva;
                });
        excepcionDeEditar.setConcedido(concedido);
        return usuarioSubmenuEscrituraRepository.save(excepcionDeEditar);
    }

    @Transactional
    public void quitarEditarUsuario(Integer usuarioId, Integer submenuId) {
        usuarioSubmenuEscrituraRepository.findByUsuarioIdAndSubmenuId(usuarioId, submenuId)
                .ifPresent(usuarioSubmenuEscrituraRepository::delete);
    }

    public List<UsuarioSubmenuEscritura> listarExcepcionesEditar(Integer usuarioId) {
        return usuarioSubmenuEscrituraRepository.findByUsuarioId(usuarioId);
    }

    // Esto corre en cada login y en cada petición con sesión (JwtAuthenticationFilter). Si el back
    // sube antes que migration_usuario_submenu_escritura.sql, la tabla no existe: en vez de tumbar
    // el login de todos, se sigue solo con lo del rol y se avisa en el log.
    private List<UsuarioSubmenuEscritura> excepcionesDeEditarSinRomperElLogin(Integer usuarioId) {
        try {
            return usuarioSubmenuEscrituraRepository.findByUsuarioId(usuarioId);
        } catch (org.springframework.dao.DataAccessException faltaLaTabla) {
            BITACORA.warn("No se pudieron leer las excepciones de Editar por persona (¿falta correr "
                    + "migration_usuario_submenu_escritura.sql?): {}", faltaLaTabla.getMessage());
            return List.of();
        }
    }

    // Lo que el rol deja editar, más lo que se le dio a la persona, menos lo que se le quitó.
    // Al final se queda solo con lo que la persona ve: Editar sin Ver no sirve.
    private Set<Submenu> pantallasQuePuedeEditar(Usuario usuario, Set<Submenu> pantallasQueVe) {
        Set<Submenu> editables = new HashSet<>(usuario.getRoles() != null
                ? usuario.getRoles().getSubmenusEscritura() : Set.of());
        List<UsuarioSubmenuEscritura> excepcionesDeEditar = excepcionesDeEditarSinRomperElLogin(usuario.getId());
        excepcionesDeEditar.stream().filter(UsuarioSubmenuEscritura::getConcedido)
                .forEach(excepcion -> editables.add(excepcion.getSubmenu()));
        excepcionesDeEditar.stream().filter(excepcion -> !excepcion.getConcedido())
                .forEach(excepcion -> editables.removeIf(submenu -> submenu.getId().equals(excepcion.getSubmenu().getId())));
        Set<Integer> idsQueVe = pantallasQueVe.stream().map(Submenu::getId).collect(Collectors.toSet());
        editables.removeIf(submenu -> !idsQueVe.contains(submenu.getId()));
        return editables;
    }

    public Set<Submenu> submenusEfectivos(Integer usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        Set<Submenu> efectivos = new HashSet<>(usuario.getRoles() != null
                ? usuario.getRoles().getSubmenus() : Set.of());
        List<UsuarioSubmenu> excepciones = usuarioSubmenuRepository.findByUsuarioId(usuarioId);
        excepciones.stream().filter(UsuarioSubmenu::getConcedido).forEach(e -> efectivos.add(e.getSubmenu()));
        excepciones.stream().filter(e -> !e.getConcedido())
                .forEach(e -> efectivos.removeIf(s -> s.getId().equals(e.getSubmenu().getId())));
        return efectivos;
    }

    // Fase 2 de permisos de accion (2026-08-27): de las pantallas efectivas de arriba, cuales
    // ademas dan ESCRIBIR (crear/editar/borrar). Desde 2026-12-14 suma las excepciones de Editar
    // por persona (usuario_submenu_escritura), ver pantallasQuePuedeEditar.
    public Set<Submenu> submenusEscritura(Integer usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        return pantallasQuePuedeEditar(usuario, submenusEfectivos(usuarioId));
    }

    // Fase 3 de permisos (2026-08-27, piloto en Modelos): acciones puntuales dentro de una
    // pantalla (ej. "eliminar", "habilitar" en Modelos). Mismo alcance que submenusEscritura --
    // solo del rol, sin excepciones por usuario individual todavia.
    public Set<AccionSubmenu> accionesEfectivas(Integer usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        return usuario.getRoles() != null ? usuario.getRoles().getAcciones() : Set.of();
    }

    /**
     * Version por id: solo para un caller que NO tenga ya el Usuario en memoria. Hace su propio
     * fetch -- si ya tienes el Usuario (caso normal: JwtAuthenticationFilter y
     * AuthController.login/refresh lo reciben de loadUserByUsername/authManager.authenticate,
     * que YA cargaron Usuario+Roles+sus 4 colecciones EAGER), usa
     * {@link #permisosEfectivos(Usuario)} para no volver a pedirlo.
     */
    public PermisosEfectivosDto permisosEfectivos(Integer usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ExceptionDataNotFound("Usuario no encontrado"));
        return permisosEfectivos(usuario);
    }

    /**
     * Junta pantallas + pantallasEscritura + acciones a partir de un Usuario YA CARGADO, sin
     * volver a pedirlo a la BD -- solo hace falta 1 query extra (las excepciones de
     * usuario_submenu, que no viven en el grafo EAGER de Usuario/Roles).
     *
     * <p><b>Encontrado 2026-08-27 (lentitud reportada en login y en cualquier pantalla que
     * mandara el token, empeoro notablemente al agregar Fase 3):</b> primero se detecto que
     * JwtAuthenticationFilter y AuthController.login/refresh llamaban a submenusEfectivos +
     * submenusEscritura + accionesEfectivas por separado (3 fetches redundantes). Se corrigio a
     * un solo permisosEfectivos(usuarioId) -- pero ese metodo TAMBIEN volvia a pedir el Usuario
     * por su cuenta, duplicando el fetch que loadUserByUsername/authManager.authenticate() YA
     * habian hecho segundos antes en el mismo request (Usuario.roles es EAGER y Roles tiene 4
     * colecciones @ManyToMany EAGER -- cargarlo 2 veces seguidas costaba el doble de lo
     * necesario). Esta version reusa el objeto que el caller ya tiene en memoria.
     */
    public PermisosEfectivosDto permisosEfectivos(Usuario usuario) {
        Set<Submenu> pantallas = new HashSet<>(usuario.getRoles() != null
                ? usuario.getRoles().getSubmenus() : Set.of());
        List<UsuarioSubmenu> excepciones = usuarioSubmenuRepository.findByUsuarioId(usuario.getId());
        excepciones.stream().filter(UsuarioSubmenu::getConcedido).forEach(e -> pantallas.add(e.getSubmenu()));
        excepciones.stream().filter(e -> !e.getConcedido())
                .forEach(e -> pantallas.removeIf(s -> s.getId().equals(e.getSubmenu().getId())));
        Set<Submenu> pantallasEscritura = pantallasQuePuedeEditar(usuario, pantallas);
        Set<AccionSubmenu> acciones = usuario.getRoles() != null ? usuario.getRoles().getAcciones() : Set.of();
        return new PermisosEfectivosDto(pantallas, pantallasEscritura, acciones);
    }

    // Las pantallas que la persona ve, ya con su grupo, para pintar el menú izquierdo
    // (2026-12-14, falla 1.1.3). Sale de lo mismo que el JWT (permisosEfectivos): si una
    // pantalla está aquí, el back también la deja entrar.
    public List<com.ventas.key.mis.productos.models.PantallaDelMenuDto> pantallasDelMenu(Usuario usuario) {
        return permisosEfectivos(usuario).getPantallas().stream()
                .map(pantalla -> new com.ventas.key.mis.productos.models.PantallaDelMenuDto(
                        pantalla.getNombre(),
                        pantalla.getRuta(),
                        pantalla.getIcono(),
                        pantalla.getOrden(),
                        pantalla.getMenu() != null ? pantalla.getMenu().getId() : null,
                        pantalla.getMenu() != null ? pantalla.getMenu().getNombre() : null,
                        pantalla.getMenu() != null ? pantalla.getMenu().getIcono() : null,
                        pantalla.getMenu() != null ? pantalla.getMenu().getOrden() : null))
                .sorted(java.util.Comparator
                        .comparing(com.ventas.key.mis.productos.models.PantallaDelMenuDto::grupoOrden,
                                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()))
                        .thenComparing(com.ventas.key.mis.productos.models.PantallaDelMenuDto::orden,
                                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .toList();
    }
}
