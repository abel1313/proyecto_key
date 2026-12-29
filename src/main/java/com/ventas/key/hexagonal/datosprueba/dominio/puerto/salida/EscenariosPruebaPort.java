package com.ventas.key.hexagonal.datosprueba.dominio.puerto.salida;

import com.ventas.key.hexagonal.datosprueba.dominio.modelo.CompraConCodigo;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.DatosDelModelo;
import com.ventas.key.hexagonal.datosprueba.dominio.modelo.LineaDePedido;

import java.time.LocalDate;
import java.util.List;

/**
 * [Hexagonal: Driven Port] Lo que hace falta para preparar una prueba (R16), por los mismos
 * servicios que usa la pantalla (R8): el pedido que hace el cliente desde su cuenta, la venta directa,
 * el abono y la cancelacion. Va aparte de {@link PedidosPruebaPort} para no cambiar ese puerto.
 *
 * <p>R20: cada pedido se crea con un cliente que lleva el nombre exacto de la prueba y la clave
 * ({@code NombresDePrueba.cliente}: "Prueba 24 K4"), para que lo que dice el documento sea lo que se ve
 * en pantalla.
 */
public interface EscenariosPruebaPort {

    /** Una zona de entrega de prueba (no "recoger en tienda"). La reusa si ya existe. */
    int zonaDePrueba();

    /**
     * Un pedido 🕓 Pendiente, como el que hace el cliente desde su cuenta. El cliente es uno con cuenta,
     * correo verificado y datos completos, llamado "Prueba {prueba} {clave}", con un correo .invalid (no le
     * llega a nadie); se reusa si ya existe. {@code lugarEntregaId} null = recoge en el local. Regresa su numero.
     */
    int pedidoDelCliente(String prueba, String clave, List<LineaDePedido> lineas, Integer lugarEntregaId);

    /**
     * Un pedido por la venta directa, a nombre de un cliente "Prueba {prueba} {clave}" (se reusa si ya
     * existe). {@code tipoPedido}: NORMAL (Contado en efectivo), APARTADO o FIADO (Ir pagando).
     * {@code seLoLlevo} = false: queda "Falta entregar". Regresa su numero.
     */
    int ventaDirecta(String tipoPedido, String prueba, String clave, int usuarioId, List<LineaDePedido> lineas,
                     Integer lugarEntregaId, boolean seLoLlevo);

    /**
     * Una venta directa como la deja la pantalla cuando <b>no</b> se registra al cliente y solo se escribe
     * su nombre en "nombre del receptor": el pedido queda con la cuenta del administrador que atendió y
     * con el nombre "Prueba {prueba} {clave}" escrito en la venta (lo que el dueño llama "el nombre que se
     * puso en la venta"). Es el caso donde la pantalla debe enseñar el nombre escrito y no el de la cuenta.
     * Mismos parámetros y mismo resultado que {@link #ventaDirecta}.
     */
    int ventaDirectaConNombreEscrito(String tipoPedido, String prueba, String clave, int usuarioId,
                                     List<LineaDePedido> lineas, Integer lugarEntregaId, boolean seLoLlevo);

    /**
     * Una venta de contado (ya entregada) a un cliente sin registro "Prueba {prueba} {clave}" que sí tiene correo
     * (.invalid, no le llega a nadie): la venta genera el código de "Agregar mi compra". Con {@code yaUsado}, la
     * venta se le asigna a un cliente con cuenta como lo hace el administrador, y el código queda usado.
     */
    CompraConCodigo compraConCodigo(String prueba, String clave, int usuarioId, List<LineaDePedido> lineas, boolean yaUsado);

    /**
     * Pasa el pedido en línea del cliente ({@link #pedidoDelCliente}) a Ir pagando con un adelanto en efectivo, como 🔁 Cambiar forma
     * de cobro. Sirve para que el cliente tenga dinero pagado en un pedido (prueba 33: al cancelarlo queda a su favor).
     */
    void pasarAIrPagandoConAdelanto(int pedidoId, double adelanto, int usuarioId);

