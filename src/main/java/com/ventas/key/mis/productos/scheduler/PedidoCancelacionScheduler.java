package com.ventas.key.mis.productos.scheduler;

import com.ventas.key.mis.productos.entity.Pedido;
import com.ventas.key.mis.productos.repository.IPedidoRepository;
import com.ventas.key.mis.productos.service.api.IPedidoService;
import com.ventas.key.hexagonal.pedidoatrasado.dominio.modelo.PlazosDePedidoPendiente;
import com.ventas.key.hexagonal.reglasnegocio.dominio.modelo.ReglaDelNegocio;
import com.ventas.key.hexagonal.reglasnegocio.dominio.puerto.entrada.ConsultarReglasCasoUso;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Component
@Slf4j
public class PedidoCancelacionScheduler {

    private final IPedidoRepository iPedidoRepository;
    private final IPedidoService pedidoService;
    private final ConsultarReglasCasoUso reglasDelNegocio;

    private static final ZoneId MEXICO = ZoneId.of("America/Mexico_City");

    public PedidoCancelacionScheduler(IPedidoRepository iPedidoRepository, IPedidoService pedidoService,
                                      ConsultarReglasCasoUso reglasDelNegocio) {
        this.iPedidoRepository = iPedidoRepository;
        this.pedidoService = pedidoService;
        this.reglasDelNegocio = reglasDelNegocio;
    }

    // 2026-09-04: antes este scheduler duplicaba a mano la devolucion de stock (sin avisar a
    // favoritos ni mandar ningun correo al cliente) -- ahora delega en
    // IPedidoService.deletePedidoById(), el mismo camino que usa la cancelacion manual, para que
    // la cancelacion automatica por no recoger a tiempo tenga exactamente el mismo comportamiento:
    // devuelve stock, avisa a quien tiene la variante en Favoritos si cruza de 0 a N, y manda el
    // correo de seguimiento al cliente (respetando Cliente.recibirCorreos, igual que el resto de
    // avisos de seguimiento). Motivo "TIMEOUT" a proposito -- IPedidoRepository.calcularScore ya
    // cuenta TIMEOUT/NO_SE_PRESENTO en contra del cliente para el score de rifa: si apartó algo y
    // no lo recogió en el plazo, cuenta como incumplimiento (decision del dueño, 2026-09-04).
    //
    // 2026-12-17 (decisión del dueño, regla A4 de hexagonal/pedidoatrasado): ya no se cancela a los 2 días. Un pedido
    // atrasado solo sale en el aviso de atrasados para que el dueño lo revise; este respaldo lo cancela hasta UN MES después
    // de su fecha de recogida, o de la fecha en que se hizo si no tiene (antes los que no tenían fecha nunca se cancelaban).
    @Scheduled(cron = "0 0 8 * * *", zone = "America/Mexico_City")
    public void cancelarPedidosVencidos() {
        int mesesParaCancelar = reglasDelNegocio.entero(ReglaDelNegocio.MESES_PARA_CANCELAR_PENDIENTE);
        LocalDate fechaBaseLimite = PlazosDePedidoPendiente.ultimaFechaQueSeCancela(LocalDate.now(MEXICO), mesesParaCancelar);
        List<Pedido> vencidos = iPedidoRepository.pendientesQuePasaronElMes(fechaBaseLimite);

        int cancelados = 0;
        for (Pedido pedido : vencidos) {
            try {
                pedidoService.deletePedidoById(pedido.getId(), "TIMEOUT");
                cancelados++;
                log.info("Pedido {} cancelado automáticamente al mes. Fecha recogida: {}, hecho: {}",
                        pedido.getId(), pedido.getFechaRecogida(), pedido.getFechaPedido());
            } catch (Exception e) {
                log.warn("No se pudo cancelar automáticamente el pedido {}: {}", pedido.getId(), e.getMessage(), e);
            }
        }

        if (cancelados > 0) {
            log.info("Se cancelaron {} pedidos vencidos", cancelados);
        }
    }
}
