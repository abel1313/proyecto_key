package com.ventas.key.hexagonal.revisionventas.dominio.modelo;

/**
 * Cada cosa que la Revisión de ventas sabe buscar, con su explicación en palabras del dueño.
 *
 * <p>[Hexagonal: dentro del hexagono] [Clean: Entities]
 *
 * <p>Las reglas exactas de cada una están en {@code PLAN_REVISION_VENTAS_Y_GRAFICAS.md}. El orden de declaración
 * es el orden en que se muestran (primero las graves). La revisión es de SOLO LECTURA: avisa, no corrige.
 */
public enum TipoHallazgo {

    PAGADO_SIN_VENTA(Gravedad.ALTA,
            "Pedido pagado que no tiene venta",
            "El pedido dice que ya se pagó (Pagado o Entregado) pero no hay una venta registrada: ese dinero no sale en los reportes."),
    TOTAL_PEDIDO_NO_CUADRA(Gravedad.ALTA,
            "El total del pedido no es la suma de sus artículos",
            "El total guardado del pedido es distinto a sumar sus artículos: el cliente podría estar pagando de más o de menos."),
    TOTAL_VENTA_NO_CUADRA(Gravedad.ALTA,
            "El total de la venta no es la suma de sus artículos",
            "El total de la venta es distinto a sumar sus artículos: los reportes de ventas y ganancia pueden estar mal."),
    ABONOS_NO_CUADRAN(Gravedad.ALTA,
            "Lo pagado no coincide con los abonos",
            "En un Apartado o Ir pagando, lo que dice que lleva pagado no es la suma de sus abonos "
                    + "(menos lo que le sobró al editarlo y se le regresó o se le dejó a favor)."),
    COBRO_TARJETA_SIN_APLICAR(Gravedad.ALTA,
            "Cobro con tarjeta que no quedó aplicado al pedido",
            "Se cobró con tarjeta pero el pedido no quedó pagado: hay que revisar si se devuelve o se aplica a mano."),
    STOCK_NEGATIVO(Gravedad.ALTA,
            "Stock negativo",
            "Un artículo o un modelo tiene menos de cero piezas: se vendió más de lo que había o se descontó dos veces."),
    ARTICULO_CON_STOCK_SIN_MODELO(Gravedad.ALTA,
            "Se ve con stock en la tienda pero el pedido lo rechaza",
            "El artículo tiene piezas pero su modelo tiene 0: el cliente lo agrega al carrito y al pedir sale «Disponible: 0». "
                    + "Hay que subirle el stock al modelo."),
    VENTA_SIN_PEDIDO(Gravedad.MEDIA,
            "Venta que no está ligada a ningún pedido",
            "La venta no tiene pedido: no se puede ver el detalle de entrega ni los datos del cliente desde el pedido."),
    VENDIDO_BAJO_COSTO(Gravedad.MEDIA,
            "Artículo vendido por debajo de su costo",
            "En una venta el precio al que se vendió es menor a lo que costó el artículo: esa venta dejó pérdida. Puede ser una promoción a propósito."),
    ARTICULO_SIN_PRECIO(Gravedad.MEDIA,
            "Artículo con piezas pero sin precio",
            "El artículo está habilitado y tiene stock pero no tiene precio de venta: en la tienda saldría en $0 o no se podría vender."),
    PEDIDO_PAGADO_SIN_ENTREGAR(Gravedad.MEDIA,
            "Pedido pagado que lleva semanas sin entregarse",
            "El pedido está pagado desde hace más de {dias} días y todavía no se marca como entregado: hay que entregarlo o avisarle al cliente."),
    DEUDA_VENCIDA(Gravedad.MEDIA,
            "Ir pagando con deuda y sin abonos hace más de {dias} días",
            "El pedido todavía debe dinero y su último abono (o el pedido, si nunca abonó) es de hace más de {dias} días: hay que cobrarle al cliente.");

    private final Gravedad gravedad;
    private final String titulo;
    private final String explicacion;

    TipoHallazgo(Gravedad gravedad, String titulo, String explicacion) {
        this.gravedad = gravedad;
        this.titulo = titulo;
        this.explicacion = explicacion;
    }

    public Gravedad gravedad() { return gravedad; }

    /**
     * Los tipos con plazo (pagado sin entregar, deuda vencida) llevan «{dias}» en el texto: lo pone quien muestra el
     * resultado con los días de «⚙️ Reglas del negocio» (2026-12-22). Los demás tipos no lo usan.
     */
    public String titulo(int dias) { return conDias(titulo, dias); }
    public String explicacion(int dias) { return conDias(explicacion, dias); }

    private static String conDias(String texto, int dias) {
        return texto.replace("{dias}", Integer.toString(dias));
    }
}
