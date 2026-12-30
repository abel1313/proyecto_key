package com.ventas.key.hexagonal.apikey.aplicacion.servicio;

import com.ventas.key.hexagonal.apikey.dominio.excepcion.ApiKeyNoEncontradaException;
import com.ventas.key.hexagonal.apikey.dominio.excepcion.ApiKeyNoValeException;
import com.ventas.key.hexagonal.apikey.dominio.excepcion.NombreDeApiKeyRepetidoException;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ClaveSecreta;
import com.ventas.key.hexagonal.apikey.dominio.modelo.CuentaDeAdministrador;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ModoDeApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.MovimientoDeApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.PaginaDeBitacora;
import com.ventas.key.hexagonal.apikey.dominio.modelo.PerfilDeApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.PermisoExtra;
import com.ventas.key.hexagonal.apikey.dominio.modelo.RegistroDeBitacora;
import com.ventas.key.hexagonal.apikey.dominio.modelo.VigenciaPedida;
import com.ventas.key.hexagonal.apikey.dominio.puerto.entrada.AdministrarApiKeysCasoUso;
import com.ventas.key.hexagonal.apikey.dominio.puerto.salida.ApiKeysPort;
import com.ventas.key.hexagonal.apikey.dominio.puerto.salida.BitacoraDeApiKeyPort;
import com.ventas.key.hexagonal.apikey.dominio.puerto.salida.PerfilesYCuentasPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdministrarApiKeysService implements AdministrarApiKeysCasoUso {

    private static final int TAMANO_MAXIMO = 50;

    private final ApiKeysPort apiKeys;
    private final BitacoraDeApiKeyPort bitacora;
    private final PerfilesYCuentasPort perfilesYCuentas;

    @Override
    @Transactional(readOnly = true)
    public List<ApiKeyVista> listar() {
        return apiKeys.todas().stream().map(apiKey -> vista(apiKey, null)).toList();
    }

    @Override
    @Transactional
    public ApiKeyVista generar(Datos datos, String vigencia, LocalDate fecha, int administradorId) {
        LocalDateTime ahora = RelojDeLaTienda.ahora();
        ClaveSecreta clave = ClaveSecreta.generar();
        ApiKey nueva = ApiKey.nueva(datos.nombre(), clave, perfilElegido(datos.perfil()).rolId(),
                ModoDeApiKey.de(datos.modo()), PermisoExtra.de(datos.permisosExtra()),
                VigenciaPedida.alGenerar(vigencia, fecha).venceDesde(ahora), administradorId, ahora);
        exigirNombreLibre(nueva.nombre(), null);
        return guardarYAnotar(nueva, MovimientoDeApiKey.GENERADA, administradorId, clave);
    }

    @Override
    @Transactional
    public ApiKeyVista editar(int id, Datos datos, int administradorId) {
        ApiKey editada = existente(id).editada(datos.nombre(), perfilElegido(datos.perfil()).rolId(),
                ModoDeApiKey.de(datos.modo()), PermisoExtra.de(datos.permisosExtra()));
        exigirNombreLibre(editada.nombre(), id);
        return guardarYAnotar(editada, MovimientoDeApiKey.EDITADA, administradorId, null);
    }

    @Override
    @Transactional
    public ApiKeyVista darMasTiempo(int id, String vigencia, LocalDate fecha, int administradorId) {
        ApiKey actual = existente(id);
        LocalDateTime vence = VigenciaPedida.de(vigencia, fecha)
                .venceAlDarMasTiempo(actual.vence(), RelojDeLaTienda.ahora());
        return guardarYAnotar(actual.conVencimiento(vence), MovimientoDeApiKey.MAS_TIEMPO, administradorId, null);
    }

    @Override
    @Transactional
    public ApiKeyVista cambiarClave(int id, int administradorId) {
        ClaveSecreta otra = ClaveSecreta.generar();
        return guardarYAnotar(existente(id).conOtraClave(otra), MovimientoDeApiKey.CLAVE_CAMBIADA,
                administradorId, otra);
    }

    @Override
    @Transactional
    public ApiKeyVista revocar(int id, int administradorId) {
        ApiKey revocada = existente(id).revocadaPor(administradorId, RelojDeLaTienda.ahora());
        return guardarYAnotar(revocada, MovimientoDeApiKey.REVOCADA, administradorId, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaDeBitacora bitacora(int id, int pagina, int tamano) {
        existente(id);
        return bitacora.deLaClave(id, Math.max(0, pagina), Math.min(Math.max(1, tamano), TAMANO_MAXIMO));
    }

    @Override
    public String nombreDeUsuario(int usuarioId) {
        return perfilesYCuentas.cuenta(usuarioId).map(CuentaDeAdministrador::usuario).orElse(null);
    }

    private ApiKeyVista guardarYAnotar(ApiKey apiKey, MovimientoDeApiKey movimiento, int administradorId,
                                       ClaveSecreta claveEnClaro) {
        ApiKey guardada = apiKeys.guardar(apiKey);
        bitacora.registrar(RegistroDeBitacora.delAdministrador(guardada.id(), movimiento, administradorId,
                RelojDeLaTienda.ahora()));
        return vista(guardada, claveEnClaro);
    }

    private ApiKeyVista vista(ApiKey apiKey, ClaveSecreta claveEnClaro) {
        String perfil = perfilesYCuentas.perfilPorId(apiKey.rolId()).map(PerfilDeApiKey::nombre).orElse(null);
        return new ApiKeyVista(apiKey, perfil, nombreDeUsuario(apiKey.creadaPor()), claveEnClaro);
    }

    private ApiKey existente(int id) {
        return apiKeys.porId(id).orElseThrow(ApiKeyNoEncontradaException::new);
    }

    private PerfilDeApiKey perfilElegido(String nombre) {
        return perfilesYCuentas.perfilPorNombre(nombre == null ? "" : nombre.trim())
                .orElseThrow(() -> new ApiKeyNoValeException("Elige un perfil que exista en Gestión de roles"));
    }

    private void exigirNombreLibre(String nombre, Integer exceptoId) {
        if (apiKeys.hayOtraConEseNombre(nombre, exceptoId)) {
            throw new NombreDeApiKeyRepetidoException();
        }
    }
}
