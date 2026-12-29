package com.ventas.key.hexagonal.apikey.aplicacion.servicio;

import com.ventas.key.hexagonal.apikey.dominio.excepcion.AccesoConApiKeyRechazadoException;
import com.ventas.key.hexagonal.apikey.dominio.modelo.AlcanceDeApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ClaveAceptada;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ClaveSecreta;
import com.ventas.key.hexagonal.apikey.dominio.modelo.CuentaDeAdministrador;
import com.ventas.key.hexagonal.apikey.dominio.modelo.LimiteDePeticiones;
import com.ventas.key.hexagonal.apikey.dominio.modelo.ModoDeApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.MovimientoDeApiKey;
import com.ventas.key.hexagonal.apikey.dominio.modelo.RegistroDeBitacora;
import com.ventas.key.hexagonal.apikey.dominio.puerto.entrada.ValidarApiKeyCasoUso;
import com.ventas.key.hexagonal.apikey.dominio.puerto.salida.ApiKeysPort;
import com.ventas.key.hexagonal.apikey.dominio.puerto.salida.BitacoraDeApiKeyPort;
import com.ventas.key.hexagonal.apikey.dominio.puerto.salida.PerfilesYCuentasPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Slf4j
@Service
public class ValidarApiKeyService implements ValidarApiKeyCasoUso {

    /** El último uso se escribe a lo más una vez por minuto. */
    private static final int SEGUNDOS_ENTRE_ANOTACIONES = 60;

    private final ApiKeysPort apiKeys;
    private final BitacoraDeApiKeyPort bitacora;
    private final PerfilesYCuentasPort perfilesYCuentas;
    private final LimiteDePeticiones limite = new LimiteDePeticiones();

    public ValidarApiKeyService(ApiKeysPort apiKeys, BitacoraDeApiKeyPort bitacora,
                                PerfilesYCuentasPort perfilesYCuentas) {
        this.apiKeys = apiKeys;
        this.bitacora = bitacora;
        this.perfilesYCuentas = perfilesYCuentas;
    }

    @Override
    public ClaveAceptada validar(String claveEnClaro, String metodo, String ruta) {
        LocalDateTime ahora = RelojDeLaTienda.ahora();
        ApiKey apiKey = claveQueSirve(claveEnClaro, ahora);
        if (!limite.cabeOtra(apiKey.id(), System.currentTimeMillis())) {
            throw AccesoConApiKeyRechazadoException.demasiadasPeticiones();
        }
        anotarUso(apiKey, ahora);
        ClaveAceptada aceptada = new ClaveAceptada(apiKey);
        if (AlcanceDeApiKey.prohibidaParaTodaClave(metodo, ruta)) {
            anotarResultado(aceptada, metodo, ruta, 403);
            throw AccesoConApiKeyRechazadoException.rutaProhibida();
        }
        if (apiKey.modo() == ModoDeApiKey.SOLO_LECTURA
                && !AlcanceDeApiKey.soloLecturaLoPermite(metodo, ruta, apiKey.permisosExtra())) {
            anotarResultado(aceptada, metodo, ruta, 403);
            throw AccesoConApiKeyRechazadoException.soloLectura();
        }
        return aceptada;
    }

    @Override
    public void anotarResultado(ClaveAceptada clave, String metodo, String ruta, int codigoHttp) {
        boolean rechazada = codigoHttp == 403;
        if (!rechazada && AlcanceDeApiKey.esConsulta(metodo, ruta)) {
            return;
        }
        MovimientoDeApiKey movimiento = rechazada ? MovimientoDeApiKey.RECHAZADA : MovimientoDeApiKey.MODIFICO;
        try {
            bitacora.registrar(RegistroDeBitacora.deLaClave(clave.apiKey().id(), movimiento, metodo, ruta,
                    codigoHttp, RelojDeLaTienda.ahora()));
        } catch (RuntimeException e) {
            log.error("No se pudo anotar en la bitácora de la clave {}: {}", clave.apiKey().id(), e.getMessage());
        }
    }

    private ApiKey claveQueSirve(String claveEnClaro, LocalDateTime ahora) {
        ApiKey apiKey = apiKeys.porSha256(new ClaveSecreta(claveEnClaro).sha256())
                .filter(encontrada -> encontrada.sirve(ahora))
                .orElseThrow(AccesoConApiKeyRechazadoException::claveNoValida);
        boolean suCreadorSigue = perfilesYCuentas.cuenta(apiKey.creadaPor())
                .map(CuentaDeAdministrador::puedeSostenerClaves)
                .orElse(false);
        if (!suCreadorSigue) {
            throw AccesoConApiKeyRechazadoException.claveNoValida();
        }
        return apiKey;
    }

    private void anotarUso(ApiKey apiKey, LocalDateTime ahora) {
        if (apiKey.ultimoUso() != null
                && apiKey.ultimoUso().plusSeconds(SEGUNDOS_ENTRE_ANOTACIONES).isAfter(ahora)) {
            return;
        }
        apiKeys.anotarUso(apiKey.id(), ahora);
    }
}
