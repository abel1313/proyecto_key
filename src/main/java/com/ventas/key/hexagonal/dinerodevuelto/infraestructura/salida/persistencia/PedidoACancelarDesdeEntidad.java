package com.ventas.key.hexagonal.dinerodevuelto.infraestructura.salida.persistencia;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.DuenoDelSaldo;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoACancelar;
import com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo.PedidoConDineroDeMas;
import com.ventas.key.mis.productos.Utils.CompradorDelPedido;
import com.ventas.key.mis.productos.entity.Cliente;
import com.ventas.key.mis.productos.entity.ClienteSinRegistro;
import com.ventas.key.mis.productos.entity.Pedido;
import com.ventas.key.mis.productos.entity.Usuario;

import java.math.BigDecimal;

/**
 * [Hexagonal: Adapter] Traduce el {@link Pedido} de JPA a lo que el dominio necesita para decidir el dinero.
 *
 * <p>Dueño del saldo a favor, con la misma regla que {@link CompradorDelPedido}: primero el cliente sin registro (la persona a
 * la que se le vendió). Si no hay, la cuenta del pedido, pero solo si es de un cliente: en una venta de mostrador la cuenta es
 * la de quien vendió (un perfil que no es {@code ROLE_USUARIO}, igual que {@code QuienGuardaTokenAdapter}) y el saldo no puede
 * quedar a su nombre. En ese caso no hay dueño y el dinero solo se puede regresar.
 */
public final class PedidoACancelarDesdeEntidad {

    private static final String ROL_CLIENTE = "ROLE_USUARIO";

    private PedidoACancelarDesdeEntidad() {
    }

    public static PedidoACancelar de(Pedido pedido) {
        return new PedidoACancelar(pedido.getId(), pedido.getTipoPedido(), pedido.getEstadoPedido(), pedido.isEntregado(),
                monto(pedido.getTotalPedido()), monto(pedido.getTotalPagado()), duenoDelSaldo(pedido));
    }

    /** El mismo pedido visto como uno al que le puede sobrar dinero después de editarlo (R-E1). */
    public static PedidoConDineroDeMas conDineroDeMas(Pedido pedido) {
        return new PedidoConDineroDeMas(pedido.getId(), pedido.getTipoPedido(), pedido.getEstadoPedido(),
                monto(pedido.getTotalPedido()), monto(pedido.getTotalPagado()), duenoDelSaldo(pedido));
    }

    public static DuenoDelSaldo duenoDelSaldo(Pedido pedido) {
        ClienteSinRegistro sinRegistro = pedido.getClienteSinRegistro();
        if (sinRegistro != null && sinRegistro.getId() != null) {
            return DuenoDelSaldo.sinRegistro(sinRegistro.getId(), CompradorDelPedido.nombreDelTitular(pedido));
        }
        Cliente cuenta = pedido.getCliente();
        if (cuenta == null || cuenta.getId() == null || esCuentaDelPersonal(cuenta)) {
            return null;
        }
        return DuenoDelSaldo.conCuenta(cuenta.getId(), cuenta.getNombrePersona());
    }

    private static boolean esCuentaDelPersonal(Cliente cuenta) {
        Usuario usuario = cuenta.getUsuario();
        if (usuario == null || usuario.getRoles() == null) {
            return false;
        }
        return !ROL_CLIENTE.equals(usuario.getRoles().getNombreRol());
    }

    private static BigDecimal monto(Double monto) {
        return monto == null ? BigDecimal.ZERO : BigDecimal.valueOf(monto);
    }
}
