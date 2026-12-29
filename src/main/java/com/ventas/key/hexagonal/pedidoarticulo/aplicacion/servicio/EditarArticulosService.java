package com.ventas.key.hexagonal.pedidoarticulo.aplicacion.servicio;

import com.ventas.key.hexagonal.pedidoarticulo.dominio.excepcion.ArticuloNoEncontradoException;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.excepcion.CambioRompePromocionException;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.excepcion.EdicionPedidoException;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.excepcion.PedidoCerradoException;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.excepcion.PedidoQuedariaVacioException;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.excepcion.PrecioNoCobrableException;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.excepcion.StockInsuficienteException;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.modelo.ArticuloDePedido;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.modelo.ArticuloDisponible;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.modelo.PedidoEditable;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.modelo.PromocionDelPedido;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.puerto.entrada.EditarArticulosCasoUso;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.puerto.salida.CatalogoArticuloPort;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.puerto.salida.CobroConTarjetaPort;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.puerto.salida.MovimientoStockPort;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.puerto.salida.PagoTrasEdicionPort;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.puerto.salida.PedidoArticuloPort;
import com.ventas.key.hexagonal.pedidoarticulo.dominio.puerto.salida.PromocionDePedidoPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Orquesta la edicion de articulos de un pedido.
 *
 * <p>[Hexagonal: dentro del hexagono] [Clean: Use Case interactor]
 *
 * <p>Cada metodo privado hace <b>un</b> paso: validar que el pedido este abierto, validar el
 * precio, validar el stock, mover el stock, recalcular el total. El orden de esos pasos es lo
 * unico que vive en los metodos publicos.
 *
 * <p><b>Todo o nada.</b> Las tres operaciones son {@code @Transactional}: cambiar es devolver el
 * stock viejo y descontar el nuevo, y si lo segundo falla, lo primero no puede quedar hecho (R3).
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EditarArticulosService implements EditarArticulosCasoUso {

    private final PedidoArticuloPort pedidos;
    private final CatalogoArticuloPort catalogo;
    private final MovimientoStockPort stock;
    private final PromocionDePedidoPort promociones;
    private final PagoTrasEdicionPort pagos;
    private final CobroConTarjetaPort cobrosConTarjeta;

    /** Precio por cantidad (grupos de precio): tras cada edicion se vuelve a decidir el precio de las lineas. Opcional: sin el, todo como antes. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.ventas.key.hexagonal.pedidoarticulo.dominio.puerto.salida.RepreciarPorCantidadPort preciosPorCantidad;

    // ─────────────────────────── Agregar ───────────────────────────

    @Override
    @Transactional
    public PedidoEditable agregar(Integer pedidoId, AgregarArticulo peticion) {
        PedidoEditable pedido = pedidoAbierto(pedidoId);
        validarCantidad(peticion.cantidad());

        ArticuloDisponible articulo = articuloVendible(peticion.varianteId());
        double precio = precioValidado(articulo, peticion.precioUnitario());
        exigirStock(articulo, peticion.cantidad());

        stock.descontar(articulo.varianteId(), peticion.cantidad());
        sumarOCrearLinea(pedido, articulo, peticion.cantidad(), precio);

        log.info("Pedido {}: se agrego el articulo {} x{} a ${}",
                pedidoId, articulo.varianteId(), peticion.cantidad(), precio);
        return recalcular(pedidoId);
    }

    /**
     * Si el articulo ya esta como linea normal, suma cantidad; si no, crea la linea (R6).
     *
     * <p>Las lineas de promocion nunca absorben un agregado: por R5 lo agregado va a precio de
     * catalogo, y mezclarlo con una linea promocional cobraria el combo por algo que no es parte
     * del combo.
     */
    private void sumarOCrearLinea(PedidoEditable pedido, ArticuloDisponible articulo,
                                  int cantidad, double precio) {
        Optional<ArticuloDePedido> existente = pedido.lineaDondeSumar(articulo.varianteId(), precio);
        if (existente.isPresent()) {
            ArticuloDePedido linea = existente.get();
            pedidos.cambiarCantidad(linea.detalleId(), linea.cantidad() + cantidad);
        } else {
            pedidos.agregarLinea(pedido.pedidoId(), articulo.varianteId(), cantidad, precio);
        }
    }

    // ─────────────────────────── Cambiar ───────────────────────────

    @Override
    @Transactional
    public PedidoEditable cambiar(Integer pedidoId, Integer detalleId, CambiarArticulo peticion) {
        PedidoEditable pedido = pedidoAbierto(pedidoId);
        ArticuloDePedido linea = pedido.linea(detalleId)
                .orElseThrow(() -> ArticuloNoEncontradoException.lineaDePedido(pedidoId, detalleId));

        if (linea.varianteId().equals(peticion.varianteId())) {
            throw new EdicionPedidoException(
                    "La linea " + detalleId + " ya es de ese mismo articulo. Para cambiar la cantidad "
                            + "no hace falta cambiar el articulo");
        }

        int cantidad = linea.piezasACambiar(peticion.cantidad());
        ArticuloDisponible nuevo = articuloVendible(peticion.varianteId());

        if (linea.esCambioParcial(cantidad)) {
            return cambiarParteDeLaLinea(pedido, linea, nuevo, cantidad, peticion.precioUnitario());
        }
        return linea.esDePromocion()
                ? cambiarLineaDePromocion(pedido, linea, nuevo, cantidad, peticion)
                : cambiarLineaNormal(pedido, linea, nuevo, cantidad, peticion.precioUnitario());
    }

    /**
     * Solo algunas piezas de la linea (R10): la linea vieja se queda con las demas y el articulo
     * nuevo entra aparte, como si se agregara. Solo regresa al stock lo que sale.
     */
    private PedidoEditable cambiarParteDeLaLinea(PedidoEditable pedido, ArticuloDePedido linea,
                                                 ArticuloDisponible nuevo, int piezas, Double precioPedido) {
        double precio = precioValidado(nuevo, precioPedido);
        exigirStock(nuevo, piezas);

        stock.devolver(linea.varianteId(), piezas);
        pedidos.cambiarCantidad(linea.detalleId(), linea.cantidad() - piezas);
        stock.descontar(nuevo.varianteId(), piezas);
        sumarOCrearLinea(pedido, nuevo, piezas, precio);

        log.info("Pedido {}: {} de {} pieza(s) de la linea {} pasaron del articulo {} al {}",
                pedido.pedidoId(), piezas, linea.cantidad(), linea.detalleId(),
                linea.varianteId(), nuevo.varianteId());
        return recalcular(pedido.pedidoId());
    }

    /**
     * Una linea sin promocion se cambia completa, a precio de catalogo. Si el articulo nuevo ya
     * estaba en el pedido al mismo precio, se suma a esa linea y la vieja sale (R6): convertirla
     * dejaba dos lineas de lo mismo.
     */
    private PedidoEditable cambiarLineaNormal(PedidoEditable pedido, ArticuloDePedido linea,
                                              ArticuloDisponible nuevo, int cantidad, Double precioPedido) {
        double precio = precioValidado(nuevo, precioPedido);
        exigirStock(nuevo, cantidad);

        stock.devolver(linea.varianteId(), linea.cantidad());
        stock.descontar(nuevo.varianteId(), cantidad);
        Optional<ArticuloDePedido> yaEsta = pedido.lineaDondeSumar(nuevo.varianteId(), precio);
        if (yaEsta.isPresent()) {
            pedidos.cambiarCantidad(yaEsta.get().detalleId(), yaEsta.get().cantidad() + cantidad);
            pedidos.borrarLineas(List.of(linea));
        } else {
            pedidos.cambiarArticulo(linea.detalleId(), nuevo.varianteId(), precio);
            pedidos.cambiarCantidad(linea.detalleId(), cantidad);
            // Otro articulo, otro precio: el "precio de antes" que se recordaba (si la linea estaba con precio de grupo) ya no le corresponde.
            if (preciosPorCantidad != null) {
                preciosPorCantidad.olvidarPrecioDeAntes(linea.detalleId());
            }
        }

        log.info("Pedido {}: la linea {} paso del articulo {} al {}",
                pedido.pedidoId(), linea.detalleId(), linea.varianteId(), nuevo.varianteId());
        return recalcular(pedido.pedidoId());
    }

    /**
     * Una linea de promocion: primero se busca el reemplazo <b>dentro del combo</b> (R4).
     *
     * <p>Si esta, se cambia al precio del combo y la promocion sigue entera. Si no esta, no se
     * decide solo: se devuelven las dos salidas, o se aplica la que el usuario ya eligio.
     */
    private PedidoEditable cambiarLineaDePromocion(PedidoEditable pedido, ArticuloDePedido linea,
                                                   ArticuloDisponible nuevo, int cantidad,
                                                   CambiarArticulo peticion) {
        PromocionDelPedido promo = promociones.buscar(linea.promocionId())
                .orElseThrow(() -> new EdicionPedidoException(
                        "La promocion de la linea " + linea.detalleId() + " ya no existe. "
                                + "Hay que quitarla del pedido para poder editarlo"));

        Optional<Double> precioEnCombo = promo.precioDe(nuevo.varianteId());
        if (precioEnCombo.isPresent()) {
            return cambiarDentroDelCombo(pedido, linea, nuevo, cantidad, precioEnCombo.get());
        }

        List<ArticuloDePedido> combo = pedido.lineasDe(promo.promocionId());
        return switch (peticion.modo() == null ? ModoCambio.VALIDAR : peticion.modo()) {
            case VALIDAR -> throw new CambioRompePromocionException(promo, combo, nuevo.nombre());
            case QUITAR_PROMOCION -> quitarComboYAgregar(pedido, combo, nuevo, cantidad, peticion.precioUnitario());
            case CONSERVAR_PROMOCION -> conservarComboYAgregar(pedido, nuevo, cantidad, peticion.precioUnitario());
        };
    }

    /** El reemplazo si estaba en el combo: se cambia al precio promocional y no se rompe nada. */
    private PedidoEditable cambiarDentroDelCombo(PedidoEditable pedido, ArticuloDePedido linea,
                                                 ArticuloDisponible nuevo, int cantidad, double precioCombo) {
        exigirStock(nuevo, cantidad);

        stock.devolver(linea.varianteId(), linea.cantidad());
        stock.descontar(nuevo.varianteId(), cantidad);
        pedidos.cambiarArticulo(linea.detalleId(), nuevo.varianteId(), precioCombo);
        pedidos.cambiarCantidad(linea.detalleId(), cantidad);

        log.info("Pedido {}: la linea {} cambio dentro de la promocion {} (combo intacto)",
                pedido.pedidoId(), linea.detalleId(), linea.promocionId());
        return recalcular(pedido.pedidoId());
    }

    /** Opcion (a): sale el combo entero, entra el articulo nuevo a precio de catalogo. */
    private PedidoEditable quitarComboYAgregar(PedidoEditable pedido, List<ArticuloDePedido> combo,
                                               ArticuloDisponible nuevo, int cantidad, Double precioPedido) {
        double precio = precioValidado(nuevo, precioPedido);
        exigirStock(nuevo, cantidad);

        devolverYBorrar(combo);
        stock.descontar(nuevo.varianteId(), cantidad);
        sumarOCrearLinea(pedido, nuevo, cantidad, precio);

        log.info("Pedido {}: se quito la promocion completa ({} lineas) y entro el articulo {}",
                pedido.pedidoId(), combo.size(), nuevo.varianteId());
        return recalcular(pedido.pedidoId());
    }

    /** Opcion (b): la promocion queda intacta y el articulo nuevo se suma aparte. */
    private PedidoEditable conservarComboYAgregar(PedidoEditable pedido, ArticuloDisponible nuevo,
                                                  int cantidad, Double precioPedido) {
        double precio = precioValidado(nuevo, precioPedido);
        exigirStock(nuevo, cantidad);

        stock.descontar(nuevo.varianteId(), cantidad);
        sumarOCrearLinea(pedido, nuevo, cantidad, precio);

        log.info("Pedido {}: se conservo la promocion y se agrego aparte el articulo {}",
                pedido.pedidoId(), nuevo.varianteId());
        return recalcular(pedido.pedidoId());
    }

    // ─────────────────────── Cambiar solo el precio ───────────────────────

    /** Techo de cordura para un precio escrito a mano (evita un cero de mas). */
    private static final double PRECIO_MAXIMO = 1_000_000d;

    @Override
    @Transactional
    public PedidoEditable cambiarPrecio(Integer pedidoId, Integer detalleId, double precioUnitario) {
        PedidoEditable pedido = pedidoAbierto(pedidoId);
        ArticuloDePedido linea = pedido.linea(detalleId)
                .orElseThrow(() -> ArticuloNoEncontradoException.lineaDePedido(pedidoId, detalleId));
        if (!pedido.admiteCambioDePrecioDeLinea()) {
            throw new EdicionPedidoException("El precio solo se puede cambiar en un pedido que todavia no esta pagado (de contado sin cobrar, Apartado o Ir pagando). "
                    + "Este pedido ya esta en estado " + pedido.estado());
        }
        if (Double.isNaN(precioUnitario) || precioUnitario <= 0) {
            throw new EdicionPedidoException("El precio tiene que ser mayor a 0");
        }
        if (precioUnitario > PRECIO_MAXIMO) {
            throw new EdicionPedidoException("Ese precio es demasiado grande. Revisa que no tenga un cero de mas");
        }
        if (linea.esDePromocion()) {
            throw new EdicionPedidoException("'" + linea.nombre() + "' es parte de una promocion (combo): su precio lo da el combo. "
                    + "Para cambiarlo hay que quitar la promocion del pedido");
        }
        double precio = Math.round(precioUnitario * 100.0) / 100.0;
        if (precio < 0.01) {
            throw new EdicionPedidoException("El precio tiene que ser mayor a 0");
        }
        if (Math.abs(precio - linea.precioUnitario()) < 0.005) {
            throw new EdicionPedidoException("La linea ya tiene ese precio");
        }

        // Un precio que deja el total por debajo de lo ya cobrado dejaria dinero de mas en el pedido (y lo liquidaria solo): se rechaza.
        double totalNuevo = pedido.total() - linea.cantidad() * (linea.precioUnitario() - precio);
        if (totalNuevo < pedido.totalPagado() - 0.005) {
            throw new EdicionPedidoException(String.format(java.util.Locale.US,
                    "El cliente ya pago $%.2f y con ese precio el pedido quedaria en $%.2f: le sobrarian $%.2f. "
                            + "Pon un precio con el que el total no baje de lo que ya pago", pedido.totalPagado(), totalNuevo, pedido.totalPagado() - totalNuevo));
        }

        double antes = pedidos.cambiarPrecio(detalleId, precio);
        // El precio quedo fijo: ni el precio por cantidad ni la campana lo vuelven a decidir. Se recuerda el de antes por si hiciera falta.
        if (preciosPorCantidad != null) {
            preciosPorCantidad.fijarPrecioManual(detalleId, antes);
        }

        log.info("Pedido {}: el administrador cambio el precio de la linea {} de ${} a ${}", pedidoId, detalleId, antes, precio);
        return recalcular(pedidoId);
    }

    // ────────────────────── Quitar promocion ──────────────────────

    @Override
    @Transactional
    public PedidoEditable quitarPromocion(Integer pedidoId, Integer promocionId) {
        PedidoEditable pedido = pedidoAbierto(pedidoId);
        List<ArticuloDePedido> combo = pedido.lineasDe(promocionId);

        if (combo.isEmpty()) {
            throw new EdicionPedidoException(
                    "El pedido " + pedidoId + " no tiene articulos de la promocion " + promocionId);
        }
        if (pedido.quedariaVacio(combo)) {
            throw new PedidoQuedariaVacioException(pedidoId);
        }

        devolverYBorrar(combo);
        log.info("Pedido {}: se quito la promocion {} ({} lineas)", pedidoId, promocionId, combo.size());
        return recalcular(pedidoId);
    }

    // ───────────────────────── Pasos sueltos ─────────────────────────

    private PedidoEditable pedidoAbierto(Integer pedidoId) {
        PedidoEditable pedido = pedidos.buscarPedido(pedidoId)
                .orElseThrow(() -> new ArticuloNoEncontradoException("Pedido no encontrado: " + pedidoId));
        if (pedido.estaCerrado()) {
            throw new PedidoCerradoException(pedidoId, pedido.motivoDelCierre());
        }
        if (cobrosConTarjeta.tieneCobroConTarjeta(pedidoId)) {
            throw new EdicionPedidoException("El pedido " + pedidoId + " tiene un cobro con tarjeta en proceso o sin devolver "
                    + "por completo: no se pueden editar sus articulos todavia. Primero hay que cancelar el cobro o devolver "
                    + "el dinero de la tarjeta");
        }
        return pedido;
    }

    private static void validarCantidad(int cantidad) {
        if (cantidad <= 0) {
            throw new EdicionPedidoException(
                    "La cantidad tiene que ser mayor a 0. Para quitar un articulo esta el boton de quitar");
        }
    }

    private ArticuloDisponible articuloVendible(Integer varianteId) {
        ArticuloDisponible articulo = catalogo.leerParaEditar(varianteId)
                .orElseThrow(() -> ArticuloNoEncontradoException.enCatalogo(varianteId));
        if (!articulo.modeloHabilitado()) {
            throw new EdicionPedidoException("'" + articulo.nombre()
                    + "' ya no está a la venta: el producto está deshabilitado o dado de baja");
        }
        if (!articulo.habilitado()) {
            throw new EdicionPedidoException("'" + articulo.nombre()
                    + "' ya no está a la venta: el artículo está deshabilitado o dado de baja");
        }
        return articulo;
    }

    /** R2: o el precio normal, o el de rebaja. Sin precio pedido, el normal. */
    private double precioValidado(ArticuloDisponible articulo, Double precioPedido) {
        if (precioPedido == null) {
            return articulo.precios().porDefecto();
        }
        if (!articulo.precios().admite(precioPedido)) {
            // El front puede mostrar el precio de grupo; no se rechaza, pero tampoco se guarda tal cual: la linea entra a su precio normal y
            // preciosPorCantidad.repreciar() le pone el de grupo solo si el pedido de verdad junta el minimo.
            if (preciosPorCantidad != null && preciosPorCantidad.esPrecioDeGrupo(articulo.varianteId(), precioPedido)) {
                return articulo.precios().porDefecto();
            }
            throw new PrecioNoCobrableException(articulo.precios(), precioPedido);
        }
        return precioPedido;
    }

    private static void exigirStock(ArticuloDisponible articulo, int cantidad) {
        if (!articulo.alcanzaPara(cantidad)) {
            throw new StockInsuficienteException(articulo, cantidad);
        }
    }

    private void devolverYBorrar(List<ArticuloDePedido> lineas) {
        lineas.forEach(l -> stock.devolver(l.varianteId(), l.cantidad()));
        pedidos.borrarLineas(lineas);
    }

    /**
     * Relee el pedido, guarda el total desde cero (R7) y deja su estado como corresponde a sus
     * abonos (R9).
     *
     * <p>Se relee a proposito en vez de ajustar el objeto en memoria: despues de mover lineas y
     * stock, la copia vieja ya no describe el pedido, y ajustar el total con sumas y restas
     * arrastra para siempre cualquier descuadre que ya viniera de antes.
     */
    private PedidoEditable recalcular(Integer pedidoId) {
        // Precio por cantidad: con lo que lleva el pedido AHORA, cada linea vuelve a su precio normal o pasa al de grupo (G6).
        if (preciosPorCantidad != null) {
            preciosPorCantidad.repreciar(pedidoId);
        }
        PedidoEditable actualizado = pedidos.buscarPedido(pedidoId)
                .orElseThrow(() -> new ArticuloNoEncontradoException("Pedido no encontrado: " + pedidoId));
        pedidos.guardarTotal(pedidoId, actualizado.total());
        pagos.ajustarTrasEditar(pedidoId);
        // Se relee: el ajuste de R9 puede haber cambiado el estado (PAGADO <-> Apartado).
        return pedidos.buscarPedido(pedidoId).orElse(actualizado);
    }
}
