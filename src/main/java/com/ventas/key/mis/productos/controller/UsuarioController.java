package com.ventas.key.mis.productos.controller;

import com.ventas.key.mis.productos.entity.Permiso;
import com.ventas.key.mis.productos.entity.Roles;
import com.ventas.key.mis.productos.entity.Submenu;
import com.ventas.key.mis.productos.entity.Usuario;
import com.ventas.key.mis.productos.entity.UsuarioSubmenu;
import com.ventas.key.mis.productos.entity.UsuarioSubmenuEscritura;
import com.ventas.key.mis.productos.mapper.UserDto;
import com.ventas.key.mis.productos.mapper.UserUpdate;
import com.ventas.key.mis.productos.models.CambioCorreoPendienteResponseDto;
import com.ventas.key.mis.productos.models.ConfirmarCambioCorreoRequest;
import com.ventas.key.mis.productos.models.PginaDto;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import com.ventas.key.mis.productos.models.SolicitarCambioCorreoRequest;
import com.ventas.key.mis.productos.service.UsuarioServiceImpl;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/v1/usuarios")
public class UsuarioController extends AbstractController<
        Usuario,
        Optional<Usuario>,
        List<Usuario>,
        Integer,
        PginaDto<List<Usuario>>,
        UsuarioServiceImpl> {

    private final UsuarioServiceImpl usu;

    public UsuarioController(UsuarioServiceImpl usuarioService) {
        super(usuarioService);
        this.usu = usuarioService;
    }

    @GetMapping("/getAllPage")
    public ResponseEntity<ResponseGeneric<PginaDto<List<UserDto>>>> findAllPage(
            @RequestParam String buscar,
            @RequestParam int page,
            @RequestParam int size,
            @RequestParam(defaultValue = "true") boolean activos) {
        PginaDto<List<UserDto>> result = usu.findAllPage(page, size, buscar, activos);
        return ResponseEntity.ok(new ResponseGeneric<>(result));
    }

    // Contraparte de eliminarUsuarioDto -- reactiva a alguien desactivado por error o que volvió
    // a hacer falta, sin tener que tocar la base a mano.
    @PutMapping("/{id}/activar")
    public ResponseEntity<ResponseGeneric<UserDto>> activarUsuario(@PathVariable int id) {
        return ResponseEntity.ok(new ResponseGeneric<>(usu.activarUsuario(id)));
    }

    @PutMapping("/updateUsuario/{id}")
    public ResponseEntity<ResponseGeneric<UserUpdate>> updateUsuario(
            @RequestBody UserUpdate usuarioDto,
            @PathVariable int id) {
        UserUpdate result = usu.updateUserDto(usuarioDto, id);
        return ResponseEntity.ok(new ResponseGeneric<>(result));
    }

    @DeleteMapping("/eliminarUsuarioDto/{id}")
    public ResponseEntity<Void> eliminarUsuario(@PathVariable int id) {
        usu.eliminarUsuario(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/resetear-password")
    public ResponseEntity<ResponseGeneric<String>> resetearPassword(@PathVariable Integer id) {
        String nuevaPassword = usu.resetearPasswordAleatoria(id);
        return ResponseEntity.ok(new ResponseGeneric<>(nuevaPassword,
                "Contrasena reseteada. Comparte esta contrasena con el usuario; debera cambiarla en su siguiente login."));
    }

    // ── Cambio de correo de OTRO usuario (admin) — verificar antes de guardar ──
    // El email real no cambia hasta confirmar-cambio-correo con el codigo correcto.

    // Sin try/catch a proposito -- las excepciones de negocio (correo requerido, codigo
    // invalido/expirado, etc.) ya las traduce ExceptionGlobal a un mensaje claro con el status
    // correcto. Antes este catch generico devolvia e.getMessage() para CUALQUIER excepcion,
    // incluidas las de infraestructura (JPA/Hibernate al fallar el commit), mostrando texto
    // crudo tipo "could not commit JPA transaction" al usuario (encontrado 2026-09-04, hotfix
    // urgente en prod -- ver tambien ExceptionGlobal.errorBaseDatos).
    @PostMapping("/{id}/solicitar-cambio-correo")
    public ResponseEntity<ResponseGeneric<String>> solicitarCambioCorreo(@PathVariable Integer id,
                                                    @Valid @RequestBody SolicitarCambioCorreoRequest request) {
        boolean enviado = usu.solicitarCambioCorreo(id, request.getCorreoNuevo());
        String mensaje = enviado
                ? "Codigo enviado al correo nuevo"
                : "Ya tienes un codigo vigente enviado a ese correo, revisa tu bandeja";
        return ResponseEntity.ok(new ResponseGeneric<>(mensaje));
    }

    @PostMapping("/{id}/confirmar-cambio-correo")
    public ResponseEntity<ResponseGeneric<String>> confirmarCambioCorreo(@PathVariable Integer id,
                                                    @Valid @RequestBody ConfirmarCambioCorreoRequest request) {
        usu.confirmarCambioCorreo(id, request.getCodigo());
        return ResponseEntity.ok(new ResponseGeneric<>("Correo actualizado correctamente"));
    }

    @GetMapping("/{id}/cambio-correo-pendiente")
    public ResponseEntity<ResponseGeneric<CambioCorreoPendienteResponseDto>> obtenerCambioCorreoPendiente(
            @PathVariable Integer id) {
        return ResponseEntity.ok(new ResponseGeneric<>(usu.obtenerCambioCorreoPendiente(id)));
    }

    // Pantallas que ve la persona con sesión, con su grupo, para el menú izquierdo (2026-12-14,
    // falla 1.1.3 de QA). Cualquier cuenta con sesión; cada quien recibe solo lo suyo.
    @GetMapping("/mi-menu")
    public ResponseEntity<ResponseGeneric<List<com.ventas.key.mis.productos.models.PantallaDelMenuDto>>> miMenu() {
        return com.ventas.key.mis.productos.Utils.AuthenticationUtils.currentUsuarioOpt()
                .map(usuarioConSesion -> ResponseEntity.ok(new ResponseGeneric<List<com.ventas.key.mis.productos.models.PantallaDelMenuDto>>(usu.pantallasDelMenu(usuarioConSesion))))
                .orElseGet(() -> ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).build());
    }

    @GetMapping("/buscarClientePorIdUsuario/{idUsuario}")
    public ResponseEntity<Integer> existeClientePorIdUsuario(@PathVariable int idUsuario) {
        // Solo el propio usuario o un administrador (revision de seguridad 2026-11-05).
        if (!com.ventas.key.mis.productos.Utils.AuthenticationUtils.isAdminContext()
                && com.ventas.key.mis.productos.Utils.AuthenticationUtils.currentUsuarioOpt()
                        .map(u -> u.getId() != null && u.getId() == idUsuario).orElse(false) == false) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(usu.existeClientePorIdUsuario(idUsuario));
    }

    // ── Gestión de roles y permisos (solo ADMIN / USUARIOS_GESTIONAR) ──────────

    @GetMapping("/roles")
    public ResponseEntity<List<Roles>> listarRoles() {
        return ResponseEntity.ok(usu.listarRoles());
    }

    @GetMapping("/permisos")
    public ResponseEntity<List<Permiso>> listarPermisos() {
        return ResponseEntity.ok(usu.listarPermisos());
    }

    @PutMapping("/{usuarioId}/rol/{rolId}")
    public ResponseEntity<UserDto> cambiarRol(
            @PathVariable Integer usuarioId,
            @PathVariable Integer rolId) {
        return ResponseEntity.ok(usu.cambiarRol(usuarioId, rolId));
    }

    @PostMapping("/{usuarioId}/permisos/{permisoId}")
    public ResponseEntity<UserDto> agregarPermisoExtra(
            @PathVariable Integer usuarioId,
            @PathVariable Integer permisoId) {
        return ResponseEntity.ok(usu.agregarPermisoExtra(usuarioId, permisoId));
    }

    @DeleteMapping("/{usuarioId}/permisos/{permisoId}")
    public ResponseEntity<UserDto> quitarPermisoExtra(
            @PathVariable Integer usuarioId,
            @PathVariable Integer permisoId) {
        return ResponseEntity.ok(usu.quitarPermisoExtra(usuarioId, permisoId));
    }

    // ── Excepciones de pantalla por usuario (encima de lo que ya da su rol) ─────

    @GetMapping("/{usuarioId}/submenus/efectivos")
    public ResponseEntity<ResponseGeneric<List<Submenu>>> submenusEfectivos(@PathVariable Integer usuarioId) {
        return ResponseEntity.ok(new ResponseGeneric<List<Submenu>>(List.copyOf(usu.submenusEfectivos(usuarioId))));
    }

    @GetMapping("/{usuarioId}/submenus/excepciones")
    public ResponseEntity<ResponseGeneric<List<UsuarioSubmenu>>> excepcionesSubmenu(@PathVariable Integer usuarioId) {
        return ResponseEntity.ok(new ResponseGeneric<List<UsuarioSubmenu>>(usu.listarExcepcionesSubmenu(usuarioId)));
    }

    @PostMapping("/{usuarioId}/submenus/{submenuId}")
    public ResponseEntity<ResponseGeneric<UsuarioSubmenu>> agregarSubmenuUsuario(
            @PathVariable Integer usuarioId,
            @PathVariable Integer submenuId,
            @RequestParam(defaultValue = "true") boolean concedido) {
        return ResponseEntity.ok(new ResponseGeneric<>(usu.agregarSubmenuUsuario(usuarioId, submenuId, concedido)));
    }

    // Excepciones de ✏️ Editar por persona (2026-12-14). Mismo esquema que las de Ver de arriba.
    @GetMapping("/{usuarioId}/submenus/escritura/excepciones")
    public ResponseEntity<ResponseGeneric<List<UsuarioSubmenuEscritura>>> excepcionesEditar(@PathVariable Integer usuarioId) {
        return ResponseEntity.ok(new ResponseGeneric<List<UsuarioSubmenuEscritura>>(usu.listarExcepcionesEditar(usuarioId)));
    }

    @PostMapping("/{usuarioId}/submenus/{submenuId}/escritura")
    public ResponseEntity<ResponseGeneric<UsuarioSubmenuEscritura>> agregarEditarUsuario(
            @PathVariable Integer usuarioId,
            @PathVariable Integer submenuId,
            @RequestParam(defaultValue = "true") boolean concedido) {
        return ResponseEntity.ok(new ResponseGeneric<>(usu.agregarEditarUsuario(usuarioId, submenuId, concedido)));
    }

    @DeleteMapping("/{usuarioId}/submenus/{submenuId}/escritura")
    public ResponseEntity<Void> quitarEditarUsuario(
            @PathVariable Integer usuarioId,
            @PathVariable Integer submenuId) {
        usu.quitarEditarUsuario(usuarioId, submenuId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{usuarioId}/submenus/{submenuId}")
    public ResponseEntity<Void> quitarSubmenuUsuario(
            @PathVariable Integer usuarioId,
            @PathVariable Integer submenuId) {
        usu.quitarSubmenuUsuario(usuarioId, submenuId);
        return ResponseEntity.noContent().build();
    }
}