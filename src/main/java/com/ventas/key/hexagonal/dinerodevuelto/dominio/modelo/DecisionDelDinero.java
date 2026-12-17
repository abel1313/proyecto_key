package com.ventas.key.hexagonal.dinerodevuelto.dominio.modelo;

import com.ventas.key.hexagonal.dinerodevuelto.dominio.excepcion.DineroDevueltoException;

import java.math.BigDecimal;

/**
 * [Hexagonal: Domain] Java puro. Qué se hace con el dinero de un pedido que se cancela (regla R-D1 de la doc 162).
 *
 * <ul>
 *   <li>R2. Sin dinero en juego no se guarda nada, elija lo que elija quien cancela.</li>
 *   <li>R3. Quien cancela elige: regresarlo (salida de dinero) o dejarlo a favor del cliente.</li>
 *   <li>R4. Si no eligió (un cliente que cancela lo suyo, o un front viejo), el dinero se queda a favor del cliente,
 *       que es lo que decía el mensaje hasta hoy. Así nunca se anota una salida de dinero que nadie confirmó.</li>
 *   <li>R5. Solo se deja a favor si el pedido tiene a quién: un cliente sin registro o la cuenta de un cliente. Una venta de
 *       mostrador sin datos del cliente solo trae la cuenta de quien vendió, así que ahí el dinero solo se regresa.</li>
 * </ul>
 *
 * @param destino nulo cuando no hay dinero en juego
 */
public record DecisionDelDinero(DestinoDelDinero destino, BigDecimal monto, DuenoDelSaldo dueno) {

    public static DecisionDelDinero decidir(PedidoACancelar pedido, DestinoDelDinero elegido) {
        BigDecimal monto = pedido.dineroDelCliente();
        if (monto.signum() <= 0) {
            return new DecisionDelDinero(null, BigDecimal.ZERO, null);
        }
        DestinoDelDinero destino = elegido != null ? elegido : DestinoDelDinero.DEJARLO_A_FAVOR;
        if (destino == DestinoDelDinero.DEJARLO_A_FAVOR && pedido.dueno() == null) {
            throw new DineroDevueltoException(String.format(
                    "El pedido #%d no tiene datos del cliente, así que los $%.2f no se pueden dejar a su favor. "
                            + "Elige regresarle el dinero, o primero agrega los datos del cliente",
                    pedido.pedidoId(), monto));
        }
        return new DecisionDelDinero(destino, monto, destino == DestinoDelDinero.DEJARLO_A_FAVOR ? pedido.dueno() : null);
    }

    public boolean hayDinero() {
        return destino != null;
    }

    public boolean seRegresa() {
        return destino == DestinoDelDinero.REGRESARLO;
    }

    public boolean quedaAFavor() {
        return destino == DestinoDelDinero.DEJARLO_A_FAVOR;
    }

    /** Frase para el mensaje de la cancelación. */
    public String enPalabras() {
        if (!hayDinero()) {
            return "";
        }
        return seRegresa()
                ? String.format("Se le regresaron $%.2f al cliente (queda como salida de dinero de hoy).", monto)
                : String.format("Quedan $%.2f a favor de %s para su siguiente compra.", monto,
                        dueno.nombre() == null || dueno.nombre().isBlank() ? "el cliente" : dueno.nombre());
    }
}
