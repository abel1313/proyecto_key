package com.ventas.key.hexagonal.devolucion.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.devolucion.dominio.excepcion.DevolucionException;
import com.ventas.key.hexagonal.devolucion.dominio.modelo.DineroDeLaDevolucion;
import com.ventas.key.hexagonal.devolucion.dominio.puerto.salida.DineroSobranteEnDevolucionPort;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DestinoDelDinero;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DineroDeCancelacion;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoConDineroDeMas;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.puerto.entrada.DineroDeMasCasoUso;
import com.ventas.key.hexagonal.dinerodevuelto.infraestructura.salida.persistencia.PedidoACancelarDesdeEntidad;
import com.ventas.key.mis.productos.entity.Pedido;
import com.ventas.key.mis.productos.repository.IPedidoRepository;
import com.ventas.key.mis.productos.service.api.IAbonoService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Set;

/**
 * [Hexagonal: Driven Adapter] El dinero que sobra al devolver se resuelve con el mismo caso de uso del dinero de más (R-E1):
 * regresarlo es una salida de dinero de hoy y dejarlo a favor suma al saldo del cliente. Después, lo pagado del pedido baja a su total.
 */
@Component
public class DineroSobranteEnDevolucionAdapter implements DineroSobranteEnDevolucionPort {

    private static final Set<String> TIPOS_CREDITO = Set.of("APARTADO", "FIADO");

    private final IPedidoRepository pedidoRepository;
    private final DineroDeMasCasoUso dineroDeMas;
    private final IAbonoService abonos;

    public DineroSobranteEnDevolucionAdapter(IPedidoRepository pedidoRepository, DineroDeMasCasoUso dineroDeMas, IAbonoService abonos) {
        this.pedidoRepository = pedidoRepository;
        this.dineroDeMas = dineroDeMas;
        this.abonos = abonos;
    }

    @Override
    public DineroDeLaDevolucion resolver(int pedidoId, BigDecimal totalAntes, String destinoDinero, Integer usuarioId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new DevolucionException("Pedido no encontrado: " + pedidoId));
        boolean esDeCredito = TIPOS_CREDITO.contains(pedido.getTipoPedido());
        PedidoConDineroDeMas conDineroDeMas = esDeCredito
                ? PedidoACancelarDesdeEntidad.conDineroDeMas(pedido)   // lo pagado: abonos menos lo ya sacado
                : new PedidoConDineroDeMas(pedido.getId(), pedido.getTipoPedido(), pedido.getEstadoPedido(),
                        BigDecimal.valueOf(pedido.getTotalPedido()), totalAntes, PedidoACancelarDesdeEntidad.duenoDelSaldo(pedido));
        if (conDineroDeMas.dineroDeMas().signum() <= 0) {
            return DineroDeLaDevolucion.ninguno();
        }
        DestinoDelDinero elegido;
        try {
            elegido = DestinoDelDinero.desdeTexto(destinoDinero);
        } catch (RuntimeException destinoQueNoExiste) {
            throw new DevolucionException(destinoQueNoExiste.getMessage());
        }
        DineroDeCancelacion dinero;
        try {
            dinero = dineroDeMas.resolver(conDineroDeMas, elegido, usuarioId, "al devolver artículos");
        } catch (RuntimeException reglaDelDinero) {
            throw new DevolucionException(reglaDelDinero.getMessage());
        }
        if (esDeCredito) {
            abonos.ajustarEstadoALosAbonos(pedidoId, usuarioId);   // lo pagado (abonos menos lo sacado) baja al total nuevo
        } else if (pedido.getTotalPagado() != null && pedido.getTotalPagado() > pedido.getTotalPedido()) {
            pedido.setTotalPagado(pedido.getTotalPedido());   // el de mostrador guarda lo cobrado; el confirmado o con tarjeta deja 0
            pedidoRepository.save(pedido);
        }
        return new DineroDeLaDevolucion(dinero.decision().monto(), dinero.decision().destino().name(), dinero.decision().enPalabras());
    }
}
