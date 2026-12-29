package com.ventas.key.hexagonal.reglasnegocio.aplicacion.servicio;

import com.ventas.key.hexagonal.reglasnegocio.dominio.excepcion.ReglaNoExisteException;
import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaConValor;
import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaDelNegocio;
import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ValorGuardado;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada.CambiarReglasCasoUso;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada.ConsultarReglasCasoUso;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.salida.QuienCambiaReglasPort;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.salida.ReglasGuardadasPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * [Hexagonal: Application Service] [Clean: Use Case Interactor]
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReglasDelNegocioService implements ConsultarReglasCasoUso, CambiarReglasCasoUso {

    private static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");

    private final ReglasGuardadasPort guardadas;
    private final QuienCambiaReglasPort quienCambia;

    @Override
    public int entero(ReglaDelNegocio regla) {
        return Integer.parseInt(valorDe(regla));
    }

    @Override
    public boolean siNo(ReglaDelNegocio regla) {
        return Boolean.parseBoolean(valorDe(regla));
    }

    @Override
    public String texto(ReglaDelNegocio regla) {
        return valorDe(regla);
    }

    @Override
    public List<ReglaConValor> todas() {
        Map<ReglaDelNegocio, ValorGuardado> loGuardado = guardadas.todas();
        return Arrays.stream(ReglaDelNegocio.values())
                .map(regla -> ReglaConValor.de(regla, loGuardado.get(regla)))
                .toList();
    }

    @Override
    public Map<String, String> publicas() {
        Map<String, String> publicas = new LinkedHashMap<>();
        todas().stream()
                .filter(reglaConValor -> reglaConValor.regla().publica())
                .forEach(reglaConValor -> publicas.put(reglaConValor.regla().name(), reglaConValor.valor()));
        return publicas;
    }

    @Override
    public ReglaConValor cambiar(String clave, String valorNuevo) {
        ReglaDelNegocio regla = reglaDeClave(clave);
        String valor = regla.validar(valorNuevo);
        String quien = quienCambia.usuario();
        guardadas.guardar(regla, valor, quien, LocalDateTime.now(MEXICO));
        log.info("Regla del negocio {} cambiada a «{}» por {}", regla, valor, quien);
        return reglaConValor(regla);
    }

    @Override
    public ReglaConValor volverAlValorDeFabrica(String clave) {
        ReglaDelNegocio regla = reglaDeClave(clave);
        guardadas.borrar(regla);
        log.info("Regla del negocio {} regresó a su valor de fábrica por {}", regla, quienCambia.usuario());
        return reglaConValor(regla);
    }

    private String valorDe(ReglaDelNegocio regla) {
        return reglaConValor(regla).valor();
    }

    private ReglaConValor reglaConValor(ReglaDelNegocio regla) {
        return ReglaConValor.de(regla, guardadas.todas().get(regla));
    }

    private static ReglaDelNegocio reglaDeClave(String clave) {
        return ReglaDelNegocio.deClave(clave).orElseThrow(() -> new ReglaNoExisteException(clave));
    }
}
