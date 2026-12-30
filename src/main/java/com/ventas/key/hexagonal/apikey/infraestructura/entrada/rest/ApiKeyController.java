package com.ventas.key.hexagonal.apikey.infraestructura.entrada.rest;

import com.ventas.key.hexagonal.apikey.dominio.excepcion.ApiKeyNoEncontradaException;
import com.ventas.key.hexagonal.apikey.dominio.excepcion.ApiKeyNoValeException;
import com.ventas.key.hexagonal.apikey.dominio.excepcion.ApiKeyRevocadaException;
import com.ventas.key.hexagonal.apikey.dominio.excepcion.NombreDeApiKeyRepetidoException;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.PaginaDeBitacora;
import com.ventas.key.hexagonal.apikey.dominio.puerto.entrada.AdministrarApiKeysCasoUso;
import com.ventas.key.hexagonal.apikey.dominio.puerto.entrada.AdministrarApiKeysCasoUso.ApiKeyVista;
import com.ventas.key.hexagonal.apikey.infraestructura.dto.ApiKeyResponse;
import com.ventas.key.hexagonal.apikey.infraestructura.dto.BitacoraResponse;
import com.ventas.key.hexagonal.apikey.infraestructura.dto.GuardarApiKeyRequest;
import com.ventas.key.hexagonal.apikey.infraestructura.dto.VigenciaRequest;
import com.ventas.key.mis.productos.Utils.AuthenticationUtils;
import com.ventas.key.mis.productos.Utils.TextoSinCodigo;
import com.ventas.key.mis.productos.models.ResponseGeneric;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * [Hexagonal: Driving Adapter] API keys para asistentes externos. Permiso: solo ROLE_ADMIN con su
 * sesión, en SecurityConfig; con una API key no se entra (R5).
 */
@RestController
@RequestMapping("/v1/api-keys")
@RequiredArgsConstructor
public class ApiKeyController {

    private static final DateTimeFormatter DIA_MES_ANIO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AdministrarApiKeysCasoUso casoUso;

    @GetMapping
    public ResponseGeneric<ApiKeyResponse> listar() {
        List<ApiKeyResponse> claves = casoUso.listar().stream().map(ApiKeyController::aRespuesta).toList();
        ResponseGeneric<ApiKeyResponse> respuesta = new ResponseGeneric<>(claves);
        respuesta.setCode(200);
        respuesta.setMensaje("La peticion fue exitosa");
        return respuesta;
    }

    @PostMapping
    public ResponseEntity<ResponseGeneric<ApiKeyResponse>> generar(@RequestBody GuardarApiKeyRequest request) {
        ApiKeyVista vista = casoUso.generar(datosDe(request), request.vigencia(), request.fecha(), administrador());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cuerpo(vista, HttpStatus.CREATED, "Copia tu clave ahora. No la volverás a ver."));
    }

    @PutMapping("/{id}")
    public ResponseGeneric<ApiKeyResponse> editar(@PathVariable int id, @RequestBody GuardarApiKeyRequest request) {
        return cuerpo(casoUso.editar(id, datosDe(request), administrador()), HttpStatus.OK, "Cambios guardados");
    }

    @PutMapping("/{id}/vigencia")
    public ResponseGeneric<ApiKeyResponse> darMasTiempo(@PathVariable int id, @RequestBody VigenciaRequest request) {
        ApiKeyVista vista = casoUso.darMasTiempo(id, request.vigencia(), request.fecha(), administrador());
        LocalDateTime vence = vista.apiKey().vence();
        String mensaje = vence == null
                ? "La clave ya no vence"
                : "La clave ahora vence el " + DIA_MES_ANIO.format(vence);
        return cuerpo(vista, HttpStatus.OK, mensaje);
    }

    @PostMapping("/{id}/cambiar-clave")
    public ResponseGeneric<ApiKeyResponse> cambiarClave(@PathVariable int id) {
        return cuerpo(casoUso.cambiarClave(id, administrador()), HttpStatus.OK,
                "Copia tu clave ahora. No la volverás a ver.");
    }

    @PutMapping("/{id}/revocar")
    public ResponseGeneric<ApiKeyResponse> revocar(@PathVariable int id) {
        return cuerpo(casoUso.revocar(id, administrador()), HttpStatus.OK, "Clave revocada");
    }

    @GetMapping("/{id}/bitacora")
    public ResponseGeneric<BitacoraResponse> bitacora(@PathVariable int id,
                                                      @RequestParam(defaultValue = "0") int pagina,
                                                      @RequestParam(defaultValue = "20") int tamano) {
        PaginaDeBitacora movimientos = casoUso.bitacora(id, pagina, tamano);
        List<BitacoraResponse.Renglon> renglones = movimientos.registros().stream()
                .map(registro -> new BitacoraResponse.Renglon(registro.fecha(), registro.movimiento().name(),
                        registro.usuarioId() == null ? null : casoUso.nombreDeUsuario(registro.usuarioId()),
                        registro.metodo(), registro.ruta(), registro.codigoHttp()))
                .toList();
        return new ResponseGeneric<>(new BitacoraResponse(renglones, movimientos.pagina(), movimientos.tamano(),
                movimientos.total(), movimientos.totalPaginas()));
    }

    @ExceptionHandler(ApiKeyNoValeException.class)
    public ResponseEntity<ResponseGeneric<Object>> noVale(ApiKeyNoValeException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(ApiKeyNoEncontradaException.class)
    public ResponseEntity<ResponseGeneric<Object>> noEncontrada(ApiKeyNoEncontradaException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler({ApiKeyRevocadaException.class, NombreDeApiKeyRepetidoException.class})
    public ResponseEntity<ResponseGeneric<Object>> conflicto(RuntimeException e) {
        return error(HttpStatus.CONFLICT, e.getMessage());
    }

    private static AdministrarApiKeysCasoUso.Datos datosDe(GuardarApiKeyRequest request) {
        TextoSinCodigo.rechazarSiLlevaCodigo(request.nombre(), "El nombre", "el nombre");
        return new AdministrarApiKeysCasoUso.Datos(request.nombre(), request.perfil(), request.modo(),
                request.permisosExtra());
    }

    private static int administrador() {
        return AuthenticationUtils.currentUsuario().getId();
    }

    private static ResponseGeneric<ApiKeyResponse> cuerpo(ApiKeyVista vista, HttpStatus estado, String mensaje) {
        ResponseGeneric<ApiKeyResponse> respuesta = new ResponseGeneric<>(aRespuesta(vista), mensaje);
        respuesta.setCode(estado.value());
        return respuesta;
    }

    private static ApiKeyResponse aRespuesta(ApiKeyVista vista) {
        ApiKey apiKey = vista.apiKey();
        LocalDateTime ahora = LocalDateTime.now(ZoneId.of("America/Mexico_City"));
        return new ApiKeyResponse(apiKey.id(), apiKey.nombre(),
                vista.claveEnClaro() == null ? null : vista.claveEnClaro().enClaro(), apiKey.ultimos4(),
                vista.perfil(), apiKey.modo().name(),
                apiKey.permisosExtra().stream().map(Enum::name).sorted().toList(),
                apiKey.estado(ahora).name(), apiKey.vence(), apiKey.ultimoUso(), apiKey.creada(), vista.creadaPor());
    }

    private static ResponseEntity<ResponseGeneric<Object>> error(HttpStatus estado, String mensaje) {
        ResponseGeneric<Object> error = new ResponseGeneric<>((Object) null);
        error.setCode(estado.value());
        error.setMensaje(mensaje);
        return ResponseEntity.status(estado).body(error);
    }
}
