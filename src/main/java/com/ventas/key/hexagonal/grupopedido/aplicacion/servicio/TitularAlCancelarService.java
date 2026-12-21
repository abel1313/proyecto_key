package com.ventas.key.hexagonal.grupopedido.aplicacion.servicio;

import com.ventas.key.hexagonal.grupopedido.dominio.modelo.GrupoPedidos;
import com.ventas.key.hexagonal.grupopedido.dominio.modelo.PedidoDelGrupo;
import com.ventas.key.hexagonal.grupopedido.dominio.puerto.entrada.TitularAlCancelarCasoUso;
import com.ventas.key.hexagonal.grupopedido.dominio.puerto.salida.BitacoraPedidoPort;
import com.ventas.key.hexagonal.grupopedido.dominio.puerto.salida.GrupoPedidosPort;
import com.ventas.key.hexagonal.grupopedido.dominio.puerto.salida.PedidosDelGrupoPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Hotfix 2026-12-17 (caso de produccion #139/#138): el titular de un grupo se cancelaba y seguia de
 * titular. La lista solo saca la card del titular (busquedapedido R9), asi que el grupo quedaba con
 * una card cancelada, con el boton Cancelar apagado, mientras el otro pedido seguia vivo y sin card.
 *
 * <p>Regla R21: al cancelar al titular, el pedido vivo mas viejo pasa a pagar y recoger; si ya no
 * queda ninguno vivo, el grupo se deshace (no hay dinero que repartir: todos estan cancelados).
 *
 * <p>[Hexagonal: dentro del hexagono] [Clean: Use Case interactor]
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TitularAlCancelarService implements TitularAlCancelarCasoUso {

    private final GrupoPedidosPort grupos;
    private final PedidosDelGrupoPort pedidos;
    private final BitacoraPedidoPort bitacora;

    @Override
    @Transactional
    public void alCancelarPedido(Integer pedidoId, Integer usuarioId) {
        grupoActivoDondeEsTitular(pedidoId).ifPresent(grupo ->
                grupo.titularQueSigueSin(pedidoId).ifPresentOrElse(
                        nuevoTitular -> pasarTitular(grupo, pedidoId, nuevoTitular),
                        () -> deshacerSinPedidosVivos(grupo, pedidoId, usuarioId)));
    }

    private Optional<GrupoPedidos> grupoActivoDondeEsTitular(Integer pedidoId) {
        return grupos.grupoActivoDe(pedidoId)
                .flatMap(grupos::buscar)
                .map(registro -> GrupoPedidos.de(registro, pedidos.buscar(registro.pedidoIds())))
                .filter(GrupoPedidos::activo)
                .filter(grupo -> grupo.esTitular(pedidoId));
    }

    private void pasarTitular(GrupoPedidos grupo, Integer pedidoCancelado, PedidoDelGrupo nuevoTitular) {
        grupos.cambiarTitular(grupo.grupoId(), nuevoTitular.pedidoId());
        String nota = String.format("[%s] Se canceló el pedido #%d, que pagaba y recogía el grupo #%d: ahora paga y recoge "
                + "el cliente del pedido #%d", LocalDate.now(), pedidoCancelado, grupo.grupoId(), nuevoTitular.pedidoId());
        grupo.pedidos().forEach(pedido -> bitacora.anotar(pedido.pedidoId(), nota));
        log.info("Grupo {}: se canceló el titular {}, ahora es titular {}", grupo.grupoId(), pedidoCancelado, nuevoTitular.pedidoId());
    }

    private void deshacerSinPedidosVivos(GrupoPedidos grupo, Integer pedidoCancelado, Integer usuarioId) {
        grupos.marcarDeshecho(grupo.grupoId(), usuarioId);
        String nota = String.format("[%s] Se canceló el pedido #%d y ya no quedaba ningún pedido vivo en el grupo #%d: "
                + "el grupo se deshizo", LocalDate.now(), pedidoCancelado, grupo.grupoId());
        grupo.pedidos().forEach(pedido -> bitacora.anotar(pedido.pedidoId(), nota));
        log.info("Grupo {} deshecho: se canceló el titular {} y no quedaban pedidos vivos", grupo.grupoId(), pedidoCancelado);
    }
}
