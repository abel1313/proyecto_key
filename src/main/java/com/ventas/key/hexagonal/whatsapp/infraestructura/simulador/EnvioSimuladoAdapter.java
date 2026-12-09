package com.ventas.key.hexagonal.whatsapp.infraestructura.simulador;

import com.ventas.key.hexagonal.whatsapp.dominio.modelo.PlantillaWhatsapp;
import com.ventas.key.hexagonal.whatsapp.dominio.modelo.ResultadoEnvio;
import com.ventas.key.hexagonal.whatsapp.dominio.puerto.salida.EnvioWhatsappPort;
import com.ventas.key.hexagonal.whatsapp.infraestructura.salida.meta.WhatsappCloudClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Solo con {@code whatsapp.simulador.habilitado=true} (QA). Los números ficticios del simulador NO llegan a Meta: el envío se da por hecho
 * y el mensaje queda en el historial como cualquier otro. Cualquier otro número sigue yendo a Meta.
 *
 * <p>[Hexagonal: Driven Adapter] Decora a {@link WhatsappCloudClient}.</p>
 */
@Component
@Primary
@ConditionalOnProperty(name = "whatsapp.simulador.habilitado", havingValue = "true")
public class EnvioSimuladoAdapter implements EnvioWhatsappPort {

    private final EnvioWhatsappPort meta;

    @Autowired
    public EnvioSimuladoAdapter(WhatsappCloudClient meta) {
        this.meta = meta;
    }

    @Override
    public ResultadoEnvio enviarTexto(String telefono, String texto) {
        return NumerosSimulados.esSimulado(telefono) ? falso() : meta.enviarTexto(telefono, texto);
    }

    @Override
    public ResultadoEnvio enviarImagen(String telefono, String urlImagen, String pie) {
        return NumerosSimulados.esSimulado(telefono) ? falso() : meta.enviarImagen(telefono, urlImagen, pie);
    }

    @Override
    public ResultadoEnvio enviarPlantilla(String telefono, PlantillaWhatsapp plantilla) {
        return NumerosSimulados.esSimulado(telefono) ? falso() : meta.enviarPlantilla(telefono, plantilla);
    }

    private static ResultadoEnvio falso() {
        return new ResultadoEnvio.Enviado("sim-out-" + UUID.randomUUID());
    }
}
