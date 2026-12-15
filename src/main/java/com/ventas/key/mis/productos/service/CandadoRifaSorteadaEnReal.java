package com.ventas.key.mis.productos.service;

import com.ventas.key.mis.productos.entity.ConfigurarRifa;
import com.ventas.key.mis.productos.exeption.ExceptionErrorInesperado;
import com.ventas.key.mis.productos.repository.IGanadorRifaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Candado para que el sorteo real de una rifa no se pueda borrar (hotfix 2026-12-15, pedido del
 * dueño: "si ya caducó la rifa, solo se pueda activar si no se ha realizado real; si ya se
 * realizó no se va a poder, pero que avise y que quede claro", y luego "sí, bloquéalo" para el
 * botón Reiniciar).
 *
 * Hay tres caminos que borran los giros y vuelven a abrir la rifa: regresarla a prueba (desde
 * ahí "Activar rifa real" borra todo), "Reiniciar" de la ruleta de plataformas y "Reiniciar" /
 * "Recuperar" de las rifas por concursante. Los tres pasan por aquí antes de tocar nada.
 */
@Component
@RequiredArgsConstructor
public class CandadoRifaSorteadaEnReal {

    private final IGanadorRifaRepository iGanadorRifaRepository;

    /**
     * Si la rifa es real y ya tiene al menos un giro (con premio o descartado), lanza un 400 con
     * un mensaje claro. Las rifas de prueba pasan siempre: sus giros son de práctica.
     */
    public void noBorrarSiYaSeSorteoEnReal(ConfigurarRifa config) {
        if (Boolean.TRUE.equals(config.getEsPrueba())) {
            return;
        }
        long giros = iGanadorRifaRepository.countGirosByRifaId(config.getId());
        if (giros == 0) {
            return;
        }
        long ganadores = iGanadorRifaRepository.countGanadoresByRifaId(config.getId());
        throw new ExceptionErrorInesperado(String.format(
                "La rifa #%d ya se sorteó en real (%d giro%s, %d ganador%s). No se puede reiniciar, "
                        + "regresar a prueba ni volver a activar, porque se borrarían los resultados reales.",
                config.getId(), giros, giros == 1 ? "" : "s", ganadores, ganadores == 1 ? "" : "es"));
    }
}