    /** Lo cancela como el boton ✖ Cancelar con el motivo "El cliente aviso" (devuelve el stock). */
    void cancelar(int pedidoId);

    // ── Reiniciar una prueba (R21): encontrar y quitar lo que se metió ──

    /**
     * Los pedidos que todavía no están cancelados y llevan artículos de esta prueba (modelos de marca
     * "Prueba QA" que empiezan con "QA Prueba {prueba} "). Incluye los de antes de que los pedidos llevaran
     * nombre de prueba.
     */
    List<Integer> pedidosDeLaPrueba(String prueba);

    /**
     * Baja lógica de los modelos y artículos de esta prueba (stock en 0, sin ligas de imagen): nunca se borra
     * una fila ni una imagen. Solo toca modelos de marca "Prueba QA". Regresa cuántos modelos dio de baja.
     */
    int darDeBajaCatalogoDeLaPrueba(String prueba);

    // ── Catálogo (R18): dejar un modelo o artículo recién creado en el estado que pide la prueba ──

    /** Nombre y código de barras del modelo de ese artículo, para buscarlo en pantalla. */
    DatosDelModelo datosDelModelo(int articuloId);

    /** Stock del modelo de ese artículo (stock libre = este menos lo repartido en sus artículos). */
    void stockDelModelo(int articuloId, int stock);

    /** Habilita o deshabilita el modelo de ese artículo (sus artículos se quedan como están). */
    void habilitarModelo(int articuloId, boolean habilitado);

    /**
     * Un artículo deshabilitado que guarda stock: el caso de los artículos viejos (hoy, al
     * deshabilitar uno, su stock queda en 0). Solo para las pruebas que revisan ese caso.
     */
    void articuloDeshabilitadoConStock(int articuloId, int stock);

    /** Precio propio del artículo con el mismo caso de uso que la pantalla (💲 de la tarjeta). */
    void precioDelArticulo(int articuloId, double precioVenta, double precioRebaja, boolean usarDescuento);

    // ── Fletes (prueba F) ──

    /**
     * Deja guardado en el producto de ese artículo un cálculo de precio con su flete por pieza ({@code transporte}), como si se hubiera hecho
     * «Calcular precio». Solo para productos de prueba.
     */
    void fleteGuardado(int articuloId, double costoCompra, double transporte);

    /**
     * Una campaña APAGADA (no toca la campaña real) con los productos de estos artículos a ese precio de campaña, vigente de hoy a 30 días.
     * Regresa su id. Falla con un mensaje claro si falta la migración de campañas.
     */
    int campanaDePrueba(String nombre, List<Integer> articuloIds, double precioCampana);

    /** Borra las campañas de prueba APAGADAS de esa prueba (su nombre empieza con «QA Prueba {prueba} »). Regresa cuántas. 0 si no hay tabla. */
    int quitarCampanasDeLaPrueba(String prueba);

    /**
     * Le pone a la venta de ese pedido (y a sus líneas) otra fecha, como si se hubiera pagado ese día. Solo para pedidos de
     * prueba: así se ve que al editarlo la venta se queda con su fecha (R-E1).
     */
    void fecharVentaDelPedido(int pedidoId, LocalDate dia);

    /**
     * Deja las líneas de un pedido de prueba cobradas a {@code precioCampana} por pieza, con su marca de precio de campaña (el precio de antes
     * se guarda como lo guarda la venta con campaña), como si se hubiera apartado con la campaña. Sin prender ninguna campaña (R-C1, prueba 32).
     */
    void precioDeCampanaEnPedido(int pedidoId, double precioCampana);

    /** Que la tienda muestre lo nuevo de inmediato (la misma limpieza que hace guardar un pedido). */
    void limpiarCache();
}
