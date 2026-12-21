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
 *   <li>R4b. Si nadie eligió y el pedido no tiene a quién dejárselo (lo cancela el cancelador automático, el ramo del
 *       cliente o el reinicio de una prueba), no se anota nada y el mensaje lo dice. Así esas cancelaciones no fallan y
 *       tampoco se inventa una salida de dinero.</li>
 * </ul>
 *
 * @param destino nulo cuando no hay dinero en juego o cuando no se anotó nada (R4b)
 */
public record DecisionDelDinero(DestinoDelDinero destino, BigDecimal monto, DuenoDelSaldo dueno) {

    public static DecisionDelDinero decidir(PedidoACancelar pedido, DestinoDelDinero elegido) {
        return decidir(pedido.pedidoId(), pedido.dineroDelCliente(), pedido.dueno(), elegido);
    }

    /**
     * Las mismas reglas para cualquier dinero del cliente que sale de un pedido: el de una cancelación o el dinero de más que
     * queda al editar un pedido ya pagado (R-E1).
     */
    public static DecisionDelDinero decidir(int pedidoId, BigDecimal monto, DuenoDelSaldo dueno, DestinoDelDinero elegido) {
        if (monto == null || monto.signum() <= 0) {
            return new DecisionDelDinero(null, BigDecimal.ZERO, null);
        }
        if (elegido == null && dueno == null) {
            return new DecisionDelDinero(null, monto, null);
        }
        DestinoDelDinero destino = elegido != null ? elegido : DestinoDelDinero.DEJARLO_A_FAVOR;
        if (destino == DestinoDelDinero.DEJARLO_A_FAVOR && dueno == null) {
            throw new DineroDevueltoException(String.format(
                    "El pedido #%d no tiene datos del cliente, así que los $%.2f no se pueden dejar a su favor. "
                            + "Elige regresarle el dinero, o primero agrega los datos del cliente",
                    pedidoId, monto));
        }
        return new DecisionDelDinero(destino, monto, destino == DestinoDelDinero.DEJARLO_A_FAVOR ? dueno : null);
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
            return monto.signum() > 0
                    ? String.format("Los $%.2f que pagó el cliente no se anotaron como regresados ni a favor, porque el "
                            + "pedido no tiene datos del cliente y nadie eligió qué hacer con ellos.", monto)
                    : "";
        }
        return seRegresa()
                ? String.format("Se le regresaron $%.2f al cliente (queda como salida de dinero de hoy).", monto)
                : String.format("Quedan $%.2f a favor de %s para su siguiente compra.", monto,
                        dueno.nombre() == null || dueno.nombre().isBlank() ? "el cliente" : dueno.nombre());
    }
}
